package com.focusvault.wallet.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.focusvault.wallet.data.local.entity.BlockedAppEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BlockedAppDao {
    @Query("SELECT * FROM blocked_apps ORDER BY appName COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<BlockedAppEntity>>

    @Query("SELECT * FROM blocked_apps ORDER BY appName COLLATE NOCASE ASC")
    suspend fun getAll(): List<BlockedAppEntity>

    @Query("SELECT * FROM blocked_apps WHERE packageName = :packageName LIMIT 1")
    suspend fun getByPackage(packageName: String): BlockedAppEntity?

    @Query("SELECT * FROM blocked_apps WHERE packageName = :packageName LIMIT 1")
    fun observeByPackage(packageName: String): Flow<BlockedAppEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(app: BlockedAppEntity)

    @Query("UPDATE blocked_apps SET costPerMinute = :costPerMinute WHERE packageName = :packageName")
    suspend fun updateCostPerMinute(packageName: String, costPerMinute: Double)

    @Query(
        "UPDATE blocked_apps " +
            "SET unlockedUntilElapsedRealtime = :unlockedUntilElapsedRealtime, " +
            "activeSessionTotalMinutes = :totalMinutes " +
            "WHERE packageName = :packageName"
    )
    suspend fun updateUnlockWindow(
        packageName: String,
        unlockedUntilElapsedRealtime: Long,
        totalMinutes: Int
    )

    @Query("DELETE FROM blocked_apps WHERE packageName = :packageName")
    suspend fun deleteByPackage(packageName: String)
}
