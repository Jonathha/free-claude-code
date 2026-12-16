package com.example.fcc.ui.components

import android.content.Intent
import androidx.core.content.FileProvider
import com.example.fcc.agent.PreviewArtifactRecord
import java.io.File

internal fun openArtifactInExternalBrowser(
    context: android.content.Context,
    artifact: PreviewArtifactRecord,
    htmlFallback: String,
    onError: (String) -> Unit,
) {
    runCatching {
        val previewsDir = File(context.filesDir, "workspace/previews").apply { mkdirs() }
        val original = File(artifact.filePath)
        val targetFile = if (original.isFile && com.example.fcc.agent.isWithinWorkspace(previewsDir, original)) original
        else File(File(context.cacheDir, "external_previews").apply { mkdirs() },
            "preview_${artifact.id.take(8)}.html").apply {
            writeText(htmlFallback, Charsets.UTF_8)
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            targetFile,
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "text/html")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Abrir no navegador"))
    }.onFailure { err ->
        onError(err.message ?: "Nenhum navegador compatível encontrado.")
    }
}
