package com.example.fcc.agent

import android.util.AtomicFile
import java.io.File

internal fun isWithinWorkspace(root: File, candidate: File): Boolean = runCatching {
    val base = root.canonicalFile
    val path = candidate.canonicalFile
    path == base || path.path.startsWith(base.path + File.separator)
}.getOrDefault(false)

internal fun restoreWorkspaceCwd(root: File, state: File?): String {
    root.mkdirs()
    val restored = state?.let { runCatching { File(AtomicFile(it).readFully().toString(Charsets.UTF_8)) }.getOrNull() }
    return restored?.takeIf { it.isDirectory && isWithinWorkspace(root, it) }?.absolutePath
        ?: root.absolutePath
}

internal fun persistWorkspaceCwd(state: File?, cwd: File) {
    if (state == null) return
    runCatching {
        state.parentFile?.mkdirs()
        val file = AtomicFile(state)
        val stream = file.startWrite()
        try {
            stream.write(cwd.absolutePath.toByteArray(Charsets.UTF_8))
            file.finishWrite(stream)
        } catch (e: Exception) {
            file.failWrite(stream)
            throw e
        }
    }
}
