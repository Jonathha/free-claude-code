package com.example.fcc.ui.components

internal val HEADING_REGEX = Regex("""^(#{1,3})\s+(.+)$""")
internal val BULLET_REGEX = Regex("""^[-*+]\s+(.+)$""")
internal val NUMBERED_REGEX = Regex("""^(\d+)\.\s+(.+)$""")
internal val TITLE_ATTR_REGEX =
    Regex("""(?:title|filename|name)\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE)
