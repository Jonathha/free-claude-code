package com.example.fcc.agent

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.serialization.json.*
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext

internal class AgentMemoryContext(val scope: String, val epoch: Long) :
    AbstractCoroutineContextElement(Key) {
    companion object Key : CoroutineContext.Key<AgentMemoryContext>
}

internal val PROJECT_MEMORY_TOOLS = setOf("search_memory", "save_memory", "update_memory")

internal suspend fun LocalToolExecutor.projectMemorySchemas(): List<JsonObject> {
    val store = projectMemory ?: return emptyList()
    val context = currentCoroutineContext()[AgentMemoryContext] ?: return emptyList()
    return try {
        if (store.epoch() != context.epoch) emptyList()
        else memoryToolSchemas(store.hasNotes(context.scope))
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        emptyList()
    }
}

internal suspend fun LocalToolExecutor.executeProjectMemory(name: String, args: JsonObject): ToolExecutionResult {
    val store = projectMemory ?: return memoryToolError("Memória indisponível neste contexto.")
    val context = currentCoroutineContext()[AgentMemoryContext]
        ?: return memoryToolError("Memória indisponível neste contexto.")
    fun string(key: String) = (args[key] as? JsonPrimitive)?.takeIf { it.isString }?.content.orEmpty()
    return try {
        if (store.epoch() != context.epoch) return memoryToolError("A memória mudou. Faça um novo turno para consultá-la.")
        if (name != "save_memory" && !store.hasNotes(context.scope)) {
            return memoryToolError("Não há memória disponível neste workspace.")
        }
        val keys = when (name) {
            "search_memory" -> setOf("query")
            "save_memory" -> setOf("text", "basis")
            "update_memory" -> setOf("id", "version", "text", "basis")
            else -> return memoryToolError("Ferramenta indisponível.")
        }
        if (args.keys != keys) return memoryToolError("Argumentos de memória inválidos.")
        if (name == "search_memory") {
            val query = string("query").trim()
            if (query.isBlank() || query.length > 180 || secretRedactor.snapshot()(query) != query) {
                return memoryToolError("Informe termos de busca específicos, sem credenciais.")
            }
            val matches = store.search(context.scope, query, limit = 4)
            if (store.epoch() != context.epoch) return memoryToolError("A memória mudou. Faça um novo turno para consultá-la.")
            ToolExecutionResult(true, buildJsonArray {
                matches.forEach { match -> add(buildJsonObject {
                    put("id", match.id)
                    put("version", match.version)
                    put("text", match.text)
                    put("excerpt", match.isExcerpt)
                }) }
            }.toString(), stepTitle = "Memória consultada", stepDetail = "${matches.size} resultado(s)")
        } else {
            val body = string("text").trim()
            if (string("basis") !in MEMORY_WRITE_BASES || body.isBlank() || body.length > 900) {
                return memoryToolError("Envie uma nota curta baseada em pedido explícito ou decisão confirmada.")
            }
            val entry = if (name == "save_memory") store.save(context.scope, body, context.epoch)
            else {
                val version = (args["version"] as? JsonPrimitive)?.takeUnless { it.isString }?.longOrNull
                val id = string("id").trim()
                if (id.isBlank() || version == null || version <= 0) return memoryToolError("Informe o ID e a versão retornados pela busca.")
                store.update(context.scope, id, version, body, context.epoch)
            }
            ToolExecutionResult(true, buildJsonObject {
                put("id", entry.id)
                put("version", entry.version)
            }.toString(), stepTitle = if (name == "save_memory") "Memória salva" else "Memória atualizada")
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        memoryToolError(if (name == "search_memory") "Não foi possível consultar a memória."
            else "Não foi possível gravar a memória. Não diga que foi salva.")
    }
}

private fun memoryToolError(message: String) = ToolExecutionResult(false, message, stepTitle = "Memória indisponível")
