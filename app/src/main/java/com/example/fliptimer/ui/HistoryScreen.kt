package com.example.fliptimer.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.fliptimer.data.db.TimeRecordEntity
import com.example.fliptimer.ui.theme.IOSColors
import com.example.fliptimer.util.DayTrend
import com.example.fliptimer.util.HeatmapCell
import com.example.fliptimer.util.HourlyBucket
import kotlinx.coroutines.delay

// ──────────────────────────────────────
// 主入口
// ──────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HistoryScreen(
    viewModel: HistoryViewModel = hiltViewModel(),
    onBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current
    var showExportDialog by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }

    // iOS 风格背景色
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(IOSColors.Background)
    ) {
        if (uiState.isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 32.dp)
        ) {
            // ── TopBar 区域 ──
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(IOSColors.Background)
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "返回", tint = IOSColors.Blue)
                    }
                    Text("历史记录", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = IOSColors.Label)
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "菜单", tint = IOSColors.Blue)
                        }
                        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                            DropdownMenuItem(
                                text = { Text("导出数据") },
                                onClick = { showMenu = false; showExportDialog = true }
                            )
                        }
                    }
                }
            }

            // ── 分段选择器 ──
            item {
                SegmentedControl(
                    selected = uiState.selectedPeriod,
                    onSelect = { viewModel.selectPeriod(it) },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                )
            }

            // ── 统计卡片 ──
            item {
                StatsSection(
                    periodLabel = uiState.periodLabel,
                    dateLabel = viewModel.formatPeriodDateLabel(),
                    count = uiState.periodCount,
                    durationMs = uiState.periodDurationMs,
                    interruptedCount = uiState.periodInterruptedCount,
                    formatDuration = { viewModel.formatTotalDuration(it) }
                )
            }

            // ── 日内分布图（选中热点图某天时显示）──
            val selectedHeatmapDate = uiState.selectedHeatmapDate
            if (uiState.showHourly && selectedHeatmapDate != null) {
                item {
                    HourlyDistributionCard(
                        dateLabel = viewModel.formatDateLabel(selectedHeatmapDate),
                        buckets = uiState.hourlyBuckets,
                        count = uiState.selectedHeatmapCount,
                        durationMs = uiState.selectedHeatmapDurationMs,
                        formatDuration = { viewModel.formatTotalDuration(it) },
                        formatHour = { viewModel.formatHourLabel(it) },
                        onDismiss = { viewModel.selectHeatmapDate(selectedHeatmapDate) }
                    )
                }
            }

            // ── 近 7 天趋势 ──
            item {
                WeeklyTrendCard(
                    trends = uiState.dayTrend
                )
            }

            // ── 热力图 ──
            item {
                HeatmapCard(
                    cells = uiState.heatmapCells,
                    selectedDate = uiState.selectedHeatmapDate,
                    onCellClick = { viewModel.selectHeatmapDate(it) },
                    formatTooltip = { ms ->
                        if (ms == 0L) "无记录" else viewModel.formatTotalDuration(ms)
                    }
                )
            }

            // ── 分组记录列表 ──
            uiState.groupedRecords.forEach { (date, records) ->
                stickyHeader {
                    SectionHeader(date = date, viewModel = viewModel)
                }
                item {
                    RecordGroup(
                        records = records,
                        formatTime = { viewModel.formatTimeOnly(it) },
                        formatDuration = { viewModel.formatDuration(it) }
                    )
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
        }  // else
    }

    if (showExportDialog) {
        ExportDialog(
            hasSelection = uiState.selectedHeatmapDate != null,
            onDismiss = { showExportDialog = false },
            onExportHeatmap = {
                showExportDialog = false
                val file = viewModel.exportHeatmapSvg(context)
                if (file != null) viewModel.shareFile(context, file, "image/svg+xml")
            },
            onExportCsv = {
                showExportDialog = false
                val file = viewModel.exportCsv(context)
                if (file != null) viewModel.shareFile(context, file, "text/csv")
            },
            onExportSingleDay = {
                showExportDialog = false
                val file = viewModel.exportSingleDaySvg(context)
                if (file != null) viewModel.shareFile(context, file, "image/svg+xml")
            }
        )
    }
}

