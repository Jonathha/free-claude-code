package com.example.fcc.integrity

import java.io.File
import java.util.UUID
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.ScheduledExecutorService

private const val MINUTE = 60_000L
private const val WINDOW_MS = 5 * MINUTE
private const val WEEK = 7 * 24 * 60 * MINUTE
private const val BATCH = 20
private const val MAX_FILES = 50
private val levels = setOf("INFO", "WARN", "ERROR")
private val sources = setOf("App", "Agent", "UI", "DeepSeek-Web", "Prévia", "Update", "Other")
private val contexts = setOf("main", "worker", "download", "verified", "limited", "invalid", "connection")
private val identifier = Regex("[a-f0-9]{32}")

internal data class LogEvent(val at: Long, val level: String, val source: String, val context: String) {
    init {
        require(level in levels && source in sources && context in contexts)
    }
}

internal data class StoredEvent(val uid: String, val event: LogEvent)
internal data class Shipment(val file: File, val entries: List<StoredEvent>)

internal class ForegroundClock(private val now: () -> Long) {
    private var started: Long? = null
    private var total = 0L

    @Synchronized fun start() {
        if (started == null) started = now()
    }

    @Synchronized fun stop() {
        total = elapsed()
        started = null
    }

    @Synchronized fun elapsed(): Long = total + (started?.let { now() - it } ?: 0L)
}

// Only the writer and the presence executor touch disk. The UI never acquires this lock.
internal class LogOutbox(private val root: File, private val foregroundTime: () -> Long) {
    private val consent = File(root, "consent-v1")
    private val segment = Regex("[0-9]{19}\\.log")
    private val pending = File(root, "sending")
    private val attempt = File(root, "attempt")
    private val window = File(root, "window")
    private val windowWriting = File(root, "window-writing")
    private var foregroundMark = foregroundTime()

    val sharingAllowed: Boolean get() = consent.isFile

    @Synchronized fun grantConsent(): Boolean {
        if (sharingAllowed) return true
        // Older builds queued events before asking. Never upload those on first consent.
        return (root.isDirectory || root.mkdirs()) && clear() && consent.createNewFile()
    }

    private fun storeWindow(anchor: Long, credited: Long) {
        windowWriting.writeText(credited.toString())
        check(windowWriting.setLastModified(anchor))
        check(windowWriting.renameTo(window))
    }

    private fun resetWindow(now: Long) {
        storeWindow(now, 0)
        foregroundMark = foregroundTime()
    }

    @Synchronized fun checkpointForeground(): Long {
        val now = foregroundTime()
        var credited = 0L
        if (window.isFile) {
            // The pre-upgrade window was an empty timestamp file.
            val previous = if (window.length() in 1..6) {
                window.readText().toLongOrNull()?.coerceIn(0, WINDOW_MS) ?: 0
            } else 0
            credited = (previous + (now - foregroundMark).coerceAtLeast(0)).coerceAtMost(WINDOW_MS)
            if (credited != previous) storeWindow(window.lastModified(), credited)
        }
        foregroundMark = now
        return credited
    }

    private fun stamp(file: File, time: Long) {
        if (!file.exists()) check(file.createNewFile())
        check(file.setLastModified(time))
    }

    @Synchronized fun clear(): Boolean {
        foregroundMark = foregroundTime()
        val files = segments() + listOf(pending, window, windowWriting, File(root, "writing"))
        return files.map { !it.exists() || it.delete() }.all { it }
    }

    private fun segments() = root.listFiles().orEmpty().filter { segment.matches(it.name) }.sortedBy { it.name }

    private fun read(file: File, now: Long): List<StoredEvent> {
        if (!file.isFile || file.length() > 4096) return emptyList()
        return file.useLines { lines ->
            lines.take(BATCH).mapNotNull { line ->
                val fields = line.split('|')
                if (fields.size != 5 || !identifier.matches(fields[0])) return@mapNotNull null
                val at = fields[1].toLongOrNull() ?: return@mapNotNull null
                // Leave a margin for clock skew and time spent sending the request.
                if (at !in (now - WEEK + 3 * MINUTE)..(now + 2 * MINUTE)) return@mapNotNull null
                runCatching { StoredEvent(fields[0], LogEvent(at, fields[2], fields[3], fields[4])) }.getOrNull()
            }.toList()
        }
    }

