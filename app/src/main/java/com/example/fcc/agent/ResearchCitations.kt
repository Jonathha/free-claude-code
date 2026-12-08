package com.example.fcc.agent

import kotlinx.serialization.Serializable

/**
 * Offset in the rendered, marker-free Markdown. Sources are response-local and are saved separately.
 */
@Serializable
data class ResearchCitation(val offset: Int, val sourceIds: List<String>)

internal const val RESEARCH_CITATION_INSTRUCTION =
    "Em pesquisa, cite junto ao fato usando só os source_id devolvidos pelas ferramentas nesta resposta: " +
        "logo após a pontuação da frase ou parágrafo, escreva `〔FCC:ID〕`; se várias fontes sustentam " +
        "o mesmo fato, agrupe em `〔FCC:ID1,ID2〕`. Substitua ID pelos valores reais. " +
        "Não invente IDs, não reutilize IDs de respostas antigas, não mostre a URL da citação e não faça lista final de fontes. " +
        "Sem um identificador válido para uma afirmação, não simule uma citação."

private const val CITE_OPEN = "〔FCC:"
private const val CITE_CLOSE = '〕'
private val SOURCE_ID = Regex("S[0-9a-f]{12,72}")
private const val MAX_GROUP_PAYLOAD = 640

internal data class ParsedResearchCitations(
    val text: String,
    val citations: List<ResearchCitation>,
    private val removed: List<IntRange>,
) {
    fun cleanOffset(rawOffset: Int): Int {
        var offset = rawOffset
        for (range in removed) {
            if (range.first >= rawOffset) break
            offset -= minOf(rawOffset, range.last + 1) - range.first
        }
        return offset.coerceIn(0, text.length)
    }
}

/** Partial tokens are hidden on every snapshot. Invalid and unknown IDs are never displayed. */
internal fun parseResearchCitations(raw: String, knownIds: Set<String> = emptySet()): ParsedResearchCitations {
    if ('〔' !in raw) return ParsedResearchCitations(raw, emptyList(), emptyList())
    val out = StringBuilder(raw.length)
    val marks = linkedMapOf<Int, LinkedHashSet<String>>()
    val removed = mutableListOf<IntRange>()
    var at = 0
    while (at < raw.length) {
        val next = raw.indexOf('〔', at)
        if (next < 0) {
            out.append(raw, at, raw.length)
            break
        }
        out.append(raw, at, next)
        val available = raw.length - next
        val probe = minOf(available, CITE_OPEN.length)
        if (!raw.regionMatches(next, CITE_OPEN, 0, probe, ignoreCase = true)) {
            out.append(raw[next])
            at = next + 1
            continue
        }
        if (available < CITE_OPEN.length) {
            removed += next until raw.length
            break
        }
        val start = next + CITE_OPEN.length
        var end = start
        while (end < raw.length && raw[end] != CITE_CLOSE && raw[end] != '\n' && raw[end] != '\r') end++
        val closed = end < raw.length && raw[end] == CITE_CLOSE
        if (closed && end - start <= MAX_GROUP_PAYLOAD && knownIds.isNotEmpty()) {
            val ids = raw.substring(start, end).split(',').map(String::trim)
                .filter { it in knownIds && SOURCE_ID.matches(it) }
            if (ids.isNotEmpty()) marks.getOrPut(out.length) { linkedSetOf() }.addAll(ids)
        }
        at = end + if (closed) 1 else 0
        removed += next until at
    }
    return ParsedResearchCitations(out.toString(), marks.map { (offset, ids) ->
        ResearchCitation(offset, ids.take(8))
    }, removed)
}

/** Re-attaches only app-generated markers to an internal Markdown render fragment. Never persisted or copied. */
internal fun markdownWithResearchCitations(
    text: String, citations: List<ResearchCitation>, start: Int = 0, end: Int = text.length,
): String {
    if (citations.isEmpty()) return text.substring(start, end)
    return buildString {
        var cursor = start
        for (citation in citations) {
            if (citation.offset <= start || citation.offset > end || citation.offset < cursor) continue
            val ids = citation.sourceIds.filter(SOURCE_ID::matches).take(8)
            if (ids.isEmpty()) continue
            append(text, cursor, citation.offset)
            append(CITE_OPEN).append(ids.joinToString(",")).append(CITE_CLOSE)
            cursor = citation.offset
        }
        append(text, cursor, end)
    }
}
