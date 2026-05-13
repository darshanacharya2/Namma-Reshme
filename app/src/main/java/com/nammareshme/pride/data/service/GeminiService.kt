package com.nammareshme.pride.data.service

import com.google.ai.client.generativeai.GenerativeModel
import com.nammareshme.pride.BuildConfig
import com.nammareshme.pride.domain.model.Batch
import com.nammareshme.pride.domain.model.ClimateLog
import java.text.SimpleDateFormat
import java.util.*

/**
 * GeminiService — wraps the Google Generative AI SDK.
 *
 * Mirrors getAISmartInsights() from geminiService.ts exactly:
 *  - Uses the last 5 logs as rolling context
 *  - Responds in English or Kannada based on app language
 *  - Returns 3-4 actionable insights specific to Karnataka sericulture
 *
 * API key is injected via BuildConfig (set in local.properties).
 *
 * Usage:
 *   val service = GeminiService()
 *   val insights = service.getSmartInsights(batch, logs, language)
 */
class GeminiService {

    private val model by lazy {
        GenerativeModel(
            modelName = "gemini-1.5-flash",         // Use flash for speed & cost
            apiKey = BuildConfig.GEMINI_API_KEY
        )
    }

    /**
     * Generates AI smart insights for the current batch state.
     *
     * @param batch    The active silkworm batch
     * @param logs     All climate logs (we take the last 5 internally)
     * @param language "en" for English, "kn" for Kannada
     * @return AI-generated insight string, or null on failure
     */
    suspend fun getSmartInsights(
        batch: Batch,
        logs: List<ClimateLog>,
        language: String = "en"
    ): String? {
        if (logs.isEmpty()) return null

        return try {
            val lastLog = logs.last()
            val recentLogs = logs.takeLast(5)

            val sdf = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
            val recentLogsStr = recentLogs.joinToString("\n") { log ->
                val time = try {
                    val parser = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault())
                    sdf.format(parser.parse(log.timestamp.take(19)) ?: Date())
                } catch (e: Exception) { log.timestamp }
                "Time: $time, Temp: ${log.temperature}°C, Hum: ${log.humidity}%"
            }

            val langPrompt = if (language == "kn")
                "Respond ONLY in KANNADA language."
            else
                "Respond in English."

            val prompt = """
                You are a Sericulture Expert Advisor for Karnataka silk farmers.
                $langPrompt
                Analyze the current state of a silkworm batch:
                
                Batch Breed: ${batch.breed}
                Current Stage: ${lastLog.stage.displayValue}
                Current Reading: Temp ${lastLog.temperature}°C, Humidity ${lastLog.humidity}%
                
                Recent History:
                $recentLogsStr
                
                Provide 3-4 specific, actionable "Smart Insights" for the farmer.
                Focus on:
                1. Immediate environmental adjustments in the rearing house.
                2. Disease prevention tips based on humidity levels.
                3. Mulberry leaf management advice.
                4. Karnataka-specific traditional techniques (like using wet gunny bags or lime powder).
                
                Keep the tone encouraging and professional.
            """.trimIndent()

            val response = model.generateContent(prompt)
            response.text
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}
