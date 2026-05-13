package com.nammareshme.pride

import android.content.Context
import android.content.SharedPreferences
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavController
import androidx.navigation.fragment.NavHostFragment
import androidx.navigation.ui.setupWithNavController
import com.nammareshme.pride.databinding.ActivityMainBinding
import com.nammareshme.pride.ui.viewmodel.BatchViewModel
import com.nammareshme.pride.ui.viewmodel.ProfileViewModel
import com.nammareshme.pride.ui.viewmodel.ViewModelFactory
import com.nammareshme.pride.worker.ClimateReminderWorker
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * MainActivity — single Activity host for all Fragments.
 *
 * Responsibilities:
 *  - Sets up Navigation Component (NavController + BottomNavigationView)
 *  - Applies saved theme (light/dark) on launch
 *  - Manages session: reads logged-in user from SharedPreferences
 *  - Schedules / cancels WorkManager reminder when notification setting changes
 *  - Hides bottom nav on Auth screen
 *
 * Screen flow (Navigation Graph):
 *   AuthFragment
 *     └─► HomeFragment (Batch list)
 *           └─► DashboardFragment (Monitoring + LogForm)
 *                 └─► HistoryFragment (Climate log history)
 *   ProfileFragment
 *   SettingsFragment
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var navController: NavController
    private lateinit var prefs: SharedPreferences

    // Shared ViewModels accessed across fragments
    lateinit var batchViewModel: BatchViewModel
    lateinit var profileViewModel: ProfileViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        // Apply saved theme BEFORE setContentView to avoid flash
        prefs = getSharedPreferences("reshme_prefs", Context.MODE_PRIVATE)
        val savedTheme = prefs.getString("theme", "light")
        applyTheme(savedTheme ?: "light")

        val savedLang = prefs.getString("language", "en")
        androidx.appcompat.app.AppCompatDelegate.setApplicationLocales(
            androidx.core.os.LocaleListCompat.forLanguageTags(savedLang)
        )

        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // ── Navigation setup ────────────────────────────────
        val navHost = supportFragmentManager
            .findFragmentById(R.id.nav_host_fragment) as NavHostFragment
        navController = navHost.navController
        binding.bottomNavigation.setupWithNavController(navController)

        // ── ViewModels (shared across fragments) ────────────
        val factory = ViewModelFactory(this)
        batchViewModel = ViewModelProvider(this, factory)[BatchViewModel::class.java]
        profileViewModel = ViewModelProvider(this, factory)[ProfileViewModel::class.java]

        // ── Hide bottom nav on Auth screen ──────────────────
        navController.addOnDestinationChangedListener { _, destination, _ ->
            binding.bottomNavigation.visibility = when (destination.id) {
                R.id.authFragment -> View.GONE
                else              -> View.VISIBLE
            }
        }

        // ── Restore session ─────────────────────────────────
        val savedUserId = prefs.getString("logged_in_user_id", null)
        if (savedUserId != null) {
            // Load batches and profile immediately
            batchViewModel.loadBatches(savedUserId)
            profileViewModel.loadUser(savedUserId)
            observeNotificationSetting(savedUserId)
        }
    }

    // ─────────────────────────────────────────────────────────
    // Session helpers (called by AuthFragment on login/logout)
    // ─────────────────────────────────────────────────────────

    fun onUserLoggedIn(userId: String, theme: String) {
        prefs.edit()
            .putString("logged_in_user_id", userId)
            .putString("theme", theme)
            .apply()
        applyTheme(theme)
        batchViewModel.loadBatches(userId)
        profileViewModel.loadUser(userId)
        observeNotificationSetting(userId)
    }

    fun onUserLoggedOut() {
        prefs.edit()
            .remove("logged_in_user_id")
            .apply()
        ClimateReminderWorker.cancel(this)
        batchViewModel.selectBatch(null) // Safely clear selection
        navController.navigate(R.id.authFragment)
    }

    fun getSavedUserId(): String? = prefs.getString("logged_in_user_id", null)

    // ─────────────────────────────────────────────────────────
    // Theme
    // ─────────────────────────────────────────────────────────

    fun applyTheme(theme: String) {
        if (theme == "dark") {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
        } else {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
        }
        prefs.edit().putString("theme", theme).apply()
    }

    // ─────────────────────────────────────────────────────────
    // Reminder WorkManager scheduling
    // ─────────────────────────────────────────────────────────

    private fun observeNotificationSetting(userId: String) {
        lifecycleScope.launch {
            profileViewModel.user.collectLatest { user ->
                user ?: return@collectLatest
                val activeBatch = batchViewModel.selectedBatch.value
                if (user.notificationsEnabled && activeBatch != null) {
                    ClimateReminderWorker.schedule(
                        context = this@MainActivity,
                        batchId = activeBatch.id,
                        userName = user.name
                    )
                } else {
                    ClimateReminderWorker.cancel(this@MainActivity)
                }
            }
        }
    }
}
