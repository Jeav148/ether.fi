package com.jarval.etherfi.core.signing.model

sealed interface SignerResult {
    data class Success(val signature: String) : SignerResult
    data class Error(val error: SigningError) : SignerResult
}
