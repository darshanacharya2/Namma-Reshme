package com.nammareshme.pride.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Room Entity for a Climate Log entry.
 * Mirrors the web app's ClimateLog interface.
 *
 * Fields:
 *  - id          : UUID string (Primary key)
 *  - batchId     : Foreign key → BatchEntity.id
 *  - timestamp   : ISO-8601 datetime string
 *  - temperature : Float (validated: 10.0 – 45.0 °C)
 *  - humidity    : Int   (validated: 30 – 100 %)
 *  - stage       : InstarStage enum value as String
 *                  One of: "1st Instar", "2nd Instar", "3rd Instar", "4th Instar", "5th Instar", "Spinning"
 */
@Entity(
    tableName = "climate_logs",
    foreignKeys = [
        ForeignKey(
            entity = BatchEntity::class,
            parentColumns = ["id"],
            childColumns = ["batchId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["batchId"])]
)
data class ClimateLogEntity(
    @PrimaryKey
    val id: String,
    val batchId: String,
    val timestamp: String,
    val temperature: Float,
    val humidity: Int,
    val stage: String                      // InstarStage enum value as String
)
