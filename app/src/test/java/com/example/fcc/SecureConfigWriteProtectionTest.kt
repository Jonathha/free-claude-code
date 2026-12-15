package com.example.fcc

import android.content.Context
import android.content.ContextWrapper
import androidx.test.core.app.ApplicationProvider
import com.example.fcc.config.SecureConfigStore
import com.example.fcc.model.FccConfig
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File

@RunWith(RobolectricTestRunner::class)
class SecureConfigWriteProtectionTest {
    @get:Rule val folder = TemporaryFolder()

    private fun context(directory: File): Context = object : ContextWrapper(
        ApplicationProvider.getApplicationContext<Context>(),
    ) {
        override fun getFilesDir(): File = directory
    }

    @Test
    fun unreadableExistingConfigBlocksEveryWriteAndKeepsOriginalBytes() {
        val directory = folder.newFolder()
        val file = File(directory, "fcc_secure_config.bin")
        val original = byteArrayOf(1, 2, 3, 4)
        file.writeBytes(original)
        val store = SecureConfigStore(context(directory))
        var transformed = false
        assertTrue(runCatching {
            store.update { transformed = true; it.copy(port = 9140) }
        }.exceptionOrNull() is IllegalStateException)
        assertFalse(transformed)
        assertTrue(runCatching { store.replace(FccConfig(port = 9140)) }.exceptionOrNull() is IllegalStateException)
        assertTrue(runCatching { store.ensureLocalProxyAuth() }.exceptionOrNull() is IllegalStateException)
        assertArrayEquals(original, file.readBytes())
        assertFalse(File(directory, ".fcc_test_keystore").exists())
    }

    @Test
    fun nonexistentConfigCanBeCreatedAndReopened() {
        val directory = folder.newFolder()
        val ctx = context(directory)
        val config = FccConfig(port = 9140, agentCustomization = "preservar")
        SecureConfigStore(ctx).replace(config)
        assertEquals(config, SecureConfigStore(ctx).current())
    }

    @Test
    fun failedReplacementKeepsDestinationAndInMemoryConfig() {
        val directory = folder.newFolder()
        val store = SecureConfigStore(context(directory))
        val initial = store.current()
        val destination = File(directory, "fcc_secure_config.bin").apply { mkdir() }
        val sentinel = File(destination, "original").apply { writeText("keep") }
        assertTrue(runCatching { store.replace(initial.copy(port = 9140)) }.isFailure)
        assertEquals("keep", sentinel.readText())
        assertEquals(initial, store.current())
        assertTrue(directory.listFiles().orEmpty().none { it.name.endsWith(".tmp") })
    }
}
