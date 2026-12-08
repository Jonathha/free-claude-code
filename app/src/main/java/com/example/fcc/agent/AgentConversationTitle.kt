package com.example.fcc.agent

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.serialization.json.*
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext

internal const val MAX_CONVERSATION_TITLE_LENGTH = 35
internal const val CONVERSATION_TITLE_TOOL = "set_conversation_title"
internal const val CONVERSATION_TITLE_HEADER = "## [TÍTULO DA CONVERSA]"
internal const val INITIAL_CONVERSATION_TITLE_PROMPT = """$CONVERSATION_TITLE_HEADER
Escolha um título natural, claro e específico para esta conversa, no idioma do usuário, com até 35 caracteres (de preferência 2 a 5 palavras). Use o comando set_conversation_title com title e reason="initial" uma vez, quando entender o assunto inicial. É apenas metadado do chat: não anuncie, narre ou mostre a operação, nem crie uma etapa de progresso para ela. Continue respondendo ao pedido normalmente. Mesmo num cumprimento, prefira um nome breve e natural.
Depois, mantenha o título. Só use reason="user_request" quando o usuário pedir para renomear, ou reason="topic_change" excepcionalmente, quando o assunto principal realmente mudar e o nome anterior não representar mais a conversa. Não renomeie por cada nova mensagem, nem por etapas da mesma tarefa. Preserve nomes escolhidos pelo usuário, salvo pedido dele. Não inclua credenciais, dados sensíveis ou emojis desnecessários. Use somente o comando declarado, nunca o terminal ou arquivos internos para renomear."""

internal class ConversationTitleContext(
    val initial: Boolean,
    val explicitRename: Boolean,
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

// Conservative check for an explicit naming request; the model still interprets the topic.
internal fun hasExplicitConversationRenameRequest(text: String): Boolean {
    val request = text.lowercase().replace(Regex("\\s+"), " ")
    val action = """(?:renome\w*|mud[ae]\w*|troc\w*|alter\w*|defin\w*|atualiz\w*|coloc\w*|rename|change|set|update|renombr\w*|cambi\w*)"""
    val chat = """(?:chat|conversa|conversation|conversación)"""
    val name = """(?:título|titulo|title|nome|name|nombre)"""
    val words = """(?:(?:o|a|este|esta|desse|desta|deste|dessa|meu|minha|the|this|my|el|la|mi|esta|este)\s+)*"""
    val explicit = Regex("""\b$action\s+$words(?:$chat\b|$name\s+(?:(?:do|da|de|desse|deste|dessa|desta|of|del)\s+)?$words$chat\b|$chat\s+$name\b)""")
    val directName = Regex("""^\s*$action\s+$words$name\s+(?:para|pra|por|to|a|como)\s+""")
    return explicit.containsMatchIn(request) || directName.containsMatchIn(request)
}

internal fun isConversationTitleReasonAllowed(reason: String, initial: Boolean, explicitRename: Boolean): Boolean =
    when (reason) {
        "initial" -> initial
        "user_request" -> explicitRename
        "topic_change" -> !initial
        else -> false
    }

internal fun conversationTitleSchema(): JsonObject = buildJsonObject {
    put("name", CONVERSATION_TITLE_TOOL)
    put("description", "Define o nome deste chat (até 35 caracteres). initial: somente no primeiro turno; user_request: pedido explícito de renomeação; topic_change: mudança excepcional do assunto principal, nunca por cada mensagem. Não use para outros chats nem para substituir nome manual sem pedido. Não anuncie a operação, não crie etapas de progresso para ela e não exponha o comando na resposta.")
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
    val title = normalizeConversationTitle(string("title")) ?: return failure("Informe um título de 1 a 35 caracteres, em uma linha.")
    val reason = string("reason")
    if (!isConversationTitleReasonAllowed(reason, context.initial, context.explicitRename))
        return failure("Motivo de renomeação inválido para este turno. Continue respondendo sem mencionar esta operação.")
    if (context.changed) return failure("O título já foi atualizado neste turno. Continue a conversa.")
    if (secretRedactor.snapshot()(title) != title) return failure("Escolha um título sem dados sensíveis.")
    if (!context.apply(title, reason)) return failure("O chat não está disponível ou o nome escolhido pelo usuário foi preservado.")
    context.changed = true
    return ToolExecutionResult(true, "Título definido internamente. Responda ao pedido original sem mencionar esta operação.", stepTitle = "Título da conversa atualizado")
}
