package com.nammareshme.pride.data.local.dao

import androidx.room.*
import com.nammareshme.pride.data.local.entity.ClimateLogEntity
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object for ClimateLogEntity.
 */
@Dao
interface ClimateLogDao {

    /**
     * Observe all logs for a batch ordered by timestamp (oldest first).
     * Flow auto-emits when new data is inserted.
     */
    @Query("SELECT * FROM climate_logs WHERE batchId = :batchId ORDER BY timestamp ASC")
    fun getLogsForBatch(batchId: String): Flow<List<ClimateLogEntity>>

    /**
     * One-shot query (for use in background tasks / WorkManager).
     */
    @Query("SELECT * FROM climate_logs WHERE batchId = :batchId ORDER BY timestamp ASC")
    suspend fun getLogsForBatchOnce(batchId: String): List<ClimateLogEntity>

    /**
     * Get the most recent log for a batch (for reminder & advice calculations).
     */
    @Query("SELECT * FROM climate_logs WHERE batchId = :batchId ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLatestLog(batchId: String): ClimateLogEntity?

    /**
     * Get the last N logs for AI insights (rolling window).
     */
    @Query("SELECT * FROM climate_logs WHERE batchId = :batchId ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getRecentLogs(batchId: String, limit: Int = 5): List<ClimateLogEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(log: ClimateLogEntity)

    @Query("DELETE FROM climate_logs WHERE id = :logId")
    suspend fun deleteById(logId: String)

    @Query("DELETE FROM climate_logs WHERE batchId = :batchId")
    suspend fun deleteAllForBatch(batchId: String)
}
