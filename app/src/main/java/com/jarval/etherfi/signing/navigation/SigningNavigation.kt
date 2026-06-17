package com.jarval.etherfi.signing.navigation

import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.jarval.etherfi.core.signing.model.SigningRequest
import com.jarval.etherfi.navigation.SigningScreen
import com.jarval.etherfi.signing.SigningScreen as SigningComposable

fun NavGraphBuilder.signingDestination() {
    composable<SigningScreen> {
        SigningComposable()
    }
}

fun NavController.navigateToSigning(request: SigningRequest) {
    navigate(SigningScreen(request.challenge, request.operationType))
}
