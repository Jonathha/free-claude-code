package com.example.fcc.agent

import kotlinx.serialization.json.*
import java.util.UUID

internal suspend fun AgentOrchestratorEngine.executeSubagent(args: JsonObject): ToolExecutionResult {
    val task = (args["task"] as? JsonPrimitive)?.takeIf { it.isString }?.content.orEmpty().trim()
    if (task.isBlank() || task.length > 12_000 || terminalBridge.agentInternalDir == null)
        return ToolExecutionResult(false, "Tarefa de subagente inválida.", stepTitle = "Delegação inválida")
    val redact = toolExecutor.secretRedactor.snapshot()
    val cfg = configProvider()
    val system = subagentSystemPrompt(UUID.randomUUID().toString())
    val tools = JsonArray(LocalToolRegistry.buildAnthropicToolsSchema().filter {
        ((it as? JsonObject)?.get("name") as? JsonPrimitive)?.contentOrNull in SUBAGENT_READ_TOOLS
    })
    val conversation = mutableListOf(agentUserMessage(redact(task)))
    val evidence = mutableListOf<JsonObject>()
    val guard = AgentLoopGuard()
    val target = cfg.resolveRoute(cfg.model).primary
    val budget = contextBudget(cfg, maxEstimatedContextTokens, target).inputLimit
    var hasInvestigationResult = false
    repeat(6) {
        throwIfTurnCancelled()
        val instructions = listOf(toolExecutor.workspaceInstruction(readOnly = true)) +
            agentInstructionBlocks(cfg, hasInvestigationResult, includeCustomization = false)
        if (estimateAgentContext(cfg, target, system, tools, conversation, instructions) > budget)
            return subagentReport(false, "Limite de contexto atingido.", evidence)
        val payload = buildAgentRequestPayload(cfg.model, system, tools, conversation, instructions)
        val outcome = streamSingleModelCall(cfg, payload, StringBuilder(), StringBuilder(), mutableListOf()) { _, _ -> }
        throwIfTurnCancelled()
        if (outcome.errorMessage != null)
            return subagentReport(false, redact(outcome.errorMessage), evidence)
        appendAssistantTurn(conversation, outcome)
        if (outcome.toolCalls.isEmpty()) {
            val complete = outcome.stopReason != "max_tokens" && outcome.turnText.isNotBlank()
            return subagentReport(complete, redact(outcome.turnText), evidence)
        }
        if (guard.isRepeated(outcome.toolCalls) || evidence.size + outcome.toolCalls.size > 24)
            return subagentReport(false, "Limite de ferramentas ou ciclo repetitivo.", evidence)
        val blocks = outcome.toolCalls.map { call ->
            throwIfTurnCancelled()
            val result = if (call.name !in SUBAGENT_READ_TOOLS || call.validationError != null) {
                ToolExecutionResult(false, "Ferramenta não autorizada ou argumentos inválidos.", stepTitle = "Leitura recusada")
            } else executePreparedTool(call).also {
                if (call.producesInvestigationResult(it.ok)) hasInvestigationResult = true
            }
            evidence += buildJsonObject {
                put("tool", call.name)
                put("request", redact(call.input.toString()).take(500))
                put("ok", result.ok)
                put("result", redact(result.output).take(1_200))
            }
            buildToolResultBlock(call, result)
        }
        conversation += buildJsonObject { put("role", "user"); put("content", JsonArray(blocks)) }
    }
    return subagentReport(false, "Limite de etapas do subagente atingido.", evidence)
}
