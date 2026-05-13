package com.nammareshme.pride.data.local.dao

import androidx.room.*
import com.nammareshme.pride.data.local.entity.UserEntity
import kotlinx.coroutines.flow.Flow

/**
 * Data Access Object for UserEntity.
 * All DB operations are suspend (coroutine-safe).
 */
@Dao
interface UserDao {

    @Query("SELECT * FROM users WHERE userId = :userId AND password = :password LIMIT 1")
    suspend fun login(userId: String, password: String): UserEntity?

    @Query("SELECT * FROM users WHERE userId = :userId LIMIT 1")
    suspend fun findByUserId(userId: String): UserEntity?

    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): UserEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(user: UserEntity)

    @Update
    suspend fun update(user: UserEntity)

    @Delete
    suspend fun delete(user: UserEntity)

    /**
     * Observed stream of the currently logged-in user (by internal UUID).
     * The UI can collect this Flow to auto-update on profile changes.
     */
    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    fun observeUser(id: String): Flow<UserEntity?>
}
