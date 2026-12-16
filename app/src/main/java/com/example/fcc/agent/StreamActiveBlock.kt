package com.example.fcc.agent

internal data class StreamActiveBlock(
    val type: String,
    val id: String,
    val name: String,
    val stepId: String,
    val buffer: StringBuilder = StringBuilder(),
    val signature: StringBuilder = StringBuilder(),
    var isPublicSummary: Boolean = false,
    var nativeHeadingCount: Int = 0,
)
