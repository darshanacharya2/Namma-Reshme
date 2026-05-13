package com.nammareshme.pride.domain.model

/**
 * Domain model for a logged-in Farmer.
 * This is the clean model used by the UI layer (ViewModel/Fragment).
 * Mapped FROM UserEntity by UserRepository.
 */
data class User(
    val id: String,
    val name: String,
    val phoneNumber: String,
    val email: String,
    val userId: String,
    val password: String,
    val theme: String = "light",
    val notificationsEnabled: Boolean = true,
    val language: String = "en"
)

/**
 * Domain model for a Silkworm Batch.
 */
data class Batch(
    val id: String,
    val userId: String,
    val startDate: String,
    val breed: String,
    val status: String = "active",
    val notes: String? = null
)

/**
 * Domain model for a Climate Log entry.
 */
data class ClimateLog(
    val id: String,
    val batchId: String,
    val timestamp: String,
    val temperature: Float,
    val humidity: Int,
    val stage: InstarStage
)

/**
 * Enum matching the 6 silkworm growth stages from the web app.
 * Values match the string literals used in i18n and the logic engine.
 */
enum class InstarStage(val displayValue: String) {
    INSTAR_1("1st Instar"),   // Days 0–3  (Chawki)
    INSTAR_2("2nd Instar"),   // Days 4–6  (Chawki)
    INSTAR_3("3rd Instar"),   // Days 7–10
    INSTAR_4("4th Instar"),   // Days 11–16
    INSTAR_5("5th Instar"),   // Days 17–24
    SPINNING("Spinning");     // Days 25+  (Harvest)

    companion object {
        fun fromString(value: String): InstarStage =
            values().find { it.displayValue == value } ?: SPINNING
    }
}

/**
 * Climate requirements per stage.
 * Mirrors CLIMATE_REQUIREMENTS in constants.ts.
 */
data class ClimateRequirement(
    val minTemp: Float,
    val maxTemp: Float,
    val minHumidity: Int,
    val maxHumidity: Int
)

/**
 * Result of the logic engine analysis.
 * level = "safe" | "caution" | "danger"
 */
data class GrowthAdvice(
    val level: AdviceLevel,
    val messages: List<String>           // Advice string resource keys
)

enum class AdviceLevel { SAFE, CAUTION, DANGER }
