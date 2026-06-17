package com.jarval.etherfi.signing.signers

import com.jarval.etherfi.core.signing.model.SignMethod
import com.jarval.etherfi.core.signing.model.SignerResult
import com.jarval.etherfi.core.signing.model.SigningError
import com.jarval.etherfi.wallet.WalletConnectionState
import com.jarval.etherfi.wallet.WalletRepository
import com.jarval.etherfi.wallet.WalletSignResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class EoaSignerTest {

    private lateinit var fakeWalletRepo: FakeWalletRepository
    private lateinit var signer: EoaSigner

    @Before
    fun setUp() {
        fakeWalletRepo = FakeWalletRepository()
        signer = EoaSigner(fakeWalletRepo)
    }

    @Test
    fun `method is EOA`() {
        assertEquals(SignMethod.EOA, signer.method)
    }

    @Test
    fun `sign while disconnected returns Network error`() = runTest {
        fakeWalletRepo.setState(WalletConnectionState.Disconnected)

        val result = signer.sign("challenge")

        assertTrue(result is SignerResult.Error)
        assertTrue((result as SignerResult.Error).error is SigningError.Network)
    }

    @Test
    fun `sign while connecting returns Network error`() = runTest {
        fakeWalletRepo.setState(WalletConnectionState.Connecting)

        val result = signer.sign("challenge")

        assertTrue(result is SignerResult.Error)
        assertTrue((result as SignerResult.Error).error is SigningError.Network)
    }

    @Test
    fun `approved wallet response returns Success with signature`() = runTest {
        fakeWalletRepo.setState(WalletConnectionState.Connected("0xABC"))
        fakeWalletRepo.signResult = WalletSignResult.Approved("wallet-sig-123")

        val result = signer.sign("challenge")

        assertEquals(SignerResult.Success("wallet-sig-123"), result)
    }

    @Test
    fun `rejected wallet response returns Rejected error`() = runTest {
        fakeWalletRepo.setState(WalletConnectionState.Connected("0xABC"))
        fakeWalletRepo.signResult = WalletSignResult.Rejected

        val result = signer.sign("challenge")

        assertEquals(SignerResult.Error(SigningError.Rejected), result)
    }

    @Test
    fun `timed out wallet response returns Timeout error`() = runTest {
        fakeWalletRepo.setState(WalletConnectionState.Connected("0xABC"))
        fakeWalletRepo.signResult = WalletSignResult.TimedOut

        val result = signer.sign("challenge")

        assertEquals(SignerResult.Error(SigningError.Timeout), result)
    }

    @Test
    fun `failed wallet response returns Network error with message`() = runTest {
        fakeWalletRepo.setState(WalletConnectionState.Connected("0xABC"))
        fakeWalletRepo.signResult = WalletSignResult.Failed("RPC error")

        val result = signer.sign("challenge")

        assertEquals(SignerResult.Error(SigningError.Network("RPC error")), result)
    }

    private class FakeWalletRepository : WalletRepository {
        private val _state = MutableStateFlow<WalletConnectionState>(
            WalletConnectionState.Disconnected,
        )
        override val connectionState: StateFlow<WalletConnectionState> = _state
        var signResult: WalletSignResult = WalletSignResult.Approved("default-sig")

        fun setState(state: WalletConnectionState) {
            _state.value = state
        }

        override suspend fun connect() {
            _state.value = WalletConnectionState.Connected("0xStub")
        }

        override suspend fun disconnect() {
            _state.value = WalletConnectionState.Disconnected
        }

        override suspend fun signMessage(message: String): WalletSignResult = signResult
    }
}
