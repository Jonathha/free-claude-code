package com.example.fcc.agent

import com.example.fcc.model.ReasoningPreference
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal const val AGENT_EFFORT_GUIDE_HEADER = "## [ORIENTAÇÃO DE ESFORÇO]"
internal const val AGENT_EFFORT_LEVEL_HEADER = "## [ESFORÇO ATUAL]"

internal val AGENT_EFFORT_GUIDE = """
    $AGENT_EFFORT_GUIDE_HEADER
    O esforço regula a profundidade, não o tamanho da resposta. Pense antes de responder: interprete a intenção e o contexto, considere detalhes, alternativas, consequências e incertezas relevantes, reavalie decisões e confira a conclusão. Adapte-se à tarefa, inclusive em conversas comuns; não invente requisitos nem verificações. Use o raciocínio nativo quando disponível, sem reproduzir seu canal privado.
    Baixo: compreensão e conferência suficientes, sem aprofundamento desnecessário.
    Médio: avalie a abordagem, detalhes relevantes e coerência da resposta; em tarefas técnicas, examine dependências e consequências.
    Alto: confronte alternativas, casos extremos e riscos de regressão pertinentes.
    Extra: aprofunde as verificações de Alto e procure lacunas relevantes.
    Máx: explore os aspectos incertos com a maior profundidade útil, sem ampliar o escopo. Uma saudação continua simples em qualquer nível.
    Quando precisar de análise adicional, abra [[FCC_WORK_BEGIN]] em linha própria. Nesse bloco escreva notas de trabalho úteis e proporcionais: fatos, hipóteses, decisões e verificações necessárias. Não repita o raciocínio nativo, não inclua segredos nem alongue notas por obrigação. Antes da resposta ou de uma ferramenta, encerre com [[FCC_WORK_END]] em linha própria. [[FCC_FINAL]] também encerra as notas e inicia a resposta. Nunca alterne de volta para notas depois de iniciar a resposta final. Após ferramentas, reavalie os resultados e só então responda; aproveite o contexto anterior sem repetir análises resolvidas.
    Dentro das notas, [[FCC_ACTIVITY: título]] abre um resumo público breve no idioma do usuário. [[FCC_ACTIVITY_UPDATE: novo título]] substitui o título do mesmo bloco ativo conforme o foco evolui. [[FCC_ACTIVITY_DONE]] o conclui. Abra outro apenas quando uma mudança importante justificar, não para cada detalhe; um bloco pode representar toda a análise. Sem metas ou quantidade fixa. Títulos naturais, até 140 caracteres, sem colchetes, segredos ou alegações de ações não realizadas. Não escreva esses comandos dentro de código nem no texto final. Não simule etapas. No nível desligado, dispense notas e resumos extras. Não faça chamadas adicionais para pensar, revisar ou resumir.
    O nível mais recente substitui o anterior. Aplique-o também às próximas etapas da tarefa.
""".trimIndent()

internal fun agentEffortLevel(preference: ReasoningPreference): String =
    when (preference) {
        ReasoningPreference.LOW -> "Baixo"
        ReasoningPreference.MEDIUM -> "Médio"
        ReasoningPreference.HIGH -> "Alto"
        ReasoningPreference.XHIGH -> "Extra"
        ReasoningPreference.MAX -> "Máx"
        ReasoningPreference.OFF -> "Desligado"
        ReasoningPreference.CLIENT, ReasoningPreference.INHERIT -> "Médio"
    }

internal fun agentEffortLevelBlock(preference: ReasoningPreference): String =
    "$AGENT_EFFORT_LEVEL_HEADER\nNível atual: ${agentEffortLevel(preference)}." +
        if (preference == ReasoningPreference.OFF)
            " Não solicite raciocínio extra nem produza resumos de pensamento; mantenha a compreensão necessária à resposta correta."
        else ""

internal fun agentEffortBlocks(preference: ReasoningPreference): List<String> =
    listOf(AGENT_EFFORT_GUIDE, agentEffortLevelBlock(preference))

internal fun isAgentEffortLevelBlock(text: String): Boolean =
    ReasoningPreference.entries.any { agentEffortLevelBlock(it) == text }

/** Keep the actual route's level consistent with the native policy, including fallbacks. */
internal fun withActualAgentEffort(request: JsonObject, preference: ReasoningPreference): JsonObject {
    val blocks = request["system"] as? JsonArray ?: return request
    fun blockText(block: kotlinx.serialization.json.JsonElement): String? {
        val obj = block as? JsonObject ?: return null
        if (obj["type"] != JsonPrimitive("text")) return null
        return (obj["text"] as? JsonPrimitive)?.takeIf { it.isString }?.content
    }
    if (blocks.firstOrNull()?.let(::blockText)?.contains("[IDENTIDADE E FLUXO DO AGENTE]") != true ||
        blocks.none { blockText(it) == AGENT_EFFORT_GUIDE }) return request
    val current = agentEffortLevelBlock(preference)
    val rewritten = blocks.map { block ->
        val text = blockText(block)
        if (text != null && isAgentEffortLevelBlock(text) && text != current)
            JsonObject((block as JsonObject) + ("text" to JsonPrimitive(current)))
        else block
    }
    return if (rewritten == blocks.toList()) request else JsonObject(request + ("system" to JsonArray(rewritten)))
}
