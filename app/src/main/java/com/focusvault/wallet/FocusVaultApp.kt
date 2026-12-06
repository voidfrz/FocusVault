package com.focusvault.wallet

import android.app.Application
import com.focusvault.wallet.data.local.FocusVaultDatabase
import com.focusvault.wallet.data.repository.InstalledAppsRepository
import com.focusvault.wallet.data.repository.WalletRepository
import com.focusvault.wallet.domain.PaymentFeedbackManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class FocusVaultApp : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: FocusVaultDatabase by lazy { FocusVaultDatabase.getInstance(this) }
    val walletRepository: WalletRepository by lazy { WalletRepository(database) }
    val installedAppsRepository: InstalledAppsRepository by lazy { InstalledAppsRepository(this) }
    val feedbackManager: PaymentFeedbackManager by lazy { PaymentFeedbackManager(this) }

    override fun onCreate() {
        super.onCreate()
        appScope.launch {
            walletRepository.ensureSeeded()
        }
    }
}
