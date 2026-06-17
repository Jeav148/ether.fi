package com.jarval.etherfi.core.signing

import com.jarval.etherfi.core.signing.model.SignMethod
import com.jarval.etherfi.core.signing.model.SignerResult

interface Signer {
    val method: SignMethod
    val displayName: String
    suspend fun sign(challenge: String): SignerResult
}
