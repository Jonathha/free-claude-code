package com.example.fcc.agent

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.serialization.json.*
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext

internal const val MAX_CONVERSATION_TITLE_LENGTH = 60
internal const val CONVERSATION_TITLE_TOOL = "set_conversation_title"
internal const val CONVERSATION_TITLE_HEADER = "## [TÍTULO DA CONVERSA]"
internal const val INITIAL_CONVERSATION_TITLE_PROMPT = """$CONVERSATION_TITLE_HEADER
Escolha um título natural, claro e específico para esta conversa, no idioma do usuário, com até 60 caracteres (de preferência 3 a 7 palavras). Use o comando set_conversation_title com title e reason="initial" uma vez, quando entender o assunto inicial. É apenas metadado do chat: não escreva o título na resposta nem anuncie a ação. Mesmo num cumprimento, prefira um nome breve e natural.
Depois, mantenha o título. Só use reason="user_request" quando o usuário pedir para renomear, ou reason="topic_change" excepcionalmente, quando o assunto principal realmente mudar e o nome anterior não representar mais a conversa. Não renomeie por cada nova mensagem, nem por etapas da mesma tarefa. Preserve nomes escolhidos pelo usuário, salvo pedido dele. Não inclua credenciais, dados sensíveis ou emojis desnecessários. Use somente o comando declarado, nunca o terminal ou arquivos internos para renomear."""

internal class ConversationTitleContext(
    val initial: Boolean,
    val apply: suspend (String, String) -> Boolean,
) : AbstractCoroutineContextElement(Key) {
    companion object Key : CoroutineContext.Key<ConversationTitleContext>
    var changed = false
}

internal fun normalizeConversationTitle(raw: String): String? {
    val title = raw.replace(Regex("\\s+"), " ").trim()
    return title.takeIf {
        it.isNotBlank() && it.length <= MAX_CONVERSATION_TITLE_LENGTH &&
            it.none { char -> char.isISOControl() }
    }
}

internal fun conversationTitleSchema(): JsonObject = buildJsonObject {
    put("name", CONVERSATION_TITLE_TOOL)
    put("description", "Define o nome deste chat (até 60 caracteres). initial: somente no primeiro turno; user_request: pedido explícito de renomeação; topic_change: mudança excepcional do assunto principal, nunca por cada mensagem. Não use para outros chats nem para substituir nome manual sem pedido. Não anuncie a definição inicial.")
    put("input_schema", buildJsonObject {
        put("type", "object")
        put("properties", buildJsonObject {
            put("title", buildJsonObject { put("type", "string"); put("minLength", 1); put("maxLength", MAX_CONVERSATION_TITLE_LENGTH) })
            put("reason", buildJsonObject {
                put("type", "string")
                put("enum", JsonArray(listOf("initial", "user_request", "topic_change").map(::JsonPrimitive)))
            })
        })
        put("required", JsonArray(listOf("title", "reason").map(::JsonPrimitive)))
        put("additionalProperties", false)
    })
}

internal suspend fun LocalToolExecutor.executeConversationTitle(args: JsonObject): ToolExecutionResult {
    fun failure(message: String) = ToolExecutionResult(false, message, stepTitle = "Título não alterado")
    val context = currentCoroutineContext()[ConversationTitleContext] ?: return failure("Título indisponível neste contexto.")
    fun string(key: String) = (args[key] as? JsonPrimitive)?.takeIf { it.isString }?.content.orEmpty()
    if (args.keys != setOf("title", "reason")) return failure("Informe somente title e reason.")
    val title = normalizeConversationTitle(string("title")) ?: return failure("Informe um título de 1 a 60 caracteres, em uma linha.")
    val reason = string("reason")
    if (reason !in setOf("initial", "user_request", "topic_change") ||
        (reason == "initial" && !context.initial)) return failure("Motivo de renomeação inválido para este turno.")
    if (context.changed) return failure("O título já foi atualizado neste turno. Continue a conversa.")
    if (secretRedactor.snapshot()(title) != title) return failure("Escolha um título sem dados sensíveis.")
    if (!context.apply(title, reason)) return failure("O chat não está disponível ou o nome escolhido pelo usuário foi preservado.")
    context.changed = true
    return ToolExecutionResult(true, "Título definido. Continue normalmente.", stepTitle = "Título da conversa atualizado")
}
