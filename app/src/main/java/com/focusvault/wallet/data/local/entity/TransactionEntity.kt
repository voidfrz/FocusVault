package com.focusvault.wallet.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class TransactionType {
    EARN_FOCUS,
    BONUS_COUPON,
    SPEND_UNLOCK,
    REFUND_RELOCK,
    FEE_UNBLOCK_APP
}

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val type: TransactionType,
    val title: String,
    val amount: Double,
    val timestamp: Long,
    val cardLast4: String? = null
)
