package com.nammareshme.pride.ui.fragment

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.nammareshme.pride.MainActivity
import com.nammareshme.pride.databinding.FragmentHistoryBinding
import com.nammareshme.pride.ui.adapter.ClimateLogAdapter
import com.nammareshme.pride.ui.viewmodel.BatchViewModel
import com.nammareshme.pride.ui.viewmodel.DashboardViewModel
import com.nammareshme.pride.ui.viewmodel.ViewModelFactory
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * HistoryFragment — Climate Log History screen.
 *
 * Mirrors the 'history' view in App.tsx:
 *  - Displays all logs for the selected batch (newest first)
 *  - Each row shows: Stage label, timestamp, temperature, humidity
 *  - Shows empty state when no logs exist
 */
class HistoryFragment : Fragment() {

    private var _binding: FragmentHistoryBinding? = null
    private val binding get() = _binding!!

    private lateinit var dashboardViewModel: DashboardViewModel
    private lateinit var batchViewModel: BatchViewModel
    private lateinit var adapter: ClimateLogAdapter

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHistoryBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val factory = ViewModelFactory(requireContext())
        dashboardViewModel = ViewModelProvider(this, factory)[DashboardViewModel::class.java]
        batchViewModel = (requireActivity() as MainActivity).batchViewModel

        val batch = batchViewModel.selectedBatch.value
        if (batch != null) {
            dashboardViewModel.loadForBatch(batch)
            binding.tvBatchBreed.text = batch.breed
        }

        setupRecyclerView()
        observeLogs()
    }

    private fun setupRecyclerView() {
        adapter = ClimateLogAdapter()
        binding.rvLogs.layoutManager = LinearLayoutManager(requireContext()).apply {
            reverseLayout = true          // Newest at the top (mirrors .reverse() in App.tsx)
            stackFromEnd  = false
        }
        binding.rvLogs.adapter = adapter
    }

    private fun observeLogs() {
        viewLifecycleOwner.lifecycleScope.launch {
            dashboardViewModel.logs.collectLatest { logs ->
                adapter.submitList(logs)
                binding.emptyLogsState.visibility = if (logs.isEmpty()) View.VISIBLE else View.GONE
                binding.rvLogs.visibility          = if (logs.isEmpty()) View.GONE   else View.VISIBLE
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
