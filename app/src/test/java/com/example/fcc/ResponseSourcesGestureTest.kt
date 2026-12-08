package com.example.fcc

import com.example.fcc.ui.components.SourcesAnchor
import com.example.fcc.ui.components.settleSourcesAnchor
import org.junit.Assert.assertEquals
import org.junit.Test

class ResponseSourcesGestureTest {
    private fun settle(expanded: Boolean, dy: Float, vy: Float = 0f, cancelled: Boolean = false) =
        settleSourcesAnchor(expanded, dy, vy, 400f, 400f, 520f, cancelled)

    @Test fun expandedGestureNeverClosesEvenAtHighVelocity() {
        assertEquals(SourcesAnchor.Half, settle(true, 400f, 10_000f))
        assertEquals(SourcesAnchor.Half, settle(true, 25f, 900f))
        assertEquals(SourcesAnchor.Hidden, settle(false, 150f))
    }

    @Test fun tracksDistanceOrIntentionalFlingButNotSmallNudges() {
        assertEquals(SourcesAnchor.Half, settle(false, -30f))
        assertEquals(SourcesAnchor.Expanded, settle(false, -140f))
        assertEquals(SourcesAnchor.Expanded, settle(false, -25f, -900f))
        assertEquals(SourcesAnchor.Expanded, settle(true, 0f, 900f))
    }

    @Test fun cancellationReturnsToOrigin() {
        assertEquals(SourcesAnchor.Expanded, settle(true, 300f, 900f, cancelled = true))
        assertEquals(SourcesAnchor.Half, settle(false, -300f, -900f, cancelled = true))
    }
}
