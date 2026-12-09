package com.example.fcc.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

open class FccViewModelChatImages(application: Application) : FccViewModelChatPersist(application) {

    private var imageRequest = 0L
    private val imagePreparationMutex = Mutex()

    fun attachImageFromUri(uri: Uri?) {
        if (uri == null || !requireChatHistoryReady() || _isPreparingImage.value) return
        val request = ++imageRequest
        _isPreparingImage.value = true
        viewModelScope.launch {
            val res = imagePreparationMutex.withLock {
                if (request != imageRequest) return@launch
                withContext(Dispatchers.IO) { runtime.chatHistoryStore.prepareImageFromUri(uri) }
            }
            if (request != imageRequest) {
                res.getOrNull()?.let { stale ->
                    withContext(Dispatchers.IO) { runtime.chatHistoryStore.deleteImageFile(stale.localPath) }
                }
                return@launch
            }
            _isPreparingImage.value = false
            res.onSuccess { prepared ->
                val previousPath = _pendingAttachment.value?.localPath
                _pendingAttachment.value = prepared
                if (previousPath != null && previousPath != prepared.localPath) {
                    withContext(Dispatchers.IO) { runtime.chatHistoryStore.deleteImageFile(previousPath) }
                }
            }.onFailure { err ->
                _statusBanner.value = err.message ?: "Não foi possível carregar a imagem."
            }
        }
    }

    fun removePendingImage() {
        ++imageRequest
        _isPreparingImage.value = false
        val prev = _pendingAttachment.value ?: return
        _pendingAttachment.value = null
        viewModelScope.launch(Dispatchers.IO) {
            runtime.chatHistoryStore.deleteImageFile(prev.localPath)
        }
    }
}
