package com.jarval.etherfi.signing.signers

import com.jarval.etherfi.core.signing.Signer
import com.jarval.etherfi.core.signing.model.SignMethod
import com.jarval.etherfi.core.signing.model.SignerResult
import com.jarval.etherfi.core.signing.model.SigningError
import com.jarval.etherfi.wallet.WalletConnectionState
import com.jarval.etherfi.wallet.WalletRepository
import com.jarval.etherfi.wallet.WalletSignResult

class EoaSigner(
    private val walletRepository: WalletRepository,
) : Signer {

    override val method = SignMethod.EOA
    override val displayName = "EOA Wallet"

    override suspend fun sign(challenge: String): SignerResult {
        val state = walletRepository.connectionState.value
        if (state !is WalletConnectionState.Connected) {
            return SignerResult.Error(SigningError.Network("Wallet not connected"))
        }

        return when (val result = walletRepository.signMessage(challenge)) {
            is WalletSignResult.Approved -> SignerResult.Success(result.signature)
            is WalletSignResult.Rejected -> SignerResult.Error(SigningError.Rejected)
            is WalletSignResult.TimedOut -> SignerResult.Error(SigningError.Timeout)
            is WalletSignResult.Failed -> SignerResult.Error(SigningError.Network(result.message))
        }
    }
}
