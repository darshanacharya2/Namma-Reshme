package com.nammareshme.pride.domain

import com.nammareshme.pride.domain.model.*
import java.text.SimpleDateFormat
import java.util.*

/**
 * ============================================================
 * LOGIC ENGINE  –  Mirrors constants.ts + utils.ts exactly
 * ============================================================
 *
 * This is the heart of the app. It:
 *  1. Calculates which Instar stage the silkworm is currently in
 *     based on how many days have elapsed since the batch start.
 *  2. Returns the ideal climate requirement for that stage.
 *  3. Analyses a temperature + humidity reading against the
 *     ideal range and produces a GrowthAdvice (safe / caution / danger).
 */
object LogicEngine {

    // ─────────────────────────────────────────────────────────
    // Stage schedule  (mirrors INSTARS_SCHEDULE in constants.ts)
    // ─────────────────────────────────────────────────────────
    private data class StageWindow(
        val stage: InstarStage,
        val startDay: Int,   // inclusive
        val endDay: Int      // exclusive
    )

    private val STAGE_SCHEDULE = listOf(
        StageWindow(InstarStage.INSTAR_1, 0,  4),
        StageWindow(InstarStage.INSTAR_2, 4,  7),
        StageWindow(InstarStage.INSTAR_3, 7,  11),
        StageWindow(InstarStage.INSTAR_4, 11, 17),
        StageWindow(InstarStage.INSTAR_5, 17, 25),
        StageWindow(InstarStage.SPINNING, 25, Int.MAX_VALUE)
    )

    // ─────────────────────────────────────────────────────────
    // Climate requirements per stage (mirrors CLIMATE_REQUIREMENTS)
    // ─────────────────────────────────────────────────────────
    val CLIMATE_REQUIREMENTS: Map<InstarStage, ClimateRequirement> = mapOf(
        InstarStage.INSTAR_1 to ClimateRequirement(27f, 28f, 85, 90),
        InstarStage.INSTAR_2 to ClimateRequirement(27f, 28f, 85, 85),
        InstarStage.INSTAR_3 to ClimateRequirement(26f, 27f, 75, 80),
        InstarStage.INSTAR_4 to ClimateRequirement(24f, 25f, 70, 75),
        InstarStage.INSTAR_5 to ClimateRequirement(23f, 24f, 65, 70),
        InstarStage.SPINNING to ClimateRequirement(25f, 26f, 60, 65)
    )

    // ─────────────────────────────────────────────────────────
    // Advice string keys per stage  (mirrors constants.ts advice map)
    // These strings are looked up in strings.xml / res
    // ─────────────────────────────────────────────────────────
    private data class AdviceKeys(
        val tempHigh: String,
        val tempLow: String,
        val humHigh: String,
        val humLow: String,
        val ideal: String
    )

    private val ADVICE_KEYS: Map<InstarStage, AdviceKeys> = mapOf(
        InstarStage.INSTAR_1 to AdviceKeys("adv_i1_th", "adv_i1_tl", "adv_i1_hh", "adv_i1_hl", "adv_i1_id"),
        InstarStage.INSTAR_2 to AdviceKeys("adv_i2_th", "adv_i2_tl", "adv_i2_hh", "adv_i2_hl", "adv_i2_id"),
        InstarStage.INSTAR_3 to AdviceKeys("adv_i3_th", "adv_i3_tl", "adv_i3_hh", "adv_i3_hl", "adv_i3_id"),
        InstarStage.INSTAR_4 to AdviceKeys("adv_i4_th", "adv_i4_tl", "adv_i4_hh", "adv_i4_hl", "adv_i4_id"),
        InstarStage.INSTAR_5 to AdviceKeys("adv_i5_th", "adv_i5_tl", "adv_i5_hh", "adv_i5_hl", "adv_i5_id"),
        InstarStage.SPINNING to AdviceKeys("adv_spin_th", "adv_spin_tl", "adv_spin_hh", "adv_spin_hl", "adv_spin_id")
    )

    // ─────────────────────────────────────────────────────────
    // Public API
    // ─────────────────────────────────────────────────────────

