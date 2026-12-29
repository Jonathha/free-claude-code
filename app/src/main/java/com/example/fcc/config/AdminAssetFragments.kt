package com.example.fcc.config

import com.example.cloud.CloudRuntime
import android.content.res.AssetManager

internal class AdminAssetFragments(private val assets: AssetManager) {
    val html: String? by lazy { read(HTML_PARTS) }
    val sessionLayout: String? by lazy { read(SESSION_LAYOUT_PARTS) }

    private fun read(parts: List<String>): String? = runCatching {
        buildString {
            for (part in parts) {
                CloudRuntime.open(assets, "fcc/$part").bufferedReader(Charsets.UTF_8).use { append(it.readText()) }
            }
        }
    }.getOrNull()

    private companion object {
        val HTML_PARTS = listOf(
            "admin_static/index.html",
            "admin_fragments/integrations_vscode.html",
            "admin_fragments/integrations_onboarding_codex.html",
            "admin_fragments/integrations_jetbrains_claude_desktop.html",
            "admin_fragments/integrations_dsh.html",
            "admin_fragments/page_footer_dialogs.html",
            "admin_fragments/scripts_form_session_core.html",
            "admin_fragments/scripts_session_interface.html",
            "admin_fragments/scripts_admin_helpers.html",
            "admin_fragments/scripts_apply_model_list.html",
            "admin_fragments/scripts_admin_startup.html",
        )
        val SESSION_LAYOUT_PARTS = listOf(
            "admin_static/session_layout.css",
            "admin_fragments/session_layout_small_screens.css",
            "admin_fragments/session_library_heading.css",
            "admin_fragments/session_library_content.css",
            "admin_fragments/session_shell_header.css",
            "admin_fragments/session_model_selectors.css",
            "admin_fragments/session_responsive_controls.css",
            "admin_fragments/session_transcript.css",
            "admin_fragments/session_markdown.css",
            "admin_fragments/session_status_composer.css",
            "admin_fragments/session_composer_controls.css",
            "admin_fragments/session_empty_tablet.css",
            "admin_fragments/session_mobile.css",
        )
    }
}
