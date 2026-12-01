package com.example.fcc.ui

import android.app.Application

open class FccViewModelTerminal(application: Application) : FccViewModelControls(application) {

    fun submitTerminalCommand(input: String) {
        runtime.terminalEngine.submitInput(input)
    }

    fun newTerminalSession() {
        runtime.terminalEngine.newSession()
    }

    fun selectTerminalSession(id: String) {
        runtime.terminalEngine.selectSession(id)
    }

    fun closeTerminalSession(id: String) {
        runtime.terminalEngine.closeSession(id)
    }

    fun clearTerminal() {
        runtime.terminalEngine.clearActiveSession()
    }
}
