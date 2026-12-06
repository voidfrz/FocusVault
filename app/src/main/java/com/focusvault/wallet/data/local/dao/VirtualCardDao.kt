package com.focusvault.wallet.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.focusvault.wallet.data.local.entity.VirtualCardEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface VirtualCardDao {
    @Query("SELECT * FROM virtual_cards ORDER BY id ASC")
    fun observeCards(): Flow<List<VirtualCardEntity>>

    @Query("SELECT * FROM virtual_cards ORDER BY id ASC")
    suspend fun getCards(): List<VirtualCardEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(cards: List<VirtualCardEntity>)

    @Query("UPDATE virtual_cards SET isSelected = (id = :cardId)")
    suspend fun selectCard(cardId: Int)
}
