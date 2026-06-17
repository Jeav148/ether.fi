package com.jarval.etherfi.data

import kotlinx.coroutines.delay
import java.util.UUID
import javax.inject.Inject

class MockQuotationRepository @Inject constructor() : QuotationRepository {

    override suspend fun getQuotation(amount: String): TransactionQuotation {
        delay(NETWORK_DELAY_MS)
        return TransactionQuotation(
            id = "quote-${UUID.randomUUID().toString().take(8)}",
            amount = amount,
            fee = "0.001 ETH",
            challenge = "challenge-${UUID.randomUUID().toString().take(12)}",
            expiresAt = System.currentTimeMillis() + EXPIRY_DURATION_MS,
        )
    }

    private companion object {
        const val NETWORK_DELAY_MS = 1_000L
        const val EXPIRY_DURATION_MS = 300_000L
    }
}
