package com.example.fcc.ui

import android.app.Application

class FccViewModel(application: Application) : FccViewModelMessaging(application) {

    override fun onCleared() {
        super.onCleared()
        devicePollJob?.cancel()
        runtime.webAuthManager.stopCallbackServer()
    }
}
