package com.example.fcc.agent

import android.system.Os
import android.system.OsConstants
import java.io.File

/** Existing files are replaced using a synced temporary sibling; new files are created exclusively. */
internal fun replaceWorkspaceBytes(target: File, bytes: ByteArray, expected: ByteArray?) {
    val parent = requireNotNull(target.parentFile)
    check(parent.isDirectory || parent.mkdirs()) { "Não foi possível criar o diretório." }
    if (expected == null) {
        createWorkspaceBytes(target, bytes)
        return
    }
    val tmp = File.createTempFile(".fcc-edit-", ".tmp", parent)
    try {
        tmp.outputStream().use { stream ->
            stream.write(bytes)
            stream.fd.sync()
        }
        Os.chmod(tmp.path, Os.stat(target.path).st_mode and 511)
        check(target.isFile && target.readBytes().contentEquals(expected)) { "Arquivo alterado durante a edição. Leia novamente." }
        Os.rename(tmp.path, target.path)
    } finally {
        tmp.delete()
    }
}

private fun createWorkspaceBytes(target: File, bytes: ByteArray) {
    // Android app domains cannot create hard links. O_EXCL protects existing files.
    val fd = Os.open(target.path, OsConstants.O_WRONLY or OsConstants.O_CREAT or
        OsConstants.O_EXCL or OsConstants.O_NOFOLLOW or OsConstants.O_CLOEXEC, 384)
    var failure: Exception? = null
    try {
        var offset = 0
        while (offset < bytes.size) {
            val written = Os.write(fd, bytes, offset, bytes.size - offset)
            check(written > 0) { "Gravação incompleta." }
            offset += written
        }
        Os.fsync(fd)
    } catch (error: Exception) {
        failure = error
        // Attempt cleanup only while the destination identifies the created file.
        runCatching {
            val opened = Os.fstat(fd)
            val current = Os.lstat(target.path)
            if (opened.st_dev == current.st_dev && opened.st_ino == current.st_ino)
                Os.remove(target.path)
        }.exceptionOrNull()?.let { if (it !== error) error.addSuppressed(it) }
        throw error
    } finally {
        try {
            Os.close(fd)
        } catch (closeError: Exception) {
            val primary = failure
            if (primary == null) throw closeError
            if (primary !== closeError) primary.addSuppressed(closeError)
        }
    }
}
