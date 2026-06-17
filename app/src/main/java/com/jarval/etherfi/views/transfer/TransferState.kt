package com.jarval.etherfi.views.transfer

import com.jarval.etherfi.core.signing.model.SigningError
import com.jarval.etherfi.data.TransactionQuotation

data class TransferState(
    val recipient: String = "",
    val amount: String = "",
    val isFetchingQuote: Boolean = false,
    val quotation: TransactionQuotation? = null,
    val isSubmitting: Boolean = false,
    val result: TransferResult? = null,
    val error: TransferError? = null,
)

sealed interface TransferResult {
    data class Success(val transactionId: String) : TransferResult
}

sealed interface TransferError {
    data class QuoteFailed(val message: String) : TransferError
    data object QuoteExpired : TransferError
    data class SigningFailed(val reason: SigningError) : TransferError
    data class SubmitFailed(val message: String) : TransferError
}
