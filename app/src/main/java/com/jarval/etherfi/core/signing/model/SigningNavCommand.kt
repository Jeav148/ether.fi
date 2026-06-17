package com.jarval.etherfi.core.signing.model

sealed interface SigningNavCommand {
    data class Show(val request: SigningRequest) : SigningNavCommand
    data object Dismiss : SigningNavCommand
}
