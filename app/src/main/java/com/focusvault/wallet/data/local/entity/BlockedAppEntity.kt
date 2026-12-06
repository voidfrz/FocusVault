package com.focusvault.wallet.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "blocked_apps")
data class BlockedAppEntity(
    @PrimaryKey val packageName: String,
    val appName: String,
    val costPerMinute: Double = 1.0,
    val unlockedUntilElapsedRealtime: Long = 0L,
    val activeSessionTotalMinutes: Int = 0
)
