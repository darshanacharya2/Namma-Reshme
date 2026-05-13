package com.nammareshme.pride.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nammareshme.pride.data.repository.ClimateLogRepository
import com.nammareshme.pride.data.service.GeminiService
import com.nammareshme.pride.domain.LogicEngine
import com.nammareshme.pride.domain.model.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

/**
 * DashboardViewModel — the brain behind the main monitoring screen.
 *
 * Mirrors the dashboard-related state in App.tsx:
 *  - logs           → climate log history for the selected batch
 *  - currentAdvice  → GrowthAdvice from LogicEngine (safe/caution/danger)
 *  - currentStage   → calculated InstarStage from batch start date
 *  - stageReqs      → ClimateRequirement for ClimateDial bounds
 *  - aiInsights     → Gemini AI smart text
 *  - loadingAI      → shimmer state for AI panel
 *
 * Key methods:
 *  - loadForBatch(batch)   → start collecting logs & advice
 *  - submitLog(temp, hum)  → mirrors handleLogSubmit in App.tsx
 */
class DashboardViewModel(
    private val logRepository: ClimateLogRepository,
    private val geminiService: GeminiService
) : ViewModel() {

    // ─────────────────────────────────────────────────────────
    // State Flows
    // ─────────────────────────────────────────────────────────

    private val _logs = MutableStateFlow<List<ClimateLog>>(emptyList())
    val logs: StateFlow<List<ClimateLog>> = _logs.asStateFlow()

    private val _currentAdvice = MutableStateFlow<GrowthAdvice?>(null)
    val currentAdvice: StateFlow<GrowthAdvice?> = _currentAdvice.asStateFlow()

    private val _currentStage = MutableStateFlow(InstarStage.INSTAR_1)
    val currentStage: StateFlow<InstarStage> = _currentStage.asStateFlow()

    private val _dayNumber = MutableStateFlow(1)
    val dayNumber: StateFlow<Int> = _dayNumber.asStateFlow()

    private val _stageRequirements = MutableStateFlow(
        LogicEngine.getRequirements(InstarStage.INSTAR_1)
    )
    val stageRequirements: StateFlow<ClimateRequirement> = _stageRequirements.asStateFlow()

    private val _aiInsights = MutableStateFlow<String?>(null)
    val aiInsights: StateFlow<String?> = _aiInsights.asStateFlow()

    private val _loadingAI = MutableStateFlow(false)
    val loadingAI: StateFlow<Boolean> = _loadingAI.asStateFlow()

    private val _logSubmitEvent = MutableSharedFlow<LogSubmitResult>()
    val logSubmitEvent: SharedFlow<LogSubmitResult> = _logSubmitEvent.asSharedFlow()

    sealed class LogSubmitResult {
        data class Success(val advice: GrowthAdvice) : LogSubmitResult()
        data class ValidationError(val field: String, val message: String) : LogSubmitResult()
    }

    // Holds the currently loaded batch (needed for Gemini context)
    private var currentBatch: com.nammareshme.pride.domain.model.Batch? = null
    private var currentLanguage: String = "en"

    // ─────────────────────────────────────────────────────────
    // Load data for selected batch
    // ─────────────────────────────────────────────────────────

    /**
     * Called whenever the selected batch changes.
     * Mirrors the useEffect([selectedBatch]) in App.tsx.
     */
    fun loadForBatch(
        batch: com.nammareshme.pride.domain.model.Batch,
        language: String = "en"
    ) {
        currentBatch = batch
        currentLanguage = language

        // Calculate growth stage from start date
        val (stage, day) = LogicEngine.calculateGrowthStage(batch.startDate)
        _currentStage.value = stage
        _dayNumber.value = day
        _stageRequirements.value = LogicEngine.getRequirements(stage)

        // Collect logs reactively
        viewModelScope.launch {
            logRepository.getLogsForBatch(batch.id).collect { logs ->
                _logs.value = logs
                if (logs.isNotEmpty()) {
                    val last = logs.last()
                    // Recalculate stage from fresh batch date
                    val (freshStage, _) = LogicEngine.calculateGrowthStage(batch.startDate)
                    _currentAdvice.value = LogicEngine.getAdvice(
                        temp = last.temperature,
                        humidity = last.humidity,
                        stage = freshStage
                    )
                } else {
                    _currentAdvice.value = null
                    _aiInsights.value = null
                }
            }
        }
    }

    // ─────────────────────────────────────────────────────────
    // Submit a climate log  (mirrors handleLogSubmit in App.tsx)
    // ─────────────────────────────────────────────────────────

    /**
     * Validates temperature (10–45 °C) and humidity (30–100 %).
     * If valid: persists the log, recalculates advice, triggers Gemini.
     * If invalid: emits a ValidationError event to the Fragment.
     */
    fun submitLog(temp: Float, humidity: Int, language: String = "en") {
        // ── Validation ──────────────────────────────────────
        if (!LogicEngine.isTemperatureValid(temp)) {
            viewModelScope.launch {
                _logSubmitEvent.emit(
                    LogSubmitResult.ValidationError(
                        "temperature",
                        if (temp < 10f) "temp_low" else "temp_high"
                    )
                )
            }
            return
        }
        if (!LogicEngine.isHumidityValid(humidity)) {
            viewModelScope.launch {
                _logSubmitEvent.emit(
                    LogSubmitResult.ValidationError(
                        "humidity",
                        if (humidity < 30) "hum_low" else "hum_high"
                    )
                )
            }
            return
        }

        val batch = currentBatch ?: return

        viewModelScope.launch {
            // ── Calculate current stage ──────────────────────
            val (stage, _) = LogicEngine.calculateGrowthStage(batch.startDate)

            // ── Persist log ──────────────────────────────────
            val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.getDefault())
            sdf.timeZone = TimeZone.getTimeZone("UTC")
            logRepository.saveLog(
                id = UUID.randomUUID().toString(),
                batchId = batch.id,
                timestamp = sdf.format(Date()),
                temperature = temp,
                humidity = humidity,
                stage = stage
            )

            // ── Compute advice & emit ────────────────────────
            val advice = LogicEngine.getAdvice(temp, humidity, stage)
            _currentAdvice.value = advice
            _logSubmitEvent.emit(LogSubmitResult.Success(advice))

            // ── Trigger Gemini insights ──────────────────────
            fetchAIInsights(batch, language)
        }
    }

    // ─────────────────────────────────────────────────────────
    // Gemini AI Insights  (mirrors fetchAIInsights in App.tsx)
    // ─────────────────────────────────────────────────────────

    private fun fetchAIInsights(
        batch: com.nammareshme.pride.domain.model.Batch,
        language: String
    ) {
        viewModelScope.launch {
            _loadingAI.value = true
            val recentLogs = logRepository.getRecentLogs(batch.id, limit = 5)
            val insights = geminiService.getSmartInsights(batch, recentLogs, language)
            _aiInsights.value = insights
            _loadingAI.value = false
        }
    }

    /** Manual refresh of AI insights (e.g. user taps "Refresh Insights"). */
    fun refreshAIInsights(language: String = "en") {
        val batch = currentBatch ?: return
        fetchAIInsights(batch, language)
    }
}
