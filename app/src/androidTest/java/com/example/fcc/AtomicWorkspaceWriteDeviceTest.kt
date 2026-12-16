package com.example.fcc

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import android.content.Context
import com.example.fcc.agent.replaceWorkspaceBytes
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class AtomicWorkspaceWriteDeviceTest {
    @Test fun createAndReplacePreserveExistingContentOnConflict() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dir = File(context.filesDir, "atomic-write-test-${UUID.randomUUID()}")
        try {
            val target = File(dir, "example.txt")
            val original = "primeira\r\n".toByteArray()
            replaceWorkspaceBytes(target, original, null)
            assertArrayEquals(original, target.readBytes())
            assertTrue(runCatching { replaceWorkspaceBytes(target, "other".toByteArray(), null) }.isFailure)
            assertArrayEquals(original, target.readBytes())
            val updated = "segunda\r\n".toByteArray()
            replaceWorkspaceBytes(target, updated, original)
            assertArrayEquals(updated, target.readBytes())
            assertTrue(runCatching { replaceWorkspaceBytes(target, original, original) }.isFailure)
            assertArrayEquals(updated, target.readBytes())
            assertEquals(listOf("example.txt"), dir.list().orEmpty().sorted())
        } finally { dir.deleteRecursively() }
    }
}
