package com.focusvault.wallet.ui.components

import android.os.Build
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.focusvault.wallet.FocusVaultApp
import com.focusvault.wallet.data.local.entity.BlockedAppEntity
import com.focusvault.wallet.data.local.entity.VirtualCardEntity
import com.focusvault.wallet.domain.EconomyCalculator
import com.focusvault.wallet.ui.theme.AmberGold
import com.focusvault.wallet.ui.theme.AmberGoldDark
import com.focusvault.wallet.ui.theme.CharcoalSurface
import com.focusvault.wallet.ui.theme.CrispWhite
import com.focusvault.wallet.ui.theme.ElectricBlue
import com.focusvault.wallet.ui.theme.ElevatedSlate
import com.focusvault.wallet.ui.theme.EmeraldAccent
import com.focusvault.wallet.ui.theme.ObsidianBg
import com.focusvault.wallet.ui.theme.SlateBorder
import com.focusvault.wallet.ui.theme.SlateMuted
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

sealed interface CheckoutState {
    data object Review : CheckoutState
    data object Authenticating : CheckoutState
    data object Processing : CheckoutState
    data object Approved : CheckoutState
    data object Complete : CheckoutState
}

private val DURATION_OPTIONS = listOf(1, 5, 15, 30, 60)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GooglePayCheckoutSheet(
    targetApp: BlockedAppEntity,
    availableCredits: Double,
    cards: List<VirtualCardEntity>,
    onSelectCard: (Int) -> Unit,
    onDismiss: () -> Unit,
    onUnlocked: (unlockedUntilElapsedRealtime: Long) -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as FocusVaultApp
    val scope = rememberCoroutineScope()

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var checkoutState by remember { mutableStateOf<CheckoutState>(CheckoutState.Review) }
    var selectedMinutes by remember { mutableIntStateOf(15) }
    var showCardPicker by remember { mutableStateOf(false) }
    var showNoBiometricFallback by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val selectedCard = cards.firstOrNull { it.isSelected }
        ?: cards.firstOrNull()
        ?: VirtualCardEntity(
            id = 1,
            cardName = "Focus Debit",
            last4 = "4092",
            rateMultiplier = 1.0,
            themeStyle = "OBSIDIAN",
            isSelected = true
        )

    val totalCost = EconomyCalculator.calculateUnlockCost(
        durationMinutes = selectedMinutes,
        costPerMinute = targetApp.costPerMinute,
        cardRateMultiplier = selectedCard.rateMultiplier
    )
    val hasSufficientCredits = availableCredits >= totalCost

    LaunchedEffect(checkoutState) {
        when (checkoutState) {
            CheckoutState.Processing -> {
                delay(1000L)
                checkoutState = CheckoutState.Approved
            }
            CheckoutState.Approved -> {
                app.feedbackManager.playPaymentApprovedFeedback()
                delay(750L)
                checkoutState = CheckoutState.Complete
            }
            CheckoutState.Complete -> {
                val result = app.walletRepository.unlockApp(
                    packageName = targetApp.packageName,
                    minutes = selectedMinutes,
                    cardLast4 = selectedCard.last4,
                    cardRateMultiplier = selectedCard.rateMultiplier
                )
                result.onSuccess { unlockedUntil ->
                    sheetState.hide()
                    onUnlocked(unlockedUntil)
                }.onFailure { err ->
                    errorMessage = err.message ?: "Payment failed."
                    checkoutState = CheckoutState.Review
                }
            }
            else -> Unit
        }
    }

    fun launchBiometricOrFallback() {
        errorMessage = null
        val activity = context as? FragmentActivity
        if (activity == null) {
            checkoutState = CheckoutState.Processing
            return
        }
        val authenticators = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        } else {
            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        }
        val canAuth = BiometricManager.from(activity).canAuthenticate(authenticators)
        if (canAuth != BiometricManager.BIOMETRIC_SUCCESS) {
            showNoBiometricFallback = true
            checkoutState = CheckoutState.Authenticating
            return
        }

        checkoutState = CheckoutState.Authenticating
        val executor = ContextCompat.getMainExecutor(activity)
        val prompt = BiometricPrompt(
            activity,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    checkoutState = CheckoutState.Processing
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    checkoutState = CheckoutState.Review
                    if (errorCode != BiometricPrompt.ERROR_USER_CANCELED &&
                        errorCode != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                        errorCode != BiometricPrompt.ERROR_CANCELED
                    ) {
                        errorMessage = errString.toString()
                    }
                }

                override fun onAuthenticationFailed() {
                    // Prompt remains open for retry until user cancels or succeeds
                }
            }
        )

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Confirm Screen Time Purchase")
            .setSubtitle(
                "Pay ${EconomyCalculator.formatCredits(totalCost)} for $selectedMinutes min of ${targetApp.appName}"
            )
            .setAllowedAuthenticators(authenticators)
            .build()

        prompt.authenticate(promptInfo)
    }

    ModalBottomSheet(
        onDismissRequest = {
            if (checkoutState == CheckoutState.Review || checkoutState == CheckoutState.Authenticating) {
                onDismiss()
            }
        },
        sheetState = sheetState,
        containerColor = CharcoalSurface,
        contentColor = CrispWhite,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            AnimatedContent(
                targetState = checkoutState,
                label = "checkout_stage_transition"
            ) { stage ->
                when (stage) {
                    CheckoutState.Review -> {
                        if (showCardPicker) {
                            CardPickerSubView(
                                cards = cards,
                                selectedCardId = selectedCard.id,
                                availableCredits = availableCredits,
                                onBack = { showCardPicker = false },
                                onPickCard = { cardId ->
                                    app.feedbackManager.triggerLightTapHaptic()
                                    onSelectCard(cardId)
                                    showCardPicker = false
                                }
                            )
                        } else {
                            ReviewStageContent(
                                targetApp = targetApp,
                                selectedMinutes = selectedMinutes,
                                onSelectMinutes = {
                                    app.feedbackManager.triggerLightTapHaptic()
                                    selectedMinutes = it
                                },
                                selectedCard = selectedCard,
                                availableCredits = availableCredits,
                                totalCost = totalCost,
                                hasSufficientCredits = hasSufficientCredits,
                                errorMessage = errorMessage,
                                onOpenCardPicker = { showCardPicker = true },
                                onClose = {
                                    scope.launch {
                                        sheetState.hide()
                                        onDismiss()
                                    }
                                },
                                onPayClick = { launchBiometricOrFallback() }
                            )
                        }
                    }

                    CheckoutState.Authenticating -> {
                        AuthenticatingStageContent(
                            showFallbackConfirm = showNoBiometricFallback,
                            totalCost = totalCost,
                            minutes = selectedMinutes,
                            appName = targetApp.appName,
                            onConfirmFallback = {
                                showNoBiometricFallback = false
                                checkoutState = CheckoutState.Processing
                            },
                            onCancel = {
                                showNoBiometricFallback = false
                                checkoutState = CheckoutState.Review
                            }
                        )
                    }

                    CheckoutState.Processing -> {
                        ProcessingStageContent()
                    }

                    CheckoutState.Approved, CheckoutState.Complete -> {
                        ApprovedStageContent(
                            appName = targetApp.appName,
                            minutes = selectedMinutes,
                            totalCost = totalCost
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReviewStageContent(
    targetApp: BlockedAppEntity,
    selectedMinutes: Int,
    onSelectMinutes: (Int) -> Unit,
    selectedCard: VirtualCardEntity,
    availableCredits: Double,
    totalCost: Double,
    hasSufficientCredits: Boolean,
    errorMessage: String?,
    onOpenCardPicker: () -> Unit,
    onClose: () -> Unit,
    onPayClick: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        // Top Bar: G Pay style badge + FocusVault Checkout + Close X
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = CrispWhite
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "G",
                            color = ElectricBlue,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 15.sp
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "Pay",
                            color = ObsidianBg,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "FocusVault Checkout",
                    style = MaterialTheme.typography.titleMedium,
                    color = CrispWhite
                )
            }
            IconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close checkout",
                    tint = SlateMuted
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = "ACCESS DURATION",
            style = MaterialTheme.typography.labelMedium,
            color = SlateMuted
        )
        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            DURATION_OPTIONS.forEach { mins ->
                val selected = mins == selectedMinutes
                FilterChip(
                    selected = selected,
                    onClick = { onSelectMinutes(mins) },
                    label = {
                        Text(
                            text = "$mins min",
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ElectricBlue,
                        selectedLabelColor = CrispWhite,
                        containerColor = ElevatedSlate,
                        labelColor = SlateMuted
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = SlateBorder,
                        selectedBorderColor = ElectricBlue
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = SlateBorder)
        Spacer(modifier = Modifier.height(12.dp))

        // Interactive Card Selector Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(ElevatedSlate)
                .border(1.dp, SlateBorder, RoundedCornerShape(14.dp))
                .clickable(onClick = onOpenCardPicker)
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MiniCardArt(themeStyle = selectedCard.themeStyle)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${selectedCard.cardName} •••• ${selectedCard.last4}",
                    style = MaterialTheme.typography.titleMedium,
                    color = CrispWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Balance: ${EconomyCalculator.formatCredits(availableCredits)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (hasSufficientCredits) EmeraldAccent else MaterialTheme.colorScheme.error
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "Switch card",
                tint = SlateMuted
            )
        }

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = SlateBorder)
        Spacer(modifier = Modifier.height(14.dp))

        // Itemized Line Item
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AppIconBadge(
                packageName = targetApp.packageName,
                appName = targetApp.appName,
                size = 40.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "$selectedMinutes Min Access Pass — ${targetApp.appName}",
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = CrispWhite,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Rate: ${EconomyCalculator.formatCredits(targetApp.costPerMinute)}/min",
                    style = MaterialTheme.typography.bodyMedium,
                    color = SlateMuted
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = EconomyCalculator.formatCredits(totalCost),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = CrispWhite
            )
        }

        if (!errorMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = errorMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Pill-shaped Google Pay CTA
        Button(
            onClick = onPayClick,
            enabled = hasSufficientCredits,
            shape = CircleShape,
            colors = ButtonDefaults.buttonColors(
                containerColor = CrispWhite,
                contentColor = ObsidianBg,
                disabledContainerColor = ElevatedSlate,
                disabledContentColor = SlateMuted
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
        ) {
            Text(
                text = if (hasSufficientCredits) {
                    "Pay ${EconomyCalculator.formatCredits(totalCost)}"
                } else {
                    "Insufficient Credits"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun CardPickerSubView(
    cards: List<VirtualCardEntity>,
    selectedCardId: Int,
    availableCredits: Double,
    onBack: () -> Unit,
    onPickCard: (Int) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = CrispWhite
                )
            }
            Text(
                text = "Choose payment method",
                style = MaterialTheme.typography.titleMedium,
                color = CrispWhite
            )
        }
        Spacer(modifier = Modifier.height(10.dp))

        cards.forEach { card ->
            val isSelected = card.id == selectedCardId
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 5.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isSelected) ElectricBlue.copy(alpha = 0.14f) else ElevatedSlate)
                    .border(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) ElectricBlue else SlateBorder,
                        shape = RoundedCornerShape(14.dp)
                    )
                    .clickable { onPickCard(card.id) }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MiniCardArt(themeStyle = card.themeStyle)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${card.cardName} •••• ${card.last4}",
                        style = MaterialTheme.typography.titleMedium,
                        color = CrispWhite
                    )
                    Text(
                        text = "${card.rateMultiplier}x Rate • ${EconomyCalculator.formatCredits(availableCredits)} available",
                        style = MaterialTheme.typography.bodyMedium,
                        color = SlateMuted
                    )
                }
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = "Selected",
                        tint = ElectricBlue
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthenticatingStageContent(
    showFallbackConfirm: Boolean,
    totalCost: Double,
    minutes: Int,
    appName: String,
    onConfirmFallback: () -> Unit,
    onCancel: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(ElectricBlue.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Fingerprint,
                contentDescription = "Authenticate",
                tint = ElectricBlue,
                modifier = Modifier.size(36.dp)
            )
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = if (showFallbackConfirm) "Confirm Screen Time Purchase" else "Waiting for Biometrics...",
            style = MaterialTheme.typography.titleMedium,
            color = CrispWhite
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Pay ${EconomyCalculator.formatCredits(totalCost)} for $minutes min of $appName",
            style = MaterialTheme.typography.bodyMedium,
            color = SlateMuted
        )
        Spacer(modifier = Modifier.height(20.dp))
        if (showFallbackConfirm) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier.weight(1f),
                    shape = CircleShape
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = onConfirmFallback,
                    modifier = Modifier.weight(1f),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldAccent, contentColor = ObsidianBg)
                ) {
                    Text("Confirm Pay", fontWeight = FontWeight.Bold)
                }
            }
        } else {
            OutlinedButton(onClick = onCancel, shape = CircleShape) {
                Text("Cancel")
            }
        }
    }
}

