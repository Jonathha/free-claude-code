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

internal const val DEEPSEEK_PROGRESS_REMINDER =
    "Em perguntas difíceis, investigação, revisão ou execução longa, analise cada aspecto relevante no nível atual e mostre só os títulos públicos, mesmo sem ferramenta. " +
        "Emita [[FCC_ACTIVITY: título concreto]] em linha própria ao iniciar uma etapa real de análise. " +
        "Quando examinar outro aspecto, descobrir algo relevante, reconsiderar uma decisão ou revisar a solução, " +
        "feche com [[FCC_ACTIVITY_DONE]] e abra outro FCC_ACTIVITY em linha própria, mesmo no mesmo objetivo e sem ferramentas. " +
        "Use [[FCC_ACTIVITY_UPDATE: título refinado]] apenas para corrigir ou esclarecer o título da própria etapa, nunca para substituir uma etapa por outra. " +
        "Preserve a sequência e emita as etapas à medida que o trabalho avança, sem quantidade fixa nem progresso inventado. Não envolva a resposta em delimitadores: " +
        "entregue toda a conclusão logo após a última linha de título, como texto normal. Entregue a resposta completa, " +
        "não o raciocínio privado. Em pedidos simples ou saudações, não abra etapas. " +
        "Se a pergunta exige comparar cenários, avaliar alternativas ou conferir hipóteses em análises distintas, emita os marcadores de cada foco relevante em linhas próprias antes da resposta final, mesmo sem ferramentas. Não substitua as etapas por subtítulos Markdown da resposta. " +
        AGENT_PUBLIC_FOCUS_RULE +
        AGENT_ARTIFACT_REVIEW_STAGE_RULE

private val agentEffortLevels = """
    $AGENT_EFFORT_GUIDE_HEADER
    O esforço regula a profundidade da análise, não o tamanho da resposta nem a quantidade de blocos. Pense antes de responder e use o canal de raciocínio nativo quando disponível, sem reproduzi-lo. Quando as notas públicas estiverem habilitadas, o título só indica o foco: desenvolva a análise desse aspecto antes de encerrá-lo. Ao passar para outro detalhe, alternativa ou verificação relevante para a conclusão, abra uma nova etapa e analise esse ponto, sem apagar as anteriores. Não invente etapas, requisitos nem verificações.
    Baixo: faça uma análise curta mas bem feita. Entenda o pedido, confira a premissa e valide o essencial antes de concluir. Não abra etapas artificiais em pedidos simples.
    Médio: trabalhe os detalhes que o pedido exige, compare alternativas pertinentes e confira se a conclusão decorre dos dados. Separe os focos relevantes mesmo quando a pergunta difícil couber numa resposta curta ou não exigir ferramentas.
    Alto: investigue mais a fundo cada aspecto importante, confronte alternativas, premissas, casos extremos e riscos de regressão pertinentes, e revise o resultado antes de entregar.
    Extra: aprofunde as verificações de Alto e procure lacunas relevantes.
    Máx: explore os aspectos incertos com a maior profundidade útil, sem ampliar o escopo. Uma saudação continua simples em qualquer nível.
""".trimIndent()

internal val DEEPSEEK_AGENT_EFFORT_GUIDE = "$agentEffortLevels\n" + """
    Mostre trabalho em curso e descobertas confirmadas em linhas separadas de progresso. Use títulos no idioma do usuário, até 140 caracteres, sem colchetes ou alegações não verificadas. Preserve etapas anteriores: crie um novo bloco a cada avanço relevante da análise, inclusive dentro do mesmo objetivo (outro aspecto, alternativa, decisão, revisão ou verificação). Atualize apenas o título da mesma etapa; não crie blocos por ferramenta, token ou retomada. Produza os resumos públicos progressivamente, sem inventar etapas nem impor uma quantidade.
    Exemplo de protocolo, com títulos a adaptar à tarefa:
    [[FCC_ACTIVITY: Conferindo a ordem das operações]]
    [[FCC_ACTIVITY_DONE]]
    [[FCC_ACTIVITY: Avaliando como corrigir a precedência da multiplicação]]
    [[FCC_ACTIVITY_DONE]]
    [[FCC_ACTIVITY: Revisando o tratamento de expressões inválidas]]
    [[FCC_ACTIVITY_DONE]]
    Em seguida, escreva a resposta útil no texto normal ou emita a chamada de ferramenta em linha própria. Não mostre etapas extras quando o esforço estiver Desligado.
""".trimIndent()

internal val AGENT_EFFORT_GUIDE = "$agentEffortLevels\n" + """
    Emita o primeiro título quando iniciar uma etapa relevante de análise, antes da ferramenta quando houver uma. Conforme avançar, preserve cada etapa anterior: encerre-a e abra um novo FCC_ACTIVITY ao examinar outro aspecto, descobrir algo relevante, considerar uma alternativa, reconsiderar uma decisão ou revisar a solução, ainda que o objetivo continue idêntico. FCC_ACTIVITY_UPDATE serve apenas para esclarecer o título da mesma etapa, não para substituir uma etapa por outra. Não crie etapas por token, chamada ou retomada de transmissão.
    $AGENT_PUBLIC_FOCUS_RULE
    $AGENT_ARTIFACT_REVIEW_STAGE_RULE
    Em tarefas e conversas que exigem análise, mesmo sem ferramentas, emita os resumos públicos progressivamente no texto antes da conclusão, não apenas no modo de raciocínio nativo. A quantidade depende do trabalho real e do esforço escolhido; não invente etapas nem use uma quantidade fixa. Exemplo de formato (use títulos próprios e fatos do pedido):
    [[FCC_WORK_BEGIN]]
    [[FCC_ACTIVITY: Conferindo a ordem das operações]]
    [[FCC_ACTIVITY_DONE]]
    [[FCC_ACTIVITY: Avaliando como corrigir a precedência da multiplicação]]
    [[FCC_ACTIVITY_DONE]]
    [[FCC_ACTIVITY: Revisando o tratamento de expressões inválidas]]
    [[FCC_WORK_END]]
    Dentro de [[FCC_WORK_BEGIN]] e [[FCC_WORK_END]], escreva os marcadores de atividade. Se precisar registrar algo para continuar o trabalho, use apenas notas operacionais curtas, não a transcrição do raciocínio interno nem parágrafos da resposta. O título público não substitui a análise da etapa. Após [[FCC_WORK_END]] ou [[FCC_FINAL]], escreva a resposta útil ao usuário no texto normal, ou chame a ferramenta se ainda faltar trabalho. Não termine a resposta somente com um marcador. Os títulos são públicos, em linguagem natural, no idioma do usuário, com até 140 caracteres e sem colchetes ou alegações não verificadas. Não repita o título como narração fora do bloco. [[FCC_ACTIVITY_DONE]] encerra a etapa. Antes da resposta final ou de uma ferramenta, emita [[FCC_WORK_END]] em linha própria para fechar o bloco. Depois dele, não tente atualizar o título encerrado. [[FCC_FINAL]] também encerra as notas e inicia a resposta final. Nunca volte para notas depois de iniciar a resposta final.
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
