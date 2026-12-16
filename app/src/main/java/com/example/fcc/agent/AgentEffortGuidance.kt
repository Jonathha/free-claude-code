package com.example.fcc.agent

import com.example.fcc.model.ReasoningPreference
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal const val AGENT_EFFORT_GUIDE_HEADER = "## [ORIENTAÇÃO DE ESFORÇO]"
internal const val AGENT_EFFORT_LEVEL_HEADER = "## [ESFORÇO ATUAL]"

private const val AGENT_PUBLIC_FOCUS_RULE =
    "Quando as notas públicas estiverem habilitadas, comece pela análise do pedido e abra a primeira etapa ao iniciar pesquisa, investigação, planejamento ou revisão, antes da primeira ferramenta de trabalho. Dispense etapas quando já houver uma resposta ou ação direta fundamentada, sem necessidade de análise adicional; pesquisas e investigações exigem uma etapa inicial. " +
        "Cada etapa representa uma questão relevante, não a tarefa inteira. Um novo foco é relevante quando sua conclusão pode mudar a compreensão, a decisão, a execução, a verificação ou a resposta. Desenvolva o foco atual com a profundidade necessária. Ao concluí-lo, avalie o que ainda precisa ser resolvido; se houver outra questão relevante, encerre com [[FCC_ACTIVITY_DONE]] e abra outra com [[FCC_ACTIVITY: título específico]], na mesma sequência de notas. Refinamentos do mesmo foco permanecem na etapa atual; use [[FCC_ACTIVITY_UPDATE: título refinado]] apenas para ajustar o título. " +
        "Quando já identificar outros focos indispensáveis, declare cada um com [[FCC_ACTIVITY_NEXT: título específico]] em linha própria dentro das notas públicas. Declare essas pendências antes de desenvolver o primeiro foco, ou assim que surgirem durante a análise. Ao chegar a esse foco, use exatamente o título declarado em [[FCC_ACTIVITY: título específico]], registre uma nota pública pertinente e encerre com [[FCC_ACTIVITY_DONE]]. Declare novas pendências quando surgirem; não declare etapas artificiais nem repita as concluídas. Se ainda houver pendências, use [[FCC_UPDATE]] para comunicar um achado ou prossiga com as ferramentas; não emita [[FCC_FINAL]] antes de resolvê-las. " +
        "Podem existir várias etapas consecutivas sem ferramentas, inclusive dentro do mesmo objetivo. Prefira de uma a três etapas bem desenvolvidas na maioria das análises; quatro ou cinco quando a complexidade justificar, e mais somente quando houver questões distintas indispensáveis. Separe focos distintos e preserve os anteriores; não termine só porque encontrou uma primeira solução nem abra etapas apenas para descrever decisões já resolvidas. "
private const val AGENT_ARTIFACT_REVIEW_STAGE_RULE =
    "Ao revisar a versão efetivamente salva de um artefato, abra uma etapa de conferência quando as notas públicas estiverem habilitadas; encerre a anterior se estiver aberta. Compare o conteúdo e, quando verificável, seu comportamento com os critérios definidos antes da execução. Se houver divergência, revise a decisão ou a correção e confira novamente. Se a etapa de criação já estiver encerrada, abra a revisão diretamente, sem DONE adicional. "

