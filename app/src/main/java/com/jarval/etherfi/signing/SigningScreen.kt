package com.jarval.etherfi.signing

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.jarval.etherfi.R
import com.jarval.etherfi.core.signing.model.SignMethod
import com.jarval.etherfi.core.signing.model.SigningError
import com.jarval.etherfi.wallet.WalletConnectionState

@Composable
fun SigningScreen(
    viewModel: SigningViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    BackHandler {
        viewModel.onIntent(SigningIntent.Cancel)
    }

    SigningContent(
        state = state,
        onSelectMethod = { viewModel.onIntent(SigningIntent.SelectMethod(it)) },
        onConfirmSign = { viewModel.onIntent(SigningIntent.ConfirmSign) },
        onRetry = { viewModel.onIntent(SigningIntent.Retry) },
        onConnectWallet = { viewModel.onIntent(SigningIntent.ConnectWallet) },
        onDisconnectWallet = { viewModel.onIntent(SigningIntent.DisconnectWallet) },
    )
}

@Composable
private fun SigningContent(
    state: SigningState,
    onSelectMethod: (SignMethod) -> Unit,
    onConfirmSign: () -> Unit,
    onRetry: () -> Unit,
    onConnectWallet: () -> Unit,
    onDisconnectWallet: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.height(32.dp))

            Text(
                text = stringResource(R.string.signing_title),
                style = MaterialTheme.typography.headlineMedium,
            )

            Spacer(modifier = Modifier.height(8.dp))

            state.request?.operationType?.let { type ->
                Text(
                    text = type.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            Text(
                text = stringResource(R.string.signing_select_method),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            Spacer(modifier = Modifier.height(12.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                state.availableMethods.forEach { method ->
                    MethodCard(
                        method = method,
                        isSelected = method.method == state.selectedMethod,
                        enabled = !state.isSigning && !state.isConnectingWallet,
                        isEoa = method.method == SignMethod.EOA,
                        walletState = state.walletState,
                        onClick = { onSelectMethod(method.method) },
                    )
                }
            }

            WalletControls(
                walletState = state.walletState,
                selectedMethod = state.selectedMethod,
                isConnecting = state.isConnectingWallet,
                onConnect = onConnectWallet,
                onDisconnect = onDisconnectWallet,
            )

            Spacer(modifier = Modifier.height(24.dp))

            state.error?.let { error ->
                ErrorBanner(
                    error = error,
                    onRetry = onRetry,
                )
                Spacer(modifier = Modifier.height(16.dp))
            }

            Spacer(modifier = Modifier.weight(1f))

            SignButton(
                state = state,
                onConfirmSign = onConfirmSign,
            )

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun WalletControls(
    walletState: WalletConnectionState,
    selectedMethod: SignMethod?,
    isConnecting: Boolean,
    onConnect: () -> Unit,
    onDisconnect: () -> Unit,
) {
    if (selectedMethod != SignMethod.EOA) return

    Spacer(modifier = Modifier.height(12.dp))

    when (walletState) {
        is WalletConnectionState.Connected -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = walletState.address,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = onDisconnect) {
                    Text(stringResource(R.string.wallet_disconnect))
                }
            }
        }
        is WalletConnectionState.Connecting -> {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxWidth(),
            ) {
                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.wallet_connecting),
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        is WalletConnectionState.Error -> {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.wallet_connection_error, walletState.message),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
                TextButton(onClick = onConnect) { Text(stringResource(R.string.wallet_retry_connection)) }
            }
        }
        is WalletConnectionState.Disconnected -> {
            if (!isConnecting) {
                TextButton(onClick = onConnect) {
                    Text(stringResource(R.string.wallet_connect_external))
                }
            }
        }
    }
}

@Composable
private fun SignButton(
    state: SigningState,
    onConfirmSign: () -> Unit,
) {
    val isEoaNotConnected = state.selectedMethod == SignMethod.EOA &&
        state.walletState !is WalletConnectionState.Connected

    val buttonText = when {
        state.isSigning -> null
        isEoaNotConnected -> stringResource(R.string.signing_connect_and_sign)
        else -> stringResource(R.string.signing_sign)
    }

    Button(
        onClick = onConfirmSign,
        modifier = Modifier.fillMaxWidth(),
        enabled = state.selectedMethod != null &&
            !state.isSigning &&
            !state.isConnectingWallet,
    ) {
        if (buttonText == null) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary,
            )
        } else {
            Text(buttonText)
        }
    }
}

@Composable
private fun MethodCard(
    method: SigningMethodUi,
    isSelected: Boolean,
    enabled: Boolean,
    isEoa: Boolean,
    walletState: WalletConnectionState,
    onClick: () -> Unit,
) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled,
        colors = if (isSelected) {
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
            )
        } else {
            CardDefaults.cardColors()
        },
        border = if (isSelected) {
            BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
        } else {
            null
        },
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = method.displayName,
                style = MaterialTheme.typography.bodyLarge,
            )
            if (isEoa && walletState is WalletConnectionState.Connected) {
                Text(
                    text = stringResource(R.string.signing_method_connected),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun ErrorBanner(
    error: SigningError,
    onRetry: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
        ),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = errorMessage(error),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(onClick = onRetry) {
                Text(stringResource(R.string.signing_retry))
            }
        }
    }
}

@Composable
private fun errorMessage(error: SigningError): String =
    when (error) {
        is SigningError.Timeout -> stringResource(R.string.signing_error_timeout)
        is SigningError.Rejected -> stringResource(R.string.signing_error_rejected_full)
        is SigningError.Expired -> stringResource(R.string.signing_error_expired_full)
        is SigningError.AlreadyInProgress ->
            stringResource(R.string.signing_error_in_progress_full)
        is SigningError.Network ->
            stringResource(R.string.signing_error_network, error.message)
    }
