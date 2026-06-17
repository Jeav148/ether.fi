package com.jarval.etherfi.views.transfer

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.jarval.etherfi.ui.theme.EtherfiTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class TransferContentTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun inputView_showsFieldsAndContinueButton() {
        composeRule.setContent {
            EtherfiTheme {
                TransferContent(
                    state = TransferState(),
                    onRecipientChanged = {},
                    onAmountChanged = {},
                    onContinue = {},
                    onReset = {},
                )
            }
        }

        composeRule.onNodeWithText("Transfer").assertIsDisplayed()
        composeRule.onNodeWithText("Recipient address").assertIsDisplayed()
        composeRule.onNodeWithText("Amount (ETH)").assertIsDisplayed()
        composeRule.onNodeWithText("Continue").assertIsDisplayed()
        composeRule.onNodeWithText("Continue").assertIsNotEnabled()
    }

    @Test
    fun continueButton_enabledWhenBothFieldsFilled() {
        composeRule.setContent {
            EtherfiTheme {
                TransferContent(
                    state = TransferState(recipient = "0xAbc", amount = "1.0"),
                    onRecipientChanged = {},
                    onAmountChanged = {},
                    onContinue = {},
                    onReset = {},
                )
            }
        }

        composeRule.onNodeWithText("Continue").assertIsEnabled()
    }

    @Test
    fun continueButton_disabledWhenOnlyRecipient() {
        composeRule.setContent {
            EtherfiTheme {
                TransferContent(
                    state = TransferState(recipient = "0xAbc", amount = ""),
                    onRecipientChanged = {},
                    onAmountChanged = {},
                    onContinue = {},
                    onReset = {},
                )
            }
        }

        composeRule.onNodeWithText("Continue").assertIsNotEnabled()
    }

    @Test
    fun continueButton_firesCallback() {
        var clicked = false
        composeRule.setContent {
            EtherfiTheme {
                TransferContent(
                    state = TransferState(recipient = "0xAbc", amount = "1.0"),
                    onRecipientChanged = {},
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
    fun fetchingQuote_showsLoadingView() {
        composeRule.setContent {
            EtherfiTheme {
                TransferContent(
                    state = TransferState(isFetchingQuote = true),
                    onRecipientChanged = {},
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
                TransferContent(
                    state = TransferState(isSubmitting = true),
                    onRecipientChanged = {},
                    onAmountChanged = {},
                    onContinue = {},
                    onReset = {},
                )
            }
        }

        composeRule.onNodeWithText("Submitting transfer...").assertIsDisplayed()
    }

    @Test
    fun success_showsTransactionIdAndNewTransferButton() {
        var resetClicked = false
        composeRule.setContent {
            EtherfiTheme {
                TransferContent(
                    state = TransferState(result = TransferResult.Success("tx-xyz789")),
                    onRecipientChanged = {},
                    onAmountChanged = {},
                    onContinue = {},
                    onReset = { resetClicked = true },
                )
            }
        }

        composeRule.onNodeWithText("Transfer Submitted").assertIsDisplayed()
        composeRule.onNodeWithText("ID: tx-xyz789").assertIsDisplayed()
        composeRule.onNodeWithText("New Transfer").assertIsDisplayed()
        composeRule.onNodeWithText("New Transfer").performClick()
        assertTrue(resetClicked)
    }

    @Test
    fun error_showsErrorBanner() {
        composeRule.setContent {
            EtherfiTheme {
                TransferContent(
                    state = TransferState(
                        error = TransferError.QuoteFailed("timeout"),
                    ),
                    onRecipientChanged = {},
                    onAmountChanged = {},
                    onContinue = {},
                    onReset = {},
                )
            }
        }

        composeRule.onNodeWithText("Failed to fetch quotation: timeout").assertIsDisplayed()
    }
}
