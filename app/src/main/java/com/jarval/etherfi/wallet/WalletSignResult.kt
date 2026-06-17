package com.jarval.etherfi.wallet

sealed interface WalletSignResult {
    data class Approved(val signature: String) : WalletSignResult
    data object Rejected : WalletSignResult
    data object TimedOut : WalletSignResult
    data class Failed(val message: String) : WalletSignResult
}
