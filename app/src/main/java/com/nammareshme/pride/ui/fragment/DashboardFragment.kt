package com.nammareshme.pride.ui.fragment

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.nammareshme.pride.MainActivity
import com.nammareshme.pride.R
import com.nammareshme.pride.databinding.FragmentDashboardBinding
import com.nammareshme.pride.domain.LogicEngine
import com.nammareshme.pride.domain.model.AdviceLevel
import com.nammareshme.pride.domain.model.GrowthAdvice
import com.nammareshme.pride.domain.model.InstarStage
import com.nammareshme.pride.ui.viewmodel.BatchViewModel
import com.nammareshme.pride.ui.viewmodel.DashboardViewModel
import com.nammareshme.pride.ui.viewmodel.ViewModelFactory
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * DashboardFragment — the main monitoring screen.
 *
 * Mirrors the 'dashboard' view in App.tsx, including:
 *  ┌─────────────────────────────────────────────────────────┐
 *  │  Stage Intelligence Panel (StageIntelligence.tsx)       │
 *  │  Climate Dials: Temp + Humidity (ClimateDial.tsx)       │
 *  │  Advice Panel (AdvicePanel.tsx)                         │
 *  │  AI Smart Insights (Gemini)                             │
 *  │  Climate Logger (LogForm.tsx) — sliders + number input  │
 *  │  Growth Timeline progress bar                           │
 *  └─────────────────────────────────────────────────────────┘
 */
class DashboardFragment : Fragment() {

    private var _binding: FragmentDashboardBinding? = null
    private val binding get() = _binding!!

    private lateinit var dashboardViewModel: DashboardViewModel
    private lateinit var batchViewModel: BatchViewModel

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDashboardBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val factory = ViewModelFactory(requireContext())
        dashboardViewModel = ViewModelProvider(this, factory)[DashboardViewModel::class.java]
        batchViewModel = (requireActivity() as MainActivity).batchViewModel

        val selectedBatch = batchViewModel.selectedBatch.value
        if (selectedBatch == null) {
            findNavController().navigateUp()
            return
        }

        // Load data for this batch
        val language = (requireActivity() as MainActivity)
            .getSharedPreferences("reshme_prefs", android.content.Context.MODE_PRIVATE)
            .getString("language", "en") ?: "en"
        dashboardViewModel.loadForBatch(selectedBatch, language)

