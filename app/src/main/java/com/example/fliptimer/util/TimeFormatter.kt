package com.example.fliptimer.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 时间格式化工具
 */
object TimeFormatter {

    /**
     * 将毫秒格式化为 HH:MM:SS
     */
    fun formatDuration(ms: Long): String {
        val totalSeconds = ms / 1000
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return String.format("%02d:%02d:%02d", hours, minutes, seconds)
    }

    /**
     * 将时间戳格式化为 MM/dd HH:mm
     */
    fun formatRecordTime(timestamp: Long): String {
        val sdf = SimpleDateFormat("MM/dd HH:mm", Locale.getDefault())
        return sdf.format(Date(timestamp))
    }

    /**
     * 将毫秒格式化为中文可读时长（如 "25分钟"、"2小时30分钟"、"8小时"）
     * 为 0 的部分省略，让统计卡片上的文案更简洁。
     */
    fun formatTotalDuration(ms: Long): String {
        val totalMinutes = ms / 60000
        return when {
            totalMinutes < 60 -> "${totalMinutes}分钟"
            else -> {
                val hours = totalMinutes / 60
                val mins = totalMinutes % 60
                if (mins == 0L) "${hours}小时" else "${hours}小时${mins}分钟"
            }
        }
    }
}
