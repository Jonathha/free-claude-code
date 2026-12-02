package com.example.fcc.auth

import android.util.Base64
import com.example.fcc.proxy.WireTranslators
import java.net.URLEncoder
import java.security.SecureRandom

    internal fun decodeJwtClaims(token: String): Map<String, kotlinx.serialization.json.JsonElement> {
        return runCatching {
            val part = token.split('.').getOrNull(1) ?: return emptyMap()
            val decoded = Base64.decode(part, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
            WireTranslators.parseObject(String(decoded, Charsets.UTF_8))
        }.getOrDefault(emptyMap())
    }

    internal fun randomUrlSafe(byteCount: Int): String {
        val bytes = ByteArray(byteCount)
        SecureRandom().nextBytes(bytes)
        return base64Url(bytes)
    }

    internal fun base64Url(bytes: ByteArray): String =
        Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)

    internal fun urlEnc(s: String): String = URLEncoder.encode(s, "UTF-8")
