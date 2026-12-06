package com.focusvault.wallet.ui.focus

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.focusvault.wallet.FocusVaultApp
import com.focusvault.wallet.data.local.entity.WalletEntity
import com.focusvault.wallet.service.FocusForegroundService
import com.focusvault.wallet.service.FocusSessionCoordinator
import com.focusvault.wallet.service.FocusSessionState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FocusViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as FocusVaultApp
    private val repository = app.walletRepository

    val sessionState: StateFlow<FocusSessionState> = FocusSessionCoordinator.state

    val walletState: StateFlow<WalletEntity> = repository.walletFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = WalletEntity()
    )

    private val _selectedMinutes = MutableStateFlow(25)
    val selectedMinutes: StateFlow<Int> = _selectedMinutes.asStateFlow()

    private val _strictAppLock = MutableStateFlow(true)
    val strictAppLock: StateFlow<Boolean> = _strictAppLock.asStateFlow()

    private val _motionDetection = MutableStateFlow(false)
    val motionDetection: StateFlow<Boolean> = _motionDetection.asStateFlow()

    fun selectMinutes(minutes: Int) {
        _selectedMinutes.value = minutes.coerceIn(5, 120)
    }

    fun setStrictAppLock(enabled: Boolean) {
        _strictAppLock.value = enabled
    }

    fun setMotionDetection(enabled: Boolean) {
        _motionDetection.value = enabled
    }

    fun startSession(context: Context) {
        app.feedbackManager.triggerLightTapHaptic()
        FocusForegroundService.start(
            context = context,
            durationMinutes = _selectedMinutes.value,
            strictAppLock = _strictAppLock.value,
            motionDetection = _motionDetection.value,
            creditsPerMinute = walletState.value.creditsPerFocusMinute
        )
    }

    fun cancelSession(context: Context) {
        FocusForegroundService.cancel(context)
    }

    fun revealAndClaimCoupon() {
        val current = sessionState.value
        if (current !is FocusSessionState.ClaimableCoupon || current.revealed) return
        FocusSessionCoordinator.markCouponRevealed()
        app.feedbackManager.triggerCouponRevealHaptic()
        viewModelScope.launch {
            val cards = repository.cardsFlow.firstOrNull().orEmpty()
            val selectedLast4 = cards.firstOrNull { it.isSelected }?.last4 ?: "4092"
            repository.recordFocusCompletion(
                durationMinutes = current.durationMinutes,
                baseCredits = current.baseCredits,
                bonusCredits = current.bonusCredits,
                cardLast4 = selectedLast4
            )
        }
    }

    fun resetSessionToIdle() {
        FocusSessionCoordinator.resetToIdle()
    }
}
