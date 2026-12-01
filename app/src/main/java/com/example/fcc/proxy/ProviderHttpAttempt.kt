package com.example.fcc.proxy

import com.example.fcc.model.FccConfig
import com.example.fcc.model.ModelTarget
import com.example.fcc.model.ProviderApiFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.IOException

internal suspend fun ProviderHttpClient.executeHttpAttempt(
    cfg: FccConfig,
    clientFormat: ClientWireFormat,
    format: ProviderApiFormat,
    httpRequest: Request,
    requestedModel: String,
    target: ModelTarget,
    stream: Boolean,
): AttemptResult = withContext(Dispatchers.IO) {
    try {
        val response = buildClient(cfg, target.providerId).newCall(httpRequest).execute()
        if (!response.isSuccessful) {
            val errText = response.body?.string().orEmpty().take(500)
            response.close()
            return@withContext AttemptResult.HttpError(response.code, errText.ifBlank { response.message })
        }

        if (!stream) {
            val rawBody = response.body?.string().orEmpty()
            response.close()
            val converted = convertNonStreamingResponse(
                clientFormat = clientFormat,
                upstreamFormat = format,
                rawBody = rawBody,
                requestedModel = requestedModel,
            )
            return@withContext AttemptResult.Success(
                ProxyDispatchResult.JsonSuccess(
                    200,
                    converted,
                    target.providerId,
                    target.modelId,
                )
            )
        }

        AttemptResult.Success(
            ProxyDispatchResult.SseSuccess(target.providerId, target.modelId) { emitLine ->
                streamRelay(
                    response = response,
                    clientFormat = clientFormat,
                    upstreamFormat = format,
                    requestedModel = requestedModel,
                    emitLine = emitLine,
                )
            }
        )
    } catch (e: IOException) {
        AttemptResult.NetworkError(e.message ?: "Network I/O error")
    } catch (e: Exception) {
        AttemptResult.NetworkError(e.message ?: e.javaClass.simpleName)
    }
}
