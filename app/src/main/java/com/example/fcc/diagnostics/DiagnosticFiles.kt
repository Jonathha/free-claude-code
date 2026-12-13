package com.example.fcc.diagnostics

import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal object DiagnosticFiles {
    private const val MAX_BYTES = 256L * 1024
    private const val MAX_LINE = 4096

    fun line(level: String, source: String, detail: String, at: Long = System.currentTimeMillis()): String {
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US).format(Date(at))
        return ("[" + time + "] " + level + " " + source + " — " +
            detail.take(MAX_LINE).replace('\n', ' ').replace('\r', ' ')).take(MAX_LINE) + "\n"
    }

    fun append(root: File, entry: String, durable: Boolean = false) {
        root.mkdirs()
        val active = File(root, "events.log")
        val old = File(root, "events.previous.log")
        val bytes = entry.toByteArray(Charsets.UTF_8)
        if (active.length() + bytes.size > MAX_BYTES) {
            if (old.exists() && !old.delete()) return
            if (!active.renameTo(old)) return
        }
        FileOutputStream(active, true).use {
            it.write(bytes)
            if (durable) it.fd.sync()
        }
    }

    // Separate file: no wait for the normal writer or its lock during a crash.
    fun fatal(root: File, source: String, detail: String) {
        root.mkdirs()
        val file = File(root, "fatal-" + System.currentTimeMillis() + "-" + android.os.Process.myPid() + ".log")
        FileOutputStream(file, true).use {
            it.write(line("ERROR", source, detail).toByteArray(Charsets.UTF_8))
            it.fd.sync()
        }
    }

    fun pruneFatal(root: File) {
        fatalFiles(root).drop(6).forEach { it.delete() }
    }

    private fun fatalFiles(root: File) = root.listFiles().orEmpty()
        .filter { it.isFile && it.name.startsWith("fatal-") && it.name.endsWith(".log") }
        .sortedByDescending { it.lastModified() }

    fun clear(root: File): Boolean {
        val files = listOf(File(root, "events.previous.log"), File(root, "events.log")) + fatalFiles(root)
        return files.map { !it.exists() || it.delete() }.all { it }
    }

    fun read(root: File): List<String> {
        val files = listOf(File(root, "events.previous.log"), File(root, "events.log")) + fatalFiles(root).take(6)
        // Bound live memory even when rotated files contain thousands of short records.
        val recent = java.util.PriorityQueue<String>(500)
        files.forEach { file ->
            runCatching {
                if (file.length() in 1..(MAX_BYTES + MAX_LINE * 4)) file.forEachLine { line ->
                    if (recent.size < 500) recent.add(line)
                    else if (line > recent.element()) {
                        recent.poll()
                        recent.add(line)
                    }
                }
            }
        }
        return recent.sortedDescending()
    }
}
