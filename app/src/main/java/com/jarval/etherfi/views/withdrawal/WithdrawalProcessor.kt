package com.jarval.etherfi.views.withdrawal

import com.jarval.etherfi.core.signing.SigningCoordinator
import com.jarval.etherfi.core.signing.model.OperationType
import com.jarval.etherfi.core.signing.model.SigningRequest
import com.jarval.etherfi.core.signing.model.SigningResult
import com.jarval.etherfi.di.IoDispatcher
import com.jarval.etherfi.data.QuotationRepository
import com.jarval.etherfi.data.TransactionQuotation
import com.jarval.etherfi.data.TransactionRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.time.Clock
import javax.inject.Inject

class WithdrawalProcessor @Inject constructor(
    private val quotationRepository: QuotationRepository,
    private val transactionRepository: TransactionRepository,
    private val coordinator: SigningCoordinator,
    private val clock: Clock,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {

    suspend fun process(
        intent: WithdrawalIntent,
        currentState: WithdrawalState,
        setState: (WithdrawalState.() -> WithdrawalState) -> Unit,
    ) {
        when (intent) {
            is WithdrawalIntent.AmountChanged -> {
                setState { copy(amount = intent.amount) }
            }

            is WithdrawalIntent.Continue -> {
                handleContinue(currentState, setState)
            }

            is WithdrawalIntent.Reset -> {
                setState { WithdrawalState() }
            }
        }
    }

    private suspend fun handleContinue(
        currentState: WithdrawalState,
        setState: (WithdrawalState.() -> WithdrawalState) -> Unit,
    ) {
        val amount = currentState.amount.ifBlank { return }

        setState { copy(isFetchingQuote = true, error = null) }

        val quotation = try {
            withContext(ioDispatcher) { quotationRepository.getQuotation(amount) }
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            setState {
                copy(
                    isFetchingQuote = false,
                    error = WithdrawalError.QuoteFailed(e.message ?: "Failed to fetch quotation"),
                )
            }
            return
        }

        setState { copy(isFetchingQuote = false, quotation = quotation) }

        if (quotation.expiresAt <= clock.millis()) {
            setState { copy(error = WithdrawalError.QuoteExpired) }
            return
        }

        val signingResult = coordinator.requestSignature(
            SigningRequest(quotation.challenge, OperationType.WITHDRAWAL),
        )

        when (signingResult) {
            is SigningResult.Signed -> submitTransaction(quotation, signingResult, setState)
            is SigningResult.Cancelled -> setState { copy(quotation = null) }
            is SigningResult.Failed -> {
                setState { copy(error = WithdrawalError.SigningFailed(signingResult.reason)) }
            }
        }
    }

    private suspend fun submitTransaction(
        quotation: TransactionQuotation,
        signed: SigningResult.Signed,
        setState: (WithdrawalState.() -> WithdrawalState) -> Unit,
    ) {
        setState { copy(isSubmitting = true) }

        val transactionId = try {
            withContext(ioDispatcher) {
                transactionRepository.submit(quotation.id, signed.signature)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            setState {
                copy(
                    isSubmitting = false,
                    error = WithdrawalError.SubmitFailed(e.message ?: "Failed to submit transaction"),
                )
            }
            return
        }

        setState {
            copy(isSubmitting = false, result = WithdrawalResult.Success(transactionId))
        }
    }
}
