package com.example.balancebuddy.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.balancebuddy.R
import com.example.balancebuddy.models.Transaction
import com.example.balancebuddy.models.TransactionType
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.*

class TransactionsAdapter(
    private var transactions: List<Transaction> = emptyList(),
    private val onTransactionClick: (Transaction) -> Unit = {}
) : RecyclerView.Adapter<TransactionsAdapter.TransactionViewHolder>() {

    private val currencyFormat = NumberFormat.getCurrencyInstance(Locale.US)
    private val dateFormat = SimpleDateFormat("MMM dd, yyyy", Locale.US)

    class TransactionViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val description: TextView = view.findViewById(R.id.transactionDescription)
        val amount: TextView = view.findViewById(R.id.transactionAmount)
        val category: TextView = view.findViewById(R.id.transactionCategory)
        val date: TextView = view.findViewById(R.id.transactionDate)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TransactionViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_transaction, parent, false)
        return TransactionViewHolder(view)
    }

    override fun onBindViewHolder(holder: TransactionViewHolder, position: Int) {
        val transaction = transactions[position]

        holder.description.text = transaction.description

        // Format amount with +/- prefix
        val amountText = when (transaction.type) {
            TransactionType.INCOME -> "+${currencyFormat.format(transaction.amount)}"
            TransactionType.EXPENSE -> "-${currencyFormat.format(transaction.amount)}"
            TransactionType.DONATION -> "-${currencyFormat.format(transaction.amount)}"
        }
        holder.amount.text = amountText

        // Set color based on type
        val color = when (transaction.type) {
            TransactionType.INCOME -> 0xFF4CAF50.toInt() // Green
            TransactionType.EXPENSE -> 0xFFF44336.toInt() // Red
            TransactionType.DONATION -> 0xFFFF9800.toInt() // Orange
        }
        holder.amount.setTextColor(color)

        holder.category.text = if (transaction.category.isNotBlank()) {
            transaction.category
        } else {
            transaction.type.name.lowercase().replaceFirstChar { it.uppercase() }
        }

        holder.date.text = dateFormat.format(Date(transaction.date))

        holder.itemView.setOnClickListener {
            onTransactionClick(transaction)
        }
    }

    override fun getItemCount() = transactions.size

    fun updateData(newTransactions: List<Transaction>) {
        transactions = newTransactions.sortedByDescending { it.date }
        notifyDataSetChanged()
    }
}
