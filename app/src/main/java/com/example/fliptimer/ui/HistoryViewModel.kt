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
import com.example.fliptimer.util.DailySummary
import com.example.fliptimer.util.DateAggregator
import com.example.fliptimer.util.HeatmapCell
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
 * 历史页 UI 状态
 */
data class HistoryUiState(
    val isLoading: Boolean = true,
    /** 全部 completed 记录数 */
    val totalCount: Int = 0,
    /** 全部 completed 总时长 */
    val totalDurationMs: Long = 0,
    /** 当前选中的日期（null = 今天） */
    val selectedDate: String? = null,
    /** 选中日期的完成次数 */
    val selectedCount: Int = 0,
    /** 选中日期的累计时长 */
    val selectedDurationMs: Long = 0,
    /** 选中日期的中断次数 */
    val selectedInterruptedCount: Int = 0,
    /** 12 周热点图数据 */
    val heatmapCells: List<HeatmapCell> = emptyList(),
    /** 按日期分组的记录（date → records） */
    val groupedRecords: Map<String, List<TimeRecordEntity>> = emptyMap(),
    /** 全部每日汇总（内部计算用） */
    val allDailySummaries: List<DailySummary> = emptyList()
)

@HiltViewModel
class HistoryViewModel @Inject constructor(
    application: Application,
    private val timerRepository: TimerRepository
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(HistoryUiState())
    val uiState: StateFlow<HistoryUiState> = _uiState.asStateFlow()

    /** 内存中保留全量记录，供导出使用 */
    private var allRecords: List<TimeRecordEntity> = emptyList()

    init {
        viewModelScope.launch {
            timerRepository.getAllRecordsForHistory().collect { records ->
                allRecords = records

                val completed = records.filter { it.status == "completed" }
                val dailySummaries = DateAggregator.aggregateByDate(completed)
                val heatmapCells = DateAggregator.generateHeatmap(dailySummaries)
                val grouped = records
                    .groupBy { DateAggregator.formatDate(it.startTime) }
                    .toSortedMap(compareByDescending { it })

                val today = DateAggregator.formatDate(System.currentTimeMillis())
                val todaySummary =
                    DateAggregator.getSummaryForDate(dailySummaries, today)

                _uiState.update {
                    it.copy(
                        isLoading = false,
                        totalCount = completed.size,
                        totalDurationMs = completed.sumOf { r -> r.durationMs },
                        selectedDate = null,
                        selectedCount = todaySummary.count,
                        selectedDurationMs = todaySummary.totalMs,
                        selectedInterruptedCount = todaySummary.interruptedCount,
                        heatmapCells = heatmapCells,
                        groupedRecords = grouped,
                        allDailySummaries = dailySummaries
                    )
                }
            }
        }
    }

    // ── 日期选择 ──

    /**
     * 选中一个日期（热点图点击）。
     * @param date 日期字符串 "yyyy-MM-dd"，null 表示回到今天
     */
    fun selectDate(date: String?) {
        if (date == null) {
            selectToday()
            return
        }
        // 点击已选中日期 → 取消选中（回到今天）
        if (date == _uiState.value.selectedDate) {
            selectToday()
            return
        }
        val summary = DateAggregator.getSummaryForDate(
            _uiState.value.allDailySummaries, date
        )
        _uiState.update {
            it.copy(
                selectedDate = date,
                selectedCount = summary.count,
                selectedDurationMs = summary.totalMs,
                selectedInterruptedCount = summary.interruptedCount
            )
        }
    }

    /** 回到今天的统计 */
    fun selectToday() {
        val today = DateAggregator.formatDate(System.currentTimeMillis())
        val summary = DateAggregator.getSummaryForDate(
            _uiState.value.allDailySummaries, today
        )
        _uiState.update {
            it.copy(
                selectedDate = null,
                selectedCount = summary.count,
                selectedDurationMs = summary.totalMs,
                selectedInterruptedCount = summary.interruptedCount
            )
        }
    }

    // ── 格式化 ──

    fun formatDuration(ms: Long): String = TimeFormatter.formatDuration(ms)
    fun formatTotalDuration(ms: Long): String = TimeFormatter.formatTotalDuration(ms)

    /** "HH:mm" */
    fun formatTimeOnly(timestamp: Long): String {
        val sdf = SimpleDateFormat("HH:mm", Locale.getDefault())
        return sdf.format(Date(timestamp))
    }

    /** 日期标题："今天 6月18日 周三" 或 "6月17日 周二" */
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

    // ── 导出 ──

    fun exportHeatmapSvg(context: Context): File? {
        val state = _uiState.value
        val cells = state.heatmapCells
        if (cells.isEmpty()) return null

        val firstDate = cells.firstOrNull()?.date ?: ""
        val lastDate = cells.lastOrNull()?.date ?: ""
        val dataRange = "$firstDate ~ $lastDate"

        val svg = SvgExporter.generateHeatmapCard(
            cells = cells,
            totalCount = state.totalCount,
            totalDurationMs = state.totalDurationMs,
            dataRange = dataRange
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
        val selectedDate = state.selectedDate ?: return null
        val records = allRecords.filter {
            DateAggregator.formatDate(it.startTime) == selectedDate
        }

        val svg = SvgExporter.generateSingleDayCard(
            dateStr = selectedDate,
            records = records,
            totalMs = state.selectedDurationMs,
            count = state.selectedCount
        )

        val dir = File(context.cacheDir, "export")
        dir.mkdirs()
        val file = File(dir, "FlipTimer_${selectedDate}.svg")
        file.writeText(svg)
        return file
    }

    /** 调起系统分享 */
    fun shareFile(context: Context, file: File, mimeType: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "分享计时数据"))
    }
}
