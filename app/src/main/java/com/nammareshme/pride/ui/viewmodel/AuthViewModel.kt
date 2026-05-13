package com.nammareshme.pride.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nammareshme.pride.data.repository.UserRepository
import com.nammareshme.pride.domain.model.User
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * AuthViewModel — handles Login + Registration screen logic.
 *
 * Mirrors the handleLogin() + handleRegister() functions in Auth.tsx.
 *
 * State:
 *  authState  →  Idle | Loading | Success(user) | Error(message)
 */
class AuthViewModel(
    private val userRepository: UserRepository
) : ViewModel() {

    sealed class AuthState {
        object Idle : AuthState()
        object Loading : AuthState()
        data class Success(val user: User) : AuthState()
        data class Error(val message: String) : AuthState()
        data class RegisterSuccess(val userId: String) : AuthState()
    }

    private val _authState = MutableStateFlow<AuthState>(AuthState.Idle)
    val authState: StateFlow<AuthState> = _authState.asStateFlow()

    // ─────────────────────────────────────────────────────────
    // Login
    // ─────────────────────────────────────────────────────────

    fun login(userId: String, password: String) {
        if (userId.isBlank() || password.isBlank()) {
            _authState.value = AuthState.Error("invalid_credentials")
            return
        }
        viewModelScope.launch {
            _authState.value = AuthState.Loading
            val user = userRepository.login(userId.trim(), password)
            _authState.value = if (user != null) {
                AuthState.Success(user)
            } else {
                AuthState.Error("invalid_credentials")
            }
        }
    }

    // ─────────────────────────────────────────────────────────
    // Registration  (mirrors handleRegister in Auth.tsx)
    // ─────────────────────────────────────────────────────────

    /**
     * Validates:
     *  - Password: 8+ chars, at least 1 letter + 1 digit
     *  - userId uniqueness
     */
    fun register(
        name: String,
        phoneNumber: String,
        email: String,
        userId: String,
        password: String
    ) {
        // Client-side validation (mirrors passwordRegex in Auth.tsx)
        val passwordRegex = Regex("^(?=.*[A-Za-z])(?=.*\\d).{8,}$")
        if (!passwordRegex.matches(password)) {
            _authState.value = AuthState.Error("weak_password")
            return
        }

        if (name.isBlank() || userId.isBlank()) {
            _authState.value = AuthState.Error("fill_all_fields")
            return
        }

        viewModelScope.launch {
            _authState.value = AuthState.Loading
            val success = userRepository.register(
                id = UUID.randomUUID().toString(),
                name = name.trim(),
                phoneNumber = phoneNumber.trim(),
                email = email.trim(),
                userId = userId.trim(),
                password = password
            )
            _authState.value = if (success) {
                AuthState.RegisterSuccess(userId.trim())
            } else {
                AuthState.Error("user_exists")
            }
        }
    }

    fun resetState() {
        _authState.value = AuthState.Idle
    }
}
