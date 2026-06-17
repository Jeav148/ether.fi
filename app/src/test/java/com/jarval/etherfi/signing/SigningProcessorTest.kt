package com.jarval.etherfi.signing

import com.jarval.etherfi.core.signing.Signer
import com.jarval.etherfi.core.signing.SigningCoordinator
import com.jarval.etherfi.core.signing.model.OperationType
import com.jarval.etherfi.core.signing.model.SignMethod
import com.jarval.etherfi.core.signing.model.SignerResult
import com.jarval.etherfi.core.signing.model.SigningError
import com.jarval.etherfi.core.signing.model.SigningNavCommand
import com.jarval.etherfi.core.signing.model.SigningRequest
import com.jarval.etherfi.core.signing.model.SigningResult
import com.jarval.etherfi.wallet.WalletConnectionState
import com.jarval.etherfi.wallet.WalletRepository
import com.jarval.etherfi.wallet.WalletSignResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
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

@OptIn(ExperimentalCoroutinesApi::class)
class SigningProcessorTest {

    private lateinit var processor: SigningProcessor
    private lateinit var fakeCoordinator: FakeSigningCoordinator
    private lateinit var fakeWalletRepo: FakeWalletRepository

    private var currentState = SigningState()
    private val stateHistory = mutableListOf<SigningState>()

    private val request = SigningRequest(
        challenge = "test-challenge",
        operationType = OperationType.WITHDRAWAL,
    )

    private fun setState(reduce: SigningState.() -> SigningState) {
        currentState = currentState.reduce()
        stateHistory.add(currentState)
    }

    @Before
    fun setUp() {
        fakeCoordinator = FakeSigningCoordinator()
        fakeWalletRepo = FakeWalletRepository()
        currentState = SigningState()
        stateHistory.clear()
    }

    private fun createProcessor(
        signers: Map<SignMethod, Signer> = mapOf(SignMethod.MOCK to InstantSigner()),
    ): SigningProcessor = SigningProcessor(
        coordinator = fakeCoordinator,
        signers = signers,
        walletRepository = fakeWalletRepo,
        ioDispatcher = UnconfinedTestDispatcher(),
    ).also { processor = it }

    @Test
    fun `init populates request, available methods, and selects first method`() = runTest {
        createProcessor()
        processor.process(SigningIntent.Init(request), currentState, ::setState)

        assertEquals(request, currentState.request)
        assertEquals(1, currentState.availableMethods.size)
        assertEquals(SignMethod.MOCK, currentState.selectedMethod)
    }

    @Test
    fun `select method updates selectedMethod`() = runTest {
        val signers = mapOf(
            SignMethod.MOCK to InstantSigner(method = SignMethod.MOCK, displayName = "Mock"),
            SignMethod.PASSKEY to InstantSigner(method = SignMethod.PASSKEY, displayName = "Passkey"),
        )
        createProcessor(signers)
        processor.process(SigningIntent.Init(request), currentState, ::setState)

        processor.process(
            SigningIntent.SelectMethod(SignMethod.PASSKEY),
            currentState,
            ::setState,
        )

        assertEquals(SignMethod.PASSKEY, currentState.selectedMethod)
    }

    @Test
    fun `confirm sign sets isSigning then completes with Signed`() = runTest {
        val signer = ControllableSigner()
        createProcessor(mapOf(SignMethod.MOCK to signer))
        processor.process(SigningIntent.Init(request), currentState, ::setState)

        stateHistory.clear()
        val job = launch {
            processor.process(SigningIntent.ConfirmSign, currentState, ::setState)
        }
        testScheduler.advanceUntilIdle()

        assertTrue(stateHistory.any { it.isSigning })

        signer.completeWith(SignerResult.Success("the-signature"))
        job.join()

        assertFalse(currentState.isSigning)
        assertNull(currentState.error)
        assertEquals(1, fakeCoordinator.completedResults.size)

        val result = fakeCoordinator.completedResults.first()
        assertTrue(result is SigningResult.Signed)
        assertEquals("the-signature", (result as SigningResult.Signed).signature)
        assertEquals(SignMethod.MOCK, result.method)
    }

