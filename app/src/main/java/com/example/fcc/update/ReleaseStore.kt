package com.example.fcc.update

import android.util.AtomicFile
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import okio.ByteString.Companion.toByteString

internal data class StoredRelease(
    val highestRevision: Int,
    val verifiedManifest: ByteArray,
    val home: ByteArray?,
    val notice: ReleaseHomeNotice?,
    val content: ReleaseContent?,
)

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

    private fun read(file: AtomicFile): StoredRelease? = runCatching {
        val obj = file.openRead().use { it.readBounded((ENVELOPE_BYTES + HOME_BYTES) * 2 + 1024) }.jsonObject()
        val highest = obj.integer("highestRevision", 0, Int.MAX_VALUE.toLong()).toInt()
        val envelope = obj.string("envelope", ENVELOPE_BYTES * 2).decodeStrictBase64Url()
        val manifest = requireNotNull(verifier.read(envelope, version, requireFresh = false))
        val content = manifest.content
        val home = if (content != null) obj.string("home", HOME_BYTES * 2).decodeStrictBase64Url() else null
        val notice = if (content != null) {
            require(highest == content.revision)
            requireNotNull(content.verifyHome(requireNotNull(home)))
        } else null
        StoredRelease(highest, envelope, home, notice, content)
    }.getOrNull()

    private fun write(file: AtomicFile, release: StoredRelease) {
        val props = mutableMapOf(
            "highestRevision" to JsonPrimitive(release.highestRevision),
            "envelope" to JsonPrimitive(release.verifiedManifest.toByteString().base64Url().trimEnd('=')),
        )
        release.home?.let { props["home"] = JsonPrimitive(it.toByteString().base64Url().trimEnd('=')) }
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
