package com.nammareshme.pride.ui.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.nammareshme.pride.databinding.ItemBatchBinding
import com.nammareshme.pride.domain.model.Batch
import java.text.SimpleDateFormat
import java.util.*

/**
 * BatchAdapter — RecyclerView adapter for the Batch list (HomeFragment).
 *
 * Mirrors BatchManager.tsx batch card:
 *  - Breed name (bold)
 *  - Start date (formatted)
 *  - Active/Completed status badge
 *  - Delete button (red ✕)
 *  - Active batch card is highlighted
 */
class BatchAdapter(
    private val onBatchClick:  (Batch) -> Unit,
    private val onDeleteClick: (Batch) -> Unit
) : ListAdapter<Batch, BatchAdapter.ViewHolder>(DiffCallback()) {

    inner class ViewHolder(private val binding: ItemBatchBinding)
        : RecyclerView.ViewHolder(binding.root) {

        fun bind(batch: Batch) {
            binding.tvBreedName.text = batch.breed

            // Format date: "May 1, 2025"
            val date = try {
                val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault())
                sdf.timeZone = TimeZone.getTimeZone("UTC")
                val parsed = sdf.parse(batch.startDate.take(19)) ?: Date()
                SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(parsed)
            } catch (e: Exception) { batch.startDate.take(10) }
            binding.tvStartDate.text = date

            // Status badge
            val isActive = batch.status == "active"
            binding.tvStatus.text = if (isActive) "Batch Active" else "Completed"
            binding.tvStatus.isSelected = isActive   // selector for green/grey color

            // Highlight active batch card
            binding.root.isSelected = isActive

            binding.root.setOnClickListener { onBatchClick(batch) }
            binding.btnDelete.setOnClickListener { onDeleteClick(batch) }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemBatchBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class DiffCallback : DiffUtil.ItemCallback<Batch>() {
        override fun areItemsTheSame(old: Batch, new: Batch) = old.id == new.id
        override fun areContentsTheSame(old: Batch, new: Batch) = old == new
    }
}