    /**
     * Calculate which Instar stage the batch is currently in,
     * plus the number of days since the batch start date.
     *
     * Mirrors calculateGrowthStage() in utils.ts.
     *
     * @param startDateIso  ISO-8601 date string (e.g. "2025-05-01T00:00:00.000Z")
     * @return Pair<InstarStage, Int>  →  (currentStage, dayNumber)
     */
    fun calculateGrowthStage(startDateIso: String): Pair<InstarStage, Int> {
        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault())
            sdf.timeZone = TimeZone.getTimeZone("UTC")
            val startDate = sdf.parse(startDateIso.take(19)) ?: Date()
            val now = Date()
            val diffMs = now.time - startDate.time
            val diffDays = (diffMs / (1000 * 60 * 60 * 24)).toInt()
            val dayNumber = diffDays + 1  // 1-indexed like the web app

            val schedule = STAGE_SCHEDULE.find { diffDays >= it.startDay && diffDays < it.endDay }
            val stage = schedule?.stage ?: InstarStage.SPINNING

            Pair(stage, dayNumber)
        } catch (e: Exception) {
            Pair(InstarStage.INSTAR_1, 1)
        }
    }

    /**
     * Get climate requirements for a given stage.
     */
    fun getRequirements(stage: InstarStage): ClimateRequirement =
        CLIMATE_REQUIREMENTS[stage] ?: CLIMATE_REQUIREMENTS[InstarStage.INSTAR_1]!!

    /**
     * Analyse temperature + humidity against the ideal range for the
     * given stage and return actionable advice.
     *
     * Mirrors getAdvice() in utils.ts with the same if-else logic.
     *
     * Severity escalation rules (matching web app):
     *   - temp > maxTemp + 2  OR  temp < minTemp - 2  → DANGER
     *   - any deviation                                → CAUTION
     *   - all within range                             → SAFE
     *
     * @param temp       Temperature in °C
     * @param humidity   Relative humidity in %
     * @param stage      Current Instar stage
     * @return GrowthAdvice with level and list of advice string keys
     */
    fun getAdvice(temp: Float, humidity: Int, stage: InstarStage): GrowthAdvice {
        val req = CLIMATE_REQUIREMENTS[stage]!!
        val keys = ADVICE_KEYS[stage]!!
        val messages = mutableListOf<String>()
        var severity = AdviceLevel.SAFE

        // ── Temperature analysis ──────────────────────────────
        when {
            temp > req.maxTemp -> {
                messages.add(keys.tempHigh)
                severity = if (temp > req.maxTemp + 2) AdviceLevel.DANGER else AdviceLevel.CAUTION
            }
            temp < req.minTemp -> {
                messages.add(keys.tempLow)
                severity = if (temp < req.minTemp - 2) AdviceLevel.DANGER else AdviceLevel.CAUTION
            }
        }

        // ── Humidity analysis ─────────────────────────────────
        when {
            humidity > req.maxHumidity -> {
                messages.add(keys.humHigh)
                if (severity != AdviceLevel.DANGER) severity = AdviceLevel.CAUTION
            }
            humidity < req.minHumidity -> {
                messages.add(keys.humLow)
                if (severity != AdviceLevel.DANGER) severity = AdviceLevel.CAUTION
            }
        }

        // ── All clear ─────────────────────────────────────────
        if (messages.isEmpty()) {
            messages.add(keys.ideal)
        }

        return GrowthAdvice(level = severity, messages = messages)
    }

    /**
     * Input validation — mirrors LogForm constraints in web app.
     * Temperature: 10–45 °C | Humidity: 30–100 %
     */
    fun isTemperatureValid(temp: Float): Boolean = temp in 10f..45f
    fun isHumidityValid(humidity: Int): Boolean = humidity in 30..100

    /**
     * Returns a human-readable label for each stage (English).
     * Fragments should prefer strings.xml for localisation.
     */
    fun getStageLabelEn(stage: InstarStage): String = when (stage) {
        InstarStage.INSTAR_1 -> "1st Instar (Chawki)"
        InstarStage.INSTAR_2 -> "2nd Instar (Chawki)"
        InstarStage.INSTAR_3 -> "3rd Instar"
        InstarStage.INSTAR_4 -> "4th Instar"
        InstarStage.INSTAR_5 -> "5th Instar"
        InstarStage.SPINNING -> "Spinning (Harvest)"
    }

    /**
     * Dial color classification for the ClimateDial widget.
     * Returns "safe", "caution", or "danger".
     */
    fun getDialStatus(value: Float, min: Float, max: Float): String {
        return when {
            value < min || value > max          -> "danger"
            value <= min + 1 || value >= max - 1 -> "caution"
            else                                 -> "safe"
        }
    }
}
