package com.jarval.etherfi.signing

import com.jarval.etherfi.core.signing.model.SignMethod
import com.jarval.etherfi.core.signing.model.SigningError
import com.jarval.etherfi.core.signing.model.SigningRequest
import com.jarval.etherfi.wallet.WalletConnectionState

data class SigningState(
    val request: SigningRequest? = null,
    val availableMethods: List<SigningMethodUi> = emptyList(),
    val selectedMethod: SignMethod? = null,
    val isSigning: Boolean = false,
    val error: SigningError? = null,
    val walletState: WalletConnectionState = WalletConnectionState.Disconnected,
    val isConnectingWallet: Boolean = false,
)

data class SigningMethodUi(
    val method: SignMethod,
    val displayName: String,
)
