package com.example.fcc.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.fcc.ui.ChatUiMessage
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import com.example.fcc.FccRuntime
import com.example.fcc.auth.DEEPSEEK_UNCONFIRMED_SESSION_PREFIX
import com.example.fcc.auth.DeepSeekChatLocation
import com.example.fcc.auth.openRecoveryChat
import com.example.fcc.ui.components.DeepSeekSessionWebView
import com.example.fcc.ui.components.WebConnectDialogFrame
import com.example.ui.theme.LocalFccColors

private fun isProviderChallenge(error: String): Boolean =
    error.contains("CHALLENGE_REQUIRED", ignoreCase = true)

internal fun isWebAccountConnectionError(error: String): Boolean {
    val message = error.trim().lowercase()
    return isProviderChallenge(error) || message == "missing credential for openai. configure an api key in providers." ||
        message == "missing credential for deepseek_web. configure an api key in providers." ||
        message.startsWith("sessão chatgpt exige autenticação") ||
        message.startsWith("sessão deepseek web exige autenticação") ||
        message.startsWith("conta deepseek web não conectada") ||
        message.startsWith("conta deepseek web desconectada") ||
        message.startsWith("sessão deepseek web expirada") ||
        message.startsWith("o deepseek solicitou novo login")
}

@Composable
internal fun AssistantErrorSection(
    message: ChatUiMessage,
    deepSeekScope: String?,
    onConnectAccount: () -> Unit,
) {
    val colors = LocalFccColors.current
    val error = message.streamErrorDetail ?: message.text
    val recovery = error.contains(DEEPSEEK_UNCONFIRMED_SESSION_PREFIX, ignoreCase = true)
    val deepSeekVerification = if (recovery) deepSeekScope != null && message.modelLabel.isNotBlank()
        else isProviderChallenge(error) && message.modelLabel.contains("deepseek", ignoreCase = true)
    var showVerification by remember(message.id) { mutableStateOf(false) }

    if (showVerification) {
        WebConnectDialogFrame(isFullWeb = true, onDismiss = { showVerification = false }) {
            Column(Modifier.fillMaxSize()) {
                Text(
                    if (recovery) "Confira a conversa original no DeepSeek. Abrir esta página não reenvia mensagens."
                    else "Conclua a verificação na página oficial do DeepSeek, se solicitada. Fechar esta tela não confirma a verificação nem reenvia mensagens.",
                    modifier = Modifier.padding(12.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textStrong,
                )
                OutlinedButton(
                    onClick = { showVerification = false },
                    modifier = Modifier.padding(horizontal = 12.dp).heightIn(min = 44.dp),
                ) { Text("Voltar à conversa") }
                val page = Modifier.weight(1f).fillMaxWidth()
                if (recovery) {
                    val context = LocalContext.current
                    val result by produceState<Result<DeepSeekChatLocation>?>(null, deepSeekScope, message.id) {
                        val bridge = FccRuntime.get(context).deepSeekWebBridge
                        val location = deepSeekScope?.let { bridge.openRecoveryChat(it, message.modelLabel) }
                        value = if (location != null) Result.success(location) else Result.failure(IllegalStateException())
                    }
                    val location = result?.getOrNull()
                    when {
                        result == null -> Text("Abrindo a conversa original…", modifier = page)
                        location == null -> Text("Não foi possível confirmar a conversa original desta conta.", modifier = page)
                        else -> DeepSeekSessionWebView(page, expectedChat = location)
                    }
                } else DeepSeekSessionWebView(page)
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = colors.errorBg,
        border = BorderStroke(1.dp, colors.error.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = if (isProviderChallenge(error)) "O provedor exige uma verificação. Conclua o CAPTCHA na página oficial antes de continuar." else error,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.error,
            )
            if (deepSeekVerification || isWebAccountConnectionError(error)) {
                OutlinedButton(
                    onClick = if (deepSeekVerification) ({ showVerification = true }) else onConnectAccount,
                    modifier = Modifier.heightIn(min = 44.dp),
                ) {
                    Text(if (deepSeekVerification && isProviderChallenge(error)) "Concluir verificação" else if (deepSeekVerification) "Abrir DeepSeek" else if (isProviderChallenge(error)) "Abrir conta" else "Conectar ChatGPT ou DeepSeek")
                }
            }
        }
    }
}
