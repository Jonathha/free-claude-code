package com.example.fcc.agent

import kotlinx.serialization.json.*

internal fun validateAgentTasks(tasks: JsonArray): JsonArray {
    require(tasks.size <= 100) { "Máximo de 100 tarefas." }
    val entries = linkedMapOf<String, Pair<String, List<String>>>()
    for (element in tasks) {
        val task = element as? JsonObject ?: error("Tarefa inválida.")
        require(task.keys.all { it in setOf("id", "title", "status", "depends_on") }) { "Campo de tarefa inválido." }
        fun field(key: String) = (task[key] as? JsonPrimitive)?.takeIf { it.isString }?.content.orEmpty()
        val id = field("id")
        val title = field("title")
        val status = field("status")
        require(id.matches(Regex("[A-Za-z0-9_-]{1,64}")) && title.isNotBlank() && title.length <= 300) { "ID ou título inválido." }
        require(status in setOf("pending", "in_progress", "completed", "blocked")) { "Status inválido." }
        val deps = task["depends_on"]?.let { (it as? JsonArray ?: error("Dependências inválidas.")).map { dep ->
            (dep as? JsonPrimitive)?.takeIf { it.isString }?.content ?: error("Dependência inválida.")
        } }.orEmpty()
        require(deps.size <= 100 && deps.distinct().size == deps.size) { "Dependências inválidas." }
        require(entries.put(id, status to deps) == null) { "ID de tarefa duplicado." }
    }
    val done = mutableSetOf<String>()
    val visiting = mutableSetOf<String>()
    fun visit(id: String) {
        if (id in done) return
        require(visiting.add(id)) { "Ciclo nas dependências." }
        val entry = entries[id] ?: error("Dependência inexistente: $id")
        for (dep in entry.second) {
            visit(dep)
            if (entry.first in setOf("in_progress", "completed"))
                require(entries.getValue(dep).first == "completed") { "Dependência não concluída: $dep" }
        }
        visiting.remove(id)
        done.add(id)
    }
    entries.keys.forEach(::visit)
    return tasks
}
