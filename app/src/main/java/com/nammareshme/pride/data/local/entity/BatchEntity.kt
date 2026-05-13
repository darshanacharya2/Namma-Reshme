package com.nammareshme.pride.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Room Entity for a Silkworm Batch.
 * Mirrors the web app's Batch interface.
 *
 * Fields:
 *  - id         : UUID string (Primary key)
 *  - userId     : Foreign key → UserEntity.id
 *  - startDate  : ISO-8601 date string (e.g. "2025-05-01T00:00:00.000Z")
 *  - breed      : Silkworm breed name (e.g. "Bivoltine Hybrid")
 *  - status     : "active" | "completed"
 *  - notes      : Optional farmer notes
 */
@Entity(
    tableName = "batches",
    foreignKeys = [
        ForeignKey(
            entity = UserEntity::class,
            parentColumns = ["id"],
            childColumns = ["userId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["userId"])]
)
data class BatchEntity(
    @PrimaryKey
    val id: String,
    val userId: String,
    val startDate: String,
    val breed: String,
    val status: String = "active",         // "active" | "completed"
    val notes: String? = null
)
