package com.example.fliptimer.domain

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.sqrt

/**
 * 设备朝向枚举
 */
enum class DeviceOrientation {
    FACE_UP,    // 屏幕朝上
    FACE_DOWN,  // 屏幕朝下
    UNKNOWN     // 不确定（如侧放）
}

/**
 * 基于加速度计的屏幕朝向检测器。
 *
 * 判定逻辑：
 * - Z 轴重力分量 > +7.0 m/s² 且持续 > 500ms → FACE_UP
 * - Z 轴重力分量 < -7.0 m/s² 且持续 > 500ms → FACE_DOWN
 * - 两次翻转之间至少间隔 1.5 秒防抖
 */
@Singleton
class OrientationDetector @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val accelerometer = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    /** 低通滤波系数，值越小越平滑但响应越慢 */
    private val alpha = 0.2f

    /** 当前滤波后的加速度值（传感器线程写入，主线程读取，@Volatile 保证可见性） */
    @Volatile
    private var filteredX = 0f
    @Volatile
    private var filteredY = 0f
    @Volatile
    private var filteredZ = 0f

    /** 当前判定出的朝向（传感器线程写入，主线程通过 getCurrentOrientation() 读取） */
    @Volatile
    private var currentOrientation = DeviceOrientation.UNKNOWN

    /** 潜在新朝向 + 持续起始时间戳 */
    private var pendingOrientation: DeviceOrientation? = null
    private var pendingSince: Long = 0

    /** 上次有效翻转的时间（防抖） */
    private var lastFlipTime: Long = 0

    /** 屏幕朝下/朝上的 Z 轴阈值 (m/s²) */
    private val thresholdZ = 7.0f

    /** 翻转确认持续时间 (ms) */
    private val confirmDurationMs = 500L

    /** 翻转防抖间隔 (ms) */
    private val debounceMs = 1500L

    /** 传感器采样率 (微秒) — 200ms = 5Hz，足够检测朝向且省电 */
    private val samplingPeriodUs = 200_000

    /**
     * 返回设备朝向的 Flow，只在朝向稳定变化时发射。
     * 内部自动处理传感器注册/注销。
     */
    fun orientationFlow(): Flow<DeviceOrientation> = callbackFlow {
        if (accelerometer == null) {
            close()
            return@callbackFlow
        }

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                event ?: return
                if (event.sensor.type != Sensor.TYPE_ACCELEROMETER) return

                val rawX = event.values[0]
                val rawY = event.values[1]
                val rawZ = event.values[2]

                // 低通滤波
                filteredX = alpha * rawX + (1 - alpha) * filteredX
                filteredY = alpha * rawY + (1 - alpha) * filteredY
                filteredZ = alpha * rawZ + (1 - alpha) * filteredZ

                // 计算总加速度
                val magnitude = sqrt(
                    filteredX * filteredX +
                    filteredY * filteredY +
                    filteredZ * filteredZ
                )
                // 归一化 Z 分量（排除运动加速度影响）
                val normalizedZ = if (magnitude > 0) filteredZ / magnitude * SensorManager.GRAVITY_EARTH else filteredZ

                // 判断当前潜在朝向
                val potential = when {
                    normalizedZ > thresholdZ -> DeviceOrientation.FACE_UP
                    normalizedZ < -thresholdZ -> DeviceOrientation.FACE_DOWN
                    else -> DeviceOrientation.UNKNOWN
                }

                val now = System.currentTimeMillis()

                if (potential != DeviceOrientation.UNKNOWN && potential == pendingOrientation) {
                    // 持续同一潜在朝向
                    if (now - pendingSince >= confirmDurationMs && potential != currentOrientation) {
                        // 防抖检查
                        if (now - lastFlipTime >= debounceMs) {
                            currentOrientation = potential
                            lastFlipTime = now
                            trySend(currentOrientation)
                        }
                        pendingOrientation = null
                    }
                } else if (potential != DeviceOrientation.UNKNOWN) {
                    // 新的潜在朝向
                    pendingOrientation = potential
                    pendingSince = now
                } else {
                    // UNKNOWN，重置
                    pendingOrientation = null
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        sensorManager.registerListener(
            listener,
            accelerometer,
            samplingPeriodUs
        )

        awaitClose {
            sensorManager.unregisterListener(listener)
        }
    }

    /** 获取当前已知朝向 */
    fun getCurrentOrientation(): DeviceOrientation = currentOrientation
}
