package com.example.linkguard.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.example.linkguard.R
import com.example.linkguard.data.model.ScanResult
import com.example.linkguard.databinding.ItemScanBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ScanAdapter(
    private val onItemClick: (ScanResult) -> Unit,
    private val onEditClick: (ScanResult) -> Unit,
    private val onDeleteClick: (ScanResult) -> Unit
) : ListAdapter<ScanResult, ScanAdapter.ViewHolder>(DiffCallback) {

    class ViewHolder(val binding: ItemScanBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemScanBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = getItem(position)
        val context = holder.itemView.context

        holder.binding.tvScanDomain.text = item.domain
        holder.binding.tvScanUrl.text = item.url

        if (item.note.isNotEmpty()) {
            holder.binding.tvScanNote.visibility = View.VISIBLE
            holder.binding.tvScanNote.text = "Catatan: ${item.note}"
        } else {
            holder.binding.tvScanNote.visibility = View.GONE
        }

        val dateStr = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(Date(item.createdAt))
        holder.binding.tvScanDate.text = dateStr

        holder.binding.tvScanRiskBadge.text = item.riskLevel
        when (item.riskLevel) {
            "Risiko Tinggi" -> {
                holder.binding.tvScanRiskBadge.setTextColor(ContextCompat.getColor(context, R.color.risk_high))
                holder.binding.tvScanRiskBadge.setBackgroundColor(ContextCompat.getColor(context, R.color.risk_high_bg))
            }
            "Risiko Sedang" -> {
                holder.binding.tvScanRiskBadge.setTextColor(ContextCompat.getColor(context, R.color.risk_medium))
                holder.binding.tvScanRiskBadge.setBackgroundColor(ContextCompat.getColor(context, R.color.risk_medium_bg))
            }
            else -> {
                holder.binding.tvScanRiskBadge.setTextColor(ContextCompat.getColor(context, R.color.risk_low))
                holder.binding.tvScanRiskBadge.setBackgroundColor(ContextCompat.getColor(context, R.color.risk_low_bg))
            }
        }

        holder.itemView.setOnClickListener { onItemClick(item) }
        holder.binding.btnEditScan.setOnClickListener { onEditClick(item) }
        holder.binding.btnDeleteScan.setOnClickListener { onDeleteClick(item) }
    }

    object DiffCallback : DiffUtil.ItemCallback<ScanResult>() {
        override fun areItemsTheSame(oldItem: ScanResult, newItem: ScanResult): Boolean {
            return oldItem.scanId == newItem.scanId
        }

        override fun areContentsTheSame(oldItem: ScanResult, newItem: ScanResult): Boolean {
            return oldItem == newItem
        }
    }
}