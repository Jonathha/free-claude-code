package com.example.fcc.auth

import java.security.MessageDigest

internal fun WebAccountAuthManager.startOpenAiPkceSessionImpl(onCallbackUrl: ((String) -> Unit)? = null): OpenAiPkceSession {
        stopCallbackServer()
        val state = randomUrlSafe(24)
        val verifier = randomUrlSafe(48)
        val challenge = base64Url(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII)))

        val chosenPort = startOpenAiCallbackServer(onCallbackUrl)

        val redirectUri = "http://localhost:$chosenPort/auth/callback"
        val query = listOf(
            "response_type" to "code",
            "client_id" to WebAccountAuthManager.OPENAI_OAUTH_CLIENT_ID,
            "redirect_uri" to redirectUri,
            "scope" to WebAccountAuthManager.OPENAI_OAUTH_SCOPE,
            "code_challenge" to challenge,
            "code_challenge_method" to "S256",
            "state" to state,
            "id_token_add_organizations" to "true",
            "codex_cli_simplified_flow" to "true",
            "originator" to WebAccountAuthManager.OPENAI_CODEX_ORIGINATOR,
        ).joinToString("&") { (k, v) -> "${urlEnc(k)}=${urlEnc(v)}" }

        val session = OpenAiPkceSession(
            authUrl = "${WebAccountAuthManager.OPENAI_AUTH_ISSUER}/oauth/authorize?$query",
            redirectUri = redirectUri,
            codeVerifier = verifier,
            state = state,
        )
        activePkce = session
        return session
    }