// ──────────────────────────────────────
// 分段选择器（iOS Segmented Control）
// ──────────────────────────────────────

@Composable
private fun SegmentedControl(
    selected: PeriodTab,
    onSelect: (PeriodTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val tabs = listOf(
        PeriodTab.TODAY to "今天",
        PeriodTab.WEEK to "本周",
        PeriodTab.MONTH to "本月"
    )
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFFE5E5EA)  // iOS segmented background
    ) {
        Row(
            modifier = Modifier.padding(2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            tabs.forEach { (tab, label) ->
                val isSelected = tab == selected
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSelected) Color.White else Color.Transparent)
                        .clickable { onSelect(tab) }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (isSelected) IOSColors.Label else IOSColors.SecondaryLabel
                    )
                }
            }
        }
    }
}

// ──────────────────────────────────────
// 统计区
// ──────────────────────────────────────

@Composable
private fun StatsSection(
    periodLabel: String,
    dateLabel: String,
    count: Int,
    durationMs: Long,
    interruptedCount: Int,
    formatDuration: (Long) -> String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // 副标题
        Text(
            text = "$periodLabel · $dateLabel",
            fontSize = 14.sp,
            color = IOSColors.SecondaryLabel
        )
        Spacer(Modifier.height(16.dp))

        // 核心数字
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f)
            ) {
                AnimatedContent(
                    targetState = count,
                    transitionSpec = {
                        (slideInVertically { it } + fadeIn()) togetherWith
                            (slideOutVertically { -it } + fadeOut())
                    },
                    label = "count"
                ) { c ->
                    Text(
                        text = "$c",
                        fontSize = 48.sp,
                        fontWeight = FontWeight.Bold,
                        color = IOSColors.Label,
                        fontFamily = FontFamily.Default,
                        maxLines = 1
                    )
                }
                Text("完成次数", fontSize = 12.sp, color = IOSColors.TertiaryLabel)
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.weight(1f)
            ) {
                AnimatedContent(
                    targetState = durationMs,
                    transitionSpec = {
                        (slideInVertically { it } + fadeIn()) togetherWith
                            (slideOutVertically { -it } + fadeOut())
                    },
                    label = "duration"
                ) { ms ->
                    Text(
                        text = formatDuration(ms),
                        fontSize = 48.sp,
                        fontWeight = FontWeight.Bold,
                        color = IOSColors.Label,
                        fontFamily = FontFamily.Default,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text("累计时长", fontSize = 12.sp, color = IOSColors.TertiaryLabel)
            }
        }

        // 中断提示
        if (interruptedCount > 0) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "$interruptedCount 次中断",
                fontSize = 12.sp,
                color = IOSColors.Red.copy(alpha = 0.7f)
            )
        }
    }
}

// ──────────────────────────────────────
// 日内分布图（iOS Health 风格柱状图）
// ──────────────────────────────────────

@Composable
private fun HourlyDistributionCard(
    dateLabel: String,
    buckets: List<HourlyBucket>,
    count: Int,
    durationMs: Long,
    formatDuration: (Long) -> String,
    formatHour: (Int) -> String,
    onDismiss: () -> Unit
) {
    val maxMs = buckets.maxOfOrNull { it.totalMs } ?: 1L

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = IOSColors.Card)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // 标题行
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("日内分布", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = IOSColors.Label)
                    Text(dateLabel, fontSize = 12.sp, color = IOSColors.SecondaryLabel)
                }
                TextButton(onClick = onDismiss) {
                    Text("✕ 关闭", fontSize = 12.sp, color = IOSColors.Blue)
                }
            }

            Spacer(Modifier.height(4.dp))
            Text("$count 次 · ${formatDuration(durationMs)}", fontSize = 12.sp, color = IOSColors.SecondaryLabel)
            Spacer(Modifier.height(12.dp))

            // 柱状图
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(80.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                buckets.forEach { bucket ->
                    val fraction = if (maxMs > 0) bucket.totalMs.toFloat() / maxMs else 0f
                    val barHeight = (fraction * 72).coerceAtLeast(2f)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(barHeight.dp)
                            .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                            .background(
                                if (bucket.totalMs > 0) IOSColors.Blue.copy(alpha = 0.4f + fraction * 0.6f)
                                else Color(0xFFE5E5EA)
                            )
                    )
                }
            }

            // 时间标签
            Spacer(Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                listOf(0, 3, 6, 9, 12, 15, 18, 21, 24).forEachIndexed { idx, hour ->
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = if (idx == 0) Alignment.CenterStart
                            else if (idx == 8) Alignment.CenterEnd
                            else Alignment.Center
                    ) {
                        Text(
                            text = if (hour < 24) formatHour(hour) else "24",
                            fontSize = 9.sp,
                            color = IOSColors.TertiaryLabel
                        )
                    }
                }
            }
        }
    }
}

