package com.example.fcc.proxy

import com.example.fcc.model.ModelTarget
import com.example.fcc.model.ReasoningPreference
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.util.UUID

object WireTranslators {

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
        explicitNulls = false
    }

    private val geminiThoughtSignatures = java.util.Collections.synchronizedMap(
        object : LinkedHashMap<String, String>(128, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>?): Boolean = size > 128
        }
    )

    fun recordGeminiThoughtSignature(toolUseId: String, signature: String?) {
        if (toolUseId.isNotBlank() && !signature.isNullOrBlank()) {
            geminiThoughtSignatures[toolUseId] = signature
        }
    }

    fun getGeminiThoughtSignature(toolUseId: String): String? =
        if (toolUseId.isBlank()) null else geminiThoughtSignatures[toolUseId]

    fun parseObject(raw: String): JsonObject = json.parseToJsonElement(raw).jsonObject

    fun countAnthropicTokens(req: JsonObject): Int {
        var chars = 0
        req["system"]?.let { sys ->
            chars += extractTextLength(sys)
        }
        req["messages"]?.jsonArray?.forEach { msg ->
            chars += extractTextLength(msg)
        }
        req["tools"]?.jsonArray?.forEach { tool ->
            chars += tool.toString().length
        }
        return (chars / 4).coerceAtLeast(1)
    }

    private fun extractTextLength(element: JsonElement): Int {
        return when (element) {
            is JsonPrimitive -> element.contentOrNull?.length ?: 0
            is JsonArray -> element.sumOf { extractTextLength(it) }
            is JsonObject -> {
                var sum = 0
                element.forEach { (k, v) ->
                    sum += when (k) {
                        "text", "thinking", "name" -> v.jsonPrimitiveOrNull()?.contentOrNull?.length ?: 0
                        "input", "content" -> if (v is JsonObject || v is JsonArray) v.toString().length else extractTextLength(v)
                        "source" -> 0 // skip raw base64 blob length in rough char estimate
                        else -> if (v is JsonArray || v is JsonObject) extractTextLength(v) else 0
                    }
                }
                sum
            }
        }
    }

    fun JsonElement.jsonPrimitiveOrNull(): JsonPrimitive? = this as? JsonPrimitive

    fun anthropicToOpenAiChat(req: JsonObject, target: ModelTarget): JsonObject {
        val messagesOut = mutableListOf<JsonElement>()
        val sysText = extractAnthropicSystemText(req["system"])
        if (sysText.isNotBlank()) {
            messagesOut += buildJsonObject {
                put("role", "system")
                put("content", sysText)
            }
        }

        val inputMessages = req["messages"]?.jsonArray.orEmpty()
        for (msgEl in inputMessages) {
            val msg = msgEl.jsonObject
            val role = msg["role"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "user"
            val contentEl = msg["content"]
            if (contentEl is JsonPrimitive) {
                messagesOut += buildJsonObject {
                    put("role", role)
                    put("content", contentEl.contentOrNull.orEmpty())
                }
                continue
            }
            if (contentEl !is JsonArray) continue

            if (role == "assistant") {
                val textBuf = StringBuilder()
                val reasoningBuf = StringBuilder()
                val toolCalls = mutableListOf<JsonObject>()
                for (blockEl in contentEl) {
                    val block = blockEl as? JsonObject ?: continue
                    when (block["type"]?.jsonPrimitiveOrNull()?.contentOrNull) {
                        "text" -> textBuf.append(block["text"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty())
                        "thinking" -> reasoningBuf.append(block["thinking"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty())
                        "tool_use" -> {
                            val id = block["id"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "call_${UUID.randomUUID().toString().take(8)}"
                            val name = block["name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "tool"
                            val args = block["input"]?.toString() ?: "{}"
                            toolCalls += buildJsonObject {
                                put("id", id)
                                put("type", "function")
                                put("function", buildJsonObject {
                                    put("name", name)
                                    put("arguments", args)
                                })
                            }
                        }
                    }
                }
                messagesOut += buildJsonObject {
                    put("role", "assistant")
                    if (textBuf.isNotEmpty() || toolCalls.isEmpty()) {
                        put("content", textBuf.toString())
                    } else {
                        put("content", JsonNull)
                    }
                    if (reasoningBuf.isNotEmpty()) {
                        put("reasoning_content", reasoningBuf.toString())
                    }
                    if (toolCalls.isNotEmpty()) {
                        put("tool_calls", JsonArray(toolCalls))
                    }
                }
            } else {
                val userParts = mutableListOf<JsonElement>()
                for (blockEl in contentEl) {
                    val block = blockEl as? JsonObject ?: continue
                    when (block["type"]?.jsonPrimitiveOrNull()?.contentOrNull) {
                        "text" -> {
                            userParts += buildJsonObject {
                                put("type", "text")
                                put("text", block["text"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty())
                            }
                        }
                        "image" -> {
                            val src = block["source"] as? JsonObject ?: continue
                            val srcType = src["type"]?.jsonPrimitiveOrNull()?.contentOrNull
                            val imageUrl = if (srcType == "base64") {
                                val mime = src["media_type"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "image/png"
                                val data = src["data"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
                                "data:$mime;base64,$data"
                            } else {
                                src["url"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
                            }
                            if (imageUrl.isNotBlank()) {
                                userParts += buildJsonObject {
                                    put("type", "image_url")
                                    put("image_url", buildJsonObject { put("url", imageUrl) })
                                }
                            }
                        }
                        "tool_result" -> {
                            if (userParts.isNotEmpty()) {
                                messagesOut += buildUserMessage(userParts)
                                userParts.clear()
                            }
                            val toolUseId = block["tool_use_id"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
                            val toolText = extractAnthropicSystemText(block["content"])
                            messagesOut += buildJsonObject {
                                put("role", "tool")
                                put("tool_call_id", toolUseId)
                                put("content", toolText)
                            }
                        }
                    }
                }
                if (userParts.isNotEmpty()) {
                    messagesOut += buildUserMessage(userParts)
                }
            }
        }

        val out = linkedMapOf<String, JsonElement>()
        out["model"] = JsonPrimitive(target.modelId)
        out["messages"] = JsonArray(messagesOut)
        req["max_tokens"]?.jsonPrimitiveOrNull()?.intOrNull?.let { out["max_tokens"] = JsonPrimitive(it) }
        req["temperature"]?.jsonPrimitiveOrNull()?.doubleOrNull?.let { out["temperature"] = JsonPrimitive(it) }
        req["top_p"]?.jsonPrimitiveOrNull()?.doubleOrNull?.let { out["top_p"] = JsonPrimitive(it) }
        req["stream"]?.jsonPrimitiveOrNull()?.booleanOrNull?.let { out["stream"] = JsonPrimitive(it) }
        req["stop_sequences"]?.let { stops ->
            if (stops is JsonArray && stops.isNotEmpty()) out["stop"] = stops
        }

        val tools = req["tools"] as? JsonArray
        if (!tools.isNullOrEmpty()) {
            val openAiTools = tools.mapNotNull { el ->
                val obj = el as? JsonObject ?: return@mapNotNull null
                val name = obj["name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: return@mapNotNull null
                val desc = obj["description"]?.jsonPrimitiveOrNull()?.contentOrNull
                val params = obj["input_schema"] ?: buildJsonObject {
                    put("type", "object")
                    put("properties", buildJsonObject {})
                }
                buildJsonObject {
                    put("type", "function")
                    put("function", buildJsonObject {
                        put("name", name)
                        if (desc != null) put("description", desc)
                        put("parameters", params)
                    })
                }
            }
            if (openAiTools.isNotEmpty()) {
                out["tools"] = JsonArray(openAiTools)
            }
        }

        val toolChoice = req["tool_choice"] as? JsonObject
        if (toolChoice != null) {
            when (toolChoice["type"]?.jsonPrimitiveOrNull()?.contentOrNull) {
                "auto" -> out["tool_choice"] = JsonPrimitive("auto")
                "any" -> out["tool_choice"] = JsonPrimitive("required")
                "none" -> out["tool_choice"] = JsonPrimitive("none")
                "tool" -> toolChoice["name"]?.jsonPrimitiveOrNull()?.contentOrNull?.let { name ->
                    out["tool_choice"] = buildJsonObject {
                        put("type", "function")
                        put("function", buildJsonObject { put("name", name) })
                    }
                }
            }
        }

        applyOpenAiReasoning(out, req, target)
        return JsonObject(out)
    }

    private fun applyOpenAiReasoning(
        out: MutableMap<String, JsonElement>,
        originalReq: JsonObject,
        target: ModelTarget,
    ) {
        val effort = resolveEffortString(target.reasoning, originalReq)
        if (target.providerId == "nvidia_nim") {
            if (effort == "off") {
                out["chat_template_kwargs"] = buildJsonObject { put("enable_thinking", false) }
            } else if (effort != null) {
                out["chat_template_kwargs"] = buildJsonObject { put("enable_thinking", true) }
            }
            return
        }
        if (effort == "off") {
            out["reasoning_effort"] = JsonPrimitive("none")
        } else if (effort != null) {
            out["reasoning_effort"] = JsonPrimitive(effort)
        }
    }

    private fun resolveEffortString(pref: ReasoningPreference, originalReq: JsonObject): String? {
        return when (pref) {
            ReasoningPreference.OFF -> "off"
            ReasoningPreference.LOW -> "low"
            ReasoningPreference.MEDIUM -> "medium"
            ReasoningPreference.HIGH -> "high"
            ReasoningPreference.XHIGH, ReasoningPreference.MAX -> "high"
            ReasoningPreference.CLIENT, ReasoningPreference.INHERIT -> {
                val thinking = originalReq["thinking"] as? JsonObject
                val type = thinking?.get("type")?.jsonPrimitiveOrNull()?.contentOrNull
                when (type) {
                    "disabled" -> "off"
                    "enabled", "adaptive" -> {
                        val budget = thinking["budget_tokens"]?.jsonPrimitiveOrNull()?.intOrNull ?: 8192
                        when {
                            budget <= 2048 -> "low"
                            budget <= 8192 -> "medium"
                            else -> "high"
                        }
                    }
                    else -> originalReq["reasoning_effort"]?.jsonPrimitiveOrNull()?.contentOrNull
                }
            }
        }
    }

    fun openAiChatToAnthropicResponse(openAiResp: JsonObject, requestedModel: String): JsonObject {
        val choice = openAiResp["choices"]?.jsonArray?.firstOrNull() as? JsonObject
        val message = choice?.get("message") as? JsonObject
        val contentBlocks = mutableListOf<JsonElement>()

        val reasoning = message?.get("reasoning_content")?.jsonPrimitiveOrNull()?.contentOrNull
            ?: message?.get("reasoning")?.jsonPrimitiveOrNull()?.contentOrNull
        if (!reasoning.isNullOrEmpty()) {
            contentBlocks += buildJsonObject {
                put("type", "thinking")
                put("thinking", reasoning)
            }
        }

        val text = message?.get("content")?.jsonPrimitiveOrNull()?.contentOrNull
        if (!text.isNullOrEmpty()) {
            contentBlocks += buildJsonObject {
                put("type", "text")
                put("text", text)
            }
        }

        val toolCalls = message?.get("tool_calls") as? JsonArray
        toolCalls?.forEach { tcEl ->
            val tc = tcEl as? JsonObject ?: return@forEach
            val fn = tc["function"] as? JsonObject ?: return@forEach
            val argsRaw = fn["arguments"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "{}"
            val parsedInput = runCatching { json.parseToJsonElement(argsRaw) }
                .getOrElse { buildJsonObject {} }
            contentBlocks += buildJsonObject {
                put("type", "tool_use")
                put("id", tc["id"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "toolu_${UUID.randomUUID().toString().take(12)}")
                put("name", fn["name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "tool")
                put("input", parsedInput)
            }
        }

        if (contentBlocks.isEmpty()) {
            contentBlocks += buildJsonObject {
                put("type", "text")
                put("text", "")
            }
        }

        val finishReason = choice?.get("finish_reason")?.jsonPrimitiveOrNull()?.contentOrNull
        val stopReason = when (finishReason) {
            "tool_calls" -> "tool_use"
            "length" -> "max_tokens"
            else -> if (!toolCalls.isNullOrEmpty()) "tool_use" else "end_turn"
        }

        val usage = openAiResp["usage"] as? JsonObject
        val inputTokens = usage?.get("prompt_tokens")?.jsonPrimitiveOrNull()?.intOrNull ?: 0
        val outputTokens = usage?.get("completion_tokens")?.jsonPrimitiveOrNull()?.intOrNull ?: 0

        return buildJsonObject {
            put("id", openAiResp["id"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "msg_${UUID.randomUUID().toString().take(16)}")
            put("type", "message")
            put("role", "assistant")
            put("model", requestedModel)
            put("content", JsonArray(contentBlocks))
            put("stop_reason", stopReason)
            put("stop_sequence", JsonNull)
            put("usage", buildJsonObject {
                put("input_tokens", inputTokens)
                put("output_tokens", outputTokens)
            })
        }
    }

    fun anthropicToGemini(req: JsonObject, target: ModelTarget): JsonObject {
        val out = linkedMapOf<String, JsonElement>()
        val sysText = extractAnthropicSystemText(req["system"])
        if (sysText.isNotBlank()) {
            out["systemInstruction"] = buildJsonObject {
                put("parts", buildJsonArray {
                    add(buildJsonObject { put("text", sysText) })
                })
            }
        }

        val idToName = mutableMapOf<String, String>()
        val contents = mutableListOf<JsonElement>()
        req["messages"]?.jsonArray?.forEach { msgEl ->
            val msg = msgEl.jsonObject
            val role = if (msg["role"]?.jsonPrimitiveOrNull()?.contentOrNull == "assistant") "model" else "user"
            val contentEl = msg["content"]
            val parts = mutableListOf<JsonElement>()
            if (contentEl is JsonPrimitive) {
                parts += buildJsonObject { put("text", contentEl.contentOrNull.orEmpty()) }
            } else if (contentEl is JsonArray) {
                for (blockEl in contentEl) {
                    val block = blockEl as? JsonObject ?: continue
                    when (block["type"]?.jsonPrimitiveOrNull()?.contentOrNull) {
                        "text" -> parts += buildJsonObject {
                            put("text", block["text"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty())
                        }
                        "image" -> {
                            val src = block["source"] as? JsonObject ?: continue
                            if (src["type"]?.jsonPrimitiveOrNull()?.contentOrNull == "base64") {
                                parts += buildJsonObject {
                                    put("inlineData", buildJsonObject {
                                        put("mimeType", src["media_type"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "image/png")
                                        put("data", src["data"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty())
                                    })
                                }
                            }
                        }
                        "tool_use" -> {
                            val id = block["id"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
                            val name = block["name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "tool"
                            if (id.isNotBlank()) idToName[id] = name
                            val sig = getGeminiThoughtSignature(id)
                            parts += buildJsonObject {
                                put("functionCall", buildJsonObject {
                                    put("name", name)
                                    put("args", block["input"] ?: buildJsonObject {})
                                })
                                if (!sig.isNullOrBlank()) {
                                    put("thoughtSignature", sig)
                                }
                            }
                        }
                        "tool_result" -> {
                            val toolUseId = block["tool_use_id"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
                            val name = idToName[toolUseId] ?: "tool"
                            val resultText = extractAnthropicSystemText(block["content"])
                            parts += buildJsonObject {
                                put("functionResponse", buildJsonObject {
                                    put("name", name)
                                    put("response", buildJsonObject { put("result", resultText) })
                                })
                            }
                        }
                    }
                }
            }
            if (parts.isNotEmpty()) {
                contents += buildJsonObject {
                    put("role", role)
                    put("parts", JsonArray(parts))
                }
            }
        }
        out["contents"] = JsonArray(contents)

        val tools = req["tools"] as? JsonArray
        if (!tools.isNullOrEmpty()) {
            val decls = tools.mapNotNull { el ->
                val obj = el as? JsonObject ?: return@mapNotNull null
                val name = obj["name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: return@mapNotNull null
                val desc = obj["description"]?.jsonPrimitiveOrNull()?.contentOrNull
                val params = sanitizeSchemaForGemini(obj["input_schema"])
                buildJsonObject {
                    put("name", name)
                    if (desc != null) put("description", desc)
                    if (params != null) put("parameters", params)
                }
            }
            if (decls.isNotEmpty()) {
                out["tools"] = buildJsonArray {
                    add(buildJsonObject { put("functionDeclarations", JsonArray(decls)) })
                }
            }
        }

        val genCfg = linkedMapOf<String, JsonElement>()
        req["max_tokens"]?.jsonPrimitiveOrNull()?.intOrNull?.let { genCfg["maxOutputTokens"] = JsonPrimitive(it) }
        req["temperature"]?.jsonPrimitiveOrNull()?.doubleOrNull?.let { genCfg["temperature"] = JsonPrimitive(it) }
        req["top_p"]?.jsonPrimitiveOrNull()?.doubleOrNull?.let { genCfg["topP"] = JsonPrimitive(it) }
        (req["stop_sequences"] as? JsonArray)?.takeIf { it.isNotEmpty() }?.let { genCfg["stopSequences"] = it }

        val effort = resolveEffortString(target.reasoning, req)
        if (effort == "off") {
            genCfg["thinkingConfig"] = buildJsonObject { put("thinkingBudget", 0) }
        } else if (effort != null) {
            val budget = when (effort) {
                "low" -> 2048
                "medium" -> 8192
                else -> 16384
            }
            genCfg["thinkingConfig"] = buildJsonObject {
                put("thinkingBudget", budget)
                put("includeThoughts", true)
            }
        }
        if (genCfg.isNotEmpty()) {
            out["generationConfig"] = JsonObject(genCfg)
        }
        return JsonObject(out)
    }

    fun geminiToAnthropicResponse(gemResp: JsonObject, requestedModel: String): JsonObject {
        val candidate = gemResp["candidates"]?.jsonArray?.firstOrNull() as? JsonObject
        val parts = (candidate?.get("content") as? JsonObject)?.get("parts") as? JsonArray
        val contentBlocks = mutableListOf<JsonElement>()
        var hasToolUse = false

        parts?.forEach { pEl ->
            val p = pEl as? JsonObject ?: return@forEach
            val isThought = p["thought"]?.jsonPrimitiveOrNull()?.booleanOrNull == true
            val text = p["text"]?.jsonPrimitiveOrNull()?.contentOrNull
            if (text != null) {
                contentBlocks += if (isThought) {
                    buildJsonObject {
                        put("type", "thinking")
                        put("thinking", text)
                    }
                } else {
                    buildJsonObject {
                        put("type", "text")
                        put("text", text)
                    }
                }
            }
            val fnCall = p["functionCall"] as? JsonObject
            if (fnCall != null) {
                hasToolUse = true
                val callId = "toolu_${UUID.randomUUID().toString().take(12)}"
                val sig = p["thoughtSignature"]?.jsonPrimitiveOrNull()?.contentOrNull
                recordGeminiThoughtSignature(callId, sig)
                contentBlocks += buildJsonObject {
                    put("type", "tool_use")
                    put("id", callId)
                    put("name", fnCall["name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "tool")
                    put("input", fnCall["args"] ?: buildJsonObject {})
                }
            }
        }

        if (contentBlocks.isEmpty()) {
            contentBlocks += buildJsonObject {
                put("type", "text")
                put("text", "")
            }
        }

        val finishReason = candidate?.get("finishReason")?.jsonPrimitiveOrNull()?.contentOrNull
        val stopReason = when {
            hasToolUse -> "tool_use"
            finishReason == "MAX_TOKENS" -> "max_tokens"
            else -> "end_turn"
        }
        val usage = gemResp["usageMetadata"] as? JsonObject
        val inTokens = usage?.get("promptTokenCount")?.jsonPrimitiveOrNull()?.intOrNull ?: 0
        val outTokens = usage?.get("candidatesTokenCount")?.jsonPrimitiveOrNull()?.intOrNull ?: 0

        return buildJsonObject {
            put("id", "msg_${UUID.randomUUID().toString().take(16)}")
            put("type", "message")
            put("role", "assistant")
            put("model", requestedModel)
            put("content", JsonArray(contentBlocks))
            put("stop_reason", stopReason)
            put("stop_sequence", JsonNull)
            put("usage", buildJsonObject {
                put("input_tokens", inTokens)
                put("output_tokens", outTokens)
            })
        }
    }

    fun openAiChatToGemini(req: JsonObject, target: ModelTarget): JsonObject {
        val anthropicSynthetic = buildJsonObject {
            put("model", req["model"]?.jsonPrimitiveOrNull()?.contentOrNull ?: target.fullRef)
            val msgs = req["messages"] as? JsonArray ?: JsonArray(emptyList())
            val systemParts = mutableListOf<String>()
            val converted = mutableListOf<JsonElement>()
            for (mEl in msgs) {
                val m = mEl as? JsonObject ?: continue
                val role = m["role"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "user"
                if (role == "system" || role == "developer") {
                    systemParts += extractAnthropicSystemText(m["content"])
                } else {
                    converted += m
                }
            }
            if (systemParts.isNotEmpty()) put("system", systemParts.joinToString("\n\n"))
            put("messages", JsonArray(converted))
            req["max_tokens"]?.let { put("max_tokens", it) }
            req["temperature"]?.let { put("temperature", it) }
            req["top_p"]?.let { put("top_p", it) }
        }
        return anthropicToGemini(anthropicSynthetic, target)
    }

    fun geminiToOpenAiChatResponse(gemResp: JsonObject, requestedModel: String): JsonObject {
        val anth = geminiToAnthropicResponse(gemResp, requestedModel)
        val contentBlocks = anth["content"]?.jsonArray.orEmpty()
        val text = contentBlocks
            .filter { (it as? JsonObject)?.get("type")?.jsonPrimitiveOrNull()?.contentOrNull == "text" }
            .joinToString("") { (it as JsonObject)["text"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty() }
        val reasoning = contentBlocks
            .filter { (it as? JsonObject)?.get("type")?.jsonPrimitiveOrNull()?.contentOrNull == "thinking" }
            .joinToString("") { (it as JsonObject)["thinking"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty() }
        val toolCalls = contentBlocks
            .filter { (it as? JsonObject)?.get("type")?.jsonPrimitiveOrNull()?.contentOrNull == "tool_use" }
            .map {
                val obj = it as JsonObject
                buildJsonObject {
                    put("id", obj["id"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "call_1")
                    put("type", "function")
                    put("function", buildJsonObject {
                        put("name", obj["name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "tool")
                        put("arguments", obj["input"]?.toString() ?: "{}")
                    })
                }
            }
        val usage = anth["usage"]?.jsonObject
        return buildJsonObject {
            put("id", "chatcmpl_${UUID.randomUUID().toString().take(16)}")
            put("object", "chat.completion")
            put("created", System.currentTimeMillis() / 1000L)
            put("model", requestedModel)
            put("choices", buildJsonArray {
                add(buildJsonObject {
                    put("index", 0)
                    put("message", buildJsonObject {
                        put("role", "assistant")
                        put("content", text)
                        if (reasoning.isNotBlank()) put("reasoning_content", reasoning)
                        if (toolCalls.isNotEmpty()) put("tool_calls", JsonArray(toolCalls))
                    })
                    put("finish_reason", if (toolCalls.isNotEmpty()) "tool_calls" else "stop")
                })
            })
            put("usage", buildJsonObject {
                put("prompt_tokens", usage?.get("input_tokens")?.jsonPrimitiveOrNull()?.intOrNull ?: 0)
                put("completion_tokens", usage?.get("output_tokens")?.jsonPrimitiveOrNull()?.intOrNull ?: 0)
                put("total_tokens", (usage?.get("input_tokens")?.jsonPrimitiveOrNull()?.intOrNull ?: 0) +
                    (usage?.get("output_tokens")?.jsonPrimitiveOrNull()?.intOrNull ?: 0))
            })
        }
    }

    fun openAiResponsesToOpenAiChat(req: JsonObject, target: ModelTarget): JsonObject {
        val messagesOut = mutableListOf<JsonElement>()
        req["instructions"]?.jsonPrimitiveOrNull()?.contentOrNull?.takeIf { it.isNotBlank() }?.let { instr ->
            messagesOut += buildJsonObject {
                put("role", "system")
                put("content", instr)
            }
        }
        val input = req["input"]
        when (input) {
            is JsonPrimitive -> messagesOut += buildJsonObject {
                put("role", "user")
                put("content", input.contentOrNull.orEmpty())
            }
            is JsonArray -> {
                for (itemEl in input) {
                    val item = itemEl as? JsonObject ?: continue
                    val type = item["type"]?.jsonPrimitiveOrNull()?.contentOrNull
                    when (type) {
                        "function_call_output" -> {
                            messagesOut += buildJsonObject {
                                put("role", "tool")
                                put("tool_call_id", item["call_id"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty())
                                put("content", extractAnthropicSystemText(item["output"]))
                            }
                        }
                        "function_call" -> {
                            messagesOut += buildJsonObject {
                                put("role", "assistant")
                                put("content", JsonNull)
                                put("tool_calls", buildJsonArray {
                                    add(buildJsonObject {
                                        put("id", item["call_id"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "call_1")
                                        put("type", "function")
                                        put("function", buildJsonObject {
                                            put("name", item["name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "tool")
                                            put("arguments", item["arguments"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "{}")
                                        })
                                    })
                                })
                            }
                        }
                        else -> {
                            val role = item["role"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "user"
                            val txt = extractAnthropicSystemText(item["content"])
                            messagesOut += buildJsonObject {
                                put("role", role)
                                put("content", txt)
                            }
                        }
                    }
                }
            }
            else -> {}
        }

        val out = linkedMapOf<String, JsonElement>()
        out["model"] = JsonPrimitive(target.modelId)
        out["messages"] = JsonArray(messagesOut)
        req["max_output_tokens"]?.jsonPrimitiveOrNull()?.intOrNull?.let { out["max_tokens"] = JsonPrimitive(it) }
        req["temperature"]?.jsonPrimitiveOrNull()?.doubleOrNull?.let { out["temperature"] = JsonPrimitive(it) }
        req["top_p"]?.jsonPrimitiveOrNull()?.doubleOrNull?.let { out["top_p"] = JsonPrimitive(it) }
        req["stream"]?.jsonPrimitiveOrNull()?.booleanOrNull?.let { out["stream"] = JsonPrimitive(it) }
        (req["tools"] as? JsonArray)?.takeIf { it.isNotEmpty() }?.let { toolsArr ->
            val mapped = toolsArr.mapNotNull { tEl ->
                val t = tEl as? JsonObject ?: return@mapNotNull null
                if (t["type"]?.jsonPrimitiveOrNull()?.contentOrNull != "function") return@mapNotNull null
                buildJsonObject {
                    put("type", "function")
                    put("function", buildJsonObject {
                        put("name", t["name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: return@mapNotNull null)
                        t["description"]?.jsonPrimitiveOrNull()?.contentOrNull?.let { put("description", it) }
                        put("parameters", t["parameters"] ?: buildJsonObject { put("type", "object") })
                    })
                }
            }
            if (mapped.isNotEmpty()) out["tools"] = JsonArray(mapped)
        }
        applyOpenAiReasoning(out, req, target)
        return JsonObject(out)
    }

    fun openAiChatToResponses(chatResp: JsonObject, requestedModel: String): JsonObject {
        val choice = chatResp["choices"]?.jsonArray?.firstOrNull() as? JsonObject
        val msg = choice?.get("message") as? JsonObject
        val output = mutableListOf<JsonElement>()
        val text = msg?.get("content")?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
        if (text.isNotEmpty()) {
            output += buildJsonObject {
                put("id", "msg_${UUID.randomUUID().toString().take(12)}")
                put("type", "message")
                put("status", "completed")
                put("role", "assistant")
                put("content", buildJsonArray {
                    add(buildJsonObject {
                        put("type", "output_text")
                        put("text", text)
                    })
                })
            }
        }
        (msg?.get("tool_calls") as? JsonArray)?.forEach { tcEl ->
            val tc = tcEl as? JsonObject ?: return@forEach
            val fn = tc["function"] as? JsonObject ?: return@forEach
            output += buildJsonObject {
                put("id", "fc_${UUID.randomUUID().toString().take(12)}")
                put("type", "function_call")
                put("status", "completed")
                put("call_id", tc["id"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "call_1")
                put("name", fn["name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "tool")
                put("arguments", fn["arguments"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "{}")
            }
        }
        val usage = chatResp["usage"] as? JsonObject
        val inTok = usage?.get("prompt_tokens")?.jsonPrimitiveOrNull()?.intOrNull ?: 0
        val outTok = usage?.get("completion_tokens")?.jsonPrimitiveOrNull()?.intOrNull ?: 0
        return buildJsonObject {
            put("id", "resp_${UUID.randomUUID().toString().take(16)}")
            put("object", "response")
            put("created_at", System.currentTimeMillis() / 1000L)
            put("status", "completed")
            put("model", requestedModel)
            put("output", JsonArray(output))
            put("output_text", text)
            put("usage", buildJsonObject {
                put("input_tokens", inTok)
                put("output_tokens", outTok)
                put("total_tokens", inTok + outTok)
            })
        }
    }

    fun anthropicToOpenAiChatFromAnthropicResponse(anthResp: JsonObject, requestedModel: String): JsonObject {
        val contentBlocks = anthResp["content"]?.jsonArray.orEmpty()
        val text = contentBlocks
            .filter { (it as? JsonObject)?.get("type")?.jsonPrimitiveOrNull()?.contentOrNull == "text" }
            .joinToString("") { (it as JsonObject)["text"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty() }
        val toolCalls = contentBlocks
            .filter { (it as? JsonObject)?.get("type")?.jsonPrimitiveOrNull()?.contentOrNull == "tool_use" }
            .map {
                val obj = it as JsonObject
                buildJsonObject {
                    put("id", obj["id"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "call_1")
                    put("type", "function")
                    put("function", buildJsonObject {
                        put("name", obj["name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "tool")
                        put("arguments", obj["input"]?.toString() ?: "{}")
                    })
                }
            }
        val usage = anthResp["usage"]?.jsonObject
        val inTok = usage?.get("input_tokens")?.jsonPrimitiveOrNull()?.intOrNull ?: 0
        val outTok = usage?.get("output_tokens")?.jsonPrimitiveOrNull()?.intOrNull ?: 0
        return buildJsonObject {
            put("id", anthResp["id"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "chatcmpl_${UUID.randomUUID().toString().take(12)}")
            put("object", "chat.completion")
            put("created", System.currentTimeMillis() / 1000L)
            put("model", requestedModel)
            put("choices", buildJsonArray {
                add(buildJsonObject {
                    put("index", 0)
                    put("message", buildJsonObject {
                        put("role", "assistant")
                        put("content", text)
                        if (toolCalls.isNotEmpty()) put("tool_calls", JsonArray(toolCalls))
                    })
                    put("finish_reason", if (toolCalls.isNotEmpty()) "tool_calls" else "stop")
                })
            })
            put("usage", buildJsonObject {
                put("prompt_tokens", inTok)
                put("completion_tokens", outTok)
                put("total_tokens", inTok + outTok)
            })
        }
    }

    fun anthropicResponseToGemini(anthResp: JsonObject): JsonObject {
        val contentBlocks = anthResp["content"]?.jsonArray.orEmpty()
        val parts = mutableListOf<JsonElement>()
        contentBlocks.forEach { el ->
            val obj = el as? JsonObject ?: return@forEach
            when (obj["type"]?.jsonPrimitiveOrNull()?.contentOrNull) {
                "thinking" -> parts += buildJsonObject {
                    put("thought", true)
                    put("text", obj["thinking"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty())
                }
                "text" -> parts += buildJsonObject {
                    put("text", obj["text"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty())
                }
                "tool_use" -> parts += buildJsonObject {
                    put("functionCall", buildJsonObject {
                        put("name", obj["name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "tool")
                        put("args", obj["input"] ?: buildJsonObject {})
                    })
                }
            }
        }
        val usage = anthResp["usage"]?.jsonObject
        val inTok = usage?.get("input_tokens")?.jsonPrimitiveOrNull()?.intOrNull ?: 0
        val outTok = usage?.get("output_tokens")?.jsonPrimitiveOrNull()?.intOrNull ?: 0
        return buildJsonObject {
            put("candidates", buildJsonArray {
                add(buildJsonObject {
                    put("content", buildJsonObject {
                        put("role", "model")
                        put("parts", JsonArray(parts))
                    })
                    put("finishReason", "STOP")
                    put("index", 0)
                })
            })
            put("usageMetadata", buildJsonObject {
                put("promptTokenCount", inTok)
                put("candidatesTokenCount", outTok)
                put("totalTokenCount", inTok + outTok)
            })
        }
    }

    fun emitAnthropicSseFromComplete(anthResp: JsonObject): String {
        val sb = StringBuilder()
        val msgId = anthResp["id"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "msg_1"
        val model = anthResp["model"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "claude-sonnet-4-6"
        val usage = anthResp["usage"]?.jsonObject
        val inTok = usage?.get("input_tokens")?.jsonPrimitiveOrNull()?.intOrNull ?: 0
        val outTok = usage?.get("output_tokens")?.jsonPrimitiveOrNull()?.intOrNull ?: 0
        val stopReason = anthResp["stop_reason"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "end_turn"

        fun event(name: String, data: JsonObject) {
            sb.append("event: ").append(name).append('\n')
            sb.append("data: ").append(data.toString()).append("\n\n")
        }

        event("message_start", buildJsonObject {
            put("type", "message_start")
            put("message", buildJsonObject {
                put("id", msgId)
                put("type", "message")
                put("role", "assistant")
                put("model", model)
                put("content", JsonArray(emptyList()))
                put("stop_reason", JsonNull)
                put("stop_sequence", JsonNull)
                put("usage", buildJsonObject {
                    put("input_tokens", inTok)
                    put("output_tokens", 0)
                })
            })
        })

        val blocks = anthResp["content"]?.jsonArray.orEmpty()
        blocks.forEachIndexed { idx, el ->
            val block = el as? JsonObject ?: return@forEachIndexed
            val bType = block["type"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "text"
            when (bType) {
                "thinking" -> {
                    event("content_block_start", buildJsonObject {
                        put("type", "content_block_start")
                        put("index", idx)
                        put("content_block", buildJsonObject {
                            put("type", "thinking")
                            put("thinking", "")
                        })
                    })
                    event("content_block_delta", buildJsonObject {
                        put("type", "content_block_delta")
                        put("index", idx)
                        put("delta", buildJsonObject {
                            put("type", "thinking_delta")
                            put("thinking", block["thinking"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty())
                        })
                    })
                }
                "tool_use" -> {
                    event("content_block_start", buildJsonObject {
                        put("type", "content_block_start")
                        put("index", idx)
                        put("content_block", buildJsonObject {
                            put("type", "tool_use")
                            put("id", block["id"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "toolu_$idx")
                            put("name", block["name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "tool")
                            put("input", buildJsonObject {})
                        })
                    })
                    event("content_block_delta", buildJsonObject {
                        put("type", "content_block_delta")
                        put("index", idx)
                        put("delta", buildJsonObject {
                            put("type", "input_json_delta")
                            put("partial_json", block["input"]?.toString() ?: "{}")
                        })
                    })
                }
                else -> {
                    event("content_block_start", buildJsonObject {
                        put("type", "content_block_start")
                        put("index", idx)
                        put("content_block", buildJsonObject {
                            put("type", "text")
                            put("text", "")
                        })
                    })
                    event("content_block_delta", buildJsonObject {
                        put("type", "content_block_delta")
                        put("index", idx)
                        put("delta", buildJsonObject {
                            put("type", "text_delta")
                            put("text", block["text"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty())
                        })
                    })
                }
            }
            event("content_block_stop", buildJsonObject {
                put("type", "content_block_stop")
                put("index", idx)
            })
        }

        event("message_delta", buildJsonObject {
            put("type", "message_delta")
            put("delta", buildJsonObject {
                put("stop_reason", stopReason)
                put("stop_sequence", JsonNull)
            })
            put("usage", buildJsonObject { put("output_tokens", outTok) })
        })
        event("message_stop", buildJsonObject { put("type", "message_stop") })
        return sb.toString()
    }

    private fun buildUserMessage(parts: List<JsonElement>): JsonObject {
        return if (parts.size == 1) {
            val single = parts.first() as? JsonObject
            if (single?.get("type")?.jsonPrimitiveOrNull()?.contentOrNull == "text") {
                buildJsonObject {
                    put("role", "user")
                    put("content", single["text"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty())
                }
            } else {
                buildJsonObject {
                    put("role", "user")
                    put("content", JsonArray(parts))
                }
            }
        } else {
            buildJsonObject {
                put("role", "user")
                put("content", JsonArray(parts))
            }
        }
    }

    private fun extractAnthropicSystemText(el: JsonElement?): String {
        return when (el) {
            null, is JsonNull -> ""
            is JsonPrimitive -> el.contentOrNull.orEmpty()
            is JsonArray -> el.mapNotNull { item ->
                when (item) {
                    is JsonPrimitive -> item.contentOrNull
                    is JsonObject -> item["text"]?.jsonPrimitiveOrNull()?.contentOrNull
                    else -> null
                }
            }.joinToString("\n")
            is JsonObject -> el["text"]?.jsonPrimitiveOrNull()?.contentOrNull ?: el.toString()
        }
    }

    private fun sanitizeSchemaForGemini(schema: JsonElement?): JsonElement? {
        if (schema == null || schema is JsonNull) return null
        if (schema !is JsonObject) return schema
        val out = linkedMapOf<String, JsonElement>()
        schema.forEach { (k, v) ->
            when (k) {
                "\$schema", "additionalProperties", "default" -> {}
                "properties" -> if (v is JsonObject) {
                    val props = linkedMapOf<String, JsonElement>()
                    v.forEach { (pk, pv) -> sanitizeSchemaForGemini(pv)?.let { props[pk] = it } }
                    out["properties"] = JsonObject(props)
                }
                "items" -> sanitizeSchemaForGemini(v)?.let { out["items"] = it }
                else -> out[k] = v
            }
        }
        return JsonObject(out)
    }

    fun anthropicToCodexResponses(req: JsonObject, target: ModelTarget): JsonObject {
        val instructions = extractAnthropicSystemText(req["system"])
            .ifBlank { "You are a helpful coding and general assistant." }
        val inputItems = mutableListOf<JsonElement>()
        req["messages"]?.jsonArray?.forEach { msgEl ->
            val msg = msgEl as? JsonObject ?: return@forEach
            val role = msg["role"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "user"
            val textType = if (role == "assistant") "output_text" else "input_text"
            val parts = mutableListOf<JsonElement>()
            var emittedStructuredItem = false

            fun flushMessageParts() {
                if (parts.isNotEmpty()) {
                    inputItems += buildJsonObject {
                        put("type", "message")
                        put("role", role)
                        put("content", JsonArray(parts.toList()))
                    }
                    parts.clear()
                    emittedStructuredItem = true
                }
            }

            val contentEl = msg["content"]
            when (contentEl) {
                is JsonPrimitive -> {
                    val text = contentEl.contentOrNull.orEmpty()
                    if (text.isNotEmpty()) {
                        parts += buildJsonObject {
                            put("type", textType)
                            put("text", text)
                        }
                    }
                }
                is JsonArray -> {
                    for (blockEl in contentEl) {
                        val block = blockEl as? JsonObject ?: continue
                        when (block["type"]?.jsonPrimitiveOrNull()?.contentOrNull) {
                            "text" -> {
                                val text = block["text"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
                                if (text.isNotEmpty()) {
                                    parts += buildJsonObject {
                                        put("type", textType)
                                        put("text", text)
                                    }
                                }
                            }
                            "image" -> if (role != "assistant") {
                                val src = block["source"] as? JsonObject ?: continue
                                val srcType = src["type"]?.jsonPrimitiveOrNull()?.contentOrNull
                                val imageUrl = if (srcType == "base64") {
                                    val mime = src["media_type"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "image/jpeg"
                                    val data = src["data"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
                                    if (data.isNotBlank()) "data:$mime;base64,$data" else ""
                                } else {
                                    src["url"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
                                }
                                if (imageUrl.isNotBlank()) {
                                    parts += buildJsonObject {
                                        put("type", "input_image")
                                        put("image_url", imageUrl)
                                    }
                                }
                            }
                            "tool_use" -> {
                                flushMessageParts()
                                val callId = block["id"]?.jsonPrimitiveOrNull()?.contentOrNull
                                    ?: "call_${UUID.randomUUID().toString().take(8)}"
                                val name = block["name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "tool"
                                val args = block["input"]?.toString() ?: "{}"
                                inputItems += buildJsonObject {
                                    put("type", "function_call")
                                    put("call_id", callId)
                                    put("name", name)
                                    put("arguments", args)
                                }
                                emittedStructuredItem = true
                            }
                            "tool_result" -> {
                                flushMessageParts()
                                val callId = block["tool_use_id"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
                                val outputText = extractAnthropicSystemText(block["content"])
                                inputItems += buildJsonObject {
                                    put("type", "function_call_output")
                                    put("call_id", callId)
                                    put("output", outputText)
                                }
                                emittedStructuredItem = true
                            }
                        }
                    }
                }
                else -> {
                    val text = extractAnthropicSystemText(contentEl)
                    if (text.isNotEmpty()) {
                        parts += buildJsonObject {
                            put("type", textType)
                            put("text", text)
                        }
                    }
                }
            }
            flushMessageParts()
            if (!emittedStructuredItem) {
                inputItems += buildJsonObject {
                    put("type", "message")
                    put("role", role)
                    put("content", buildJsonArray {
                        add(buildJsonObject {
                            put("type", textType)
                            put("text", "")
                        })
                    })
                }
            }
        }

        val out = linkedMapOf<String, JsonElement>()
        out["model"] = JsonPrimitive(target.modelId)
        out["instructions"] = JsonPrimitive(instructions)
        out["input"] = JsonArray(inputItems)
        out["store"] = JsonPrimitive(false)
        out["stream"] = JsonPrimitive(true)

        val tools = req["tools"] as? JsonArray
        if (!tools.isNullOrEmpty()) {
            val mappedTools = tools.mapNotNull { el ->
                val obj = el as? JsonObject ?: return@mapNotNull null
                val name = obj["name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: return@mapNotNull null
                val desc = obj["description"]?.jsonPrimitiveOrNull()?.contentOrNull
                val params = obj["input_schema"] ?: buildJsonObject {
                    put("type", "object")
                    put("properties", buildJsonObject {})
                }
                buildJsonObject {
                    put("type", "function")
                    put("name", name)
                    if (desc != null) put("description", desc)
                    put("parameters", params)
                }
            }
            if (mappedTools.isNotEmpty()) {
                out["tools"] = JsonArray(mappedTools)
            }
        }

        val toolChoice = req["tool_choice"] as? JsonObject
        if (toolChoice != null) {
            when (toolChoice["type"]?.jsonPrimitiveOrNull()?.contentOrNull) {
                "auto" -> out["tool_choice"] = JsonPrimitive("auto")
                "any" -> out["tool_choice"] = JsonPrimitive("required")
                "none" -> out["tool_choice"] = JsonPrimitive("none")
                "tool" -> toolChoice["name"]?.jsonPrimitiveOrNull()?.contentOrNull?.let { name ->
                    out["tool_choice"] = buildJsonObject {
                        put("type", "function")
                        put("name", name)
                    }
                }
            }
        }

        val effort = resolveEffortString(target.reasoning, req)
        if (effort != null && effort != "off") {
            out["reasoning"] = buildJsonObject {
                put("effort", effort)
                put("summary", "auto")
            }
        } else if (effort == "off") {
            out["reasoning"] = buildJsonObject { put("effort", "none") }
        }
        return JsonObject(out)
    }

    fun codexSseToAnthropicResponse(rawSse: String, requestedModel: String): JsonObject {
        val textBuf = StringBuilder()
        val thinkBuf = StringBuilder()
        data class PendingCodexCall(val callId: String, val name: String, val args: StringBuilder = StringBuilder())
        val toolCallsByItemId = linkedMapOf<String, PendingCodexCall>()
        val completedToolCalls = mutableListOf<Triple<String, String, String>>()
        var inTok = 0
        var outTok = 0
        for (line in rawSse.lineSequence()) {
            if (!line.startsWith("data:")) continue
            val data = line.removePrefix("data:").trim()
            if (data.isBlank() || data == "[DONE]") continue
            val obj = runCatching { parseObject(data) }.getOrNull() ?: continue
            when (obj["type"]?.jsonPrimitiveOrNull()?.contentOrNull) {
                "response.output_text.delta" -> {
                    textBuf.append(obj["delta"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty())
                }
                "response.reasoning_summary_text.delta" -> {
                    thinkBuf.append(obj["delta"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty())
                }
                "response.output_item.added" -> {
                    val item = obj["item"] as? JsonObject
                    if (item?.get("type")?.jsonPrimitiveOrNull()?.contentOrNull == "function_call") {
                        val itemId = item["id"]?.jsonPrimitiveOrNull()?.contentOrNull ?: UUID.randomUUID().toString()
                        val callId = item["call_id"]?.jsonPrimitiveOrNull()?.contentOrNull ?: itemId
                        val name = item["name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "tool"
                        val argsInit = item["arguments"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
                        toolCallsByItemId[itemId] = PendingCodexCall(callId, name, StringBuilder(argsInit))
                    }
                }
                "response.function_call_arguments.delta" -> {
                    val itemId = obj["item_id"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
                    val delta = obj["delta"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
                    toolCallsByItemId[itemId]?.args?.append(delta)
                }
                "response.output_item.done" -> {
                    val item = obj["item"] as? JsonObject
                    if (item?.get("type")?.jsonPrimitiveOrNull()?.contentOrNull == "function_call") {
                        val itemId = item["id"]?.jsonPrimitiveOrNull()?.contentOrNull.orEmpty()
                        val pending = toolCallsByItemId.remove(itemId)
                        val callId = item["call_id"]?.jsonPrimitiveOrNull()?.contentOrNull
                            ?: pending?.callId
                            ?: "toolu_${UUID.randomUUID().toString().take(8)}"
                        val name = item["name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: pending?.name ?: "tool"
                        val args = item["arguments"]?.jsonPrimitiveOrNull()?.contentOrNull
                            ?: pending?.args?.toString().orEmpty()
                        completedToolCalls += Triple(callId, name, args.ifBlank { "{}" })
                    }
                }
                "response.completed" -> {
                    val resp = obj["response"] as? JsonObject
                    val usage = resp?.get("usage") as? JsonObject
                    inTok = usage?.get("input_tokens")?.jsonPrimitiveOrNull()?.intOrNull ?: inTok
                    outTok = usage?.get("output_tokens")?.jsonPrimitiveOrNull()?.intOrNull ?: outTok
                    if (textBuf.isEmpty()) {
                        resp?.get("output_text")?.jsonPrimitiveOrNull()?.contentOrNull?.let { textBuf.append(it) }
                    }
                    if (completedToolCalls.isEmpty() && toolCallsByItemId.isEmpty()) {
                        (resp?.get("output") as? JsonArray)?.forEach { outEl ->
                            val item = outEl as? JsonObject ?: return@forEach
                            if (item["type"]?.jsonPrimitiveOrNull()?.contentOrNull == "function_call") {
                                val callId = item["call_id"]?.jsonPrimitiveOrNull()?.contentOrNull
                                    ?: "toolu_${UUID.randomUUID().toString().take(8)}"
                                val name = item["name"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "tool"
                                val args = item["arguments"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "{}"
                                completedToolCalls += Triple(callId, name, args.ifBlank { "{}" })
                            }
                        }
                    }
                }
            }
        }
        toolCallsByItemId.values.forEach { pending ->
            completedToolCalls += Triple(pending.callId, pending.name, pending.args.toString().ifBlank { "{}" })
        }

        val blocks = mutableListOf<JsonElement>()
        if (thinkBuf.isNotEmpty()) {
            blocks += buildJsonObject {
                put("type", "thinking")
                put("thinking", thinkBuf.toString())
            }
        }
        if (textBuf.isNotEmpty() || completedToolCalls.isEmpty()) {
            blocks += buildJsonObject {
                put("type", "text")
                put("text", textBuf.toString())
            }
        }
        completedToolCalls.forEach { (callId, name, argsRaw) ->
            val parsedInput = runCatching { json.parseToJsonElement(argsRaw) }.getOrElse { buildJsonObject {} }
            blocks += buildJsonObject {
                put("type", "tool_use")
                put("id", callId)
                put("name", name)
                put("input", parsedInput)
            }
        }
        val stopReason = if (completedToolCalls.isNotEmpty()) "tool_use" else "end_turn"
        return buildJsonObject {
            put("id", "msg_${UUID.randomUUID().toString().take(16)}")
            put("type", "message")
            put("role", "assistant")
            put("model", requestedModel)
            put("content", JsonArray(blocks))
            put("stop_reason", stopReason)
            put("stop_sequence", JsonNull)
            put("usage", buildJsonObject {
                put("input_tokens", inTok)
                put("output_tokens", outTok)
            })
        }
    }
}

