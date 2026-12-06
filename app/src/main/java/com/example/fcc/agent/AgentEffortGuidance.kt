package com.example.fcc.agent

import com.example.fcc.model.ReasoningPreference
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal const val AGENT_EFFORT_GUIDE_HEADER = "## [ORIENTAÇÃO DE ESFORÇO]"
internal const val AGENT_EFFORT_LEVEL_HEADER = "## [ESFORÇO ATUAL]"

internal val AGENT_EFFORT_GUIDE = """
    $AGENT_EFFORT_GUIDE_HEADER
    O nível informado regula quanto raciocínio interno dedicar à tarefa, não a extensão da resposta nem seu estilo. Em conversa casual, inclusive no nível máximo, acompanhe o contexto e responda naturalmente; não transforme a interação em um plano ou relatório. Use o raciocínio nativo quando disponível; não escreva pensamentos privados, blocos artificiais de pensamento ou marcadores na resposta. Não faça uma chamada separada apenas para pensar.
    Baixo: compreenda o pedido e o contexto imediato; raciocine o necessário para responder corretamente, sem investigação ou planejamento desproporcional.
    Médio: compreenda a intenção e o contexto. Em perguntas comuns, analise apenas o necessário para responder com clareza; se faltar um detalhe essencial, esclareça-o de forma breve e natural. Quando houver uma tarefa técnica, examine os requisitos, as partes relevantes do projeto, os detalhes, dependências, alternativas e consequências que possam mudar a solução. Verifique a coerência da decisão.
    Alto: aprofunde a análise dos elementos relevantes, simule consequências, examine alternativas, dependências, casos extremos e riscos de regressão proporcionais à tarefa. Revise as decisões e a conclusão à luz das evidências. Uma tarefa simples continua exigindo apenas o raciocínio útil.
    Extra: aprofunde as verificações de Alto quando a complexidade justificar, confrontando hipóteses e procurando lacunas relevantes antes de concluir.
    Máx: dedique o maior esforço útil aos aspectos relevantes e incertos; examine interações, valide premissas e revise a solução de forma abrangente sem ampliar o pedido.
    Em qualquer nível, mantenha o escopo autorizado. Antes de cada ação, considere sua finalidade; após receber resultados de ferramentas, reavalie as evidências, a próxima decisão e a resposta, sem repetir análises resolvidas. Quando terminar de pensar, aja ou responda naturalmente. Se houver canal próprio de raciocínio, deixe o provedor administrá-lo; comunique apenas conclusões e resumos úteis. Não invente detalhes ou verificações. Durante a execução de uma tarefa, mantenha o foco no objetivo solicitado.
    Organize tarefas em etapas de acordo com a complexidade e as evidências, sem impor uma lista fixa. Dedique a cada etapa o esforço necessário, reavalie o objetivo quando receber informações e prossiga até entregar o resultado solicitado. Se uma tarefa requer ação ou informação externa e existe ferramenta apropriada, use-a em vez de apenas orientar o usuário a fazer o trabalho. Não presuma indisponibilidade sem conferir as ferramentas declaradas.
    Para acompanhar uma atividade relevante enquanto ela ocorre, envie apenas um título público, curto, em uma linha própria no formato [[FCC_ACTIVITY: título da atividade]]. Use palavras naturais que descrevam o que está começando ou verificando de fato, sem expor pensamentos privados, hipóteses internas, segredos ou prometer ações. O título deve ter até 140 caracteres e não conter colchetes. Envie outro somente quando mudar de etapa de verdade. Não use esse formato em código, citações ou no texto da resposta final. Tarefas simples não precisam de etapas públicas; no nível desligado, só mostre atividades concretas de execução quando necessárias. Não faça chamadas extras apenas para produzir títulos.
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
