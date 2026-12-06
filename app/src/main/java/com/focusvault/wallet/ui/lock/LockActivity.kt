package com.focusvault.wallet.ui.lock

import android.content.Intent
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Payment
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.focusvault.wallet.FocusVaultApp
import com.focusvault.wallet.MainActivity
import com.focusvault.wallet.data.local.entity.BlockedAppEntity
import com.focusvault.wallet.data.local.entity.WalletEntity
import com.focusvault.wallet.domain.EconomyCalculator
import com.focusvault.wallet.ui.components.AppIconBadge
import com.focusvault.wallet.ui.components.GooglePayCheckoutSheet
import com.focusvault.wallet.ui.theme.CharcoalSurface
import com.focusvault.wallet.ui.theme.CrispWhite
import com.focusvault.wallet.ui.theme.CrimsonAlert
import com.focusvault.wallet.ui.theme.ElectricBlue
import com.focusvault.wallet.ui.theme.ElevatedSlate
import com.focusvault.wallet.ui.theme.EmeraldAccent
import com.focusvault.wallet.ui.theme.FocusVaultTheme
import com.focusvault.wallet.ui.theme.ObsidianBg
import com.focusvault.wallet.ui.theme.SlateBorder
import com.focusvault.wallet.ui.theme.SlateMuted
import com.focusvault.wallet.ui.theme.TabularNumericStyle
import kotlinx.coroutines.launch

class LockActivity : FragmentActivity() {

    private val targetPackageState = mutableStateOf("")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        targetPackageState.value = intent?.getStringExtra(EXTRA_PACKAGE_NAME).orEmpty()

        setContent {
            FocusVaultTheme {
                LockScreenContent(
                    packageName = targetPackageState.value,
                    onGoHome = { goToDeviceHome() },
                    onStartFocus = { openFocusTab() },
                    onUnlocked = { finish() }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val pkg = intent.getStringExtra(EXTRA_PACKAGE_NAME).orEmpty()
        if (pkg.isNotBlank()) {
            targetPackageState.value = pkg
        }
    }

    private fun goToDeviceHome() {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        startActivity(homeIntent)
        finish()
    }

    private fun openFocusTab() {
        val focusIntent = Intent(this, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_START_TAB, MainActivity.TAB_FOCUS)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        startActivity(focusIntent)
        finish()
    }

    companion object {
        const val EXTRA_PACKAGE_NAME = "extra_locked_package_name"
    }
}

@Composable
private fun LockScreenContent(
    packageName: String,
    onGoHome: () -> Unit,
    onStartFocus: () -> Unit,
    onUnlocked: () -> Unit
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val app = context.applicationContext as FocusVaultApp
    val scope = rememberCoroutineScope()

    val wallet by app.walletRepository.walletFlow.collectAsStateWithLifecycle(initialValue = WalletEntity())
    val cards by app.walletRepository.cardsFlow.collectAsStateWithLifecycle(initialValue = emptyList())
    val blockedAppFromDb by app.walletRepository.observeBlockedApp(packageName)
        .collectAsStateWithLifecycle(initialValue = null)

    val fallbackLabel by produceState(initialValue = packageName, key1 = packageName) {
        if (packageName.isNotBlank()) {
            value = app.installedAppsRepository.getAppLabel(packageName)
        }
    }

    val effectiveTarget = blockedAppFromDb ?: BlockedAppEntity(
        packageName = packageName,
        appName = fallbackLabel,
        costPerMinute = wallet.creditsPerUnlockMinute
    )

    var showCheckoutSheet by remember { mutableStateOf(false) }

    BackHandler(enabled = true) {
        onGoHome()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(ObsidianBg, Color(0xFF101727), ObsidianBg)
                )
            )
            .systemBarsPadding()
            .padding(horizontal = 24.dp, vertical = 28.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top Balance Pill
            Surface(
                color = ElevatedSlate,
                shape = CircleShape,
                border = androidx.compose.foundation.BorderStroke(1.dp, SlateBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "WALLET BALANCE",
                        style = MaterialTheme.typography.labelMedium,
                        color = SlateMuted
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = EconomyCalculator.formatCredits(wallet.availableCredits),
                        style = TabularNumericStyle.copy(fontSize = 15.sp),
                        color = EmeraldAccent
                    )
                }
            }

            // Center Locked App Card
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CharcoalSurface, RoundedCornerShape(26.dp))
                    .border(1.dp, SlateBorder, RoundedCornerShape(26.dp))
                    .padding(horizontal = 24.dp, vertical = 32.dp)
            ) {
                AppIconBadge(
                    packageName = effectiveTarget.packageName,
                    appName = effectiveTarget.appName,
                    size = 76.dp
                )
                Spacer(modifier = Modifier.height(18.dp))

                Surface(
                    color = CrimsonAlert.copy(alpha = 0.16f),
                    shape = CircleShape,
                    border = androidx.compose.foundation.BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = CrimsonAlert,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "APP LOCKED",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = CrimsonAlert
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = effectiveTarget.appName,
                    style = MaterialTheme.typography.headlineMedium,
                    color = CrispWhite,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Access rate: ${EconomyCalculator.formatCredits(effectiveTarget.costPerMinute)} / min",
                    style = MaterialTheme.typography.bodyLarge,
                    color = SlateMuted,
                    textAlign = TextAlign.Center
                )
            }

            // Bottom Actions
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = { showCheckoutSheet = true },
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CrispWhite,
                        contentColor = ObsidianBg
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Payment,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Pay to Unlock",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = onStartFocus,
                    shape = CircleShape,
                    border = androidx.compose.foundation.BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Bolt,
                        contentDescription = null,
                        tint = EmeraldAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Start Focus Session",
                        style = MaterialTheme.typography.titleMedium,
                        color = EmeraldAccent,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Text(
                    text = "Press Back to return to Home",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateMuted,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                )
            }
        }
    }

    if (showCheckoutSheet) {
        GooglePayCheckoutSheet(
            targetApp = effectiveTarget,
            availableCredits = wallet.availableCredits,
            cards = cards,
            onSelectCard = { cardId ->
                scope.launch {
                    app.walletRepository.selectCard(cardId)
                }
            },
            onDismiss = { showCheckoutSheet = false },
            onUnlocked = {
                showCheckoutSheet = false
                onUnlocked()
            }
        )
    }
}
