package com.example.fcc

import java.io.File

/** Do not traverse symlinks when removing a conversation workspace. */
internal fun deleteAgentWorkspaceTree(file: File): Boolean {
    if (file.canonicalFile != file.absoluteFile) return file.delete()
    if (!file.exists()) return true
    if (file.isDirectory) {
        val children = file.listFiles() ?: return false
        var success = true
        for (child in children) {
            if (!deleteAgentWorkspaceTree(child)) success = false
        }
        if (!success) return false
    }
    return file.delete()
}
