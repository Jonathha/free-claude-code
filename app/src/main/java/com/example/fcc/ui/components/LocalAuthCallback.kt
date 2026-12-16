package com.example.fcc.ui.components

internal fun isLocalAuthCallback(url: String): Boolean =
    url.startsWith("http://localhost:1455/auth/callback") ||
        url.startsWith("http://127.0.0.1:1455/auth/callback") ||
        url.startsWith("http://localhost:1457/auth/callback") ||
        url.startsWith("http://127.0.0.1:1457/auth/callback")
