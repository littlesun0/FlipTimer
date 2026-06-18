package com.example.fliptimer.ui

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.fliptimer.data.db.TimeRecordEntity
import com.example.fliptimer.data.repository.TimerRepository
import com.example.fliptimer.service.TimerService
import com.example.fliptimer.util.TimeFormatter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class MainUiState(
    val isTiming: Boolean = false,
    val elapsedMs: Long = 0,
    val isServiceRunning: Boolean = false,
    val recentRecords: List<TimeRecordEntity> = emptyList(),
    val totalDurationMs: Long = 0,
    val totalCount: Int = 0
)

@HiltViewModel
class MainViewModel @Inject constructor(
    application: Application,
    private val timerRepository: TimerRepository
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        // 确保 Service 运行
        startAndBindService()

        // 修复启动前未完成记录
        viewModelScope.launch {
            timerRepository.markPendingAsInterrupted(System.currentTimeMillis())
        }

        // 收集最近记录
        viewModelScope.launch {
            timerRepository.getRecentRecords(5).collect { records ->
                _uiState.update { it.copy(recentRecords = records) }
            }
        }

        // 收集统计数据
        viewModelScope.launch {
            timerRepository.getCompletedCount().collect { count ->
                _uiState.update { it.copy(totalCount = count) }
            }
        }

        viewModelScope.launch {
            timerRepository.getTotalDurationMs().collect { total ->
                _uiState.update { it.copy(totalDurationMs = total) }
            }
        }
    }

    // ──────────────────────────────────────
    // Service 绑定 + 状态轮询
    // ──────────────────────────────────────

    private fun startAndBindService() {
        val intent = Intent(getApplication(), TimerService::class.java)
        getApplication<Application>().startForegroundService(intent)
        startStatusPolling()
    }

    /**
     * 每 500ms 轮询 TimerService 的状态。
     * 使用轮询而非绑定是因为 Hilt + ServiceConnection 在 Compose 中较复杂，
     * 且我们的状态同步频率不高。
     */
    private fun startStatusPolling() {
        viewModelScope.launch {
            while (true) {
                val serviceState = TimerService.getInstanceState()
                _uiState.update {
                    it.copy(
                        isTiming = serviceState.isTiming,
                        elapsedMs = serviceState.elapsedMs,
                        isServiceRunning = serviceState.isRunning
                    )
                }
                kotlinx.coroutines.delay(1000)
            }
        }
    }

    // ──────────────────────────────────────
    // 格式化工具（委托给 TimeFormatter）
    // ──────────────────────────────────────

    fun formatDuration(ms: Long): String = TimeFormatter.formatDuration(ms)

    fun formatRecordTime(timestamp: Long): String = TimeFormatter.formatRecordTime(timestamp)

    fun formatTotalDuration(ms: Long): String = TimeFormatter.formatTotalDuration(ms)
}
