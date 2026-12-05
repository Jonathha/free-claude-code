package com.example.fcc.agent

import android.system.Os
import java.io.File

/** A temporary sibling keeps the original intact if the write or validation fails. */
internal fun replaceWorkspaceBytes(target: File, bytes: ByteArray, expected: ByteArray?) {
    val parent = requireNotNull(target.parentFile)
    check(parent.isDirectory || parent.mkdirs()) { "Não foi possível criar o diretório." }
    val tmp = File.createTempFile(".fcc-edit-", ".tmp", parent)
    try {
        if (expected != null) Os.chmod(tmp.path, Os.stat(target.path).st_mode and 511)
        tmp.outputStream().use { stream ->
            stream.write(bytes)
            stream.fd.sync()
        }
        if (expected != null) {
            check(target.isFile && target.readBytes().contentEquals(expected)) { "Arquivo alterado durante a edição. Leia novamente." }
            Os.rename(tmp.path, target.path)
        } else {
            // Link is atomic and fails if another writer created the destination.
            Os.link(tmp.path, target.path)
        }
    } finally {
        tmp.delete()
    }
}
