package com.jarval.etherfi.signing

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.jarval.etherfi.core.signing.model.SigningRequest
import com.jarval.etherfi.mvi.MviViewModel
import com.jarval.etherfi.navigation.SigningScreen
import com.jarval.etherfi.wallet.WalletRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SigningViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val processor: SigningProcessor,
    walletRepository: WalletRepository,
) : MviViewModel<SigningState, SigningIntent, SigningEffect>(SigningState()) {

    init {
        val route = savedStateHandle.toRoute<SigningScreen>()
        onIntent(SigningIntent.Init(SigningRequest(route.challenge, route.operationType)))

        viewModelScope.launch {
            walletRepository.connectionState.collect { state ->
                onIntent(SigningIntent.WalletStateChanged(state))
            }
        }
    }

    override suspend fun processIntent(intent: SigningIntent) {
        processor.process(intent, currentState, ::setState)
    }
}
