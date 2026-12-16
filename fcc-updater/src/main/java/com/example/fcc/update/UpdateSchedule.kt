package com.example.fcc.update

/** Times use elapsedRealtime so a wall-clock correction cannot trigger repeated checks. */
internal class UpdateSchedule {
    private var next = 0L
    private var notBefore = 0L
    private var verified = false
    private var failures = 0

    fun due(now: Long, signed: Boolean, manual: Boolean = false, foreground: Boolean = false) =
        now >= notBefore && (manual || (foreground && failures == 0) || now >= next || signed != verified)

    fun remaining(now: Long) = (next - now).coerceAtLeast(1L)

    fun success(now: Long, signed: Boolean) {
        verified = signed
        failures = 0
        notBefore = 0
        next = now + 15 * 60_000L
    }

    fun failure(now: Long, signed: Boolean, retrySeconds: Long) {
        verified = signed
        notBefore = now + retrySeconds * 1000
        val interval = 60_000L shl failures
        failures = (failures + 1).coerceAtMost(4)
        next = maxOf(notBefore, now + interval.coerceAtMost(15 * 60_000L))
    }
}
