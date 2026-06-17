package com.jarval.etherfi.views.withdrawal

import com.jarval.etherfi.core.signing.SigningCoordinator
import com.jarval.etherfi.core.signing.model.OperationType
import com.jarval.etherfi.core.signing.model.SignMethod
import com.jarval.etherfi.core.signing.model.SigningError
import com.jarval.etherfi.core.signing.model.SigningNavCommand
import com.jarval.etherfi.core.signing.model.SigningRequest
import com.jarval.etherfi.core.signing.model.SigningResult
import com.jarval.etherfi.data.QuotationRepository
import com.jarval.etherfi.data.TransactionQuotation
import com.jarval.etherfi.data.TransactionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class WithdrawalProcessorTest {

    private lateinit var processor: WithdrawalProcessor
    private lateinit var fakeCoordinator: ScriptedCoordinator
    private lateinit var fakeQuotationRepo: FakeQuotationRepository
    private lateinit var fakeTransactionRepo: FakeTransactionRepository

    private var currentState = WithdrawalState()
    private val stateHistory = mutableListOf<WithdrawalState>()

    private val fixedClock: Clock = Clock.fixed(
        Instant.ofEpochMilli(1_000_000L),
        ZoneOffset.UTC,
    )

    private val validQuotation = TransactionQuotation(
        id = "quote-123",
        amount = "1.5",
        fee = "0.001",
        challenge = "test-challenge",
        expiresAt = 2_000_000L, // after fixedClock
    )

    private fun setState(reduce: WithdrawalState.() -> WithdrawalState) {
        currentState = currentState.reduce()
        stateHistory.add(currentState)
    }

    @Before
    fun setUp() {
        currentState = WithdrawalState(amount = "1.5")
        stateHistory.clear()
        fakeQuotationRepo = FakeQuotationRepository(validQuotation)
        fakeTransactionRepo = FakeTransactionRepository()
        fakeCoordinator = ScriptedCoordinator(SigningResult.Cancelled)
    }

    private fun createProcessor(
        signingResult: SigningResult = SigningResult.Cancelled,
        clock: Clock = fixedClock,
    ) {
        fakeCoordinator = ScriptedCoordinator(signingResult)
        processor = WithdrawalProcessor(
            quotationRepository = fakeQuotationRepo,
            transactionRepository = fakeTransactionRepo,
            coordinator = fakeCoordinator,
            clock = clock,
            ioDispatcher = UnconfinedTestDispatcher(),
        )
    }

    @Test
    fun `continue with signed result fetches quote, signs, submits, and succeeds`() = runTest {
        createProcessor(signingResult = SigningResult.Signed("sig-abc", SignMethod.MOCK))

        processor.process(WithdrawalIntent.Continue, currentState, ::setState)

        // Quotation was fetched
        assertFalse(currentState.isFetchingQuote)
        assertEquals(validQuotation, currentState.quotation)

        // Coordinator received the correct request
        assertEquals(
            SigningRequest(validQuotation.challenge, OperationType.WITHDRAWAL),
            fakeCoordinator.lastRequest,
        )

        // Transaction was submitted
        assertTrue(fakeTransactionRepo.submitted)
        assertEquals(validQuotation.id, fakeTransactionRepo.lastQuotationId)
        assertEquals("sig-abc", fakeTransactionRepo.lastSignature)

        // Final state is success
        assertFalse(currentState.isSubmitting)
        assertTrue(currentState.result is WithdrawalResult.Success)
        assertNull(currentState.error)
    }

    @Test
    fun `continue with cancelled signing clears quotation and returns to input`() = runTest {
        createProcessor(signingResult = SigningResult.Cancelled)

        processor.process(WithdrawalIntent.Continue, currentState, ::setState)

        assertNull(currentState.quotation)
        assertNull(currentState.result)
        assertNull(currentState.error)
        assertFalse(fakeTransactionRepo.submitted)
    }

    @Test
    fun `continue with failed signing sets error and does not submit`() = runTest {
        createProcessor(
            signingResult = SigningResult.Failed(SigningError.Rejected),
        )

        processor.process(WithdrawalIntent.Continue, currentState, ::setState)

        assertEquals(
            WithdrawalError.SigningFailed(SigningError.Rejected),
            currentState.error,
        )
        assertNull(currentState.result)
        assertFalse(fakeTransactionRepo.submitted)
    }

    @Test
    fun `continue with expired quotation sets QuoteExpired error`() = runTest {
        val expiredQuotation = validQuotation.copy(expiresAt = 500_000L) // before fixedClock
        fakeQuotationRepo = FakeQuotationRepository(expiredQuotation)
        createProcessor()

        processor.process(WithdrawalIntent.Continue, currentState, ::setState)

        assertEquals(WithdrawalError.QuoteExpired, currentState.error)
        assertNull(fakeCoordinator.lastRequest) // signing was never requested
        assertFalse(fakeTransactionRepo.submitted)
    }

    @Test
    fun `continue with quotation fetch error sets QuoteFailed`() = runTest {
        fakeQuotationRepo = FakeQuotationRepository(error = RuntimeException("network down"))
        createProcessor()

        processor.process(WithdrawalIntent.Continue, currentState, ::setState)

        assertTrue(currentState.error is WithdrawalError.QuoteFailed)
        assertFalse(currentState.isFetchingQuote)
    }

    @Test
    fun `submit failure sets SubmitFailed error`() = runTest {
        fakeTransactionRepo = FakeTransactionRepository(error = RuntimeException("server error"))
        createProcessor(signingResult = SigningResult.Signed("sig", SignMethod.MOCK))

        processor.process(WithdrawalIntent.Continue, currentState, ::setState)

        assertTrue(currentState.error is WithdrawalError.SubmitFailed)
        assertFalse(currentState.isSubmitting)
        assertNull(currentState.result)
    }

    @Test
    fun `continue with blank amount is a no-op`() = runTest {
        createProcessor()
        currentState = WithdrawalState(amount = "")

        processor.process(WithdrawalIntent.Continue, currentState, ::setState)

        assertTrue(stateHistory.isEmpty())
    }

    @Test
    fun `reset returns to initial state`() = runTest {
        createProcessor()
        currentState = WithdrawalState(
            amount = "5.0",
            result = WithdrawalResult.Success("tx-123"),
        )

        processor.process(WithdrawalIntent.Reset, currentState, ::setState)

        assertEquals(WithdrawalState(), currentState)
    }

    @Test
    fun `amount changed updates amount`() = runTest {
        createProcessor()
        processor.process(
            WithdrawalIntent.AmountChanged("2.5"),
            currentState,
            ::setState,
        )

        assertEquals("2.5", currentState.amount)
    }

    @Test
    fun `continue shows isFetchingQuote then isSubmitting during happy path`() = runTest {
        createProcessor(signingResult = SigningResult.Signed("sig", SignMethod.MOCK))

        processor.process(WithdrawalIntent.Continue, currentState, ::setState)

        assertTrue(stateHistory.any { it.isFetchingQuote })
        assertTrue(stateHistory.any { it.isSubmitting })
        assertFalse(currentState.isFetchingQuote)
        assertFalse(currentState.isSubmitting)
    }

    @Test
    fun `cancellation during signing does not call submit`() = runTest {
        val suspendingCoordinator = SuspendingCoordinator()
        processor = WithdrawalProcessor(
            quotationRepository = fakeQuotationRepo,
            transactionRepository = fakeTransactionRepo,
            coordinator = suspendingCoordinator,
            clock = fixedClock,
            ioDispatcher = UnconfinedTestDispatcher(),
        )

        val job = launch {
            processor.process(WithdrawalIntent.Continue, currentState, ::setState)
        }
        testScheduler.advanceUntilIdle()

        job.cancel()
        testScheduler.advanceUntilIdle()

        assertFalse(fakeTransactionRepo.submitted)
    }

    @Test
    fun `cancellation during quotation fetch does not proceed to signing`() = runTest {
        val suspendingRepo = SuspendingQuotationRepository()
        val suspendingCoordinator = SuspendingCoordinator()
        processor = WithdrawalProcessor(
            quotationRepository = suspendingRepo,
            transactionRepository = fakeTransactionRepo,
            coordinator = suspendingCoordinator,
            clock = fixedClock,
            ioDispatcher = UnconfinedTestDispatcher(),
        )

        val job = launch {
            processor.process(WithdrawalIntent.Continue, currentState, ::setState)
        }
        testScheduler.advanceUntilIdle()

        job.cancel()
        testScheduler.advanceUntilIdle()

        assertNull(suspendingCoordinator.lastRequest)
        assertFalse(fakeTransactionRepo.submitted)
    }

    private class SuspendingCoordinator : SigningCoordinator {
        var lastRequest: SigningRequest? = null
        private val deferred = CompletableDeferred<SigningResult>()

        override suspend fun requestSignature(request: SigningRequest): SigningResult {
            lastRequest = request
            return deferred.await()
        }

        override val navigation: Flow<SigningNavCommand> = emptyFlow()
        override fun complete(result: SigningResult) {}
    }

    private class SuspendingQuotationRepository : QuotationRepository {
        private val deferred = CompletableDeferred<TransactionQuotation>()

        override suspend fun getQuotation(amount: String): TransactionQuotation =
            deferred.await()
    }

    private class ScriptedCoordinator(
        private val result: SigningResult,
    ) : SigningCoordinator {
        var lastRequest: SigningRequest? = null

        override suspend fun requestSignature(request: SigningRequest): SigningResult {
            lastRequest = request
            return result
        }

        override val navigation: Flow<SigningNavCommand> = emptyFlow()
        override fun complete(result: SigningResult) {}
    }

    private class FakeQuotationRepository(
        private val quotation: TransactionQuotation? = null,
        private val error: Throwable? = null,
    ) : QuotationRepository {
        override suspend fun getQuotation(amount: String): TransactionQuotation {
            error?.let { throw it }
            return quotation ?: error("No quotation configured")
        }
    }

    private class FakeTransactionRepository(
        private val error: Throwable? = null,
    ) : TransactionRepository {
        var submitted = false
        var lastQuotationId: String? = null
        var lastSignature: String? = null

        override suspend fun submit(quotationId: String, signature: String): String {
            error?.let { throw it }
            submitted = true
            lastQuotationId = quotationId
            lastSignature = signature
            return "tx-fake"
        }
    }
}
