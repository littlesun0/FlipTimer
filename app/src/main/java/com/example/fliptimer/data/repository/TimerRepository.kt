package com.example.fliptimer.data.repository

import com.example.fliptimer.data.db.AppDatabase
import com.example.fliptimer.data.db.TimeRecordEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class TimerRepository @Inject constructor(
    private val db: AppDatabase
) {
    private val dao = db.timeRecordDao()

    /** 保护 pending 记录读写操作的互斥锁，防止 finishRecord 与 markPendingAsInterrupted 竞态 */
    private val pendingMutex = Mutex()

    /** 插入一条 pending 记录，返回 recordId */
    suspend fun startRecord(startTime: Long): Long {
        val record = TimeRecordEntity(
            startTime = startTime,
            status = "pending"
        )
        return dao.insert(record)
    }

    /** 完成记录：填写 endTime 和 durationMs（durationMs 由 TimerManager 基于 elapsedRealtime 计算），不满 1 分钟则丢弃 */
    suspend fun finishRecord(endTime: Long, durationMs: Long) {
        pendingMutex.withLock {
            val pending = dao.getPendingRecord() ?: return

            // 计时不足 1 分钟，不保存记录
            if (durationMs < 60_000) {
                dao.delete(pending)
                return
            }

            val updated = pending.copy(
                endTime = endTime,
                durationMs = durationMs,
                status = "completed"
            )
            dao.update(updated)
        }
    }

    /** 标记所有 pending 记录为 interrupted */
    suspend fun markPendingAsInterrupted(endTime: Long) {
        pendingMutex.withLock {
            val pending = dao.getPendingRecord() ?: return
            val durationMs = endTime - pending.startTime
            val updated = pending.copy(
                endTime = endTime,
                durationMs = durationMs.coerceAtLeast(0),
                status = "interrupted"
            )
            dao.update(updated)
        }
    }

    /** 获取未完成的记录 */
    suspend fun getPendingRecord(): TimeRecordEntity? = dao.getPendingRecord()

    /** 最近 N 条记录 */
    fun getRecentRecords(limit: Int = 5): Flow<List<TimeRecordEntity>> =
        dao.getAllRecent(limit)

    /** 全部已完成/中断记录 */
    fun getAllRecords(): Flow<List<TimeRecordEntity>> =
        dao.getRecentRecords(50)

    fun getCompletedCount(): Flow<Int> = dao.getCompletedCount()

    fun getTotalDurationMs(): Flow<Long> = dao.getTotalDurationMs()

    /** 获取全部非 pending 记录（用于历史页） */
    fun getAllRecordsForHistory(): Flow<List<TimeRecordEntity>> =
        dao.getAllRecordsForHistory()
}
