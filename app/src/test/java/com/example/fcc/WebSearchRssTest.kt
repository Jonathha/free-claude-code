package com.example.fcc

import com.example.fcc.agent.parseWebSearchRss
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WebSearchRssTest {
    @Test
    fun returnsCleanExcerptAndPreservesProvidedMetadata() {
        val result = parse("""
            <item>
                <title>Notícia</title>
                <link>https://example.com/noticias/fato</link>
                <description><![CDATA[<p>Um <strong>fato</strong> confirmado.</p>]]></description>
                <pubDate>Sat, 05 Dec 2026 18:35:00 -0300</pubDate>
                <source url="https://example.com">Redação</source>
            </item>
        """)
        assertEquals("https://example.com/noticias/fato", result.getValue("url").jsonPrimitive.content)
        assertEquals("Notícia", result.getValue("title").jsonPrimitive.content)
        assertEquals("Um fato confirmado.", result.getValue("description").jsonPrimitive.content)
        assertEquals("Sat, 05 Dec 2026 18:35:00 -0300", result.getValue("published_at").jsonPrimitive.content)
        assertEquals("Redação", result.getValue("source").jsonPrimitive.content)
    }

    @Test
    fun doesNotInventDateOrSourceWhenMissing() {
        val result = parse("""
            <item><title>Documentação</title><link>https://example.com/docs</link>
                <description>Texto simples</description></item>
        """)
        assertEquals("Texto simples", result.getValue("description").jsonPrimitive.content)
        assertFalse(result.containsKey("published_at"))
        assertFalse(result.containsKey("source"))
    }

    private fun parse(item: String) =
        parseWebSearchRss("<rss><channel>$item</channel></rss>".byteInputStream()).single().jsonObject
}
