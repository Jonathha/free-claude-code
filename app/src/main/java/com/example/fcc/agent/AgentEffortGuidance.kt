package com.example.fcc.agent

import com.example.fcc.model.ReasoningPreference
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal const val AGENT_EFFORT_GUIDE_HEADER = "## [ORIENTAÇÃO DE ESFORÇO]"
internal const val AGENT_EFFORT_LEVEL_HEADER = "## [ESFORÇO ATUAL]"

private const val AGENT_PUBLIC_FOCUS_RULE =
    "Quando as notas públicas estiverem habilitadas, abra uma etapa ao iniciar um foco relevante de análise, antes da primeira ferramenta quando houver uma. Refinamentos do mesmo foco permanecem na etapa atual; use [[FCC_ACTIVITY_UPDATE: título refinado]] apenas para ajustar o título. Cada etapa representa um foco, não a tarefa inteira. Desenvolva esse foco com a profundidade necessária; ao concluir sua análise, decida se outro aspecto precisa ser examinado. Se precisar, encerre a etapa com [[FCC_ACTIVITY_DONE]] e abra outra com [[FCC_ACTIVITY: título específico]], na mesma sequência de notas, preservando as anteriores. Podem existir várias etapas consecutivas sem ferramentas, inclusive dentro do mesmo objetivo. A quantidade é sua decisão: poucos blocos são adequados quando bastam; não concentre focos distintos em um único bloco nem encerre a análise só porque encontrou uma primeira solução. "
private const val AGENT_ARTIFACT_REVIEW_STAGE_RULE =
    "Ao revisar a versão efetivamente salva de um artefato, abra uma etapa de conferência quando as notas públicas estiverem habilitadas; encerre a anterior se estiver aberta. Se a etapa de criação já estiver encerrada, abra a revisão diretamente, sem DONE adicional. "

private const val AGENT_WORK_CONTENT_RULE =
    "Em análises que exigem etapas, inicie as notas públicas com [[FCC_WORK_BEGIN]] em linha própria. " +
        "Abra cada etapa com [[FCC_ACTIVITY: título específico]] em linha própria, acompanhada de notas úteis sobre decisões, achados ou verificações reais. " +
        "O aplicativo mostra somente o título no Resumo e separa as notas de trabalho da resposta. Não gere blocos vazios: escreva conteúdo útil antes de encerrar cada etapa com [[FCC_ACTIVITY_DONE]] em linha própria. " +
        "Não reproduza o raciocínio privado do provedor nem antecipe parágrafos da resposta final nessas notas. Não use marcadores em código, chamadas de ferramenta ou texto final. " +
        "Encerre a etapa aberta com [[FCC_ACTIVITY_DONE]] e as notas com [[FCC_WORK_END]] antes de falar ou chamar uma ferramenta. Use [[FCC_UPDATE]] em linha própria para compartilhar um achado útil e, se ainda precisar analisar, retome com [[FCC_WORK_BEGIN]]; pode chamar a ferramenta diretamente se for o próximo passo. A atualização não encerra a tarefa. Use [[FCC_FINAL]] antes da resposta definitiva, seguida do texto; não reabra etapas após a conclusão. " +
        "Após ferramentas ou retomadas, reabra [[FCC_WORK_BEGIN]] somente quando houver nova análise útil. Não repita trabalho confirmado. " +
        "Saudações e pedidos simples não exigem etapas; no esforço Desligado, não use notas de trabalho nem resumos extras. "

private val agentWorkExample = """
    Exemplo de protocolo (adapte títulos e conteúdo ao pedido):
    [[FCC_WORK_BEGIN]]
    [[FCC_ACTIVITY: Definindo a aparência da água]]
    A superfície utilizará transparência, reflexos e variações de profundidade para representar a água de maneira natural.
    [[FCC_ACTIVITY_DONE]]
    [[FCC_ACTIVITY: Desenvolvendo o movimento das ondas]]
    Combinar ondas com amplitudes e velocidades diferentes para evitar movimentos repetitivos. Atualizar as normais da superfície durante a animação.
    [[FCC_ACTIVITY_DONE]]
    [[FCC_WORK_END]]
""".trimIndent()

internal const val DEEPSEEK_PROGRESS_REMINDER =
    "Em perguntas difíceis, investigação ou execução longa, analise os focos relevantes no nível atual, mesmo sem ferramentas. " +
        AGENT_WORK_CONTENT_RULE +
        "Não crie etapas por chamada, token ou retomada. " +
        AGENT_PUBLIC_FOCUS_RULE +
        AGENT_ARTIFACT_REVIEW_STAGE_RULE

private val agentEffortLevels = """
    $AGENT_EFFORT_GUIDE_HEADER
    O esforço regula a profundidade da análise, não o tamanho da resposta nem a quantidade de blocos. Pense antes de responder e use o raciocínio nativo quando disponível, sem reproduzi-lo. Não invente etapas nem verificações.
    Baixo: faça uma análise curta mas bem feita. Entenda o pedido, confira a premissa e valide o essencial antes de concluir. Não abra etapas artificiais em pedidos simples.
    Médio: desenvolva quantas etapas forem necessárias para resolver os aspectos relevantes do pedido. Compare alternativas pertinentes, reavalie conclusões parciais e confira se a conclusão decorre dos dados, mesmo sem ferramentas. Uma tarefa simples pode exigir poucas etapas; uma complexa pode exigir muitas.
    Alto: aprofunde cada aspecto importante mais do que no Médio. Explore novas hipóteses, dependências, alternativas, premissas, casos extremos e riscos de regressão pertinentes; reconsidere decisões e revise o resultado. Continue em novas etapas enquanto houver pontos relevantes a resolver, sem limite artificial de quantidade.
    Extra: amplie as verificações de Alto, investigue lacunas relevantes e confronte evidências independentes antes de concluir.
    Máx: desenvolva a análise e a revisão com a maior profundidade útil, incluindo incertezas e consequências relevantes, sem ampliar o escopo. Uma saudação continua simples em qualquer nível.
""".trimIndent()

internal val DEEPSEEK_AGENT_EFFORT_GUIDE = "$agentEffortLevels\n" + """
    Use títulos naturais no idioma do usuário, até 140 caracteres, sem colchetes. Produza as etapas progressivamente, inclusive em análises difíceis sem ferramentas, sem quantidade fixa nem blocos por ferramenta, token ou retomada.
    $AGENT_WORK_CONTENT_RULE
    $AGENT_PUBLIC_FOCUS_RULE
    $AGENT_ARTIFACT_REVIEW_STAGE_RULE
""".trimIndent() + "\n" + agentWorkExample + "\n" + """
    Fale quando houver algo útil; não repita o Resumo nem retome etapas após [[FCC_FINAL]]. O nível mais recente substitui o anterior. No esforço Desligado, não mostre etapas extras.
""".trimIndent()

internal val AGENT_EFFORT_GUIDE = "$agentEffortLevels\n" + """
    Produza as etapas progressivamente, inclusive em análises difíceis sem ferramentas. Não crie etapas por token, chamada ou retomada.
    $AGENT_WORK_CONTENT_RULE
    $AGENT_PUBLIC_FOCUS_RULE
    $AGENT_ARTIFACT_REVIEW_STAGE_RULE
""".trimIndent() + "\n" + agentWorkExample + "\n" + """
    Os títulos são públicos, naturais, no idioma do usuário, até 140 caracteres, sem colchetes. Não atualize etapa encerrada nem faça chamadas adicionais só para publicar progresso.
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
