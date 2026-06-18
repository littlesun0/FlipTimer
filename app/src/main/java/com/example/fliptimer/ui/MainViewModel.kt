package com.example.fliptimer.ui

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.fliptimer.service.TimerService
import com.example.fliptimer.util.TimeFormatter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 主界面 UI 状态（v2 极简版）。
 */
data class MainUiState(
    val isTiming: Boolean = false,
    val elapsedMs: Long = 0
)

/**
 * 主界面 ViewModel。
 *
 * 职责：启动/维持前台 Service + 轮询计时状态。
 * 统计数据、历史记录等由 HistoryViewModel 独立管理。
 */
@HiltViewModel
class MainViewModel @Inject constructor(
    application: Application
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        startAndBindService()
    }

    // ── Service 启动 + 状态轮询 ──

    private fun startAndBindService() {
        val intent = Intent(getApplication(), TimerService::class.java)
        getApplication<Application>().startForegroundService(intent)
        startStatusPolling()
    }

    /**
     * 每秒轮询 TimerService 的状态。
     */
    private fun startStatusPolling() {
        viewModelScope.launch {
            while (true) {
                val serviceState = TimerService.getInstanceState()
                _uiState.update {
                    it.copy(
                        isTiming = serviceState.isTiming,
                        elapsedMs = serviceState.elapsedMs
                    )
                }
                kotlinx.coroutines.delay(1000)
            }
        }
    }

    // ── 格式化（委托给 TimeFormatter） ──

    fun formatDuration(ms: Long): String = TimeFormatter.formatDuration(ms)
}
