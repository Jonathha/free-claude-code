package com.example.fcc.agent

import com.example.fcc.model.FccConfig
import com.example.fcc.model.ModelTarget

internal data class AgentContextBudget(val inputLimit: Int, val deepSeekWeb: Boolean)

internal fun contextBudget(cfg: FccConfig, explicitLimit: Int): AgentContextBudget {
    val route = cfg.resolveRoute(cfg.model)
    val targets = listOf(route.primary) + route.fallbacks
    val input = targets.minOf { target -> inputBudget(cfg, target) }.coerceAtMost(explicitLimit)
    return AgentContextBudget(input, targets.any { it.providerId == "deepseek_web" })
}

private fun inputBudget(cfg: FccConfig, target: ModelTarget): Int {
    val settings = cfg.providerExtraSettings
    val configured = (settings["${target.providerId}_context_window.${target.modelId}"]
        ?: settings["${target.providerId}_context_window"])
        ?.toIntOrNull()?.takeIf { it >= 16_384 }
    val model = target.modelId.lowercase()
    val total = when {
        target.providerId in setOf("openai", "openai_api") -> minOf(configured ?: 123_000, 123_000)
        target.providerId == "deepseek_web" -> minOf(configured ?: 60_000, 60_000)
        configured != null -> configured
        target.providerId == "anthropic" && model.startsWith("claude-") -> 200_000
        target.providerId == "gemini" && (model.startsWith("gemini-2.") || model.startsWith("gemini-3")) -> 1_000_000
        else -> 26_000
    }
    return (total - 8_192).coerceAtLeast(8_192)
}
