package com.example.fcc

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.filters.SdkSuppress
import com.example.fcc.terminal.BundledGitRuntime
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 26)
class BundledGitRuntimeDeviceTest {
    @Test fun localGitOperations() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val runtime = BundledGitRuntime(context)
        val root = File.createTempFile("fcc-git-test-", ".tmp", context.cacheDir)
        check(root.delete() && root.mkdir())
        try {
            fun git(vararg args: String): String {
                val builder = ProcessBuilder(listOf("/system/bin/sh", "-c", "exec git \"\$@\"", "fcc-git") + args)
                    .directory(root).redirectErrorStream(true)
                check(runtime.configure(builder))
                builder.environment()["HOME"] = root.absolutePath
                val process = builder.start()
                try {
                    check(process.waitFor(30, TimeUnit.SECONDS))
                    val output = process.inputStream.bufferedReader().use { it.readText() }
                    check(process.exitValue() == 0) { output }
                    return output
                } finally {
                    process.destroyForcibly()
                    process.inputStream.close()
                    process.errorStream.close()
                    process.outputStream.close()
                }
            }
            assertTrue(git("--version").startsWith("git version "))
            git("init", "seed")
            File(root, "seed/file.txt").writeText("hello\n")
            git("-C", "seed", "add", "file.txt")
            git("-C", "seed", "-c", "user.name=FCC", "-c", "user.email=fcc@example.invalid", "commit", "-m", "seed")
            git("clone", "seed", "copy")
            assertTrue(File(root, "copy/.git").isDirectory)
            assertTrue(File(root, "copy/file.txt").readText() == "hello\n")
            git("init", "--bare", "bare")
            git("-C", "copy", "push", File(root, "bare").absolutePath, "HEAD:refs/heads/main")
            assertTrue(git("--git-dir=bare", "rev-parse", "refs/heads/main").trim() ==
                git("-C", "copy", "rev-parse", "HEAD").trim())
        } finally {
            root.deleteRecursively()
        }
    }
}
