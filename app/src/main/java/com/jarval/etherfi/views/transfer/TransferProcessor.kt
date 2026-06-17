package com.jarval.etherfi.views.transfer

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

class TransferProcessor @Inject constructor(
    private val quotationRepository: QuotationRepository,
    private val transactionRepository: TransactionRepository,
    private val coordinator: SigningCoordinator,
    private val clock: Clock,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) {

    suspend fun process(
        intent: TransferIntent,
        currentState: TransferState,
        setState: (TransferState.() -> TransferState) -> Unit,
    ) {
        when (intent) {
            is TransferIntent.RecipientChanged -> setState { copy(recipient = intent.recipient) }
            is TransferIntent.AmountChanged -> setState { copy(amount = intent.amount) }
            is TransferIntent.Continue -> handleContinue(currentState, setState)
            is TransferIntent.Reset -> setState { TransferState() }
        }
    }

    private suspend fun handleContinue(
        currentState: TransferState,
        setState: (TransferState.() -> TransferState) -> Unit,
    ) {
        val amount = currentState.amount.ifBlank { return }
        if (currentState.recipient.isBlank()) return

        setState { copy(isFetchingQuote = true, error = null) }

        val quotation = try {
            withContext(ioDispatcher) { quotationRepository.getQuotation(amount) }
        } catch (e: CancellationException) {
            throw e
        } catch (@Suppress("TooGenericExceptionCaught") e: Exception) {
            setState {
                copy(
                    isFetchingQuote = false,
                    error = TransferError.QuoteFailed(e.message ?: "Failed to fetch quotation"),
                )
            }
            return
        }

        setState { copy(isFetchingQuote = false, quotation = quotation) }

        if (quotation.expiresAt <= clock.millis()) {
            setState { copy(error = TransferError.QuoteExpired) }
            return
        }

        val signingResult = coordinator.requestSignature(
            SigningRequest(quotation.challenge, OperationType.TRANSFER),
        )

        when (signingResult) {
            is SigningResult.Signed -> submitTransaction(quotation, signingResult, setState)
            is SigningResult.Cancelled -> setState { copy(quotation = null) }
            is SigningResult.Failed -> {
                setState { copy(error = TransferError.SigningFailed(signingResult.reason)) }
            }
        }
    }

    private suspend fun submitTransaction(
        quotation: TransactionQuotation,
        signed: SigningResult.Signed,
        setState: (TransferState.() -> TransferState) -> Unit,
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
                    error = TransferError.SubmitFailed(e.message ?: "Failed to submit"),
                )
            }
            return
        }

        setState { copy(isSubmitting = false, result = TransferResult.Success(transactionId)) }
    }
}
