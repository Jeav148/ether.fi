package com.jarval.etherfi.navigation

import com.jarval.etherfi.core.signing.model.OperationType
import kotlinx.serialization.Serializable

@Serializable
data object WithdrawalScreen

@Serializable
data object TransferScreen

@Serializable
data class SigningScreen(
    val challenge: String,
    val operationType: OperationType,
)
