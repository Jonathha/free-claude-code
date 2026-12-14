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
import io.github.eslamasabry.oc.engine.transcript.state.NoticeKind
import io.github.eslamasabry.oc.engine.transcript.state.NoticeRow
import io.github.eslamasabry.oc.engine.transcript.state.PromptRow
import io.github.eslamasabry.oc.engine.transcript.state.ThoughtRow
import io.github.eslamasabry.oc.engine.transcript.state.TranscriptRow
import io.github.eslamasabry.oc.engine.transcript.state.WorkLineRow
import io.github.eslamasabry.oc.feature.chat.composer.presentation.BasicComposerViewModel
import io.github.eslamasabry.oc.feature.chat.presentation.ChatUi

public class EmbeddedFile(
    public val name: String,
    public val mime: String?,
    public val url: String?,
) {
    public val isImage: Boolean
        get() = mime?.startsWith("image/") == true
}

public class EmbeddedWork(
    public val calls: Int,
    public val failed: Int,
    /** [io.github.eslamasabry.oc.engine.transcript.state.WorkState] name. */
    public val state: String,
)

public class EmbeddedMessage(
    /** Stable, unique row id: the prompt key for a user row, the first assistant row for a reply. */
    public val id: String,
    public val turn: String,
    public val user: Boolean,
    public val text: String,
    public val thinking: String = "",
    public val failed: Boolean = false,
    public val stopped: Boolean = false,
    public val provider: String? = null,
    public val model: String? = null,
    public val files: List<EmbeddedFile> = emptyList(),
    public val failureReason: String? = null,
    public val work: EmbeddedWork? = null,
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
    for ((turnId, turn) in rows.asReversed().groupBy { it.turnId }) {
        val prompts = turn.filterIsInstance<PromptRow>()
        if (prompts.isNotEmpty()) {
            add(
                EmbeddedMessage(
                    // Prompt keys are unique per turn and survive reloads; never derive an FCC id from
                    // the turn alone, which would collide with its assistant row.
                    id = prompts.first().key,
                    turn = turnId,
                    user = true,
                    text = prompts.joinToString("\n") { it.text },
                    files = prompts.flatMap { prompt ->
                        prompt.files.map { EmbeddedFile(it.name, it.mime, it.url) }
                    },
                )
            )
        }
        val footer = turn.filterIsInstance<FooterRow>().lastOrNull()
        val workRows = turn.filterIsInstance<WorkLineRow>()
        val work = workRows.lastOrNull()?.let { last ->
            EmbeddedWork(workRows.sumOf { it.calls }, workRows.sumOf { it.failed }, last.state.name)
        }
        val text = buildString {
            var previous: BlockRow? = null
            for (row in turn) {
                when (row) {
                    is BlockRow -> {
                        previous?.let { append(if (it.partId == row.partId) it.joinTo(row) else "\n\n") }
                        append(row.text)
                        previous = row
                    }
                    is NoticeRow -> {
                        if (isNotEmpty() && !endsWith("\n\n")) append("\n\n")
                        append(noticeLabel(row.notice))
                    }
                    else -> Unit
                }
            }
        }
        val thinking = turn.filterIsInstance<ThoughtRow>().joinToString("\n") { it.text }
        if (text.isNotEmpty() || thinking.isNotEmpty() || footer != null || work != null) {
            // Anchor on the first assistant row so the id survives the rows that stream in after it.
            val id = turn.firstOrNull { it is BlockRow || it is ThoughtRow || it is NoticeRow || it is WorkLineRow }?.key
                ?: footer?.key
                ?: turnId
            add(
                EmbeddedMessage(
                    id = id,
                    turn = turnId,
                    user = false,
                    text = text,
                    thinking = thinking,
                    failed = footer?.failed == true,
                    stopped = footer?.stopped == true,
                    provider = footer?.providerId,
                    model = footer?.modelId,
                    failureReason = footer?.reason,
                    work = work,
                )
            )
        }
    }
}

private fun noticeLabel(kind: NoticeKind): String = when (kind) {
    NoticeKind.InstructionsUpdated -> "Instruções atualizadas."
    NoticeKind.SkillChanged -> "Habilidade atualizada."
    NoticeKind.ShellChanged -> "Shell atualizado."
    NoticeKind.Compaction -> "Conversa compactada."
    NoticeKind.Other -> "Aviso do OpenCode."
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
