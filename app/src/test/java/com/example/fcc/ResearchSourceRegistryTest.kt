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
        assertTrue(ids.drop(3).all { it == null })
        val sources = registry.snapshot()
        assertEquals(2, sources.size)
        assertEquals("https://example.org/articles/story?utm_source=feed", sources.first().url)
        val resumed = ResearchSourceRegistry(sources)
        val rediscovered = resumed.annotate("web_search", obj("{}"),
            result("""[{"url":"https://example.org/articles/story","title":"First story"}]"""))
        assertEquals(ids[0], ids(rediscovered).single())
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
