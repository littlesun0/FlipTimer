package com.example.fliptimer.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.fliptimer.data.db.TimeRecordEntity
import com.example.fliptimer.data.repository.TimerRepository
import com.example.fliptimer.util.CsvExporter
import com.example.fliptimer.util.DateAggregator
import com.example.fliptimer.util.DayTrend
import com.example.fliptimer.util.HeatmapCell
import com.example.fliptimer.util.HourlyBucket
import com.example.fliptimer.util.SvgExporter
import com.example.fliptimer.util.TimeFormatter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import javax.inject.Inject

/**
 * 分段时间段
 */
enum class PeriodTab { TODAY, WEEK, MONTH }

/**
 * 历史页 UI 状态
 */
data class HistoryUiState(
    val isLoading: Boolean = true,

    // 分段选择器
    val selectedPeriod: PeriodTab = PeriodTab.TODAY,

    // 当前选中时间段的统计
    val periodCount: Int = 0,
    val periodDurationMs: Long = 0,
    val periodInterruptedCount: Int = 0,
    val periodLabel: String = "",  // "今天" / "本周" / "本月"

    // 热力图选中日期（null = 跟随分段选择器）
    val selectedHeatmapDate: String? = null,
    val selectedHeatmapCount: Int = 0,
    val selectedHeatmapDurationMs: Long = 0,

    // 日内小时分布（选中某天后显示）
    val hourlyBuckets: List<HourlyBucket> = emptyList(),
    val showHourly: Boolean = false,

    // 近 7 天趋势
    val dayTrend: List<DayTrend> = emptyList(),

    // 12 周热点图
    val heatmapCells: List<HeatmapCell> = emptyList(),

    // 按日期分组的记录
    val groupedRecords: Map<String, List<TimeRecordEntity>> = emptyMap()
)

