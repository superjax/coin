package com.example.balancebuddy.ui

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.balancebuddy.databinding.ItemUnpaidAllowanceBinding
import com.example.balancebuddy.models.UnpaidAllowance
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

class UnpaidAllowancesAdapter(
    private val unpaidAllowances: List<UnpaidAllowance>
) : RecyclerView.Adapter<UnpaidAllowancesAdapter.ViewHolder>() {

    private val dateFormat = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
    private val currencyFormat = NumberFormat.getCurrencyInstance()

    class ViewHolder(val binding: ItemUnpaidAllowanceBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemUnpaidAllowanceBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val allowance = unpaidAllowances[position]

        holder.binding.childNameText.text = allowance.childName
        holder.binding.dueDateText.text = "Due: ${dateFormat.format(Date(allowance.dueDate))}"
        holder.binding.amountText.text = currencyFormat.format(allowance.amount)
        holder.binding.checkbox.isChecked = allowance.isChecked

        holder.binding.checkbox.setOnCheckedChangeListener { _, isChecked ->
            allowance.isChecked = isChecked
        }
    }

    override fun getItemCount() = unpaidAllowances.size
}
