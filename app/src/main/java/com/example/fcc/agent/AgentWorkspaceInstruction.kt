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
    appendLine("Para ler ou conferir um arquivo, comece com read_file usando somente path. Continue pelo start_line indicado no retorno ou, em linhas extensas, use start_char (UTF-16, base zero) e siga next_start_char; nunca combine os dois modos. Use apenas argumentos do esquema atual; em erro de validação, ajuste a chamada conforme a mensagem antes de tentar novamente.")
    if (readOnly) appendLine("Este subagente só pode usar as ferramentas de leitura declaradas.")
    else {
        appendLine("Para criar um arquivo, use write_file com path e content. Para publicar uma prévia de HTML autocontido já salvo, use publish_preview com title e path (sem html/filename). Para gerar diretamente uma prévia, use title e html, com filename opcional; confira o arquivo salvo com read_file usando o caminho retornado.")
        if (isAgentTerminalAvailable()) {
            appendLine("Terminal disponível. Para temporários no shell local, use \$TMPDIR; não presuma /tmp nem /mnt/data. As ferramentas de arquivo continuam limitadas ao workspace.")
        } else appendLine("Terminal indisponível nesta sessão. Use as ferramentas declaradas de arquivo e rede, sem contornar o bloqueio.")
    }
}
