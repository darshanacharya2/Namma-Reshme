package com.nammareshme.pride.ui.fragment

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.nammareshme.pride.MainActivity
import com.nammareshme.pride.R
import com.nammareshme.pride.databinding.FragmentProfileBinding
import com.nammareshme.pride.ui.viewmodel.ProfileViewModel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * ProfileFragment — Farmer Profile editor.
 *
 * Mirrors ProfileView.tsx:
 *  - Shows name, phone, email, userId (read-only)
 *  - Edit name, phone, email with Save button
 *  - Logout button → MainActivity.onUserLoggedOut()
 */
class ProfileFragment : Fragment() {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!
    private lateinit var profileViewModel: ProfileViewModel
    private var isEditing = false

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        profileViewModel = (requireActivity() as MainActivity).profileViewModel

        observeUser()
        setupButtons()
    }

    private fun observeUser() {
        viewLifecycleOwner.lifecycleScope.launch {
            profileViewModel.user.collectLatest { user ->
                user ?: return@collectLatest
                binding.tvUserName.text   = user.name
                binding.tvUserId.text     = user.userId
                binding.etName.setText(user.name)
                binding.etPhone.setText(user.phoneNumber)
                binding.etEmail.setText(user.email)
            }
        }
        viewLifecycleOwner.lifecycleScope.launch {
            profileViewModel.saveState.collectLatest { state ->
                when (state) {
                    is ProfileViewModel.SaveState.Success -> {
                        Toast.makeText(requireContext(),
                            getString(R.string.profile_updated), Toast.LENGTH_SHORT).show()
                        toggleEditMode(false)
                        profileViewModel.resetSaveState()
                    }
                    is ProfileViewModel.SaveState.Error -> {
                        Toast.makeText(requireContext(), state.message, Toast.LENGTH_SHORT).show()
                        profileViewModel.resetSaveState()
                    }
                    else -> Unit
                }
            }
        }
    }

    private fun setupButtons() {
        binding.btnEditProfile.setOnClickListener { toggleEditMode(true) }

        binding.btnSaveProfile.setOnClickListener {
            profileViewModel.updateProfile(
                name        = binding.etName.text.toString(),
                phoneNumber = binding.etPhone.text.toString(),
                email       = binding.etEmail.text.toString()
            )
        }

        binding.btnCancelEdit.setOnClickListener { toggleEditMode(false) }

        binding.btnLogout.setOnClickListener {
            (requireActivity() as MainActivity).onUserLoggedOut()
        }
    }

    private fun toggleEditMode(editing: Boolean) {
        isEditing = editing
        binding.editGroup.visibility   = if (editing) View.VISIBLE else View.GONE
        binding.displayGroup.visibility = if (editing) View.GONE  else View.VISIBLE
        binding.etName.isEnabled   = editing
        binding.etPhone.isEnabled  = editing
        binding.etEmail.isEnabled  = editing
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