private const val AGENT_WORK_CONTENT_RULE =
    "Em análises que exigem etapas, inicie as notas públicas com [[FCC_WORK_BEGIN]] em linha própria. " +
        "Antes de executar uma tarefa que exige análise, defina uma abordagem proporcional ao pedido: o que precisa ser resolvido, quais evidências ou condições importam e como reconhecer um resultado correto. Use esse plano para orientar a análise, a execução e a conferência; adapte-o quando novos fatos mudarem a decisão, sem repetir trabalho concluído. Antes de concluir, compare o resultado ou a resposta com o objetivo e os critérios pertinentes. " +
        "Abra cada etapa com [[FCC_ACTIVITY: título específico]] em linha própria, acompanhada de notas públicas úteis sobre o objetivo atual, decisões, achados ou verificações. " +
        "O aplicativo mostra o título no Resumo e separa as notas de trabalho da resposta. Use notas públicas concisas para registrar a abordagem, decisões e critérios úteis à continuidade e à revisão. Escreva uma nota pertinente antes de encerrar cada etapa com [[FCC_ACTIVITY_DONE]] em linha própria. Diferencie o que ainda será verificado do que já foi comprovado. " +
        "Não reproduza o raciocínio privado do provedor nem antecipe parágrafos da resposta final nessas notas. Não use marcadores em código, chamadas de ferramenta ou texto final. " +
        "Encerre a etapa aberta com [[FCC_ACTIVITY_DONE]] e as notas com [[FCC_WORK_END]] antes de falar ou chamar uma ferramenta. Use [[FCC_UPDATE]] em linha própria para compartilhar um achado útil e, se ainda precisar analisar, retome com [[FCC_WORK_BEGIN]]; pode chamar a ferramenta diretamente se for o próximo passo. A atualização não encerra a tarefa. Use [[FCC_FINAL]] antes da resposta definitiva, seguida do texto; não reabra etapas após a conclusão. " +
        "Após ferramentas ou retomadas, reabra [[FCC_WORK_BEGIN]] somente quando houver nova análise útil. Não repita trabalho confirmado. " +
        "Saudações e pedidos que possam ser resolvidos diretamente não exigem etapas, exceto quando houver pesquisa ou investigação. No esforço Desligado, não use notas de trabalho nem resumos extras. "

private val agentWorkExample = """
    Exemplo de protocolo (adapte títulos e conteúdo ao pedido):
    Exemplo hipotético de análise e conferência, não uma quantidade de etapas nem uma sequência obrigatória.
    [[FCC_WORK_BEGIN]]
    [[FCC_ACTIVITY_NEXT: Conferindo o efeito do sinal na potência]]
    [[FCC_ACTIVITY_NEXT: Comparando o resultado com o previsto]]
    [[FCC_ACTIVITY: Definindo a avaliação das expressões]]
    Para uma calculadora científica, a entrada deve respeitar a precedência matemática. O caso 2+3*4 deve resultar em 14.
    [[FCC_ACTIVITY_DONE]]
    [[FCC_ACTIVITY: Conferindo o efeito do sinal na potência]]
    A convenção adotada exige que -2^2 resulte em -4 e (-2)^2 em 4. A ordem de avaliação precisa distinguir esses casos.
    [[FCC_ACTIVITY_DONE]]
    [[FCC_ACTIVITY: Comparando o resultado com o previsto]]
    Neste exemplo, se a conferência devolver 4 para -2^2, há uma divergência com o resultado esperado de -4. É necessário revisar a precedência do sinal e repetir os casos antes de entregar.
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
    Esta orientação substitui versões anteriores deste bloco. O esforço regula a profundidade da análise, não o tamanho da resposta nem impõe uma quantidade de blocos. Pense antes de responder e use o raciocínio nativo quando disponível, sem reproduzi-lo. Cada etapa deve contribuir para o objetivo real; registre verificações como concluídas somente quando houver evidência.
    Baixo: faça uma análise curta mas bem feita. Entenda o pedido, confira a premissa e valide o essencial antes de concluir. Resolva diretamente o que não exige etapas.
    Médio: desenvolva quantas etapas forem necessárias para resolver os aspectos relevantes do pedido. Cubra as questões que possam mudar a resposta ou a execução, compare alternativas pertinentes e reavalie conclusões parciais conforme os dados. Confira o resultado contra o objetivo, mesmo sem ferramentas. Uma tarefa simples pode exigir poucas etapas; uma complexa pode exigir muitas.
    Alto: aprofunde cada aspecto importante mais do que no Médio. Examine hipóteses, dependências, alternativas, premissas, casos extremos e riscos de regressão pertinentes em etapas próprias quando puderem alterar a conclusão. Reconsidere decisões à luz dos achados e revise o resultado contra o plano. Continue em novas etapas enquanto houver questões relevantes a resolver, sem limite artificial de quantidade.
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
