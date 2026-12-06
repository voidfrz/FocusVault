package com.focusvault.wallet

import com.focusvault.wallet.domain.EconomyCalculator
import org.junit.Assert.assertEquals
import org.junit.Test

class EconomyCalculatorTest {

    @Test
    fun focusPayout_matchesDurationAndRate() {
        assertEquals(25.0, EconomyCalculator.calculateFocusPayout(25, 1.0), 0.001)
        assertEquals(37.5, EconomyCalculator.calculateFocusPayout(25, 1.5), 0.001)
    }

    @Test
    fun unlockCost_scalesWithDurationRateAndCardMultiplier() {
        assertEquals(15.0, EconomyCalculator.calculateUnlockCost(15, 1.0, 1.0), 0.001)
        assertEquals(30.0, EconomyCalculator.calculateUnlockCost(15, 2.0, 1.0), 0.001)
    }

    @Test
    fun relockRefund_calculatesProRataUnusedMinutes() {
        val tenMinutesMillis = 10 * 60_000L
        val refund = EconomyCalculator.calculateRelockRefund(
            remainingMillis = tenMinutesMillis,
            activeSessionTotalMinutes = 15,
            costPerMinute = 1.5
        )
        assertEquals(15.0, refund, 0.001)
    }

    @Test
    fun relockRefund_clampsToZeroWhenExpired() {
        val refund = EconomyCalculator.calculateRelockRefund(
            remainingMillis = 0L,
            activeSessionTotalMinutes = 15,
            costPerMinute = 1.0
        )
        assertEquals(0.0, refund, 0.001)
    }

    @Test
    fun couponBonus_scalesWithSessionDuration() {
        assertEquals(0.0, EconomyCalculator.calculateCouponBonus(25.0, 25, 10), 0.001)
        assertEquals(4.5, EconomyCalculator.calculateCouponBonus(45.0, 45, 10), 0.001)
        assertEquals(6.75, EconomyCalculator.calculateCouponBonus(45.0, 45, 25), 0.001)
        assertEquals(15.0, EconomyCalculator.calculateCouponBonus(60.0, 60, 25), 0.001)
    }

    @Test
    fun formatCredits_usesTwoDecimals() {
        assertEquals("145.00 CR", EconomyCalculator.formatCredits(145.0))
        assertEquals("-15.00 CR", EconomyCalculator.formatSignedCredits(-15.0))
        assertEquals("+25.00 CR", EconomyCalculator.formatSignedCredits(25.0))
    }
}
