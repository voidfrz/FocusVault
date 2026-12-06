package com.focusvault.wallet.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "wallet")
data class WalletEntity(
    @PrimaryKey val id: Int = 1,
    val availableCredits: Double = 15.0,
    val totalEarnedCredits: Double = 15.0,
    val totalSpentCredits: Double = 0.0,
    val creditsPerFocusMinute: Double = 1.0,
    val creditsPerUnlockMinute: Double = 1.0,
    val blockListRemovalFee: Double = 25.0
)
