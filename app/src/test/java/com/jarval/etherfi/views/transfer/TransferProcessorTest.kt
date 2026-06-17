package com.jarval.etherfi.views.transfer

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
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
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
class TransferProcessorTest {

    private lateinit var processor: TransferProcessor
    private lateinit var fakeCoordinator: ScriptedCoordinator
    private lateinit var fakeQuotationRepo: FakeQuotationRepository
    private lateinit var fakeTransactionRepo: FakeTransactionRepository

    private var currentState = TransferState()
    private val stateHistory = mutableListOf<TransferState>()

    private val fixedClock: Clock = Clock.fixed(
        Instant.ofEpochMilli(1_000_000L),
        ZoneOffset.UTC,
    )

    private val validQuotation = TransactionQuotation(
        id = "quote-456",
        amount = "2.0",
        fee = "0.002",
        challenge = "transfer-challenge",
        expiresAt = 2_000_000L,
    )

    private fun setState(reduce: TransferState.() -> TransferState) {
        currentState = currentState.reduce()
        stateHistory.add(currentState)
    }

    @Before
    fun setUp() {
        currentState = TransferState(recipient = "0xRecipient", amount = "2.0")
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
        processor = TransferProcessor(
            quotationRepository = fakeQuotationRepo,
            transactionRepository = fakeTransactionRepo,
            coordinator = fakeCoordinator,
            clock = clock,
            ioDispatcher = UnconfinedTestDispatcher(),
        )
    }

    @Test
    fun `continue with signed result fetches quote, signs, submits, and succeeds`() = runTest {
        createProcessor(signingResult = SigningResult.Signed("sig-xyz", SignMethod.MOCK))

        processor.process(TransferIntent.Continue, currentState, ::setState)

        assertFalse(currentState.isFetchingQuote)
        assertEquals(validQuotation, currentState.quotation)

        assertEquals(
            SigningRequest(validQuotation.challenge, OperationType.TRANSFER),
            fakeCoordinator.lastRequest,
        )

        assertTrue(fakeTransactionRepo.submitted)
        assertEquals(validQuotation.id, fakeTransactionRepo.lastQuotationId)
        assertEquals("sig-xyz", fakeTransactionRepo.lastSignature)

        assertFalse(currentState.isSubmitting)
        assertTrue(currentState.result is TransferResult.Success)
        assertNull(currentState.error)
    }

    @Test
    fun `signing request uses OperationType TRANSFER`() = runTest {
        createProcessor(signingResult = SigningResult.Signed("sig", SignMethod.MOCK))

        processor.process(TransferIntent.Continue, currentState, ::setState)

        assertEquals(OperationType.TRANSFER, fakeCoordinator.lastRequest?.operationType)
    }

    @Test
    fun `continue with cancelled signing clears quotation`() = runTest {
        createProcessor(signingResult = SigningResult.Cancelled)

        processor.process(TransferIntent.Continue, currentState, ::setState)

        assertNull(currentState.quotation)
        assertNull(currentState.result)
        assertNull(currentState.error)
        assertFalse(fakeTransactionRepo.submitted)
    }

    @Test
    fun `continue with failed signing sets error`() = runTest {
        createProcessor(signingResult = SigningResult.Failed(SigningError.Timeout))

        processor.process(TransferIntent.Continue, currentState, ::setState)

        assertEquals(TransferError.SigningFailed(SigningError.Timeout), currentState.error)
        assertNull(currentState.result)
        assertFalse(fakeTransactionRepo.submitted)
    }

    @Test
    fun `continue with expired quotation sets QuoteExpired error`() = runTest {
        val expiredQuotation = validQuotation.copy(expiresAt = 500_000L)
        fakeQuotationRepo = FakeQuotationRepository(expiredQuotation)
        createProcessor()

        processor.process(TransferIntent.Continue, currentState, ::setState)

        assertEquals(TransferError.QuoteExpired, currentState.error)
        assertNull(fakeCoordinator.lastRequest)
        assertFalse(fakeTransactionRepo.submitted)
    }

    @Test
    fun `continue with quotation fetch error sets QuoteFailed`() = runTest {
        fakeQuotationRepo = FakeQuotationRepository(error = RuntimeException("timeout"))
        createProcessor()

        processor.process(TransferIntent.Continue, currentState, ::setState)

        assertTrue(currentState.error is TransferError.QuoteFailed)
        assertFalse(currentState.isFetchingQuote)
    }

    @Test
    fun `submit failure sets SubmitFailed error`() = runTest {
        fakeTransactionRepo = FakeTransactionRepository(error = RuntimeException("server error"))
        createProcessor(signingResult = SigningResult.Signed("sig", SignMethod.MOCK))

        processor.process(TransferIntent.Continue, currentState, ::setState)

        assertTrue(currentState.error is TransferError.SubmitFailed)
        assertFalse(currentState.isSubmitting)
        assertNull(currentState.result)
    }

    @Test
    fun `continue with blank amount is a no-op`() = runTest {
        createProcessor()
        currentState = TransferState(recipient = "0xAbc", amount = "")

        processor.process(TransferIntent.Continue, currentState, ::setState)

        assertTrue(stateHistory.isEmpty())
    }

    @Test
    fun `continue with blank recipient is a no-op`() = runTest {
        createProcessor()
        currentState = TransferState(recipient = "", amount = "1.0")

        processor.process(TransferIntent.Continue, currentState, ::setState)

        assertTrue(stateHistory.isEmpty())
    }

    @Test
    fun `recipient changed updates recipient`() = runTest {
        createProcessor()
        processor.process(
            TransferIntent.RecipientChanged("0xNew"),
            currentState,
            ::setState,
        )

        assertEquals("0xNew", currentState.recipient)
    }

    @Test
    fun `amount changed updates amount`() = runTest {
        createProcessor()
        processor.process(
            TransferIntent.AmountChanged("3.5"),
            currentState,
            ::setState,
        )

        assertEquals("3.5", currentState.amount)
    }

    @Test
    fun `reset returns to initial state`() = runTest {
        createProcessor()
        currentState = TransferState(
            recipient = "0xAbc",
            amount = "5.0",
            result = TransferResult.Success("tx-123"),
        )

        processor.process(TransferIntent.Reset, currentState, ::setState)

        assertEquals(TransferState(), currentState)
    }

    @Test
    fun `continue shows loading states during happy path`() = runTest {
        createProcessor(signingResult = SigningResult.Signed("sig", SignMethod.MOCK))

        processor.process(TransferIntent.Continue, currentState, ::setState)

        assertTrue(stateHistory.any { it.isFetchingQuote })
        assertTrue(stateHistory.any { it.isSubmitting })
        assertFalse(currentState.isFetchingQuote)
        assertFalse(currentState.isSubmitting)
    }

    @Test
    fun `cancellation during signing does not call submit`() = runTest {
        val suspendingCoordinator = SuspendingCoordinator()
        processor = TransferProcessor(
            quotationRepository = fakeQuotationRepo,
            transactionRepository = fakeTransactionRepo,
            coordinator = suspendingCoordinator,
            clock = fixedClock,
            ioDispatcher = UnconfinedTestDispatcher(),
        )

        val job = launch {
            processor.process(TransferIntent.Continue, currentState, ::setState)
        }
        testScheduler.advanceUntilIdle()

        job.cancel()
        testScheduler.advanceUntilIdle()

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
