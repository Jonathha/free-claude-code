package com.example.fcc.agent

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject

internal suspend fun LocalToolExecutor.executeTool(toolName: String, args: JsonObject): ToolExecutionResult = withContext(Dispatchers.IO) {
        val result = when (toolName) {
            "get_environment_capabilities" -> executeCapabilities()
            "run_terminal_command" -> executeTerminal(args)
            "verify_arm64_binary_execution" -> executeArm64BinaryExecutionProof()
            "list_directory" -> executeListDirectory(args)
            "read_file" -> executeReadFile(args)
            "write_file" -> executeWriteFile(args)
            "edit_file" -> executeEditFile(args)
            "search_files" -> executeSearchFiles(args)
            "inspect_device_info" -> executeInspectDevice()
            "fetch_url" -> executeFetchUrl(args)
            "web_search" -> executeWebSearch(args)
            "git_clone" -> executeGitClone(args)
            CONVERSATION_TITLE_TOOL -> executeConversationTitle(args)
            "update_tasks" -> executeUpdateTasks(args)
            "recall_execution" -> executeRecallExecution(args)
            "publish_preview" -> executePublishPreview(args)
            "request_secret" -> executeRequestSecret(args)
            "list_saved_credentials" -> executeListSavedCredentials()
            in PROJECT_MEMORY_TOOLS -> executeProjectMemory(toolName, args)
            else -> ToolExecutionResult(
                ok = false,
                output = "Ferramenta desconhecida ou não implementada: $toolName",
                stepTitle = "Ferramenta indisponível",
                stepDetail = toolName,
            )
        }
        val redact = secretRedactor.snapshot()
        result.copy(
            output = redact(if (!result.ok && toolName in FILE_PATH_TOOLS)
                result.output + "\n" + workspaceRecoveryHint() else result.output),
            stepTitle = redact(result.stepTitle),
            stepDetail = redact(result.stepDetail),
            fileDiff = result.fileDiff?.redact(redact),
        )
}
