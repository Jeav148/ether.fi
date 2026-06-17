package com.jarval.etherfi.data

import kotlinx.coroutines.delay
import java.util.UUID
import javax.inject.Inject

class MockTransactionRepository @Inject constructor() : TransactionRepository {

    override suspend fun submit(quotationId: String, signature: String): String {
        delay(NETWORK_DELAY_MS)
        return "tx-${UUID.randomUUID().toString().take(8)}"
    }

    private companion object {
        const val NETWORK_DELAY_MS = 500L
    }
}