@HiltViewModel
class HistoryViewModel @Inject constructor(
    application: Application,
    private val timerRepository: TimerRepository
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(HistoryUiState())
    val uiState: StateFlow<HistoryUiState> = _uiState.asStateFlow()

    private var allRecords: List<TimeRecordEntity> = emptyList()
    private var allDailySummaries = emptyList<com.example.fliptimer.util.DailySummary>()

    init {
        viewModelScope.launch {
            timerRepository.getAllRecordsForHistory().collect { records ->
                allRecords = records
                val completed = records.filter { it.status == "completed" }
                allDailySummaries = DateAggregator.aggregateByDate(completed)
                refreshAll()
            }
        }
    }

    // ── 分段选择器 ──

    fun selectPeriod(period: PeriodTab) {
        _uiState.update { it.copy(selectedHeatmapDate = null, showHourly = false) }
        _uiState.update { it.copy(selectedPeriod = period) }
        refreshAll()
    }

    // ── 热力图点击 ──

    fun selectHeatmapDate(date: String) {
        val state = _uiState.value
        if (date == state.selectedHeatmapDate) {
            // 取消选中
            _uiState.update { it.copy(selectedHeatmapDate = null, showHourly = false) }
            refreshAll()
            return
        }
        val completed = allRecords.filter { it.status == "completed" && DateAggregator.formatDate(it.startTime) == date }
        val hourly = DateAggregator.aggregateByHour(allRecords.filter { DateAggregator.formatDate(it.startTime) == date })
        _uiState.update {
            it.copy(
                selectedHeatmapDate = date,
                selectedHeatmapCount = completed.size,
                selectedHeatmapDurationMs = completed.sumOf { r -> r.durationMs },
                hourlyBuckets = hourly,
                showHourly = true
            )
        }
    }

    // ── 刷新全部数据 ──

    private fun refreshAll() {
        val state = _uiState.value
        val period = state.selectedPeriod

        // 1. 分段统计
        val timePeriod = when (period) {
            PeriodTab.TODAY -> DateAggregator.TimePeriod.TODAY
            PeriodTab.WEEK -> DateAggregator.TimePeriod.THIS_WEEK
            PeriodTab.MONTH -> DateAggregator.TimePeriod.THIS_MONTH
        }
        val periodRecords = DateAggregator.filterByPeriod(allRecords, timePeriod)
        val (count, durationMs, interrupted) = DateAggregator.getPeriodStats(periodRecords)
        val periodLabel = when (period) {
            PeriodTab.TODAY -> "今天"
            PeriodTab.WEEK -> "本周"
            PeriodTab.MONTH -> "本月"
        }

        // 2. 近 7 天趋势（本周/本月时显示）
        val trend = DateAggregator.generateDayTrend(allDailySummaries)

        // 3. 热力图
        val heatmapCells = DateAggregator.generateHeatmap(allDailySummaries)

        // 4. 按日期分组（倒序）
        val grouped = allRecords
            .groupBy { DateAggregator.formatDate(it.startTime) }
            .toSortedMap(compareByDescending { it })

        // 5. 日内分布（有选中日期时）
        val selectedDate = state.selectedHeatmapDate
        val hourly = if (selectedDate != null) {
            DateAggregator.aggregateByHour(allRecords.filter { DateAggregator.formatDate(it.startTime) == selectedDate })
        } else emptyList()

        val selCount: Int
        val selDuration: Long
        if (selectedDate != null) {
            val completed = allRecords.filter { it.status == "completed" && DateAggregator.formatDate(it.startTime) == selectedDate }
            selCount = completed.size
            selDuration = completed.sumOf { r -> r.durationMs }
        } else {
            selCount = 0
            selDuration = 0
        }

        _uiState.update {
            it.copy(
                isLoading = false,
                periodCount = count,
                periodDurationMs = durationMs,
                periodInterruptedCount = interrupted,
                periodLabel = periodLabel,
                selectedHeatmapCount = selCount,
                selectedHeatmapDurationMs = selDuration,
                hourlyBuckets = hourly,
                showHourly = selectedDate != null,
                dayTrend = trend,
                heatmapCells = heatmapCells,
                groupedRecords = grouped
            )
        }
    }

    // ── 格式化 ──

    fun formatDuration(ms: Long): String = TimeFormatter.formatDuration(ms)
    fun formatTotalDuration(ms: Long): String = TimeFormatter.formatTotalDuration(ms)

    fun formatTimeOnly(timestamp: Long): String {
        return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(timestamp))
    }

    fun formatDateLabel(dateStr: String): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val date = sdf.parse(dateStr) ?: return dateStr
        val cal = Calendar.getInstance()
        cal.time = date

        val isToday = sdf.format(Date()) == dateStr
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

    /** 用于统计卡片的日期标签：短格式 */
    fun formatPeriodDateLabel(): String {
        val state = _uiState.value
        return when (state.selectedPeriod) {
            PeriodTab.TODAY -> {
                val cal = Calendar.getInstance()
                "${cal.get(Calendar.MONTH) + 1}月${cal.get(Calendar.DAY_OF_MONTH)}日"
            }
            PeriodTab.WEEK -> "本周"
            PeriodTab.MONTH -> "${Calendar.getInstance().get(Calendar.MONTH) + 1}月"
        }
    }

    fun formatHourLabel(hour: Int): String = String.format("%02d", hour)

    // ── 导出 ──

    fun exportHeatmapSvg(context: Context): File? {
        val state = _uiState.value
        val cells = state.heatmapCells
        if (cells.isEmpty()) return null
        val firstDate = cells.firstOrNull()?.date ?: ""
        val lastDate = cells.lastOrNull()?.date ?: ""
        val svg = SvgExporter.generateHeatmapCard(
            cells = cells,
            totalCount = state.periodCount,
            totalDurationMs = state.periodDurationMs,
            dataRange = "$firstDate ~ $lastDate"
        )
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val dir = File(context.cacheDir, "export")
        dir.mkdirs()
        val file = File(dir, "FlipTimer_热力图_${sdf.format(Date())}.svg")
        file.writeText(svg)
        return file
    }

    fun exportCsv(context: Context): File? {
        val records = allRecords.filter { it.status != "pending" }
        if (records.isEmpty()) return null
        val csv = CsvExporter.exportAllRecords(records)
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val dir = File(context.cacheDir, "export")
        dir.mkdirs()
        val file = File(dir, "FlipTimer_全部记录_${sdf.format(Date())}.csv")
        file.writeText(csv)
        return file
    }

    fun exportSingleDaySvg(context: Context): File? {
        val state = _uiState.value
        val selectedDate = state.selectedHeatmapDate ?: return null
        val records = allRecords.filter { DateAggregator.formatDate(it.startTime) == selectedDate }
        val svg = SvgExporter.generateSingleDayCard(
            dateStr = selectedDate,
            records = records,
            totalMs = state.selectedHeatmapDurationMs,
            count = state.selectedHeatmapCount
        )
        val dir = File(context.cacheDir, "export")
        dir.mkdirs()
        val file = File(dir, "FlipTimer_${selectedDate}.svg")
        file.writeText(svg)
        return file
    }

    fun shareFile(context: Context, file: File, mimeType: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "分享计时数据"))
    }
}
