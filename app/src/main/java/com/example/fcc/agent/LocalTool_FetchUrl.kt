package com.example.fcc.agent

import com.example.fcc.proxy.WireTranslators.jsonPrimitiveOrNull
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

internal val LOCAL_TOOL_SECRET_PLACEHOLDER_PATTERN = Regex("\\{\\{secret:[A-Z][A-Z0-9_]{0,63}\\}\\}")

internal suspend fun LocalToolExecutor.executeFetchUrl(args: JsonObject): ToolExecutionResult {
        val url = args["url"]?.jsonPrimitiveOrNull()?.contentOrNull?.trim().orEmpty()
        if (url.isEmpty()) {
            return ToolExecutionResult(false, "Erro de validação: argumento 'url' é obrigatório.", stepTitle = "URL ausente")
        }
        val method = (args["method"]?.jsonPrimitiveOrNull()?.contentOrNull ?: "GET").trim().uppercase()
        if (method !in setOf("GET", "HEAD", "POST", "PUT", "PATCH", "DELETE")) {
            return ToolExecutionResult(false, "Método HTTP não permitido.", stepTitle = "Método inválido")
        }
        val responseFormat = (args["response_format"] as? kotlinx.serialization.json.JsonPrimitive)
            ?.takeIf { it.isString }?.content ?: if ("response_format" in args) "" else "raw"
        if (responseFormat !in setOf("raw", "text")) return ToolExecutionResult(false,
            "response_format deve ser raw ou text.", stepTitle = "Formato inválido")
        val bodyText = args["body"]?.jsonPrimitiveOrNull()?.contentOrNull
        val rawHeaders = (args["headers"] as? JsonObject)?.mapNotNull { (name, value) ->
            value.jsonPrimitiveOrNull()?.contentOrNull?.let { name to it }
        }?.toMap().orEmpty()
        val names = LOCAL_TOOL_SECRET_PLACEHOLDER_PATTERN.findAll(
            rawHeaders.values.joinToString("\n") + "\n" + bodyText.orEmpty()
        ).map { it.value.removePrefix("{{secret:").removeSuffix("}}") }.toSet()
        val hasSecretPlaceholders = names.isNotEmpty()
        if (responseFormat == "text" && (method != "GET" || bodyText != null || hasSecretPlaceholders))
            return ToolExecutionResult(false, "response_format=text somente em GET público sem corpo ou credenciais do cofre; use raw.",
                stepTitle = "Formato incompatível")
        val resolved = if (hasSecretPlaceholders) {
            val target = url.toHttpUrlOrNull()
            if (target == null || !target.isHttps || target.port != 443 || target.fragment != null ||
                target.username.isNotEmpty() || target.password.isNotEmpty() ||
                rawHeaders.keys.any { it.equals("Host", true) || it.equals("Proxy-Authorization", true) }
            ) {
                return ToolExecutionResult(false, "Destino ou cabeçalhos incompatíveis com credenciais.",
                    stepTitle = "Requisição não autorizada")
            }
            if (!authorizeCredentialRequest(method, target, rawHeaders, bodyText, names)) {
                return ToolExecutionResult(false, "A requisição com credencial não foi autorizada.",
                    stepTitle = "Requisição não autorizada")
            }
            val result = secretInjector.resolveHttp(target.toString(), rawHeaders, bodyText)
            result.request ?: return ToolExecutionResult(
                ok = false,
                output = result.error ?: "A credencial não foi autorizada para esta requisição.",
                stepTitle = "Credencial não autorizada",
                stepDetail = url.take(60),
            )
        } else {
            com.example.fcc.secrets.SecretHttpRequest(url, rawHeaders, bodyText)
        }

        if (hasSecretPlaceholders) currentCoroutineContext().ensureActive()
        return performFetchUrlRequest(url, method, hasSecretPlaceholders, resolved, responseFormat == "text")
    }
