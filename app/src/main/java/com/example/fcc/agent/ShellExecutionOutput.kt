package com.example.fcc.agent

data class ShellExecutionOutput(
    val exitCode: Int,
    val stdout: String,
    val stderr: String,
    val cwd: String,
    val usedShizuku: Boolean,
    val uid: Int?,
    val timedOut: Boolean = false,
    val blockedByPolicy: Boolean = false,
    val outputComplete: Boolean = true,
)
