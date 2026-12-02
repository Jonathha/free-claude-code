package com.example.fcc.secrets

/** Utilitários de texto compartilhados pelo núcleo de credenciais. */
internal object SecretText {

    /**
     * Remove caracteres de controle e de formatação (inclui marcadores bidirecionais, que permitiriam
     * falsificar o texto exibido), normaliza espaços e corta no limite.
     */
    fun clean(raw: String, maxLength: Int, allowNewlines: Boolean = false): String {
        val normalized = raw.replace("\r\n", "\n").replace('\r', '\n')
        val sb = StringBuilder(normalized.length)
        for (ch in normalized) {
            when {
                ch == '\n' || ch == '\r' -> if (allowNewlines) sb.append('\n') else sb.append(' ')
                ch == '\t' -> sb.append(' ')
                isForbidden(ch) -> Unit
                else -> sb.append(ch)
            }
        }
        var text = sb.toString()
        text = if (allowNewlines) {
            text.replace(Regex("[ ]{2,}"), " ")
                .replace(Regex(" ?\n ?"), "\n")
                .replace(Regex("\n{3,}"), "\n\n")
        } else {
            text.replace(Regex("\\s{2,}"), " ")
        }
        return text.trim().take(maxLength).trimEnd()
    }

    private fun isForbidden(ch: Char): Boolean {
        return when (Character.getType(ch).toByte()) {
            Character.CONTROL,
            Character.FORMAT,
            Character.PRIVATE_USE,
            Character.SURROGATE,
            Character.UNASSIGNED,
            Character.LINE_SEPARATOR,
            Character.PARAGRAPH_SEPARATOR -> true
            else -> false
        }
    }

    fun base64(bytes: ByteArray, urlSafe: Boolean = false, pad: Boolean = true): String {
        val alphabet = if (urlSafe) {
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
        } else {
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
        }
        val out = StringBuilder((bytes.size + 2) / 3 * 4)
        var i = 0
        while (i < bytes.size) {
            val b0 = bytes[i].toInt() and 0xFF
            val b1 = if (i + 1 < bytes.size) bytes[i + 1].toInt() and 0xFF else -1
            val b2 = if (i + 2 < bytes.size) bytes[i + 2].toInt() and 0xFF else -1
            out.append(alphabet[b0 shr 2])
            out.append(alphabet[((b0 and 0x03) shl 4) or (if (b1 >= 0) b1 shr 4 else 0)])
            if (b1 >= 0) {
                out.append(alphabet[((b1 and 0x0F) shl 2) or (if (b2 >= 0) b2 shr 6 else 0)])
            } else if (pad) {
                out.append('=')
            }
            if (b2 >= 0) {
                out.append(alphabet[b2 and 0x3F])
            } else if (pad) {
                out.append('=')
            }
            i += 3
        }
        return out.toString()
    }
}
