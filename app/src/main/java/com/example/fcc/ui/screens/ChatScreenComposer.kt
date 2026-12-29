package com.example.fcc.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.example.fcc.config.PreparedImageAttachment
import com.example.fcc.ui.ChatUiMessage
import com.example.fcc.ui.components.ComposerEditHeader
import com.example.fcc.ui.components.FluidChatComposer

@Composable
internal fun ChatScreenComposer(
    externalVoiceText: String?,
    onManualDraftEditDuringVoice: (String) -> Unit,
    pendingAttachment: PreparedImageAttachment?,
    isPreparingImage: Boolean,
    isStreaming: Boolean,
    isVoiceListening: Boolean,
    voiceLevel: Float,
    onToggleVoice: (String) -> Unit,
    onPickImage: () -> Unit,
    onRemoveImage: () -> Unit,
    onSend: (String) -> Unit,
    onStop: () -> Unit,
    modelLabel: String = "",
    onOpenModelPicker: () -> Unit = {},
    editingMessage: ChatUiMessage? = null,
    onCancelEdit: () -> Unit = {},
    onConfirmEdit: (String, String) -> Unit = { _, _ -> },
    modelEffortLabel: String = "",
    onBeforeSend: () -> Boolean = { true },
) {
    var draft by rememberSaveable { mutableStateOf("") }
    var editDraft by rememberSaveable(editingMessage?.id) { mutableStateOf(editingMessage?.text.orEmpty()) }
    val editing = editingMessage != null
    val editHeader: (@Composable () -> Unit)? = if (editing) {
        { ComposerEditHeader(onCancelEdit) }
    } else null
    var draftBeforeVoice by rememberSaveable { mutableStateOf("") }
    var ignoreLateVoiceText by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(externalVoiceText) {
        if (externalVoiceText != null && !ignoreLateVoiceText && !editing) draft = externalVoiceText
    }
    FluidChatComposer(
        draft = if (editing) editDraft else draft,
        onDraftChange = { text ->
            if (editing) {
                editDraft = text
            } else {
                if (isVoiceListening && text != externalVoiceText) onManualDraftEditDuringVoice(text)
                draft = text
            }
        },
        pendingAttachment = if (editing) null else pendingAttachment,
        isPreparingImage = isPreparingImage,
        isStreaming = isStreaming,
        isVoiceListening = isVoiceListening && !editing,
        voiceLevel = voiceLevel,
        onToggleVoice = {
            if (!isVoiceListening) {
                draftBeforeVoice = draft
                ignoreLateVoiceText = false
            }
            onToggleVoice(draft)
        },
        onCancelVoice = {
            ignoreLateVoiceText = true
            if (isVoiceListening) onManualDraftEditDuringVoice(draftBeforeVoice)
            draft = draftBeforeVoice
        },
        onSendVoice = {
            ignoreLateVoiceText = true
            if (isVoiceListening) onManualDraftEditDuringVoice(draft)
            if ((draft.isNotBlank() || pendingAttachment != null) && !isStreaming && !isPreparingImage) {
                if (onBeforeSend()) {
                    val prompt = draft
                    draft = ""
                    onSend(prompt)
                }
            }
        },
        onPickImage = onPickImage,
        onRemoveImage = onRemoveImage,
        onSend = {
            if (editingMessage != null) {
                if (!isStreaming && !isPreparingImage && (editDraft.isNotBlank() || !editingMessage.imagePath.isNullOrBlank())) {
                    onConfirmEdit(editingMessage.id, editDraft)
                }
            } else if ((draft.isNotBlank() || pendingAttachment != null) && !isStreaming && !isPreparingImage) {
                if (onBeforeSend()) {
                    val prompt = draft
                    draft = ""
                    onSend(prompt)
                }
            }
        },
        onStop = onStop,
        modelLabel = modelLabel,
        modelEffortLabel = modelEffortLabel,
        onOpenModelPicker = onOpenModelPicker,
        editFocusKey = editingMessage?.id,
        editHasImage = !editingMessage?.imagePath.isNullOrBlank(),
        editHeader = editHeader,
    )
}
