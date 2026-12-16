package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fcc.model.FccConfig
import com.example.fcc.ui.FccViewModel
import com.example.fcc.ui.screens.ChatScreen
import com.example.fcc.ui.screens.CredentialOperationDialog

@Composable
internal fun ChatPane(
    viewModel: FccViewModel,
    config: FccConfig,
    ui: AppUiState,
    innerPadding: PaddingValues,
) {
    val chatMessages by viewModel.chatMessages.collectAsStateWithLifecycle()
    val conversationId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val pendingAttachment by viewModel.pendingAttachment.collectAsStateWithLifecycle()
    val isPreparingImage by viewModel.isPreparingImage.collectAsStateWithLifecycle()
    val isChatStreaming by viewModel.isChatStreaming.collectAsStateWithLifecycle()
    val pendingSecretRequest by viewModel.pendingSecretRequest.collectAsStateWithLifecycle()
    val credentialOperations by viewModel.pendingCredentialOperations.collectAsStateWithLifecycle()
    val voice = rememberVoiceBinding(ui.scope, ui.snackbarHostState)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(innerPadding),
    ) {
        ChatScreen(
            config = config,
            messages = chatMessages,
            pendingAttachment = pendingAttachment,
            isPreparingImage = isPreparingImage,
            isStreaming = isChatStreaming,
            pendingSecretRequest = pendingSecretRequest?.takeIf { it.conversationId == conversationId },
            onSubmitSecretRequest = { requestId, values ->
                val owner = conversationId
                owner != null && owner == viewModel.activeConversationId.value &&
                    viewModel.submitSecretRequest(owner, requestId, values)
            },
            onCancelSecretRequest = { requestId ->
                val owner = conversationId
                if (owner != null && owner == viewModel.activeConversationId.value) {
                    viewModel.cancelSecretRequest(owner, requestId)
                }
            },
            onAttachImageUri = viewModel::attachImageFromUri,
            onRemovePendingImage = viewModel::removePendingImage,
            onSendMessage = { prompt ->
                voice.controller.pauseForManualEdit("")
                viewModel.sendChatMessage(prompt)
            },
            onStopStreaming = viewModel::stopChatGeneration,
            onOpenConnect = { target -> ui.connectTarget = target },
            onOpenModelPicker = { ui.showQuickModelPicker = true },
            onOpenAdvancedProviders = ui::openProviderPanel,
            onOpenPreview = { artifact -> ui.previewArtifact = artifact },
            externalVoiceText = voice.liveText,
            isVoiceListening = voice.isListening,
            voiceLevel = voice.voiceLevel,
            onToggleVoice = voice.onToggle,
            onManualDraftEditDuringVoice = voice.onManualEdit,
            conversationId = conversationId,
            onEditMessage = viewModel::editChatMessage,
            onBeforeSend = {
                viewModel.requireChatHistoryReady() && !viewModel.isChatStreaming.value && !viewModel.isPreparingImage.value
            },
        )
        if (pendingSecretRequest?.conversationId != conversationId || pendingSecretRequest == null) {
            credentialOperations.firstOrNull { it.conversationId == conversationId }?.let { operation ->
                key(operation.id) {
                    CredentialOperationDialog(operation) { approved ->
                        viewModel.resolveCredentialOperation(operation.conversationId, operation.id, approved)
                    }
                }
            }
        }
    }
}
