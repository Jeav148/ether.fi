package com.jarval.etherfi.signing

import com.jarval.etherfi.core.signing.Signer
import com.jarval.etherfi.core.signing.SigningCoordinator
import com.jarval.etherfi.core.signing.model.SignMethod
import com.jarval.etherfi.core.signing.model.SignerResult
import com.jarval.etherfi.core.signing.model.SigningError
import com.jarval.etherfi.core.signing.model.SigningResult
import com.jarval.etherfi.di.IoDispatcher
import com.jarval.etherfi.wallet.WalletConnectionState
import com.jarval.etherfi.wallet.WalletRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import javax.inject.Inject

class SigningProcessor @Inject constructor(
    private val coordinator: SigningCoordinator,
    private val signers: Map<SignMethod, @JvmSuppressWildcards Signer>,
    private val walletRepository: WalletRepository,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {

    suspend fun process(
        intent: SigningIntent,
        currentState: SigningState,
        setState: (SigningState.() -> SigningState) -> Unit,
    ) {
        when (intent) {
            is SigningIntent.Init -> {
                val methods = signers.values.map { signer ->
                    SigningMethodUi(
                        method = signer.method,
                        displayName = resolveDisplayName(signer),
                    )
                }
                setState {
                    copy(
                        request = intent.request,
                        availableMethods = methods,
                        selectedMethod = methods.firstOrNull()?.method,
                        error = null,
                    )
                }
            }

            is SigningIntent.SelectMethod -> {
                setState { copy(selectedMethod = intent.method) }
            }

            is SigningIntent.ConfirmSign -> {
                val selected = currentState.selectedMethod
                if (selected == SignMethod.EOA && !isWalletConnected()) {
                    handleConnectWallet(setState)
                } else {
                    performSign(currentState, setState)
                }
            }

            is SigningIntent.Cancel -> {
                coordinator.complete(SigningResult.Cancelled)
            }

            is SigningIntent.Retry -> {
                setState { copy(error = null) }
                performSign(currentState.copy(error = null), setState)
            }

            is SigningIntent.ConnectWallet -> {
                handleConnectWallet(setState)
            }

            is SigningIntent.DisconnectWallet -> {
                handleDisconnectWallet(setState)
            }

            is SigningIntent.WalletStateChanged -> {
                val updatedMethods = currentState.availableMethods.map { methodUi ->
                    if (methodUi.method == SignMethod.EOA) {
                        methodUi.copy(displayName = eoaDisplayName(intent.state))
                    } else {
                        methodUi
                    }
                }
                setState {
                    copy(
                        walletState = intent.state,
                        isConnectingWallet = intent.state is WalletConnectionState.Connecting,
                        availableMethods = updatedMethods,
                    )
                }
            }
        }
    }

    private suspend fun handleConnectWallet(
        setState: (SigningState.() -> SigningState) -> Unit,
    ) {
        setState { copy(isConnectingWallet = true, error = null) }
        try {
            walletRepository.connect()
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            setState {
                copy(
                    isConnectingWallet = false,
                    error = SigningError.Network(e.message ?: "Connection failed"),
                )
            }
        }
    }

    private suspend fun handleDisconnectWallet(
        setState: (SigningState.() -> SigningState) -> Unit,
    ) {
        try {
            walletRepository.disconnect()
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            setState {
                copy(error = SigningError.Network(e.message ?: "Disconnect failed"))
            }
        }
    }

    private suspend fun performSign(
        currentState: SigningState,
        setState: (SigningState.() -> SigningState) -> Unit,
    ) {
        val method = currentState.selectedMethod ?: return
        val signer = signers[method] ?: return
        val challenge = currentState.request?.challenge ?: return

        setState { copy(isSigning = true, error = null) }

        val result = withContext(ioDispatcher) { signer.sign(challenge) }

        when (result) {
            is SignerResult.Success -> {
                setState { copy(isSigning = false) }
                coordinator.complete(SigningResult.Signed(result.signature, method))
            }
            is SignerResult.Error -> {
                setState { copy(isSigning = false, error = result.error) }
            }
        }
    }

    private fun isWalletConnected(): Boolean =
        walletRepository.connectionState.value is WalletConnectionState.Connected

    private fun resolveDisplayName(signer: Signer): String =
        if (signer.method == SignMethod.EOA) {
            eoaDisplayName(walletRepository.connectionState.value)
        } else {
            signer.displayName
        }

    private fun eoaDisplayName(state: WalletConnectionState): String = when (state) {
        is WalletConnectionState.Connected -> "Sign with ${truncateAddress(state.address)}"
        else -> "Connect Wallet"
    }

    private fun truncateAddress(address: String): String =
        if (address.length > TRUNCATE_THRESHOLD) {
            "${address.take(ADDRESS_PREFIX_LENGTH)}…${address.takeLast(ADDRESS_SUFFIX_LENGTH)}"
        } else {
            address
        }

    private companion object {
        const val TRUNCATE_THRESHOLD = 10
        const val ADDRESS_PREFIX_LENGTH = 6
        const val ADDRESS_SUFFIX_LENGTH = 4
    }
}
