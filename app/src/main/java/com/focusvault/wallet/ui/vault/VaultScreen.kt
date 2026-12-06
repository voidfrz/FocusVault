package com.focusvault.wallet.ui.vault

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.focusvault.wallet.data.local.entity.BlockedAppEntity
import com.focusvault.wallet.domain.EconomyCalculator
import com.focusvault.wallet.domain.PermissionChecker
import com.focusvault.wallet.domain.ProtectionStatus
import com.focusvault.wallet.ui.components.AppIconBadge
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
import kotlin.math.round

@Composable
fun VaultScreen(
    viewModel: VaultViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val pendingRemovalApp by viewModel.pendingRemovalApp.collectAsStateWithLifecycle()
    val editingRateApp by viewModel.editingRateApp.collectAsStateWithLifecycle()
    val feedbackMessage by viewModel.feedbackMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshProtectionStatus(context)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshProtectionStatus(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(feedbackMessage) {
        val msg = feedbackMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedbackMessage()
        }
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
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "App Vault",
                            style = MaterialTheme.typography.headlineMedium,
                            color = CrispWhite
                        )
                        Text(
                            text = "${state.blockedCount} apps locked • ${EconomyCalculator.formatCredits(state.wallet.blockListRemovalFee)} removal fee",
                            style = MaterialTheme.typography.bodyMedium,
                            color = SlateMuted
                        )
                    }
                }
            }

            // Hardcore Protection Dashboard
            item {
                ProtectionDashboardCard(
                    status = state.protectionStatus,
                    onGrantAccessibility = {
                        context.startActivity(PermissionChecker.accessibilitySettingsIntent())
                    },
                    onGrantOverlay = {
                        context.startActivity(PermissionChecker.overlaySettingsIntent(context))
                    },
                    onGrantBattery = {
                        context.startActivity(PermissionChecker.batteryOptimizationIntent(context))
                    },
                    onGrantDeviceAdmin = {
                        context.startActivity(PermissionChecker.deviceAdminIntent(context))
                    },
                    onGrantNotifications = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                )
            }

            // Search Bar
            item {
                OutlinedTextField(
                    value = state.searchQuery,
                    onValueChange = { viewModel.updateSearchQuery(it) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Search apps",
                            tint = SlateMuted
                        )
                    },
                    placeholder = {
                        Text("Search installed apps...", color = SlateMuted)
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = ElectricBlue,
                        unfocusedBorderColor = SlateBorder,
                        focusedContainerColor = CharcoalSurface,
                        unfocusedContainerColor = CharcoalSurface,
                        focusedTextColor = CrispWhite,
                        unfocusedTextColor = CrispWhite
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (state.isLoadingApps) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(color = EmeraldAccent)
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Scanning installed apps...", color = SlateMuted)
                    }
                }
            } else {
                items(
                    items = state.apps,
                    key = { it.packageName }
                ) { row ->
                    VaultAppItemRow(
                        row = row,
                        onToggle = { checked -> viewModel.onToggleBlock(row, checked) },
                        onEditRate = { viewModel.openRateEditor(row) }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    // Blocklist Removal Friction Dialog
    pendingRemovalApp?.let { target ->
        val fee = state.wallet.blockListRemovalFee
        val canAfford = state.wallet.availableCredits >= fee
        AlertDialog(
            onDismissRequest = { viewModel.dismissRemovalDialog() },
            containerColor = CharcoalSurface,
            titleContentColor = CrispWhite,
            textContentColor = CrispWhite,
            title = { Text("Remove ${target.appName}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Adding apps is free, but removing an app from your Vault costs a friction fee of ${EconomyCalculator.formatCredits(fee)}.",
                        color = SlateMuted
                    )
                    Text(
                        text = "Your balance: ${EconomyCalculator.formatCredits(state.wallet.availableCredits)}",
                        style = TabularNumericStyle.copy(fontSize = 14.sp),
                        color = if (canAfford) EmeraldAccent else CrimsonAlert
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.confirmRemovalWithFee() },
                    enabled = canAfford,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CrimsonAlert,
                        contentColor = CrispWhite
                    )
                ) {
                    Text(
                        if (canAfford) "Pay ${EconomyCalculator.formatCredits(fee)} & Remove"
                        else "Insufficient Credits"
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissRemovalDialog() }) {
                    Text("Keep Blocked", color = CrispWhite)
                }
            }
        )
    }

    // Per-App Cost Rate Editor Dialog
    editingRateApp?.let { appEntity ->
        RateEditorDialog(
            app = appEntity,
            onDismiss = { viewModel.dismissRateEditor() },
            onSave = { newRate -> viewModel.saveAppRate(appEntity.packageName, newRate) }
        )
    }
}

