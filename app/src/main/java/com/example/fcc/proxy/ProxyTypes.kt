package com.example.fcc.proxy

data class ProviderCheckResult(
    val providerId: String,
    val ok: Boolean,
    val message: String,
    val models: List<String> = emptyList(),
)

enum class ClientWireFormat {
    ANTHROPIC_MESSAGES,
    OPENAI_CHAT,
    OPENAI_RESPONSES,
    GEMINI_NATIVE,
}

internal sealed interface AttemptResult {
    data class Success(val result: ProxyDispatchResult) : AttemptResult
    data class HttpError(val code: Int, val message: String) : AttemptResult
    data class NetworkError(val message: String) : AttemptResult
}

internal class DispatchFailure(var status: Int, var message: String) {
    var contextLimitTargetRef: String? = null
        private set

    fun recordContextRejection(targetRef: String, error: String) {
        if (contextLimitTargetRef == null && com.example.fcc.agent.isContextLimitError(error)) {
            contextLimitTargetRef = targetRef
        }
    }
}
