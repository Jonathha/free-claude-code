package com.example.fcc.proxy

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class LogLevel(val label: String) {
    DEBUG("DEBUG"),
    INFO("INFO"),
    WARN("WARN"),
    ERROR("ERROR"),
}

data class ProxyLogEntry(
    val id: Long,
    val timestamp: String,
    val level: LogLevel,
    val tag: String,
    val message: String,
)

class ProxyLogBuffer(private val maxEntries: Int = 500) {

    private val lock = Any()
    private var nextId = 1L
    private val entries = ArrayDeque<ProxyLogEntry>(maxEntries + 1)
    private val _logs = MutableStateFlow<List<ProxyLogEntry>>(emptyList())
    val logs: StateFlow<List<ProxyLogEntry>> = _logs.asStateFlow()

    private val timeFormat = ThreadLocal.withInitial {
        SimpleDateFormat("HH:mm:ss", Locale.US)
    }

    fun log(level: LogLevel, tag: String, rawMessage: String) {
        val safeMessage = redactSecrets(rawMessage)
        com.example.fcc.diagnostics.DiagnosticLog.proxyEvent(level.label, tag, rawMessage)
        synchronized(lock) {
            val entry = ProxyLogEntry(
                id = nextId++,
                timestamp = timeFormat.get()?.format(Date()) ?: "--:--:--",
                level = level,
                tag = tag,
                message = safeMessage,
            )
            if (entries.size >= maxEntries) {
                entries.removeFirst()
            }
            entries.addLast(entry)
            _logs.value = entries.toList()
        }
    }

    fun info(tag: String, message: String) = log(LogLevel.INFO, tag, message)
    fun warn(tag: String, message: String) = log(LogLevel.WARN, tag, message)
    fun error(tag: String, message: String) = log(LogLevel.ERROR, tag, message)
    fun debug(tag: String, message: String) = log(LogLevel.DEBUG, tag, message)

    fun clear() {
        synchronized(lock) {
            entries.clear()
            _logs.value = emptyList()
        }
    }

    companion object {
        private val SECRET_REGEX = Regex(
            "(Bearer\\s+|sk-[A-Za-z0-9_-]{6,}|nvapi-[A-Za-z0-9_-]{6,}|gsk_[A-Za-z0-9_-]{6,}|AIza[A-Za-z0-9_-]{10,}|xai-[A-Za-z0-9_-]{6,})([A-Za-z0-9_-]{4,})"
        )

        fun redactSecrets(input: String): String {
            return SECRET_REGEX.replace(input) { match ->
                val prefix = match.groupValues[1]
                if (prefix.startsWith("Bearer")) "Bearer [REDACTED]" else "${prefix.take(6)}***[REDACTED]"
            }
        }
    }
}
