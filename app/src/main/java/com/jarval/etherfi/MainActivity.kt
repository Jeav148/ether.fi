package com.jarval.etherfi

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.jarval.etherfi.core.signing.SigningCoordinator
import com.jarval.etherfi.core.signing.model.SigningNavCommand
import com.jarval.etherfi.navigation.TransferScreen
import com.jarval.etherfi.navigation.WithdrawalScreen
import com.jarval.etherfi.signing.navigation.navigateToSigning
import com.jarval.etherfi.signing.navigation.signingDestination
import com.jarval.etherfi.ui.theme.EtherfiTheme
import com.jarval.etherfi.views.transfer.TransferScreen as TransferComposable
import com.jarval.etherfi.views.withdrawal.WithdrawalScreen as WithdrawalComposable
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

private enum class TopLevelDestination(
    val route: Any,
    @StringRes val labelRes: Int,
    val icon: ImageVector,
) {
    WITHDRAWAL(WithdrawalScreen, R.string.nav_withdraw, Icons.AutoMirrored.Filled.ExitToApp),
    TRANSFER(TransferScreen, R.string.nav_transfer, Icons.AutoMirrored.Filled.Send),
}

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var signingCoordinator: SigningCoordinator

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            EtherfiTheme {
                val navController = rememberNavController()

                SigningNavigationEffect(
                    coordinator = signingCoordinator,
                    navController = navController,
                )

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    bottomBar = { BottomBar(navController) },
                ) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = WithdrawalScreen,
                        modifier = Modifier.padding(innerPadding),
                    ) {
                        composable<WithdrawalScreen> {
                            WithdrawalComposable()
                        }
                        composable<TransferScreen> {
                            TransferComposable()
                        }
                        signingDestination()
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomBar(navController: NavHostController) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val isOnTopLevel = TopLevelDestination.entries.any { dest ->
        currentDestination?.hierarchy?.any { it.hasRoute(dest.route::class) } == true
    }
    if (!isOnTopLevel) return

    NavigationBar {
        TopLevelDestination.entries.forEach { destination ->
            val label = stringResource(destination.labelRes)
            NavigationBarItem(
                icon = { Icon(destination.icon, contentDescription = label) },
                label = { Text(label) },
                selected = currentDestination?.hierarchy?.any {
                    it.hasRoute(destination.route::class)
                } == true,
                onClick = {
                    navController.navigate(destination.route) {
                        popUpTo<WithdrawalScreen> { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                },
            )
        }
    }
}

@Composable
private fun SigningNavigationEffect(
    coordinator: SigningCoordinator,
    navController: NavHostController,
) {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle, coordinator) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            coordinator.navigation.collect { command ->
                when (command) {
                    is SigningNavCommand.Show -> navController.navigateToSigning(command.request)
                    is SigningNavCommand.Dismiss -> navController.popBackStack()
                }
            }
        }
    }
}
