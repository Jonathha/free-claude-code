package com.example.fcc.agent

/** A normal work window renews only after new successful operations, with a finite safety ceiling. */
internal class AgentWorkWindow(private val initial: Int) {
    var limit = initial
        private set
    private var confirmedAtStart = 0

    fun renew(turn: Int, confirmed: Int): Boolean {
        if (turn != limit || initial != 64 || limit >= 256 || confirmed <= confirmedAtStart) return false
        limit += initial
        confirmedAtStart = confirmed
        return true
    }
}
