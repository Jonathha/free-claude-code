package com.example.fcc.terminal

import com.example.cloud.CloudRuntime
import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.system.Os
import java.io.File
import java.util.concurrent.TimeUnit

/** Use the verified executable and certificate from the same revision. */
internal class BundledGitRuntime(private val context: Context) {
    @Volatile private var prepared: File? = null

    fun configure(builder: ProcessBuilder): Boolean {
        val bin = prepared ?: synchronized(this) {
            prepared ?: runCatching { prepare() }.getOrNull()?.also { prepared = it }
        } ?: return false
        val env = builder.environment()
        val oldPath = env["PATH"].orEmpty().ifBlank { "/system/bin:/system/xbin" }
        env["PATH"] = "${bin.absolutePath}:$oldPath"
        env["GIT_EXEC_PATH"] = bin.absolutePath
        env["GIT_SSL_CAINFO"] = File(bin.parentFile, "ca-certificates.crt").absolutePath
        env["GIT_TEMPLATE_DIR"] = File(bin.parentFile, "templates").absolutePath
        env["GIT_CONFIG_NOSYSTEM"] = "1"
        if (env["TMPDIR"].isNullOrBlank()) env["TMPDIR"] = context.cacheDir.absolutePath
        return true
    }

    private fun prepare(): File {
        val native = CloudRuntime.nativeDir ?: File(context.applicationInfo.nativeLibraryDir)
        val git = File(native, "libfcc_git.so")
        val http = File(native, "libfcc_git_remote_http.so")
        check(git.isFile && git.canExecute() && http.isFile && http.canExecute())
        val root = File(context.filesDir.canonicalFile, "fcc-git-runtime")
        ensureDirectory(root)
        val bin = File(root, "bin").also(::ensureDirectory)
        ensureDirectory(File(root, "templates"))
        link(File(bin, "git"), git)
        for (helper in listOf("upload-pack", "receive-pack", "upload-archive")) {
            link(File(bin, "git-$helper"), git)
        }
        link(File(bin, "git-remote-http"), http)
        link(File(bin, "git-remote-https"), http)
        val temporary = File.createTempFile("ca-", ".tmp", root)
        try {
            CloudRuntime.open(context.assets, "git-runtime/ca-certificates.crt").use { input ->
                temporary.outputStream().use { input.copyTo(it) }
            }
            check(temporary.length() > 0)
            Os.rename(temporary.absolutePath, File(root, "ca-certificates.crt").absolutePath)
        } finally {
            temporary.delete()
        }
        checkVersion(File(bin, "git"), root)
        return bin
    }

    private fun ensureDirectory(file: File) {
        check(file.isDirectory || file.mkdir())
        check(file.canonicalFile == file.absoluteFile)
    }

    private fun link(file: File, target: File) {
        if (runCatching { Os.readlink(file.absolutePath) }.getOrNull() == target.absolutePath) return
        val temporary = File.createTempFile("link-", ".tmp", file.parentFile)
        try {
            check(temporary.delete())
            Os.symlink(target.absolutePath, temporary.absolutePath)
            Os.rename(temporary.absolutePath, file.absolutePath)
        } finally {
            temporary.delete()
        }
    }

    private fun checkVersion(git: File, root: File) {
        val process = ProcessBuilder(git.absolutePath, "--version")
            .directory(root).redirectErrorStream(true).start()
        try {
            val finished = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                process.waitFor(5, TimeUnit.SECONDS)
            } else {
                val deadline = SystemClock.elapsedRealtime() + 5000
                var done = false
                while (!done && SystemClock.elapsedRealtime() < deadline) {
                    done = runCatching { process.exitValue() }.isSuccess
                    if (!done) Thread.sleep(25)
                }
                done
            }
            check(finished && process.exitValue() == 0)
            val bytes = ByteArray(128)
            val count = process.inputStream.read(bytes)
            check(count > 0 && String(bytes, 0, count, Charsets.UTF_8).startsWith("git version "))
        } finally {
            runCatching { if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) process.destroyForcibly() else process.destroy() }
            runCatching { process.inputStream.close() }
            runCatching { process.errorStream.close() }
            runCatching { process.outputStream.close() }
        }
    }
}