    @Synchronized fun append(events: List<LogEvent>, now: Long) {
        if (events.isEmpty()) return
        check(root.isDirectory || root.mkdirs())
        val files = segments().toMutableList()
        if (files.isEmpty() && !pending.exists()) resetWindow(now)
        val limit = MAX_FILES - if (pending.exists()) 1 else 0
        var offset = 0
        var tail = files.lastOrNull()?.let { read(it, now) }.orEmpty()
        var full = tail.size == BATCH
        while (offset < events.size) {
            if (files.isEmpty() || full) {
                val seq = (files.lastOrNull()?.nameWithoutExtension?.toLong() ?: 0) + 1
                while (files.size >= limit) check(files.removeAt(0).delete())
                files.add(File(root, seq.toString().padStart(19, '0') + ".log"))
                tail = emptyList()
            }
            val end = minOf(events.size, offset + BATCH - tail.size)
            val tmp = File(root, "writing")
            tmp.bufferedWriter().use { output ->
                for ((uid, e) in tail) output.write("$uid|${e.at}|${e.level}|${e.source}|${e.context}\n")
                for (i in offset until end) {
                    val e = events[i]
                    val uid = UUID.randomUUID().toString().replace("-", "")
                    output.write("$uid|${e.at}|${e.level}|${e.source}|${e.context}\n")
                }
            }
            check(tmp.renameTo(files.last()))
            offset = end
            full = true
        }
    }

    @Synchronized fun due(now: Long): Shipment? {
        val elapsed = now - attempt.lastModified()
        if (attempt.exists() && elapsed in 0 until MINUTE) return null
        for (file in listOf(pending) + segments()) {
            if (!file.exists()) continue
            val entries = read(file, now)
            if (entries.isEmpty()) {
                check(file.delete())
                continue
            }
            // Once a window opens, drain its backlog one heartbeat at a time. Rotation
            // must not postpone the first upload forever during sustained overload.
            val start = window.lastModified()
            val draining = window.isFile && attempt.exists() && attempt.lastModified() >= start &&
                entries.first().event.at <= start
            if (file != pending && !draining) {
                if (!window.isFile) resetWindow(now)
                if (checkpointForeground() < WINDOW_MS) return null
            }
            if (!draining) resetWindow(now)
            // Seal before network I/O. New arrivals must never be removed with this batch.
            if (file != pending) check(file.renameTo(pending))
            stamp(attempt, now)
            return Shipment(pending, entries)
        }
        window.delete()
        return null
    }

    @Synchronized fun acknowledge(batch: Shipment, ack: String?) {
        if (ack == batch.entries.last().uid && batch.file.exists()) check(batch.file.delete())
    }
}

// Coalesce bursts into one disk task. Never queue a Runnable, stack trace or message per event.
internal class LogWriter(
    val outbox: LogOutbox,
    private val executor: ScheduledExecutorService = Executors.newSingleThreadScheduledExecutor(),
) {
    private val buffer = ArrayDeque<LogEvent>(256)
    private var scheduled = false

    @Synchronized fun offer(level: String, source: String, context: String) {
        if (context !in contexts) return
        if (buffer.size == 256) {
            if (level == "INFO") return
            val index = buffer.indexOfFirst { it.level == "INFO" }
            if (index < 0) buffer.removeFirst() else buffer.removeAt(index)
        }
        buffer.addLast(LogEvent(System.currentTimeMillis(), level.takeIf { it in levels } ?: "ERROR",
            source.takeIf { it in sources } ?: "Other", context))
        if (!scheduled) {
            scheduled = true
            executor.schedule(::flush, 250, TimeUnit.MILLISECONDS)
        }
    }

    // Called only by the diagnostics writer. Do not wait on the UI thread.
    fun clear(): Boolean {
        val result = synchronized(this) {
            buffer.clear()
            executor.submit<Boolean> { outbox.clear() }
        }
        return result.get()
    }

    private fun flush() {
        val events = synchronized(this) {
            scheduled = false
            buffer.toList().also { buffer.clear() }
        }
        // Storage exhaustion must not disable presence or application startup.
        runCatching { outbox.append(events, System.currentTimeMillis()) }
    }
}
