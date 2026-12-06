package com.focusvault.wallet.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.focusvault.wallet.data.local.entity.TransactionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions ORDER BY timestamp DESC, id DESC")
    fun observeAll(): Flow<List<TransactionEntity>>

    @Query("SELECT COUNT(*) FROM transactions")
    suspend fun count(): Int

    @Query(
        "SELECT COUNT(*) FROM transactions " +
            "WHERE type = 'BONUS_COUPON' " +
            "AND title != 'Welcome Bonus' " +
            "AND timestamp >= :startOfDayMillis " +
            "AND timestamp < :endOfDayMillis"
    )
    suspend fun countFocusBonusCouponsInRange(
        startOfDayMillis: Long,
        endOfDayMillis: Long
    ): Int

    @Insert
    suspend fun insert(transaction: TransactionEntity): Long
}
