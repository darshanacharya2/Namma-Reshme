package com.nammareshme.pride.data.repository

import com.nammareshme.pride.data.local.dao.ClimateLogDao
import com.nammareshme.pride.data.local.entity.ClimateLogEntity
import com.nammareshme.pride.domain.model.ClimateLog
import com.nammareshme.pride.domain.model.InstarStage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * ClimateLogRepository — manages all climate reading entries.
 *
 * Responsibilities:
 *  - Save a new temperature/humidity reading (3×/day)
 *  - Observe all logs for a batch (drives History screen)
 *  - Fetch the latest log (drives ClimateDial + AdvicePanel)
 *  - Fetch recent logs for AI insight prompts
 *  - Delete individual or all logs for a batch
 *
 * Mirrors db.saveLog / db.getLogs in utils.ts.
 */
class ClimateLogRepository(private val climateLogDao: ClimateLogDao) {

    // ─────────────────────────────────────────────────────────
    // Reactive Flows
    // ─────────────────────────────────────────────────────────

    /**
     * Live ordered list of all logs for the selected batch (oldest → newest).
     * Dashboard & History fragments collect this Flow.
     */
    fun getLogsForBatch(batchId: String): Flow<List<ClimateLog>> =
        climateLogDao.getLogsForBatch(batchId).map { list ->
            list.map { it.toDomain() }
        }

    // ─────────────────────────────────────────────────────────
    // One-shot queries (suspend)
    // ─────────────────────────────────────────────────────────

    /**
     * Get the single most recent log entry.
     * Used to:
     *  - Power the ClimateDial display values
     *  - Determine advice via LogicEngine.getAdvice()
     *  - Check time-since-last-log for reminder worker
     */
    suspend fun getLatestLog(batchId: String): ClimateLog? =
        climateLogDao.getLatestLog(batchId)?.toDomain()

    /**
     * Get the last N logs for Gemini AI context.
     * Equivalent to logs.slice(-5) in geminiService.ts.
     */
    suspend fun getRecentLogs(batchId: String, limit: Int = 5): List<ClimateLog> =
        climateLogDao.getRecentLogs(batchId, limit).map { it.toDomain() }

    suspend fun getAllLogsOnce(batchId: String): List<ClimateLog> =
        climateLogDao.getLogsForBatchOnce(batchId).map { it.toDomain() }

    // ─────────────────────────────────────────────────────────
    // Write operations
    // ─────────────────────────────────────────────────────────

    /**
     * Save a new climate reading (called on LogForm submit).
     * The ViewModel passes the UUID, batchId, and current stage.
     *
     * Validation (10–45 °C, 30–100 %) must be done in the ViewModel
     * before calling this method.
     */
    suspend fun saveLog(
        id: String,
        batchId: String,
        timestamp: String,
        temperature: Float,
        humidity: Int,
        stage: InstarStage
    ) {
        climateLogDao.insert(
            ClimateLogEntity(
                id = id,
                batchId = batchId,
                timestamp = timestamp,
                temperature = temperature,
                humidity = humidity,
                stage = stage.displayValue
            )
        )
    }

    suspend fun deleteLog(logId: String) {
        climateLogDao.deleteById(logId)
    }

    /** Called when a batch is deleted — cleans up orphaned logs. */
    suspend fun deleteAllLogsForBatch(batchId: String) {
        climateLogDao.deleteAllForBatch(batchId)
    }

    // ─────────────────────────────────────────────────────────
    // Mapper
    // ─────────────────────────────────────────────────────────

    private fun ClimateLogEntity.toDomain() = ClimateLog(
        id = id,
        batchId = batchId,
        timestamp = timestamp,
        temperature = temperature,
        humidity = humidity,
        stage = InstarStage.fromString(stage)
    )
}
