package com.example.fcc.auth

import com.example.fcc.agent.CONVERSATION_TITLE_HEADER
import com.example.fcc.agent.isConversationTitleInstructionBlock
import com.example.fcc.agent.AGENT_CUSTOMIZATION_HEADER
import com.example.fcc.agent.AGENT_EFFORT_GUIDE
import com.example.fcc.agent.AGENT_EFFORT_GUIDE_HEADER
import com.example.fcc.agent.AGENT_EFFORT_LEVEL_HEADER
import com.example.fcc.agent.isAgentEffortLevelBlock
import com.example.fcc.agent.AGENT_ENGINEERING_GUIDANCE
import com.example.fcc.agent.AGENT_ENGINEERING_HEADER
import com.example.fcc.agent.AGENT_INVESTIGATION_HEADER
import com.example.fcc.agent.AGENT_WORKSPACE_HEADER
import com.example.fcc.agent.DEEPSEEK_AGENT_EFFORT_GUIDE
import com.example.fcc.agent.DEEPSEEK_PROGRESS_REMINDER
import com.example.fcc.agent.AGENT_RESEARCH_HEADER
import com.example.fcc.agent.agentEffortLevelBlock
import com.example.fcc.agent.parseResearchCitations
import com.example.fcc.model.ReasoningPreference
import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull

internal fun buildDeepSeekWebPrompt(
    sourceAsAnthropic: JsonObject,
    terminal: DeepSeekWebTerminal? = null,
): String {
    val systemRaw = deepSeekBaseSystem(sourceAsAnthropic)
    val isBuiltInAgentPrompt = systemRaw.contains("[IDENTIDADE E FLUXO DO AGENTE]")
    val customSystem = if (isBuiltInAgentPrompt) {
        val instructionBlocks = deepSeekAgentInstructionBlocks(sourceAsAnthropic)
        listOfNotNull(terminal?.instructions)
            .plus(deepSeekBaseGuidance(sourceAsAnthropic, terminal))
            .plus(deepSeekRenderedInstructionBlocks(instructionBlocks)).plus(listOfNotNull(deepSeekProgressReminder(instructionBlocks)))
            .joinToString("\n\n")
    } else {
        systemRaw
    }

    val turns = deepSeekWebTurns(sourceAsAnthropic)

    if (turns.isEmpty()) return customSystem.ifBlank { "Olá" }

    if (turns.size == 1 && customSystem.isBlank()) {
        return turns.first().second
    }

    return buildString {
        if (customSystem.isNotBlank()) {
            append("[Instruções]\n")
            append(customSystem)
            append("\n\n")
        }
        if (turns.size == 1) {
            append(turns.first().second)
        } else {
            append("[Histórico da conversa]\n")
            turns.dropLast(1).forEach { (role, text) ->
                val label = if (role == "assistant") "Assistente" else "Usuário"
                append(label).append(": ").append(text).append("\n\n")
            }
            append("Usuário: ").append(turns.last().second)
        }
    }.trim()
}

