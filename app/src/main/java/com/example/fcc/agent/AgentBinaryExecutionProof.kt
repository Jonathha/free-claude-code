package com.example.fcc.agent

import android.content.Context
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.DataInputStream
import java.io.File
import java.security.MessageDigest

internal data class AgentBinaryExecutionProofResult(
    val exitCode: Int,
    val stdout: String,
    val stderr: String,
    val binaryPath: String,
    val sourceSha256: String,
    val copiedSha256: String,
    val blockedByPolicy: Boolean = false,
)

internal class AgentBinaryExecutionProof(
    context: Context,
    private val credentialsPresent: () -> Boolean,
) {
    private val filesDir = context.filesDir
    private val directory = File(filesDir, "arm64-exec-proof")
    private val binary = File(directory, "toybox")
    private val source = File("/system/bin/toybox")

    suspend fun execute(): AgentBinaryExecutionProofResult = withContext(Dispatchers.IO) {
        if (runCatching { credentialsPresent() }.getOrDefault(true)) {
            return@withContext failure(
                exitCode = 126,
                message = "Prova bloqueada enquanto houver credenciais salvas; o binário executaria com o mesmo UID do app.",
                blocked = true,
            )
        }
        if (!Build.SUPPORTED_ABIS.contains("arm64-v8a")) {
            return@withContext failure(95, "Este dispositivo não informa suporte a ARM64.")
        }
        if (!source.isFile || !source.canRead() || !isArm64Elf(source)) {
            return@withContext failure(1, "O binário ARM64 /system/bin/toybox não está disponível.")
        }

        runCatching {
            if (!directory.exists() && !directory.mkdirs()) {
                return@withContext failure(1, "Não foi possível criar a pasta privada da prova.")
            }
            val expectedDirectory = File(filesDir.canonicalFile, "arm64-exec-proof").absolutePath
            if (directory.canonicalPath != expectedDirectory) {
                return@withContext failure(1, "A pasta da prova não corresponde ao caminho privado esperado.")
            }
            if (binary.exists() && !binary.delete()) {
                return@withContext failure(1, "Não foi possível substituir a cópia anterior do toybox.")
            }
            if (!binary.createNewFile()) {
                return@withContext failure(1, "Não foi possível criar o arquivo privado da prova.")
            }

            val sourceHash = source.sha256()
            source.inputStream().buffered().use { input ->
                binary.outputStream().buffered().use { output -> input.copyTo(output) }
            }
            val copiedHash = binary.sha256()
            if (sourceHash != copiedHash) {
                return@withContext failure(
                    1,
                    "O SHA-256 da cópia não corresponde ao binário do Android.",
                    binary.absolutePath,
                    sourceHash,
                    copiedHash,
                )
            }
            if (!binary.setExecutable(true, true)) {
                return@withContext failure(1, "Não foi possível conceder execução ao arquivo privado.", binary.absolutePath, sourceHash, copiedHash)
            }

            val process = ProcessBuilder(binary.absolutePath, "echo", PROOF_OUTPUT)
                .directory(directory)
                .redirectErrorStream(true)
                .start()
            val stdout = process.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText().trim() }
            val exitCode = process.waitFor()
            AgentBinaryExecutionProofResult(
                exitCode = exitCode,
                stdout = stdout,
                stderr = if (exitCode == 0 && stdout == PROOF_OUTPUT) "" else "A saída executada não corresponde à prova esperada.",
                binaryPath = binary.absolutePath,
                sourceSha256 = sourceHash,
                copiedSha256 = copiedHash,
            )
        }.getOrElse { error ->
            failure(1, "Falha na prova do binário ARM64: ${error.message ?: error.javaClass.simpleName}", binary.absolutePath)
        }
    }

    private fun failure(
        exitCode: Int,
        message: String,
        path: String = "",
        sourceHash: String = "",
        copiedHash: String = "",
        blocked: Boolean = false,
    ) = AgentBinaryExecutionProofResult(
        exitCode = exitCode,
        stdout = "",
        stderr = message,
        binaryPath = path,
        sourceSha256 = sourceHash,
        copiedSha256 = copiedHash,
        blockedByPolicy = blocked,
    )

    private fun isArm64Elf(file: File): Boolean = runCatching {
        val header = ByteArray(20)
        DataInputStream(file.inputStream().buffered()).use { it.readFully(header) }
        val machine = (header[18].toInt() and 0xff) or ((header[19].toInt() and 0xff) shl 8)
        header[0] == 0x7f.toByte() && header[1] == 'E'.code.toByte() &&
            header[2] == 'L'.code.toByte() && header[3] == 'F'.code.toByte() &&
            header[4] == 2.toByte() && header[5] == 1.toByte() && machine == 183
    }.getOrDefault(false)

    private fun File.sha256(): String {
        val digest = MessageDigest.getInstance("SHA-256")
        inputStream().buffered().use { input ->
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val count = input.read(buffer)
                if (count < 0) break
                digest.update(buffer, 0, count)
            }
        }
        val hex = "0123456789abcdef"
        val hash = digest.digest()
        return buildString(hash.size * 2) {
            hash.forEach { byte ->
                val value = byte.toInt() and 0xff
                append(hex[value ushr 4])
                append(hex[value and 0x0f])
            }
        }
    }

    private companion object {
        const val PROOF_OUTPUT = "FCC_ARM64_EXEC_OK"
    }
}
