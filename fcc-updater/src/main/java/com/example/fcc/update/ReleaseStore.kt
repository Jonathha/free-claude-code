package com.example.fcc.update

import android.util.AtomicFile
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okio.ByteString.Companion.toByteString

internal data class StoredRelease(
    val highestRevision: Int,
    val verifiedManifest: ByteArray,
    val bytes: Map<String, ByteArray>,
    val resources: ReleaseResources,
    val content: ReleaseContent?,
    val protocol: Int = 1,
) {
    val notice: ReleaseHomeNotice? get() = resources.home
}

internal class ReleaseStore(
    private val directory: File,
    private val verifier: ReleaseVerifier,
    private val version: Int,
) {
    private val active = AtomicFile(File(directory, "active.json"))
    private val pending = AtomicFile(File(directory, "pending.json"))

    // A cold start can display the previous active revision offline. Pending
    // content must be confirmed by a fresh signed manifest before promotion.
    fun open(): StoredRelease? = read(active)
    fun readPending(): StoredRelease? = read(pending)

    fun promote(release: StoredRelease) {
        write(active, release)
        pending.delete()
    }

    fun discardPending() = pending.delete()
    fun stage(release: StoredRelease) = write(pending, release)

    // Periodic jobs may prepare confirmed content but must not replace the
    // active UI while the current foreground session is running.
    fun applyConfirmed(release: StoredRelease, staged: StoredRelease?, activate: Boolean) {
        if (activate) promote(release)
        else if (staged == null || staged.content != release.content || staged.protocol != release.protocol) {
            stage(release)
        }
    }

    private fun read(file: AtomicFile): StoredRelease? = runCatching {
        val obj = file.openRead().use { it.readBounded((ENVELOPE_BYTES + RESOURCE_BYTES) * 2 + 1024) }.jsonObject()
        val highest = obj.integer("highestRevision", 0, Int.MAX_VALUE.toLong()).toInt()
        val envelope = obj.string("envelope", ENVELOPE_BYTES * 2).decodeStrictBase64Url()
        val manifest = requireNotNull(verifier.read(envelope, version, requireFresh = false))
        val content = manifest.content
        val raw = obj["resources"] as? JsonObject
        require(!obj.containsKey("resources") || raw != null)
        val bytes = if (raw != null) {
            require(raw.keys.all { it in RESOURCE_PATHS })
            raw.keys.associateWith { path -> raw.string(path, HOME_BYTES * 2).decodeStrictBase64Url() }
        } else if (content != null && manifest.protocol == 1) {
            mapOf(HOME_PATH to obj.string("home", HOME_BYTES * 2).decodeStrictBase64Url())
        } else emptyMap()
        val resources = if (content != null) {
            require(highest == content.revision)
            requireNotNull(content.verifyResources(bytes))
        } else {
            require(bytes.isEmpty())
            ReleaseResources()
        }
        StoredRelease(highest, envelope, bytes, resources, content, manifest.protocol)
    }.getOrNull()

    private fun write(file: AtomicFile, release: StoredRelease) {
        val props = mutableMapOf<String, JsonElement>(
            "highestRevision" to JsonPrimitive(release.highestRevision),
            "envelope" to JsonPrimitive(release.verifiedManifest.toByteString().base64Url().trimEnd('=')),
        )
        props["resources"] = JsonObject(release.bytes.mapValues { (_, bytes) ->
            JsonPrimitive(bytes.toByteString().base64Url().trimEnd('='))
        })
        // Keep schema-1 files readable by the previously installed updater.
        if (release.protocol == 1) release.bytes[HOME_PATH]?.let { props["home"] = JsonPrimitive(it.toByteString().base64Url().trimEnd('=')) }
        if (!directory.isDirectory) require(directory.mkdirs())
        val stream = file.startWrite()
        try {
            stream.write(JsonObject(props).toString().toByteArray(Charsets.UTF_8))
            file.finishWrite(stream)
        } catch (failure: Exception) {
            file.failWrite(stream)
            throw failure
        }
    }
}

internal fun InputStream.readBounded(maximum: Int): ByteArray {
    val output = ByteArrayOutputStream(minOf(4096, maximum))
    val buffer = ByteArray(4096)
    while (true) {
        val count = read(buffer)
        if (count < 0) return output.toByteArray()
        require(count <= maximum - output.size())
        output.write(buffer, 0, count)
    }
}

internal enum class ContentDecision { KEEP, CLEAR, PROMOTE, STAGE }

internal fun decideContent(
    known: Int, active: Boolean, pending: Boolean, pendingMatches: Boolean, available: Int?,
): ContentDecision = when {
    available == null -> if (active || pending) ContentDecision.CLEAR else ContentDecision.KEEP
    available <= known -> ContentDecision.KEEP
    pendingMatches -> ContentDecision.PROMOTE
    else -> ContentDecision.STAGE
}

// A verified subset can be applied immediately on withdrawal, without activating
// pending bytes or rolling back to a previous publication.
internal fun decideBundle(active: StoredRelease?, pending: StoredRelease?, manifest: ReleaseManifest): ContentDecision {
    val known = active?.highestRevision ?: 0
    val available = manifest.content
    if ((active?.protocol == 2 || pending?.protocol == 2) && manifest.protocol != 2) return ContentDecision.KEEP
    if (manifest.protocol == 1) return decideContent(known, active?.content != null, pending != null,
        pending?.content != null && pending.content == available, available?.revision)
    // Version-targeted revisions include explicit tombstones, so an absent bundle
    // after a protocol-2 publication is not a valid reset of the revision floor.
    if (available == null) {
        if (active?.protocol == 2) return ContentDecision.KEEP
        return if (active?.content != null || pending != null) ContentDecision.CLEAR else ContentDecision.KEEP
    }
    if (available.revision < known) return ContentDecision.KEEP
    if (active?.protocol == 2 && active.content == available) return ContentDecision.KEEP
    val previous = active?.content?.files.orEmpty()
    // Signed per-resource tombstones preserve the floor even after withdrawal.
    val retired = active?.content?.withdrawn.orEmpty()
    val nextFiles = available.files.associateBy { it.path }
    for (old in previous) {
        val next = nextFiles[old.path]
        val removed = available.withdrawn[old.path]
        if (next != null) {
            if (next.revision < old.revision || next.revision == old.revision && next != old) return ContentDecision.KEEP
        } else if (removed == null || removed < old.revision) return ContentDecision.KEEP
    }
    for ((path, floor) in retired) {
        val next = nextFiles[path]
        val removed = available.withdrawn[path]
        if (next != null) {
            if (next.revision <= floor) return ContentDecision.KEEP
        } else if (removed == null || removed < floor) return ContentDecision.KEEP
    }
    if (available.files.isEmpty()) return ContentDecision.CLEAR
    if (pending?.protocol == 2 && pending.content == available) return ContentDecision.PROMOTE
    if (active != null && available.files.all { it in previous }) return ContentDecision.PROMOTE
    return ContentDecision.STAGE
}
