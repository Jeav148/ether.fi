package com.jarval.etherfi.core.signing.model

sealed interface SigningResult {
    data class Signed(val signature: String, val method: SignMethod) : SigningResult
    data object Cancelled : SigningResult
    data class Failed(val reason: SigningError) : SigningResult
}
