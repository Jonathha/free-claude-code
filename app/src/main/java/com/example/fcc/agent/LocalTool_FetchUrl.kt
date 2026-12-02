package com.example.fcc.agent

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull

internal val LOCAL_TOOL_SECRET_PLACEHOLDER_PATTERN = Regex("\\{\\{secret:[A-Z][A-Z0-9_]{0,63}\\}\\}")

internal fun LocalToolExecutor.executeFetchUrl(args: JsonObject): ToolExecutionResult {
        val url = args["url"]?.jsonPrimitiveOrNull()?.contentOrNull?.trim().orEmpty()
        if (url.isEmpty()) {
            return ToolExecutionResult(false, "Erro de validação: argumento 'url' é obrigatório.", stepTitle = "URL ausente")
        }
        val method = (args["method"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "GET").trim().uppercase()
        if (method !in setOf("GET", "HEAD", "POST", "PUT", "PATCH", "DELETE")) {
            return ToolExecutionResult(false, "Método HTTP não permitido.", stepTitle = "Método inválido")
        }
        val bodyText = args["body"]?.jsonPrimitiveOrNull()?.contentOrNull
        val rawHeaders = (args["headers"] as? JsonObject)?.mapNotNull { (name, value) ->
            value.jsonPrimitiveOrNull()?.contentOrNull?.let { name to it }
        }?.toMap().orEmpty()
        val hasSecretPlaceholders = LOCAL_TOOL_SECRET_PLACEHOLDER_PATTERN.containsMatchIn(
            rawHeaders.values.joinToString("\n") + "\n" + bodyText.orEmpty()
        )
        val resolved = if (hasSecretPlaceholders) {
            val result = secretInjector.resolveHttp(url, rawHeaders, bodyText)
            result.request ?: return ToolExecutionResult(
                ok = false,
                output = result.error ?: "A credencial não foi autorizada para esta requisição.",
                stepTitle = "Credencial não autorizada",
                stepDetail = url.take(60),
            )
        } else {
            com.example.fcc.secrets.SecretHttpRequest(url, rawHeaders, bodyText)
        }

        return performFetchUrlRequest(url, method, hasSecretPlaceholders, resolved)
    }
