package com.example.fcc.memory

import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID
import kotlinx.serialization.json.*

internal data class MemoryEntry(
    val id: String,
    val scope: String,
    val text: String,
    val version: Long,
    val isExcerpt: Boolean = false,
)

internal data class MemorySnapshot(val epoch: Long, val entries: List<MemoryEntry>, val used: Int)

/** Local notes; access to a scope is selected by the runtime, never by model arguments. */
internal class ProjectMemoryStore(file: File, private val isSensitive: (String) -> Boolean) {
    private val file = file.canonicalFile
    private val lock = locks[(this.file.path.hashCode() and Int.MAX_VALUE) % locks.size]
    private val temporaryPrefix = this.file.name + "."

    init {
        synchronized(lock) {
            // A stopped process can leave a temporary file but it is never committed.
            this.file.parentFile?.listFiles { _, name -> name.startsWith(temporaryPrefix) && name.endsWith(".tmp") }
                ?.forEach { it.delete() }
        }
    }

    fun snapshot(scope: String? = null): MemorySnapshot = synchronized(lock) {
        val state = load()
        if (scope == null) state else state.copy(entries = state.entries.filter { it.scope == scope })
    }

    fun epoch(): Long = synchronized(lock) { load().epoch }
    fun count(): Int = synchronized(lock) { load().entries.size }
    fun contains(id: String): Boolean = synchronized(lock) { load().entries.any { it.id == id } }
    fun hasNotes(scope: String): Boolean = synchronized(lock) { load().entries.any { it.scope == scope } }

    fun search(scope: String, query: String, limit: Int = 8): List<MemoryEntry> = synchronized(lock) {
        val terms = searchWord.findAll(query.take(8_192))
            .map { it.value.lowercase(Locale.ROOT) }
            .filter { it !in commonWords }
            .distinct().take(16).toList()
        if (terms.isEmpty() || limit <= 0) return@synchronized emptyList()
        val matches = load().entries.asReversed().asSequence().filter { it.scope == scope }.mapNotNull { entry ->
            val positions = terms.map { entry.text.indexOf(it, ignoreCase = true) }.filter { it >= 0 }
            positions.minOrNull()?.let { Triple(entry, positions.size, it) }
        }.sortedByDescending { it.second }
        var remaining = 4_000
        buildList {
            for ((entry, _, index) in matches) {
                if (size >= limit.coerceAtMost(8) || remaining == 0) break
                if (memoryContainsSensitiveContent(entry.text, isSensitive)) continue
                val cap = remaining.coerceAtMost(1_200)
                val length = memoryCodePoints(entry.text)
                val result = if (length <= cap) entry else {
                    val beforeMatch = entry.text.codePointCount(0, index)
                    val start = (beforeMatch - cap / 4).coerceIn(0, length - cap)
                    val first = entry.text.offsetByCodePoints(0, start)
                    val last = entry.text.offsetByCodePoints(first, cap)
                    entry.copy(text = entry.text.substring(first, last), isExcerpt = true)
                }
                remaining -= memoryCodePoints(result.text)
                add(result)
            }
        }
    }

    fun save(scope: String, text: String, expectedEpoch: Long): MemoryEntry = synchronized(lock) {
        requireScope(scope)
        val state = load()
        checkEpoch(state, expectedEpoch)
        val points = validateText(text)
        state.entries.firstOrNull { it.scope == scope && it.text == text }?.let { return@synchronized it }
        val used = requireMemoryQuota(state.used, 0, points)
        val entry = MemoryEntry(UUID.randomUUID().toString(), scope, text, 1L)
        commit(MemorySnapshot(state.epoch, state.entries + entry, used))
        entry
    }

    fun update(scope: String, id: String, expectedVersion: Long, text: String, expectedEpoch: Long): MemoryEntry = synchronized(lock) {
        requireScope(scope)
        val state = load()
        checkEpoch(state, expectedEpoch)
        val index = state.entries.indexOfFirst { it.id == id && it.scope == scope }
        check(index >= 0) { "Memória não encontrada neste projeto." }
        val previous = state.entries[index]
        check(previous.version == expectedVersion && previous.version < Long.MAX_VALUE) { "Memória alterada; leia a versão atual." }
        val points = validateText(text)
        if (previous.text == text) return@synchronized previous
        check(state.entries.none { it.id != id && it.scope == scope && it.text == text }) { "Já existe uma memória igual neste projeto." }
        val used = requireMemoryQuota(state.used, memoryCodePoints(previous.text), points)
        val entry = previous.copy(text = text, version = previous.version + 1)
        val entries = state.entries.toMutableList().apply { set(index, entry) }
        commit(MemorySnapshot(state.epoch, entries, used))
        entry
    }

