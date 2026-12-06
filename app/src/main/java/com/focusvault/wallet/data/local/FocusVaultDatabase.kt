package com.focusvault.wallet.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.focusvault.wallet.data.local.dao.BlockedAppDao
import com.focusvault.wallet.data.local.dao.TransactionDao
import com.focusvault.wallet.data.local.dao.VirtualCardDao
import com.focusvault.wallet.data.local.dao.WalletDao
import com.focusvault.wallet.data.local.entity.BlockedAppEntity
import com.focusvault.wallet.data.local.entity.TransactionEntity
import com.focusvault.wallet.data.local.entity.VirtualCardEntity
import com.focusvault.wallet.data.local.entity.WalletEntity

@Database(
    entities = [
        WalletEntity::class,
        VirtualCardEntity::class,
        BlockedAppEntity::class,
        TransactionEntity::class
    ],
    version = 1,
    exportSchema = true
)
@TypeConverters(Converters::class)
abstract class FocusVaultDatabase : RoomDatabase() {
    abstract fun walletDao(): WalletDao
    abstract fun virtualCardDao(): VirtualCardDao
    abstract fun blockedAppDao(): BlockedAppDao
    abstract fun transactionDao(): TransactionDao

    companion object {
        @Volatile
        private var INSTANCE: FocusVaultDatabase? = null

        fun getInstance(context: Context): FocusVaultDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    FocusVaultDatabase::class.java,
                    "focusvault_wallet.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
