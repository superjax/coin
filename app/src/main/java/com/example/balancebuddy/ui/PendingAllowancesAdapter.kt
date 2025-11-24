package com.example.balancebuddy.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.balancebuddy.R
import com.example.balancebuddy.models.PendingAllowance
import java.text.NumberFormat
import java.util.*

class PendingAllowancesAdapter(
    private var pendingAllowances: List<PendingAllowance> = emptyList(),
    private val onApprove: (PendingAllowance) -> Unit
) : RecyclerView.Adapter<PendingAllowancesAdapter.PendingAllowanceViewHolder>() {

    private val currencyFormat = NumberFormat.getCurrencyInstance(Locale.US)

    class PendingAllowanceViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val childName: TextView = view.findViewById(R.id.childName)
        val amount: TextView = view.findViewById(R.id.amount)
        val periodInfo: TextView = view.findViewById(R.id.periodInfo)
        val approveButton: Button = view.findViewById(R.id.approveButton)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PendingAllowanceViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_pending_allowance, parent, false)
        return PendingAllowanceViewHolder(view)
    }

    override fun onBindViewHolder(holder: PendingAllowanceViewHolder, position: Int) {
        val item = pendingAllowances[position]

        holder.childName.text = item.childName
        holder.amount.text = currencyFormat.format(item.amount)
        holder.periodInfo.text = "${item.numberOfPeriods} period${if (item.numberOfPeriods > 1) "s" else ""} past due"

        holder.approveButton.setOnClickListener {
            onApprove(item)
        }
    }

    override fun getItemCount() = pendingAllowances.size

    fun updateData(newPendingAllowances: List<PendingAllowance>) {
        pendingAllowances = newPendingAllowances
        notifyDataSetChanged()
    }
}
