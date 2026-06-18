package com.example.fliptimer.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TimeRecordDao {

    @Insert
    suspend fun insert(record: TimeRecordEntity): Long

    @Update
    suspend fun update(record: TimeRecordEntity)

    @androidx.room.Delete
    suspend fun delete(record: TimeRecordEntity)

    @Query("SELECT * FROM time_record WHERE status = 'completed' OR status = 'interrupted' ORDER BY start_time DESC LIMIT :limit")
    fun getRecentRecords(limit: Int = 50): Flow<List<TimeRecordEntity>>

    @Query("SELECT * FROM time_record WHERE status = 'pending' ORDER BY id DESC LIMIT 1")
    suspend fun getPendingRecord(): TimeRecordEntity?

    @Query("SELECT * FROM time_record ORDER BY start_time DESC LIMIT :limit")
    fun getAllRecent(limit: Int = 5): Flow<List<TimeRecordEntity>>

    @Query("SELECT COUNT(*) FROM time_record WHERE status = 'completed'")
    fun getCompletedCount(): Flow<Int>

    @Query("SELECT COALESCE(SUM(duration_ms), 0) FROM time_record WHERE status = 'completed'")
    fun getTotalDurationMs(): Flow<Long>

    /** 获取全部已完成/中断记录（用于历史页列表 + 统计聚合） */
    @Query("SELECT * FROM time_record WHERE status != 'pending' ORDER BY start_time DESC")
    fun getAllRecordsForHistory(): Flow<List<TimeRecordEntity>>
}
