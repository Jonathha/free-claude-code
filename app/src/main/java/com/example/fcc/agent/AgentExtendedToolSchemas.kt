package com.example.fcc.agent

import kotlinx.serialization.json.*

internal fun extendedAgentToolSchemas(): List<JsonObject> = listOf(
    agentToolSchema("web_search",
        "Pesquisa pública sem chave nem cadastro. mode=web (padrão) para documentação e busca geral (Bing RSS e alternativa HTML pública DuckDuckGo); mode=news para notícias com data de publicação e filtro de dias. Para manchetes gerais em news, query pode ser vazia; para um tema, informe termos específicos. Não envie dados privados.",
        mapOf("query" to stringSchema(),
            "mode" to buildJsonObject { put("type", "string"); put("enum", JsonArray(listOf("web", "news").map(::JsonPrimitive))) },
            "provider" to buildJsonObject { put("type", "string"); put("enum", JsonArray(listOf("auto", "bing", "duckduckgo").map(::JsonPrimitive)))
                put("description", "Em web: auto (padrão) tenta Bing e alternativa em caso de falha; bing usa somente Bing; duckduckgo usa somente DuckDuckGo. Em news, a fonte é escolhida pela ferramenta e provider é ignorado.") },
            "days" to buildJsonObject { put("type", "integer"); put("minimum", 1); put("maximum", 30)
                put("description", "Em news: últimas N janelas de 24h (padrão 1). Em web, este parâmetro é ignorado. Para hoje, confira o dia local nos resultados.") }),
        listOf("query")),
    agentToolSchema("git_clone",
        "Clona um repositório HTTPS público para um caminho novo no workspace. Requer git instalado e terminal autorizado; não recebe credenciais. Não substitua por fetch_url de um ZIP: essa ferramenta só lê uma amostra da resposta.",
        mapOf("url" to stringSchema(), "path" to stringSchema()), listOf("url", "path")),
    agentToolSchema("update_tasks",
        "Sem tasks, consulta tarefas persistidas. Com tasks, substitui a lista completa; preserve IDs e dependências existentes. Status: pending, in_progress, completed, blocked.",
        mapOf("tasks" to buildJsonObject {
            put("type", "array")
            put("items", buildJsonObject {
                put("type", "object")
                put("properties", JsonObject(mapOf(
                    "id" to stringSchema(), "title" to stringSchema(), "status" to stringSchema(),
                    "depends_on" to buildJsonObject { put("type", "array"); put("items", stringSchema()) },
                )))
                put("required", JsonArray(listOf("id", "title", "status").map(::JsonPrimitive)))
            })
        }), emptyList()),
    agentToolSchema("recall_execution",
        "Consulta registros reais de ferramentas desta conversa. Opcionalmente filtre por ferramenta ou informe anchor e step_id para recuperar uma etapa específica.",
        mapOf("tool" to stringSchema(), "anchor" to stringSchema(), "step_id" to stringSchema()), emptyList()),
)

private fun stringSchema() = buildJsonObject { put("type", "string") }

private fun agentToolSchema(name: String, description: String, properties: Map<String, JsonObject>,
                            required: List<String>) = buildJsonObject {
    put("name", name)
    put("description", description)
    put("input_schema", buildJsonObject {
        put("type", "object")
        put("properties", JsonObject(properties))
        put("required", JsonArray(required.map(::JsonPrimitive)))
    })
}