@Composable
private fun ProcessingStageContent() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 44.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CircularProgressIndicator(
            color = ElectricBlue,
            strokeWidth = 4.dp,
            modifier = Modifier.size(56.dp)
        )
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = "Authorizing transaction...",
            style = MaterialTheme.typography.titleMedium,
            color = CrispWhite
        )
    }
}

@Composable
private fun ApprovedStageContent(
    appName: String,
    minutes: Int,
    totalCost: Double
) {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 34.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(EmeraldAccent, ElectricBlue)
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.size(38.dp)) {
                val path = Path().apply {
                    moveTo(size.width * 0.18f, size.height * 0.54f)
                    lineTo(size.width * 0.42f, size.height * 0.78f)
                    lineTo(size.width * 0.84f, size.height * 0.24f)
                }
                val measure = PathMeasure()
                measure.setPath(path, false)
                val animatedPath = Path()
                measure.getSegment(0f, measure.length * progress.value, animatedPath, true)
                drawPath(
                    path = animatedPath,
                    color = Color.White,
                    style = Stroke(
                        width = 8f,
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round
                    )
                )
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Approved",
            style = MaterialTheme.typography.titleLarge,
            color = EmeraldAccent
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "$minutes min unlocked for $appName • ${EconomyCalculator.formatCredits(totalCost)}",
            style = MaterialTheme.typography.bodyMedium,
            color = SlateMuted
        )
    }
}

@Composable
private fun MiniCardArt(themeStyle: String) {
    val gradient = if (themeStyle == "GOLD") {
        Brush.linearGradient(listOf(AmberGold, AmberGoldDark))
    } else {
        Brush.linearGradient(listOf(Color(0xFF28354D), Color(0xFF0E1420)))
    }
    Box(
        modifier = Modifier
            .size(width = 44.dp, height = 28.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(gradient)
            .border(1.dp, Color.White.copy(alpha = 0.2f), RoundedCornerShape(6.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.CreditCard,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.85f),
            modifier = Modifier.size(16.dp)
        )
    }
}
