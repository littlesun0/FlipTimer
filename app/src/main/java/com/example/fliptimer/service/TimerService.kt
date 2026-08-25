package com.example.fliptimer.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import com.example.fliptimer.MainActivity
import com.example.fliptimer.R
import com.example.fliptimer.data.repository.ModeRepository
import com.example.fliptimer.data.repository.TimerRepository
import com.example.fliptimer.domain.DeviceOrientation
import com.example.fliptimer.domain.FeedbackManager
import com.example.fliptimer.domain.OrientationDetector
import com.example.fliptimer.domain.TimerManager
import com.example.fliptimer.domain.TimerMode
import com.example.fliptimer.util.TimeFormatter
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import javax.inject.Inject

/**
 * Service 状态（供外部观察）
 */
data class ServiceState(
    val isRunning: Boolean = false,
    val isTiming: Boolean = false,
    val elapsedMs: Long = 0
)

@AndroidEntryPoint
class TimerService : Service() {

    @Inject lateinit var orientationDetector: OrientationDetector
    @Inject lateinit var timerManager: TimerManager
    @Inject lateinit var timerRepository: TimerRepository
    @Inject lateinit var feedbackManager: FeedbackManager
    @Inject lateinit var modeRepository: ModeRepository

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var wakeLock: PowerManager.WakeLock? = null
    private var orientationJob: Job? = null
    private var notificationUpdateJob: Job? = null
    private var modeJob: Job? = null

    private val _serviceState = MutableStateFlow(ServiceState())
    val serviceState = _serviceState.asStateFlow()

    companion object {
        const val CHANNEL_ID = "flip_timer_channel"
        const val NOTIFICATION_ID = 1
        const val ACTION_STOP = "com.example.fliptimer.STOP_SERVICE"
        const val ACTION_MANUAL_START = "com.example.fliptimer.MANUAL_START"
        const val ACTION_MANUAL_STOP = "com.example.fliptimer.MANUAL_STOP"

        /** 判断 Service 是否正在运行 */
        var isServiceRunning = false
            private set

        private var runningInstance: TimerService? = null

        fun getInstanceState(): ServiceState {
            return runningInstance?.serviceState?.value ?: ServiceState()
        }
    }

    override fun onCreate() {
        super.onCreate()
        isServiceRunning = true
        runningInstance = this
        createNotificationChannel()
        observeMode()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_MANUAL_START -> {
                manualStart()
                return START_STICKY
            }
            ACTION_MANUAL_STOP -> {
                manualStop()
                return START_STICKY
            }
        }

        val notification = buildNotification(false)
        startForeground(NOTIFICATION_ID, notification)

        syncMonitoringWithMode()

        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        isServiceRunning = false
        runningInstance = null
        orientationJob?.cancel()
        notificationUpdateJob?.cancel()
        modeJob?.cancel()

        if (timerManager.isRunning()) {
            timerManager.stop()
            try {
                runBlocking(Dispatchers.IO) {
                    withTimeout(500) {
                        timerRepository.markPendingAsInterrupted(System.currentTimeMillis())
                    }
                }
            } catch (_: Exception) {
                // onDestroy 期间写库超时或失败，下次启动时扫描恢复
            }
        }

