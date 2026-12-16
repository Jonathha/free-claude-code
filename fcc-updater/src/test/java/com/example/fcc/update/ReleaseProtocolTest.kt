package com.example.fcc.update

import java.net.InetAddress
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import java.util.Base64
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Test

class ReleaseProtocolTest {
    private val key = KeyPairGenerator.getInstance("EC").apply {
        initialize(ECGenParameterSpec("secp256r1"))
    }.generateKeyPair()
    private val origin = "https://fcc-releases.example.test".toHttpUrl()
    private val verifier = ReleaseVerifier(Base64.getEncoder().encodeToString(key.public.encoded), origin)

    @Test fun acceptsOnlyFreshSignedApkOffersForThisInstalledVersion() {
        val release = requireNotNull(verifier.read(envelope(payload()), 132, NOW))
        assertEquals(133, release.apk?.versionCode)
        assertEquals("1.1", release.apk?.versionName)
        assertEquals("d".repeat(64), release.apk?.sha256)
        assertNull(verifier.read(envelope(payload()), 131, NOW))
        assertNull(verifier.read(envelope(payload()), 132, NOW + 302))
        assertNotNull(verifier.read(envelope(payload()), 132, NOW + 302, requireFresh = false))
    }

    @Test fun rejectsInvalidSignatureTargetContentAndDownloadOrigins() {
        val valid = envelope(payload())
        assertNotNull(verifier.read(valid, 132, NOW))
        assertNull(verifier.read(envelope(payload().replace("fcc-releases.example.test", "evil.test")), 132, NOW))
        assertNull(verifier.read(envelope(payload().replace("\"content\":null", "\"content\":{}")), 132, NOW))
        assertNull(verifier.read(envelope(payload().replace("/133/", "/134/")), 132, NOW))
        val otherKey = KeyPairGenerator.getInstance("EC").apply {
            initialize(ECGenParameterSpec("secp256r1"))
        }.generateKeyPair()
        assertNull(verifier.read(envelope(payload(), otherKey), 132, NOW))
        assertNull(verifier.read("{\"payload\":\"x\",\"signature\":\"x\"}".toByteArray(), 132, NOW))
    }

    @Test fun permitsTheLegacyGithubAssetWhileRestrictingItsRepositoryAndSuffix() {
        val legacy = ReleaseVerifier(Base64.getEncoder().encodeToString(key.public.encoded))
        val url = "https://github.com/Jonathha/fcc-releases/releases/download/v133/app.apk"
        assertNotNull(legacy.read(envelope(payload(url)), 132, NOW)?.apk)
        assertNull(legacy.read(envelope(payload("https://github.com/other/releases/download/v133/app.apk")), 132, NOW))
        assertNull(legacy.read(envelope(payload("https://github.com/Jonathha/fcc-releases/releases/download/v133/app.zip")), 132, NOW))
        assertNull("https://release-assets.githubusercontent.com.example.test/path".toHttpUrl().takeIf { it.isApprovedApkRedirect() })
    }

    @Test fun permitsPublicDirectUrlsOnlyInSignedV4OffersWithCertificate() {
        val public = "https://cdn.downloads-fcc.org/files/app?download=1"
        val raw = payload(public).replace("\"schema\":2", "\"schema\":4")
        val apk = requireNotNull(verifier.read(envelope(raw), 132, NOW)?.apk)
        assertTrue(apk.directDownload)
        assertEquals(public, apk.url.toString())
        assertNull(verifier.read(envelope(payload(public)), 132, NOW))
        assertNull(verifier.read(envelope(raw.replace(Regex(",\"signerSha256\":\"[a-f0-9]+\""), "")), 132, NOW))
        for (unsafe in listOf("http://downloads-fcc.org/app.apk", "https://127.0.0.1/app.apk",
            "https://files.home.arpa/app.apk", "https://user:pass@downloads-fcc.org/app.apk",
            "https://downloads-fcc.org:8080/app.apk", "https://downloads-fcc.org/app.apk#section")) {
            assertNull(unsafe, verifier.read(envelope(raw.replace(public, unsafe)), 132, NOW))
        }
        val cached = requireNotNull(verifier.read(envelope(payload().replace("\"schema\":2", "\"schema\":4")), 132, NOW)?.apk)
        assertFalse(cached.directDownload)
    }

    @Test fun keepsDirectDownloadDnsOnPublicAddresses() {
        for (address in listOf("127.0.0.1", "10.1.1.1", "169.254.169.254", "100.64.0.1",
            "192.168.1.1", "192.0.2.2", "::1", "fd00::1", "fe80::1", "2001:db8::1")) {
            assertFalse(address, InetAddress.getByName(address).isPublicDownloadAddress())
        }
        assertTrue(InetAddress.getByName("8.8.8.8").isPublicDownloadAddress())
        assertTrue(InetAddress.getByName("2606:4700:4700::1111").isPublicDownloadAddress())
    }

    private fun payload(url: String = "${origin.toString().trimEnd('/')}/api/v1/apk/133/${"d".repeat(64)}") =
        """{"schema":2,"forVersionCode":132,"issuedAt":$NOW,"expiresAt":${NOW + 300},"apk":{"versionCode":133,"versionName":"1.1","title":"Atualização","notes":"","url":"$url","sha256":"${"d".repeat(64)}","size":1024,"signerSha256":"${"c".repeat(64)}"},"content":null}"""

    private fun envelope(payload: String, signingKey: KeyPair = key): ByteArray {
        val bytes = payload.toByteArray()
        val signature = Signature.getInstance("SHA256withECDSA").run {
            initSign(signingKey.private)
            update(bytes)
            sign().toRawEcdsa()
        }
        val encoder = Base64.getUrlEncoder().withoutPadding()
        return """{"payload":"${encoder.encodeToString(bytes)}","signature":"${encoder.encodeToString(signature)}"}""".toByteArray()
    }

    private fun ByteArray.toRawEcdsa(): ByteArray {
        var offset = 2
        fun readInteger(): ByteArray {
            require(this[offset++].toInt() == 2)
            val length = this[offset++].toInt() and 0xff
            var start = offset
            while (start < offset + length - 1 && this[start] == 0.toByte()) start++
            val value = copyOfRange(start, offset + length)
            offset += length
            return ByteArray(32).also { value.copyInto(it, 32 - value.size) }
        }
        return readInteger() + readInteger()
    }

    private companion object {
        const val NOW = 1_700_000_000L
    }
}
