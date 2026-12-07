package com.example.fcc.agent

import com.example.fcc.model.ReasoningPreference
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal const val AGENT_EFFORT_GUIDE_HEADER = "## [ORIENTAÇÃO DE ESFORÇO]"
internal const val AGENT_EFFORT_LEVEL_HEADER = "## [ESFORÇO ATUAL]"

private const val AGENT_PUBLIC_FOCUS_RULE =
    "Quando as notas públicas estiverem habilitadas, abra uma etapa assim que iniciar um foco relevante, inclusive durante o planejamento e antes da primeira ferramenta. Ao mudar para outro foco relevante, emita [[FCC_ACTIVITY_DONE]] somente se houver uma etapa aberta e abra um novo [[FCC_ACTIVITY: título específico]]. Refinamentos do mesmo foco permanecem na etapa atual; use [[FCC_ACTIVITY_UPDATE: título refinado]] apenas para ajustar o título, sem abrir outra etapa. Não adie a sinalização de uma mudança de foco já ocorrida até a próxima ferramenta ou a resposta final. "
private const val AGENT_ARTIFACT_REVIEW_STAGE_RULE =
    "Depois de salvar o artefato solicitado, quando as notas públicas estiverem habilitadas, abra uma etapa com título específico para conferir a versão efetivamente salva. Se houver uma etapa anterior aberta, emita [[FCC_ACTIVITY_DONE]] antes de abrir a revisão; se a etapa de criação já estiver encerrada e não houver etapa aberta, abra a revisão diretamente, sem emitir DONE. Não alegue conferência sem usar um meio de leitura/verificação disponível e autorizado. "

private const val AGENT_WORK_CONTENT_RULE =
    "Em cada nova geração que exige etapas, emita [[FCC_WORK_BEGIN]] em linha própria antes de qualquer conteúdo de trabalho. " +
        "Abra cada etapa com [[FCC_ACTIVITY: título específico]] em linha própria e desenvolva seu próprio conteúdo de trabalho dentro dela: planejamento, decisões técnicas, cálculos, alternativas pertinentes, descobertas e verificações, conforme o pedido e o esforço atual. " +
        "O aplicativo mostra somente o título no Resumo e separa as notas de trabalho da resposta. Não gere blocos vazios: escreva conteúdo útil antes de encerrar cada etapa com [[FCC_ACTIVITY_DONE]] em linha própria. " +
        "Não reproduza o raciocínio privado do provedor nem antecipe parágrafos da resposta final nessas notas. " +
        "Se ainda estiver no mesmo foco, continue desenvolvendo o conteúdo nessa etapa. Ao mudar de foco, encerre a etapa atual e abra outra com seu próprio título e conteúdo. " +
        "Encerre a etapa aberta com [[FCC_ACTIVITY_DONE]] e as notas com [[FCC_WORK_END]] antes de falar ou chamar uma ferramenta. Use [[FCC_UPDATE]] em linha própria para compartilhar um achado útil e, se ainda precisar analisar, retome com [[FCC_WORK_BEGIN]]; pode chamar a ferramenta diretamente se for o próximo passo. A atualização não encerra a tarefa. Use [[FCC_FINAL]] antes da resposta definitiva. " +
        "Após ferramentas ou retomadas, abra [[FCC_WORK_BEGIN]] quando precisar desenvolver novas etapas. Preserve o trabalho concluído; não repita análises nem comandos confirmados. " +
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
    "Em perguntas difíceis, investigação, revisão ou execução longa, desenvolva cada aspecto relevante no nível atual, mesmo sem ferramenta. Esta orientação substitui qualquer formato anterior de etapas que produzia apenas títulos. " +
        AGENT_WORK_CONTENT_RULE +
        "Use [[FCC_ACTIVITY_UPDATE: título refinado]] apenas para corrigir ou esclarecer o título da própria etapa, nunca para substituir uma etapa por outra. " +
        "Preserve a sequência sem quantidade fixa nem progresso inventado. Comunique descobertas apenas quando úteis; conclua com [[FCC_FINAL]]. " +
        "Se a pergunta exige comparar cenários, avaliar alternativas ou conferir hipóteses em análises distintas, desenvolva cada foco relevante dentro de sua etapa antes da resposta final, mesmo sem ferramentas. Não substitua as etapas por subtítulos Markdown da resposta. " +
        AGENT_PUBLIC_FOCUS_RULE +
        AGENT_ARTIFACT_REVIEW_STAGE_RULE

