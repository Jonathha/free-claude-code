package com.example.fcc.agent

import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal fun StreamAccumulator.finishThinkingStep(block: StreamActiveBlock) {
    if (block.signature.isNotEmpty()) nativeThinkingBlocks += buildJsonObject {
        put("type", "thinking")
        put("thinking", block.buffer.toString())
        put("signature", block.signature.toString())
    }
    if (block.isPublicSummary && errorMessage == null) {
        reportNativePublicActivity(block.buffer.toString())
        if (activePublicActivityId != null && activePublicActivityId == nativePublicActivityId)
            finishPublicActivity()
    }
}
