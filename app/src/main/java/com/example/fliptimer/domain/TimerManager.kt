package com.example.fliptimer.domain

import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.cancel
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

enum class TimerState { IDLE, RUNNING }

@Singleton
class TimerManager @Inject constructor() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private var startElapsedMs: Long = 0
    private var activeRecordId: Long = 0
    private var startWallClockMs: Long = 0
    private var tickJob: Job? = null

    private val _state = MutableStateFlow(TimerState.IDLE)
    val state = _state.asStateFlow()

    private val _elapsedMs = MutableStateFlow(0L)
    val elapsedMs = _elapsedMs.asStateFlow()

    fun start(recordId: Long, wallClockStart: Long) {
        startElapsedMs = SystemClock.elapsedRealtime()
        startWallClockMs = wallClockStart
        activeRecordId = recordId
        _state.value = TimerState.RUNNING
        _elapsedMs.value = 0
        startTicking()
    }

    fun stop(): Triple<Long, Long, Long> {
        tickJob?.cancel()
        tickJob = null
        val durationMs = getCurrentElapsedMs()
        val endWallClock = System.currentTimeMillis()
        val recordId = activeRecordId
        activeRecordId = 0
        _state.value = TimerState.IDLE
        _elapsedMs.value = 0
        return Triple(recordId, endWallClock, durationMs)
    }

    fun getCurrentElapsedMs(): Long {
        if (_state.value != TimerState.RUNNING) return _elapsedMs.value
        return SystemClock.elapsedRealtime() - startElapsedMs
    }

    fun getActiveRecordId(): Long = activeRecordId
    fun getStartWallClock(): Long = startWallClockMs
    fun isRunning(): Boolean = _state.value == TimerState.RUNNING

    /** 释放 CoroutineScope，防止协程泄漏。应在 Application 或 Service 销毁时调用。 */
    fun destroy() {
        tickJob?.cancel()
        tickJob = null
        scope.coroutineContext.cancel()
    }

    private fun startTicking() {
        tickJob?.cancel()
        tickJob = scope.launch {
            while (isActive && _state.value == TimerState.RUNNING) {
                _elapsedMs.value = SystemClock.elapsedRealtime() - startElapsedMs
                delay(1000)
            }
        }
    }
}
