package io.github.eslamasabry.opencode_mobile

/** Called before installing or launching local tools, never for a remote profile. */
interface LocalExecutionHost {
    fun requireProtectedServices()
}
