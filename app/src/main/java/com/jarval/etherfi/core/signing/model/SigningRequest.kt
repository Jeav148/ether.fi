package com.jarval.etherfi.core.signing.model

data class SigningRequest(
    val challenge: String,
    val operationType: OperationType,
)
