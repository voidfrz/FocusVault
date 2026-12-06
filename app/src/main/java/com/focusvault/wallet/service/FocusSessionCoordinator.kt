package com.focusvault.wallet.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface FocusSessionState {
    data object Idle : FocusSessionState

    data class Running(
        val durationMinutes: Int,
        val totalMillis: Long,
        val remainingMillis: Long,
        val endElapsedRealtime: Long,
        val strictAppLock: Boolean,
        val motionDetection: Boolean,
        val motionWarningSecondsLeft: Int? = null
    ) : FocusSessionState

    data class ClaimableCoupon(
        val durationMinutes: Int,
        val baseCredits: Double,
        val bonusPercent: Int,
        val bonusCredits: Double,
        val isDeepWork: Boolean,
        val revealed: Boolean = false
    ) : FocusSessionState

    data class CompletedNoCoupon(
        val durationMinutes: Int,
        val baseCredits: Double,
        val dailyLimitReached: Boolean
    ) : FocusSessionState

    data class Forfeited(
        val reason: String
    ) : FocusSessionState
}

object FocusSessionCoordinator {
    private val _state = MutableStateFlow<FocusSessionState>(FocusSessionState.Idle)
    val state: StateFlow<FocusSessionState> = _state.asStateFlow()

    fun updateState(newState: FocusSessionState) {
        _state.value = newState
    }

    fun markCouponRevealed() {
        val current = _state.value
        if (current is FocusSessionState.ClaimableCoupon && !current.revealed) {
            _state.value = current.copy(revealed = true)
        }
    }

    fun resetToIdle() {
        _state.value = FocusSessionState.Idle
    }
}
