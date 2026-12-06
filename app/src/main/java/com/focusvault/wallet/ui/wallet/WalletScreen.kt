package com.focusvault.wallet.ui.wallet

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.focusvault.wallet.data.local.entity.BlockedAppEntity
import com.focusvault.wallet.data.local.entity.TransactionEntity
import com.focusvault.wallet.data.local.entity.TransactionType
import com.focusvault.wallet.domain.EconomyCalculator
import com.focusvault.wallet.ui.components.AppIconBadge
import com.focusvault.wallet.ui.components.GooglePayCheckoutSheet
import com.focusvault.wallet.ui.theme.AmberGold
import com.focusvault.wallet.ui.theme.CharcoalSurface
import com.focusvault.wallet.ui.theme.CrispWhite
import com.focusvault.wallet.ui.theme.CrimsonAlert
import com.focusvault.wallet.ui.theme.ElectricBlue
import com.focusvault.wallet.ui.theme.ElevatedSlate
import com.focusvault.wallet.ui.theme.EmeraldAccent
import com.focusvault.wallet.ui.theme.ObsidianBg
import com.focusvault.wallet.ui.theme.SlateBorder
import com.focusvault.wallet.ui.theme.SlateMuted
import com.focusvault.wallet.ui.theme.TabularNumericStyle
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WalletScreen(
    openQuickWithdrawSignal: Boolean,
    onConsumeQuickWithdrawSignal: () -> Unit,
    onNavigateToVault: () -> Unit,
    viewModel: WalletViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val flipCount by viewModel.flipCount.collectAsStateWithLifecycle()
    val selectedReceipt by viewModel.selectedReceipt.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var showAppPickerSheet by remember { mutableStateOf(false) }
    var checkoutTargetApp by remember { mutableStateOf<BlockedAppEntity?>(null) }

    LaunchedEffect(openQuickWithdrawSignal) {
        if (openQuickWithdrawSignal) {
            showAppPickerSheet = true
            onConsumeQuickWithdrawSignal()
        }
    }

    LaunchedEffect(statusMessage) {
        val msg = statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusMessage()
        }
    }

    val activeCardIndex = state.cards.indexOfFirst { it.isSelected }.coerceAtLeast(0)
    val groupedTransactions = remember(state.transactions) {
        groupTransactionsByDay(state.transactions)
    }

    Scaffold(
        containerColor = ObsidianBg,
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Screen Time Wallet",
                            style = MaterialTheme.typography.headlineMedium,
                            color = CrispWhite
                        )
                        Text(
                            text = "Tap card to switch virtual accounts",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SlateMuted
                        )
                    }
                    Surface(
                        color = ElevatedSlate,
                        shape = CircleShape,
                        border = androidx.compose.foundation.BorderStroke(1.dp, SlateBorder)
                    ) {
                        Text(
                            text = "100% OFFLINE",
                            style = MaterialTheme.typography.labelMedium,
                            color = EmeraldAccent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            item {
                VirtualCardHero(
                    wallet = state.wallet,
                    cards = state.cards,
                    activeCardIndex = activeCardIndex,
                    flipCount = flipCount,
                    onFlipCard = { viewModel.flipNextCard() }
                )
            }

            // Active Unlocks Banner
            if (state.activeUnlocks.isNotEmpty()) {
                items(
                    items = state.activeUnlocks,
                    key = { "active_${it.app.packageName}" }
                ) { active ->
                    ActiveUnlockBanner(
                        item = active,
                        onRelockNow = { viewModel.relockAndRefund(active.app.packageName) }
                    )
                }
            }

            // Quick Withdraw CTA
            item {
                Button(
                    onClick = { showAppPickerSheet = true },
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ElectricBlue,
                        contentColor = CrispWhite
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minHeight = 56.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LockOpen,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Quick Withdraw • Pre-Buy Time",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Ledger Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Transaction Ledger",
                        style = MaterialTheme.typography.titleLarge,
                        color = CrispWhite
                    )
                    Text(
                        text = "${state.transactions.size} entries",
                        style = MaterialTheme.typography.labelMedium,
                        color = SlateMuted
                    )
                }
            }

            if (groupedTransactions.isEmpty()) {
                item {
                    Surface(
                        color = CharcoalSurface,
                        shape = RoundedCornerShape(16.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, SlateBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ReceiptLong,
                                contentDescription = null,
                                tint = SlateMuted,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "No transactions yet",
                                style = MaterialTheme.typography.titleMedium,
                                color = CrispWhite
                            )
                            Text(
                                text = "Complete a Focus session to earn credits.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SlateMuted
                            )
                        }
                    }
                }
            } else {
                groupedTransactions.forEach { (dateHeader, itemsForDay) ->
                    item(key = "header_$dateHeader") {
                        Text(
                            text = dateHeader,
                            style = MaterialTheme.typography.labelMedium,
                            color = SlateMuted,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                    items(
                        items = itemsForDay,
                        key = { "tx_${it.id}" }
                    ) { tx ->
                        TransactionRow(
                            transaction = tx,
                            onClick = { viewModel.openReceipt(tx) }
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    // Quick Withdraw App Picker Bottom Sheet
    if (showAppPickerSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAppPickerSheet = false },
            containerColor = CharcoalSurface,
            contentColor = CrispWhite
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "Quick Withdraw",
                    style = MaterialTheme.typography.titleLarge,
                    color = CrispWhite
                )
                Text(
                    text = "Select a blocked app to unlock immediately with Google Pay Checkout.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateMuted
                )
                Spacer(modifier = Modifier.height(14.dp))

                if (state.blockedApps.isEmpty()) {
                    Surface(
                        color = ElevatedSlate,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = AmberGold,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Your Vault blocklist is empty",
                                style = MaterialTheme.typography.titleMedium,
                                color = CrispWhite
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Add distracting apps in the Vault tab first.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SlateMuted
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = {
                                    showAppPickerSheet = false
                                    onNavigateToVault()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = EmeraldAccent,
                                    contentColor = ObsidianBg
                                )
                            ) {
                                Text("Go to Vault", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    state.blockedApps.forEach { blockedApp ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(ElevatedSlate)
                                .border(1.dp, SlateBorder, RoundedCornerShape(14.dp))
                                .clickable {
                                    showAppPickerSheet = false
                                    checkoutTargetApp = blockedApp
                                }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AppIconBadge(
                                packageName = blockedApp.packageName,
                                appName = blockedApp.appName,
                                size = 40.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = blockedApp.appName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = CrispWhite
                                )
                                Text(
                                    text = "${EconomyCalculator.formatCredits(blockedApp.costPerMinute)}/min",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = SlateMuted
                                )
                            }
                            Text(
                                text = "Unlock",
                                style = MaterialTheme.typography.labelLarge,
                                color = ElectricBlue
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    // Reusable 5-stage Google Pay Checkout Sheet
    checkoutTargetApp?.let { target ->
        GooglePayCheckoutSheet(
            targetApp = target,
            availableCredits = state.wallet.availableCredits,
            cards = state.cards,
            onSelectCard = { viewModel.selectCard(it) },
            onDismiss = { checkoutTargetApp = null },
            onUnlocked = {
                checkoutTargetApp = null
            }
        )
    }

    // Transaction Receipt Detail Dialog
    selectedReceipt?.let { tx ->
        ReceiptDetailDialog(
            transaction = tx,
            onDismiss = { viewModel.closeReceipt() }
        )
    }
}

@Composable
private fun ActiveUnlockBanner(
    item: ActiveUnlockItem,
    onRelockNow: () -> Unit
) {
    Surface(
        color = EmeraldAccent.copy(alpha = 0.12f),
        shape = RoundedCornerShape(18.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, EmeraldAccent.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIconBadge(
                    packageName = item.app.packageName,
                    appName = item.app.appName,
                    size = 38.dp
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${item.app.appName} Unlocked",
                        style = MaterialTheme.typography.titleMedium,
                        color = CrispWhite
                    )
                    Text(
                        text = "Est. refund: +${EconomyCalculator.formatCredits(item.estimatedRefund)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = EmeraldAccent
                    )
                }
                Text(
                    text = EconomyCalculator.formatCountdown(item.remainingMillis),
                    style = TabularNumericStyle.copy(fontSize = 20.sp),
                    color = EmeraldAccent
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(
                onClick = onRelockNow,
                shape = RoundedCornerShape(12.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, EmeraldAccent),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = EmeraldAccent,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Re-lock Now & Refund",
                    color = EmeraldAccent,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun TransactionRow(
    transaction: TransactionEntity,
    onClick: () -> Unit
) {
    val isPositive = transaction.amount >= 0
    val deltaColor = if (isPositive) EmeraldAccent else CrimsonAlert
    val (icon, tint) = transactionVisuals(transaction.type)
    val timeText = remember(transaction.timestamp) {
        SimpleDateFormat("h:mm a", Locale.US).format(Date(transaction.timestamp))
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CharcoalSurface)
            .border(1.dp, SlateBorder, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = transaction.title,
                style = MaterialTheme.typography.titleMedium,
                color = CrispWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val cardLabel = transaction.cardLast4?.let { " • Card •••• $it" }.orEmpty()
            Text(
                text = "$timeText$cardLabel",
                style = MaterialTheme.typography.bodyMedium,
                color = SlateMuted
            )
        }
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = EconomyCalculator.formatSignedCredits(transaction.amount),
            style = TabularNumericStyle.copy(fontSize = 15.sp),
            color = deltaColor
        )
    }
}

@Composable
private fun ReceiptDetailDialog(
    transaction: TransactionEntity,
    onDismiss: () -> Unit
) {
    val formattedDate = remember(transaction.timestamp) {
        SimpleDateFormat("MMM d, yyyy • h:mm:ss a", Locale.US).format(Date(transaction.timestamp))
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CharcoalSurface,
        titleContentColor = CrispWhite,
        textContentColor = CrispWhite,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ReceiptLong,
                    contentDescription = null,
                    tint = ElectricBlue
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Transaction Receipt")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = EconomyCalculator.formatSignedCredits(transaction.amount),
                    style = TabularNumericStyle.copy(fontSize = 28.sp),
                    color = if (transaction.amount >= 0) EmeraldAccent else CrimsonAlert
                )
                HorizontalDivider(color = SlateBorder)
                ReceiptRow("Description", transaction.title)
                ReceiptRow("Category", transaction.type.name.replace('_', ' '))
                ReceiptRow("Timestamp", formattedDate)
                ReceiptRow("Payment Card", transaction.cardLast4?.let { "•••• $it" } ?: "Wallet Ledger")
                ReceiptRow("Reference ID", "#FV-${transaction.id.toString().padStart(6, '0')}")
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = EmeraldAccent)
            }
        }
    )
}

@Composable
private fun ReceiptRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = SlateMuted)
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = CrispWhite
        )
    }
}

private fun transactionVisuals(type: TransactionType): Pair<ImageVector, Color> = when (type) {
    TransactionType.EARN_FOCUS -> Icons.Rounded.Bolt to EmeraldAccent
    TransactionType.BONUS_COUPON -> Icons.Rounded.AutoAwesome to AmberGold
    TransactionType.SPEND_UNLOCK -> Icons.Rounded.LockOpen to ElectricBlue
    TransactionType.REFUND_RELOCK -> Icons.Rounded.Replay to EmeraldAccent
    TransactionType.FEE_UNBLOCK_APP -> Icons.Rounded.AccountBalanceWallet to CrimsonAlert
}

private fun groupTransactionsByDay(
    transactions: List<TransactionEntity>
): List<Pair<String, List<TransactionEntity>>> {
    if (transactions.isEmpty()) return emptyList()

    val todayCal = Calendar.getInstance()
    val yesterdayCal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
    val dateFormatter = SimpleDateFormat("MMM d, yyyy", Locale.US)

    return transactions.groupBy { tx ->
        val cal = Calendar.getInstance().apply { timeInMillis = tx.timestamp }
        when {
            cal.get(Calendar.YEAR) == todayCal.get(Calendar.YEAR) &&
                cal.get(Calendar.DAY_OF_YEAR) == todayCal.get(Calendar.DAY_OF_YEAR) -> "Today"
            cal.get(Calendar.YEAR) == yesterdayCal.get(Calendar.YEAR) &&
                cal.get(Calendar.DAY_OF_YEAR) == yesterdayCal.get(Calendar.DAY_OF_YEAR) -> "Yesterday"
            else -> dateFormatter.format(Date(tx.timestamp))
        }
    }.toList()
}
