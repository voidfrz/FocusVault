package com.focusvault.wallet.domain

import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round

object EconomyCalculator {

    fun roundCredits(value: Double): Double = round(value * 100.0) / 100.0

    fun formatCredits(amount: Double, includeUnit: Boolean = true): String {
        val rounded = roundCredits(amount)
        val formatted = String.format(Locale.US, "%.2f", rounded)
        return if (includeUnit) "$formatted CR" else formatted
    }

    fun formatSignedCredits(amount: Double): String {
        val rounded = roundCredits(amount)
        val sign = if (rounded >= 0) "+" else "-"
        val absFormatted = String.format(Locale.US, "%.2f", kotlin.math.abs(rounded))
        return "$sign$absFormatted CR"
    }

    fun calculateFocusPayout(durationMinutes: Int, creditsPerFocusMinute: Double): Double {
        return roundCredits(max(0, durationMinutes) * max(0.0, creditsPerFocusMinute))
    }

    fun calculateUnlockCost(
        durationMinutes: Int,
        costPerMinute: Double,
        cardRateMultiplier: Double = 1.0
    ): Double {
        return roundCredits(max(0, durationMinutes) * max(0.0, costPerMinute) * max(0.1, cardRateMultiplier))
    }

    fun calculateRelockRefund(
        remainingMillis: Long,
        activeSessionTotalMinutes: Int,
        costPerMinute: Double
    ): Double {
        if (remainingMillis <= 0L || activeSessionTotalMinutes <= 0 || costPerMinute <= 0.0) {
            return 0.0
        }
        val remainingMinutes = remainingMillis.toDouble() / 60_000.0
        val maxSessionCost = activeSessionTotalMinutes * costPerMinute
        val rawRefund = min(maxSessionCost, remainingMinutes * costPerMinute)
        return roundCredits(max(0.0, rawRefund))
    }

    fun couponPercentRange(durationMinutes: Int): IntRange? = when {
        durationMinutes < 45 -> null
        durationMinutes < 60 -> 5..15
        else -> 10..25
    }

    fun calculateCouponBonus(basePayout: Double, durationMinutes: Int, bonusPercent: Int): Double {
        val range = couponPercentRange(durationMinutes) ?: return 0.0
        val clampedPercent = bonusPercent.coerceIn(range.first, range.last)
        return roundCredits(basePayout * (clampedPercent / 100.0))
    }

    fun formatCountdown(millis: Long): String {
        val totalSeconds = max(0L, millis / 1000L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }
}
