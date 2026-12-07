package com.example.fcc.agent

import okhttp3.HttpUrl
import okhttp3.Request

internal const val PUBLIC_READER_USER_AGENT = "Mozilla/5.0 (Linux; Android) FreeClaudeCode/1.0 (Public Web Reader)"
internal fun publicRssRequest(url: HttpUrl): Request =
    Request.Builder().url(url)
        .header("User-Agent", PUBLIC_READER_USER_AGENT)
        .header("Accept", "application/rss+xml, application/xml, text/xml")
        .build()

internal fun isNewsAggregatorLink(url: HttpUrl): Boolean = url.host == "news.google.com"
