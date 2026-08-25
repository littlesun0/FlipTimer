package com.example.fliptimer.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FlipToBack
import androidx.compose.material.icons.filled.FlipToFront
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.fliptimer.domain.TimerMode
import com.example.fliptimer.ui.theme.IOSColors
import kotlinx.coroutines.launch

/**
 * 主界面。
 *
 * 使用 HorizontalPager 实现左右滑动切换：
 * - Page 0：计时器（自动模式=翻转触发，手动模式=按钮触发）
 * - Page 1：历史记录
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MainScreen(viewModel: MainViewModel = hiltViewModel()) {
    val uiState by viewModel.uiState.collectAsState()
    val pagerState = rememberPagerState(pageCount = { 2 })
    val scope = rememberCoroutineScope()

    // 在历史页时按返回键 → 切回计时器页
    BackHandler(enabled = pagerState.currentPage == 1) {
        scope.launch { pagerState.animateScrollToPage(0) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // ── 页面区域 ──
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .weight(1f),
        ) { page ->
            when (page) {
                0 -> TimerPage(
                    isTiming = uiState.isTiming,
                    elapsedMs = uiState.elapsedMs,
                    mode = uiState.mode,
                    onToggleMode = viewModel::toggleMode,
                    onManualStart = viewModel::manualStart,
                    onManualStop = viewModel::manualStop,
                    formatDuration = viewModel::formatDuration
                )
                1 -> HistoryPage(
                    onBack = { scope.launch { pagerState.animateScrollToPage(0) } }
                )
            }
        }

        // ── 页面指示器（iOS 风格）──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(2) { index ->
                val isActive = pagerState.currentPage == index
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .size(if (isActive) 8.dp else 6.dp)
                        .clip(CircleShape)
                        .background(
                            if (isActive) IOSColors.Blue
                            else IOSColors.Separator
                        )
                )
            }
        }
    }
}

// ──────────────────────────────────────
// 计时器页
// ──────────────────────────────────────

@Composable
private fun TimerPage(
    isTiming: Boolean,
    elapsedMs: Long,
    mode: TimerMode,
    onToggleMode: () -> Unit,
    onManualStart: () -> Unit,
    onManualStop: () -> Unit,
    formatDuration: (Long) -> String
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(16.dp))

        // 自动 / 手动模式切换
        ModeSwitch(mode = mode, onToggle = onToggleMode)

        Spacer(Modifier.weight(1f))

        // 主内容区（居中）
        if (mode == TimerMode.MANUAL) {
            ManualControl(
                isTiming = isTiming,
                elapsedMs = elapsedMs,
                onStart = onManualStart,
                onStop = onManualStop,
                formatDuration = formatDuration
            )
        } else {
            AutoIndicator(
                isTiming = isTiming,
                elapsedMs = elapsedMs,
                formatDuration = formatDuration
            )
        }

        Spacer(Modifier.weight(1f))
    }
}

// ──────────────────────────────────────
// 模式切换（iOS 分段控件）
// ──────────────────────────────────────

@Composable
private fun ModeSwitch(mode: TimerMode, onToggle: () -> Unit) {
    Surface(
        modifier = Modifier.width(200.dp),
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFFE5E5EA)
    ) {
        Row(modifier = Modifier.padding(2.dp)) {
            listOf(TimerMode.AUTO to "自动", TimerMode.MANUAL to "手动").forEach { (m, label) ->
                val selected = m == mode
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (selected) Color.White else Color.Transparent)
                        .clickable(enabled = !selected) { onToggle() }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        fontSize = 14.sp,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selected) IOSColors.Label else IOSColors.SecondaryLabel
                    )
                }
            }
        }
    }
}

// ──────────────────────────────────────
// 自动模式：翻转图标 + 数字
// ──────────────────────────────────────

@Composable
private fun AutoIndicator(
    isTiming: Boolean,
    elapsedMs: Long,
    formatDuration: (Long) -> String
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        // 翻转图标
        Icon(
            imageVector = if (isTiming) Icons.Default.FlipToFront
                          else Icons.Default.FlipToBack,
            contentDescription = null,
            modifier = Modifier
                .size(56.dp)
                .alpha(if (isTiming) 1f else 0.4f),
            tint = if (isTiming) IOSColors.Blue
                   else IOSColors.TertiaryLabel
        )

        Spacer(Modifier.height(24.dp))

        // 计时数字（AutoFitText：超过 99 小时也能完整显示）
        AutoFitText(
            text = formatDuration(elapsedMs),
            modifier = Modifier.fillMaxWidth(),
            maxFontSize = if (isTiming) 64.sp else 48.sp,
            minFontSize = 28.sp,
            color = if (isTiming) IOSColors.Blue
                    else IOSColors.TertiaryLabel,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )

        Spacer(Modifier.height(14.dp))

        Text(
            text = if (isTiming) "计时中 · 翻面结束" else "手机屏幕朝下开始计时",
            fontSize = 14.sp,
            color = IOSColors.SecondaryLabel
        )
    }
}

// ──────────────────────────────────────
// 手动模式：数字 + 开始/停止大按钮
// ──────────────────────────────────────

@Composable
private fun ManualControl(
    isTiming: Boolean,
    elapsedMs: Long,
    onStart: () -> Unit,
    onStop: () -> Unit,
    formatDuration: (Long) -> String
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        AutoFitText(
            text = formatDuration(elapsedMs),
            modifier = Modifier.fillMaxWidth(),
            maxFontSize = 64.sp,
            minFontSize = 28.sp,
            color = if (isTiming) IOSColors.Blue else IOSColors.TertiaryLabel,
            fontWeight = FontWeight.Bold,
            fontFamily = FontFamily.Monospace
        )

        Spacer(Modifier.height(32.dp))

        // 开始 / 停止大按钮（iOS 风格圆形按钮）
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(CircleShape)
                .background(if (isTiming) IOSColors.Red else IOSColors.Blue)
                .clickable { if (isTiming) onStop() else onStart() },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (isTiming) "停止" else "开始",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(Modifier.height(14.dp))

        Text(
            text = if (isTiming) "点击按钮停止计时" else "点击按钮开始计时",
            fontSize = 13.sp,
            color = IOSColors.SecondaryLabel
        )
    }
}

// ──────────────────────────────────────
// 历史记录页（委托给 HistoryScreen）
// ──────────────────────────────────────

@Composable
private fun HistoryPage(onBack: () -> Unit) {
    HistoryScreen(onBack = onBack)
}
