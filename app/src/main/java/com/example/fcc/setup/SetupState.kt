package com.example.fcc.setup

import android.os.Build
import org.json.JSONObject

internal data class SetupState(
    val stage: Int = 0,
    val progress: Int = 0,
    val detail: String = "Preparando a configuração",
    val metric: String = "",
    val error: String = "",
    val ready: Boolean = false,
    val abi: String = Build.SUPPORTED_ABIS.firstOrNull().orEmpty(),
) {
    fun json(): String = JSONObject().apply {
        put("stage", stage)
        put("progress", progress)
        put("detail", detail)
        put("metric", metric)
        put("error", error)
        put("ready", ready)
        put("abi", abi)
    }.toString()
}
