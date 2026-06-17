package com.jarval.etherfi.views.withdrawal

sealed interface WithdrawalIntent {
    data class AmountChanged(val amount: String) : WithdrawalIntent
    data object Continue : WithdrawalIntent
    data object Reset : WithdrawalIntent
}
