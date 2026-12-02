package com.example.fcc.auth

internal fun WebAccountAuthManager.resetAuthStateImpl() {
        _authState.value = WebAuthState.Idle
    }

internal fun WebAccountAuthManager.stopCallbackServerImpl() {
        val srv = callbackServer
        callbackServer = null
        runCatching { srv?.stop(150, 400) }
    }