@Composable
private fun ProtectionDashboardCard(
    status: ProtectionStatus,
    onGrantAccessibility: () -> Unit,
    onGrantOverlay: () -> Unit,
    onGrantBattery: () -> Unit,
    onGrantDeviceAdmin: () -> Unit,
    onGrantNotifications: () -> Unit
) {
    Surface(
        color = CharcoalSurface,
        shape = RoundedCornerShape(18.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, SlateBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Hardcore Protection",
                style = MaterialTheme.typography.titleMedium,
                color = CrispWhite
            )
            ProtectionItemRow(
                icon = Icons.Rounded.AccessibilityNew,
                title = "Accessibility Service",
                subtitle = "Instant app launch interception",
                granted = status.accessibilityEnabled,
                onClick = onGrantAccessibility
            )
            ProtectionItemRow(
                icon = Icons.Rounded.Layers,
                title = "Display Over Other Apps",
                subtitle = "Lock screen overlay support",
                granted = status.overlayGranted,
                onClick = onGrantOverlay
            )
            ProtectionItemRow(
                icon = Icons.Rounded.BatterySaver,
                title = "Battery Exemption",
                subtitle = "Keeps blocker & timer alive",
                granted = status.batteryOptimizationIgnored,
                onClick = onGrantBattery
            )
            ProtectionItemRow(
                icon = Icons.Rounded.AdminPanelSettings,
                title = "Uninstall Lock (Device Admin)",
                subtitle = "Optional anti-uninstall guard",
                granted = status.deviceAdminEnabled,
                onClick = onGrantDeviceAdmin
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ProtectionItemRow(
                    icon = Icons.Rounded.NotificationsActive,
                    title = "Timer Notifications",
                    subtitle = "Shows live focus countdown",
                    granted = status.notificationsGranted,
                    onClick = onGrantNotifications
                )
            }
        }
    }
}

@Composable
private fun ProtectionItemRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ElevatedSlate)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (granted) EmeraldAccent else AmberGold,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = CrispWhite
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = SlateMuted
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Surface(
            color = (if (granted) EmeraldAccent else AmberGold).copy(alpha = 0.16f),
            shape = CircleShape
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (granted) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = if (granted) EmeraldAccent else AmberGold,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = if (granted) "Granted" else "Missing",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (granted) EmeraldAccent else AmberGold
                )
            }
        }
        if (!granted) {
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = SlateMuted,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun VaultAppItemRow(
    row: AppVaultRow,
    onToggle: (Boolean) -> Unit,
    onEditRate: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CharcoalSurface)
            .border(
                width = 1.dp,
                color = if (row.isBlocked) ElectricBlue.copy(alpha = 0.5f) else SlateBorder,
                shape = RoundedCornerShape(16.dp)
            )
            .clickable(enabled = row.isBlocked, onClick = onEditRate)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIconBadge(
            packageName = row.packageName,
            appName = row.appName,
            size = 42.dp
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = row.appName,
                style = MaterialTheme.typography.titleMedium,
                color = CrispWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (row.isBlocked) {
                    "Locked • ${EconomyCalculator.formatCredits(row.costPerMinute)}/min (tap to edit)"
                } else {
                    row.packageName
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (row.isBlocked) ElectricBlue else SlateMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = row.isBlocked,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ObsidianBg,
                checkedTrackColor = ElectricBlue
            )
        )
    }
}

@Composable
private fun RateEditorDialog(
    app: BlockedAppEntity,
    onDismiss: () -> Unit,
    onSave: (Double) -> Unit
) {
    var sliderRate by remember(app.packageName) { mutableFloatStateOf(app.costPerMinute.toFloat()) }
    val snappedRate = round(sliderRate * 2f) / 2.0

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = CharcoalSurface,
        titleContentColor = CrispWhite,
        textContentColor = CrispWhite,
        title = { Text("Unlock Rate — ${app.appName}") },
        text = {
            Column {
                Text(
                    text = "${EconomyCalculator.formatCredits(snappedRate)} / min",
                    style = TabularNumericStyle.copy(fontSize = 24.sp),
                    color = ElectricBlue
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Set how many credits 1 minute of ${app.appName} costs.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateMuted
                )
                Spacer(modifier = Modifier.height(10.dp))
                Slider(
                    value = sliderRate,
                    onValueChange = { sliderRate = it },
                    valueRange = 0.5f..10.0f,
                    colors = SliderDefaults.colors(
                        thumbColor = ElectricBlue,
                        activeTrackColor = ElectricBlue,
                        inactiveTrackColor = ElevatedSlate
                    )
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(snappedRate) }) {
                Text("Save Rate", color = EmeraldAccent, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = SlateMuted)
            }
        }
    )
}
