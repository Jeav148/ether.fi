package com.jarval.etherfi.views.transfer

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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jarval.etherfi.R
import com.jarval.etherfi.core.signing.model.SigningError

@Composable
fun TransferScreen(
    viewModel: TransferViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    TransferContent(
        state = state,
        onRecipientChanged = { viewModel.onIntent(TransferIntent.RecipientChanged(it)) },
        onAmountChanged = { viewModel.onIntent(TransferIntent.AmountChanged(it)) },
        onContinue = { viewModel.onIntent(TransferIntent.Continue) },
        onReset = { viewModel.onIntent(TransferIntent.Reset) },
    )
}

@Composable
internal fun TransferContent(
    state: TransferState,
    onRecipientChanged: (String) -> Unit,
    onAmountChanged: (String) -> Unit,
    onContinue: () -> Unit,
    onReset: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        when {
            state.result != null -> SuccessView(result = state.result, onReset = onReset)
            state.isSubmitting -> LoadingView(stringResource(R.string.transfer_submitting))
            state.isFetchingQuote -> LoadingView(stringResource(R.string.fetching_quotation))
            else -> InputView(
                state = state,
                onRecipientChanged = onRecipientChanged,
                onAmountChanged = onAmountChanged,
                onContinue = onContinue,
            )
        }
    }
}

@Composable
private fun InputView(
    state: TransferState,
    onRecipientChanged: (String) -> Unit,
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

        Text(text = stringResource(R.string.transfer_title), style = MaterialTheme.typography.headlineMedium)

        Spacer(modifier = Modifier.height(32.dp))

        state.error?.let { error ->
            ErrorBanner(error = error)
            Spacer(modifier = Modifier.height(16.dp))
        }

        OutlinedTextField(
            value = state.recipient,
            onValueChange = onRecipientChanged,
            label = { Text(stringResource(R.string.transfer_recipient_label)) },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
        )

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = state.amount,
            onValueChange = onAmountChanged,
            label = { Text(stringResource(R.string.amount_eth_label)) },
            modifier = Modifier.fillMaxWidth(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
        )

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = onContinue,
            modifier = Modifier.fillMaxWidth(),
            enabled = state.recipient.isNotBlank() && state.amount.isNotBlank(),
        ) {
            Text(stringResource(R.string.action_continue))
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
        Text(text = message, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun SuccessView(result: TransferResult, onReset: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.transfer_submitted),
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.height(8.dp))
        if (result is TransferResult.Success) {
            Text(
                text = stringResource(R.string.transaction_id, result.transactionId),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.height(32.dp))
        OutlinedButton(onClick = onReset) { Text(stringResource(R.string.transfer_new)) }
    }
}

@Composable
private fun ErrorBanner(error: TransferError) {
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

@Composable
private fun errorMessage(error: TransferError): String = when (error) {
    is TransferError.QuoteFailed -> stringResource(R.string.error_quote_failed, error.message)
    is TransferError.QuoteExpired -> stringResource(R.string.error_quote_expired)
    is TransferError.SigningFailed ->
        stringResource(R.string.error_signing_failed, signingErrorMessage(error.reason))
    is TransferError.SubmitFailed ->
        stringResource(R.string.error_submit_transfer_failed, error.message)
}

@Composable
private fun signingErrorMessage(error: SigningError): String = when (error) {
    is SigningError.Timeout -> stringResource(R.string.signing_error_timed_out)
    is SigningError.Rejected -> stringResource(R.string.signing_error_rejected)
    is SigningError.Expired -> stringResource(R.string.signing_error_expired)
    is SigningError.AlreadyInProgress -> stringResource(R.string.signing_error_in_progress)
    is SigningError.Network -> error.message
}
