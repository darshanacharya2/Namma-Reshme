package com.nammareshme.pride.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nammareshme.pride.data.repository.UserRepository
import com.nammareshme.pride.domain.model.User
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

/**
 * ProfileViewModel — manages the Farmer Profile + Settings screen.
 *
 * Mirrors ProfileView.tsx + the Settings panel in App.tsx:
 *  - observes live user data
 *  - handles profile edits (name, phone, email)
 *  - handles theme toggle (light/dark)
 *  - handles language toggle (en/kn)
 *  - handles notification toggle
 */
class ProfileViewModel(
    private val userRepository: UserRepository
) : ViewModel() {

    private val _user = MutableStateFlow<User?>(null)
    val user: StateFlow<User?> = _user.asStateFlow()

    private val _saveState = MutableStateFlow<SaveState>(SaveState.Idle)
    val saveState: StateFlow<SaveState> = _saveState.asStateFlow()

    sealed class SaveState {
        object Idle : SaveState()
        object Saving : SaveState()
        object Success : SaveState()
        data class Error(val message: String) : SaveState()
    }

    // ─────────────────────────────────────────────────────────
    // Load & observe
    // ─────────────────────────────────────────────────────────

    fun loadUser(userId: String) {
        viewModelScope.launch {
            userRepository.observeUser(userId).collect { user ->
                _user.value = user
            }
        }
    }

    // ─────────────────────────────────────────────────────────
    // Profile edit  (mirrors handleUpdateUser in App.tsx)
    // ─────────────────────────────────────────────────────────

    fun updateProfile(name: String, phoneNumber: String, email: String) {
        val current = _user.value ?: return
        viewModelScope.launch {
            _saveState.value = SaveState.Saving
            val updated = current.copy(
                name = name.trim(),
                phoneNumber = phoneNumber.trim(),
                email = email.trim()
            )
            userRepository.updateUser(updated)
            _user.value = updated
            _saveState.value = SaveState.Success
        }
    }

    // ─────────────────────────────────────────────────────────
    // Settings toggles
    // ─────────────────────────────────────────────────────────

    /** Mirrors toggleTheme() in App.tsx */
    fun toggleTheme() {
        val current = _user.value ?: return
        viewModelScope.launch {
            val newTheme = if (current.theme == "light") "dark" else "light"
            val updated = current.copy(theme = newTheme)
            userRepository.updateUser(updated)
            _user.value = updated
        }
    }

    /** Mirrors toggleLang() in i18n.tsx */
    fun toggleLanguage() {
        val current = _user.value ?: return
        viewModelScope.launch {
            val newLang = if (current.language == "en") "kn" else "en"
            val updated = current.copy(language = newLang)
            userRepository.updateUser(updated)
            _user.value = updated
        }
    }

    /** Mirrors toggleReminders() in App.tsx */
    fun toggleNotifications() {
        val current = _user.value ?: return
        viewModelScope.launch {
            val updated = current.copy(notificationsEnabled = !current.notificationsEnabled)
            userRepository.updateUser(updated)
            _user.value = updated
        }
    }

    fun resetSaveState() {
        _saveState.value = SaveState.Idle
    }
}
