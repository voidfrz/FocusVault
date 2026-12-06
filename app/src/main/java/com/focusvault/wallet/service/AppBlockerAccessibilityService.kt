package com.focusvault.wallet.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import com.focusvault.wallet.FocusVaultApp
import com.focusvault.wallet.data.local.entity.BlockedAppEntity
import com.focusvault.wallet.ui.lock.LockActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

class AppBlockerAccessibilityService : AccessibilityService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val blockedAppsCache = ConcurrentHashMap<String, BlockedAppEntity>()

    @Volatile
    private var currentForegroundPackage: String? = null

    @Volatile
    private var homePackages: Set<String> = emptySet()

    @Volatile
    private var imePackages: Set<String> = emptySet()

    private var expirationJob: Job? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        val app = application as FocusVaultApp
        homePackages = app.installedAppsRepository.getHomeLauncherPackages()
        imePackages = loadImePackages()

        serviceScope.launch {
            app.walletRepository.blockedAppsFlow.collect { list ->
                blockedAppsCache.clear()
                list.forEach { blockedAppsCache[it.packageName] = it }

                val activePkg = currentForegroundPackage
                if (activePkg != null) {
                    val blocked = blockedAppsCache[activePkg]
                    if (blocked != null) {
                        handleBlockedAppForeground(blocked)
                    }
                }
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null || event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return

        if (shouldIgnorePackage(pkg)) {
            if (pkg in homePackages) {
                currentForegroundPackage = pkg
                expirationJob?.cancel()
            }
            return
        }

        currentForegroundPackage = pkg
        val blocked = blockedAppsCache[pkg]
        if (blocked == null) {
            expirationJob?.cancel()
            return
        }

        handleBlockedAppForeground(blocked)
    }

    private fun handleBlockedAppForeground(blocked: BlockedAppEntity) {
        val now = SystemClock.elapsedRealtime()
        if (now < blocked.unlockedUntilElapsedRealtime) {
            scheduleExpirationLock(blocked.packageName, blocked.unlockedUntilElapsedRealtime)
        } else {
            expirationJob?.cancel()
            if (blocked.unlockedUntilElapsedRealtime > 0L) {
                serviceScope.launch {
                    (application as FocusVaultApp).walletRepository
                        .clearExpiredUnlockIfNeeded(blocked.packageName, now)
                }
            }
            launchLockScreen(blocked.packageName)
        }
    }

    private fun scheduleExpirationLock(packageName: String, unlockedUntilElapsedRealtime: Long) {
        expirationJob?.cancel()
        val delayMs = (unlockedUntilElapsedRealtime - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
        expirationJob = serviceScope.launch {
            delay(delayMs)
            val now = SystemClock.elapsedRealtime()
            val latest = blockedAppsCache[packageName]
            if (currentForegroundPackage == packageName &&
                latest != null &&
                now >= latest.unlockedUntilElapsedRealtime
            ) {
                (application as FocusVaultApp).walletRepository
                    .clearExpiredUnlockIfNeeded(packageName, now)
                launchLockScreen(packageName)
            }
        }
    }

    private fun launchLockScreen(packageName: String) {
        val intent = Intent(this, LockActivity::class.java).apply {
            putExtra(LockActivity.EXTRA_PACKAGE_NAME, packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        startActivity(intent)
    }

    private fun shouldIgnorePackage(pkg: String): Boolean {
        if (pkg == packageName) return true
        if (pkg == "com.android.systemui") return true
        if (pkg in homePackages) return true
        if (pkg in imePackages) return true
        return false
    }

    private fun loadImePackages(): Set<String> {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager ?: return emptySet()
        return imm.enabledInputMethodList.mapNotNull { it.packageName }.toSet()
    }

    override fun onInterrupt() {
        expirationJob?.cancel()
    }

    override fun onDestroy() {
        expirationJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }
}
