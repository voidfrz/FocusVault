package com.focusvault.wallet.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "virtual_cards")
data class VirtualCardEntity(
    @PrimaryKey val id: Int,
    val cardName: String,
    val last4: String,
    val rateMultiplier: Double,
    val themeStyle: String,
    val isSelected: Boolean
)
