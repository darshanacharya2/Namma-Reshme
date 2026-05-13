package com.nammareshme.pride.ui.fragment

import android.app.AlertDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.nammareshme.pride.MainActivity
import com.nammareshme.pride.R
import com.nammareshme.pride.databinding.FragmentHomeBinding
import com.nammareshme.pride.domain.model.Batch
import com.nammareshme.pride.ui.adapter.BatchAdapter
import com.nammareshme.pride.ui.viewmodel.BatchViewModel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

/**
 * HomeFragment — Batch Manager screen.
 *
 * Mirrors BatchManager.tsx + the batch modal in App.tsx:
 *  - RecyclerView list of all batches (BatchAdapter)
 *  - FAB / New Batch button → shows a MaterialAlertDialog to pick breed + date
 *  - Tap a batch → navigate to DashboardFragment
 *  - Long-press or swipe → delete with confirmation dialog
 *  - Shows empty state when no batches exist
 */
class HomeFragment : Fragment() {

    private var _binding: FragmentHomeBinding? = null
    private val binding get() = _binding!!

    private lateinit var batchViewModel: BatchViewModel
    private lateinit var adapter: BatchAdapter

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        batchViewModel = (requireActivity() as MainActivity).batchViewModel

        setupRecyclerView()
        observeBatches()

        binding.fabNewBatch.setOnClickListener { showNewBatchDialog() }
        binding.btnStartFirstCrop.setOnClickListener { showNewBatchDialog() }
    }

    // ─────────────────────────────────────────────────────────
    // RecyclerView
    // ─────────────────────────────────────────────────────────
    private fun setupRecyclerView() {
        adapter = BatchAdapter(
            onBatchClick  = { batch -> navigateToDashboard(batch) },
            onDeleteClick = { batch -> confirmDelete(batch) }
        )
        binding.rvBatches.layoutManager = LinearLayoutManager(requireContext())
        binding.rvBatches.adapter = adapter
    }

    private fun observeBatches() {
        viewLifecycleOwner.lifecycleScope.launch {
            batchViewModel.batches.collectLatest { batches ->
                adapter.submitList(batches)
                // Toggle empty state visibility
                binding.emptyState.visibility = if (batches.isEmpty()) View.VISIBLE else View.GONE
                binding.rvBatches.visibility  = if (batches.isEmpty()) View.GONE else View.VISIBLE
            }
        }
    }

    // ─────────────────────────────────────────────────────────
    // Navigation
    // ─────────────────────────────────────────────────────────
    private fun navigateToDashboard(batch: Batch) {
        batchViewModel.selectBatch(batch)
        findNavController().navigate(R.id.action_homeFragment_to_dashboardFragment)
    }

    // ─────────────────────────────────────────────────────────
    // New Batch Dialog  (mirrors the batch modal in App.tsx)
    // ─────────────────────────────────────────────────────────
    private fun showNewBatchDialog() {
        val breeds = arrayOf(
            "Bivoltine Hybrid", "Multivoltine Cross", "CSR2 x CSR4",
            "Mysore Seed", "Mulberry", "Tasar", "Eri", "Muga"
        )
        var selectedBreed = breeds[0]

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(getString(R.string.new_batch))
            .setSingleChoiceItems(breeds, 0) { _, which ->
                selectedBreed = breeds[which]
            }
            .setPositiveButton(getString(R.string.create_batch)) { _, _ ->
                val userId = (requireActivity() as MainActivity).getSavedUserId() ?: return@setPositiveButton
                val today  = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.getDefault())
                    .also { it.timeZone = TimeZone.getTimeZone("UTC") }
                    .format(Date())
                batchViewModel.createBatch(userId, selectedBreed, today)
            }
            .setNegativeButton(getString(R.string.cancel), null)
            .show()
    }

    // ─────────────────────────────────────────────────────────
    // Delete with confirmation  (mirrors delete_confirm in i18n)
    // ─────────────────────────────────────────────────────────
    private fun confirmDelete(batch: Batch) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(getString(R.string.delete_batch))
            .setMessage(getString(R.string.delete_confirm))
            .setPositiveButton(getString(R.string.delete_batch)) { _, _ ->
                batchViewModel.deleteBatch(batch.id)
            }
            .setNegativeButton(getString(R.string.cancel), null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
