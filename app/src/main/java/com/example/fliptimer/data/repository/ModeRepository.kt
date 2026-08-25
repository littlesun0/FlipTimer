package com.example.fliptimer.data.repository

import android.content.Context
import androidx.core.content.edit
import com.example.fliptimer.domain.TimerMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * 计时模式仓库：持久化当前模式（自动/手动）到 SharedPreferences，
 * 并通过 StateFlow 在 Service 与 ViewModel 之间共享。
 *
 * 作为进程内单一数据源，切换模式无需额外 Intent，双方订阅同一个 Flow 即时同步。
 */
@Singleton
class ModeRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _mode = MutableStateFlow(loadMode())
    val mode: StateFlow<TimerMode> = _mode.asStateFlow()

    /** 切换模式并持久化 */
    fun setMode(mode: TimerMode) {
        _mode.value = mode
        prefs.edit { putString(KEY_MODE, mode.name) }
    }

    private fun loadMode(): TimerMode {
        val name = prefs.getString(KEY_MODE, null) ?: return TimerMode.AUTO
        return runCatching { TimerMode.valueOf(name) }.getOrDefault(TimerMode.AUTO)
    }

    companion object {
        private const val PREFS_NAME = "flip_timer_settings"
        private const val KEY_MODE = "timer_mode"
    }
}
