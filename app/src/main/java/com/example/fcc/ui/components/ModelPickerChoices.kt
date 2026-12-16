package com.example.fcc.ui.components

import com.example.fcc.model.FccConfig
import com.example.fcc.model.ModelTarget
import com.example.fcc.model.ReasoningPreference
import com.example.fcc.model.ProviderCatalog
import com.example.fcc.model.openAiPickerModelRefs

internal val pickerEfforts = listOf(
    ReasoningPreference.LOW, ReasoningPreference.MEDIUM, ReasoningPreference.HIGH,
    ReasoningPreference.XHIGH, ReasoningPreference.MAX,
)

internal fun pickerEffort(pref: ReasoningPreference): ReasoningPreference = when (pref) {
    ReasoningPreference.CLIENT, ReasoningPreference.INHERIT -> ReasoningPreference.MEDIUM
    else -> pref
}

internal fun pickerEffortLabel(pref: ReasoningPreference): String = when (pickerEffort(pref)) {
    ReasoningPreference.LOW -> "Normal"
    ReasoningPreference.XHIGH -> "Extra"
    ReasoningPreference.MAX -> "Máx"
    else -> pickerEffort(pref).label
}

internal fun pickerModels(config: FccConfig, provider: String): List<String> {
    if (provider == "deepseek_web") return listOf("deepseek_web/deepseek-chat")
    val candidates = config.allModelRefs().filter { ModelTarget.fromRef(it).providerId == provider }
        .map { ModelTarget.fromRef(it).fullRef }.filter { it.substringAfter('/').isNotBlank() }.distinct()
    if (provider !in setOf("openai", "openai_api")) return candidates
    val discovered = config.discoveredModels[provider].orEmpty().map {
        if (it.startsWith("$provider/")) it else "$provider/$it"
    }
    val available = discovered.ifEmpty { candidates }
    return openAiPickerModelRefs(available, config.model)
}

internal fun pickerOtherProviders(config: FccConfig, currentProvider: String): List<String> =
    (config.allModelRefs().map { ModelTarget.fromRef(it).providerId } +
        ProviderCatalog.ALL.filter { it.isConfigured(config) }.map { it.providerId })
        .distinct().filter { provider ->
            provider != currentProvider && (ProviderCatalog.byId(provider)?.isConfigured(config)
                ?: config.apiKeysFor(provider).isNotEmpty()) && pickerModels(config, provider).isNotEmpty()
        }

internal fun pickerCustomModelRef(provider: String, raw: String): String? {
    if (provider != "deepseek") return null
    val id = raw.trim().removePrefix("$provider/").trim()
    if (id.isEmpty() || id.any { it.isWhitespace() || it.isISOControl() } ||
        id.startsWith('/') || id.endsWith('/') || id.endsWith(":no_thinking")) return null
    return "$provider/$id"
}

internal fun pickerModelName(ref: String): String {
    val id = ref.substringAfter('/')
    if (ref.startsWith("deepseek_web/")) return "DeepSeek (automático)"
    if (ref.substringBefore('/') in setOf("openai", "openai_api")) {
        if (id in setOf("gpt-6", "gpt-6.0", "gpt-6.0-luna", "gpt-6-luna")) return "GPT-6.0 Luna"
        if (id == "gpt-6.2") return "GPT-6.2"
        if (id == "gpt-5.6") return "GPT-5.6"
    }
    return id
}

internal fun pickerModelDescription(ref: String): String? = when {
    ref.startsWith("deepseek_web/") -> "Modelo selecionado automaticamente pelo site"
    pickerModelName(ref) == "GPT-6.0 Luna" -> "Para conversas e tarefas do dia a dia"
    pickerModelName(ref) == "GPT-6.2" -> "Para tarefas e análises complexas"
    else -> null
}
