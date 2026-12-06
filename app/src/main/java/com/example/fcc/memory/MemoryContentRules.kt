package com.example.fcc.memory

internal const val MAX_PROJECT_MEMORY_CODE_POINTS = 50_000

internal fun memoryCodePoints(text: String): Int {
    var index = 0
    var count = 0
    while (index < text.length) {
        val char = text[index++]
        if (char.isHighSurrogate()) {
            require(index < text.length && text[index].isLowSurrogate()) { "Texto Unicode inválido." }
            index++
        } else {
            require(!char.isLowSurrogate()) { "Texto Unicode inválido." }
        }
        count++
    }
    return count
}

internal fun requireMemoryQuota(used: Int, removed: Int, added: Int): Int {
    val total = used.toLong() - removed + added
    require(total in 0L..MAX_PROJECT_MEMORY_CODE_POINTS.toLong()) {
        "Limite de 50.000 caracteres da memória atingido."
    }
    return total.toInt()
}

private val sensitiveMemoryPatterns = listOf(
    Regex("""(?i)\b[A-Z0-9._%+\-]{1,64}@[A-Z0-9.\-]{1,253}\.[A-Z]{2,63}\b"""),
    Regex("""(?<!\d)\d{3}\.\d{3}\.\d{3}-\d{2}(?!\d)|(?<!\d)\d{2}\.\d{3}\.\d{3}/\d{4}-\d{2}(?!\d)"""),
    Regex("""(?<!\d)(?:\+(?:\d{1,3}[ .-]?)?(?:\(?\d{2,3}\)?[ .-]?)?\d{4,5}[- .]?\d{4}|(?:\(\d{2,3}\)[ .-]?|\d{2,3}[ .-])?\d{4,5}[- .]\d{4})(?!\d)"""),
    Regex("""(?i)\b(?:cpf|cnpj|ssn|passaporte|passport|data de nascimento|date of birth)\b["']?\s*[:=]\s*["']?[A-Z0-9]"""),
    Regex("""(?i)\b(?:api[ _-]?key|access[ _-]?token|refresh[ _-]?token|token|senha|password|secret|authorization|cookie)["']?\s*[:=]\s*["']?[^\s"']+"""),
    Regex("""(?i)\b(?:bearer\s+[^\s"']{8,}|https?://[^/\s@]+@)|\{\{secret:"""),
    Regex("""\b(?:(?:gh[opsu]_|github_pat_|glpat-|hf_|sk-|sk_live_|sk_test_|rk_live_|xox[baprs]-|AIza|ya29\.)[A-Za-z0-9_\-.]{12,}|(?:AKIA|ASIA)[A-Z0-9]{16})\b"""),
    Regex("""\beyJ[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\.[A-Za-z0-9_-]+\b|-----BEGIN [A-Z0-9 ]*(?:PRIVATE KEY|CERTIFICATE)-----"""),
)

internal fun memoryContainsSensitiveContent(text: String, isSensitive: (String) -> Boolean): Boolean =
    sensitiveMemoryPatterns.any { it.containsMatchIn(text) } || runCatching { isSensitive(text) }.getOrDefault(true)
