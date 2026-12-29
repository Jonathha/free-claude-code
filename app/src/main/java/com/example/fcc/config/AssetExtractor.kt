package com.example.fcc.config

import com.example.cloud.CloudRuntime
import android.content.Context
import java.io.File

class AssetExtractor(private val context: Context) {

    internal val gitRuntime = com.example.fcc.terminal.BundledGitRuntime(context)
    val fccHomeDir: File = File(context.filesDir, "fcc")
    val adminStaticDir: File = File(fccHomeDir, "admin_static")
    val workspaceDir: File = File(context.filesDir, "workspace")
    private val adminFragments = AdminAssetFragments(context.assets)

    fun ensureExtracted() {
        workspaceDir.mkdirs()
        fccHomeDir.mkdirs()
        copyAssetTree("fcc", fccHomeDir)
    }

    fun readAssetText(relativePath: String): String? {
        if (relativePath == "admin_static/index.html") return adminFragments.html
        val localFile = File(fccHomeDir, relativePath)
        if (localFile.isFile && !CloudRuntime.hasAsset("fcc/$relativePath")) {
            return runCatching { localFile.readText(Charsets.UTF_8) }.getOrNull()
        }
        return runCatching {
            CloudRuntime.open(context.assets, "fcc/$relativePath").bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrNull()
    }

    fun readAdminStaticBytes(filename: String): ByteArray? {
        val clean = filename.trimStart('/')
        if (clean.split('/').any { it == "." || it == ".." || it.isEmpty() }) return null
        if (clean == "session_layout.css") return adminFragments.sessionLayout?.toByteArray(Charsets.UTF_8)
        val assetPath = if (clean == "app-icon.svg") "fcc/app-icon.svg" else "fcc/admin_static/$clean"
        return runCatching {
            CloudRuntime.open(context.assets, assetPath).use { it.readBytes() }
        }.getOrNull()
    }

    private fun copyAssetTree(assetPath: String, destDir: File) {
        val entries = runCatching { context.assets.list(assetPath) }.getOrNull() ?: return
        if (entries.isEmpty()) {
            // It's a file
            if (!destDir.exists() || destDir.length() == 0L) {
                destDir.parentFile?.mkdirs()
                runCatching {
                    CloudRuntime.open(context.assets, assetPath).use { input ->
                        destDir.outputStream().use { output -> input.copyTo(output) }
                    }
                }
            }
            return
        }
        destDir.mkdirs()
        for (entry in entries) {
            copyAssetTree("$assetPath/$entry", File(destDir, entry))
        }
    }
}
