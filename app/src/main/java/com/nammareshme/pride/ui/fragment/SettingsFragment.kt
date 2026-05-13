package com.nammareshme.pride.ui.fragment

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.nammareshme.pride.MainActivity
import com.nammareshme.pride.R
import com.nammareshme.pride.databinding.FragmentSettingsBinding
import com.nammareshme.pride.ui.viewmodel.ProfileViewModel
import com.nammareshme.pride.worker.ClimateReminderWorker
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * SettingsFragment — mirrors the Settings panel in App.tsx.
 *
 * Controls:
 *  ┌─────────────────────────────────────────────────────────┐
 *  │  Language Toggle   (English ↔ ಕನ್ನಡ)                    │
 *  │  Theme Toggle      (Light Mode / Dark Mode)              │
 *  │  Reminders Toggle  (Enable / Disable WorkManager)        │
 *  │  App version info                                        │
 *  └─────────────────────────────────────────────────────────┘
 *
 * All state changes persist via ProfileViewModel → UserRepository → Room DB.
 * Theme changes call MainActivity.applyTheme() immediately.
 */
class SettingsFragment : Fragment() {

    private var _binding: FragmentSettingsBinding? = null
    private val binding get() = _binding!!
    private lateinit var profileViewModel: ProfileViewModel

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSettingsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        profileViewModel = (requireActivity() as MainActivity).profileViewModel

        observeUser()
        setupControls()

        binding.tvAppVersion.text = getString(R.string.app_version, "1.2.0")
    }

    private fun observeUser() {
        viewLifecycleOwner.lifecycleScope.launch {
            profileViewModel.user.collectLatest { user ->
                user ?: return@collectLatest
                // Reflect current state in UI
                binding.switchReminders.isChecked = user.notificationsEnabled

                // Theme selection
                if (user.theme == "dark") {
                    binding.btnDarkMode.isSelected  = true
                    binding.btnLightMode.isSelected = false
                } else {
                    binding.btnLightMode.isSelected = true
                    binding.btnDarkMode.isSelected  = false
                }

                // Language button label
                binding.btnLanguage.text = if (user.language == "en")
                    "ಕನ್ನಡ (Switch to Kannada)"
                else
                    "English (Switch to English)"
            }
        }
    }

    private fun setupControls() {
        // ── Language toggle ───────────────────────────────────
        binding.btnLanguage.setOnClickListener {
            profileViewModel.toggleLanguage()
            val prefs = requireContext()
                .getSharedPreferences("reshme_prefs", Context.MODE_PRIVATE)
            val current = prefs.getString("language", "en") ?: "en"
            val newLang = if (current == "en") "kn" else "en"
            prefs.edit().putString("language", newLang).apply()
            
            androidx.appcompat.app.AppCompatDelegate.setApplicationLocales(
                androidx.core.os.LocaleListCompat.forLanguageTags(newLang)
            )
        }

        // ── Theme toggle ──────────────────────────────────────
        binding.btnLightMode.setOnClickListener {
            profileViewModel.user.value?.let { user ->
                if (user.theme != "light") {
                    profileViewModel.toggleTheme()
                    (requireActivity() as MainActivity).applyTheme("light")
                }
            }
        }
        binding.btnDarkMode.setOnClickListener {
            profileViewModel.user.value?.let { user ->
                if (user.theme != "dark") {
                    profileViewModel.toggleTheme()
                    (requireActivity() as MainActivity).applyTheme("dark")
                }
            }
        }

        // ── Reminders toggle ──────────────────────────────────
        binding.switchReminders.setOnCheckedChangeListener { _, isChecked ->
            profileViewModel.toggleNotifications()
            val activity = requireActivity() as MainActivity
            val activeBatch = activity.batchViewModel.selectedBatch.value
            val user = profileViewModel.user.value
            if (isChecked && activeBatch != null && user != null) {
                ClimateReminderWorker.schedule(requireContext(), activeBatch.id, user.name)
            } else {
                ClimateReminderWorker.cancel(requireContext())
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
