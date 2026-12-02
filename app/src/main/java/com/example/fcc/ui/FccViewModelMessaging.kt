package com.example.fcc.ui

import android.app.Application
import com.example.fcc.model.MessagingPlatform

open class FccViewModelMessaging(application: Application) : FccViewModelModelRouting(application) {

    fun updateMessagingConfig(
        platform: MessagingPlatform,
        telegramToken: String,
        allowedTelegramUserId: String,
        telegramProxyUrl: String,
        discordToken: String,
        allowedDiscordChannels: String,
        rateLimit: Int,
        rateWindow: Double,
        voiceEnabled: Boolean,
        whisperDevice: String,
        whisperModel: String,
    ) {
        runtime.configStore.update { cur ->
            cur.copy(
                messagingPlatform = platform,
                telegramBotToken = telegramToken.trim(),
                allowedTelegramUserId = allowedTelegramUserId.trim(),
                telegramProxyUrl = telegramProxyUrl.trim(),
                discordBotToken = discordToken.trim(),
                allowedDiscordChannels = allowedDiscordChannels.trim(),
                messagingRateLimit = rateLimit.coerceIn(1, 100),
                messagingRateWindow = rateWindow.coerceIn(0.5, 60.0),
                voiceNoteEnabled = voiceEnabled,
                whisperDevice = whisperDevice.trim().ifBlank { "nvidia_nim" },
                whisperModel = whisperModel.trim().ifBlank { "openai/whisper-large-v3" },
            )
        }
        _statusBanner.value = "Configurações de mensagens salvas"
    }
}
