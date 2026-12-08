package com.example.fcc.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import com.example.fcc.ui.ChatConversationSummary
import com.example.fcc.agent.MAX_CONVERSATION_TITLE_LENGTH
import com.example.ui.theme.LocalFccColors

@Composable
internal fun SidebarConversationDialog(
    conversation: ChatConversationSummary,
    rename: Boolean,
    onDismiss: () -> Unit,
    onRename: (String) -> Unit,
    onDelete: () -> Unit,
) {
    val context = LocalContext.current
    val colors = LocalFccColors.current
    val dismiss = rememberUpdatedState(onDismiss)
    val renameAction = rememberUpdatedState(onRename)
    val deleteAction = rememberUpdatedState(onDelete)
    DisposableEffect(context, conversation.id, rename, colors) {
        val dialog = SidebarNativeDialog.show(
            context, rename, conversation.title, MAX_CONVERSATION_TITLE_LENGTH,
            colors.panel.toArgb(), colors.panelStrong.toArgb(), colors.textStrong.toArgb(),
            colors.muted.toArgb(), colors.lineStrong.toArgb(), colors.orange.toArgb(),
            Runnable { dismiss.value() },
            java.util.function.Consumer<String> { renameAction.value(it) },
            Runnable { deleteAction.value() },
        )
        onDispose {
            dialog.setOnDismissListener(null)
            dialog.dismiss()
        }
    }
}
