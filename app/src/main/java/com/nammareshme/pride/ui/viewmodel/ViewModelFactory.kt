package com.nammareshme.pride.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import com.nammareshme.pride.data.local.ReshmeDatabase
import com.nammareshme.pride.data.repository.BatchRepository
import com.nammareshme.pride.data.repository.ClimateLogRepository
import com.nammareshme.pride.data.repository.UserRepository
import com.nammareshme.pride.data.service.GeminiService
import android.content.Context

/**
 * ViewModelFactory — manually wires repositories into ViewModels.
 *
 * This replaces Hilt/Dagger DI for simplicity in a college project.
 * To use:
 *
 *   val factory = ViewModelFactory(requireContext())
 *   val vm: DashboardViewModel = ViewModelProvider(this, factory)[DashboardViewModel::class.java]
 */
class ViewModelFactory(context: Context) : ViewModelProvider.Factory {

    private val db = ReshmeDatabase.getInstance(context)
    private val userRepo = UserRepository(db.userDao())
    private val batchRepo = BatchRepository(db.batchDao())
    private val logRepo = ClimateLogRepository(db.climateLogDao())
    private val geminiService = GeminiService()

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        return when {
            modelClass.isAssignableFrom(AuthViewModel::class.java) ->
                AuthViewModel(userRepo) as T

            modelClass.isAssignableFrom(BatchViewModel::class.java) ->
                BatchViewModel(batchRepo) as T

            modelClass.isAssignableFrom(DashboardViewModel::class.java) ->
                DashboardViewModel(logRepo, geminiService) as T

            modelClass.isAssignableFrom(ProfileViewModel::class.java) ->
                ProfileViewModel(userRepo) as T

            else -> throw IllegalArgumentException("Unknown ViewModel: ${modelClass.name}")
        }
    }
}