    @Test
    fun `signer error produces error state without calling complete`() = runTest {
        val signer = ControllableSigner()
        createProcessor(mapOf(SignMethod.MOCK to signer))
        processor.process(SigningIntent.Init(request), currentState, ::setState)

        val job = launch {
            processor.process(SigningIntent.ConfirmSign, currentState, ::setState)
        }

        signer.completeWith(SignerResult.Error(SigningError.Network("connection lost")))
        job.join()

        assertFalse(currentState.isSigning)
        assertEquals(SigningError.Network("connection lost"), currentState.error)
        assertTrue(fakeCoordinator.completedResults.isEmpty())
    }

    @Test
    fun `retry after error clears error and re-signs`() = runTest {
        createProcessor(
            mapOf(SignMethod.MOCK to InstantSigner(result = SignerResult.Success("retry-sig"))),
        )
        processor.process(SigningIntent.Init(request), currentState, ::setState)

        currentState = currentState.copy(error = SigningError.Timeout)

        processor.process(SigningIntent.Retry, currentState, ::setState)

        assertFalse(currentState.isSigning)
        assertNull(currentState.error)
        assertEquals(1, fakeCoordinator.completedResults.size)
        assertTrue(fakeCoordinator.completedResults.first() is SigningResult.Signed)
    }

    @Test
    fun `cancel completes coordinator with Cancelled`() = runTest {
        createProcessor()
        processor.process(SigningIntent.Init(request), currentState, ::setState)

        processor.process(SigningIntent.Cancel, currentState, ::setState)

        assertEquals(1, fakeCoordinator.completedResults.size)
        assertEquals(SigningResult.Cancelled, fakeCoordinator.completedResults.first())
    }

    @Test
    fun `confirm sign with no selected method is a no-op`() = runTest {
        createProcessor()
        processor.process(SigningIntent.ConfirmSign, currentState, ::setState)

        assertTrue(fakeCoordinator.completedResults.isEmpty())
        assertFalse(currentState.isSigning)
    }

    @Test
    fun `confirm with EOA selected and wallet disconnected triggers connect`() = runTest {
        val eoaSigner = InstantSigner(
            method = SignMethod.EOA,
            displayName = "EOA Wallet",
            result = SignerResult.Success("eoa-sig"),
        )
        createProcessor(mapOf(SignMethod.EOA to eoaSigner))
        processor.process(SigningIntent.Init(request), currentState, ::setState)

        processor.process(
            SigningIntent.SelectMethod(SignMethod.EOA),
            currentState,
            ::setState,
        )

        processor.process(SigningIntent.ConfirmSign, currentState, ::setState)

        assertTrue(fakeWalletRepo.connectCalled)
        assertTrue(fakeCoordinator.completedResults.isEmpty())
    }

    @Test
    fun `confirm with EOA selected and wallet connected proceeds to sign`() = runTest {
        fakeWalletRepo.setState(WalletConnectionState.Connected("0xABC"))
        val eoaSigner = InstantSigner(
            method = SignMethod.EOA,
            displayName = "EOA Wallet",
            result = SignerResult.Success("eoa-sig"),
        )
        createProcessor(mapOf(SignMethod.EOA to eoaSigner))
        processor.process(SigningIntent.Init(request), currentState, ::setState)
        processor.process(
            SigningIntent.SelectMethod(SignMethod.EOA),
            currentState,
            ::setState,
        )

        processor.process(SigningIntent.ConfirmSign, currentState, ::setState)

        assertEquals(1, fakeCoordinator.completedResults.size)
        val result = fakeCoordinator.completedResults.first() as SigningResult.Signed
        assertEquals("eoa-sig", result.signature)
        assertEquals(SignMethod.EOA, result.method)
    }

