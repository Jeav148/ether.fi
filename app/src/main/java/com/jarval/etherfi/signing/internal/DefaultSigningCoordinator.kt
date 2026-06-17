package com.jarval.etherfi.signing.internal

import com.jarval.etherfi.core.signing.SigningCoordinator
import com.jarval.etherfi.core.signing.model.SigningError
import com.jarval.etherfi.core.signing.model.SigningNavCommand
import com.jarval.etherfi.core.signing.model.SigningRequest
import com.jarval.etherfi.core.signing.model.SigningResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DefaultSigningCoordinator @Inject constructor() : SigningCoordinator {

    private val lock = Any()
    private var pending: CompletableDeferred<SigningResult>? = null

    private val navChannel = Channel<SigningNavCommand>(Channel.BUFFERED)
    override val navigation: Flow<SigningNavCommand> = navChannel.receiveAsFlow()

    override suspend fun requestSignature(request: SigningRequest): SigningResult {
        val deferred = CompletableDeferred<SigningResult>()

        synchronized(lock) {
            if (pending != null) {
                return SigningResult.Failed(SigningError.AlreadyInProgress)
            }
            pending = deferred
        }

        navChannel.send(SigningNavCommand.Show(request))

        return try {
            deferred.await()
        } finally {
            withContext(NonCancellable) {
                synchronized(lock) {
                    if (pending === deferred) {
                        pending = null
                    }
                }
                navChannel.send(SigningNavCommand.Dismiss)
            }
        }
    }

    override fun complete(result: SigningResult) {
        synchronized(lock) {
            pending?.complete(result)
        }
    }
}
