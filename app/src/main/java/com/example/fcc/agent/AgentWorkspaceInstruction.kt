package com.example.fcc.agent

internal const val AGENT_WORKSPACE_HEADER = "## [WORKSPACE ATUAL]"
internal val FILE_PATH_TOOLS = setOf("read_file", "write_file", "edit_file", "list_directory",
    "search_files", "git_clone", "publish_preview")

internal fun LocalToolExecutor.isAgentTerminalAvailable(): Boolean =
    terminalBridge.terminalAvailable && runCatching { !secretBroker.hasStoredSecrets() }.getOrDefault(false)

internal fun LocalToolExecutor.workspaceRecoveryHint(): String =
    "Workspace: ${terminalBridge.workspaceDir.absolutePath}\n" +
        "Diretório atual: ${terminalBridge.currentWorkingDirectory()}\n" +
        "Nas ferramentas de arquivo, caminhos relativos partem do diretório atual; ~/ aponta para a raiz do workspace. " +
        "Use o caminho confirmado por list_directory/read_file. Não tente outros workspaces nem repita a mesma falha sem ajustar a causa."

internal fun LocalToolExecutor.workspaceInstruction(readOnly: Boolean = false): String = buildString {
    appendLine(AGENT_WORKSPACE_HEADER)
    appendLine("Estado atual fornecido pelo aplicativo, substitui somente os caminhos/capacidades anteriores.")
    appendLine(workspaceRecoveryHint())
    appendLine("O workspace desta conversa não muda. Apenas cd isolado altera o cwd persistente; cwd explícito ou cd em comando composto vale só para aquela execução.")
    appendLine("read_file aceita start_char (UTF-16, base zero) para linhas extensas; siga next_start_char no retorno, sem misturar com start_line/end_line.")
    if (readOnly) appendLine("Este subagente só pode usar as ferramentas de leitura declaradas.")
    else {
        appendLine("Para publicar uma prévia de HTML autocontido já salvo, use publish_preview com title e path (sem html/filename).")
        if (isAgentTerminalAvailable()) {
            appendLine("Terminal disponível. Para temporários no shell local, use ${'
}
}TMPDIR; não presuma /tmp nem /mnt/data. As ferramentas de arquivo continuam limitadas ao workspace.")
        } else appendLine("Terminal indisponível nesta sessão. Use as ferramentas declaradas de arquivo e rede, sem contornar o bloqueio.")
    }
}
