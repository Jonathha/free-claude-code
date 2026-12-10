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
            store.stage(StoredRelease(8, first, HOME, content.verifyHome(HOME), content))
            assertFalse(directory.resolve("active.json").exists())
            val promoted = ReleaseStore(directory, verifier, 132).open()
            assertEquals(8, promoted?.highestRevision)
            assertEquals("Novo no app", promoted?.notice?.title)
            val tombstone = envelope(
                """{"schema":1,"forVersionCode":132,"issuedAt":$NOW,"expiresAt":${NOW + 300},"apk":null,"content":null}""",
                key,
            )
            store.stage(StoredRelease(8, tombstone, null, null, null))
            assertNotNull(promoted?.notice)
            val cleared = ReleaseStore(directory, verifier, 132).open()
            assertNull(cleared?.notice)
            assertEquals(8, cleared?.highestRevision)
            assertNull(ReleaseStore(directory, verifier, 133).open())
        } finally { directory.deleteRecursively() }
    }

    @Test fun stageLogicClearsOnlyAnActiveRevisionAndPreventsOldReplay() {
        assertEquals(8, nextContentRevision(7, true, 8))
        assertNull(nextContentRevision(8, true, 7))
        assertNull(nextContentRevision(8, true, 8))
        assertEquals(8, nextContentRevision(8, true, null))
        assertNull(nextContentRevision(8, false, 8))
        assertNull(nextContentRevision(8, false, null))
        assertEquals(9, nextContentRevision(8, false, 9))
    }

    companion object {
        private const val NOW = 1_800_000_000L
        private val HOME = """{"schema":1,"title":"Novo no app","message":"Mais rápido.","tone":"info"}""".toByteArray()
        private fun encode(value: ByteArray): String = Base64.getUrlEncoder().withoutPadding().encodeToString(value)
        private fun payload(
            path: String = HOME_PATH,
            url: String = "/api/v1/files/8/home.json",
            home: ByteArray = HOME,
            apk: String = "null",
        ): String =
            """{"schema":1,"forVersionCode":132,"issuedAt":$NOW,"expiresAt":${NOW + 300},"apk":$apk,"content":{"revision":8,"mode":"notice","title":"Aviso","notes":"","files":[{"path":"$path","url":"$url","size":${home.size},"sha256":"${sha256(home)}"}]}}"""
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
