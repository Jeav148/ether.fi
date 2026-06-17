package com.jarval.etherfi.signing.signers

import com.jarval.etherfi.core.signing.Signer
import com.jarval.etherfi.core.signing.model.SignMethod
import com.jarval.etherfi.core.signing.model.SignerResult
import kotlinx.coroutines.delay

class MockSigner : Signer {
    override val method = SignMethod.MOCK
    override val displayName = "Mock Sign"

    override suspend fun sign(challenge: String): SignerResult {
        delay(SIGNING_DELAY_MS)
        return SignerResult.Success("mock-sig-${challenge.take(8)}-${System.currentTimeMillis()}")
    }

    private companion object {
        const val SIGNING_DELAY_MS = 1_500L
    }
}
