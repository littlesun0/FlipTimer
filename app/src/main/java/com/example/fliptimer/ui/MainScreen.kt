package com.example.fliptimer.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FlipToBack
import androidx.compose.material.icons.filled.FlipToFront
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(viewModel: MainViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "翻转计时",
                        fontWeight = FontWeight.Medium
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(24.dp))

            // ── 计时器区域 ──
            TimerDisplay(
                isTiming = uiState.isTiming,
                elapsedMs = uiState.elapsedMs,
                viewModel = viewModel
            )

            Spacer(modifier = Modifier.height(32.dp))

            // ── 说明卡片 ──
            InstructionCard(isTiming = uiState.isTiming)

            Spacer(modifier = Modifier.height(24.dp))

            // ── 统计概览 ──
            if (uiState.totalCount > 0) {
                StatsRow(
                    totalCount = uiState.totalCount,
                    totalDuration = viewModel.formatTotalDuration(uiState.totalDurationMs)
                )
                Spacer(modifier = Modifier.height(16.dp))
            }

            // ── 最近记录 ──
            if (uiState.recentRecords.isNotEmpty()) {
                RecentRecordsSection(
                    records = uiState.recentRecords,
                    viewModel = viewModel
                )
            }

            // ── Service 状态指示 ──
            Spacer(modifier = Modifier.weight(1f))
            ServiceStatusIndicator(isRunning = uiState.isServiceRunning)
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

// ──────────────────────────────────────
// 计时器显示
// ──────────────────────────────────────

@Composable
private fun TimerDisplay(
    isTiming: Boolean,
    elapsedMs: Long,
    viewModel: MainViewModel
) {
    AnimatedContent(
        targetState = isTiming,
        transitionSpec = {
            fadeIn() togetherWith fadeOut()
        },
        label = "timer"
    ) { timing ->
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // 图标
            Icon(
                imageVector = if (timing) Icons.Default.FlipToFront else Icons.Default.FlipToBack,
                contentDescription = null,
                modifier = Modifier
                    .size(56.dp)
                    .alpha(if (timing) 1f else 0.4f),
                tint = if (timing) MaterialTheme.colorScheme.primary
                       else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
            )

            Spacer(modifier = Modifier.height(12.dp))

            // 计时数字
            Text(
                text = viewModel.formatDuration(elapsedMs),
                fontSize = if (timing) 56.sp else 48.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = if (timing) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = if (timing) "计时中…" else "等待翻转",
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
            )
        }
    }
}

// ──────────────────────────────────────
// 操作说明卡片
// ──────────────────────────────────────

@Composable
private fun InstructionCard(isTiming: Boolean) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isTiming) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (isTiming) "屏幕朝上停止计时" else "屏幕朝下开始计时",
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
                color = if (isTiming) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = if (isTiming) "将手机翻面，屏幕朝上放置即可结束" else "将手机翻转，屏幕朝下放置在桌面上",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
            )
        }
    }
}

// ──────────────────────────────────────
// 统计概览
// ──────────────────────────────────────

@Composable
private fun StatsRow(totalCount: Int, totalDuration: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        StatItem(label = "完成次数", value = "$totalCount")
        StatItem(label = "累计时长", value = totalDuration)
    }
}

@Composable
private fun StatItem(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = label,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
        )
    }
}

// ──────────────────────────────────────
// 最近记录
// ──────────────────────────────────────

@Composable
private fun RecentRecordsSection(
    records: List<com.example.fliptimer.data.db.TimeRecordEntity>,
    viewModel: MainViewModel
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Default.History,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "最近记录",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )
        }
        Spacer(modifier = Modifier.height(8.dp))

        records.forEach { record ->
            RecordItem(
                startTime = viewModel.formatRecordTime(record.startTime),
                duration = viewModel.formatDuration(record.durationMs),
                isInterrupted = record.status == "interrupted"
            )
        }
    }
}

@Composable
private fun RecordItem(startTime: String, duration: String, isInterrupted: Boolean) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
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
                    tint = if (isInterrupted) MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
                           else MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = startTime,
                    fontSize = 14.sp,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.8f)
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isInterrupted) {
                    Text(
                        text = "中断 ",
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
// Service 状态
// ──────────────────────────────────────

@Composable
private fun ServiceStatusIndicator(isRunning: Boolean) {
    Row(
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(
                    if (isRunning) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                    else MaterialTheme.colorScheme.error.copy(alpha = 0.6f)
                )
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = if (isRunning) "后台服务运行中" else "后台服务已停止",
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f)
        )
    }
}
