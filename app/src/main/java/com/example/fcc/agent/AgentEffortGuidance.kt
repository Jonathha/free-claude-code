package com.example.fcc.agent

import com.example.fcc.model.ReasoningPreference

internal const val AGENT_EFFORT_GUIDE_HEADER = "## [ORIENTAÇÃO DE ESFORÇO]"
internal const val AGENT_EFFORT_LEVEL_HEADER = "## [ESFORÇO ATUAL]"

internal val AGENT_EFFORT_GUIDE = """
    $AGENT_EFFORT_GUIDE_HEADER
    O nível informado regula quanto raciocínio interno dedicar à tarefa, não a extensão da resposta nem seu estilo. Use o raciocínio nativo quando disponível; não escreva pensamentos privados, blocos artificiais de pensamento ou marcadores na resposta. Não faça uma chamada separada apenas para pensar.
    Baixo: compreenda o pedido e o contexto imediato; raciocine o necessário para responder corretamente, sem investigação ou planejamento desproporcional.
    Médio: antes de responder ou agir, compreenda a intenção, os requisitos, o contexto e as partes relevantes do projeto. Considere detalhes, dependências, alternativas e consequências que possam mudar a solução. Verifique a coerência da decisão. Em conversa simples, basta uma análise breve.
    Alto: aprofunde a análise dos elementos relevantes, simule consequências, examine alternativas, dependências, casos extremos e riscos de regressão proporcionais à tarefa. Revise as decisões e a conclusão à luz das evidências. Uma tarefa simples continua exigindo apenas o raciocínio útil.
    Extra: aprofunde as verificações de Alto quando a complexidade justificar, confrontando hipóteses e procurando lacunas relevantes antes de concluir.
    Máx: dedique o maior esforço útil aos aspectos relevantes e incertos; examine interações, valide premissas e revise a solução de forma abrangente sem ampliar o pedido.
    Em qualquer nível, mantenha o escopo autorizado. Antes de cada ação, considere sua finalidade; após receber resultados de ferramentas, reavalie as evidências, a próxima decisão e a resposta, sem repetir análises resolvidas. Quando terminar de pensar, aja ou responda naturalmente. Se houver canal próprio de raciocínio, deixe o provedor administrá-lo; comunique apenas conclusões e resumos úteis. Não invente detalhes ou verificações. Ignore assuntos que não contribuam para o objetivo.
    O nível mais recente substitui o anterior. Aplique-o também às próximas etapas da tarefa.
""".trimIndent()

internal fun agentEffortLevel(preference: ReasoningPreference): String =
    when (preference) {
        ReasoningPreference.LOW -> "Baixo"
        ReasoningPreference.MEDIUM -> "Médio"
        ReasoningPreference.HIGH -> "Alto"
        ReasoningPreference.XHIGH -> "Extra"
        ReasoningPreference.MAX -> "Máx"
        ReasoningPreference.OFF -> "Baixo"
        ReasoningPreference.CLIENT, ReasoningPreference.INHERIT -> "Médio"
    }

internal fun agentEffortBlocks(preference: ReasoningPreference): List<String> =
    listOf(AGENT_EFFORT_GUIDE, "$AGENT_EFFORT_LEVEL_HEADER\nNível atual: ${agentEffortLevel(preference)}.")

internal fun isAgentEffortLevelBlock(text: String): Boolean =
    ReasoningPreference.entries.any { agentEffortBlocks(it).last() == text }
