package com.jarval.etherfi.core.signing

import com.jarval.etherfi.core.signing.model.SigningNavCommand
import com.jarval.etherfi.core.signing.model.SigningRequest
import com.jarval.etherfi.core.signing.model.SigningResult
import kotlinx.coroutines.flow.Flow

interface SigningCoordinator {

    /**
     * Suspends until the signing UI delivers an outcome.
     * Only one flow at a time; a second call returns Failed(AlreadyInProgress).
     */
    suspend fun requestSignature(request: SigningRequest): SigningResult

    val navigation: Flow<SigningNavCommand>

    fun complete(result: SigningResult)
}
