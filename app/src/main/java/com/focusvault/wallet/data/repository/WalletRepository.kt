package com.focusvault.wallet.data.repository

import android.os.SystemClock
import androidx.room.withTransaction
import com.focusvault.wallet.data.local.FocusVaultDatabase
import com.focusvault.wallet.data.local.entity.BlockedAppEntity
import com.focusvault.wallet.data.local.entity.TransactionEntity
import com.focusvault.wallet.data.local.entity.TransactionType
import com.focusvault.wallet.data.local.entity.VirtualCardEntity
import com.focusvault.wallet.data.local.entity.WalletEntity
import com.focusvault.wallet.domain.EconomyCalculator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

import java.util.Calendar

sealed interface OperationResult {
    data object Success : OperationResult
    data class Error(val message: String) : OperationResult
}

data class RelockResult(
    val refundedCredits: Double,
    val appName: String
)

class WalletRepository(
    private val database: FocusVaultDatabase
) {
    private val walletDao = database.walletDao()
    private val cardDao = database.virtualCardDao()
    private val blockedAppDao = database.blockedAppDao()
    private val transactionDao = database.transactionDao()

    val walletFlow: Flow<WalletEntity> = walletDao.observeWallet().map { it ?: WalletEntity() }
    val cardsFlow: Flow<List<VirtualCardEntity>> = cardDao.observeCards()
    val blockedAppsFlow: Flow<List<BlockedAppEntity>> = blockedAppDao.observeAll()
    val transactionsFlow: Flow<List<TransactionEntity>> = transactionDao.observeAll()

    suspend fun ensureSeeded() {
        database.withTransaction {
            if (walletDao.getWallet() == null) {
                walletDao.upsert(
                    WalletEntity(
                        id = 1,
                        availableCredits = 15.0,
                        totalEarnedCredits = 15.0,
                        totalSpentCredits = 0.0,
                        creditsPerFocusMinute = 1.0,
                        creditsPerUnlockMinute = 1.0,
                        blockListRemovalFee = 25.0
                    )
                )
            }
            if (cardDao.getCards().isEmpty()) {
                cardDao.insertAll(
                    listOf(
                        VirtualCardEntity(
                            id = 1,
                            cardName = "Focus Debit",
                            last4 = "4092",
                            rateMultiplier = 1.0,
                            themeStyle = "OBSIDIAN",
                            isSelected = true
                        ),
                        VirtualCardEntity(
                            id = 2,
                            cardName = "Emergency Reserve",
                            last4 = "8814",
                            rateMultiplier = 1.0,
                            themeStyle = "GOLD",
                            isSelected = false
                        )
                    )
                )
            }
            if (transactionDao.count() == 0) {
                transactionDao.insert(
                    TransactionEntity(
                        type = TransactionType.BONUS_COUPON,
                        title = "Welcome Bonus",
                        amount = 15.0,
                        timestamp = System.currentTimeMillis(),
                        cardLast4 = "4092"
                    )
                )
            }
        }
    }

    suspend fun getWalletSnapshot(): WalletEntity {
        ensureSeeded()
        return walletDao.getWallet() ?: WalletEntity()
    }

    suspend fun selectCard(cardId: Int) {
        cardDao.selectCard(cardId)
    }

    suspend fun getBlockedApp(packageName: String): BlockedAppEntity? {
        return blockedAppDao.getByPackage(packageName)
    }

    fun observeBlockedApp(packageName: String): Flow<BlockedAppEntity?> {
        return blockedAppDao.observeByPackage(packageName)
    }

    suspend fun addBlockedApp(packageName: String, appName: String) {
        val wallet = getWalletSnapshot()
        val existing = blockedAppDao.getByPackage(packageName)
        if (existing == null) {
            blockedAppDao.upsert(
                BlockedAppEntity(
                    packageName = packageName,
                    appName = appName,
                    costPerMinute = wallet.creditsPerUnlockMinute,
                    unlockedUntilElapsedRealtime = 0L,
                    activeSessionTotalMinutes = 0
                )
            )
        }
    }

    suspend fun updateAppCostPerMinute(packageName: String, costPerMinute: Double) {
        val clamped = EconomyCalculator.roundCredits(costPerMinute.coerceIn(0.5, 25.0))
        blockedAppDao.updateCostPerMinute(packageName, clamped)
    }

    suspend fun removeBlockedAppWithFee(packageName: String): OperationResult {
        ensureSeeded()
        return database.withTransaction {
            val wallet = walletDao.getWallet() ?: return@withTransaction OperationResult.Error("Wallet not initialized.")
            val app = blockedAppDao.getByPackage(packageName)
                ?: return@withTransaction OperationResult.Error("App is not on the blocklist.")
            val fee = wallet.blockListRemovalFee
            if (wallet.availableCredits < fee) {
                return@withTransaction OperationResult.Error(
                    "Need ${EconomyCalculator.formatCredits(fee)} to remove ${app.appName}."
                )
            }
            walletDao.upsert(
                wallet.copy(
                    availableCredits = EconomyCalculator.roundCredits(wallet.availableCredits - fee),
                    totalSpentCredits = EconomyCalculator.roundCredits(wallet.totalSpentCredits + fee)
                )
            )
            transactionDao.insert(
                TransactionEntity(
                    type = TransactionType.FEE_UNBLOCK_APP,
                    title = "Removed ${app.appName} from Vault",
                    amount = -fee,
                    timestamp = System.currentTimeMillis(),
                    cardLast4 = null
                )
            )
            blockedAppDao.deleteByPackage(packageName)
            OperationResult.Success
        }
    }

    suspend fun unlockApp(
        packageName: String,
        minutes: Int,
        cardLast4: String,
        cardRateMultiplier: Double,
        nowElapsedRealtime: Long = SystemClock.elapsedRealtime()
    ): Result<Long> {
        ensureSeeded()
        return database.withTransaction {
            val wallet = walletDao.getWallet()
                ?: return@withTransaction Result.failure(IllegalStateException("Wallet missing"))
            val app = blockedAppDao.getByPackage(packageName)
                ?: return@withTransaction Result.failure(IllegalStateException("Blocked app not found"))

            val totalCost = EconomyCalculator.calculateUnlockCost(
                durationMinutes = minutes,
                costPerMinute = app.costPerMinute,
                cardRateMultiplier = cardRateMultiplier
            )
            if (wallet.availableCredits < totalCost) {
                return@withTransaction Result.failure(IllegalStateException("Insufficient credits"))
            }

            val baseElapsed = maxOf(nowElapsedRealtime, app.unlockedUntilElapsedRealtime)
            val newUnlockedUntil = baseElapsed + (minutes * 60_000L)
            val previousRemainingMinutes = if (app.unlockedUntilElapsedRealtime > nowElapsedRealtime) {
                ((app.unlockedUntilElapsedRealtime - nowElapsedRealtime) / 60_000.0).toInt()
            } else {
                0
            }
            val newTotalMinutes = previousRemainingMinutes + minutes

            walletDao.upsert(
                wallet.copy(
                    availableCredits = EconomyCalculator.roundCredits(wallet.availableCredits - totalCost),
                    totalSpentCredits = EconomyCalculator.roundCredits(wallet.totalSpentCredits + totalCost)
                )
            )
            blockedAppDao.updateUnlockWindow(
                packageName = packageName,
                unlockedUntilElapsedRealtime = newUnlockedUntil,
                totalMinutes = newTotalMinutes
            )
            transactionDao.insert(
                TransactionEntity(
                    type = TransactionType.SPEND_UNLOCK,
                    title = "Unlocked ${app.appName} (${minutes}m)",
                    amount = -totalCost,
                    timestamp = System.currentTimeMillis(),
                    cardLast4 = cardLast4
                )
            )
            Result.success(newUnlockedUntil)
        }
    }

    suspend fun relockAndRefundApp(
        packageName: String,
        nowElapsedRealtime: Long = SystemClock.elapsedRealtime()
    ): Result<RelockResult> {
        ensureSeeded()
        return database.withTransaction {
            val wallet = walletDao.getWallet()
                ?: return@withTransaction Result.failure(IllegalStateException("Wallet missing"))
            val app = blockedAppDao.getByPackage(packageName)
                ?: return@withTransaction Result.failure(IllegalStateException("App not found"))

            val remainingMillis = (app.unlockedUntilElapsedRealtime - nowElapsedRealtime).coerceAtLeast(0L)
            val refund = EconomyCalculator.calculateRelockRefund(
                remainingMillis = remainingMillis,
                activeSessionTotalMinutes = app.activeSessionTotalMinutes,
                costPerMinute = app.costPerMinute
            )

            blockedAppDao.updateUnlockWindow(
                packageName = packageName,
                unlockedUntilElapsedRealtime = 0L,
                totalMinutes = 0
            )

            if (refund > 0.0) {
                walletDao.upsert(
                    wallet.copy(
                        availableCredits = EconomyCalculator.roundCredits(wallet.availableCredits + refund),
                        totalSpentCredits = EconomyCalculator.roundCredits(
                            (wallet.totalSpentCredits - refund).coerceAtLeast(0.0)
                        )
                    )
                )
                transactionDao.insert(
                    TransactionEntity(
                        type = TransactionType.REFUND_RELOCK,
                        title = "Early Re-lock Refund (${app.appName})",
                        amount = refund,
                        timestamp = System.currentTimeMillis(),
                        cardLast4 = null
                    )
                )
            }
            Result.success(RelockResult(refundedCredits = refund, appName = app.appName))
        }
    }

    suspend fun clearExpiredUnlockIfNeeded(
        packageName: String,
        nowElapsedRealtime: Long = SystemClock.elapsedRealtime()
    ) {
        val app = blockedAppDao.getByPackage(packageName) ?: return
        if (app.unlockedUntilElapsedRealtime in 1L..nowElapsedRealtime) {
            blockedAppDao.updateUnlockWindow(packageName, 0L, 0)
        }
    }

    suspend fun getTodayFocusBonusCouponCount(): Int {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startOfDay = cal.timeInMillis
        cal.add(Calendar.DAY_OF_YEAR, 1)
        val endOfDay = cal.timeInMillis
        return transactionDao.countFocusBonusCouponsInRange(startOfDay, endOfDay)
    }

    suspend fun recordFocusCompletion(
        durationMinutes: Int,
        baseCredits: Double,
        bonusCredits: Double,
        cardLast4: String? = "4092"
    ) {
        ensureSeeded()
        database.withTransaction {
            val wallet = walletDao.getWallet() ?: return@withTransaction
            val totalPayout = EconomyCalculator.roundCredits(baseCredits + bonusCredits)
            val now = System.currentTimeMillis()

            walletDao.upsert(
                wallet.copy(
                    availableCredits = EconomyCalculator.roundCredits(wallet.availableCredits + totalPayout),
                    totalEarnedCredits = EconomyCalculator.roundCredits(wallet.totalEarnedCredits + totalPayout)
                )
            )
            transactionDao.insert(
                TransactionEntity(
                    type = TransactionType.EARN_FOCUS,
                    title = "Deep Focus (${durationMinutes}m)",
                    amount = EconomyCalculator.roundCredits(baseCredits),
                    timestamp = now,
                    cardLast4 = cardLast4
                )
            )
            if (bonusCredits > 0.0) {
                transactionDao.insert(
                    TransactionEntity(
                        type = TransactionType.BONUS_COUPON,
                        title = "Bonus Coupon",
                        amount = EconomyCalculator.roundCredits(bonusCredits),
                        timestamp = now + 1L,
                        cardLast4 = cardLast4
                    )
                )
            }
        }
    }
}
