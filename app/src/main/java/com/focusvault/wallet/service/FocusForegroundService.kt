package com.focusvault.wallet.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.focusvault.wallet.FocusVaultApp
import com.focusvault.wallet.MainActivity
import com.focusvault.wallet.R
import com.focusvault.wallet.domain.EconomyCalculator
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.random.Random

class FocusForegroundService : Service(), SensorEventListener {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var timerJob: Job? = null
    private var motionWarningJob: Job? = null

    private var sensorManager: SensorManager? = null
    private var accelerometer: Sensor? = null

    private var durationMinutes: Int = 25
    private var totalMillis: Long = 25 * 60_000L
    private var startElapsedRealtime: Long = 0L
    private var endElapsedRealtime: Long = 0L
    private var strictAppLock: Boolean = true
    private var motionDetection: Boolean = false
    private var creditsPerMinute: Double = 1.0
    private var consecutiveMotionHits: Int = 0
    private var isWarningActive: Boolean = false
    private var sessionEnded: Boolean = false

    private val lifecycleObserver = object : DefaultLifecycleObserver {
        override fun onStop(owner: LifecycleOwner) {
            if (!sessionEnded && strictAppLock) {
                val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
                val isScreenOn = powerManager?.isInteractive ?: true
                if (isScreenOn) {
                    forfeitSession("Strict App Lock triggered: you left FocusVault during an active session.")
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        sensorManager = getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        ProcessLifecycleOwner.get().lifecycle.addObserver(lifecycleObserver)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                durationMinutes = intent.getIntExtra(EXTRA_DURATION_MINUTES, 25).coerceAtLeast(1)
                strictAppLock = intent.getBooleanExtra(EXTRA_STRICT_APP_LOCK, true)
                motionDetection = intent.getBooleanExtra(EXTRA_MOTION_DETECTION, false)
                creditsPerMinute = intent.getDoubleExtra(EXTRA_CREDITS_PER_MINUTE, 1.0)
                startFocusSession()
            }
            ACTION_CANCEL -> {
                forfeitSession("Focus session cancelled early. Pending credits were forfeited.")
            }
            ACTION_FORFEIT_STRICT -> {
                val reason = intent.getStringExtra(EXTRA_FORFEIT_REASON)
                    ?: "Strict App Lock triggered: navigated away from Focus screen."
                forfeitSession(reason)
            }
        }
        return START_NOT_STICKY
    }

    private fun startFocusSession() {
        timerJob?.cancel()
        motionWarningJob?.cancel()
        sessionEnded = false
        isWarningActive = false
        consecutiveMotionHits = 0

        totalMillis = durationMinutes * 60_000L
        startElapsedRealtime = SystemClock.elapsedRealtime()
        endElapsedRealtime = startElapsedRealtime + totalMillis

        val initialState = FocusSessionState.Running(
            durationMinutes = durationMinutes,
            totalMillis = totalMillis,
            remainingMillis = totalMillis,
            endElapsedRealtime = endElapsedRealtime,
            strictAppLock = strictAppLock,
            motionDetection = motionDetection,
            motionWarningSecondsLeft = null
        )
        FocusSessionCoordinator.updateState(initialState)

        val notification = buildNotification(totalMillis, null)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        if (motionDetection && accelerometer != null) {
            sensorManager?.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_NORMAL)
        }

        timerJob = serviceScope.launch {
            while (isActive && !sessionEnded) {
                val now = SystemClock.elapsedRealtime()
                val remaining = (endElapsedRealtime - now).coerceAtLeast(0L)
                val currentWarning = (FocusSessionCoordinator.state.value as? FocusSessionState.Running)
                    ?.motionWarningSecondsLeft

                FocusSessionCoordinator.updateState(
                    FocusSessionState.Running(
                        durationMinutes = durationMinutes,
                        totalMillis = totalMillis,
                        remainingMillis = remaining,
                        endElapsedRealtime = endElapsedRealtime,
                        strictAppLock = strictAppLock,
                        motionDetection = motionDetection,
                        motionWarningSecondsLeft = currentWarning
                    )
                )

                val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                manager.notify(NOTIFICATION_ID, buildNotification(remaining, currentWarning))

                if (remaining <= 0L) {
                    completeSession()
                    break
                }
                delay(1000L)
            }
        }
    }

