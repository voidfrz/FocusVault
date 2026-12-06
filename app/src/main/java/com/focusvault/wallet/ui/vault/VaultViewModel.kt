package com.focusvault.wallet.ui.vault

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.focusvault.wallet.FocusVaultApp
import com.focusvault.wallet.data.local.entity.BlockedAppEntity
import com.focusvault.wallet.data.local.entity.WalletEntity
import com.focusvault.wallet.data.repository.InstalledAppInfo
import com.focusvault.wallet.data.repository.OperationResult
import com.focusvault.wallet.domain.PermissionChecker
import com.focusvault.wallet.domain.ProtectionStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AppVaultRow(
    val packageName: String,
    val appName: String,
    val isBlocked: Boolean,
    val costPerMinute: Double
)

data class VaultUiState(
    val wallet: WalletEntity = WalletEntity(),
    val searchQuery: String = "",
    val apps: List<AppVaultRow> = emptyList(),
    val blockedCount: Int = 0,
    val isLoadingApps: Boolean = true,
    val protectionStatus: ProtectionStatus = ProtectionStatus(
        accessibilityEnabled = false,
        overlayGranted = false,
        batteryOptimizationIgnored = false,
        deviceAdminEnabled = false,
        notificationsGranted = true
    )
)

class VaultViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as FocusVaultApp
    private val walletRepo = app.walletRepository
    private val appsRepo = app.installedAppsRepository

    private val installedAppsFlow = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    private val isLoadingAppsFlow = MutableStateFlow(true)
    private val searchQueryFlow = MutableStateFlow("")
    private val protectionStatusFlow = MutableStateFlow(PermissionChecker.checkStatus(app))

    private val _pendingRemovalApp = MutableStateFlow<BlockedAppEntity?>(null)
    val pendingRemovalApp: StateFlow<BlockedAppEntity?> = _pendingRemovalApp.asStateFlow()

    private val _editingRateApp = MutableStateFlow<BlockedAppEntity?>(null)
    val editingRateApp: StateFlow<BlockedAppEntity?> = _editingRateApp.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    val uiState: StateFlow<VaultUiState> = combine(
        walletRepo.walletFlow,
        walletRepo.blockedAppsFlow,
        installedAppsFlow,
        searchQueryFlow,
        isLoadingAppsFlow
    ) { wallet, blockedList, installedList, query, loading ->
        val blockedMap = blockedList.associateBy { it.packageName }
        val merged = installedList
            .map { info ->
                val blocked = blockedMap[info.packageName]
                AppVaultRow(
                    packageName = info.packageName,
                    appName = info.appName,
                    isBlocked = blocked != null,
                    costPerMinute = blocked?.costPerMinute ?: wallet.creditsPerUnlockMinute
                )
            }
            .let { rows ->
                val trimmed = query.trim()
                if (trimmed.isEmpty()) rows
                else rows.filter {
                    it.appName.contains(trimmed, ignoreCase = true) ||
                        it.packageName.contains(trimmed, ignoreCase = true)
                }
            }
            .sortedWith(compareByDescending<AppVaultRow> { it.isBlocked }.thenBy { it.appName.lowercase() })

        VaultUiState(
            wallet = wallet,
            searchQuery = query,
            apps = merged,
            blockedCount = blockedList.size,
            isLoadingApps = loading,
            protectionStatus = protectionStatusFlow.value
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = VaultUiState(protectionStatus = protectionStatusFlow.value)
    )

    init {
        loadInstalledApps()
    }

    fun loadInstalledApps() {
        viewModelScope.launch {
            isLoadingAppsFlow.value = true
            installedAppsFlow.value = appsRepo.getLaunchableApps()
            isLoadingAppsFlow.value = false
        }
    }

    fun refreshProtectionStatus(context: Context) {
        protectionStatusFlow.value = PermissionChecker.checkStatus(context)
    }

    fun updateSearchQuery(query: String) {
        searchQueryFlow.value = query
    }

    fun onToggleBlock(row: AppVaultRow, shouldBlock: Boolean) {
        viewModelScope.launch {
            if (shouldBlock) {
                app.feedbackManager.triggerLightTapHaptic()
                walletRepo.addBlockedApp(row.packageName, row.appName)
                _feedbackMessage.value = "${row.appName} added to Vault."
            } else {
                val blocked = walletRepo.getBlockedApp(row.packageName) ?: return@launch
                _pendingRemovalApp.value = blocked
            }
        }
    }

    fun confirmRemovalWithFee() {
        val target = _pendingRemovalApp.value ?: return
        _pendingRemovalApp.value = null
        viewModelScope.launch {
            when (val res = walletRepo.removeBlockedAppWithFee(target.packageName)) {
                is OperationResult.Success -> {
                    app.feedbackManager.triggerDoublePulseHaptic()
                    _feedbackMessage.value = "Removed ${target.appName} from Vault."
                }
                is OperationResult.Error -> {
                    _feedbackMessage.value = res.message
                }
            }
        }
    }

    fun dismissRemovalDialog() {
        _pendingRemovalApp.value = null
    }

    fun openRateEditor(row: AppVaultRow) {
        if (!row.isBlocked) return
        viewModelScope.launch {
            _editingRateApp.value = walletRepo.getBlockedApp(row.packageName)
        }
    }

    fun saveAppRate(packageName: String, newRate: Double) {
        _editingRateApp.value = null
        viewModelScope.launch {
            walletRepo.updateAppCostPerMinute(packageName, newRate)
            _feedbackMessage.value = "Updated per-minute rate."
        }
    }

    fun dismissRateEditor() {
        _editingRateApp.value = null
    }

    fun clearFeedbackMessage() {
        _feedbackMessage.value = null
    }
}