    fun delete(id: String, expectedVersion: Long): Boolean = synchronized(lock) {
        val state = load()
        val entry = state.entries.firstOrNull { it.id == id && it.version == expectedVersion }
            ?: return@synchronized false
        commit(MemorySnapshot(nextEpoch(state), state.entries.filterNot { it.id == id }, state.used - memoryCodePoints(entry.text)))
        true
    }

    fun clear(): Unit = synchronized(lock) {
        val state = runCatching { load() }.getOrNull()
        // An explicit erase can also recover a damaged file without accepting a stale writer.
        val epoch = state?.let(::nextEpoch) ?: ((UUID.randomUUID().leastSignificantBits ushr 2) + 1)
        commit(MemorySnapshot(epoch, emptyList(), 0))
    }

    private fun checkEpoch(state: MemorySnapshot, expected: Long) {
        check(state.epoch == expected) { "A memória foi apagada durante esta tarefa. Use uma nova mensagem antes de salvar." }
    }

    private fun nextEpoch(state: MemorySnapshot): Long {
        check(state.epoch < Long.MAX_VALUE) { "Não foi possível avançar a versão da memória." }
        return state.epoch + 1
    }

    private fun requireScope(scope: String) {
        require(scope.isNotBlank() && scope.length <= 256 && scope.none { Character.isISOControl(it.code) }) {
            "Projeto inválido para a memória."
        }
        memoryCodePoints(scope)
    }

    private fun validateText(text: String): Int {
        require(text.length <= MAX_PROJECT_MEMORY_CODE_POINTS * 2 && text.isNotBlank()) { "Memória vazia ou longa demais." }
        val points = memoryCodePoints(text)
        requireMemoryQuota(0, 0, points)
        require(!memoryContainsSensitiveContent(text, isSensitive)) {
            "Não salve credenciais nem dados pessoais na memória, ou tente quando o Cofre estiver acessível."
        }
        return points
    }

    private fun load(): MemorySnapshot {
        if (!file.exists()) return MemorySnapshot(0L, emptyList(), 0)
        try {
            check(file.isFile && file.length() in 1L..MAX_STORAGE_BYTES)
            val data = Json.parseToJsonElement(file.readText()).jsonObject
            check(data.getValue("format").jsonPrimitive.int == 1)
            val epoch = data.getValue("epoch").jsonPrimitive.long.also { check(it >= 0) }
            val ids = hashSetOf<String>()
            var used = 0
            val entries = data.getValue("entries").jsonArray.map { raw ->
                val note = raw.jsonObject
                val id = note.getValue("id").jsonPrimitive.content
                check(UUID.fromString(id).toString() == id && ids.add(id))
                val scope = note.getValue("scope").jsonPrimitive.content.also(::requireScope)
                val text = note.getValue("text").jsonPrimitive.let { check(it.isString); it.content }
                check(text.isNotBlank())
                used = requireMemoryQuota(used, 0, memoryCodePoints(text))
                val version = note.getValue("version").jsonPrimitive.long.also { check(it > 0) }
                MemoryEntry(id, scope, text, version)
            }
            return MemorySnapshot(epoch, entries, used)
        } catch (_: Exception) {
            error("Não foi possível ler a memória local. Nenhuma anotação foi alterada.")
        }
    }

    private fun commit(state: MemorySnapshot) {
        val parent = file.parentFile ?: error("Não foi possível abrir a pasta da memória.")
        check(parent.isDirectory || parent.mkdirs() || parent.isDirectory) { "Não foi possível abrir a pasta da memória." }
        val data = buildJsonObject {
            put("format", 1)
            put("epoch", state.epoch)
            put("entries", buildJsonArray {
                for (entry in state.entries) add(buildJsonObject {
                    put("id", entry.id); put("scope", entry.scope); put("text", entry.text); put("version", entry.version)
                })
            })
        }
        val temporary = try { File.createTempFile(temporaryPrefix, ".tmp", parent) } catch (_: Exception) {
            error("Não foi possível salvar a memória local.")
        }
        try {
            FileOutputStream(temporary).use { output ->
                output.write(data.toString().toByteArray(Charsets.UTF_8))
                output.fd.sync()
            }
            // Same-directory rename on Android/Linux is atomic; never remove the original first.
            check(temporary.renameTo(file))
        } catch (_: Exception) {
            error("Não foi possível salvar a memória local.")
        } finally {
            temporary.delete()
        }
    }

    private companion object {
        val locks = Array(32) { Any() }
        const val MAX_STORAGE_BYTES = 48L * 1024 * 1024
        val searchWord = Regex("""[\p{L}\p{N}][\p{L}\p{N}_-]+""")
        val commonWords = setOf("um", "uma", "os", "as", "de", "do", "da", "em", "na", "no", "por", "para", "que", "com", "the", "and", "for", "with")
    }
}
