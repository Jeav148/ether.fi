package com.jarval.etherfi.views.withdrawal

import androidx.lifecycle.SavedStateHandle
import com.jarval.etherfi.mvi.MviViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class WithdrawalViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val processor: WithdrawalProcessor,
) : MviViewModel<WithdrawalState, WithdrawalIntent, WithdrawalEffect>(
    WithdrawalState(amount = savedStateHandle.get<String>(KEY_AMOUNT).orEmpty()),
) {

    override suspend fun processIntent(intent: WithdrawalIntent) {
        processor.process(intent, currentState, ::setState)
        if (intent is WithdrawalIntent.AmountChanged || intent is WithdrawalIntent.Reset) {
            savedStateHandle[KEY_AMOUNT] = currentState.amount
        }
    }

    private companion object {
        const val KEY_AMOUNT = "amount"
    }
}
