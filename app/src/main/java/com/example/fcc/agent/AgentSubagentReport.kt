package com.example.fcc.agent

import kotlinx.serialization.json.*

internal fun subagentReport(ok: Boolean, report: String, evidence: List<JsonObject>): ToolExecutionResult {
    val output = buildJsonObject {
        put("completed", ok)
        put("report", report.take(12_000))
        put("evidence", JsonArray(evidence))
    }
    return ToolExecutionResult(ok, output.toString(), stepTitle =
        if (ok) "Análise delegada concluída" else "Análise delegada incompleta",
        stepDetail = "${evidence.size} leitura(s) registrada(s)")
}