        setupUI(selectedBatch.breed)
        setupLogForm()
        setupHistoryButton()
        observeState()
    }

    // ─────────────────────────────────────────────────────────
    // Static UI setup
    // ─────────────────────────────────────────────────────────
    private fun setupUI(breedName: String) {
        binding.tvBreedName.text = breedName
    }

    private fun setupHistoryButton() {
        binding.btnHistory.setOnClickListener {
            findNavController().navigate(R.id.action_dashboardFragment_to_historyFragment)
        }
    }

    // ─────────────────────────────────────────────────────────
    // Log Form (Climate Logger)
    // Mirrors LogForm.tsx sliders restricted to 10–45°C and 30–100%
    // ─────────────────────────────────────────────────────────
    private fun setupLogForm() {
        // Sync slider → number input (Temperature)
        binding.sliderTemp.addOnChangeListener { _, value, _ ->
            binding.etTemp.setText(value.toInt().toString())
            updateTempWarning(value)
        }
        binding.etTemp.setOnFocusChangeListener { _, hasFocus ->
            if (!hasFocus) {
                val v = binding.etTemp.text.toString().toFloatOrNull() ?: 25f
                binding.sliderTemp.value = v.coerceIn(10f, 45f)
            }
        }

        // Sync slider → number input (Humidity)
        binding.sliderHumidity.addOnChangeListener { _, value, _ ->
            binding.etHumidity.setText(value.toInt().toString())
            updateHumidityWarning(value.toInt())
        }
        binding.etHumidity.setOnFocusChangeListener { _, hasFocus ->
            if (!hasFocus) {
                val v = binding.etHumidity.text.toString().toIntOrNull() ?: 75
                binding.sliderHumidity.value = v.toFloat().coerceIn(30f, 100f)
            }
        }

        // Submit button
        binding.btnSubmitLog.setOnClickListener {
            val temp     = binding.sliderTemp.value
            val humidity = binding.sliderHumidity.value.toInt()
            dashboardViewModel.submitLog(temp, humidity, language = "en")
        }
    }

    private fun updateTempWarning(temp: Float) {
        val stage = dashboardViewModel.currentStage.value
        val req   = LogicEngine.getRequirements(stage)
        binding.tvTempWarning.visibility = if (temp < 10f || temp > 45f) View.VISIBLE else View.GONE
        binding.tvTempWarning.text = when {
            temp < 10f -> getString(R.string.temp_low)
            temp > 45f -> getString(R.string.temp_high)
            else       -> ""
        }
        // Color the slider
        updateDialGauge(
            binding.viewTempGauge,
            temp, req.minTemp, req.maxTemp,
            displayMin = 10f, displayMax = 45f
        )
    }

    private fun updateHumidityWarning(humidity: Int) {
        val stage = dashboardViewModel.currentStage.value
        val req   = LogicEngine.getRequirements(stage)
        binding.tvHumWarning.visibility = if (humidity < 30 || humidity > 100) View.VISIBLE else View.GONE
        binding.tvHumWarning.text = when {
            humidity < 30  -> getString(R.string.hum_low)
            humidity > 100 -> getString(R.string.hum_high)
            else           -> ""
        }
        updateDialGauge(
            binding.viewHumGauge,
            humidity.toFloat(), req.minHumidity.toFloat(), req.maxHumidity.toFloat(),
            displayMin = 30f, displayMax = 100f
        )
    }

    // ─────────────────────────────────────────────────────────
    // Climate Dial Gauge (ClimateDial.tsx equivalent)
    // Sets gauge bar color: green=safe, orange=caution, red=danger
    // ─────────────────────────────────────────────────────────
    private fun updateDialGauge(
        gaugeView: View,
        value: Float, min: Float, max: Float,
        displayMin: Float, displayMax: Float
    ) {
        val status = LogicEngine.getDialStatus(value, min, max)
        val color = when (status) {
            "danger"  -> R.color.dial_danger
            "caution" -> R.color.dial_caution
            else      -> R.color.dial_safe
        }
        gaugeView.backgroundTintList = ContextCompat.getColorStateList(requireContext(), color)

        // Set width as percentage
        val pct = ((value - displayMin) / (displayMax - displayMin)).coerceIn(0f, 1f)
        val parent = gaugeView.parent as? View
        parent?.post {
            val params = gaugeView.layoutParams
            params.width = (pct * (parent.width)).toInt().coerceAtLeast(8)
            gaugeView.layoutParams = params
        }
    }

    // ─────────────────────────────────────────────────────────
    // State observers
    // ─────────────────────────────────────────────────────────
    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            // Stage + Requirements
            launch {
                dashboardViewModel.currentStage.collectLatest { stage ->
                    binding.tvCurrentStage.text = LogicEngine.getStageLabelEn(stage)
                    val req = LogicEngine.getRequirements(stage)
                    binding.tvTargetTemp.text  = "${req.minTemp}°–${req.maxTemp}°C"
                    binding.tvTargetHum.text   = "${req.minHumidity}%–${req.maxHumidity}%"
                    updateGrowthTimeline(stage)
                }
            }
            // Day number
            launch {
                dashboardViewModel.dayNumber.collectLatest { day ->
                    binding.tvDayNumber.text = getString(R.string.day_label, day)
                }
            }
            // Last log values → drive dial display
            launch {
                dashboardViewModel.logs.collectLatest { logs ->
                    if (logs.isNotEmpty()) {
                        val last = logs.last()
                        binding.tvTempValue.text  = "${last.temperature}°C"
                        binding.tvHumValue.text   = "${last.humidity}%"
                        val stage = dashboardViewModel.currentStage.value
                        val req   = LogicEngine.getRequirements(stage)
                        updateDialGauge(binding.viewTempGauge,
                            last.temperature, req.minTemp, req.maxTemp, 10f, 45f)
                        updateDialGauge(binding.viewHumGauge,
                            last.humidity.toFloat(), req.minHumidity.toFloat(), req.maxHumidity.toFloat(), 30f, 100f)
                    }
                }
            }
            // Advice Panel (AdvicePanel.tsx equivalent)
            launch {
                dashboardViewModel.currentAdvice.collectLatest { advice ->
                    if (advice != null) {
                        binding.advicePanel.visibility = View.VISIBLE
                        renderAdvicePanel(advice)
                    } else {
                        binding.advicePanel.visibility = View.GONE
                    }
                }
            }
            // AI Insights
            launch {
                dashboardViewModel.loadingAI.collectLatest { loading ->
                    binding.aiInsightsPanel.visibility = View.VISIBLE
                    binding.shimmerAI.visibility = if (loading) View.VISIBLE else View.GONE
                    binding.tvAiInsights.visibility  = if (loading) View.GONE else View.VISIBLE
                }
            }
            launch {
                dashboardViewModel.aiInsights.collectLatest { text ->
                    if (text != null) {
                        binding.tvAiInsights.text = text
                        binding.aiInsightsPanel.visibility = View.VISIBLE
                    } else {
                        binding.aiInsightsPanel.visibility = View.GONE
                    }
                }
            }
            // Log submit events
            launch {
                dashboardViewModel.logSubmitEvent.collectLatest { result ->
                    when (result) {
                        is DashboardViewModel.LogSubmitResult.Success -> {
                            Toast.makeText(requireContext(),
                                getString(R.string.log_saved), Toast.LENGTH_SHORT).show()
                        }
                        is DashboardViewModel.LogSubmitResult.ValidationError -> {
                            val msg = when (result.message) {
                                "temp_low"  -> getString(R.string.temp_low)
                                "temp_high" -> getString(R.string.temp_high)
                                "hum_low"   -> getString(R.string.hum_low)
                                "hum_high"  -> getString(R.string.hum_high)
                                else        -> result.message
                            }
                            Toast.makeText(requireContext(), msg, Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        }
    }

    // ─────────────────────────────────────────────────────────
    // Advice Panel rendering (mirrors AdvicePanel.tsx)
    // ─────────────────────────────────────────────────────────
    private fun renderAdvicePanel(advice: GrowthAdvice) {
        val (bgColor, iconRes, title) = when (advice.level) {
            AdviceLevel.DANGER  -> Triple(R.color.advice_danger_bg,  R.drawable.ic_alert,   getString(R.string.action_required))
            AdviceLevel.CAUTION -> Triple(R.color.advice_caution_bg, R.drawable.ic_caution, getString(R.string.action_required))
            AdviceLevel.SAFE    -> Triple(R.color.advice_safe_bg,    R.drawable.ic_check,   getString(R.string.system_optimized))
        }
        binding.advicePanel.setCardBackgroundColor(
            ContextCompat.getColor(requireContext(), bgColor)
        )
        binding.ivAdviceIcon.setImageResource(iconRes)
        binding.tvAdviceTitle.text = title

        // Map advice key → string resource
        val messages = advice.messages.joinToString("\n\n") { key ->
            val resId = resources.getIdentifier(key, "string", requireContext().packageName)
            if (resId != 0) getString(resId) else key
        }
        binding.tvAdviceMessages.text = messages
    }

    // ─────────────────────────────────────────────────────────
    // Growth Timeline progress bar (mirrors Growth Timeline in App.tsx)
    // ─────────────────────────────────────────────────────────
    private fun updateGrowthTimeline(stage: InstarStage) {
        val stageIndex = InstarStage.values().indexOf(stage) + 1  // 1–6
        val total = InstarStage.values().size
        binding.progressTimeline.max      = total
        binding.progressTimeline.progress = stageIndex
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
