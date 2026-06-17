package com.jarval.etherfi.data

interface QuotationRepository {
    suspend fun getQuotation(amount: String): TransactionQuotation
}
