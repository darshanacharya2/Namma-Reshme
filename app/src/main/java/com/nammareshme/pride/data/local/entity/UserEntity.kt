package com.nammareshme.pride.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Room Entity for the Farmer/User.
 * Mirrors the web app's User interface exactly.
 */
@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey
    val id: String,                        // UUID
    val name: String,
    val phoneNumber: String,
    val email: String,
    val userId: String,                    // Login user ID (unique)
    val password: String,                  // Stored as plain text for demo; use hashing in production
    val theme: String = "light",           // "light" or "dark"
    val notificationsEnabled: Boolean = true,
    val language: String = "en"            // "en" or "kn"
)
