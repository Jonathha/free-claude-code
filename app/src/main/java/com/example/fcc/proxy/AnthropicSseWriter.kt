package com.example.fcc.proxy

import kotlinx.serialization.json.JsonObject

internal class AnthropicSseWriter {
    private val sb = StringBuilder()

    fun event(name: String, data: JsonObject) {
        sb.append("event: ").append(name).append('\n')
        sb.append("data: ").append(data.toString()).append("\n\n")
    }

    override fun toString(): String = sb.toString()
}
