package com.jarval.etherfi.signing.signers

import com.jarval.etherfi.core.signing.Signer
import com.jarval.etherfi.core.signing.model.SignMethod
import com.jarval.etherfi.core.signing.model.SignerResult
import kotlinx.coroutines.delay

class OtpSigner : Signer {
    override val method = SignMethod.OTP
    override val displayName = "OTP"

    override suspend fun sign(challenge: String): SignerResult {
        delay(SIGNING_DELAY_MS)
        return SignerResult.Success("otp-sig-${challenge.take(8)}-${System.currentTimeMillis()}")
    }

    private companion object {
        const val SIGNING_DELAY_MS = 2_000L
    }
}
