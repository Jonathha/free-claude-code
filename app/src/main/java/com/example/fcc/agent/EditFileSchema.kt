package com.example.fcc.agent

import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

internal fun editFileSchema() = buildJsonObject {
    put("name", "edit_file")
    put("description", "Substitui um trecho exato sem reescrever o restante. Leia com read_file todas as linhas que serão afetadas (ou o trecho via start_char para linhas extensas), incluindo o contexto usado para distinguir ocorrências. Copie o texto exato, sem números de linha. Se a edição for bloqueada por falta de leitura, leia o intervalo indicado e tente novamente; não contorne com write_file ou terminal.")
    put("input_schema", buildJsonObject {
        put("type", "object")
        put("properties", buildJsonObject {
            for (key in listOf("path", "old_string", "new_string")) {
                put(key, buildJsonObject { put("type", "string") })
            }
            put("replace_all", buildJsonObject { put("type", "boolean") })
        })
        put("required", buildJsonArray {
            for (key in listOf("path", "old_string", "new_string")) add(JsonPrimitive(key))
        })
    })
}
