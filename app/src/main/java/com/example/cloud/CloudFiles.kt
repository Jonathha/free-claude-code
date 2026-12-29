package com.example.cloud

import android.content.pm.PackageManager
import android.os.Build
import android.os.Process
import android.util.Base64
import com.example.BuildConfig
import com.example.fcc.update.verifyCloudEnvelope
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.security.Signature
import java.security.cert.CertificateFactory
import java.util.zip.ZipFile

internal fun File.digest(): String {
    val sha = MessageDigest.getInstance("SHA-256")
    inputStream().buffered().use { input ->
        val buf = ByteArray(65536)
        while (true) {
            val n = input.read(buf)
            if (n == -1) break
            sha.update(buf, 0, n)
        }
    }
    return sha.digest().joinToString("") { "%02x".format(it) }
}

internal data class CloudPart(val name: String, val hash: String, val size: Long) {
    fun file(root: File) = File(root, "$hash.zip")
    fun valid(root: File): Boolean {
        val file = file(root)
        return file.isFile && file.length() == size && file.digest() == hash
    }
}

@Suppress("DEPRECATION")
private fun verifiedBuild(proof: JSONObject): JSONObject {
    val context = CloudRuntime.app
    val info = context.packageManager.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
    val certificate = requireNotNull(info.signatures).single().toByteArray()
    val key = CertificateFactory.getInstance("X.509").generateCertificate(certificate.inputStream()).publicKey
    val payload = Base64.decode(proof.getString("payload"), Base64.URL_SAFE)
    val signature = Signature.getInstance("SHA256withRSA")
    signature.initVerify(key)
    signature.update("FCC-build-v1\n".toByteArray())
    signature.update(payload)
    require(signature.verify(Base64.decode(proof.getString("signature"), Base64.URL_SAFE)))
    return JSONObject(String(payload, Charsets.UTF_8))
}

internal class CloudOffer(val bytes: ByteArray, hash: String, nonce: String? = null) {
    private val body = JSONObject(String(verifyCloudEnvelope(BuildConfig.FCC_UPDATE_PUBLIC_KEY, bytes), Charsets.UTF_8))
    private val data = body.optJSONObject("proof")?.let(::verifiedBuild)
    val removed = body.getBoolean("removed")
    val revision = data?.getLong("rev") ?: 0L
    val abi = Build.SUPPORTED_ABIS.first { it in setOf("arm64-v8a","armeabi-v7a","x86_64") && it.contains("64") == Process.is64Bit() }
    val parts: List<CloudPart>
    init {
        require(body.getString("kind") == "fcc-cloud-v1" && body.getInt("code") == BuildConfig.VERSION_CODE)
        require(body.getString("hash") == hash && (nonce == null || body.getString("nonce") == nonce))
        if (data == null) {
            parts = emptyList()
        } else {
            require(!removed && revision > 0 && data.getString("hash") == hash)
            require(data.getInt("code") == BuildConfig.VERSION_CODE && data.getString("kind") == "fcc-cloud-v1")
            parts = listOf("code", "assets", abi).map { name ->
                val spec = data.getJSONObject("files").getJSONArray(name)
                val digest = spec.getString(0)
                val size = spec.getLong(1)
                require(digest.matches(Regex("[a-f0-9]{64}")) && size in 1L..95_000_000L)
                CloudPart(name, digest, size)
            }
        }
    }

    fun prepare(root: File): File {
        require(parts.size == 3 && parts.all { it.valid(root) })
        val native = File(root, "native-" + parts.last().hash)
        check(native.isDirectory || native.mkdir())
        ZipFile(parts.last().file(root)).use { zip ->
            val sums = zip.getInputStream(zip.getEntry("checksums.json")).bufferedReader().use { JSONObject(it.readText()) }
            for (entry in zip.entries().asSequence()) {
                if (entry.name == "checksums.json") continue
                val name = entry.name.removePrefix("lib/$abi/")
                require(entry.name == "lib/$abi/$name" && name.matches(Regex("lib[a-zA-Z0-9_.+-]+\\.so")))
                val target = File(native, name)
                val expected = sums.getString(entry.name)
                if (target.isFile && target.canExecute() && target.digest() == expected) continue
                val tmp = File.createTempFile("lib", ".tmp", native)
                try {
                    zip.getInputStream(entry).use { src -> tmp.outputStream().use { src.copyTo(it) } }
                    check(tmp.digest() == expected && tmp.setExecutable(true, true) && tmp.setReadOnly() && tmp.renameTo(target))
                } finally { tmp.delete() }
            }
        }
        return native
    }
}
