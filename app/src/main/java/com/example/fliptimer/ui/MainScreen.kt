package com.example.fliptimer.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FlipToBack
import androidx.compose.material.icons.filled.FlipToFront
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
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
import kotlinx.coroutines.launch

/**
 * 主界面。
 *
 * 使用 HorizontalPager 实现左右滑动切换：
 * - Page 0：极简计时器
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
                    viewModel = viewModel
                )
                1 -> HistoryPage(
                    onBack = { scope.launch { pagerState.animateScrollToPage(0) } }
                )
            }
        }

        // ── 页面指示器 ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 24.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // 圆点指示器
            repeat(2) { index ->
                val isActive = pagerState.currentPage == index
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .size(if (isActive) 8.dp else 6.dp)
                        .clip(CircleShape)
                        .background(
                            if (isActive) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f)
                        )
                )
            }

            // 滑动提示箭头（页面 0 时左箭头亮，页面 1 时右箭头亮）
            Spacer(Modifier.width(12.dp))
            Text(
                text = "‹",
                fontSize = 18.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(
                    alpha = if (pagerState.currentPage == 0) 0.3f else 0.12f
                )
            )
            Text(
                text = "›",
                fontSize = 18.sp,
                color = MaterialTheme.colorScheme.onSurface.copy(
                    alpha = if (pagerState.currentPage == 1) 0.3f else 0.12f
                )
            )
        }
    }
}

// ──────────────────────────────────────
// 计时器页（极简）
// ──────────────────────────────────────

@Composable
private fun TimerPage(
    isTiming: Boolean,
    elapsedMs: Long,
    viewModel: MainViewModel
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = isTiming,
            transitionSpec = {
                (fadeIn() togetherWith fadeOut()).apply {
                    // 等待态和计时态之间的过渡时长
                }
            },
            label = "timer"
        ) { timing ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                // 翻转图标
                Icon(
                    imageVector = if (timing) Icons.Default.FlipToFront
                                  else Icons.Default.FlipToBack,
                    contentDescription = null,
                    modifier = Modifier
                        .size(56.dp)
                        .alpha(if (timing) 1f else 0.4f),
                    tint = if (timing) MaterialTheme.colorScheme.primary
                           else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)
                )

                Spacer(modifier = Modifier.height(24.dp))

                // 计时数字
                Text(
                    text = viewModel.formatDuration(elapsedMs),
                    fontSize = if (timing) 64.sp else 48.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = if (timing) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f),
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

// ──────────────────────────────────────
// 历史记录页（委托给 HistoryScreen）
// ──────────────────────────────────────

@Composable
private fun HistoryPage(onBack: () -> Unit) {
    HistoryScreen(onBack = onBack)
}