    @Test
    fun `wallet state changed updates walletState and EOA display name`() = runTest {
        val eoaSigner = InstantSigner(
            method = SignMethod.EOA,
            displayName = "EOA Wallet",
        )
        createProcessor(mapOf(SignMethod.MOCK to InstantSigner(), SignMethod.EOA to eoaSigner))
        processor.process(SigningIntent.Init(request), currentState, ::setState)

        processor.process(
            SigningIntent.WalletStateChanged(
                WalletConnectionState.Connected("0x742d35Cc6634C0532925a3b844Bc9e7595f2bD18"),
            ),
            currentState,
            ::setState,
        )

        assertEquals(
            WalletConnectionState.Connected("0x742d35Cc6634C0532925a3b844Bc9e7595f2bD18"),
            currentState.walletState,
        )
        // EOA method display name should show truncated address
        val eoaMethod = currentState.availableMethods.first { it.method == SignMethod.EOA }
        assertTrue(eoaMethod.displayName.contains("0x742d"))
        assertTrue(eoaMethod.displayName.contains("bD18"))
    }

    @Test
    fun `wallet state changed to disconnected shows Connect Wallet`() = runTest {
        val eoaSigner = InstantSigner(method = SignMethod.EOA, displayName = "EOA Wallet")
        createProcessor(mapOf(SignMethod.EOA to eoaSigner))

        // Start connected
        fakeWalletRepo.setState(WalletConnectionState.Connected("0xABC"))
        processor.process(SigningIntent.Init(request), currentState, ::setState)

        // Disconnect
        processor.process(
            SigningIntent.WalletStateChanged(WalletConnectionState.Disconnected),
            currentState,
            ::setState,
        )

        val eoaMethod = currentState.availableMethods.first { it.method == SignMethod.EOA }
        assertEquals("Connect Wallet", eoaMethod.displayName)
        assertFalse(currentState.isConnectingWallet)
    }

    @Test
    fun `wallet state connecting sets isConnectingWallet`() = runTest {
        createProcessor()
        processor.process(
            SigningIntent.WalletStateChanged(WalletConnectionState.Connecting),
            currentState,
            ::setState,
        )

        assertTrue(currentState.isConnectingWallet)
    }

    @Test
    fun `connect wallet intent calls repository connect`() = runTest {
        createProcessor()
        processor.process(SigningIntent.ConnectWallet, currentState, ::setState)

        assertTrue(fakeWalletRepo.connectCalled)
    }

    @Test
    fun `disconnect wallet intent calls repository disconnect`() = runTest {
        fakeWalletRepo.setState(WalletConnectionState.Connected("0xABC"))
        createProcessor()

        processor.process(SigningIntent.DisconnectWallet, currentState, ::setState)

        assertTrue(fakeWalletRepo.disconnectCalled)
    }

    private class FakeSigningCoordinator : SigningCoordinator {
        val completedResults = mutableListOf<SigningResult>()

        override suspend fun requestSignature(request: SigningRequest): SigningResult {
            error("Not expected in processor tests")
        }

        override val navigation: Flow<SigningNavCommand> = emptyFlow()

        override fun complete(result: SigningResult) {
            completedResults.add(result)
        }
    }

    private class FakeWalletRepository : WalletRepository {
        private val _state = MutableStateFlow<WalletConnectionState>(
            WalletConnectionState.Disconnected,
        )
        override val connectionState: StateFlow<WalletConnectionState> = _state
        var connectCalled = false
        var disconnectCalled = false

        fun setState(state: WalletConnectionState) {
            _state.value = state
        }

        override suspend fun connect() {
            connectCalled = true
            _state.value = WalletConnectionState.Connected("0xStub")
        }

        override suspend fun disconnect() {
            disconnectCalled = true
            _state.value = WalletConnectionState.Disconnected
        }

        override suspend fun signMessage(message: String): WalletSignResult =
            WalletSignResult.Approved("fake-sig")
    }

    private class InstantSigner(
        override val method: SignMethod = SignMethod.MOCK,
        override val displayName: String = "Test",
        private val result: SignerResult = SignerResult.Success("instant-sig"),
    ) : Signer {
        override suspend fun sign(challenge: String) = result
    }

    private class ControllableSigner(
        override val method: SignMethod = SignMethod.MOCK,
        override val displayName: String = "Test",
    ) : Signer {
        private var deferred = CompletableDeferred<SignerResult>()

        override suspend fun sign(challenge: String): SignerResult = deferred.await()

        fun completeWith(result: SignerResult) {
            deferred.complete(result)
        }
    }
}
