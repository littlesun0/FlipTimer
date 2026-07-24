package com.example.fliptimer.util

import com.example.fliptimer.data.db.TimeRecordEntity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * 每日汇总数据
 */
data class DailySummary(
    val date: String,        // "2026-06-18"
    val dayOfWeek: Int,      // Calendar.MONDAY..SUNDAY
    val totalMs: Long,
    val count: Int,
    val interruptedCount: Int
)

/**
 * 热点图单元格数据
 */
data class HeatmapCell(
    val date: String,
    val dayOfWeek: Int,      // Calendar.MONDAY..SUNDAY
    val weekIndex: Int,      // 0 = 最早周，最大 = 本周
    val totalMs: Long,
    val level: Int           // 0-4，颜色档位
)

/**
 * 小时分布数据（日内分布柱状图用）
 */
data class HourlyBucket(
    val hour: Int,           // 0~23
    val totalMs: Long,
    val count: Int
)

/**
 * 每周每日汇总（近7天趋势图用）
 */
data class DayTrend(
    val date: String,        // "yyyy-MM-dd"
    val dayLabel: String,    // "一" "二" ... "日" "今"
    val totalMs: Long,
    val count: Int,
    val isToday: Boolean
)

/**
 * 工具类：日期分组聚合 + 热点图数据生成。
 *
 * 所有计算在 Kotlin 端完成，Room 只负责返回原始记录数据。
 */
object DateAggregator {

    // ── 日期格式化 ──

