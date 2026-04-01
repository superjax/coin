package com.example.balancebuddy.models

enum class TransactionType {
    INCOME,
    EXPENSE,
    DONATION
}

data class Transaction(
    val id: String,
    val childId: String,
    val type: TransactionType,
    val amount: Double,
    val description: String,
    val date: Long = System.currentTimeMillis(),
    val category: String = "", // e.g., "Allowance", "Job", "Gift", "Purchase", "Charity"
    val tithingExempt: Boolean = false
)
