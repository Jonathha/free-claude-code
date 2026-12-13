package com.example.fcc.proxy

import android.os.SystemClock
import java.security.MessageDigest
import java.security.SecureRandom

/** Separate from inference credentials. A new invitation revokes the previous browser. */
internal object AdminAccess {
    @Volatile var localExecutionStarted = false

    fun protectedProxy(config: com.example.fcc.model.FccConfig): Boolean =
        config.proxyAuthEnabled && config.proxyAuthToken.trim().length >= 24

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
