package com.nammareshme.pride.data.repository

import com.nammareshme.pride.data.local.dao.UserDao
import com.nammareshme.pride.data.local.entity.UserEntity
import com.nammareshme.pride.domain.model.User
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * UserRepository — single source of truth for farmer authentication & profile.
 *
 * Responsibilities:
 *  - Register a new farmer (with userId uniqueness check)
 *  - Authenticate (login) a farmer
 *  - Update profile (name, phone, email, theme, language, notifications)
 *  - Observe live profile changes as a Flow
 *
 * Mirrors the db.getUsers / db.saveUser / db.updateUser helpers in utils.ts.
 */
class UserRepository(private val userDao: UserDao) {

    // ─────────────────────────────────────────────────────────
    // Authentication
    // ─────────────────────────────────────────────────────────

    /**
     * Try to log in with userId + password.
     * Returns the User domain model on success, null on failure.
     */
    suspend fun login(userId: String, password: String): User? {
        return userDao.login(userId, password)?.toDomain()
    }

    /**
     * Check if a userId is already taken before registration.
     */
    suspend fun isUserIdTaken(userId: String): Boolean {
        return userDao.findByUserId(userId) != null
    }

    /**
     * Register a new farmer. Returns true if successful, false if userId taken.
     *
     * Password is stored as-is here (plain-text for demo/college project).
     * In production, hash with BCrypt or Android Keystore.
     */
    suspend fun register(
        id: String,
        name: String,
        phoneNumber: String,
        email: String,
        userId: String,
        password: String
    ): Boolean {
        if (isUserIdTaken(userId)) return false
        userDao.insert(
            UserEntity(
                id = id,
                name = name,
                phoneNumber = phoneNumber,
                email = email,
                userId = userId,
                password = password
            )
        )
        return true
    }

    // ─────────────────────────────────────────────────────────
    // Profile Management
    // ─────────────────────────────────────────────────────────

    suspend fun getUserById(id: String): User? {
        return userDao.findById(id)?.toDomain()
    }

    /**
     * Update farmer profile. Called from ProfileViewModel when the
     * farmer saves edits (name, phone, email, theme, language, notifications).
     */
    suspend fun updateUser(user: User) {
        userDao.update(user.toEntity())
    }

    /**
     * Observe the live profile of a farmer (for Settings / Profile screens).
     */
    fun observeUser(id: String): Flow<User?> {
        return userDao.observeUser(id).map { it?.toDomain() }
    }

    // ─────────────────────────────────────────────────────────
    // Mappers
    // ─────────────────────────────────────────────────────────

    private fun UserEntity.toDomain() = User(
        id = id,
        name = name,
        phoneNumber = phoneNumber,
        email = email,
        userId = userId,
        password = password,
        theme = theme,
        notificationsEnabled = notificationsEnabled,
        language = language
    )

    private fun User.toEntity() = UserEntity(
        id = id,
        name = name,
        phoneNumber = phoneNumber,
        email = email,
        userId = userId,
        password = password,
        theme = theme,
        notificationsEnabled = notificationsEnabled,
        language = language
    )
}
