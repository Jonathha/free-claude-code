package io.github.eslamasabry.oc.feature.chat.composer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metrox.viewmodel.assistedMetroViewModel
import io.github.eslamasabry.oc.engine.transcript.state.BlockRow
import io.github.eslamasabry.oc.engine.transcript.state.FooterRow
import io.github.eslamasabry.oc.engine.transcript.state.PromptRow
import io.github.eslamasabry.oc.engine.transcript.state.ThoughtRow
import io.github.eslamasabry.oc.engine.transcript.state.TranscriptRow
import io.github.eslamasabry.oc.feature.chat.composer.presentation.BasicComposerViewModel
import io.github.eslamasabry.oc.feature.chat.presentation.ChatUi

public class EmbeddedMessage(
    public val turn: String,
    public val user: Boolean,
    public val text: String,
    public val thinking: String = "",
    public val failed: Boolean = false,
    public val stopped: Boolean = false,
    public val provider: String? = null,
    public val model: String? = null,
)

public class EmbeddedSession(
    public val profile: String,
    public val session: String,
    public val messages: List<EmbeddedMessage>,
    public val busy: Boolean,
    public val canSend: Boolean,
    public val modelLabel: String?,
    public val send: suspend (String) -> Boolean,
    public val draft: String,
    public val draftChanged: (String) -> Unit,
    public val attachments: List<String>,
    public val remove: (Int) -> Unit,
    public val attach: () -> Unit,
    public val stop: () -> Unit,
    public val picker: @Composable (Boolean, () -> Unit, () -> Unit) -> Unit,
)

public val LocalEmbeddedConversation =
    staticCompositionLocalOf<(@Composable (EmbeddedSession) -> Unit)?> { null }

// ChatUi publishes newest-first snapshots. Rebuild from each revision rather than
// appending a delta twice on a reconnect, a replacement or a history reload.
internal fun embeddedMessages(rows: List<TranscriptRow>): List<EmbeddedMessage> = buildList {
    for ((id, turn) in rows.asReversed().groupBy { it.turnId }) {
        val prompts = turn.filterIsInstance<PromptRow>()
        if (prompts.isNotEmpty()) add(EmbeddedMessage(id, true, prompts.joinToString("\n") { it.text }))
        val footer = turn.filterIsInstance<FooterRow>().lastOrNull()
        val blocks = turn.filterIsInstance<BlockRow>()
        val text = buildString {
            var previous: BlockRow? = null
            for (block in blocks) {
                previous?.let { append(if (it.partId == block.partId) it.joinTo(block) else "\n\n") }
                append(block.text)
                previous = block
            }
        }
        val thinking = turn.filterIsInstance<ThoughtRow>().joinToString("\n") { it.text }
        if (text.isNotEmpty() || thinking.isNotEmpty() || footer != null) {
            add(EmbeddedMessage(id, false, text, thinking, footer?.failed == true, footer?.stopped == true,
                footer?.providerId, footer?.modelId))
        }
    }
}

@Composable
internal fun EmbeddedConversation(chat: ChatUi, chrome: ComposerChrome, render: @Composable (EmbeddedSession) -> Unit) {
    val profile = chat.ref.profileId.raw
    val session = chat.ref.sessionId.raw
    key(profile, session) {
        val vm = assistedMetroViewModel<BasicComposerViewModel, BasicComposerViewModel.Factory>(
            key = "composer:$profile:$session"
        ) { create(ComposerTarget(profile, session)) }
        val state by vm.state.collectAsStateWithLifecycle()
        val messages = remember(chat.revision, chat.rows) { embeddedMessages(chat.rows) }
        render(EmbeddedSession(profile, session, messages, chrome.busy() || state.sending,
            state.available && !state.sending && !state.pickingFile && !chrome.busy(),
            state.models.selected?.label,
            send = { text ->
                val current = vm.state.value
                current.available && !current.sending && !current.pickingFile && !chrome.busy() &&
                    !chrome.requestWaiting() && vm.send(text).also { if (it) chrome.onSent() }
            },
            draft = state.draft.text,
            draftChanged = vm::draftChanged,
            attachments = state.draft.attachments.map { it.filename },
            remove = vm::removeAttachment,
            attach = vm::attachFile,
            stop = { if (chrome.busy() && !chrome.stopping()) chrome.onStop() },
            picker = { visible, dismiss, selected ->
                ModelSheet(visible, state.targetKey, state.models, vm, dismiss, selected)
            },
        ))
    }
}
