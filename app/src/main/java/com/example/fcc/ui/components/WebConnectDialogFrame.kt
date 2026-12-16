package com.example.fcc.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.theme.LocalFccColors

@Composable
internal fun WebConnectDialogFrame(
    isFullWeb: Boolean,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    val colors = LocalFccColors.current
    key(isFullWeb) {
        Dialog(
            onDismissRequest = onDismiss,
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
        ) {
            Surface(
                modifier = if (isFullWeb) {
                    Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()
                } else {
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 24.dp)
                },
                shape = if (isFullWeb) RoundedCornerShape(0.dp) else RoundedCornerShape(22.dp),
                color = colors.bg,
                border = if (isFullWeb) null else BorderStroke(1.dp, colors.lineStrong),
            ) {
                content()
            }
        }
    }
}
