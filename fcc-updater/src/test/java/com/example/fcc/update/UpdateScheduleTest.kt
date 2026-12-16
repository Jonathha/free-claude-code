package com.example.fcc.update

import org.junit.Assert.*
import org.junit.Test

class UpdateScheduleTest {
    @Test fun foregroundRefreshesSuccessfulCheckButKeepsFailureDeadline() {
        val timer = UpdateSchedule()
        timer.success(0, false)
        assertTrue(timer.due(100, false, foreground = true))
        timer.failure(200, false, 120)
        assertFalse(timer.due(300, false, foreground = true))
        assertTrue(timer.due(120200, false, foreground = true))
    }

    @Test fun recheckOnVerifiedPresenceAndAfterExpiry() {
        val timer = UpdateSchedule()
        assertTrue(timer.due(0, false))
        timer.success(0, false)
        assertFalse(timer.due(100, false))
        assertTrue(timer.due(100, true))
        timer.success(100, true)
        assertFalse(timer.due(200, true))
        assertTrue(timer.due(900100, true))
    }

    @Test fun retriesBackOffAndRespectServerEvenWhenManual() {
        val timer = UpdateSchedule()
        timer.failure(0, true, 0)
        assertEquals(60000L, timer.remaining(0))
        timer.failure(60000, true, 0)
        assertEquals(120000L, timer.remaining(60000))
        timer.failure(180000, true, 1200)
        assertFalse(timer.due(181000, false, true))
        assertTrue(timer.due(1380000, true))
        timer.success(1380000, true)
        timer.failure(1400000, true, 0)
        assertEquals(60000L, timer.remaining(1400000))
    }
}
