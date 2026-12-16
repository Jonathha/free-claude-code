package com.example.fcc.agent

import com.example.fcc.secrets.CredentialConversationContext
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.put
import okhttp3.HttpUrl

internal suspend fun LocalToolExecutor.authorizeCredentialRequest(
    method: String, url: HttpUrl, headers: Map<String, String>, body: String?, names: Set<String>,
): Boolean {
    val context = currentCoroutineContext()[CredentialConversationContext] ?: return false
    val limit = 12_000
    val preview = (runCatching {
        val redact = secretRedactor.snapshot()
        redact(buildString {
            appendLine(url.toString())
            headers.forEach { (name, value) -> appendLine("$name: $value") }
            if (body != null) appendLine().append(body)
        })
    }.getOrNull() ?: return false).takeIf { it.length <= limit } ?: return false
    return credentialGate.authorize(context.conversationId, method, url.toString(), names, preview)
}

internal suspend fun LocalToolExecutor.executeListSavedCredentials(): ToolExecutionResult {
    val context = currentCoroutineContext()[CredentialConversationContext]
    if (context == null || !credentialGate.authorizeListing(context.conversationId)) {
        return ToolExecutionResult(false, "A consulta ao Cofre não foi autorizada.", stepTitle = "Consulta não autorizada")
    }
    currentCoroutineContext().ensureActive()
    return runCatching {
        val entries = secretBroker.listCredentialMetadata()
        val output = buildJsonArray {
            for (entry in entries) add(buildJsonObject {
                put("name", entry.name)
                put("label", entry.label)
                put("hosts", buildJsonArray { entry.hosts.forEach { add(it) } })
            })
        }
        ToolExecutionResult(true, output.toString(), stepTitle = "Rótulos autorizados do Cofre")
    }.getOrElse {
        ToolExecutionResult(false, "Não foi possível consultar o Cofre.", stepTitle = "Cofre indisponível")
    }
}
