package com.jarval.etherfi.wallet.internal

import com.jarval.etherfi.di.IoDispatcher
import com.jarval.etherfi.wallet.WalletConnectionState
import com.jarval.etherfi.wallet.WalletRepository
import com.jarval.etherfi.wallet.WalletSignResult
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

// Stub: replace with real Reown AppKit implementation once projectId and BOM are supplied.
@Singleton
class StubWalletRepository @Inject constructor(
    private val preferences: WalletPreferences,
    @IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : WalletRepository {

    private val _connectionState = MutableStateFlow<WalletConnectionState>(
        WalletConnectionState.Disconnected,
    )
    override val connectionState: StateFlow<WalletConnectionState> =
        _connectionState.asStateFlow()

    private val scope = CoroutineScope(SupervisorJob() + ioDispatcher)

    init {
        scope.launch { restoreSession() }
    }

    override suspend fun connect() {
        _connectionState.value = WalletConnectionState.Connecting
        withContext(ioDispatcher) {
            delay(CONNECTION_DELAY_MS)
            preferences.saveAddress(STUB_ADDRESS)
        }
        _connectionState.value = WalletConnectionState.Connected(STUB_ADDRESS)
    }

    override suspend fun disconnect() {
        withContext(ioDispatcher) { preferences.clear() }
        _connectionState.value = WalletConnectionState.Disconnected
    }

    override suspend fun signMessage(message: String): WalletSignResult =
        withContext(ioDispatcher) {
            delay(SIGNING_DELAY_MS)
            WalletSignResult.Approved(
                "0xeoa-sig-${message.take(8)}-${System.currentTimeMillis()}",
            )
        }

    private suspend fun restoreSession() {
        val address = preferences.savedAddress.first()
        if (address != null) {
            _connectionState.value = WalletConnectionState.Connected(address)
        }
    }

    private companion object {
        const val STUB_ADDRESS = "0x742d35Cc6634C0532925a3b844Bc9e7595f2bD18"
        const val CONNECTION_DELAY_MS = 1_500L
        const val SIGNING_DELAY_MS = 2_000L
    }
}
