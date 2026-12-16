package com.example.fcc.ui.components

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import com.example.ui.theme.LocalFccColors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

private val sourceIcons = LruCache<String, ImageBitmap>(64)
private val sourceIconFailures = LruCache<String, Long>(64)
@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
private val sourceIconScope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(3))
private val pendingSourceIcons = mutableMapOf<String, Deferred<ImageBitmap?>>()
private val sourceIconClient = OkHttpClient.Builder().callTimeout(4, TimeUnit.SECONDS).build()

@Composable
internal fun ChatSourceIcon(host: String, modifier: Modifier = Modifier.size(14.dp)) = key(host) {
    val icon by produceState(sourceIcons.get(host)) {
        if (value == null && host.isNotBlank()) value = sharedSourceIcon(host)?.await()
    }
    val clipped = modifier.clip(CircleShape)
    val bitmap = icon
    if (bitmap != null) {
        Image(bitmap, contentDescription = null, modifier = clipped)
    } else {
        Icon(Icons.Outlined.Language, contentDescription = null, tint = LocalFccColors.current.muted, modifier = clipped)
    }
}

private fun sharedSourceIcon(host: String): Deferred<ImageBitmap?>? = synchronized(pendingSourceIcons) {
    val retryAfter = sourceIconFailures.get(host)
    if (retryAfter != null && android.os.SystemClock.elapsedRealtime() < retryAfter) return@synchronized null
    pendingSourceIcons[host] ?: sourceIconScope.async(start = CoroutineStart.LAZY) {
        loadChatSourceIcon(host).also {
            if (it == null) sourceIconFailures.put(host, android.os.SystemClock.elapsedRealtime() + 60_000L)
        }
    }.also { job ->
        pendingSourceIcons[host] = job
        job.invokeOnCompletion { synchronized(pendingSourceIcons) { pendingSourceIcons.remove(host) } }
        job.start()
    }
}

private fun loadChatSourceIcon(host: String): ImageBitmap? {
    sourceIcons.get(host)?.let { return it }
    val url = "https://www.google.com/s2/favicons".toHttpUrl().newBuilder()
        .addQueryParameter("domain", host)
        .addQueryParameter("sz", "32")
        .build()
    return runCatching {
        sourceIconClient.newCall(Request.Builder().url(url).build()).execute().use { response ->
            if (!response.isSuccessful || response.header("Content-Type")?.startsWith("image/") != true) {
                return@use null
            }
            val bytes = response.peekBody(32 * 1024L).bytes()
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            if (bounds.outWidth !in 1..128 || bounds.outHeight !in 1..128) return@use null
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }
    }.getOrNull()?.also { sourceIcons.put(host, it) }
}
