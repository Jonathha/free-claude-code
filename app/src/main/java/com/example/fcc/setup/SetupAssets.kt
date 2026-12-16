package com.example.fcc.setup

import android.content.res.AssetManager
import android.util.AtomicFile
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.InputStream
import java.security.MessageDigest

internal fun listSetupAssets(manager: AssetManager, root: String): List<String> {
    val paths = mutableListOf<String>()
    fun visit(path: String) {
        val children = manager.list(path) ?: error("Não foi possível ler os componentes do APK.")
        if (children.isEmpty()) {
            manager.open(path).use { }
            paths += path
        } else children.sorted().forEach { visit("$path/$it") }
    }
    visit(root)
    return paths
}

internal fun verifySetupDirectory(directory: File) {
    check(directory.isDirectory || directory.mkdirs()) { "Não foi possível preparar o armazenamento." }
    check(directory.canWrite()) { "Armazenamento sem permissão de escrita." }
}

internal suspend fun installSetupAssets(
    manager: AssetManager, root: File, entries: List<String>, onFile: suspend (Int) -> Unit,
) {
    val canonicalRoot = root.canonicalFile
    entries.forEachIndexed { index, path ->
        currentCoroutineContext().ensureActive()
        require(path.startsWith("fcc/"))
        val target = File(canonicalRoot, path.removePrefix("fcc/")).canonicalFile
        require(target.path.startsWith(canonicalRoot.path + File.separator))
        verifySetupDirectory(target.parentFile ?: error("Diretório inválido."))
        val expected = manager.open(path).use(::setupDigest)
        val atomic = AtomicFile(target)
        val installed = runCatching { atomic.openRead().use(::setupDigest) }.getOrNull()
        if (installed == null || !installed.contentEquals(expected)) {
            val output = atomic.startWrite()
            try {
                manager.open(path).use { it.copyTo(output, 16 * 1024) }
                atomic.finishWrite(output)
            } catch (error: Exception) {
                atomic.failWrite(output)
                throw error
            }
            check(atomic.openRead().use(::setupDigest).contentEquals(expected)) {
                "Falha ao verificar a integridade de um componente."
            }
        }
        onFile(index + 1)
    }
}

internal fun setupDigest(input: InputStream): ByteArray {
    val digest = MessageDigest.getInstance("SHA-256")
    val bytes = ByteArray(16 * 1024)
    while (true) {
        val count = input.read(bytes)
        if (count < 0) break
        digest.update(bytes, 0, count)
    }
    return digest.digest()
}
