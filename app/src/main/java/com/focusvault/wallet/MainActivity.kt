package com.focusvault.wallet

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.focusvault.wallet.service.FocusForegroundService
import com.focusvault.wallet.service.FocusSessionCoordinator
import com.focusvault.wallet.service.FocusSessionState
import com.focusvault.wallet.ui.focus.FocusScreen
import com.focusvault.wallet.ui.theme.CharcoalSurface
import com.focusvault.wallet.ui.theme.CrispWhite
import com.focusvault.wallet.ui.theme.ElevatedSlate
import com.focusvault.wallet.ui.theme.EmeraldAccent
import com.focusvault.wallet.ui.theme.FocusVaultTheme
import com.focusvault.wallet.ui.theme.ObsidianBg
import com.focusvault.wallet.ui.theme.SlateMuted
import com.focusvault.wallet.ui.vault.VaultScreen
import com.focusvault.wallet.ui.wallet.WalletScreen

private enum class FocusVaultTab(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    WALLET(MainActivity.TAB_WALLET, "Wallet", Icons.Rounded.AccountBalanceWallet),
    FOCUS(MainActivity.TAB_FOCUS, "Focus", Icons.Rounded.Bolt),
    VAULT(MainActivity.TAB_VAULT, "Vault", Icons.Rounded.Shield)
}

class MainActivity : FragmentActivity() {

    private var requestedTab by mutableStateOf<String?>(null)
    private var openQuickWithdrawSignal by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        handleIntentExtras(intent)

        setContent {
            FocusVaultTheme {
                FocusVaultRoot(
                    requestedTab = requestedTab,
                    onConsumeRequestedTab = { requestedTab = null },
                    openQuickWithdrawSignal = openQuickWithdrawSignal,
                    onConsumeQuickWithdraw = { openQuickWithdrawSignal = false }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntentExtras(intent)
    }

    private fun handleIntentExtras(intent: Intent?) {
        if (intent == null) return
        val startTab = intent.getStringExtra(EXTRA_START_TAB)
        if (!startTab.isNullOrBlank()) {
            requestedTab = startTab
        }
        if (intent.getBooleanExtra(EXTRA_OPEN_QUICK_WITHDRAW, false)) {
            requestedTab = TAB_WALLET
            openQuickWithdrawSignal = true
        }
    }

    companion object {
        const val EXTRA_START_TAB = "extra_start_tab"
        const val EXTRA_OPEN_QUICK_WITHDRAW = "extra_open_quick_withdraw"

        const val TAB_WALLET = "wallet"
        const val TAB_FOCUS = "focus"
        const val TAB_VAULT = "vault"
    }
}

@Composable
private fun FocusVaultRoot(
    requestedTab: String?,
    onConsumeRequestedTab: () -> Unit,
    openQuickWithdrawSignal: Boolean,
    onConsumeQuickWithdraw: () -> Unit
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: FocusVaultTab.WALLET.route
    val sessionState by FocusSessionCoordinator.state.collectAsStateWithLifecycle()

    fun navigateToTab(route: String) {
        if (currentRoute == FocusVaultTab.FOCUS.route && route != FocusVaultTab.FOCUS.route) {
            val running = sessionState as? FocusSessionState.Running
            if (running != null && running.strictAppLock) {
                FocusForegroundService.forfeitStrict(
                    context,
                    "Strict App Lock triggered: navigated away from the Focus screen."
                )
            }
        }
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(requestedTab) {
        if (!requestedTab.isNullOrBlank()) {
            navigateToTab(requestedTab)
            onConsumeRequestedTab()
        }
    }

    Scaffold(
        containerColor = ObsidianBg,
        bottomBar = {
            NavigationBar(
                containerColor = CharcoalSurface,
                contentColor = CrispWhite
            ) {
                FocusVaultTab.entries.forEach { tab ->
                    val selected = currentRoute == tab.route
                    NavigationBarItem(
                        selected = selected,
                        onClick = { navigateToTab(tab.route) },
                        icon = {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label
                            )
                        },
                        label = {
                            Text(
                                text = tab.label,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = EmeraldAccent,
                            selectedTextColor = EmeraldAccent,
                            indicatorColor = ElevatedSlate,
                            unselectedIconColor = SlateMuted,
                            unselectedTextColor = SlateMuted
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
        ) {
            NavHost(
                navController = navController,
                startDestination = FocusVaultTab.WALLET.route
            ) {
                composable(FocusVaultTab.WALLET.route) {
                    WalletScreen(
                        openQuickWithdrawSignal = openQuickWithdrawSignal,
                        onConsumeQuickWithdrawSignal = onConsumeQuickWithdraw,
                        onNavigateToVault = { navigateToTab(FocusVaultTab.VAULT.route) }
                    )
                }
                composable(FocusVaultTab.FOCUS.route) {
                    FocusScreen()
                }
                composable(FocusVaultTab.VAULT.route) {
                    VaultScreen()
                }
            }
        }
    }
}
