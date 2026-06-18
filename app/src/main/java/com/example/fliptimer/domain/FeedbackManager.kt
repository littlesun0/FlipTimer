package com.example.fliptimer.domain

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 计时反馈管理器：提示音 + 震动。
 *
 * 使用 ToneGenerator 生成系统提示音（无需音频资源文件），
 * 静音/振动模式下自动跳过声音，仅保留震动。
 */
@Singleton
class FeedbackManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val vibrator: Vibrator =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager =
                context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
            manager.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
        }

    private val audioManager =
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    // ── 公开 API ──

    /** 计时开始：短促低音 + 单次短震 */
    fun onTimerStart() {
        playTone(ToneGenerator.TONE_PROP_ACK, 80)
        vibrate(50L)
    }

    /** 计时结束：两声高音（间隔 150ms）+ 双次短震 */
    fun onTimerStop() {
        playTone(ToneGenerator.TONE_PROP_NACK, 80)
        // 延迟播放第二声，避免阻塞主线程
        android.os.Handler(Looper.getMainLooper()).postDelayed({
            playTone(ToneGenerator.TONE_PROP_NACK, 80)
        }, 150L)

        // 震动模式: 50ms on → 100ms off → 50ms on
        vibratePattern(50L, 100L, 50L)
    }

    // ── 内部实现 ──

    /** 播放系统提示音，静音/振动模式下跳过 */
    private fun playTone(toneType: Int, durationMs: Int) {
        if (audioManager.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        try {
            val tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 80)
            tg.startTone(toneType, durationMs)
            // 延迟释放 ToneGenerator，确保音效播放完毕
            android.os.Handler(Looper.getMainLooper()).postDelayed({
                tg.release()
            }, durationMs + 50L)
        } catch (_: Exception) {
            // ToneGenerator 在某些设备上可能失败，静默处理
        }
    }

    /** 单次震动 */
    private fun vibrate(durationMs: Long) {
        try {
            vibrator.vibrate(
                VibrationEffect.createOneShot(
                    durationMs,
                    VibrationEffect.DEFAULT_AMPLITUDE
                )
            )
        } catch (_: Exception) {
            // 震动失败静默处理
        }
    }

    /**
     * 震动模式，交替 on/off。
     * 如参数 [50, 100, 50] 代表：震 50ms → 停 100ms → 震 50ms
     */
    private fun vibratePattern(vararg durations: Long) {
        try {
            val timings = durations.toList().toLongArray()
            val amplitudes = durations.mapIndexed { i, _ ->
                if (i % 2 == 0) VibrationEffect.DEFAULT_AMPLITUDE else 0
            }.toIntArray()
            vibrator.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
        } catch (_: Exception) {
            vibrate(100L) // fallback: 简单震动
        }
    }
}
