package com.example.fcc.ui.screens

import android.app.Activity
import android.app.KeyguardManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.fcc.secrets.SecretMeta
import com.example.fcc.secrets.SecretStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
@Suppress("DEPRECATION")
internal fun rememberSecretVaultReveal(store: SecretStore, onError: (String) -> Unit): (SecretMeta) -> Unit {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val scope = rememberCoroutineScope()
    var authenticating by remember { mutableStateOf<SecretMeta?>(null) }
    var loading by remember { mutableStateOf(false) }
    var revealedLabel by remember { mutableStateOf("") }
    var revealedKey by remember { mutableStateOf<String?>(null) }
    var visibilityEpoch by remember { mutableStateOf(0) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val entry = authenticating
        authenticating = null
        if (result.resultCode == Activity.RESULT_OK && entry != null) {
            val epoch = visibilityEpoch
            loading = true
            scope.launch {
                val key = withContext(Dispatchers.IO) { runCatching { store.get(entry.name)?.value }.getOrNull() }
                loading = false
                if (epoch != visibilityEpoch || !lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) return@launch
                if (key == null) onError("Não foi possível abrir essa credencial.")
                else { revealedLabel = entry.label; revealedKey = key }
            }
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        visibilityEpoch++
        revealedKey = null
    }
    revealedKey?.let { key ->
        AlertDialog(
            onDismissRequest = { revealedKey = null },
            properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
            title = { Text(revealedLabel) },
            text = { Text(key, Modifier.verticalScroll(rememberScrollState()).clearAndSetSemantics {}) },
            confirmButton = { TextButton(onClick = { revealedKey = null }) { Text("Ocultar") } },
        )
    }
    return reveal@{ entry ->
        if (authenticating != null || loading || revealedKey != null) return@reveal
        val keyguard = context.getSystemService(KeyguardManager::class.java)
        if (keyguard?.isDeviceSecure != true) {
            onError("Configure o bloqueio de tela do Android para revelar credenciais.")
            return@reveal
        }
        val intent = keyguard.createConfirmDeviceCredentialIntent("Revelar credencial", entry.label)
        if (intent == null) {
            onError("Não foi possível confirmar o bloqueio de tela do Android.")
            return@reveal
        }
        authenticating = entry
        if (runCatching { launcher.launch(intent) }.isFailure) {
            authenticating = null
            onError("Não foi possível abrir a confirmação do Android.")
        }
    }
}
