package com.example.fcc.ui.components

import android.graphics.BitmapFactory
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
internal fun rememberLocalImageBitmap(localPath: String): ImageBitmap? {
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = localPath) {
        value = withContext(Dispatchers.IO) {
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
    }
    return bitmap
}
