package com.jarval.etherfi.views.withdrawal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jarval.etherfi.core.signing.model.SigningError

@Composable
fun WithdrawalScreen(
    viewModel: WithdrawalViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    WithdrawalContent(
        state = state,
        onAmountChanged = { viewModel.onIntent(WithdrawalIntent.AmountChanged(it)) },
        onContinue = { viewModel.onIntent(WithdrawalIntent.Continue) },
        onReset = { viewModel.onIntent(WithdrawalIntent.Reset) },
    )
}

@Composable
internal fun WithdrawalContent(
    state: WithdrawalState,
    onAmountChanged: (String) -> Unit,
    onContinue: () -> Unit,
    onReset: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        when {
            state.result != null -> SuccessView(
                result = state.result,
                onNewWithdrawal = onReset,
            )
            state.isSubmitting -> LoadingView("Submitting transaction...")
            state.isFetchingQuote -> LoadingView("Fetching quotation...")
            else -> InputView(
                state = state,
                onAmountChanged = onAmountChanged,
                onContinue = onContinue,
            )
        }
    }
}

@Composable
private fun InputView(
    state: WithdrawalState,
    onAmountChanged: (String) -> Unit,
    onContinue: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.height(32.dp))

        Text(
            text = "Withdrawal",
            style = MaterialTheme.typography.headlineMedium,
        )

        Spacer(modifier = Modifier.height(32.dp))

        state.error?.let { error ->
            ErrorBanner(error = error)
            Spacer(modifier = Modifier.height(16.dp))
        }

        OutlinedTextField(
            value = state.amount,
            onValueChange = onAmountChanged,
            label = { Text("Amount (ETH)") },
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
        )

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = onContinue,
            modifier = Modifier.fillMaxWidth(),
            enabled = state.amount.isNotBlank(),
        ) {
            Text("Continue")
        }
    }
}

@Composable
private fun LoadingView(message: String) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        CircularProgressIndicator(modifier = Modifier.size(48.dp))
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyLarge,
        )
    }
}

@Composable
private fun SuccessView(
    result: WithdrawalResult,
    onNewWithdrawal: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = "Transaction Submitted",
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary,
        )

        Spacer(modifier = Modifier.height(8.dp))

        if (result is WithdrawalResult.Success) {
            Text(
                text = "ID: ${result.transactionId}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(modifier = Modifier.height(32.dp))

        OutlinedButton(onClick = onNewWithdrawal) {
            Text("New Withdrawal")
        }
    }
}

@Composable
private fun ErrorBanner(error: WithdrawalError) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
        ),
    ) {
        Text(
            text = errorMessage(error),
            modifier = Modifier.padding(16.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onErrorContainer,
        )
    }
}

private fun errorMessage(error: WithdrawalError): String = when (error) {
    is WithdrawalError.QuoteFailed -> "Failed to fetch quotation: ${error.message}"
    is WithdrawalError.QuoteExpired -> "Quotation has expired. Please try again."
    is WithdrawalError.SigningFailed -> "Signing failed: ${signingErrorMessage(error.reason)}"
    is WithdrawalError.SubmitFailed -> "Failed to submit transaction: ${error.message}"
}

private fun signingErrorMessage(error: SigningError): String = when (error) {
    is SigningError.Timeout -> "timed out"
    is SigningError.Rejected -> "rejected"
    is SigningError.Expired -> "expired"
    is SigningError.AlreadyInProgress -> "another signing in progress"
    is SigningError.Network -> error.message
}
