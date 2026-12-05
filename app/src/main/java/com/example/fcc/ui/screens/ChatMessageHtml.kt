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

private const val COPY_ICON = """<rect x="8" y="8" width="12" height="13" rx="2"/><path d="M16 8V5a2 2 0 0 0-2-2H5a2 2 0 0 0-2 2v9a2 2 0 0 0 2 2h3"/>"""
private const val SELECT_ICON = """<path d="M7 4h12v15H7M4 2h5M6.5 2v20M4 22h5M11 8h5m-5 5h5"/>"""
private const val EDIT_ICON = """<path d="m14 5 5 5M4 20l5-1L21 7a2 2 0 0 0 0-3l-1-1a2 2 0 0 0-3 0L5 15z"/>"""
private const val CLOSE_ICON = """<path d="m5 5 14 14M19 5 5 19"/>"""

private fun svg(body: String) = """<svg viewBox="0 0 24 24" aria-hidden="true">$body</svg>"""

internal fun chatMenuHtml(
    panel: Color, foreground: Color, pressed: Color, line: Color,
    hasText: Boolean, canEdit: Boolean,
): String {
    val copy = if (hasText) """<a href="fcc-chat://action/copy">${svg(COPY_ICON)}Copiar mensagem</a>""" else ""
    val select = if (hasText) """<a href="fcc-chat://action/select">${svg(SELECT_ICON)}Selecionar texto</a>""" else ""
    val edit = if (canEdit) """<a href="fcc-chat://action/edit">${svg(EDIT_ICON)}Editar</a>""" else ""
    return """
    <!doctype html><html lang="pt-BR"><head><meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <meta http-equiv="Content-Security-Policy" content="default-src 'none'; style-src 'unsafe-inline'">
    <style>
    *{box-sizing:border-box} html,body{margin:0;width:100%;height:100%;overflow:hidden}
    body{font:15px Roboto,Arial,sans-serif;color:${foreground.chatCss()}}
    nav{height:100%;padding:5px;border:1px solid ${line.chatCss()};border-radius:23px;
    background:${panel.chatCss()};animation:open .16s cubic-bezier(.2,.75,.25,1) both}
    a{display:flex;align-items:center;gap:12px;height:48px;padding:0 11px;border-radius:14px;
    text-decoration:none;color:inherit;white-space:nowrap;-webkit-tap-highlight-color:transparent}
    a:active,a:focus-visible{background:${pressed.chatCss()};outline:none}
    svg{width:21px;height:21px;flex:none;fill:none;stroke:currentColor;stroke-width:1.65;
    stroke-linecap:round;stroke-linejoin:round}
    @keyframes open{from{opacity:0;transform:translateY(4px) scale(.96)}to{opacity:1;transform:none}}
    @media(prefers-reduced-motion:reduce){nav{animation:none}}
    </style></head><body><nav aria-label="Opções da mensagem">
    $copy$select$edit
    </nav></body></html>
    """.trimIndent()
}

internal fun chatSelectionHtml(text: String, background: Color, foreground: Color): String =
    """
    <!doctype html><html lang="pt-BR"><head><meta charset="utf-8">
    <meta name="viewport" content="width=device-width, initial-scale=1">
    <meta http-equiv="Content-Security-Policy" content="default-src 'none'; style-src 'unsafe-inline'">
    <style>
    *{box-sizing:border-box}body{margin:0;background:${background.chatCss()};color:${foreground.chatCss()};
    font:17px/1.55 Roboto,Arial,sans-serif}
    header{position:sticky;top:0;display:flex;align-items:center;justify-content:center;height:64px;
    font-size:18px;font-weight:600;background:${background.chatCss()};z-index:1;user-select:none}
    a{position:absolute;left:12px;width:44px;height:44px;display:grid;place-items:center;color:inherit}
    svg{width:23px;height:23px;fill:none;stroke:currentColor;stroke-width:1.65;stroke-linecap:round}
    main{padding:8px 18px 28px;white-space:pre-wrap;overflow-wrap:anywhere;user-select:text;-webkit-user-select:text}
    </style></head><body><header><a href="fcc-chat://action/close" aria-label="Fechar">${svg(CLOSE_ICON)}</a>Selecionar texto</header>
    <main>${TextUtils.htmlEncode(text)}</main></body></html>
    """.trimIndent()
