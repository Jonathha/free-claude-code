package com.example.fcc.config

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Base64
import com.example.fcc.agent.CONVERSATION_TITLE_TOOL
import com.example.fcc.agent.AgentStepRecord
import com.example.fcc.agent.AgentStepStatus
import com.example.fcc.agent.PreviewArtifactRecord
import com.example.fcc.agent.ResearchCitation
import com.example.fcc.agent.ResearchSource
import com.example.fcc.agent.parseResearchCitations
import com.example.fcc.auth.deepSeekHistoryPublicText
import com.example.fcc.auth.containsDeepSeekInternalHistory
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import android.util.AtomicFile
import kotlinx.serialization.json.decodeFromStream
import kotlinx.serialization.json.encodeToStream
import java.io.File
import java.util.UUID

@Serializable
data class ChatMessageRecord(
    val id: String = UUID.randomUUID().toString(),
    val role: String,
    val text: String,
    val thinking: String = "",
    val modelLabel: String = "",
    val imagePath: String? = null,
    val imageMimeType: String? = null,
    val isStreaming: Boolean = false,
    val isError: Boolean = false,
    val agentSteps: List<AgentStepRecord> = emptyList(),
    val previewArtifacts: List<PreviewArtifactRecord> = emptyList(),
    val editScope: String? = null,
    val streamErrorDetail: String? = null,
    val researchSources: List<ResearchSource> = emptyList(),
    val researchCitations: List<ResearchCitation> = emptyList(),
    val isCancelled: Boolean = false,
)

// Old installations may have persisted protocol text instead of the public projection.
// Keep legitimate code and quoted examples; use the same non-executing parser as history sync.
internal fun sanitizeStoredAssistant(message: ChatMessageRecord): ChatMessageRecord {
    val raw = message.text
    if (message.role != "assistant" || (!containsDeepSeekInternalHistory(raw) && '〔' !in raw)) return message
    val knownIds = buildSet { message.researchSources.forEach { add(it.id); addAll(it.alternateIds) } }
    val parsed = parseResearchCitations(deepSeekHistoryPublicText(raw), knownIds)
    if (parsed.text == raw) return message
    val offsets = HashMap<Int, Int>()
    fun offset(value: Int): Int = offsets.getOrPut(value) {
        val end = value.coerceIn(0, raw.length)
        if (end == raw.length) parsed.text.length
        else parseResearchCitations(deepSeekHistoryPublicText(raw.substring(0, end))).text.length.coerceAtMost(parsed.text.length)
    }
    val citations = message.researchCitations.map { it.copy(offset = offset(it.offset)) } + parsed.citations
    return message.copy(
        text = parsed.text,
        agentSteps = message.agentSteps.map { it.copy(textOffset = offset(it.textOffset)) },
        researchCitations = citations.groupBy { it.offset }.toSortedMap().map { (at, items) ->
            ResearchCitation(at, items.flatMap { it.sourceIds }.filter { it in knownIds }.distinct().take(8))
        }.filter { it.sourceIds.isNotEmpty() },
    )
}

@Serializable
data class ChatConversationRecord(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "Nova conversa",
    val updatedAtMs: Long = System.currentTimeMillis(),
    val messages: List<ChatMessageRecord> = emptyList(),
    val isPinned: Boolean = false,
    val hasCustomTitle: Boolean = false,
    val titlePersonalizationPending: Boolean? = null,
)

@Serializable
data class ChatHistorySnapshot(
    val activeConversationId: String? = null,
    val conversations: List<ChatConversationRecord> = emptyList(),
)

data class PreparedImageAttachment(
    val localPath: String,
    val mimeType: String,
    val base64Data: String,
    val width: Int,
    val height: Int,
)

@OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
class ChatHistoryStore(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    private val historyFile = File(context.filesDir, "fcc_chat_history.json")
    private val imagesDir = File(context.filesDir, "chat_images").apply { mkdirs() }
    private val lock = Any()

    fun load(): ChatHistorySnapshot {
        synchronized(lock) {
            if (!historyFile.exists() && !File(historyFile.path + ".bak").exists() &&
                !File(historyFile.path + ".new").exists()) return ChatHistorySnapshot()
            val raw = run {
                val parsed = AtomicFile(historyFile).openRead().use { json.decodeFromStream(ChatHistorySnapshot.serializer(), it) }
                // Normalize any interrupted streaming state from prior app exit
                val sanitized = parsed.conversations.map { conv ->
                    conv.copy(
                        messages = conv.messages.map { stored ->
                            val msg = sanitizeStoredAssistant(stored)
                            val cleanSteps = msg.agentSteps.filterNot { it.toolName == CONVERSATION_TITLE_TOOL }.map { step ->
                                if (step.status == AgentStepStatus.RUNNING) {
                                    step.copy(status = AgentStepStatus.ERROR)
                                } else {
                                    step
                                }
                            }
                            if (msg.isStreaming || (msg.role == "assistant" && msg.isCancelled &&
                                    !msg.isError && msg.text.isBlank())) {
                                msg.copy(
                                    isStreaming = false,
                                    isCancelled = msg.role == "assistant" && !msg.isError,
                                    text = msg.text.ifBlank { "(Geração interrompida)" },
                                    agentSteps = cleanSteps,
                                )
                            } else if (cleanSteps != msg.agentSteps) {
                                msg.copy(agentSteps = cleanSteps)
                            } else {
                                msg
                            }
                        }
                    )
                }
                parsed.copy(conversations = sanitized)
            }
            return raw
        }
    }

    fun save(snapshot: ChatHistorySnapshot) {
        synchronized(lock) {
            val clean = snapshot.copy(
                conversations = snapshot.conversations.map { conv ->
                    conv.copy(
                        messages = conv.messages.map { stored ->
                            val msg = sanitizeStoredAssistant(stored)
                            msg.copy(
                                isStreaming = false,
                                isCancelled = msg.isCancelled || (msg.role == "assistant" && msg.isStreaming && !msg.isError),
                                agentSteps = msg.agentSteps.filterNot { it.toolName == CONVERSATION_TITLE_TOOL }.map { step ->
                                    if (step.status == AgentStepStatus.RUNNING) {
                                        step.copy(status = if (msg.isCancelled || msg.isStreaming || msg.isError)
                                            AgentStepStatus.ERROR else AgentStepStatus.DONE)
                                    } else {
                                        step
                                    }
                                },
                            )
                        }
                    )
                }
            )
            val atomic = AtomicFile(historyFile)
            val stream = atomic.startWrite()
            try {
                json.encodeToStream(ChatHistorySnapshot.serializer(), clean, stream)
                atomic.finishWrite(stream)
            } catch (error: Exception) {
                atomic.failWrite(stream)
                throw error
            }
        }
    }

    fun prepareImageFromUri(uri: Uri): Result<PreparedImageAttachment> {
        return runCatching {
            val resolver = context.contentResolver
            val mime = resolver.getType(uri)?.lowercase().orEmpty()
            if (mime.isNotBlank() && !mime.startsWith("image/")) {
                error("Formato incompatível. Selecione um arquivo de imagem válido.")
            }

            // First pass: decode bounds safely to prevent OOM on ultra-high-res camera photos
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            val boundsStream = resolver.openInputStream(uri) ?: error("Não foi possível abrir a imagem selecionada.")
            boundsStream.use { stream -> BitmapFactory.decodeStream(stream, null, bounds) }

            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                error("Formato de imagem não suportado ou arquivo corrompido.")
            }

            val maxDim = 1280
            var sampleSize = 1
            while ((bounds.outWidth / sampleSize) > maxDim * 2 || (bounds.outHeight / sampleSize) > maxDim * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val decoded = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: error("Falha ao decodificar a imagem.")

            val scaled = scaleBitmapIfNeeded(decoded, maxDim)
            if (scaled !== decoded) decoded.recycle()

            val outStream = ByteArrayOutputStream()
            val ok = scaled.compress(Bitmap.CompressFormat.JPEG, 86, outStream)
            val width = scaled.width
            val height = scaled.height
            scaled.recycle()
            if (!ok) error("Não foi possível processar a imagem.")

            val bytes = outStream.toByteArray()
            if (bytes.size > 6 * 1024 * 1024) {
                error("Imagem muito grande mesmo após compressão.")
            }

            imagesDir.mkdirs()
            val outFile = File(imagesDir, "img_${UUID.randomUUID()}.jpg")
            outFile.writeBytes(bytes)
            val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)

            PreparedImageAttachment(
                localPath = outFile.absolutePath,
                mimeType = "image/jpeg",
                base64Data = b64,
                width = width,
                height = height,
            )
        }
    }

    fun readImageBase64(localPath: String): String? {
        val file = File(localPath)
        if (!file.exists() || !file.isFile) return null
        return runCatching {
            Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
        }.getOrNull()
    }

    fun deleteImageFile(localPath: String?) {
        if (localPath.isNullOrBlank()) return
        runCatching {
            val f = File(localPath)
            if (f.parentFile?.absolutePath == imagesDir.absolutePath) {
                f.delete()
            }
        }
    }

    private fun scaleBitmapIfNeeded(src: Bitmap, maxDim: Int): Bitmap {
        val w = src.width
        val h = src.height
        if (w <= maxDim && h <= maxDim) return src
        val ratio = minOf(maxDim.toFloat() / w, maxDim.toFloat() / h)
        val matrix = Matrix().apply { postScale(ratio, ratio) }
        return Bitmap.createBitmap(src, 0, 0, w, h, matrix, true)
    }
}
