package com.example.balancebuddy.models

data class Child(
    val id: String,
    val name: String,
    val currentBalance: Double = 0.0,
    val incomeSinceLastDonation: Double = 0.0,
    val allowanceAmount: Double = 0.0,
    val allowanceIntervalDays: Int = 7, // Default weekly
    val lastAllowanceDate: Long? = null, // Timestamp in millis
    val allowanceStartDate: Long = System.currentTimeMillis(),
    val lastProcessedDate: Long? = null // Last date allowances were processed for this child
) {
    fun calculateBalance(transactions: List<Transaction>): Double {
        return transactions
            .filter { it.childId == id }
            .sumOf {
                when (it.type) {
                    TransactionType.INCOME -> it.amount
                    TransactionType.EXPENSE -> -it.amount
                    TransactionType.DONATION -> -it.amount
                }
            }
    }

    fun calculateIncomeSinceLastDonation(transactions: List<Transaction>): Double {
        val lastDonation = transactions
            .filter { it.childId == id && it.type == TransactionType.DONATION }
            .maxByOrNull { it.date }

        val relevantTransactions = if (lastDonation != null) {
            transactions.filter {
                it.childId == id &&
                it.type == TransactionType.INCOME &&
                it.date > lastDonation.date &&
                !it.tithingExempt
            }
        } else {
            transactions.filter {
                it.childId == id &&
                it.type == TransactionType.INCOME &&
                !it.tithingExempt
            }
        }

        return relevantTransactions.sumOf { it.amount }
    }
}