// ──────────────────────────────────────
// 近 7 天趋势（迷你柱状图）
// ──────────────────────────────────────

@Composable
private fun WeeklyTrendCard(
    trends: List<DayTrend>
) {
    val maxMs = trends.maxOfOrNull { it.totalMs }?.coerceAtLeast(1L) ?: 1L

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = IOSColors.Card)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("近 7 天", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = IOSColors.Label)
            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(64.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                trends.forEach { day ->
                    val fraction = if (maxMs > 0) day.totalMs.toFloat() / maxMs else 0f
                    val barHeight = (fraction * 56).coerceAtLeast(2f)
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(barHeight.dp)
                                .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                                .background(
                                    if (day.isToday) IOSColors.Blue
                                    else IOSColors.Blue.copy(alpha = 0.35f)
                                )
                        )
                    }
                }
            }

            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                trends.forEach { day ->
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Text(
                            text = day.dayLabel,
                            fontSize = 10.sp,
                            color = if (day.isToday) IOSColors.Blue else IOSColors.SecondaryLabel,
                            fontWeight = if (day.isToday) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
        }
    }
}

// ──────────────────────────────────────
// 热力图卡片（iOS 风格微调）
// ──────────────────────────────────────

@Composable
private fun HeatmapCard(
    cells: List<HeatmapCell>,
    selectedDate: String?,
    onCellClick: (String) -> Unit,
    formatTooltip: (Long) -> String
) {
    val levelColors = listOf(
        IOSColors.Heat0, IOSColors.Heat1, IOSColors.Heat2, IOSColors.Heat3, IOSColors.Heat4
    )

    var tooltipDate by remember { mutableStateOf<String?>(null) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = IOSColors.Card)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("计时分布", fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = IOSColors.Label)
            Spacer(Modifier.height(12.dp))

            // 星期标签
            Row(modifier = Modifier.fillMaxWidth()) {
                Spacer(Modifier.width(28.dp))
                listOf("一", "二", "三", "四", "五", "六", "日").forEach { label ->
                    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Text(label, fontSize = 9.sp, color = IOSColors.TertiaryLabel)
                    }
                }
            }
            Spacer(Modifier.height(2.dp))

            val weeks = cells.groupBy { it.weekIndex }.toSortedMap()
            weeks.forEach { (_, weekCells) ->
                Row(modifier = Modifier.fillMaxWidth()) {
                    Spacer(Modifier.width(28.dp))
                    val sorted = weekCells.sortedBy {
                        when (it.dayOfWeek) {
                            java.util.Calendar.MONDAY -> 0
                            java.util.Calendar.TUESDAY -> 1
                            java.util.Calendar.WEDNESDAY -> 2
                            java.util.Calendar.THURSDAY -> 3
                            java.util.Calendar.FRIDAY -> 4
                            java.util.Calendar.SATURDAY -> 5
                            java.util.Calendar.SUNDAY -> 6
                            else -> 0
                        }
                    }
                    sorted.forEach { cell ->
                        val isSelected = cell.date == selectedDate
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .padding(1.5.dp)
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(3.dp))
                                .background(levelColors[cell.level])
                                .pointerInput(cell.date) {
                                    detectTapGestures(
                                        onTap = { onCellClick(cell.date) },
                                        onLongPress = { tooltipDate = cell.date }
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(IOSColors.Blue.copy(alpha = 0.3f))
                                )
                            }
                        }
                    }
                }
            }

            // Tooltip
            if (tooltipDate != null) {
                val cell = cells.find { it.date == tooltipDate }
                if (cell != null) {
                    Spacer(Modifier.height(4.dp))
                    Surface(
                        color = Color(0xFF3A3A3C),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "${tooltipDate}  ${formatTooltip(cell.totalMs)}",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            fontSize = 11.sp,
                            color = Color.White
                        )
                    }
                }
                LaunchedEffect(tooltipDate) { delay(2000); tooltipDate = null }
            }

            // 颜色图例
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("少", fontSize = 9.sp, color = IOSColors.TertiaryLabel)
                levelColors.forEach { color ->
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 1.dp)
                            .size(10.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(color)
                    )
                }
                Text("多", fontSize = 9.sp, color = IOSColors.TertiaryLabel)
            }
        }
    }
}

