package com.example.fliptimer.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** iOS 系统风格色板 */
@Immutable
object IOSColors {
    val Blue = Color(0xFF007AFF)           // iOS 系统蓝（主色/强调色）
    val Green = Color(0xFF34C759)          // iOS 系统绿（成功/计时）
    val Red = Color(0xFFFF3B30)            // iOS 系统红（错误/中断）
    val Orange = Color(0xFFFF9500)         // iOS 系统橙

    val Background = Color(0xFFF2F2F7)    // iOS 系统灰背景
    val Card = Color(0xFFFFFFFF)           // 卡片白
    val GroupedBg = Color(0xFFF2F2F7)     // Inset Grouped 背景

    val Label = Color(0xFF1C1C1E)         // 主要文字
    val SecondaryLabel = Color(0xFF8E8E93) // 次要文字
    val TertiaryLabel = Color(0xFFAEAEB2)  // 辅助文字
    val Separator = Color(0xFFC6C6C8)     // 分割线

    // 热力图 5 档绿色
    val Heat0 = Color(0xFFF2F2F7)
    val Heat1 = Color(0xFFC6F6D5)
    val Heat2 = Color(0xFF68D391)
    val Heat3 = Color(0xFF38A169)
    val Heat4 = Color(0xFF22543D)
}

private val LightColorScheme = lightColorScheme(
    primary = IOSColors.Blue,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD1E4FF),
    secondary = IOSColors.Green,
    onSecondary = Color.White,
    background = IOSColors.Background,
    surface = IOSColors.Card,
    onBackground = IOSColors.Label,
    onSurface = IOSColors.Label,
    surfaceVariant = Color(0xFFF2F2F7),
    error = IOSColors.Red,
)

@Composable
fun FlipTimerTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColorScheme,
        content = content
    )
}
