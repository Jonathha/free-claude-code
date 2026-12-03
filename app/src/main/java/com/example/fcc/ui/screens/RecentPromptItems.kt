package com.example.fcc.ui.screens

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.layout.LocalPinnableContainer
import androidx.compose.ui.layout.PinnableContainer

internal class RecentPromptItems {
    private val pins = LinkedHashSet<PinnableContainer.PinnedHandle>()

    @Composable
    fun RetainItem(messageId: String) {
        val container = LocalPinnableContainer.current ?: return
        DisposableEffect(this@RecentPromptItems, container, messageId) {
            // Mantém o balão e o layout de texto disponíveis para a rolagem de volta.
            val pin = container.pin()
            pins.add(pin)
            if (pins.size > MAX_PROMPTS) release(pins.first())
            onDispose { release(pin) }
        }
    }

    private fun release(pin: PinnableContainer.PinnedHandle) {
        if (pins.remove(pin)) pin.release()
    }

    private companion object {
        const val MAX_PROMPTS = 4
    }
}
