package com.example.fliptimer.util

import com.example.fliptimer.data.db.TimeRecordEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * SVG 导出工具。
 *
 * 直接在 Kotlin 端拼接 SVG 字符串，无需任何第三方依赖。
 * 生成两种卡片：
 * - 热点图卡片：12 周热点图 + 统计摘要
 * - 单日摘要卡片：某一天的记录明细
 */
object SvgExporter {

    private const val CELL_SIZE = 12
    private const val CELL_GAP = 3
    private const val MARGIN_LEFT = 30

    private val levelColors = arrayOf(
        "#F0F0F0",  // 0: 无记录
        "#C8E6C9",  // 1: 1~30min
        "#66BB6A",  // 2: 30~60min
        "#2E7D32",  // 3: 60~120min
        "#1B5E20"   // 4: >120min
    )

    // ── 热点图卡片 ──

    fun generateHeatmapCard(
        cells: List<HeatmapCell>,
        totalCount: Int,
        totalDurationMs: Long,
        dataRange: String
    ): String {
        val exportTime = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
        val weeks = cells.groupBy { it.weekIndex }.toSortedMap()
        val gridRows = weeks.size
        val gridCols = 7

        val gridHeight = gridRows * (CELL_SIZE + CELL_GAP) - CELL_GAP

        val svgWidth = 600
        val statsY = 50 + gridHeight + 30
        val svgHeight = statsY + 120

        val dayLabels = arrayOf("一", "二", "三", "四", "五", "六", "日")
        // Remap Calendar.DAY_OF_WEEK to Mon=0..Sun=6
        fun dayIndex(dow: Int): Int = when (dow) {
            Calendar.MONDAY -> 0; Calendar.TUESDAY -> 1; Calendar.WEDNESDAY -> 2
            Calendar.THURSDAY -> 3; Calendar.FRIDAY -> 4; Calendar.SATURDAY -> 5
            Calendar.SUNDAY -> 6; else -> 0
        }

        return buildString {
            append("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 $svgWidth $svgHeight\">\n")
            append("  <rect width=\"$svgWidth\" height=\"$svgHeight\" fill=\"#FAFAFA\" rx=\"8\"/>\n")

            // 标题
            append("  <text x=\"20\" y=\"28\" font-size=\"18\" font-weight=\"bold\" fill=\"#333\">FlipTimer 计时报告</text>\n")

            // 星期标签
            val headerY = 52
            for (col in 0 until gridCols) {
                val cx = MARGIN_LEFT + col * (CELL_SIZE + CELL_GAP) + CELL_SIZE / 2
                append("  <text x=\"$cx\" y=\"$headerY\" font-size=\"9\" fill=\"#888\" text-anchor=\"middle\">${dayLabels[col]}</text>\n")
            }

            // 热点图格子
            val gridTop = 58
            weeks.forEach { (_, weekCells) ->
                // 按 dayOfWeek 排序
                val sorted = weekCells.sortedBy { dayIndex(it.dayOfWeek) }
                sorted.forEachIndexed { col, cell ->
                    val cx = MARGIN_LEFT + col * (CELL_SIZE + CELL_GAP)
                    val row = cell.weekIndex
                    val cy = gridTop + row * (CELL_SIZE + CELL_GAP)
                    val color = levelColors[cell.level]
                    append("  <rect x=\"$cx\" y=\"$cy\" width=\"$CELL_SIZE\" height=\"$CELL_SIZE\" rx=\"2\" fill=\"$color\"/>\n")
                }
            }

            // 统计摘要
            val totalHours = totalDurationMs / 3600000
            val totalMins = (totalDurationMs % 3600000) / 60000
            val daysWithRecords = cells.count { it.totalMs > 0 }
            val avgDailyMs = if (daysWithRecords > 0) totalDurationMs / daysWithRecords else 0L
            val avgMins = TimeUnit.MILLISECONDS.toMinutes(avgDailyMs)

            var y = statsY
            append("  <text x=\"20\" y=\"$y\" font-size=\"14\" font-weight=\"bold\" fill=\"#555\">📊 统计摘要</text>\n")
            y += 22
            append("  <text x=\"20\" y=\"$y\" font-size=\"12\" fill=\"#666\">累计完成  ${totalCount} 次</text>\n")
            y += 18
            append("  <text x=\"20\" y=\"$y\" font-size=\"12\" fill=\"#666\">累计时长  ${totalHours}小时${totalMins}分钟</text>\n")
            y += 18
            append("  <text x=\"20\" y=\"$y\" font-size=\"12\" fill=\"#666\">日均时长  ${avgMins}分钟</text>\n")

            // 页脚
            append("  <text x=\"20\" y=\"${svgHeight - 16}\" font-size=\"9\" fill=\"#999\">数据范围  $dataRange  |  导出时间  $exportTime</text>\n")
            append("</svg>")
        }
    }

    // ── 单日摘要卡片 ──

    fun generateSingleDayCard(
        dateStr: String,
        records: List<TimeRecordEntity>,
        totalMs: Long,
        count: Int
    ): String {
        val exportTime = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
        val dateLabel = formatDateLabel(dateStr)
        val durationLabel = TimeFormatter.formatTotalDuration(totalMs)

        val width = 420
        val recordsHeight = records.size * 22
        val height = 80 + recordsHeight + 30

        return buildString {
            append("<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 $width $height\">\n")
            append("  <rect width=\"$width\" height=\"$height\" fill=\"#FAFAFA\" rx=\"8\"/>\n")

            // 标题
            append("  <text x=\"20\" y=\"28\" font-size=\"16\" font-weight=\"bold\" fill=\"#333\">$dateLabel 计时记录</text>\n")
            append("  <text x=\"20\" y=\"50\" font-size=\"12\" fill=\"#666\">完成 $count 次 · 累计 $durationLabel</text>\n")

            // 记录列表
            var y = 80
            records.forEach { record ->
                val time = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(record.startTime))
                val dur = TimeFormatter.formatDuration(record.durationMs)
                val flag = if (record.status == "interrupted") "⚠ " else ""
                append("  <text x=\"30\" y=\"$y\" font-size=\"12\" fill=\"#555\" font-family=\"monospace\">$time  ──  ${flag}$dur</text>\n")
                y += 22
            }

            // 页脚
            append("  <text x=\"20\" y=\"${height - 14}\" font-size=\"9\" fill=\"#999\">FlipTimer · 导出于 $exportTime</text>\n")
            append("</svg>")
        }
    }

    /** 格式化日期为 "6月18日 周三" 或 "今天 6月18日 周三" */
    private fun formatDateLabel(dateStr: String): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val date = sdf.parse(dateStr) ?: return dateStr
        val cal = Calendar.getInstance()
        cal.time = date

        val todayStr = sdf.format(Date())
        val isToday = dateStr == todayStr

        val dow = when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> "周一"
            Calendar.TUESDAY -> "周二"
            Calendar.WEDNESDAY -> "周三"
            Calendar.THURSDAY -> "周四"
            Calendar.FRIDAY -> "周五"
            Calendar.SATURDAY -> "周六"
            Calendar.SUNDAY -> "周日"
            else -> ""
        }

        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val prefix = if (isToday) "今天 " else ""
        return "$prefix${month}月${day}日 $dow"
    }
}