private val agentEffortLevels = """
    $AGENT_EFFORT_GUIDE_HEADER
    O esforço regula a profundidade da análise, não o tamanho da resposta nem a quantidade de blocos. Pense antes de responder e use o canal de raciocínio nativo quando disponível, sem reproduzi-lo. Quando as notas públicas estiverem habilitadas, o título só indica o foco: desenvolva o conteúdo de trabalho desse aspecto dentro da etapa antes de encerrá-la. Ao passar para outro detalhe, alternativa ou verificação relevante para a conclusão, abra uma nova etapa e analise esse ponto, sem apagar as anteriores. Não invente etapas, requisitos nem verificações.
    Baixo: faça uma análise curta mas bem feita. Entenda o pedido, confira a premissa e valide o essencial antes de concluir. Não abra etapas artificiais em pedidos simples.
    Médio: trabalhe os detalhes que o pedido exige, compare alternativas pertinentes e confira se a conclusão decorre dos dados. Separe os focos relevantes mesmo quando a pergunta difícil couber numa resposta curta ou não exigir ferramentas.
    Alto: investigue mais a fundo cada aspecto importante, confronte alternativas, premissas, casos extremos e riscos de regressão pertinentes, e revise o resultado antes de entregar.
    Extra: aprofunde as verificações de Alto e procure lacunas relevantes.
    Máx: explore os aspectos incertos com a maior profundidade útil, sem ampliar o escopo. Uma saudação continua simples em qualquer nível.
""".trimIndent()

internal val DEEPSEEK_AGENT_EFFORT_GUIDE = "$agentEffortLevels\n" + """
    Mostre trabalho em curso e descobertas confirmadas em etapas de progresso. Use títulos no idioma do usuário, até 140 caracteres, sem colchetes ou alegações não verificadas. Preserve etapas anteriores: crie um novo bloco a cada avanço relevante da análise, inclusive dentro do mesmo objetivo (outro aspecto, alternativa, decisão, revisão ou verificação). Atualize apenas o título da mesma etapa; não crie blocos por ferramenta, token ou retomada. Produza os resumos públicos progressivamente, sem inventar etapas nem impor uma quantidade.
    $AGENT_WORK_CONTENT_RULE
    $AGENT_PUBLIC_FOCUS_RULE
    $AGENT_ARTIFACT_REVIEW_STAGE_RULE
""".trimIndent() + "\n" + agentWorkExample + "\n" + """
    Fale quando houver algo útil; não repita o Resumo nem retome etapas após [[FCC_FINAL]]. No esforço Desligado, não mostre etapas extras.
""".trimIndent()

internal val AGENT_EFFORT_GUIDE = "$agentEffortLevels\n" + """
    Emita o primeiro título quando iniciar uma etapa relevante de análise, antes da ferramenta quando houver uma. Conforme avançar, preserve cada etapa anterior: encerre-a e abra um novo FCC_ACTIVITY ao examinar outro aspecto, descobrir algo relevante, considerar uma alternativa, reconsiderar uma decisão ou revisar a solução, ainda que o objetivo continue idêntico. FCC_ACTIVITY_UPDATE serve apenas para esclarecer o título da mesma etapa, não para substituir uma etapa por outra. Não crie etapas por token, chamada ou retomada de transmissão.
    $AGENT_WORK_CONTENT_RULE
    $AGENT_PUBLIC_FOCUS_RULE
    $AGENT_ARTIFACT_REVIEW_STAGE_RULE
    Em tarefas e conversas que exigem análise, mesmo sem ferramentas, emita as etapas progressivamente no texto antes da conclusão, não apenas no modo de raciocínio nativo. A quantidade depende do trabalho real e do esforço escolhido; não invente etapas nem use uma quantidade fixa.
""".trimIndent() + "\n" + agentWorkExample + "\n" + """
    Fale apenas quando houver algo útil, sem frequência fixa ou repetição do Resumo. Os títulos são públicos, em linguagem natural, no idioma do usuário, até 140 caracteres, sem colchetes ou alegações não verificadas. Não termine somente com um marcador. Não atualize uma etapa encerrada nem retome etapas após [[FCC_FINAL]].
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
