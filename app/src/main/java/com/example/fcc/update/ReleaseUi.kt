package com.example.fcc.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

private data class UpdateSurface(
    val checkFailure: String?,
    val retry: (() -> Unit)?,
    val ready: Boolean,
    val apkCode: Int?,
    val openDetails: () -> Unit,
)

private val LocalUpdateSurface = compositionLocalOf<UpdateSurface?> { null }

@Composable
internal fun ReleaseUpdateHost(content: @Composable () -> Unit) {
    if (BuildConfig.FCC_UPDATE_BASE_URL.isBlank() || BuildConfig.FCC_UPDATE_PUBLIC_KEY.isBlank()) {
        content()
        return
    }
    val context = LocalContext.current
    val application = context.applicationContext
    val controller by produceState<ReleaseController?>(null, application) {
        value = withContext(Dispatchers.IO) {
            ReleaseController.from(application, BuildConfig.FCC_UPDATE_BASE_URL,
                BuildConfig.FCC_UPDATE_PUBLIC_KEY, BuildConfig.VERSION_CODE)
        }
    }
    val updater = controller
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(updater, lifecycle) {
        if (updater != null) lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) { updater.watch() }
    }
    val ui = updater?.state?.collectAsStateWithLifecycle()?.value ?: ReleaseUi()
    var details by rememberSaveable { mutableStateOf(false) }
    val open = remember<() -> Unit> { { details = true } }
    val apk = ui.apk
    CompositionLocalProvider(
        LocalUpdateSurface provides UpdateSurface(
            ui.checkFailure, if (ui.retryAllowed && updater != null) updater::retryCheck else null,
            ui.ready != null, ui.apk?.versionCode, open,
        ),
        content = content,
    )
    com.example.cloud.CloudNotice(visible = !details && ui.progress == null && !ui.installing)
    if (details && updater != null && apk != null) {
        ReleaseUpdateDialog(ui, onClose = { details = false },
            onDownload = { updater.startDownload(apk) }, onInstall = { updater.openInstaller(context) })
    }
}

@Composable
internal fun OfferReleaseUpdate(snackbar: SnackbarHostState, streaming: StateFlow<Boolean>) {
    val surface = LocalUpdateSurface.current ?: return
    val error = surface.checkFailure.takeIf { surface.apkCode == null }
    val key = surface.apkCode?.let { "apk:$it:${surface.ready}" } ?: error ?: return
    val isStreaming by streaming.collectAsStateWithLifecycle()
    var shown by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(key, isStreaming, snackbar) {
        if (key == shown || isStreaming) return@LaunchedEffect
        val result = snackbar.showSnackbar(
            error ?: if (surface.ready) "Atualização pronta para instalar" else "Nova versão disponível",
            actionLabel = if (error == null) "Ver" else surface.retry?.let { "Tentar novamente" },
            withDismissAction = true,
            duration = androidx.compose.material3.SnackbarDuration.Long,
        )
        shown = key
        if (result == SnackbarResult.ActionPerformed) {
            if (error != null) surface.retry?.invoke() else surface.openDetails()
        }
    }
}

@Composable
private fun ReleaseUpdateDialog(
    state: ReleaseUi,
    onClose: () -> Unit,
    onDownload: () -> Unit,
    onInstall: () -> Unit,
) {
    val apk = state.apk ?: return
    val progress = state.progress
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(apk.title, modifier = Modifier.semantics { heading() }) },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Versão ${apk.versionName}", style = MaterialTheme.typography.labelLarge)
                if (apk.notes.isNotBlank()) Text(apk.notes, style = MaterialTheme.typography.bodyMedium)
                if (progress != null) {
                    LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth())
                    Text(if (progress < 99) "Baixando: $progress%" else "Verificando o APK…")
                } else if (state.installing) {
                    Text("Confirmando atualização…", modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                } else if (state.ready != null) {
                    Text("Download verificado. O Android pedirá confirmação para instalar.")
                }
                state.failure?.let {
                    Text(it, color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                }
            }
        },
        confirmButton = {
            if (state.ready != null) Button(onClick = onInstall, enabled = !state.installing) {
                Text("Instalar")
            } else Button(onClick = onDownload, enabled = progress == null && !state.installing) {
                Text("Baixar APK")
            }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("Agora não") } },
    )
}
