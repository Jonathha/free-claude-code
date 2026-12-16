package com.example.fcc.agent

import com.example.fcc.secrets.CredentialConversationContext
import com.example.fcc.secrets.SecretRequestOutcome
import com.example.fcc.secrets.SecretSpecParser
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.serialization.json.JsonObject

internal suspend fun LocalToolExecutor.executeRequestSecret(args: JsonObject): ToolExecutionResult {
        val parsed = SecretSpecParser.parse(args)
        val spec = parsed.spec ?: return ToolExecutionResult(
            ok = false,
            output = parsed.error ?: "Pedido de credencial inválido.",
            stepTitle = "Pedido de credencial inválido",
        )

        val owner = currentCoroutineContext()[CredentialConversationContext] ?: return ToolExecutionResult(
            ok = false,
            output = "O formulário seguro só está disponível em uma conversa ativa no aplicativo.",
            stepTitle = "Formulário indisponível",
        )
        return when (val outcome = secretBroker.request(spec, owner)) {
            is SecretRequestOutcome.Saved -> {
                val names = outcome.names.joinToString(", ")
                ToolExecutionResult(
                    ok = true,
                    output = "Credenciais salvas com segurança: $names. Os valores permanecem no cofre e não foram retornados.",
                    stepTitle = "Credenciais salvas",
                    stepDetail = names,
                )
            }
            SecretRequestOutcome.Cancelled -> ToolExecutionResult(
                ok = false,
                output = "O usuário cancelou a solicitação de credenciais.",
                stepTitle = "Solicitação cancelada",
            )
        }
    }
