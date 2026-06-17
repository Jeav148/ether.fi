package com.jarval.etherfi.data

interface TransactionRepository {
    suspend fun submit(quotationId: String, signature: String): String
}
