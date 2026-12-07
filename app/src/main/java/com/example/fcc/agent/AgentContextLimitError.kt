package com.example.fcc.agent

/** Distinguish context overflow from account quotas, rate limits and tool failures. */
internal fun isContextLimitError(message: String?): Boolean {
    val text = message?.lowercase().orEmpty()
    return listOf(
        "context_length_exceeded", "context_window_exceeded", "max_context_length",
        "maximum context length", "maximum context window", "context window exceeded",
        "context length exceeded", "context limit exceeded", "context window is full",
        "context is too long", "prompt is too long", "prompt too long",
        "input is too long", "input too long", "input token limit exceeded",
        "conversation is too long", "conversation too long", "conversation has reached its maximum length",
        "conversation length limit", "maximum input tokens", "context window limit",
        "contexto excede", "limite de contexto", "contexto muito longo",
    ).any { it in text }
}
