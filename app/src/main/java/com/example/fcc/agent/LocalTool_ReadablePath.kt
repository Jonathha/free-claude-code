package com.example.fcc.agent

import java.io.File

internal fun LocalToolExecutor.resolveReadablePath(rawPath: String?): File? {
        return resolveAgentFilePath(rawPath.orEmpty().ifBlank { "." })
    }
