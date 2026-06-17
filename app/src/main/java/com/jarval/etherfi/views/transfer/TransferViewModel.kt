package com.jarval.etherfi.views.transfer

import androidx.lifecycle.SavedStateHandle
import com.jarval.etherfi.mvi.MviViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject

@HiltViewModel
class TransferViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    private val processor: TransferProcessor,
) : MviViewModel<TransferState, TransferIntent, TransferEffect>(
    TransferState(
        recipient = savedStateHandle.get<String>(KEY_RECIPIENT).orEmpty(),
        amount = savedStateHandle.get<String>(KEY_AMOUNT).orEmpty(),
    ),
) {

    override suspend fun processIntent(intent: TransferIntent) {
        processor.process(intent, currentState, ::setState)
        when (intent) {
            is TransferIntent.RecipientChanged -> savedStateHandle[KEY_RECIPIENT] = currentState.recipient
            is TransferIntent.AmountChanged -> savedStateHandle[KEY_AMOUNT] = currentState.amount
            is TransferIntent.Reset -> {
                savedStateHandle[KEY_RECIPIENT] = ""
                savedStateHandle[KEY_AMOUNT] = ""
            }
            else -> Unit
        }
    }

    private companion object {
        const val KEY_RECIPIENT = "recipient"
        const val KEY_AMOUNT = "amount"
    }
}
