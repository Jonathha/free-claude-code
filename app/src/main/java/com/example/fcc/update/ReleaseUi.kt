package com.example.fcc.update

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

private data class UpdateSurface(
    val home: ReleaseHomeNotice?,
    val appearance: ReleaseInterface?,
    val apkName: String?,
    val apkCode: Int?,
    val noticeRevision: Int?,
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
            ReleaseController.from(application, BuildConfig.FCC_UPDATE_BASE_URL, BuildConfig.FCC_UPDATE_PUBLIC_KEY, BuildConfig.VERSION_CODE)
                ?.also { ReleaseBackgroundJob.schedule(application) }
        }
    }
    val updater = controller
    val ui = updater?.state?.collectAsStateWithLifecycle()?.value ?: ReleaseUi()
    var details by rememberSaveable { mutableStateOf(false) }
    val open = remember<() -> Unit> { { details = true } }
    val surface = remember(ui.home, ui.appearance, ui.apk, ui.notice, open) {
        UpdateSurface(ui.home, ui.appearance, ui.apk?.versionName, ui.apk?.versionCode, ui.notice?.revision, open)
    }
    CompositionLocalProvider(LocalUpdateSurface provides surface, content = content)
    if (details && updater != null && (ui.apk != null || ui.notice != null)) {
        ReleaseUpdateDialog(
            ui,
            onClose = { details = false },
            onDownload = { ui.apk?.let(updater::startDownload) },
            onInstall = { updater.openInstaller(context) },
        )
    }
}

@Composable
internal fun OfferReleaseUpdate(snackbar: SnackbarHostState, streaming: StateFlow<Boolean>) {
    val surface = LocalUpdateSurface.current ?: return
    val key = surface.apkCode?.let { "apk:$it" } ?: surface.noticeRevision?.let { "content:$it" } ?: return
    val isStreaming by streaming.collectAsStateWithLifecycle()
    var shown by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(key, isStreaming, snackbar) {
        if (key == shown || isStreaming) return@LaunchedEffect
        val caption = if (surface.apkName != null) "Nova versão disponível" else "Novidades no app"
        val result = snackbar.showSnackbar(caption, actionLabel = "Ver", withDismissAction = true)
        shown = key
        if (result == SnackbarResult.ActionPerformed) surface.openDetails()
    }
}

@Composable
internal fun releaseInterface(): ReleaseInterface? = LocalUpdateSurface.current?.appearance

@Composable
internal fun ReleaseHomeCards(modifier: Modifier = Modifier) {
    val surface = LocalUpdateSurface.current ?: return
    if (surface.home == null && surface.apkName == null && surface.noticeRevision == null) return
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        surface.home?.let { notice ->
            val palette = MaterialTheme.colorScheme
            val (background, ink) = when (notice.tone) {
                "info" -> palette.secondaryContainer to palette.onSecondaryContainer
                "success" -> palette.tertiaryContainer to palette.onTertiaryContainer
                else -> palette.surfaceVariant to palette.onSurfaceVariant
            }
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = background,
                contentColor = ink,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Text(
                        notice.title,
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        notice.message,
                        modifier = Modifier.heightIn(max = 112.dp).verticalScroll(rememberScrollState()),
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
        if (surface.apkName != null || surface.noticeRevision != null) {
            TextButton(
                modifier = Modifier.fillMaxWidth(),
                onClick = surface.openDetails,
            ) {
                Text(surface.apkName?.let { "Ver atualização $it" } ?: "Ver novidades")
            }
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
    val apk = state.apk
    val activeNotice = state.notice
    val progress = state.progress
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text(apk?.title ?: activeNotice?.title.orEmpty(), modifier = Modifier.semantics { heading() }) },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (apk != null) {
                    Text("Versão ${apk.versionName}", style = MaterialTheme.typography.labelLarge)
                }
                val notes = apk?.notes ?: activeNotice?.notes.orEmpty()
                if (notes.isNotBlank()) Text(notes, style = MaterialTheme.typography.bodyMedium)
                if (progress != null) {
                    LinearProgressIndicator(
                        progress = { progress / 100f },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text(
                        if (progress < 99) "Baixando: $progress%" else "Verificando o APK…",
                        style = MaterialTheme.typography.bodySmall,
                    )
                } else if (state.installing) {
                    Text("Confirmando atualização…", modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                } else if (state.ready != null) {
                    Text("Download verificado. O Android pedirá confirmação para instalar.")
                }
                state.failure?.let {
                    Text(
                        it,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    )
                }
            }
        },
        confirmButton = {
            when {
                apk == null -> TextButton(onClick = onClose) { Text("Fechar") }
                state.ready != null -> Button(onClick = onInstall, enabled = !state.installing) { Text("Instalar") }
                else -> Button(onClick = onDownload, enabled = progress == null && !state.installing) { Text("Baixar APK") }
            }
        },
        dismissButton = {
            if (apk != null) TextButton(onClick = onClose) { Text("Agora não") }
        },
    )
}
