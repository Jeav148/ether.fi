package com.jarval.etherfi.signing

import com.jarval.etherfi.core.signing.model.SignMethod
import com.jarval.etherfi.core.signing.model.SigningRequest
import com.jarval.etherfi.wallet.WalletConnectionState

sealed interface SigningIntent {
    data class Init(val request: SigningRequest) : SigningIntent
    data class SelectMethod(val method: SignMethod) : SigningIntent
    data object ConfirmSign : SigningIntent
    data object Cancel : SigningIntent
    data object Retry : SigningIntent
    data object ConnectWallet : SigningIntent
    data object DisconnectWallet : SigningIntent
    data class WalletStateChanged(val state: WalletConnectionState) : SigningIntent
}
