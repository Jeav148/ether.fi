package com.jarval.etherfi.views.withdrawal

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.jarval.etherfi.ui.theme.EtherfiTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class WithdrawalContentTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun inputView_showsAmountFieldAndContinueButton() {
        composeRule.setContent {
            EtherfiTheme {
                WithdrawalContent(
                    state = WithdrawalState(),
                    onAmountChanged = {},
                    onContinue = {},
                    onReset = {},
                )
            }
        }

        composeRule.onNodeWithText("Withdrawal").assertIsDisplayed()
        composeRule.onNodeWithText("Amount (ETH)").assertIsDisplayed()
        composeRule.onNodeWithText("Continue").assertIsDisplayed()
        composeRule.onNodeWithText("Continue").assertIsNotEnabled()
    }

    @Test
    fun continueButton_enabledWhenAmountEntered() {
        composeRule.setContent {
            EtherfiTheme {
                WithdrawalContent(
                    state = WithdrawalState(amount = "1.5"),
                    onAmountChanged = {},
                    onContinue = {},
                    onReset = {},
                )
            }
        }

        composeRule.onNodeWithText("Continue").assertIsEnabled()
    }

    @Test
    fun continueButton_firesCallback() {
        var clicked = false
        composeRule.setContent {
            EtherfiTheme {
                WithdrawalContent(
                    state = WithdrawalState(amount = "1.5"),
                    onAmountChanged = {},
                    onContinue = { clicked = true },
                    onReset = {},
                )
            }
        }

        composeRule.onNodeWithText("Continue").performClick()
        assertTrue(clicked)
    }

    @Test
    fun amountField_firesOnAmountChanged() {
        var captured = ""
        composeRule.setContent {
            EtherfiTheme {
                WithdrawalContent(
                    state = WithdrawalState(),
                    onAmountChanged = { captured = it },
                    onContinue = {},
                    onReset = {},
                )
            }
        }

        composeRule.onNodeWithText("Amount (ETH)").performTextInput("2.0")
        assertEquals("2.0", captured)
    }

    @Test
    fun fetchingQuote_showsLoadingView() {
        composeRule.setContent {
            EtherfiTheme {
                WithdrawalContent(
                    state = WithdrawalState(isFetchingQuote = true),
                    onAmountChanged = {},
                    onContinue = {},
                    onReset = {},
                )
            }
        }

        composeRule.onNodeWithText("Fetching quotation...").assertIsDisplayed()
    }

    @Test
    fun submitting_showsLoadingView() {
        composeRule.setContent {
            EtherfiTheme {
                WithdrawalContent(
                    state = WithdrawalState(isSubmitting = true),
                    onAmountChanged = {},
                    onContinue = {},
                    onReset = {},
                )
            }
        }

        composeRule.onNodeWithText("Submitting transaction...").assertIsDisplayed()
    }

    @Test
    fun success_showsTransactionIdAndNewWithdrawalButton() {
        var resetClicked = false
        composeRule.setContent {
            EtherfiTheme {
                WithdrawalContent(
                    state = WithdrawalState(result = WithdrawalResult.Success("tx-abc123")),
                    onAmountChanged = {},
                    onContinue = {},
                    onReset = { resetClicked = true },
                )
            }
        }

        composeRule.onNodeWithText("Transaction Submitted").assertIsDisplayed()
        composeRule.onNodeWithText("ID: tx-abc123").assertIsDisplayed()
        composeRule.onNodeWithText("New Withdrawal").assertIsDisplayed()
        composeRule.onNodeWithText("New Withdrawal").performClick()
        assertTrue(resetClicked)
    }

    @Test
    fun error_showsErrorBanner() {
        composeRule.setContent {
            EtherfiTheme {
                WithdrawalContent(
                    state = WithdrawalState(
                        error = WithdrawalError.QuoteFailed("server error"),
                    ),
                    onAmountChanged = {},
                    onContinue = {},
                    onReset = {},
                )
            }
        }

        composeRule.onNodeWithText("Failed to fetch quotation: server error").assertIsDisplayed()
    }
}
