package com.example.fliptimer.util

import com.example.fliptimer.data.db.TimeRecordEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * CSV 导出工具。
 *
 * 将所有已完成/中断记录导出为 CSV 格式，便于用户在其他应用中分析处理。
 */
object CsvExporter {

    /**
     * 导出全部记录为 CSV 字符串。
     *
     * 列：日期, 开始时间, 时长(秒), 状态
     */
    fun exportAllRecords(records: List<TimeRecordEntity>): String {
        val sb = StringBuilder()
        sb.appendLine("日期,开始时间,时长(秒),状态")

        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

        records.forEach { record ->
            val date = dateFormat.format(Date(record.startTime))
            val time = timeFormat.format(Date(record.startTime))
            val durationSec = record.durationMs / 1000
            val status = when (record.status) {
                "completed" -> "完成"
                "interrupted" -> "中断"
                else -> record.status
            }
            sb.appendLine("$date,$time,$durationSec,$status")
        }

        return sb.toString()
    }
}
