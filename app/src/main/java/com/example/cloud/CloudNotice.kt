package com.example.cloud

import android.content.Intent
import android.os.Process
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.example.fcc.integrity.ReleasePresence
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun CloudNotice(visible: Boolean) {
    if (!CloudRuntime.enabled) return
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var ready by remember { mutableStateOf<Long?>(null) }
    var dismissed by remember { mutableStateOf<Long?>(null) }
    var progress by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            withContext(Dispatchers.IO) {
                if (CloudRuntime.active != null) delay(1500)
                runCatching { CloudRuntime.confirm() }.onFailure {
                    android.util.Log.w("FCC", "Não foi possível confirmar a Nuvem", it)
                    return@withContext
                }
                while (true) {
                    val hash = ReleasePresence.authorizedHash()
                    if (hash == null) {
                        delay(5000)
                        continue
                    }
                    try {
                        ready = CloudSync.refresh(hash) { progress = it }
                        delay(900000)
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        android.util.Log.w("FCC", "Nuvem indisponível", e)
                        delay(60000)
                    }
                }
            }
        }
    }
    val revision = ready
    if (!visible) return
    progress?.let { label ->
        LinearProgressIndicator(Modifier.statusBarsPadding().fillMaxWidth().semantics { contentDescription = label })
        return
    }
    if (revision == null || revision == dismissed) return
    AlertDialog(
        onDismissRequest = { dismissed = revision },
        title = { Text(if (revision == 0L) "Nuvem removida" else "Atualização pronta") },
        text = { Text(if (revision == 0L) "Reabra para voltar à versão instalada."
            else "A revisão $revision foi verificada. Reabra o aplicativo para aplicar.") },
        confirmButton = {
            TextButton(onClick = {
                context.startActivity(Intent(context, ReopenActivity::class.java)
                    .putExtra("source", Process.myPid()).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
            }) { Text("REABRIR O APP") }
        },
        dismissButton = { TextButton(onClick = { dismissed = revision }) { Text("Agora não") } },
    )
}
