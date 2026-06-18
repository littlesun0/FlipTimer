package com.example.fliptimer.data.db

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "time_record")
data class TimeRecordEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,

    @ColumnInfo(name = "start_time")
    val startTime: Long,

    @ColumnInfo(name = "end_time")
    val endTime: Long = 0,

    @ColumnInfo(name = "duration_ms")
    val durationMs: Long = 0,

    /**
     * "pending"   — 已开始计时，尚未结束（Service 中断恢复用）
     * "completed" — 正常完成的计时
     * "interrupted" — 异常中断的计时
     */
    val status: String = "pending",

    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis()
)
