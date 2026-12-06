package com.focusvault.wallet.ui.wallet

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.focusvault.wallet.FocusVaultApp
import com.focusvault.wallet.data.local.entity.BlockedAppEntity
import com.focusvault.wallet.data.local.entity.TransactionEntity
import com.focusvault.wallet.data.local.entity.VirtualCardEntity
import com.focusvault.wallet.data.local.entity.WalletEntity
import com.focusvault.wallet.domain.EconomyCalculator
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ActiveUnlockItem(
    val app: BlockedAppEntity,
    val remainingMillis: Long,
    val estimatedRefund: Double
)

data class WalletUiState(
    val wallet: WalletEntity = WalletEntity(),
    val cards: List<VirtualCardEntity> = emptyList(),
    val activeUnlocks: List<ActiveUnlockItem> = emptyList(),
    val blockedApps: List<BlockedAppEntity> = emptyList(),
    val transactions: List<TransactionEntity> = emptyList()
)

class WalletViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as FocusVaultApp
    private val repository = app.walletRepository

    private val elapsedTickerFlow = flow {
        while (true) {
            emit(SystemClock.elapsedRealtime())
            delay(1000L)
        }
    }

    val uiState: StateFlow<WalletUiState> = combine(
        repository.walletFlow,
        repository.cardsFlow,
        repository.blockedAppsFlow,
        repository.transactionsFlow,
        elapsedTickerFlow
    ) { wallet, cards, blockedApps, transactions, nowElapsed ->
        val active = blockedApps
            .filter { it.unlockedUntilElapsedRealtime > nowElapsed }
            .map { blocked ->
                val remaining = (blocked.unlockedUntilElapsedRealtime - nowElapsed).coerceAtLeast(0L)
                val refund = EconomyCalculator.calculateRelockRefund(
                    remainingMillis = remaining,
                    activeSessionTotalMinutes = blocked.activeSessionTotalMinutes,
                    costPerMinute = blocked.costPerMinute
                )
                ActiveUnlockItem(
                    app = blocked,
                    remainingMillis = remaining,
                    estimatedRefund = refund
                )
            }
        WalletUiState(
            wallet = wallet,
            cards = cards,
            activeUnlocks = active,
            blockedApps = blockedApps,
            transactions = transactions
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = WalletUiState()
    )

    private val _flipCount = MutableStateFlow(0)
    val flipCount: StateFlow<Int> = _flipCount.asStateFlow()

    private val _selectedReceipt = MutableStateFlow<TransactionEntity?>(null)
    val selectedReceipt: StateFlow<TransactionEntity?> = _selectedReceipt.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    fun flipNextCard() {
        val cards = uiState.value.cards
        if (cards.isEmpty()) return
        val currentIdx = cards.indexOfFirst { it.isSelected }.coerceAtLeast(0)
        val nextCard = cards[(currentIdx + 1) % cards.size]
        _flipCount.value += 1
        app.feedbackManager.triggerLightTapHaptic()
        viewModelScope.launch {
            repository.selectCard(nextCard.id)
        }
    }

    fun selectCard(cardId: Int) {
        viewModelScope.launch {
            repository.selectCard(cardId)
        }
    }

    fun relockAndRefund(packageName: String) {
        viewModelScope.launch {
            val result = repository.relockAndRefundApp(packageName)
            result.onSuccess { res ->
                app.feedbackManager.triggerDoublePulseHaptic()
                _statusMessage.value = if (res.refundedCredits > 0.0) {
                    "Re-locked ${res.appName}. Refunded ${EconomyCalculator.formatCredits(res.refundedCredits)}."
                } else {
                    "Re-locked ${res.appName}."
                }
            }
        }
    }

    fun openReceipt(transaction: TransactionEntity) {
        _selectedReceipt.value = transaction
    }

    fun closeReceipt() {
        _selectedReceipt.value = null
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }
}