    private fun completeSession() {
        if (sessionEnded) return
        sessionEnded = true
        cleanupSensorsAndJobs()

        val app = application as FocusVaultApp
        val baseCredits = EconomyCalculator.calculateFocusPayout(durationMinutes, creditsPerMinute)
        val percentRange = EconomyCalculator.couponPercentRange(durationMinutes)

        serviceScope.launch {
            val todayCoupons = if (percentRange != null) {
                withContext(Dispatchers.IO) {
                    app.walletRepository.getTodayFocusBonusCouponCount()
                }
            } else {
                0
            }

            if (percentRange == null || todayCoupons >= 2) {
                val dailyLimitReached = percentRange != null && todayCoupons >= 2
                withContext(Dispatchers.IO) {
                    val cards = app.walletRepository.cardsFlow.firstOrNull().orEmpty()
                    val selectedLast4 = cards.firstOrNull { it.isSelected }?.last4 ?: "4092"
                    app.walletRepository.recordFocusCompletion(
                        durationMinutes = durationMinutes,
                        baseCredits = baseCredits,
                        bonusCredits = 0.0,
                        cardLast4 = selectedLast4
                    )
                }
                FocusSessionCoordinator.updateState(
                    FocusSessionState.CompletedNoCoupon(
                        durationMinutes = durationMinutes,
                        baseCredits = baseCredits,
                        dailyLimitReached = dailyLimitReached
                    )
                )
            } else {
                val bonusPercent = Random.nextInt(percentRange.first, percentRange.last + 1)
                val bonusCredits = EconomyCalculator.calculateCouponBonus(
                    basePayout = baseCredits,
                    durationMinutes = durationMinutes,
                    bonusPercent = bonusPercent
                )
                FocusSessionCoordinator.updateState(
                    FocusSessionState.ClaimableCoupon(
                        durationMinutes = durationMinutes,
                        baseCredits = baseCredits,
                        bonusPercent = bonusPercent,
                        bonusCredits = bonusCredits,
                        isDeepWork = durationMinutes >= 60,
                        revealed = false
                    )
                )
            }
            app.feedbackManager.triggerDoublePulseHaptic()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun forfeitSession(reason: String) {
        if (sessionEnded) return
        sessionEnded = true
        cleanupSensorsAndJobs()
        FocusSessionCoordinator.updateState(FocusSessionState.Forfeited(reason))
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun cleanupSensorsAndJobs() {
        timerJob?.cancel()
        motionWarningJob?.cancel()
        sensorManager?.unregisterListener(this)
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (sessionEnded || !motionDetection || event?.sensor?.type != Sensor.TYPE_ACCELEROMETER) return
        val elapsedSinceStart = SystemClock.elapsedRealtime() - startElapsedRealtime
        if (elapsedSinceStart < 2500L) return

        val x = event.values[0]
        val y = event.values[1]
        val z = event.values[2]
        val magnitude = sqrt(x * x + y * y + z * z)
        val linearDelta = abs(magnitude - SensorManager.GRAVITY_EARTH)

        if (linearDelta > 2.3f) {
            consecutiveMotionHits++
            if (consecutiveMotionHits >= 3 && !isWarningActive) {
                startMotionWarningCountdown()
            }
        } else if (linearDelta < 0.9f) {
            consecutiveMotionHits = 0
        }
    }

    private fun startMotionWarningCountdown() {
        if (isWarningActive || sessionEnded) return
        isWarningActive = true
        val feedback = (application as? FocusVaultApp)?.feedbackManager

        motionWarningJob?.cancel()
        motionWarningJob = serviceScope.launch {
            for (sec in 5 downTo 1) {
                if (sessionEnded) return@launch
                val current = FocusSessionCoordinator.state.value as? FocusSessionState.Running ?: break
                FocusSessionCoordinator.updateState(current.copy(motionWarningSecondsLeft = sec))
                feedback?.triggerWarningPulseHaptic()
                delay(1000L)
            }
            if (!sessionEnded) {
                forfeitSession("Motion Detection triggered: phone moved excessively during Focus.")
            }
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun buildNotification(remainingMillis: Long, warningSeconds: Int?): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            putExtra(MainActivity.EXTRA_START_TAB, MainActivity.TAB_FOCUS)
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingOpen = PendingIntent.getActivity(
            this,
            101,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val cancelIntent = Intent(this, FocusForegroundService::class.java).apply {
            action = ACTION_CANCEL
        }
        val pendingCancel = PendingIntent.getService(
            this,
            102,
            cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val timeText = EconomyCalculator.formatCountdown(remainingMillis)
        val contentText = if (warningSeconds != null) {
            "Phone moved! Place down (${warningSeconds}s)"
        } else {
            "Time remaining: $timeText"
        }

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_vault_tile)
            .setContentTitle("FocusVault Session Active")
            .setContentText(contentText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pendingOpen)
            .addAction(0, "Give Up", pendingCancel)
            .build()
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Focus Timer",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Displays live monotonic countdown for active FocusVault sessions."
        }
        manager.createNotificationChannel(channel)
    }

    override fun onDestroy() {
        ProcessLifecycleOwner.get().lifecycle.removeObserver(lifecycleObserver)
        cleanupSensorsAndJobs()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "focus_timer_channel"
        private const val NOTIFICATION_ID = 4092

        const val ACTION_START = "com.focusvault.wallet.action.START_FOCUS"
        const val ACTION_CANCEL = "com.focusvault.wallet.action.CANCEL_FOCUS"
        const val ACTION_FORFEIT_STRICT = "com.focusvault.wallet.action.FORFEIT_STRICT"

        const val EXTRA_DURATION_MINUTES = "extra_duration_minutes"
        const val EXTRA_STRICT_APP_LOCK = "extra_strict_app_lock"
        const val EXTRA_MOTION_DETECTION = "extra_motion_detection"
        const val EXTRA_CREDITS_PER_MINUTE = "extra_credits_per_minute"
        const val EXTRA_FORFEIT_REASON = "extra_forfeit_reason"

        fun start(
            context: Context,
            durationMinutes: Int,
            strictAppLock: Boolean,
            motionDetection: Boolean,
            creditsPerMinute: Double
        ) {
            val intent = Intent(context, FocusForegroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_DURATION_MINUTES, durationMinutes)
                putExtra(EXTRA_STRICT_APP_LOCK, strictAppLock)
                putExtra(EXTRA_MOTION_DETECTION, motionDetection)
                putExtra(EXTRA_CREDITS_PER_MINUTE, creditsPerMinute)
            }
            context.startForegroundService(intent)
        }

        fun cancel(context: Context) {
            val intent = Intent(context, FocusForegroundService::class.java).apply {
                action = ACTION_CANCEL
            }
            context.startService(intent)
        }

        fun forfeitStrict(context: Context, reason: String) {
            val intent = Intent(context, FocusForegroundService::class.java).apply {
                action = ACTION_FORFEIT_STRICT
                putExtra(EXTRA_FORFEIT_REASON, reason)
            }
            context.startService(intent)
        }
    }
}
