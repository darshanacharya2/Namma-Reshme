package com.nammareshme.pride.ui.fragment

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.nammareshme.pride.MainActivity
import com.nammareshme.pride.R
import com.nammareshme.pride.databinding.FragmentAuthBinding
import com.nammareshme.pride.ui.viewmodel.AuthViewModel
import com.nammareshme.pride.ui.viewmodel.ViewModelFactory
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * AuthFragment — Login + Registration screen.
 *
 * Mirrors Auth.tsx with:
 *  - Sliding tab switch between Login and Register
 *  - Real-time input validation messages
 *  - Delegates auth logic entirely to AuthViewModel
 *  - On success: saves session in MainActivity and navigates to HomeFragment
 */
class AuthFragment : Fragment() {

    private var _binding: FragmentAuthBinding? = null
    private val binding get() = _binding!!

    private lateinit var viewModel: AuthViewModel
    private var isLoginMode = true

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAuthBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val factory = ViewModelFactory(requireContext())
        viewModel = ViewModelProvider(this, factory)[AuthViewModel::class.java]

        // If already logged in, skip to home
        val activity = requireActivity() as MainActivity
        if (activity.getSavedUserId() != null) {
            findNavController().navigate(R.id.action_authFragment_to_homeFragment)
            return
        }

        setupTabSwitching()
        setupLoginForm()
        setupRegisterForm()
        observeState()
    }

    // ─────────────────────────────────────────────────────────
    // Tab switching: Login ↔ Register
    // ─────────────────────────────────────────────────────────
    private fun setupTabSwitching() {
        binding.tabLogin.setOnClickListener { switchToLogin() }
        binding.tabRegister.setOnClickListener { switchToRegister() }
        binding.btnGoToRegister.setOnClickListener { switchToRegister() }
        binding.btnGoToLogin.setOnClickListener { switchToLogin() }
    }

    private fun switchToLogin() {
        isLoginMode = true
        binding.loginForm.visibility = View.VISIBLE
        binding.registerForm.visibility = View.GONE
        binding.tabLogin.isSelected = true
        binding.tabRegister.isSelected = false
        viewModel.resetState()
    }

    private fun switchToRegister() {
        isLoginMode = false
        binding.loginForm.visibility = View.GONE
        binding.registerForm.visibility = View.VISIBLE
        binding.tabLogin.isSelected = false
        binding.tabRegister.isSelected = true
        viewModel.resetState()
    }

    // ─────────────────────────────────────────────────────────
    // Login form
    // ─────────────────────────────────────────────────────────
    private fun setupLoginForm() {
        binding.btnLogin.setOnClickListener {
            val userId = binding.etLoginUserId.text.toString()
            val password = binding.etLoginPassword.text.toString()
            viewModel.login(userId, password)
        }
    }

    // ─────────────────────────────────────────────────────────
    // Register form
    // ─────────────────────────────────────────────────────────
    private fun setupRegisterForm() {
        binding.btnRegister.setOnClickListener {
            viewModel.register(
                name        = binding.etRegName.text.toString(),
                phoneNumber = binding.etRegPhone.text.toString(),
                email       = binding.etRegEmail.text.toString(),
                userId      = binding.etRegUserId.text.toString(),
                password    = binding.etRegPassword.text.toString()
            )
        }
    }

    // ─────────────────────────────────────────────────────────
    // State observer
    // ─────────────────────────────────────────────────────────
    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.authState.collectLatest { state ->
                when (state) {
                    is AuthViewModel.AuthState.Loading -> {
                        binding.progressBar.visibility = View.VISIBLE
                        binding.btnLogin.isEnabled = false
                        binding.btnRegister.isEnabled = false
                    }
                    is AuthViewModel.AuthState.Success -> {
                        binding.progressBar.visibility = View.GONE
                        val user = state.user
                        // Save session
                        (requireActivity() as MainActivity).onUserLoggedIn(user.id, user.theme)
                        // Navigate to home
                        findNavController().navigate(R.id.action_authFragment_to_homeFragment)
                    }
                    is AuthViewModel.AuthState.RegisterSuccess -> {
                        binding.progressBar.visibility = View.GONE
                        binding.btnRegister.isEnabled = true
                        // Show success, auto-switch to login & pre-fill userId
                        Toast.makeText(
                            requireContext(),
                            getString(R.string.reg_success),
                            Toast.LENGTH_LONG
                        ).show()
                        binding.etLoginUserId.setText(state.userId)
                        switchToLogin()
                    }
                    is AuthViewModel.AuthState.Error -> {
                        binding.progressBar.visibility = View.GONE
                        binding.btnLogin.isEnabled = true
                        binding.btnRegister.isEnabled = true
                        val msg = getString(
                            resources.getIdentifier(state.message, "string", requireContext().packageName)
                                .takeIf { it != 0 } ?: R.string.invalid_credentials
                        )
                        binding.tvError.text = msg
                        binding.tvError.visibility = View.VISIBLE
                    }
                    else -> {
                        binding.progressBar.visibility = View.GONE
                        binding.btnLogin.isEnabled = true
                        binding.btnRegister.isEnabled = true
                        binding.tvError.visibility = View.GONE
                    }
                }
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
