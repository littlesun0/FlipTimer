package com.example.fliptimer.ui

import android.app.Application
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.fliptimer.data.repository.ModeRepository
import com.example.fliptimer.domain.TimerMode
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
    val elapsedMs: Long = 0,
    val mode: TimerMode = TimerMode.AUTO
)

/**
 * 主界面 ViewModel。
 *
 * 职责：启动/维持前台 Service + 轮询计时状态，管理计时模式（自动/手动）。
 * 统计数据、历史记录等由 HistoryViewModel 独立管理。
 */
@HiltViewModel
class MainViewModel @Inject constructor(
    application: Application,
    private val modeRepository: ModeRepository
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(MainUiState(mode = modeRepository.mode.value))
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    init {
        startAndBindService()
        observeMode()
    }

    // ── 模式 ──

    private fun observeMode() {
        viewModelScope.launch {
            modeRepository.mode.collect { mode ->
                _uiState.update { it.copy(mode = mode) }
            }
        }
    }

    /** 切换自动/手动模式（Service 监听模式变化，切换时若有计时会先停止） */
    fun toggleMode() {
        val next = if (modeRepository.mode.value == TimerMode.AUTO) TimerMode.MANUAL else TimerMode.AUTO
        modeRepository.setMode(next)
    }

    // ── 手动模式启停（通过 Intent 通知 Service） ──

    fun manualStart() = sendServiceAction(TimerService.ACTION_MANUAL_START)

    fun manualStop() = sendServiceAction(TimerService.ACTION_MANUAL_STOP)

    private fun sendServiceAction(action: String) {
        val intent = Intent(getApplication(), TimerService::class.java).apply { this.action = action }
        getApplication<Application>().startService(intent)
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
