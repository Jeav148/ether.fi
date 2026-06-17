package com.jarval.etherfi.views.withdrawal

import com.jarval.etherfi.core.signing.model.SigningError
import com.jarval.etherfi.data.TransactionQuotation

data class WithdrawalState(
    val amount: String = "",
    val isFetchingQuote: Boolean = false,
    val quotation: TransactionQuotation? = null,
    val isSubmitting: Boolean = false,
    val result: WithdrawalResult? = null,
    val error: WithdrawalError? = null,
)

sealed interface WithdrawalResult {
    data class Success(val transactionId: String) : WithdrawalResult
}

sealed interface WithdrawalError {
    data class QuoteFailed(val message: String) : WithdrawalError
    data object QuoteExpired : WithdrawalError
    data class SigningFailed(val reason: SigningError) : WithdrawalError
    data class SubmitFailed(val message: String) : WithdrawalError
}
