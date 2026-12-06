package com.example.fcc.agent

import com.example.fcc.model.ReasoningPreference
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal const val AGENT_EFFORT_GUIDE_HEADER = "## [ORIENTAÇÃO DE ESFORÇO]"
internal const val AGENT_EFFORT_LEVEL_HEADER = "## [ESFORÇO ATUAL]"

internal const val DEEPSEEK_PROGRESS_REMINDER =
    "Em investigação, revisão ou execução longa, mostre progresso no próprio texto, mesmo sem ferramenta. " +
        "Emita [[FCC_ACTIVITY: título concreto]] em linha própria. Se descobrir algo novo no mesmo foco, " +
        "use [[FCC_ACTIVITY_UPDATE: descoberta ou decisão curta]] enquanto a etapa estiver aberta. " +
        "Feche com [[FCC_ACTIVITY_DONE]] em linha própria ao avançar de fase; se precisar de outro bloco, " +
        "abra outro FCC_ACTIVITY. As únicas linhas especiais são as de título acima. Não envolva a resposta em delimitadores: " +
        "entregue toda a conclusão logo após a última linha de título, como texto normal. Entregue a resposta completa, " +
        "não o raciocínio privado. Em pedidos simples ou saudações, não abra etapas."

private val agentEffortLevels = """
    $AGENT_EFFORT_GUIDE_HEADER
    O esforço regula a profundidade, não o tamanho da resposta. Pense antes de responder: interprete a intenção e o contexto, considere detalhes, alternativas, consequências e incertezas relevantes, reavalie decisões e confira a conclusão. Adapte-se à tarefa, inclusive em conversas comuns; não invente requisitos nem verificações. Use o raciocínio nativo quando disponível, sem reproduzir seu canal privado.
    Baixo: compreensão e conferência suficientes, sem aprofundamento desnecessário.
    Médio: avalie a abordagem, detalhes relevantes e coerência da resposta; em tarefas técnicas, examine dependências e consequências.
    Alto: confronte alternativas, casos extremos e riscos de regressão pertinentes.
    Extra: aprofunde as verificações de Alto e procure lacunas relevantes.
    Máx: explore os aspectos incertos com a maior profundidade útil, sem ampliar o escopo. Uma saudação continua simples em qualquer nível.
""".trimIndent()

internal val DEEPSEEK_AGENT_EFFORT_GUIDE = "$agentEffortLevels\n" + """
    Mostre trabalho em curso e descobertas confirmadas em linhas separadas de progresso. Use títulos no idioma do usuário, até 140 caracteres, sem colchetes ou alegações não verificadas. Preserve etapas anteriores: crie uma nova só quando mudar de objetivo, não por ferramenta, token ou retomada.
    Exemplo de protocolo, com títulos a adaptar à tarefa:
    [[FCC_ACTIVITY: Conferindo a ordem das operações]]
    [[FCC_ACTIVITY_UPDATE: Identificada a falta de precedência da multiplicação]]
    [[FCC_ACTIVITY_DONE]]
    Em seguida, escreva a resposta útil no texto normal ou emita a chamada de ferramenta em linha própria. Não mostre etapas extras quando o esforço estiver Desligado.
""".trimIndent()

internal val AGENT_EFFORT_GUIDE = "$agentEffortLevels\n" + """
    Emita o primeiro título antes da ferramenta quando houver uma fase de trabalho relevante. O título acompanha a análise: por exemplo, atualize “Conferindo a ordem das operações” para “Achei a causa: a multiplicação não tinha prioridade” só após confirmar a causa. Ao passar da investigação para a correção ou a verificação, abra uma nova etapa se o foco realmente mudou. Um bloco basta quando não houver essa mudança. Não crie etapas por token, chamada ou retomada de transmissão.
    Em revisão longa sem ferramentas, o progresso público também se aplica: escreva o bloco no texto emitido antes da conclusão, não apenas no modo de raciocínio nativo. Se confirmou algo novo no mesmo foco, refine o título antes de fechar. Exemplo de formato (use títulos próprios e fatos do pedido):
    [[FCC_WORK_BEGIN]]
    [[FCC_ACTIVITY: Conferindo a ordem das operações]]
    [[FCC_ACTIVITY_UPDATE: Identificada a falta de precedência da multiplicação]]
    [[FCC_WORK_END]]
    Dentro de [[FCC_WORK_BEGIN]] e [[FCC_WORK_END]], escreva apenas os marcadores de atividade: nenhum parágrafo da resposta nem o raciocínio interno. Após [[FCC_WORK_END]] ou [[FCC_FINAL]], escreva a resposta útil ao usuário no texto normal, ou chame a ferramenta se ainda faltar trabalho. Não termine a resposta somente com um marcador. Os títulos são públicos, em linguagem natural, no idioma do usuário, com até 140 caracteres e sem colchetes ou alegações não verificadas. Não repita o título como narração fora do bloco. [[FCC_ACTIVITY_DONE]] encerra a etapa. Antes da resposta final ou de uma ferramenta, emita [[FCC_WORK_END]] em linha própria para fechar o bloco. Depois dele, não tente atualizar o título encerrado. [[FCC_FINAL]] também encerra as notas e inicia a resposta final. Nunca volte para notas depois de iniciar a resposta final.
    Após ferramentas, reavalie os resultados sem repetir análises resolvidas. Nunca use marcadores dentro de código, da chamada de ferramenta ou do texto final. Uma saudação não abre bloco. No nível desligado, dispense notas e resumos extras. Não faça chamadas adicionais só para pensar ou publicar progresso.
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
