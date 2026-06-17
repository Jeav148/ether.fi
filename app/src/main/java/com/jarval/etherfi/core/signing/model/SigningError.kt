package com.jarval.etherfi.core.signing.model

sealed interface SigningError {
    data object Timeout : SigningError
    data object Rejected : SigningError
    data object Expired : SigningError
    data object AlreadyInProgress : SigningError
    data class Network(val message: String) : SigningError
}
