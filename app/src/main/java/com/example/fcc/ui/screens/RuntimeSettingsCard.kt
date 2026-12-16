package com.example.fcc.ui.screens

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.fcc.model.FccConfig
import com.example.fcc.proxy.AdminAccess
import com.example.fcc.ui.components.FccSectionCard
import com.example.ui.theme.LocalFccColors

@Composable
internal fun RuntimeSettingsCard(
    config: FccConfig,
    onSaveRuntime: (port: Int, authEnabled: Boolean, authToken: String, rateLimit: Int, rateWindow: Int, maxConc: Int, maxAttempts: Int, readTimeout: Double) -> Unit,
) {
    val colors = LocalFccColors.current
    val state = rememberRuntimeSettingsFormState(config)
    FccSectionCard(
        title = "Proxy & Segurança",
        subtitle = "Restrito ao localhost (127.0.0.1)",
        trailing = {
            Icon(Icons.Default.Settings, contentDescription = null, tint = colors.muted)
        },
    ) {
        RuntimeAuthRow(authEnabled = state.authEnabled, onAuthEnabledChange = state.onAuthEnabledChange)
        Spacer(modifier = Modifier.height(10.dp))
        RuntimePortTokenRow(state.portStr, state.onPortChange, state.authToken, state.onAuthTokenChange)
        Spacer(modifier = Modifier.height(8.dp))
        if (com.example.BuildConfig.FCC_EMBEDDED_OC && (!state.authEnabled || !AdminAccess.validProxyToken(state.authToken))) {
            androidx.compose.material3.Text(
                "Ao iniciar o OpenCode neste aparelho, o FCC ativa a autenticação e gera um token se o atual tiver menos de 24 caracteres. Se o token mudar, atualize os clientes do proxy.",
                color = colors.textStrong,
            )
            androidx.compose.material3.TextButton(onClick = {
                state.onAuthTokenChange(AdminAccess.newProxyToken())
                state.onAuthEnabledChange(true)
            }) { androidx.compose.material3.Text("Gerar token para salvar") }
        }
        RuntimeRateRow(
            state.rateLimitStr, state.onRateLimitChange,
            state.rateWindowStr, state.onRateWindowChange,
            state.concStr, state.onConcChange,
        )
        Spacer(modifier = Modifier.height(8.dp))
        RuntimeAttemptsRow(state.attemptsStr, state.onAttemptsChange, state.timeoutStr, state.onTimeoutChange)
        Spacer(modifier = Modifier.height(12.dp))
        RuntimeSaveButton { state.applyTo(config, onSaveRuntime) }
    }
}
