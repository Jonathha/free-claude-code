package com.example.fcc.agent

internal const val DEEPSEEK_PUBLIC_PROGRESS_STREAM = "fcc_deepseek_public_progress"

// A run-local stage can outlive a tool-response boundary, not a case change or explicit close.
internal class DeepSeekPublicActivityCarry {
    private var openId: String? = null

    fun start(isDeepSeek: Boolean, steps: MutableList<AgentStepRecord>): String? {
        val id = openId ?: return null
        openId = null
        val index = steps.indexOfFirst { it.id == id && it.toolName == "progress_note" && it.status == AgentStepStatus.RUNNING }
        if (index < 0) return null
        if (isDeepSeek) return id
        steps[index] = steps[index].copy(status = AgentStepStatus.DONE)
        return null
    }

    fun hold(id: String?, isDeepSeek: Boolean, completeToolBoundary: Boolean): Boolean {
        openId = id?.takeIf { isDeepSeek && completeToolBoundary }
        return openId != null
    }
}
