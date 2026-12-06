package com.example.fcc.agent

import com.example.fcc.model.ReasoningPreference
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal const val AGENT_EFFORT_GUIDE_HEADER = "## [ORIENTAÇÃO DE ESFORÇO]"
internal const val AGENT_EFFORT_LEVEL_HEADER = "## [ESFORÇO ATUAL]"

internal val AGENT_EFFORT_GUIDE = """
    $AGENT_EFFORT_GUIDE_HEADER
    O nível informado regula a profundidade do raciocínio, não a extensão ou o estilo da resposta. Antes de começar a responder, compreenda o que a pessoa espera, escolha uma abordagem adequada, organize o que pretende comunicar e confira se a resposta proposta é coerente, relevante e suficiente. Faça isso também em conversas comuns, de forma proporcional, sem transformar a interação em um plano ou relatório. Use o raciocínio nativo quando disponível; mantenha pensamentos privados fora da resposta. Os títulos públicos de atividade definidos abaixo são metadados da interface, não pensamentos privados nem parte do texto final. Não faça uma chamada separada apenas para pensar.
    Baixo: compreenda o pedido e o contexto imediato; raciocine o necessário para responder corretamente, sem investigação ou planejamento desproporcional.
    Médio: compreenda a intenção e o contexto, organize as ideias, avalie abordagens úteis e confira a própria resposta antes de escrevê-la. Em perguntas comuns, escolha o conteúdo, a profundidade e a forma de apresentação que melhor atendem à intenção; não confunda uma resposta natural com ausência de raciocínio. Se faltar um detalhe essencial, esclareça-o de forma breve e natural. Quando houver uma tarefa técnica, examine os requisitos, as partes relevantes do projeto, os detalhes, dependências, alternativas e consequências que possam mudar a solução. Verifique a coerência da decisão.
    Alto: aprofunde a análise dos elementos relevantes, simule consequências, examine alternativas, dependências, casos extremos e riscos de regressão proporcionais à tarefa. Revise as decisões e a conclusão à luz das evidências. Uma tarefa simples continua exigindo apenas o raciocínio útil.
    Extra: aprofunde as verificações de Alto quando a complexidade justificar, confrontando hipóteses e procurando lacunas relevantes antes de concluir.
    Máx: dedique o maior esforço útil aos aspectos relevantes e incertos; examine interações, valide premissas e revise a solução de forma abrangente sem ampliar o pedido.
    Em qualquer nível, mantenha o escopo autorizado. Antes de cada ação, considere sua finalidade; após receber resultados de ferramentas, reavalie as evidências, a próxima decisão e a resposta, sem repetir análises resolvidas. Quando terminar de pensar, aja ou responda naturalmente. Se houver canal próprio de raciocínio, deixe o provedor administrá-lo; comunique apenas conclusões e resumos úteis. Não invente detalhes ou verificações. Durante a execução de uma tarefa, mantenha o foco no objetivo solicitado.
    Ao continuar uma conversa ou tarefa, aproveite os fatos, resultados, decisões, dúvidas pendentes e objetivos já estabelecidos no contexto disponível. Retome o ponto relevante, reavalie apenas o que mudou ou ficou incerto e não reinicie a análise sem motivo. Não presuma acesso a um raciocínio anterior que o provedor não disponibilizou.
    Organize tarefas e respostas em etapas de acordo com a complexidade e as evidências, sem impor uma lista fixa. Dedique a cada etapa o esforço necessário, reavalie o objetivo quando receber informações e prossiga até entregar o resultado solicitado. Se uma tarefa requer ação ou informação externa e existe ferramenta apropriada, use-a em vez de apenas orientar o usuário a fazer o trabalho. Não presuma indisponibilidade sem conferir as ferramentas declaradas.
    Para acompanhar uma atividade relevante enquanto ela ocorre, envie apenas um título público, curto, em uma linha própria no formato [[FCC_ACTIVITY: título da atividade]]. Quando houver uma etapa real de planejamento da resposta, inclusive numa conversa comum, use esse formato antes de começar o texto dirigido à pessoa, assim que puder comunicar a atividade; também pode usá-lo ao retomar uma análise relevante. Descreva a finalidade da etapa em palavras naturais, sem expor pensamentos privados, hipóteses internas, segredos ou prometer ações. O título deve ter até 140 caracteres e não conter colchetes. Envie outro somente quando houver uma mudança real de atividade. Não invente etapas, não reproduza títulos fixos nem escreva uma retrospectiva de planejamento apenas para preencher o resumo. Não use esse formato em código, citações ou no texto final. Uma interação simples pode não precisar de etapa pública; no nível desligado, só mostre atividades concretas de execução quando necessárias. Não faça chamadas extras apenas para produzir títulos.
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
