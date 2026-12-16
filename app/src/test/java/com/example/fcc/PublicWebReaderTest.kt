package com.example.fcc

import com.example.fcc.agent.*
import kotlinx.serialization.json.*
import org.jsoup.Jsoup
import org.junit.Assert.*
import org.junit.Test

class PublicWebReaderTest {
    @Test fun removesPageChromeAndPreservesArticleMetadata() {
        val html = """
            <html><head><title>Notícia</title><meta property="article:published_time" content="2026-12-07T10:00:00-03:00">
            <link rel="canonical" href="/noticia"><script>ignoreSecretCode()</script></head><body>
            <nav>MENU</nav><article><h1>Manchete</h1><p>${"Conteúdo real da matéria. ".repeat(12)}</p>
            <script>NOISE</script></article><footer>RODAPÉ</footer></body></html>
        """.trimIndent()
        val result = extractPublicHtml(Jsoup.parse(html, "https://example.org/"))
        assertTrue(result.text.contains("Conteúdo real"))
        for (noise in listOf("MENU", "NOISE", "RODAPÉ", "ignoreSecretCode")) assertFalse(result.text.contains(noise))
        assertEquals("Notícia", result.title)
        assertEquals("2026-12-07T10:00:00-03:00", result.publishedAt)
        assertEquals("https://example.org/noticia", result.canonicalUrl)
        assertFalse(result.truncated)
    }

    @Test fun readsOnlyExplicitPublicationDateAndBoundsOutput() {
        val doc = Jsoup.parse("""<script type="application/ld+json">{"@type":"NewsArticle","datePublished":"2026-12-07","dateModified":"2026-12-08"}</script>
            <article>${"a".repeat(25_000)}</article>""")
        val result = extractPublicHtml(doc)
        assertEquals("2026-12-07", result.publishedAt)
        assertEquals(24_000, result.text.length)
        assertTrue(result.truncated)
        assertNull(extractPublicHtml(Jsoup.parse("<p>Sem data</p>")).publishedAt)
        assertTrue(isHtmlResponse("text/html; charset=UTF-8"))
        assertFalse(isHtmlResponse("application/json"))
    }

    @Test fun alternateSearchParsesOnlyActualResultLinks() {
        val html = """<div class="result"><a class="result__a" href="//duckduckgo.com/l/?uddg=https%3A%2F%2Fexample.org%2Fdocs">Documentação</a>
            <a class="result__snippet">Trecho real da documentação</a></div>
            <div class="result"><a class="result__a" href="javascript:bad()">Inválido</a></div>"""
        val result = parseAlternateWebSearch(Jsoup.parse(html, "https://html.duckduckgo.com/html/")).single().jsonObject
        assertEquals("https://example.org/docs", result.getValue("url").jsonPrimitive.content)
        assertEquals("Trecho real da documentação", result.getValue("description").jsonPrimitive.content)
        assertTrue(parseAlternateWebSearch(Jsoup.parse("<form>Verificação</form>")).isEmpty())
    }

    @Test fun filtersNewsByActualTimestampAndKeepsDirectLinks() {
        val now = requireNotNull(parseNewsPublishedAt("Mon, 07 Dec 2026 15:00:00 GMT"))
        fun item(title: String, url: String, date: String?, aggregator: Boolean = false) = buildJsonObject {
            put("title", title); put("url", url); put("source", "Jornal")
            date?.let { put("published_at", it) }
            if (aggregator) put("link_kind", "aggregator")
        }
        val direct = item("Tecnologia", "https://example.org/a", "Mon, 07 Dec 2026 11:00:00 -0300")
        val indirect = item("Tecnologia - Jornal", "https://news.google.com/rss/articles/a", "Mon, 07 Dec 2026 14:00:00 GMT", true)
        val old = item("Tecnologia antiga", "https://example.org/b", "Sat, 05 Dec 2026 12:00:00 GMT")
        val future = item("Tecnologia futura", "https://example.org/c", "Tue, 08 Dec 2026 12:00:00 GMT")
        val unknown = item("Tecnologia sem data", "https://example.org/d", null)
        val filtered = recentNewsItems(listOf(direct, indirect, old, future, unknown), now, 1, "tecnologia")
        assertEquals(listOf(direct, indirect), filtered)
        assertEquals(listOf(direct), selectNewsItems(filtered))
        assertTrue(recentNewsItems(filtered, now, 1, "esporte").isEmpty())
        assertEquals("IA when:7d", newsSearchUrl("IA", 7).queryParameter("q"))
        assertEquals("/rss/headlines/section/topic/WORLD", newsSearchUrl("", 1).encodedPath)
    }

    @Test fun newsSelectionSurfacesMoreThanOnePublisherBeforeRepeatingTheFirst() {
        val newer = "Mon, 07 Dec 2026 14:54:00 GMT"
        val older = "Mon, 07 Dec 2026 14:00:00 GMT"
        fun item(title: String, url: String, date: String, source: String, origin: String? = null) =
            buildJsonObject {
                put("title", title)
                put("url", url)
                put("published_at", date)
                put("source", source)
                if (origin != null) {
                    put("link_kind", "aggregator")
                    put("source_url", origin)
                }
            }
        val direct = List(6) { item("Notícia A$it", "https://www.jornal-a.example/$it", newer, "Jornal A") }
        val indirectSame = item("Outra notícia A", "https://news.google.com/rss/articles/a", newer, "Jornal A",
            "https://jornal-a.example/")
        val other = item("Notícia B", "https://news.google.com/rss/articles/b", older, "Jornal B",
            "https://jornal-b.example/")
        val extra = item("Notícia C", "https://news.google.com/rss/articles/c", older, "Jornal C",
            "https://jornal-c.example/")
        val selected = selectNewsItems(direct + listOf(indirectSame, other, extra), limit = 3)
        assertEquals(listOf(direct.first(), other, extra), selected)
        val otherB = item("Segunda notícia B", "https://news.google.com/rss/articles/b2", older,
            "Jornal B", "https://jornal-b.example/")
        val balanced = selectNewsItems(direct + listOf(indirectSame, other, otherB, extra), limit = 5)
        assertEquals(listOf(direct[0], direct[1], other, extra, otherB), balanced)
    }

    @Test fun narrowNewsSearchStillFillsTheLimitFromOnePublisher() {
        val only = List(5) { index -> buildJsonObject {
            put("title", "Notícia $index")
            put("url", "https://jornal.example/$index")
            put("published_at", "Mon, 07 Dec 2026 14:00:00 GMT")
        } }
        assertEquals(only.take(4), selectNewsItems(only, limit = 4))
        assertTrue(selectNewsItems(only, limit = 0).isEmpty())
    }
}
