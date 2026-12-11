package com.example.fcc.update

import java.nio.file.Files
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.Base64
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class ReleaseProtocolTest {
    private val key = KeyPairGenerator.getInstance("EC").apply {
        initialize(ECGenParameterSpec("secp256r1"))
    }.generateKeyPair()
    private val verifier = ReleaseVerifier(Base64.getEncoder().encodeToString(key.public.encoded))

    @Test fun acceptsFreshVersionBoundWorkerSignature() {
        val release = verifier.read(envelope(payload(), key), 132, NOW)
        assertEquals(8, release?.content?.revision)
        assertEquals("Novo no app", release?.content?.verifyHome(HOME)?.title)
        assertNull(release?.apk)
    }

    @Test fun rejectsUnsignedChangedInvalidVersionAndExpiredResponses() {
        val good = envelope(payload(), key)
        assertNull(verifier.read(good, 131, NOW))
        assertNull(verifier.read(good, 132, NOW + 302))
        assertNull(verifier.read(good, 132, NOW - 100))
        assertNotNull(verifier.read(good, 132, NOW + 302, requireFresh = false))
        assertNull(verifier.read("""{"payload":"x","signature":"x"}""".toByteArray(), 132, NOW))
        val altered = encode(payload().replace("Aviso", "Falso").toByteArray())
        val replaced = good.toString(Charsets.UTF_8).replace(encode(payload().toByteArray()), altered)
        assertNull(verifier.read(replaced.toByteArray(), 132, NOW))
        val otherKey = KeyPairGenerator.getInstance("EC").apply {
            initialize(ECGenParameterSpec("secp256r1"))
        }.generateKeyPair()
        assertNull(verifier.read(envelope(payload(), otherKey), 132, NOW))
    }

    @Test fun onlyAcceptsExactHomeFileAndValidData() {
        assertNull(verifier.read(envelope(payload(path = "MainActivity.kt"), key), 132, NOW))
        assertNull(verifier.read(envelope(payload(url = "/api/v1/files/7/home.json"), key), 132, NOW))
        assertNull(verifier.read(envelope(payload(url = "https://example.net/home.json"), key), 132, NOW))
        val changed = HOME.copyOf().also { it[10] = 0x20 }
        val release = requireNotNull(verifier.read(envelope(payload(), key), 132, NOW)?.content)
        assertNull(release.verifyHome(changed))
        val script = """{"schema":1,"title":"Novo no app","message":"teste","script":"code"}""".toByteArray()
        val parsed = requireNotNull(verifier.read(envelope(payload(home = script), key), 132, NOW)?.content)
        assertNull(parsed.verifyHome(script))
        val absentTone = """{"schema":1,"title":"Novo","message":"Oi"}""".toByteArray()
        val without = requireNotNull(verifier.read(envelope(payload(home = absentTone), key), 132, NOW)?.content)
        assertEquals("neutral", without.verifyHome(absentTone)?.tone)
    }

    @Test fun refusesUnapprovedApkHostsAndIgnoresDowngrades() {
        val approved = "https://github.com/Jonathha/fcc-releases/releases/download/v133/fcc.apk"
        fun apk(code: Int, url: String = approved) =
            """{"versionCode":$code,"versionName":"132","title":"Versão","notes":"","url":"$url","sha256":"${"0".repeat(64)}","size":2048}"""
        assertEquals(133, verifier.read(envelope(payload(apk = apk(133)), key), 132, NOW)?.apk?.versionCode)
        assertNull(verifier.read(envelope(payload(apk = apk(131)), key), 132, NOW)?.apk)
        assertNull(verifier.read(envelope(payload(apk = apk(133, "https://example.net/fcc.apk")), key), 132, NOW))
        assertNull(verifier.read(envelope(payload(apk = apk(133, "$approved?token=x")), key), 132, NOW))
        assertFalse("https://github.com/Jonathha/fcc-releases/releases/download/v133/fcc.zip".toHttpUrl().isApprovedApkUrl())
        assertTrue("https://release-assets.githubusercontent.com/path?ticket=123".toHttpUrl().isApprovedApkRedirect())
        assertFalse("https://release-assets.githubusercontent.com.example.net/path".toHttpUrl().isApprovedApkRedirect())
    }

    @Test fun stagedRevisionPromotesOnlyWhenStoreOpensAndSignedTombstoneClears() {
        val directory = Files.createTempDirectory("fcc-release-test").toFile()
        try {
            val store = ReleaseStore(directory, verifier, 132)
            val before = store.open()
            assertNull(before)
            val first = envelope(payload(), key)
            val content = requireNotNull(verifier.read(first, 132, NOW)?.content)
            store.stage(StoredRelease(8, first, mapOf(HOME_PATH to HOME), ReleaseResources(content.verifyHome(HOME)), content))
            assertFalse(directory.resolve("active.json").exists())
            val reopened = ReleaseStore(directory, verifier, 132)
            assertNull(reopened.open()) // No fresh manifest: pending must not activate.
            val staged = requireNotNull(reopened.readPending())
            assertEquals(8, staged.highestRevision)
            reopened.promote(staged)
            val promoted = reopened.open()
            assertEquals(8, promoted?.highestRevision)
            assertEquals("Novo no app", promoted?.notice?.title)
            val tombstone = envelope(
                """{"schema":1,"forVersionCode":132,"issuedAt":$NOW,"expiresAt":${NOW + 300},"apk":null,"content":null}""",
                key,
            )
            assertNotNull(promoted?.notice)
            reopened.promote(StoredRelease(8, tombstone, emptyMap(), ReleaseResources(), null))
            val cleared = ReleaseStore(directory, verifier, 132).open()
            assertNull(cleared?.notice)
            assertEquals(8, cleared?.highestRevision)
            assertNull(ReleaseStore(directory, verifier, 133).open())
        } finally { directory.deleteRecursively() }
    }

    @Test fun offlineColdStartAndCorruptedPendingPreserveTheActiveRevision() {
        val directory = Files.createTempDirectory("fcc-release-offline").toFile()
        try {
            val store = ReleaseStore(directory, verifier, 132)
            val first = envelope(payload(), key)
            val old = requireNotNull(verifier.read(first, 132, NOW)?.content)
            store.promote(StoredRelease(8, first, mapOf(HOME_PATH to HOME), ReleaseResources(old.verifyHome(HOME)), old))
            val fresh = envelope(payload(revision = 10), key)
            val next = requireNotNull(verifier.read(fresh, 132, NOW)?.content)
            store.stage(StoredRelease(10, fresh, mapOf(HOME_PATH to HOME), ReleaseResources(next.verifyHome(HOME)), next))
            assertEquals(8, ReleaseStore(directory, verifier, 132).open()?.highestRevision)
            assertEquals(10, store.readPending()?.highestRevision)
            val broken = HOME.copyOf().also { it[0] = 0x20 }
            store.stage(StoredRelease(10, fresh, mapOf(HOME_PATH to broken), ReleaseResources(), next))
            assertNull(store.readPending())
            assertEquals(8, store.open()?.highestRevision)
            store.discardPending()
            assertEquals(8, store.open()?.highestRevision)
        } finally { directory.deleteRecursively() }
    }

    @Test fun stagedContentRequiresFreshConfirmationAndKeepsAppliedRevisionFloor() {
        assertEquals(ContentDecision.STAGE, decideContent(7, true, false, false, 8))
        assertEquals(ContentDecision.PROMOTE, decideContent(7, true, true, true, 8))
        assertEquals(ContentDecision.STAGE, decideContent(7, true, true, false, 10))
        assertEquals(ContentDecision.KEEP, decideContent(8, true, true, false, 7))
        assertEquals(ContentDecision.KEEP, decideContent(8, true, true, false, 8))
        assertEquals(ContentDecision.CLEAR, decideContent(8, true, false, false, null))
        assertEquals(ContentDecision.CLEAR, decideContent(0, false, true, false, null))
        assertEquals(ContentDecision.KEEP, decideContent(8, false, false, false, 8))
        assertEquals(ContentDecision.KEEP, decideContent(8, false, false, false, null))
        assertEquals(ContentDecision.STAGE, decideContent(8, false, false, false, 9))
    }

    @Test fun apkSignerIsOptionalForOldServersAndValidatedWhenProvided() {
        val url = "https://github.com/Jonathha/fcc-releases/releases/download/v133/fcc.apk"
        val legacy = """{"versionCode":133,"versionName":"133","title":"Novo","notes":"","url":"$url","sha256":"${"0".repeat(64)}","size":2048}"""
        assertNull(verifier.read(envelope(payload(apk = legacy), key), 132, NOW)?.apk?.signerSha256)
        val signer = "a".repeat(64)
        val newer = legacy.dropLast(1) + ""","signerSha256":"$signer"}"""
        assertEquals(signer, verifier.read(envelope(payload(apk = newer), key), 132, NOW)?.apk?.signerSha256)
        assertNull(verifier.read(envelope(payload(apk = newer.replace(signer, "wrong")), key), 132, NOW))
    }

    @Test fun versionTwoResourcesAreValidatedAsOneBatch() {
        val appearance = """{"schema":1,"welcome":"Olá","spacingDp":20}""".toByteArray()
        val commit = "a".repeat(40)
        val homeUrl = "https://raw.githubusercontent.com/Jonathha/free-claude-code/$commit/$HOME_PATH"
        val interfaceUrl = "https://raw.githubusercontent.com/Jonathha/free-claude-code/$commit/$INTERFACE_PATH"
        val json = payload().replace("\"schema\":1", "\"schema\":2")
            .replace("\"url\":\"/api/v1/files/8/home.json\"", "\"url\":\"$homeUrl\",\"commit\":\"$commit\"")
            .replace("\"size\":${HOME.size},", "\"revision\":8,\"size\":${HOME.size},")
            .replace("}]}}", """},{"path":"updates/interface.json","revision":7,"commit":"$commit","url":"$interfaceUrl","size":${appearance.size},"sha256":"${sha256(appearance)}"}],"withdrawn":[]}}""")
        val manifest = requireNotNull(verifier.read(envelope(json, key), 132, NOW))
        val bundle = requireNotNull(manifest.content)
        val bytes = mapOf(HOME_PATH to HOME, INTERFACE_PATH to appearance)
        val verified = requireNotNull(bundle.verifyResources(bytes))
        assertEquals(20, verified.appearance?.spacingDp)
        assertEquals("Olá", verified.appearance?.welcome)
        assertNull(bundle.verifyResources(mapOf(HOME_PATH to HOME)))
        assertNull(bundle.verifyResources(bytes + (INTERFACE_PATH to "bad".toByteArray())))
        assertNull(verifier.read(envelope(json.replace("updates/interface.json", "updates/home.json"), key), 132, NOW))
        assertNull(verifier.read(envelope(json.replace("raw.githubusercontent.com", "example.com"), key), 132, NOW))
        assertNull(verifier.read(envelope(json.replace(homeUrl, "https://raw.githubusercontent.com/Jonathha/other/$commit/$HOME_PATH"), key), 132, NOW))
        assertNull(verifier.read(envelope(json.replace("\"commit\":\"$commit\"", "\"commit\":\"not-a-commit\""), key), 132, NOW))
        val directory = Files.createTempDirectory("fcc-bundle").toFile()
        try {
            val store = ReleaseStore(directory, verifier, 132)
            val pending = StoredRelease(8, envelope(json, key), bytes, verified, bundle, 2)
            store.stage(pending)
            assertNull(store.open())
            assertEquals(ContentDecision.PROMOTE, decideBundle(null, store.readPending(), manifest))
            store.promote(requireNotNull(store.readPending()))
            val active = requireNotNull(store.open())
            assertEquals(20, active.resources.appearance?.spacingDp)
            assertEquals(ContentDecision.KEEP, decideBundle(active, null, manifest))
            val removed = manifest.copy(content = bundle.copy(files = bundle.files.filter { it.path == HOME_PATH },
                withdrawn = mapOf(INTERFACE_PATH to 7)))
            assertEquals(ContentDecision.PROMOTE, decideBundle(active, null, removed))
            val legacy = requireNotNull(verifier.read(envelope(payload(), key), 132, NOW))
            assertEquals(ContentDecision.KEEP, decideBundle(active, null, legacy))
            assertEquals(ContentDecision.KEEP, decideBundle(null, pending, legacy))
            val downgraded = manifest.copy(content = bundle.copy(files = bundle.files.map {
                if (it.path == HOME_PATH) it.copy(revision = 7) else it
            }))
            assertEquals(ContentDecision.KEEP, decideBundle(active, null, downgraded))
            val cleared = manifest.copy(content = bundle.copy(files = emptyList(), mode = "silent",
                withdrawn = mapOf(HOME_PATH to 8, INTERFACE_PATH to 7)))
            assertEquals(ContentDecision.CLEAR, decideBundle(active, null, cleared))
            val retired = active.copy(content = removed.content, bytes = mapOf(HOME_PATH to HOME))
            assertEquals(ContentDecision.KEEP, decideBundle(retired, null, manifest))
            assertEquals(ContentDecision.KEEP, decideBundle(active, null, manifest.copy(content = bundle.copy(
                files = bundle.files.filter { it.path == HOME_PATH }))))
            val newInterface = bundle.files.single { it.path == INTERFACE_PATH }.copy(
                revision = 9)
            val republished = manifest.copy(content = bundle.copy(revision = 9,
                files = bundle.files.filter { it.path == HOME_PATH } + newInterface))
            assertEquals(ContentDecision.STAGE, decideBundle(retired, null, republished))
            assertEquals(ContentDecision.KEEP, decideBundle(active, null, manifest.copy(content = null)))
        } finally { directory.deleteRecursively() }
    }

    @Test fun periodicCheckCannotActivatePreparedContentBeforeColdOpening() {
        val directory = Files.createTempDirectory("fcc-background").toFile()
        try {
            val store = ReleaseStore(directory, verifier, 132)
            val first = envelope(payload(), key)
            val old = requireNotNull(verifier.read(first, 132, NOW)?.content)
            val active = StoredRelease(8, first, mapOf(HOME_PATH to HOME), ReleaseResources(old.verifyHome(HOME)), old)
            store.promote(active)
            val fresh = envelope(payload(revision = 10), key)
            val next = requireNotNull(verifier.read(fresh, 132, NOW)?.content)
            val prepared = StoredRelease(10, fresh, mapOf(HOME_PATH to HOME), ReleaseResources(next.verifyHome(HOME)), next)
            store.stage(prepared)
            store.applyConfirmed(prepared, store.readPending(), activate = false)
            assertEquals(8, store.open()?.highestRevision)
            assertEquals(10, store.readPending()?.highestRevision)
            // A later cold opening can promote only the freshly confirmed bundle.
            store.applyConfirmed(prepared, store.readPending(), activate = true)
            assertEquals(10, store.open()?.highestRevision)
            assertNull(store.readPending())
            val tombstone = envelope("""{"schema":1,"forVersionCode":132,"issuedAt":$NOW,"expiresAt":${NOW+300},"apk":null,"content":null}""", key)
            val cleared = StoredRelease(10, tombstone, emptyMap(), ReleaseResources(), null)
            store.applyConfirmed(cleared, null, activate = false)
            assertNotNull(store.open()?.notice)
            assertNull(store.readPending()?.notice)
            store.applyConfirmed(cleared, store.readPending(), activate = true)
            assertNull(store.open()?.notice)
            assertEquals(10, store.open()?.highestRevision)
        } finally { directory.deleteRecursively() }
    }

    companion object {
        private const val NOW = 1_800_000_000L
        private val HOME = """{"schema":1,"title":"Novo no app","message":"Mais rápido.","tone":"info"}""".toByteArray()
        private fun encode(value: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(value)
        private fun payload(
            path: String = HOME_PATH,
            revision: Int = 8,
            url: String = "/api/v1/files/$revision/home.json",
            home: ByteArray = HOME,
            apk: String = "null",
        ): String =
            """{"schema":1,"forVersionCode":132,"issuedAt":$NOW,"expiresAt":${NOW + 300},"apk":$apk,"content":{"revision":$revision,"mode":"notice","title":"Aviso","notes":"","files":[{"path":"$path","url":"$url","size":${home.size},"sha256":"${sha256(home)}"}]}}"""
        private fun envelope(payload: String, key: KeyPair): ByteArray {
            val bytes = payload.toByteArray(Charsets.UTF_8)
            val der = Signature.getInstance("SHA256withECDSA").run { initSign(key.private); update(bytes); sign() }
            var offset = 2
            fun integer(): ByteArray {
                require(der[offset++].toInt() == 2)
                val count = der[offset++].toInt()
                val value = der.copyOfRange(offset, offset + count).takeLast(32).toByteArray()
                offset += count
                return ByteArray(32 - value.size) + value
            }
            return """{"payload":"${encode(bytes)}","signature":"${encode(integer() + integer())}"}""".toByteArray()
        }
    }
}
