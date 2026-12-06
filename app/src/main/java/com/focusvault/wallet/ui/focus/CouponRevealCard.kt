package com.focusvault.wallet.ui.focus

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.focusvault.wallet.domain.EconomyCalculator
import com.focusvault.wallet.service.FocusSessionState
import com.focusvault.wallet.ui.theme.AmberGold
import com.focusvault.wallet.ui.theme.AmberGoldDark
import com.focusvault.wallet.ui.theme.CharcoalSurface
import com.focusvault.wallet.ui.theme.CrispWhite
import com.focusvault.wallet.ui.theme.EmeraldAccent
import com.focusvault.wallet.ui.theme.ObsidianBg
import com.focusvault.wallet.ui.theme.SlateBorder
import com.focusvault.wallet.ui.theme.SlateMuted
import com.focusvault.wallet.ui.theme.TabularNumericStyle

@Composable
fun CouponRevealCard(
    coupon: FocusSessionState.ClaimableCoupon,
    onRevealCoupon: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    var scratchProgress by remember(coupon) { mutableFloatStateOf(0f) }
    val foilAlpha = remember(coupon) { Animatable(1f) }

    LaunchedEffect(coupon.revealed) {
        if (coupon.revealed) {
            foilAlpha.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 420, easing = FastOutSlowInEasing)
            )
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = EmeraldAccent,
            modifier = Modifier.size(52.dp)
        )
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Focus Session Complete!",
            style = MaterialTheme.typography.headlineMedium,
            color = CrispWhite
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "${coupon.durationMinutes} min base payout: +${EconomyCalculator.formatCredits(coupon.baseCredits)}",
            style = MaterialTheme.typography.bodyLarge,
            color = EmeraldAccent
        )

        Spacer(modifier = Modifier.height(22.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(CharcoalSurface)
                .border(
                    width = 1.5.dp,
                    color = if (coupon.revealed) AmberGold else SlateBorder,
                    shape = RoundedCornerShape(22.dp)
                )
        ) {
            // Revealed Reward Layer
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Surface(
                    color = AmberGold.copy(alpha = 0.16f),
                    shape = CircleShape
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = AmberGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "+${coupon.bonusPercent}% BONUS COUPON",
                            style = MaterialTheme.typography.labelMedium,
                            color = AmberGold,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "+${EconomyCalculator.formatCredits(coupon.bonusCredits)}",
                    style = TabularNumericStyle.copy(fontSize = 34.sp),
                    color = AmberGold
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Total Credited: +${EconomyCalculator.formatCredits(coupon.baseCredits + coupon.bonusCredits)}",
                    style = MaterialTheme.typography.titleMedium,
                    color = EmeraldAccent
                )
            }

            // Interactive Foil Scratch / Tap Overlay
            if (foilAlpha.value > 0.01f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(foilAlpha.value)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(AmberGoldDark, AmberGold, Color(0xFF925E12))
                            )
                        )
                        .pointerInput(coupon.revealed) {
                            if (!coupon.revealed) {
                                detectHorizontalDragGestures { _, dragAmount ->
                                    scratchProgress += kotlin.math.abs(dragAmount) / 260f
                                    if (scratchProgress >= 1f) {
                                        onRevealCoupon()
                                    }
                                }
                            }
                        }
                        .clickable(enabled = !coupon.revealed) { onRevealCoupon() },
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val stripes = 8
                        for (i in 0..stripes) {
                            val x = size.width * (i / stripes.toFloat())
                            drawLine(
                                color = Color.White.copy(alpha = 0.12f),
                                start = Offset(x, 0f),
                                end = Offset(x - 60f, size.height),
                                strokeWidth = 14f
                            )
                        }
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Rounded.CardGiftcard,
                            contentDescription = "Reveal Reward Coupon",
                            tint = ObsidianBg,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = if (coupon.isDeepWork) "DEEP-WORK REWARD COUPON" else "REWARD COUPON READY",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = ObsidianBg
                        )
                        Text(
                            text = if (coupon.isDeepWork) {
                                "Tap or swipe to reveal +10% to +25% bonus"
                            } else {
                                "Tap or swipe to reveal +5% to +15% bonus"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = ObsidianBg.copy(alpha = 0.8f)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(22.dp))

        AnimatedVisibility(
            visible = coupon.revealed,
            enter = fadeIn() + scaleIn()
        ) {
            Button(
                onClick = onDone,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = EmeraldAccent,
                    contentColor = ObsidianBg
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text(
                    text = "Done — Back to Focus",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
