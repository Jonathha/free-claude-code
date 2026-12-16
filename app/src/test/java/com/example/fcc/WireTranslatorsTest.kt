package com.example.fcc

import com.example.fcc.model.ModelTarget
import com.example.fcc.model.ReasoningPreference
import com.example.fcc.proxy.WireTranslators
import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WireTranslatorsTest {

    @Test
    fun anthropicToOpenAiAndBackPreservesToolsAndThinking() {
        val anthropicReq = buildJsonObject {
            put("model", "claude-sonnet-4-6")
            put("system", "Be concise.")
            put("max_tokens", 1024)
            put("messages", buildJsonArray {
                add(buildJsonObject {
                    put("role", "user")
                    put("content", "List files in workspace")
                })
            })
            put("tools", buildJsonArray {
                add(buildJsonObject {
                    put("name", "list_dir")
                    put("description", "List directory")
                    put("input_schema", buildJsonObject {
                        put("type", "object")
                    })
                })
            })
        }
        val target = ModelTarget.fromRef("groq/llama-3.3-70b-versatile", ReasoningPreference.MEDIUM)
        val openAiReq = WireTranslators.anthropicToOpenAiChat(anthropicReq, target)
        assertEquals("llama-3.3-70b-versatile", openAiReq["model"]?.jsonPrimitiveOrNull()?.contentOrNull)
        assertEquals("medium", openAiReq["reasoning_effort"]?.jsonPrimitiveOrNull()?.contentOrNull)
        assertEquals(2, openAiReq["messages"]?.jsonArray?.size)
        assertEquals(1, openAiReq["tools"]?.jsonArray?.size)

        val openAiResp = buildJsonObject {
            put("id", "chatcmpl_123")
            put("choices", buildJsonArray {
                add(buildJsonObject {
                    put("finish_reason", "tool_calls")
                    put("message", buildJsonObject {
                        put("role", "assistant")
                        put("reasoning_content", "Checking workspace")
                        put("tool_calls", buildJsonArray {
                            add(buildJsonObject {
                                put("id", "call_99")
                                put("type", "function")
                                put("function", buildJsonObject {
                                    put("name", "list_dir")
                                    put("arguments", "{\"path\":\".\"}")
                                })
                            })
                        })
                    })
                })
            })
            put("usage", buildJsonObject {
                put("prompt_tokens", 12)
                put("completion_tokens", 8)
            })
        }

        val backToAnth = WireTranslators.openAiChatToAnthropicResponse(openAiResp, "claude-sonnet-4-6")
        assertEquals("tool_use", backToAnth["stop_reason"]?.jsonPrimitiveOrNull()?.contentOrNull)
        val blocks = backToAnth["content"]!!.jsonArray
        assertEquals("thinking", blocks[0].jsonObject["type"]?.jsonPrimitiveOrNull()?.contentOrNull)
        assertEquals("tool_use", blocks[1].jsonObject["type"]?.jsonPrimitiveOrNull()?.contentOrNull)
        assertEquals(12, backToAnth["usage"]!!.jsonObject["input_tokens"]?.jsonPrimitiveOrNull()?.intOrNull)
    }

    @Test
    fun anthropicToGeminiAndTokenCountWork() {
        val req = buildJsonObject {
            put("system", "Helper")
            put("messages", buildJsonArray {
                add(buildJsonObject {
                    put("role", "user")
                    put("content", "Hello Gemini proxy world!")
                })
            })
        }
        val tokens = WireTranslators.countAnthropicTokens(req)
        assertTrue(tokens >= 1)

        val target = ModelTarget.fromRef("gemini/gemini-2.5-flash", ReasoningPreference.OFF)
        val gemReq = WireTranslators.anthropicToGemini(req, target)
        assertEquals(0, gemReq["generationConfig"]?.jsonObject?.get("thinkingConfig")?.jsonObject?.get("thinkingBudget")?.jsonPrimitiveOrNull()?.intOrNull)
    }

    @Test
    fun codexResponsesAndSseTranslationWork() {
        val req = buildJsonObject {
            put("system", "Responda em português.")
            put("messages", buildJsonArray {
                add(buildJsonObject {
                    put("role", "user")
                    put("content", "Olá ChatGPT!")
                })
            })
        }
        val target = ModelTarget.fromRef("openai/gpt-5.3-codex", ReasoningPreference.MEDIUM)
        val codexPayload = WireTranslators.anthropicToCodexResponses(req, target)
        assertEquals("gpt-5.3-codex", codexPayload["model"]?.jsonPrimitiveOrNull()?.contentOrNull)
        assertEquals(false, codexPayload["store"]?.toString()?.toBooleanStrictOrNull())
        assertEquals(true, codexPayload["stream"]?.toString()?.toBooleanStrictOrNull())

        val sampleSse = """
            event: response.reasoning_summary_text.delta
            data: {"type":"response.reasoning_summary_text.delta","delta":"Analisando..."}

            event: response.output_text.delta
            data: {"type":"response.output_text.delta","delta":"Olá! "}

            event: response.output_text.delta
            data: {"type":"response.output_text.delta","delta":"Tudo certo."}

            event: response.completed
            data: {"type":"response.completed","response":{"usage":{"input_tokens":10,"output_tokens":5}}}
        """.trimIndent()

        val anth = WireTranslators.codexSseToAnthropicResponse(sampleSse, "openai/gpt-5.3-codex")
        val blocks = anth["content"]!!.jsonArray
        assertEquals("thinking", blocks[0].jsonObject["type"]?.jsonPrimitiveOrNull()?.contentOrNull)
        assertEquals("Analisando...", blocks[0].jsonObject["thinking"]?.jsonPrimitiveOrNull()?.contentOrNull)
        assertEquals("text", blocks[1].jsonObject["type"]?.jsonPrimitiveOrNull()?.contentOrNull)
        assertEquals("Olá! Tudo certo.", blocks[1].jsonObject["text"]?.jsonPrimitiveOrNull()?.contentOrNull)
        assertEquals(10, anth["usage"]!!.jsonObject["input_tokens"]?.jsonPrimitiveOrNull()?.intOrNull)
        assertEquals(5, anth["usage"]!!.jsonObject["output_tokens"]?.jsonPrimitiveOrNull()?.intOrNull)
    }

    @Test
    fun multimodalImageBlocksTranslateToCodexAndGemini() {
        val req = buildJsonObject {
            put("system", "Analise imagens.")
            put("messages", buildJsonArray {
                add(buildJsonObject {
                    put("role", "user")
                    put("content", buildJsonArray {
                        add(buildJsonObject {
                            put("type", "image")
                            put("source", buildJsonObject {
                                put("type", "base64")
                                put("media_type", "image/jpeg")
                                put("data", "AQID")
                            })
                        })
                        add(buildJsonObject {
                            put("type", "text")
                            put("text", "O que tem aqui?")
                        })
                    })
                })
            })
        }

        val codexTarget = ModelTarget.fromRef("openai/gpt-5.3-codex", ReasoningPreference.LOW)
        val codexPayload = WireTranslators.anthropicToCodexResponses(req, codexTarget)
        val codexContent = codexPayload["input"]!!.jsonArray[0].jsonObject["content"]!!.jsonArray
        assertEquals("input_image", codexContent[0].jsonObject["type"]?.jsonPrimitiveOrNull()?.contentOrNull)
        assertEquals("data:image/jpeg;base64,AQID", codexContent[0].jsonObject["image_url"]?.jsonPrimitiveOrNull()?.contentOrNull)
        assertEquals("input_text", codexContent[1].jsonObject["type"]?.jsonPrimitiveOrNull()?.contentOrNull)

        val geminiTarget = ModelTarget.fromRef("gemini/gemini-2.5-flash", ReasoningPreference.CLIENT)
        val geminiPayload = WireTranslators.anthropicToGemini(req, geminiTarget)
        val geminiParts = geminiPayload["contents"]!!.jsonArray[0].jsonObject["parts"]!!.jsonArray
        assertEquals("image/jpeg", geminiParts[0].jsonObject["inlineData"]?.jsonObject?.get("mimeType")?.jsonPrimitiveOrNull()?.contentOrNull)
        assertEquals("AQID", geminiParts[0].jsonObject["inlineData"]?.jsonObject?.get("data")?.jsonPrimitiveOrNull()?.contentOrNull)
    }

    @Test
    fun codexToolCallingAndGeminiThoughtSignatureRoundTrip() {
        val reqWithTools = buildJsonObject {
            put("system", "Agent system prompt")
            put("tools", buildJsonArray {
                add(buildJsonObject {
                    put("name", "run_terminal_command")
                    put("description", "Executes a shell command")
                    put("input_schema", buildJsonObject {
                        put("type", "object")
                        put("properties", buildJsonObject {
                            put("command", buildJsonObject { put("type", "string") })
                        })
                    })
                })
            })
            put("messages", buildJsonArray {
                add(buildJsonObject { put("role", "user"); put("content", "Check pwd") })
                add(buildJsonObject {
                    put("role", "assistant")
                    put("content", buildJsonArray {
                        add(buildJsonObject {
                            put("type", "tool_use")
                            put("id", "call_abc")
                            put("name", "run_terminal_command")
                            put("input", buildJsonObject { put("command", "pwd") })
                        })
                    })
                })
                add(buildJsonObject {
                    put("role", "user")
                    put("content", buildJsonArray {
                        add(buildJsonObject {
                            put("type", "tool_result")
                            put("tool_use_id", "call_abc")
                            put("content", "/data/user/0/app/files/workspace")
                        })
                    })
                })
            })
        }

        val codexTarget = ModelTarget.fromRef("openai/gpt-5.3-codex", ReasoningPreference.LOW)
        val codexReq = WireTranslators.anthropicToCodexResponses(reqWithTools, codexTarget)
        assertEquals(1, codexReq["tools"]?.jsonArray?.size)
        val inputItems = codexReq["input"]!!.jsonArray
        assertEquals("message", inputItems[0].jsonObject["type"]?.jsonPrimitiveOrNull()?.contentOrNull)
        assertEquals("function_call", inputItems[1].jsonObject["type"]?.jsonPrimitiveOrNull()?.contentOrNull)
        assertEquals("call_abc", inputItems[1].jsonObject["call_id"]?.jsonPrimitiveOrNull()?.contentOrNull)
        assertEquals("function_call_output", inputItems[2].jsonObject["type"]?.jsonPrimitiveOrNull()?.contentOrNull)
        assertEquals("/data/user/0/app/files/workspace", inputItems[2].jsonObject["output"]?.jsonPrimitiveOrNull()?.contentOrNull)

        val codexToolSse = """
            event: response.output_item.added
            data: {"type":"response.output_item.added","item":{"id":"fc_1","type":"function_call","call_id":"call_xyz","name":"run_terminal_command","arguments":""}}

            event: response.function_call_arguments.delta
            data: {"type":"response.function_call_arguments.delta","item_id":"fc_1","delta":"{\"command\":\"ls\"}"}

            event: response.output_item.done
            data: {"type":"response.output_item.done","item":{"id":"fc_1","type":"function_call","call_id":"call_xyz","name":"run_terminal_command","arguments":"{\"command\":\"ls\"}"}}

            event: response.completed
            data: {"type":"response.completed","response":{"usage":{"input_tokens":20,"output_tokens":10}}}
        """.trimIndent()
        val parsedToolResp = WireTranslators.codexSseToAnthropicResponse(codexToolSse, "openai/gpt-5.3-codex")
        assertEquals("tool_use", parsedToolResp["stop_reason"]?.jsonPrimitiveOrNull()?.contentOrNull)
        val toolBlock = parsedToolResp["content"]!!.jsonArray.first().jsonObject
        assertEquals("call_xyz", toolBlock["id"]?.jsonPrimitiveOrNull()?.contentOrNull)
        assertEquals("run_terminal_command", toolBlock["name"]?.jsonPrimitiveOrNull()?.contentOrNull)

        // Gemini thoughtSignature preservation
        val gemResp = buildJsonObject {
            put("candidates", buildJsonArray {
                add(buildJsonObject {
                    put("content", buildJsonObject {
                        put("parts", buildJsonArray {
                            add(buildJsonObject {
                                put("functionCall", buildJsonObject {
                                    put("name", "run_terminal_command")
                                    put("args", buildJsonObject { put("command", "id") })
                                })
                                put("thoughtSignature", "sig_gem_999")
                            })
                        })
                    })
                })
            })
        }
        val anthFromGem = WireTranslators.geminiToAnthropicResponse(gemResp, "gemini/gemini-2.5-flash")
        val gemToolId = anthFromGem["content"]!!.jsonArray[0].jsonObject["id"]?.jsonPrimitiveOrNull()?.contentOrNull!!
        assertEquals("sig_gem_999", WireTranslators.getGeminiThoughtSignature(gemToolId))
    }
}
