package com.example.fcc

import androidx.compose.ui.graphics.Color
import com.example.fcc.ui.screens.chatSelectionHtml
import com.example.fcc.ui.screens.textFromFirstContentLine
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ChatSelectionHtmlTest {
    @Test fun escapesMarkupAndPreservesUnicodeAndLines() {
        val text = "Olá 😀 & <script>alert(1)</script>\nsegunda linha\n  indentado"
        val html = chatSelectionHtml(text, Color.Black, Color.White)
        assertTrue(html.contains("Olá 😀 &amp; &lt;script&gt;alert(1)&lt;/script&gt;\nsegunda linha\n  indentado"))
        assertFalse(html.contains("<script>alert(1)</script>"))
        assertTrue(html.contains("default-src 'none'"))
        assertTrue(html.contains("fcc-chat://action/close"))
    }

    @Test fun preservesFirstContentLineAndLongText() {
        assertEquals("  texto\n\nfinal", textFromFirstContentLine("\n\n  texto\n\nfinal"))
        assertEquals("", textFromFirstContentLine(" \n\t"))
        val text = (1..3000).joinToString("\n") { "linha $it" }
        val html = chatSelectionHtml(text, Color.White, Color.Black)
        assertTrue(html.contains("<main>$text</main>"))
    }
}
