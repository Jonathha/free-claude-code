package com.example.fcc.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

open class FccViewModelChatImages(application: Application) : FccViewModelChatPersist(application) {

    fun attachImageFromUri(uri: Uri?) {
        if (uri == null || _isPreparingImage.value) return
        _isPreparingImage.value = true
        viewModelScope.launch {
            val previousPath = _pendingAttachment.value?.localPath
            val res = withContext(Dispatchers.IO) {
                runtime.chatHistoryStore.prepareImageFromUri(uri)
            }
            _isPreparingImage.value = false
            res.onSuccess { prepared ->
                if (previousPath != null && previousPath != prepared.localPath) {
                    withContext(Dispatchers.IO) {
                        runtime.chatHistoryStore.deleteImageFile(previousPath)
                    }
                }
                _pendingAttachment.value = prepared
            }.onFailure { err ->
                _statusBanner.value = err.message ?: "Não foi possível carregar a imagem."
            }
        }
    }

    fun removePendingImage() {
        val prev = _pendingAttachment.value ?: return
        _pendingAttachment.value = null
        viewModelScope.launch(Dispatchers.IO) {
            runtime.chatHistoryStore.deleteImageFile(prev.localPath)
        }
    }
}
