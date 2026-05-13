package com.nammareshme.pride.data.local.dao

import androidx.room.*
import com.nammareshme.pride.data.local.entity.BatchEntity
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object for BatchEntity.
 */
@Dao
interface BatchDao {

    /**
     * Get all batches for a specific farmer, ordered by start date (newest first).
     * Returns a Flow so the UI automatically updates when the DB changes.
     */
    @Query("SELECT * FROM batches WHERE userId = :userId ORDER BY startDate DESC")
    fun getBatchesForUser(userId: String): Flow<List<BatchEntity>>

    /**
     * One-shot query to get all batches for a user (for use in coroutines).
     */
    @Query("SELECT * FROM batches WHERE userId = :userId ORDER BY startDate DESC")
    suspend fun getBatchesForUserOnce(userId: String): List<BatchEntity>

    @Query("SELECT * FROM batches WHERE id = :batchId LIMIT 1")
    suspend fun getBatchById(batchId: String): BatchEntity?

    /**
     * Get the currently active batch (status = 'active') for a user.
     */
    @Query("SELECT * FROM batches WHERE userId = :userId AND status = 'active' ORDER BY startDate DESC LIMIT 1")
    fun getActiveBatch(userId: String): Flow<BatchEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(batch: BatchEntity)

    @Update
    suspend fun update(batch: BatchEntity)

    /**
     * Mark a batch as completed.
     */
    @Query("UPDATE batches SET status = 'completed' WHERE id = :batchId")
    suspend fun completeBatch(batchId: String)

    @Query("DELETE FROM batches WHERE id = :batchId")
    suspend fun deleteById(batchId: String)

    @Delete
    suspend fun delete(batch: BatchEntity)
}