    /** 将时间戳格式化为日期字符串 "yyyy-MM-dd" */
    fun formatDate(timestamp: Long): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(timestamp))

    // ── 按日期聚合 ──

    /**
     * 将记录列表按日期聚合为 DailySummary 列表。
     * 只统计 status="completed" 的记录时长。
     */
    fun aggregateByDate(records: List<TimeRecordEntity>): List<DailySummary> {
        return records
            .groupBy { formatDate(it.startTime) }
            .map { (date, dayRecords) ->
                val completed = dayRecords.filter { it.status == "completed" }
                val interrupted = dayRecords.filter { it.status == "interrupted" }
                DailySummary(
                    date = date,
                    dayOfWeek = getDayOfWeek(date),
                    totalMs = completed.sumOf { it.durationMs },
                    count = completed.size,
                    interruptedCount = interrupted.size
                )
            }
            .sortedByDescending { it.date }
    }

    // ── 热点图 ──

    /**
     * 生成最近 12 周的热点图数据。
     *
     * 横向为周一~周日，纵向为周次（旧→新），每个格子为一天。
     * level 根据当日总时长分档：
     *   0: 无记录
     *   1: 1~30 分钟
     *   2: 30~60 分钟
     *   3: 60~120 分钟
     *   4: >120 分钟
     */
    fun generateHeatmap(dailySummaries: List<DailySummary>): List<HeatmapCell> {
        val map = dailySummaries.associateBy { it.date }
        val cells = mutableListOf<HeatmapCell>()

        val today = Calendar.getInstance()

        // 回到本周一
        while (today.get(Calendar.DAY_OF_WEEK) != Calendar.MONDAY) {
            today.add(Calendar.DAY_OF_MONTH, -1)
        }

        // 从当天（周日）开始，往前推 12 周
        val end = today.clone() as Calendar
        end.add(Calendar.DAY_OF_MONTH, 6) // 本周日

        val start = today.clone() as Calendar
        start.add(Calendar.WEEK_OF_YEAR, -11)

        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val current = start.clone() as Calendar
        while (!current.after(end)) {
            val date = fmt.format(current.time)
            val summary = map[date]
            val dayOfWeek = current.get(Calendar.DAY_OF_WEEK)
            val weekIndex = getWeekIndex(current, start)

            val totalMs = summary?.totalMs ?: 0
            val level = when {
                totalMs == 0L -> 0
                totalMs <= TimeUnit.MINUTES.toMillis(30) -> 1
                totalMs <= TimeUnit.MINUTES.toMillis(60) -> 2
                totalMs <= TimeUnit.MINUTES.toMillis(120) -> 3
                else -> 4
            }

            cells.add(
                HeatmapCell(
                    date = date,
                    dayOfWeek = dayOfWeek,
                    weekIndex = weekIndex,
                    totalMs = totalMs,
                    level = level
                )
            )

            current.add(Calendar.DAY_OF_MONTH, 1)
        }

        return cells
    }

    /** 获取某日汇总（无数据时返回空摘要） */
    fun getSummaryForDate(
        dailySummaries: List<DailySummary>,
        date: String
    ): DailySummary {
        return dailySummaries.find { it.date == date }
            ?: DailySummary(date, getDayOfWeek(date), 0, 0, 0)
    }

    // ── 日内小时分布 ──

    /**
     * 将某天的记录按小时聚合，返回 24 个 HourlyBucket（0~23）。
     * 每条记录的时长分配到它开始的小时桶里。
     */
    fun aggregateByHour(records: List<TimeRecordEntity>): List<HourlyBucket> {
        val buckets = (0..23).map { HourlyBucket(it, 0L, 0) }.toMutableList()
        records.filter { it.status == "completed" }.forEach { r ->
            val cal = Calendar.getInstance().apply { timeInMillis = r.startTime }
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            buckets[hour] = buckets[hour].let {
                it.copy(totalMs = it.totalMs + r.durationMs, count = it.count + 1)
            }
        }
        return buckets
    }

    // ── 近 7 天趋势 ──

    private val dayLabels = arrayOf("日", "一", "二", "三", "四", "五", "六")

    /**
     * 生成近 7 天的趋势数据（今天 + 前 6 天）。
     */
    fun generateDayTrend(dailySummaries: List<DailySummary>): List<DayTrend> {
        val today = Calendar.getInstance()
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val result = mutableListOf<DayTrend>()

        for (i in 6 downTo 0) {
            val cal = today.clone() as Calendar
            cal.add(Calendar.DAY_OF_MONTH, -i)
            val dateStr = fmt.format(cal.time)
            val summary = dailySummaries.find { it.date == dateStr }
            val isToday = (i == 0)
            val label = if (isToday) "今" else dayLabels[cal.get(Calendar.DAY_OF_WEEK) - 1]
            result.add(
                DayTrend(
                    date = dateStr,
                    dayLabel = label,
                    totalMs = summary?.totalMs ?: 0,
                    count = summary?.count ?: 0,
                    isToday = isToday
                )
            )
        }
        return result
    }

    // ── 时间段过滤 ──

    enum class TimePeriod { TODAY, THIS_WEEK, THIS_MONTH }

    /**
     * 根据时间段筛选记录，返回该时间段的完成记录。
     */
    fun filterByPeriod(
        records: List<TimeRecordEntity>,
        period: TimePeriod
    ): List<TimeRecordEntity> {
        val today = Calendar.getInstance()
        val start = when (period) {
            TimePeriod.TODAY -> today.clone() as Calendar
            TimePeriod.THIS_WEEK -> (today.clone() as Calendar).apply {
                set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            }
            TimePeriod.THIS_MONTH -> (today.clone() as Calendar).apply {
                set(Calendar.DAY_OF_MONTH, 1)
            }
        }
        start.set(Calendar.HOUR_OF_DAY, 0)
        start.set(Calendar.MINUTE, 0)
        start.set(Calendar.SECOND, 0)
        start.set(Calendar.MILLISECOND, 0)
        val startMs = start.timeInMillis
        return records.filter { it.startTime >= startMs }
    }

    /** 获取某时间段的统计（完成次数 + 累计时长 + 中断次数） */
    fun getPeriodStats(records: List<TimeRecordEntity>): Triple<Int, Long, Int> {
        val completed = records.filter { it.status == "completed" }
        val interrupted = records.count { it.status == "interrupted" }
        return Triple(completed.size, completed.sumOf { it.durationMs }, interrupted)
    }

    // ── 内部工具 ──

    private fun getDayOfWeek(dateStr: String): Int {
        return try {
            val cal = Calendar.getInstance()
            cal.time = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).parse(dateStr)!!
            cal.get(Calendar.DAY_OF_WEEK)
        } catch (_: Exception) {
            Calendar.MONDAY
        }
    }

    private fun getWeekIndex(current: Calendar, start: Calendar): Int {
        // 使用日期差计算周索引，避免 DST 漂移
        val startDay = start.get(Calendar.YEAR) * 366 + start.get(Calendar.DAY_OF_YEAR)
        val curDay = current.get(Calendar.YEAR) * 366 + current.get(Calendar.DAY_OF_YEAR)
        return ((curDay - startDay) / 7).coerceAtLeast(0)
    }
}
