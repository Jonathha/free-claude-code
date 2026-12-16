package com.example.fcc.ui.screens

import android.text.TextUtils
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb

internal fun Color.chatCss(): String {
    val argb = toArgb()
    val alpha = (argb ushr 24) and 255
    val red = (argb ushr 16) and 255
    val green = (argb ushr 8) and 255
    val blue = argb and 255
    return if (alpha == 255) "#" + (argb and 0xffffff).toString(16).padStart(6, '0')
    else "rgba($red,$green,$blue,${alpha / 255f})"
}

private const val CLOSE_ICON = """<path d="m5 5 14 14M19 5 5 19"/>"""

private fun svg(body: String) = """<svg viewBox="0 0 24 24" aria-hidden="true">$body</svg>"""

internal fun textFromFirstContentLine(text: String): String {
    val firstContent = text.indexOfFirst { !it.isWhitespace() }
    if (firstContent < 0) return ""
    var start = firstContent
    while (start > 0 && text[start - 1] != '\n' && text[start - 1] != '\r') start--
    return text.substring(start)
}

internal fun chatSelectionHtml(text: String, background: Color, foreground: Color): String =
    """
    <!doctype html><html lang="pt-BR"><head><meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <meta http-equiv="Content-Security-Policy" content="default-src 'none'; style-src 'unsafe-inline'">
    <style>
    *{box-sizing:border-box}html,body{height:100%;margin:0;overflow:hidden}
    body{display:flex;flex-direction:column;background:${background.chatCss()};color:${foreground.chatCss()};
    font:17px/1.55 Roboto,Arial,sans-serif}
    header{position:relative;flex:0 0 64px;display:flex;align-items:center;justify-content:center;
    font-size:18px;font-weight:600;background:${background.chatCss()};z-index:1;user-select:none}
    a{position:absolute;left:12px;width:44px;height:44px;display:grid;place-items:center;color:inherit}
    svg{width:23px;height:23px;fill:none;stroke:currentColor;stroke-width:1.65;stroke-linecap:round}
    main{flex:1;min-height:0;overflow-y:auto;padding:8px 18px 28px;white-space:pre-wrap;overflow-wrap:anywhere;user-select:text;-webkit-user-select:text}
    </style></head><body><header><a href="fcc-chat://action/close" aria-label="Fechar">${svg(CLOSE_ICON)}</a>Selecionar texto</header>
    <main>${TextUtils.htmlEncode(textFromFirstContentLine(text))}</main></body></html>
    """.trimIndent()
