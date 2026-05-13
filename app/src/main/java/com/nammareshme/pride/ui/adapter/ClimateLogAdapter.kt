package com.nammareshme.pride.ui.adapter

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.nammareshme.pride.databinding.ItemClimateLogBinding
import com.nammareshme.pride.domain.model.ClimateLog
import java.text.SimpleDateFormat
import java.util.*

/**
 * ClimateLogAdapter — RecyclerView adapter for the History screen.
 *
 * Mirrors the log row in the 'history' view of App.tsx:
 *  - Stage label  (e.g. "1st Instar")
 *  - Timestamp    (formatted date + time)
 *  - Temperature  (with °C)
 *  - Humidity     (with %)
 */
class ClimateLogAdapter
    : ListAdapter<ClimateLog, ClimateLogAdapter.ViewHolder>(DiffCallback()) {

    inner class ViewHolder(private val binding: ItemClimateLogBinding)
        : RecyclerView.ViewHolder(binding.root) {

        fun bind(log: ClimateLog) {
            binding.tvStageLabel.text = log.stage.displayValue

            // Format timestamp: "May 6, 2025, 08:30 AM"
            val formatted = try {
                val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault())
                sdf.timeZone = TimeZone.getTimeZone("UTC")
                val parsed = sdf.parse(log.timestamp.take(19)) ?: Date()
                SimpleDateFormat("MMM d, yyyy  hh:mm a", Locale.getDefault()).format(parsed)
            } catch (e: Exception) { log.timestamp }
            binding.tvTimestamp.text = formatted

            binding.tvTempValue.text = "${log.temperature}°C"
            binding.tvHumValue.text  = "${log.humidity}%"
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemClimateLogBinding.inflate(
            LayoutInflater.from(parent.context), parent, false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class DiffCallback : DiffUtil.ItemCallback<ClimateLog>() {
        override fun areItemsTheSame(old: ClimateLog, new: ClimateLog) = old.id == new.id
        override fun areContentsTheSame(old: ClimateLog, new: ClimateLog) = old == new
    }
}
