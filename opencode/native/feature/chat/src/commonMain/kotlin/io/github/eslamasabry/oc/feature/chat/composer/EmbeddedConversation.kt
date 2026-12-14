package io.github.eslamasabry.oc.feature.chat.composer

import androidx.compose.runtime.staticCompositionLocalOf
import io.github.eslamasabry.oc.core.common.ids.ConversationRef

/** The host can request the existing picker and observe a successful choice in the active chat. */
public class EmbeddedConversation(
    public val ref: ConversationRef,
    public val consumePickerRequest: () -> Boolean,
    public val onModelSelected: () -> Unit,
)

public val LocalEmbeddedConversation = staticCompositionLocalOf<EmbeddedConversation?> { null }
