package com.example.fcc.agent

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import java.util.UUID

internal fun StreamAccumulator.handleBlockStart(evt: JsonObject) {
    val index = evt["index"]?.jsonPrimitiveOrNull()?.contentOrNull?.toIntOrNull() ?: 0
    val block = evt["content_block"] as? JsonObject ?: return
    val blockType = block["type"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "text"
    when (blockType) {
        "tool_use" -> {
            val toolId = block["id"]?.jsonPrimitiveOrNull()?.contentOrNull
                ?.takeIf { it.isNotBlank() }
                ?: "toolu_${UUID.randomUUID().toString().take(10)}"
            val toolName = block["name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "tool"
            val stepId = UUID.randomUUID().toString()
            val initialInput = block["input"] as? JsonObject
            val blockAcc = StreamActiveBlock(
                type = "tool_use",
                id = toolId,
                name = toolName,
                stepId = stepId,
            )
            if (initialInput != null && initialInput.isNotEmpty()) {
                blockAcc.buffer.append(initialInput.toString())
            }
            activeBlocks[index] = blockAcc
            if (toolName == CONVERSATION_TITLE_TOOL) return
            flushPublicActivityText()
            if (!canCarryDeepSeekActivity) finishPublicActivity()

            val (title, detail, iconKind) = toolExecutor.describePendingStep(
                toolName,
                initialInput ?: JsonObject(emptyMap()),
            )
            val redact = toolExecutor.secretRedactor.snapshot()
            steps += AgentStepRecord(
                id = stepId,
                title = redact(title),
                detail = redact(detail),
                toolName = toolName,
                status = AgentStepStatus.RUNNING,
                iconKind = iconKind,
                textOffset = visibleText.length,
            )
            emitProgress(AgentPhase.PLANNING_STEP, redact(title))
        }
        "thinking" -> {
            val thinking = StreamActiveBlock("thinking", "", "", UUID.randomUUID().toString())
            val initial = block["thinking"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
            thinking.buffer.append(initial)
            thinking.signature.append(block["signature"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty())
            activeBlocks[index] = thinking
            if (initial.isNotEmpty()) {
                turnThinking.append(initial)
                thinkingText.append(initial)
            }
            publishDelta(AgentPhase.PLANNING_STEP, turnThinking.length)
        }
        "redacted_thinking" -> {
            if (!block["data"]?.jsonPrimitiveOrNull()?.contentOrNull.isNullOrBlank())
                nativeThinkingBlocks += block
            publishDelta(AgentPhase.PLANNING_STEP, turnThinking.length)
        }
        else -> {
            activeBlocks[index] = StreamActiveBlock("text", "", "", "")
        }
    }
}
