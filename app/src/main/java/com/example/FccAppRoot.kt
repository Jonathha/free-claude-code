package com.example

import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.fcc.model.ThemeMode
import com.example.fcc.ui.FccViewModel
import com.example.fcc.update.ReleaseUpdateHost
import com.example.ui.theme.FccTheme

@Composable
fun FccAppRoot(viewModel: FccViewModel = viewModel()) {
    val config by viewModel.config.collectAsStateWithLifecycle()
    val darkTheme = when (config.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    FccTheme(darkTheme = darkTheme) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (config.deepseekWebToken.isNotBlank()) {
                var hostRef by remember { mutableStateOf<FrameLayout?>(null) }
                DisposableEffect(hostRef) {
                    val h = hostRef
                    if (h != null) {
                        viewModel.attachDeepSeekBgHost(h)
                    }
                    onDispose {
                        if (h != null) {
                            viewModel.detachDeepSeekBgHost(h)
                        }
                    }
                }
                AndroidView(
                    modifier = Modifier.size(1.dp).alpha(0.01f),
                    factory = { ctx ->
                        FrameLayout(ctx).apply {
                            descendantFocusability = ViewGroup.FOCUS_BLOCK_DESCENDANTS
                            isFocusable = false
                            isClickable = false
                            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
                            hostRef = this
                        }
                    },
                )
            }
            ReleaseUpdateHost { AppShell(viewModel = viewModel, config = config) }
        }
    }
}
