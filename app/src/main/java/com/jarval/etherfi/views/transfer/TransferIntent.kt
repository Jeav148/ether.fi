package com.jarval.etherfi.views.transfer

sealed interface TransferIntent {
    data class RecipientChanged(val recipient: String) : TransferIntent
    data class AmountChanged(val amount: String) : TransferIntent
    data object Continue : TransferIntent
    data object Reset : TransferIntent
}
