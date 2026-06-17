package com.jarval.etherfi.wallet

sealed interface WalletConnectionState {
    data object Disconnected : WalletConnectionState
    data object Connecting : WalletConnectionState
    data class Connected(val address: String) : WalletConnectionState
    data class Error(val message: String) : WalletConnectionState
}