// ──────────────────────────────────────
// 分组标题
// ──────────────────────────────────────

@Composable
private fun SectionHeader(date: String, viewModel: HistoryViewModel) {
    Text(
        text = viewModel.formatDateLabel(date),
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        color = IOSColors.SecondaryLabel,
        modifier = Modifier
            .fillMaxWidth()
            .background(IOSColors.Background)
            .padding(horizontal = 32.dp, vertical = 10.dp)
    )
}

// ──────────────────────────────────────
// 记录组（iOS Inset Grouped 列表风格）
// ──────────────────────────────────────

@Composable
private fun RecordGroup(
    records: List<TimeRecordEntity>,
    formatTime: (Long) -> String,
    formatDuration: (Long) -> String
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = IOSColors.Card)
    ) {
        Column {
            records.forEachIndexed { index, record ->
                RecordRow(
                    startTime = formatTime(record.startTime),
                    duration = formatDuration(record.durationMs),
                    isInterrupted = record.status == "interrupted"
                )
                if (index < records.lastIndex) {
                    Divider(
                        modifier = Modifier.padding(start = 48.dp),
                        color = IOSColors.Separator,
                        thickness = 0.5.dp
                    )
                }
            }
        }
    }
}

@Composable
private fun RecordRow(
    startTime: String,
    duration: String,
    isInterrupted: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(
                        if (isInterrupted) IOSColors.Red.copy(alpha = 0.1f)
                        else IOSColors.Blue.copy(alpha = 0.1f)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Timer,
                    contentDescription = null,
                    modifier = Modifier.size(14.dp),
                    tint = if (isInterrupted) IOSColors.Red else IOSColors.Blue
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = startTime,
                fontSize = 16.sp,
                color = IOSColors.Label
            )
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (isInterrupted) {
                Text(
                    text = "⚠ ",
                    fontSize = 12.sp,
                    color = IOSColors.Red.copy(alpha = 0.7f)
                )
            }
            Text(
                text = duration,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                fontFamily = FontFamily.Monospace,
                color = IOSColors.Label
            )
        }
    }
}

// ──────────────────────────────────────
// 导出对话框（保持原有，样式微调）
// ──────────────────────────────────────

@Composable
private fun ExportDialog(
    hasSelection: Boolean,
    onDismiss: () -> Unit,
    onExportHeatmap: () -> Unit,
    onExportCsv: () -> Unit,
    onExportSingleDay: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("导出数据") },
        text = {
            Column {
                Text("选择导出格式：", fontSize = 14.sp, color = IOSColors.SecondaryLabel)
                Spacer(Modifier.height(12.dp))

                ExportOption(label = "热点图卡片", desc = "SVG · 12周热点图 + 统计摘要", onClick = onExportHeatmap)
                Spacer(Modifier.height(8.dp))
                ExportOption(label = "全部记录表格", desc = "CSV · 所有历史记录明细", onClick = onExportCsv)
                if (hasSelection) {
                    Spacer(Modifier.height(8.dp))
                    ExportOption(label = "当前日期记录", desc = "SVG · 选中日期的记录明细", onClick = onExportSingleDay)
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } }
    )
}

@Composable
private fun ExportOption(label: String, desc: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() },
        shape = RoundedCornerShape(8.dp),
        color = IOSColors.Background
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(label, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = IOSColors.Label)
            Text(desc, fontSize = 11.sp, color = IOSColors.SecondaryLabel)
        }
    }
}
