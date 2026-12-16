package com.example.fcc.proxy

import android.os.SystemClock
import com.example.fcc.model.FccConfig
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64

/** Separate from inference credentials. A new invitation revokes the previous browser. */
internal object AdminAccess {
    @Volatile var localExecutionStarted = false

    fun protectedProxy(config: FccConfig): Boolean =
        config.proxyAuthEnabled && validProxyToken(config.proxyAuthToken)

    fun validProxyToken(token: String): Boolean = token.trim().length >= 24

    fun newProxyToken(): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(32).also(random::nextBytes))

    fun forLocalExecution(config: FccConfig): FccConfig {
        if (protectedProxy(config)) return config
        return config.copy(
            proxyAuthEnabled = true,
            proxyAuthToken = config.proxyAuthToken.takeIf(::validProxyToken) ?: newProxyToken(),
        )
    }

    private val random = SecureRandom()
    private var code: String? = null
    private var deadline = 0L
    private var port = -1

    @Synchronized
    fun issue(port: Int): String {
        val value = ByteArray(10).also(random::nextBytes).joinToString("") { "%02x".format(it) }
        this.port = port
        deadline = SystemClock.elapsedRealtime() + 30 * 60_000L
        code = value
        return value
    }

    @Synchronized
    fun revoke() {
        code = null
        deadline = 0L
    }

    @Synchronized
    fun accepts(port: Int, candidate: String?): Boolean {
        val expected = code ?: return false
        if (candidate == null || port != this.port || SystemClock.elapsedRealtime() >= deadline) return false
        return MessageDigest.isEqual(expected.toByteArray(), candidate.toByteArray())
    }
}
