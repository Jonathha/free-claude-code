package com.example.fcc.agent

import com.example.fcc.secrets.SecretRequestOutcome
import com.example.fcc.secrets.SecretSpecParser
import kotlinx.serialization.json.JsonObject

internal suspend fun LocalToolExecutor.executeRequestSecret(args: JsonObject): ToolExecutionResult {
        val parsed = SecretSpecParser.parse(args)
        val spec = parsed.spec ?: return ToolExecutionResult(
            ok = false,
            output = parsed.error ?: "Pedido de credencial inválido.",
            stepTitle = "Pedido de credencial inválido",
        )

        val fieldsToRequest = runCatching {
            spec.fields.filter { spec.replace || !secretBroker.contains(it.name) }
        }.getOrElse {
            return ToolExecutionResult(
                ok = false,
                output = "Não foi possível acessar o cofre criptografado. Nenhuma credencial foi alterada.",
                stepTitle = "Cofre indisponível",
            )
        }
        if (fieldsToRequest.isEmpty()) {
            val names = spec.fields.joinToString(", ") { it.name }
            return ToolExecutionResult(
                ok = true,
                output = "Credenciais já cadastradas: $names. Nenhum valor foi disponibilizado ao modelo.",
                stepTitle = "Credenciais disponíveis",
                stepDetail = names,
            )
        }

        return when (val outcome = secretBroker.request(spec.copy(fields = fieldsToRequest))) {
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