internal fun deepSeekWebTurns(sourceAsAnthropic: JsonObject): List<DeepSeekTurn> {
    val msgs = (sourceAsAnthropic["messages"] as? JsonArray).orEmpty()
    return msgs.mapNotNull { el ->
        val obj = el as? JsonObject ?: return@mapNotNull null
        val role = obj["role"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "user"
        val extracted = extractMessageText(obj["content"])
        val text = (if (role == "assistant") parseResearchCitations(extracted).text else extracted).trim()
        if (text.isBlank()) null else role to text
    }
}

internal fun deepSeekWebConversationScope(request: JsonObject): String? {
    val system = deepSeekBaseSystem(request)
    if ("[IDENTIDADE E FLUXO DO AGENTE]" !in system) return null
    return Regex("""\[FCC_SESSION_SCOPE:([0-9a-fA-F-]{36})\]""").find(system)?.groupValues?.get(1)
}

internal fun deepSeekWebUserText(message: JsonObject): String =
    extractMessageText(message["content"]).trim()

private const val DEEPSEEK_BUILT_IN_AGENT_KEY = "[agente-embutido]"

/**
 * Parte do system que identifica a conversa. O prompt do agente embutido muda por data/cwd,
 * mas só vale na primeira mensagem do chat, então entra como chave fixa.
 */
internal fun deepSeekWebSystemKey(
    sourceAsAnthropic: JsonObject,
    memoryEpoch: Long? = DeepSeekWebLocalRuns.find(sourceAsAnthropic)?.memoryEpoch,
): String {
    val systemRaw = deepSeekBaseSystem(sourceAsAnthropic)
    if (!systemRaw.contains("[IDENTIDADE E FLUXO DO AGENTE]")) return systemRaw
    val scope = Regex("""\[FCC_SESSION_SCOPE:([0-9a-fA-F-]{36})]""").find(systemRaw)?.groupValues?.get(1)
    val base = scope?.let { "$DEEPSEEK_BUILT_IN_AGENT_KEY:$it" } ?: DEEPSEEK_BUILT_IN_AGENT_KEY
    val generation = deepSeekCompactionGeneration(sourceAsAnthropic)
    val compactKey = if (generation == null) base else "$base:compact:$generation"
    // Memory queries and writes are ordinary turns. Only explicit deletion changes the epoch.
    return if (memoryEpoch == null || memoryEpoch == 0L) compactKey else "$compactKey:memory-epoch:$memoryEpoch"
}

/** Mensagem para um chat do DeepSeek que já tem o histórico: só os turnos novos. */
internal fun buildDeepSeekWebFollowUp(
    newTurns: List<DeepSeekTurn>,
    terminal: DeepSeekWebTerminal? = null,
    instructionBlocks: List<String> = emptyList(),
    includeProgressReminder: Boolean = true,
): String {
    val body = if (newTurns.size == 1) {
        newTurns.first().second
    } else {
        buildString {
            newTurns.dropLast(1).forEach { (role, text) ->
                val label = if (role == "assistant") "Assistente" else "Usuário"
                append(label).append(": ").append(text).append("\n\n")
            }
            append("Usuário: ").append(newTurns.last().second)
        }
    }
    val progressReminder = if (includeProgressReminder) deepSeekProgressReminder(instructionBlocks) else null
    val guidance = (listOfNotNull(terminal?.followUpNotice) + deepSeekRenderedInstructionBlocks(instructionBlocks) +
        listOfNotNull(progressReminder)).joinToString("\n\n")
    if (guidance.isBlank()) return body.trim()
    return "[Instruções]\n$guidance\n\n$body".trim()
}

private const val DEEPSEEK_ENVIRONMENT_HEADER = "## [AMBIENTE ANDROID DETECTADO]"
private const val DEEPSEEK_TOOL_DEFINITIONS_KEY = "tool-definitions"
private val deepSeekNoToolsHash = DeepSeekWebFingerprint.sha256Hex("no-local-tools")

private fun deepSeekBaseGuidance(request: JsonObject, terminal: DeepSeekWebTerminal?): List<String> {
    val system = deepSeekBaseSystem(request)
    val research = system.substringAfter(AGENT_RESEARCH_HEADER, "").trim()
    val environment = system.substringAfter("## [CAPACIDADES REAIS DO AMBIENTE ATUAL]", "")
        .substringBefore("\n\n## [").trim()
    return listOfNotNull(
        environment.takeIf { terminal != null && it.isNotEmpty() }?.let { "$DEEPSEEK_ENVIRONMENT_HEADER\n$it" },
        research.takeIf { it.isNotEmpty() }?.let { "$AGENT_RESEARCH_HEADER\n$it" },
    )
}

private fun deepSeekGuidanceHash(block: String): String {
    // Free disk space varies without changing permissions; cwd is tracked by the workspace block.
    val rendered = if (block == AGENT_EFFORT_GUIDE) DEEPSEEK_AGENT_EFFORT_GUIDE else block
    val stable = if (rendered.startsWith(DEEPSEEK_ENVIRONMENT_HEADER)) rendered.lineSequence().filterNot {
        it.startsWith("- Espaço livre:") || it.startsWith("- Diretório atual (cwd):")
    }.joinToString("\n") else rendered
    return DeepSeekWebFingerprint.sha256Hex(stable)
}

/** Only confirmed remote prefixes may suppress previously delivered instructions. */
internal fun deepSeekInstructionHashes(request: JsonObject, terminal: DeepSeekWebTerminal?): Map<String, String> {
    if ("[IDENTIDADE E FLUXO DO AGENTE]" !in deepSeekBaseSystem(request)) return emptyMap()
    return buildMap {
        val blocks = deepSeekBaseGuidance(request, terminal) + deepSeekAgentInstructionBlocks(request)
        for (block in blocks) {
            val header = block.substringBefore('\n')
            if (header != CONVERSATION_TITLE_HEADER) put(header, deepSeekGuidanceHash(block))
        }
        put(DEEPSEEK_TOOL_DEFINITIONS_KEY, terminal?.definitionsHash ?: deepSeekNoToolsHash)
    }
}

internal data class DeepSeekFollowUpPlan(val text: String, val instructionHashes: Map<String, String>)

internal fun planDeepSeekWebFollowUp(
    request: JsonObject, newTurns: List<DeepSeekTurn>, terminal: DeepSeekWebTerminal?,
    previousHashes: Map<String, String>, clearCustomization: Boolean = false,
): DeepSeekFollowUpPlan {
    if ("[IDENTIDADE E FLUXO DO AGENTE]" !in deepSeekBaseSystem(request)) {
        return DeepSeekFollowUpPlan(buildDeepSeekWebFollowUp(newTurns, terminal), emptyMap())
    }
    val updated = previousHashes.toMutableMap()
    val blocks = mutableListOf<String>()
    val toolHash = terminal?.definitionsHash ?: deepSeekNoToolsHash
    val toolsChanged = previousHashes[DEEPSEEK_TOOL_DEFINITIONS_KEY] != toolHash
    if (terminal != null) blocks += terminal.currentTurnNotice(toolsChanged)
    else if (toolsChanged) blocks += "Nenhuma ferramenta local está disponível neste turno."
    updated[DEEPSEEK_TOOL_DEFINITIONS_KEY] = toolHash

    val guidance = deepSeekBaseGuidance(request, terminal) +
        deepSeekAgentInstructionBlocks(request, clearCustomization = clearCustomization)
    for (block in guidance) {
        val header = block.substringBefore('\n')
        if (header == CONVERSATION_TITLE_HEADER) {
            // Task-specific, not a permanent instruction for later turns.
            blocks += block
            continue
        }
        val hash = deepSeekGuidanceHash(block)
        if (updated[header] != hash) blocks += block
        updated[header] = hash
    }
    if (terminal != null && com.example.fcc.agent.isDeepSeekToolFormatRepair(request)) {
        blocks += terminal.repairNotice()
    }
    return DeepSeekFollowUpPlan(
        buildDeepSeekWebFollowUp(newTurns, instructionBlocks = blocks, includeProgressReminder = false),
        updated.toMap(),
    )
}

private fun deepSeekRenderedInstructionBlocks(blocks: List<String>): List<String> =
    blocks.map { if (it == AGENT_EFFORT_GUIDE) DEEPSEEK_AGENT_EFFORT_GUIDE else it }

private fun deepSeekProgressReminder(instructionBlocks: List<String>): String? {
    if (AGENT_EFFORT_GUIDE in instructionBlocks) return null
    val level = instructionBlocks.lastOrNull(::isAgentEffortLevelBlock) ?: return null
    if (level == agentEffortLevelBlock(ReasoningPreference.OFF)) return null
    return DEEPSEEK_PROGRESS_REMINDER
}

private fun deepSeekBaseSystem(request: JsonObject): String {
    val system = request["system"]
    val first = (system as? JsonArray)?.firstOrNull() as? JsonObject
    val text = first?.get("text")?.jsonPrimitiveOrNull()?.contentOrNull
    if (text != null && "[IDENTIDADE E FLUXO DO AGENTE]" in text) return text.trim()
    return extractSystemString(system).trim()
}

internal fun deepSeekAgentInstructionBlocks(
    request: JsonObject, includeInvestigation: Boolean = true, clearCustomization: Boolean = false,
    includeEffortGuide: Boolean = true,
): List<String> {
    val blocks = request["system"] as? JsonArray
    if ("[IDENTIDADE E FLUXO DO AGENTE]" !in deepSeekBaseSystem(request)) return emptyList()
    val additions = blocks.orEmpty().drop(1).mapNotNull { block ->
        val obj = block as? JsonObject ?: return@mapNotNull null
        if (obj["type"]?.jsonPrimitiveOrNull()?.contentOrNull != "text") return@mapNotNull null
        val text = obj["text"]?.jsonPrimitiveOrNull()?.contentOrNull ?: return@mapNotNull null
        when (text.substringBefore('\n')) {
            AGENT_ENGINEERING_HEADER -> text.takeIf { it == AGENT_ENGINEERING_GUIDANCE }
            AGENT_EFFORT_GUIDE_HEADER -> text.takeIf { includeEffortGuide && it == AGENT_EFFORT_GUIDE }
            AGENT_EFFORT_LEVEL_HEADER -> text.takeIf(::isAgentEffortLevelBlock)
            AGENT_CUSTOMIZATION_HEADER -> text
            AGENT_INVESTIGATION_HEADER -> text.takeIf { includeInvestigation }
            AGENT_WORKSPACE_HEADER -> text
            CONVERSATION_TITLE_HEADER -> text.takeIf(::isConversationTitleInstructionBlock)
            else -> null
        }
    }
    if (!clearCustomization || additions.any(::isDeepSeekCustomizationBlock)) return additions
    return listOf("$AGENT_CUSTOMIZATION_HEADER\nA preferência definida nas configurações anteriores foi limpa. " +
        "Ignore apenas aquela preferência, preserve a conversa e não mencione este ajuste.") + additions
}

internal fun isDeepSeekCustomizationBlock(text: String): Boolean =
    text.substringBefore('\n') == AGENT_CUSTOMIZATION_HEADER

internal fun isDeepSeekInvestigationBlock(text: String): Boolean =
    text.substringBefore('\n') == AGENT_INVESTIGATION_HEADER

private fun extractSystemString(el: kotlinx.serialization.json.JsonElement?): String {
    if (el == null) return ""
    el.jsonPrimitiveOrNull()?.contentOrNull?.let { return it }
    if (el is JsonArray) {
        return el.mapNotNull { item ->
            (item as? JsonObject)?.get("text")?.jsonPrimitiveOrNull()?.contentOrNull
        }.joinToString("\n")
    }
    return ""
}

private fun extractMessageText(el: kotlinx.serialization.json.JsonElement?): String {
    if (el == null) return ""
    el.jsonPrimitiveOrNull()?.contentOrNull?.let { return it }
    if (el is JsonArray) {
        return el.mapNotNull { part ->
            val obj = part as? JsonObject ?: return@mapNotNull null
            when (obj["type"]?.jsonPrimitiveOrNull()?.contentOrNull) {
                "text" -> obj["text"]?.jsonPrimitiveOrNull()?.contentOrNull
                "tool_result" -> {
                    val result = extractMessageText(obj["content"]) ?: return@mapNotNull null
                    "[Resultado da ferramenta]\n" + result
                }
                "tool_use" -> {
                    val name = obj["name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "tool"
                    val input = obj["input"]?.toString() ?: "{}"
                    "[tool:$name $input]"
                }
                else -> obj["text"]?.jsonPrimitiveOrNull()?.contentOrNull
            }
        }.joinToString("\n")
    }
    return ""
}

internal fun deepSeekCompactionGeneration(request: JsonObject): String? {
    val first = (request["messages"] as? JsonArray)?.firstOrNull() as? JsonObject ?: return null
    if (first["role"]?.jsonPrimitiveOrNull()?.contentOrNull != "user") return null
    val text = extractMessageText(first["content"])
    return Regex("""^\[MEMÓRIA INTERNA DE CONTINUIDADE ([0-9a-fA-F-]{36})]""")
        .find(text)?.groupValues?.get(1)
}
