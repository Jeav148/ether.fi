package com.jarval.etherfi.wallet

import kotlinx.coroutines.flow.StateFlow

interface WalletRepository {
    val connectionState: StateFlow<WalletConnectionState>
    suspend fun connect()
    suspend fun disconnect()
    suspend fun signMessage(message: String): WalletSignResult
}
