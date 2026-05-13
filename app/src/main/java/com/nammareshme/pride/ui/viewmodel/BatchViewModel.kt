package com.nammareshme.pride.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.nammareshme.pride.data.repository.BatchRepository
import com.nammareshme.pride.domain.model.Batch
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

/**
 * BatchViewModel — manages the Batch list screen (BatchManager equivalent).
 *
 * Mirrors the batch-related state + handlers in App.tsx:
 *  - batches          → list of all batches for the farmer
 *  - selectedBatch    → currently selected / active batch
 *  - handleCreateBatch()
 *  - handleDeleteBatch()
 */
class BatchViewModel(
    private val batchRepository: BatchRepository
) : ViewModel() {

    // ─────────────────────────────────────────────────────────
    // State
    // ─────────────────────────────────────────────────────────

    private val _batches = MutableStateFlow<List<Batch>>(emptyList())
    val batches: StateFlow<List<Batch>> = _batches.asStateFlow()

    private val _selectedBatch = MutableStateFlow<Batch?>(null)
    val selectedBatch: StateFlow<Batch?> = _selectedBatch.asStateFlow()

    private val _uiEvent = MutableSharedFlow<UiEvent>()
    val uiEvent: SharedFlow<UiEvent> = _uiEvent.asSharedFlow()

    sealed class UiEvent {
        data class BatchCreated(val batch: Batch) : UiEvent()
        data class BatchDeleted(val batchId: String) : UiEvent()
        data class Error(val message: String) : UiEvent()
    }

    // ─────────────────────────────────────────────────────────
    // Load batches for the logged-in user
    // ─────────────────────────────────────────────────────────

    fun loadBatches(userId: String) {
        viewModelScope.launch {
            batchRepository.getBatchesForUser(userId).collect { list ->
                _batches.value = list
                // Auto-select the active batch if none is selected
                if (_selectedBatch.value == null) {
                    _selectedBatch.value = list.firstOrNull { it.status == "active" }
                }
            }
        }
    }

    // ─────────────────────────────────────────────────────────
    // Create Batch  (mirrors handleCreateBatch in App.tsx)
    // ─────────────────────────────────────────────────────────

    /**
     * @param userId    The logged-in farmer's UUID
     * @param breed     e.g. "Bivoltine Hybrid"
     * @param startDate ISO date string or null for today
     */
    fun createBatch(userId: String, breed: String, startDate: String? = null) {
        viewModelScope.launch {
            val isoDate = startDate ?: run {
                val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.getDefault())
                sdf.timeZone = TimeZone.getTimeZone("UTC")
                sdf.format(Date())
            }
            val newBatch = Batch(
                id = UUID.randomUUID().toString(),
                userId = userId,
                startDate = isoDate,
                breed = breed,
                status = "active"
            )
            batchRepository.createBatch(
                id = newBatch.id,
                userId = newBatch.userId,
                startDate = newBatch.startDate,
                breed = newBatch.breed
            )
            _selectedBatch.value = newBatch
            _uiEvent.emit(UiEvent.BatchCreated(newBatch))
        }
    }

    // ─────────────────────────────────────────────────────────
    // Select a batch (navigate to Dashboard)
    // ─────────────────────────────────────────────────────────

    fun selectBatch(batch: Batch?) {
        _selectedBatch.value = batch
    }

    // ─────────────────────────────────────────────────────────
    // Complete Batch (Cocoon Harvest)
    // ─────────────────────────────────────────────────────────

    fun completeBatch(batchId: String) {
        viewModelScope.launch {
            batchRepository.completeBatch(batchId)
            if (_selectedBatch.value?.id == batchId) {
                _selectedBatch.value = _selectedBatch.value?.copy(status = "completed")
            }
        }
    }

    // ─────────────────────────────────────────────────────────
    // Delete Batch  (mirrors handleDeleteBatch in App.tsx)
    // ─────────────────────────────────────────────────────────

    fun deleteBatch(batchId: String) {
        viewModelScope.launch {
            batchRepository.deleteBatch(batchId)
            // If the deleted batch was selected, pick the next active one
            if (_selectedBatch.value?.id == batchId) {
                _selectedBatch.value = _batches.value
                    .firstOrNull { it.id != batchId && it.status == "active" }
            }
            _uiEvent.emit(UiEvent.BatchDeleted(batchId))
        }
    }
}
