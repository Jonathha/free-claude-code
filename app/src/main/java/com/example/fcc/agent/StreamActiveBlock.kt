package com.example.fcc.agent

internal data class StreamActiveBlock(
    val type: String,
    val id: String,
    val name: String,
    val stepId: String,
    val buffer: StringBuilder = StringBuilder(),
)
