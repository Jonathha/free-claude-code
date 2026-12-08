package com.example.fcc.agent

import okhttp3.Response
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import java.io.ByteArrayInputStream

private const val HTML_READ_BYTES = 1024 * 1024
private const val HTML_TEXT_LIMIT = 24_000

internal data class PublicHtmlText(
    val text: String,
    val title: String?,
    val description: String?,
    val publishedAt: String?,
    val canonicalUrl: String?,
    val truncated: Boolean,
    val siteName: String? = null,
)

internal fun isHtmlResponse(contentType: String?): Boolean =
    contentType?.substringBefore(';')?.trim()?.lowercase() in setOf("text/html", "application/xhtml+xml")

internal fun readPublicHtml(response: Response): PublicHtmlText {
    val bytes = response.peekBody(HTML_READ_BYTES + 1L).bytes()
    val limited = bytes.size > HTML_READ_BYTES
    val doc = ByteArrayInputStream(bytes, 0, minOf(bytes.size, HTML_READ_BYTES)).use {
        Jsoup.parse(it, response.body?.contentType()?.charset()?.name(), response.request.url.toString())
    }
    return extractPublicHtml(doc, limited)
}

internal fun extractPublicHtml(doc: Document, inputTruncated: Boolean = false): PublicHtmlText {
    fun meta(selector: String, attribute: String = "content"): String? =
        doc.selectFirst(selector)?.attr(attribute)?.trim()?.takeIf { it.isNotBlank() }
    val title = (meta("meta[property=og:title]") ?: doc.title().takeIf { it.isNotBlank() })?.take(300)
    val description = (meta("meta[property=og:description]") ?: meta("meta[name=description]"))?.take(1000)
    val published = (meta("meta[property=article:published_time]") ?:
        meta("meta[itemprop=datePublished]") ?: meta("time[itemprop=datePublished][datetime]", "datetime") ?:
        articleJsonLdPublishedAt(doc))?.take(160)
    val canonical = doc.selectFirst("link[rel=canonical]")?.absUrl("href")
        ?.toHttpUrlOrNull()?.toString()
    val siteName = meta("meta[property=og:site_name]")?.take(120)
    doc.select("script, style, noscript, template, svg, nav, footer, aside, iframe, form, [hidden], [aria-hidden=true], [role=navigation]").remove()
    val preferred = listOf("[itemprop=articleBody]", "article", "main, [role=main]")
        .firstNotNullOfOrNull { selector ->
            doc.select(selector).maxByOrNull { it.text().length }?.text()?.takeIf { it.length >= 80 }
        }
    val useful = preferred ?: doc.body().text()
    val end = minOf(useful.length, HTML_TEXT_LIMIT)
    val safeEnd = if (end < useful.length && end > 0 && useful[end - 1].isHighSurrogate() && useful[end].isLowSurrogate()) end - 1 else end
    return PublicHtmlText(useful.substring(0, safeEnd), title, description, published, canonical,
        inputTruncated || useful.length > safeEnd, siteName)
}
