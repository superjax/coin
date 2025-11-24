package com.example.balancebuddy.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.balancebuddy.R
import com.example.balancebuddy.models.PendingAllowance
import com.example.balancebuddy.services.ChildWithBalance
import java.text.NumberFormat
import java.util.*

class ChildrenAdapter(
    private var children: List<ChildWithBalance> = emptyList(),
    private var pendingAllowances: Map<String, PendingAllowance> = emptyMap(),
    private val onChildClick: (ChildWithBalance) -> Unit
) : RecyclerView.Adapter<ChildrenAdapter.ChildViewHolder>() {

    private val currencyFormat = NumberFormat.getCurrencyInstance(Locale.US)

    class ChildViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val childName: TextView = view.findViewById(R.id.childName)
        val balance: TextView = view.findViewById(R.id.balance)
        val allowanceInfo: TextView = view.findViewById(R.id.allowanceInfo)
        val donationInfo: TextView = view.findViewById(R.id.donationInfo)
        val pendingBadge: TextView = view.findViewById(R.id.pendingBadge)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ChildViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_child, parent, false)
        return ChildViewHolder(view)
    }

    override fun onBindViewHolder(holder: ChildViewHolder, position: Int) {
        val item = children[position]
        val child = item.child

        holder.childName.text = child.name
        holder.balance.text = currencyFormat.format(item.balance)

        val intervalText = when (child.allowanceIntervalDays) {
            7 -> "weekly"
            14 -> "bi-weekly"
            30 -> "monthly"
            else -> "every ${child.allowanceIntervalDays} days"
        }
        holder.allowanceInfo.text = "Allowance: ${currencyFormat.format(child.allowanceAmount)} $intervalText"

        holder.donationInfo.text = "Income since last donation: ${currencyFormat.format(item.incomeSinceLastDonation)}"

        val pending = pendingAllowances[child.id]
        if (pending != null) {
            holder.pendingBadge.visibility = View.VISIBLE
            holder.pendingBadge.text = "${pending.numberOfPeriods} pending allowance${if (pending.numberOfPeriods > 1) "s" else ""}"
        } else {
            holder.pendingBadge.visibility = View.GONE
        }

        holder.itemView.setOnClickListener {
            onChildClick(item)
        }
    }

    override fun getItemCount() = children.size

    fun updateData(newChildren: List<ChildWithBalance>, newPendingAllowances: List<PendingAllowance>) {
        children = newChildren
        pendingAllowances = newPendingAllowances.associateBy { it.childId }
        notifyDataSetChanged()
    }
}
