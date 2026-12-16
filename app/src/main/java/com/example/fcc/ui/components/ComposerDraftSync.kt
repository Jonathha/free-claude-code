package com.example.fcc.ui.components

/** An echoed user edit must not reset the editor's selection or its scroll position. */
internal class ComposerDraftSync(initialDraft: String) {
    private var expectedDraft = initialDraft

    fun acceptExternal(draft: String): Boolean {
        if (draft == expectedDraft) return false
        expectedDraft = draft
        return true
    }

    fun publish(text: String, onChange: (String) -> Unit) {
        if (text == expectedDraft) return
        expectedDraft = text
        onChange(text)
    }
}
