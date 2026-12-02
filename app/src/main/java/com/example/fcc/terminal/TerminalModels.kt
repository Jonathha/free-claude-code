package com.example.fcc.terminal

enum class TerminalLineKind {
    COMMAND,
    OUTPUT,
    INFO,
    ERROR,
    AGENT,
}

data class TerminalLine(
    val id: Long,
    val text: String,
    val kind: TerminalLineKind = TerminalLineKind.OUTPUT,
)

data class AgentCliSpec(
    val command: String,
    val displayName: String,
    val wireEndpoint: String,
    val description: String,
)

data class TerminalSession(
    val id: String,
    val title: String,
    val cwd: String,
    val lines: List<TerminalLine>,
    val history: List<String> = emptyList(),
    val activeAgent: AgentCliSpec? = null,
    val agentModelOverride: String? = null,
    val agentConversation: List<Pair<String, String>> = emptyList(),
    val isBusy: Boolean = false,
)


internal val TERMINAL_AGENT_CLI_SPECS: Map<String, AgentCliSpec> = listOf(
            AgentCliSpec("fcc-claude", "Claude Code CLI", "/v1/messages", "Anthropic Messages agent shell"),
            AgentCliSpec("fcc-codex", "OpenAI Codex CLI", "/v1/responses", "OpenAI Responses agent shell"),
            AgentCliSpec("fcc-pi", "Pi CLI", "/v1/messages", "Pi coding agent"),
            AgentCliSpec("fcc-opencode", "OpenCode CLI", "/v1/messages", "OpenCode terminal agent"),
            AgentCliSpec("fcc-cline", "Cline CLI", "/v1/messages", "Cline agent"),
            AgentCliSpec("fcc-hermes", "Hermes Agent", "/v1/messages", "Hermes agent"),
            AgentCliSpec("fcc-dsh", "DeepSeek Harness", "/v1/messages", "DeepSeek Harness CLI"),
            AgentCliSpec("fcc-grok", "Grok CLI", "/v1/messages", "xAI Grok compatible CLI"),
            AgentCliSpec("fcc-muse", "Muse Code", "/v1/messages", "Muse Code CLI"),
            AgentCliSpec("fcc-agy", "Antigravity CLI", "/v1/messages", "AGY CLI"),
            AgentCliSpec("fcc-aider", "Aider CLI", "/v1/chat/completions", "Aider git-pair programming shell"),
        ).associateBy { it.command }

internal val TERMINAL_HELP_TEXT = """
            FCC Commands:
              fcc-server [start|stop|restart|status]
              fcc-doctor
              fcc-claude | fcc-codex | fcc-opencode | fcc-pi | fcc-cline
              fcc-hermes | fcc-dsh | fcc-grok | fcc-muse | fcc-agy | fcc-aider
            Shell & Shizuku:
              shizuku <cmd>   Run command at uid 2000 via Shizuku
              pwd, cd, ls, cat, env, curl, echo, clear
        """.trimIndent()
