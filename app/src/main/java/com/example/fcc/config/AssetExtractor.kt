package com.example.fcc.config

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
        if (localFile.isFile) {
            return runCatching { localFile.readText(Charsets.UTF_8) }.getOrNull()
        }
        return runCatching {
            context.assets.open("fcc/$relativePath").bufferedReader(Charsets.UTF_8).use { it.readText() }
        }.getOrNull()
    }

    fun readAdminStaticBytes(filename: String): ByteArray? {
        val clean = filename.trimStart('/')
        if (com.example.BuildConfig.FCC_EMBEDDED_OC) {
            if (clean.split('/').any { it == "." || it == ".." || it.isEmpty() }) return null
            if (clean != "session_layout.css" && clean != "app-icon.svg") {
                return runCatching { context.assets.open("fcc/admin_static/$clean").use { it.readBytes() } }.getOrNull()
            }
        }
        if (clean == "session_layout.css") return adminFragments.sessionLayout?.toByteArray(Charsets.UTF_8)
        if (clean == "admin.css" || clean in setOf(
                "admin_part_01.css", "admin_part_02.css", "admin_part_03.css", "admin_part_04.css"
            )) {
            val bundled = runCatching {
                context.assets.open("fcc/admin_static/$clean").use { it.readBytes() }
            }.getOrNull()
            if (bundled != null) return bundled
        }
        if (clean == "app-icon.svg") {
            // The extracted asset may still contain the previous launcher artwork.
            return runCatching { context.assets.open("fcc/app-icon.svg").use { it.readBytes() } }.getOrNull()
        }
        val local = File(adminStaticDir, clean)
        if (local.isFile) {
            return runCatching { local.readBytes() }.getOrNull()
        }
        val assetPath = "fcc/admin_static/$clean"
        return runCatching {
            context.assets.open(assetPath).use { it.readBytes() }
        }.getOrNull()
    }

    private fun copyAssetTree(assetPath: String, destDir: File) {
        val entries = runCatching { context.assets.list(assetPath) }.getOrNull() ?: return
        if (entries.isEmpty()) {
            // It's a file
            if (!destDir.exists() || destDir.length() == 0L) {
                destDir.parentFile?.mkdirs()
                runCatching {
                    context.assets.open(assetPath).use { input ->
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
