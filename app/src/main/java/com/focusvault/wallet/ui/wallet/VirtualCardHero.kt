package com.focusvault.wallet.ui.wallet

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Contactless
import androidx.compose.material.icons.rounded.FlipCameraAndroid
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusvault.wallet.data.local.entity.VirtualCardEntity
import com.focusvault.wallet.data.local.entity.WalletEntity
import com.focusvault.wallet.domain.EconomyCalculator
import com.focusvault.wallet.ui.theme.AmberGold
import com.focusvault.wallet.ui.theme.CrispWhite
import com.focusvault.wallet.ui.theme.ElectricBlue
import com.focusvault.wallet.ui.theme.EmeraldAccent
import com.focusvault.wallet.ui.theme.ObsidianBg
import com.focusvault.wallet.ui.theme.TabularNumericStyle

@Composable
fun VirtualCardHero(
    wallet: WalletEntity,
    cards: List<VirtualCardEntity>,
    activeCardIndex: Int,
    flipCount: Int,
    onFlipCard: () -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current.density
    val targetRotation = flipCount * 180f
    val animatedRotation by animateFloatAsState(
        targetValue = targetRotation,
        animationSpec = tween(durationMillis = 560, easing = FastOutSlowInEasing),
        label = "virtual_card_3d_flip"
    )

    // Keep text un-mirrored by rotating back 180 when facing the back half of a 360 cycle
    val normalizedAngle = ((animatedRotation % 360f) + 360f) % 360f
    val isBackHalf = normalizedAngle in 90f..270f
    val card = cards.getOrNull(activeCardIndex) ?: cards.firstOrNull()
    val isGold = card?.themeStyle == "GOLD"

    val cardBrush = if (isGold) {
        Brush.linearGradient(
            colors = listOf(
                Color(0xFF473311),
                Color(0xFFB47818),
                Color(0xFF2B1F0A)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                Color(0xFF1E293B),
                Color(0xFF0F172A),
                Color(0xFF090D16)
            )
        )
    }

    val borderColor = if (isGold) {
        AmberGold.copy(alpha = 0.55f)
    } else {
        ElectricBlue.copy(alpha = 0.35f)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(220.dp)
            .graphicsLayer {
                rotationY = animatedRotation
                cameraDistance = 14f * density
            }
            .clip(RoundedCornerShape(24.dp))
            .background(cardBrush)
            .border(1.2.dp, borderColor, RoundedCornerShape(24.dp))
            .clickable(onClick = onFlipCard)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    if (isBackHalf) {
                        rotationY = 180f
                    }
                }
                .padding(20.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Top Row: Card Name + Chip/Contactless + Tap hint
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = card?.cardName ?: "Focus Debit",
                            style = MaterialTheme.typography.titleMedium,
                            color = CrispWhite
                        )
                        Text(
                            text = "FOCUSVAULT MEMBER • ${card?.rateMultiplier ?: 1.0}x RATE",
                            style = MaterialTheme.typography.labelMedium,
                            color = CrispWhite.copy(alpha = 0.65f)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.FlipCameraAndroid,
                            contentDescription = "Flip card",
                            tint = CrispWhite.copy(alpha = 0.6f),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Rounded.Contactless,
                            contentDescription = "Virtual Card",
                            tint = if (isGold) AmberGold else EmeraldAccent,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }

                // Middle: Balance + Card Number
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column {
                        Text(
                            text = "AVAILABLE CREDITS",
                            style = MaterialTheme.typography.labelMedium,
                            color = CrispWhite.copy(alpha = 0.65f)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = EconomyCalculator.formatCredits(wallet.availableCredits),
                            style = TabularNumericStyle.copy(fontSize = 32.sp, lineHeight = 36.sp),
                            color = CrispWhite
                        )
                    }
                    Text(
                        text = "•••• ${card?.last4 ?: "4092"}",
                        style = TabularNumericStyle.copy(fontSize = 16.sp),
                        color = CrispWhite.copy(alpha = 0.85f)
                    )
                }

                // Bottom 3-Column Ledger Strip: Earned | Spent | Available
                Column {
                    HorizontalDivider(color = CrispWhite.copy(alpha = 0.16f))
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        LedgerStripStat(
                            label = "EARNED",
                            value = EconomyCalculator.formatCredits(wallet.totalEarnedCredits, includeUnit = false),
                            valueColor = EmeraldAccent
                        )
                        LedgerStripStat(
                            label = "SPENT",
                            value = EconomyCalculator.formatCredits(wallet.totalSpentCredits, includeUnit = false),
                            valueColor = AmberGold
                        )
                        LedgerStripStat(
                            label = "AVAILABLE",
                            value = EconomyCalculator.formatCredits(wallet.availableCredits, includeUnit = false),
                            valueColor = CrispWhite,
                            alignment = Alignment.End
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LedgerStripStat(
    label: String,
    value: String,
    valueColor: Color,
    alignment: Alignment.Horizontal = Alignment.Start
) {
    Column(horizontalAlignment = alignment) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontSize = 10.sp,
            color = CrispWhite.copy(alpha = 0.6f)
        )
        Text(
            text = "$value CR",
            style = TabularNumericStyle.copy(fontSize = 14.sp),
            fontWeight = FontWeight.Bold,
            color = valueColor
        )
    }
}
