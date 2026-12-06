package com.example.fcc

import com.example.fcc.auth.enablesDeepSeekWebDeepThink
import com.example.fcc.model.ReasoningPreference
import org.junit.Assert.assertEquals
import org.junit.Test

class DeepSeekWebDeepThinkTest {
    @Test fun onlyHighExtraAndMaxEnableNativeDeepThink() {
        assertEquals(
            setOf(ReasoningPreference.HIGH, ReasoningPreference.XHIGH, ReasoningPreference.MAX),
            ReasoningPreference.entries.filter { it.enablesDeepSeekWebDeepThink() }.toSet(),
        )
    }
}
