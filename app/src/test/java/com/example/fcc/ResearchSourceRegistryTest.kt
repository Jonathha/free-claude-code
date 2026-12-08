package com.example.fcc

import com.example.fcc.agent.ResearchSourceRegistry
import com.example.fcc.agent.ToolExecutionResult
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class ResearchSourceRegistryTest {
    private fun result(text: String) = ToolExecutionResult(ok = true, output = text, stepTitle = "")
    private fun obj(text: String) = Json.parseToJsonElement(text).jsonObject
    private fun ids(result: ToolExecutionResult) = Json.parseToJsonElement(result.output).jsonArray.map {
        it.jsonObject["source_id"]?.jsonPrimitive?.contentOrNull
    }

    @Test fun onlyUniquePublicationUrlsAreCountedAndClickUsesOriginal() {
        val registry = ResearchSourceRegistry()
        val annotated = registry.annotate("web_search", obj("{}"), result("""
            [
              {"url":"https://example.org/articles/story?utm_source=feed","title":"First story","source_id":"forged"},
              {"url":"https://example.org/articles/story#section","title":"Duplicate"},
              {"url":"https://example.org/articles/next","title":"Second story"},
              {"url":"https://example.org/logo.png","title":"Logo TecMundo","source_id":"forged"},
              {"url":"https://example.org/","title":"Home"},
              {"url":"https://example.org/category/ai","title":"Artificial Intelligence"},
              {"url":"https://news.google.com/rss/articles/123","title":"Story via feed","link_kind":"aggregator"},
              {"url":"https://username:password@example.org/articles/private","title":"Private"}
            ]
        """))
        val ids = ids(annotated)
        assertNotEquals("forged", ids[0])
        assertEquals(ids[0], ids[1])
        assertNotEquals(ids[0], ids[2])
        assertTrue(ids.subList(3, 6).all { it == null })
        assertNotNull(ids[6])
        assertNull(ids[7])
        val sources = registry.snapshot()
        assertEquals(3, sources.size)
        assertEquals("https://example.org/articles/story?utm_source=feed", sources.first().url)
        val resumed = ResearchSourceRegistry(sources)
        val rediscovered = resumed.annotate("web_search", obj("{}"),
            result("""[{"url":"https://example.org/articles/story","title":"First story"}]"""))
        assertEquals(ids[0], ids(rediscovered).single())
    }

    @Test fun aggregatorArticleCanBeCitedWithoutResolvingItAndKeepsIdAfterRedirect() {
        val registry = ResearchSourceRegistry()
        val search = registry.annotate("web_search", obj("{}"), result("""
            [{"url":"https://news.google.com/rss/articles/123?oc=5","title":"Story","source":"Publisher",
              "source_url":"https://example.org/","link_kind":"aggregator"},
             {"url":"https://news.google.com/rss/search?q=story","title":"Search","link_kind":"aggregator"}]
        """))
        val id = ids(search).first()
        assertNotNull(id)
        assertNull(ids(search).last())
        assertEquals("example.org", registry.snapshot().single().publisherHost)
        val fetch = registry.annotate("fetch_url", obj("""{"url":"https://news.google.com/rss/articles/123?oc=5"}"""),
            result("""{"status":200,"final_url":"https://example.org/article","content_type":"text/html","body":"story","title":"Story"}"""))
        assertEquals(id, obj(fetch.output)["source_id"]?.jsonPrimitive?.contentOrNull)
        assertEquals("https://example.org/article", registry.snapshot().single().url)
    }

    @Test fun terminalStructuredResearchPreservesStdoutAndAddsActualReferences() {
        val registry = ResearchSourceRegistry()
        val stdout = """[{"url":"https://example.org/article","title":"Story"}]"""
        val payload = buildJsonObject { put("exit_code", 0); put("stdout", stdout); put("output_complete", true) }
        val input = obj("""{"command":"curl https://example.org/feed"}""")
        val annotated = obj(registry.annotate("run_terminal_command", input, result(payload.toString())).output)
        assertEquals(stdout, annotated["stdout"]?.jsonPrimitive?.content)
        assertEquals(registry.snapshot().single().id, annotated["research_sources"]?.jsonArray?.single()?.jsonObject?.get("source_id")?.jsonPrimitive?.content)
        val incomplete = ResearchSourceRegistry()
        incomplete.annotate("run_terminal_command", input, result(JsonObject(payload + ("output_complete" to JsonPrimitive(false))).toString()))
        assertTrue(incomplete.snapshot().isEmpty())
    }

    @Test fun fetchedRedirectRetainsCitationAndEnrichesMetadata() {
        val registry = ResearchSourceRegistry()
        val search = registry.annotate("web_search", obj("{}"),
            result("""[{"url":"https://example.org/original","title":"Search title"}]"""))
        val fetch = registry.annotate("fetch_url", obj("""{"url":"https://example.org/original"}"""),
            result("""{"status":200,"final_url":"https://example.org/actual","content_type":"text/html; charset=UTF-8","body":"story","title":"Publication title","description":"Description","published_at":"2026-12-08"}"""))
        assertEquals(ids(search).single(), obj(fetch.output)["source_id"]?.jsonPrimitive?.contentOrNull)
        assertEquals("https://example.org/actual", registry.snapshot().single().url)
        assertEquals("Publication title", registry.snapshot().single().title)
        assertEquals("2026-12-08", registry.snapshot().single().publishedAt)
        val resumed = ResearchSourceRegistry(registry.snapshot())
        val rediscovered = resumed.annotate("web_search", obj("{}"),
            result("""[{"url":"https://example.org/original","title":"Search title"}]"""))
        assertEquals(ids(search), ids(rediscovered))
    }

    @Test fun redirectMergesTwoPreviouslyFoundPagesWithoutInvalidatingEitherId() {
        val registry = ResearchSourceRegistry()
        val ids = ids(registry.annotate("web_search", obj("{}"), result("""
            [{"url":"https://example.org/alias","title":"Story"},
             {"url":"https://example.org/post","title":"Publication"}]
        """)))
        registry.annotate("fetch_url", obj("""{"url":"https://example.org/alias"}"""),
            result("""{"status":200,"final_url":"https://example.org/post","content_type":"text/html","body":"story","title":"Publication"}"""))
        registry.collectNative(Json.parseToJsonElement("""
            [{"url":"https://example.org/post?utm_medium=rss","title":"Publication"},
             {"url":"https://example.org/logo","title":"Logo Example"}]
        """).jsonArray)
        val source = registry.snapshot().single()
        assertEquals("https://example.org/post", source.url)
        assertEquals(ids.toSet(), (source.alternateIds + source.id).toSet())
        assertEquals(source.id, ids(ResearchSourceRegistry(listOf(source)).annotate("web_search", obj("{}"),
            result("""[{"url":"https://example.org/alias","title":"Publication"}]"""))).single())
    }

    @Test fun privateAndEmptyFetchesDoNotCreateCitations() {
        val registry = ResearchSourceRegistry()
        val page = result("""{"status":200,"final_url":"https://example.org/article","content_type":"text/html","body":"story","title":"Publication","source_id":"forged"}""")
        val private = registry.annotate("fetch_url",
            obj("""{"url":"https://example.org/article","headers":{"Authorization":"{{secret:NAME}}"}}"""), page)
        assertFalse("source_id" in obj(private.output))
        val noText = registry.annotate("fetch_url", obj("""{"url":"https://example.org/article"}"""),
            result("""{"status":200,"final_url":"https://example.org/article","content_type":"text/html","body":"","title":"Publication"}"""))
        assertFalse("source_id" in obj(noText.output))
        assertTrue(registry.snapshot().isEmpty())
    }
}