        releaseWakeLock()
        scope.cancel()
        timerManager.destroy()
        super.onDestroy()
    }

    // ──────────────────────────────────────
    // 模式管理（自动 / 手动）
    // ──────────────────────────────────────

    /**
     * 监听模式变化：切换模式时若正在计时则停止当前计时，并同步传感器监听状态。
     */
    private fun observeMode() {
        modeJob?.cancel()
        modeJob = scope.launch(Dispatchers.Main) {
            var lastMode: TimerMode? = null
            modeRepository.mode.collect { mode ->
                val previous = lastMode
                lastMode = mode
                // 切换模式时，若有进行中的计时则先结束（保证状态一致）
                if (previous != null && previous != mode) {
                    onFlipFaceUp()
                }
                syncMonitoringWithMode()
            }
        }
    }

    /** 根据当前模式决定是否启动传感器监听（自动=监听，手动=关闭以省电并避免误触发） */
    private fun syncMonitoringWithMode() {
        if (modeRepository.mode.value == TimerMode.AUTO) {
            startOrientationMonitoring()
        } else {
            orientationJob?.cancel()
            orientationJob = null
        }
    }

    /** 手动模式：界面按钮触发开始计时 */
    private fun manualStart() {
        onFlipFaceDown()
    }

    /** 手动模式：界面按钮触发停止计时 */
    private fun manualStop() {
        onFlipFaceUp()
    }

    // ──────────────────────────────────────
    // 传感器监听
    // ──────────────────────────────────────

    private fun startOrientationMonitoring() {
        orientationJob?.cancel()
        orientationJob = scope.launch(Dispatchers.Main) {
            orientationDetector.orientationFlow().collect { orientation ->
                when (orientation) {
                    DeviceOrientation.FACE_DOWN -> onFlipFaceDown()
                    DeviceOrientation.FACE_UP -> onFlipFaceUp()
                    DeviceOrientation.UNKNOWN -> { /* no-op */ }
                }
            }
        }
    }

    private fun onFlipFaceDown() {
        if (timerManager.isRunning()) return // 已在计时，忽略重复翻转

        scope.launch(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            val recordId = timerRepository.startRecord(now)

            launch(Dispatchers.Main) {
                timerManager.start(recordId, now)
                acquireWakeLock(true)
                updateNotification(isTiming = true)
                startNotificationTick()
                _serviceState.value = ServiceState(isRunning = true, isTiming = true, elapsedMs = 0)
                feedbackManager.onTimerStart()
            }
        }
    }

    private fun onFlipFaceUp() {
        if (!timerManager.isRunning()) return // 未在计时，忽略

        val (_, endTime, durationMs) = timerManager.stop()
        releaseWakeLock()

        scope.launch(Dispatchers.IO) {
            timerRepository.finishRecord(endTime, durationMs)
        }

        notificationUpdateJob?.cancel()
        updateNotification(isTiming = false)
        _serviceState.value = ServiceState(isRunning = true, isTiming = false, elapsedMs = 0)
        feedbackManager.onTimerStop()
    }

    // ──────────────────────────────────────
    // 通知相关
    // ──────────────────────────────────────

    private fun createNotificationChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.notification_channel_desc)
            setShowBadge(false)
        }
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(isTiming: Boolean): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this, 1,
            Intent(this, TimerService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (isTiming) getString(R.string.notification_timing)
                    else getString(R.string.notification_idle)

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(if (isTiming) "00:00:00" else getString(R.string.status_idle))
            .setSmallIcon(android.R.drawable.ic_menu_recent_history)
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .addAction(android.R.drawable.ic_media_pause, "停止服务", stopIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun updateNotification(isTiming: Boolean, elapsedMs: Long = 0) {
        val title = if (isTiming) getString(R.string.notification_timing)
                    else getString(R.string.notification_idle)

        val content = if (isTiming) TimeFormatter.formatDuration(elapsedMs)
                      else getString(R.string.status_idle)

        val pendingIntent = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this, 1,
            Intent(this, TimerService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(content)
            .setSmallIcon(android.R.drawable.ic_menu_recent_history)
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .addAction(android.R.drawable.ic_media_pause, "停止服务", stopIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(NOTIFICATION_ID, notification)
    }

    /** 每秒更新通知栏计时数字 */
    private fun startNotificationTick() {
        notificationUpdateJob?.cancel()
        notificationUpdateJob = scope.launch {
            while (isActive && timerManager.isRunning()) {
                val elapsed = timerManager.getCurrentElapsedMs()
                updateNotification(isTiming = true, elapsedMs = elapsed)
                _serviceState.value = ServiceState(isRunning = true, isTiming = true, elapsedMs = elapsed)
                delay(1000)
            }
        }
    }

    // ──────────────────────────────────────
    // WakeLock
    // ──────────────────────────────────────

    private fun acquireWakeLock(withTimeout: Boolean) {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "FlipTimer:WakeLock"
        ).apply {
            if (withTimeout) {
                // 最长持有 4 小时，防止意外泄漏
                acquire(4 * 60 * 60 * 1000L)
            } else {
                acquire()
            }
        }
    }

    private fun releaseWakeLock() {
        if (wakeLock?.isHeld == true) {
            wakeLock?.release()
        }
        wakeLock = null
    }
}
