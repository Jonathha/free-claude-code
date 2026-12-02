package com.example.fcc.ui.components

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private val localBitmapCache = LruCache<String, ImageBitmap>(16)

@Composable
internal fun rememberLocalImageBitmap(localPath: String): ImageBitmap? {
    val cached = localBitmapCache.get(localPath)
    val bitmap by produceState<ImageBitmap?>(initialValue = cached, key1 = localPath) {
        if (cached != null) {
            value = cached
            return@produceState
        }
        val decoded = withContext(Dispatchers.IO) {
            runCatching {
                val f = File(localPath)
                if (!f.exists()) null
                else {
                    val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
                    BitmapFactory.decodeFile(localPath, opts)?.asImageBitmap()
                        ?: BitmapFactory.decodeFile(localPath)?.asImageBitmap()
                }
            }.getOrNull()
        }
        if (decoded != null) {
            localBitmapCache.put(localPath, decoded)
        }
        value = decoded
    }
    return bitmap
}
