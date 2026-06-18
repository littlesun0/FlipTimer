package com.example.fliptimer.ui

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.fliptimer.data.db.TimeRecordEntity
import com.example.fliptimer.util.HeatmapCell
import kotlinx.coroutines.delay

/**
 * 历史记录页。
 *
 * 结构：统计卡片 → 热点图 → 按日期分组的记录列表（stickyHeader）
 */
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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("历史记录") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    Box {
                        IconButton(onClick = { showMenu = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "菜单")
                        }
                        DropdownMenu(
                            expanded = showMenu,
                            onDismissRequest = { showMenu = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("导出数据") },
                                onClick = {
                                    showMenu = false
                                    showExportDialog = true
                                }
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            )
        }
    ) { padding ->
        if (uiState.isLoading) {
            Box(
                Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // ── 统计卡片 ──
            item {
                StatsCard(
                    selectedDate = uiState.selectedDate,
                    count = uiState.selectedCount,
                    durationMs = uiState.selectedDurationMs,
                    interruptedCount = uiState.selectedInterruptedCount,
                    onClearSelection = { viewModel.selectToday() },
                    formatDateLabel = { viewModel.formatDateLabel(it) },
                    formatTotalDuration = { viewModel.formatTotalDuration(it) }
                )
            }

            // ── 热点图 ──
            item {
                HeatmapView(
                    cells = uiState.heatmapCells,
                    selectedDate = uiState.selectedDate,
                    onCellClick = { viewModel.selectDate(it) },
                    formatTooltip = { ms ->
                        if (ms == 0L) "无记录"
                        else viewModel.formatTotalDuration(ms)
                    }
                )
            }

            // ── 按日期分组的记录列表 ──
            uiState.groupedRecords.forEach { (date, records) ->
                stickyHeader {
                    DateHeader(
                        date = date,
                        records = records,
                        viewModel = viewModel
                    )
                }
                items(records, key = { it.id }) { record ->
                    RecordItem(
                        startTime = viewModel.formatTimeOnly(record.startTime),
                        duration = viewModel.formatDuration(record.durationMs),
                        isInterrupted = record.status == "interrupted"
                    )
                }
            }

            // 底部留白
            item { Spacer(Modifier.height(32.dp)) }
        }
    }

    // ── 导出对话框 ──
    if (showExportDialog) {
        ExportDialog(
            hasSelection = uiState.selectedDate != null,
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
// 统计卡片
// ──────────────────────────────────────

@Composable
private fun StatsCard(
    selectedDate: String?,
    count: Int,
    durationMs: Long,
    interruptedCount: Int,
    onClearSelection: () -> Unit,
    formatDateLabel: (String) -> String,
    formatTotalDuration: (Long) -> String
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (selectedDate != null) formatDateLabel(selectedDate) else "今日",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary
                )
                if (selectedDate != null) {
                    TextButton(onClick = onClearSelection) {
                        Text("✕ 返回今日", fontSize = 12.sp)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                StatItem(value = "$count", label = "完成次数")
                StatItem(value = formatTotalDuration(durationMs), label = "累计时长")
                if (interruptedCount > 0) {
                    StatItem(value = "$interruptedCount", label = "中断")
                }
            }
        }
    }
}

// ──────────────────────────────────────
// 热点图
// ──────────────────────────────────────

@Composable
private fun HeatmapView(
    cells: List<HeatmapCell>,
    selectedDate: String?,
    onCellClick: (String) -> Unit,
    formatTooltip: (Long) -> String
) {
    val levelColors = longArrayOf(
        0xFFF0F0F0L,  // 0: 无记录
        0xFFC8E6C9L,  // 1: 1~30min
        0xFF66BB6AL,  // 2: 30~60min
        0xFF2E7D32L,  // 3: 60~120min
        0xFF1B5E20L   // 4: >120min
    )

    var tooltipDate by remember { mutableStateOf<String?>(null) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                "计时分布",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
            )
            Spacer(Modifier.height(8.dp))

            // 星期标签
            Row(modifier = Modifier.fillMaxWidth()) {
                Spacer(Modifier.width(28.dp))
                val dayLabels = arrayOf("一", "二", "三", "四", "五", "六", "日")
                dayLabels.forEach { label ->
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            label,
                            fontSize = 9.sp,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
                        )
                    }
                }
            }
            Spacer(Modifier.height(2.dp))

            // 按周分组渲染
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
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color(levelColors[cell.level]))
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
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                                        )
                                )
                            }
                        }
                    }
                }
            }

            // Tooltip（长按显示，2s 后自动消失）
            if (tooltipDate != null) {
                val cell = cells.find { it.date == tooltipDate }
                if (cell != null) {
                    Spacer(Modifier.height(4.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "${tooltipDate}  ${formatTooltip(cell.totalMs)}",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.inverseOnSurface
                        )
                    }
                }
                LaunchedEffect(tooltipDate) {
                    delay(2000)
                    tooltipDate = null
                }
            }

            // 颜色图例
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("少", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f))
                levelColors.forEach { color ->
                    Box(
                        modifier = Modifier
                            .padding(horizontal = 1.dp)
                            .size(10.dp)
                            .clip(RoundedCornerShape(1.dp))
                            .background(Color(color))
                    )
                }
                Text("多", fontSize = 9.sp, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f))
            }
        }
    }
}

// ──────────────────────────────────────
// 日期标题（stickyHeader）
// ──────────────────────────────────────

@Composable
private fun DateHeader(
    date: String,
    records: List<TimeRecordEntity>,
    viewModel: HistoryViewModel
) {
    val totalMs = records.filter { it.status == "completed" }.sumOf { it.durationMs }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.background
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = viewModel.formatDateLabel(date),
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = "合计 ${viewModel.formatTotalDuration(totalMs)}",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
            )
        }
    }
}

// ──────────────────────────────────────
// 记录条目
// ──────────────────────────────────────

@Composable
private fun RecordItem(
    startTime: String,
    duration: String,
    isInterrupted: Boolean
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Timer,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                    tint = if (isInterrupted)
                        MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
                    else
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = startTime,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isInterrupted) {
                    Text(
                        text = "⚠ ",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
                    )
                }
                Text(
                    text = duration,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

// ──────────────────────────────────────
// 导出对话框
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
                Text("选择导出格式：", fontSize = 14.sp)
                Spacer(Modifier.height(12.dp))

                // 热点图卡片 SVG
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onExportHeatmap() },
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("📊", fontSize = 20.sp)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("热点图卡片", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            Text(
                                "SVG · 12周热点图 + 统计摘要",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                            )
                        }
                    }
                }

                Spacer(Modifier.height(8.dp))

                // 全部记录 CSV
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onExportCsv() },
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("📋", fontSize = 20.sp)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("全部记录表格", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                            Text(
                                "CSV · 所有历史记录明细",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                            )
                        }
                    }
                }

                // 单日 SVG（仅在选中日期时显示）
                if (hasSelection) {
                    Spacer(Modifier.height(8.dp))
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onExportSingleDay() },
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("📄", fontSize = 20.sp)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text("当前日期记录", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                                Text(
                                    "SVG · 选中日期的记录明细",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}

// ──────────────────────────────────────
// 统计数字项
// ──────────────────────────────────────

@Composable
private fun StatItem(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = label,
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
        )
    }
}
