package com.example

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.fcc.ui.components.SidebarToggleButton
import kotlinx.coroutines.launch

@Composable
internal fun AppTopBarNavigation(ui: AppUiState) {
    Box(modifier = Modifier.padding(start = 10.dp)) {
        SidebarToggleButton(
            isDrawerOpen = ui.drawerState.isOpen,
            onClick = {
                ui.keyboardController?.hide()
                ui.scope.launch {
                    if (ui.drawerState.isOpen) ui.drawerState.close()
                    else ui.openIntegratedHistory?.invoke() ?: ui.drawerState.open()
                }
            },
        )
    }
}
