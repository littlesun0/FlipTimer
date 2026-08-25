package com.example.fliptimer.domain

/**
 * 计时触发模式。
 *
 * - [AUTO]：自动模式，通过手机翻转（加速度计）触发开始/停止。
 * - [MANUAL]：手动模式，通过界面按钮触发开始/停止，传感器不参与。
 */
enum class TimerMode {
    AUTO,
    MANUAL
}
