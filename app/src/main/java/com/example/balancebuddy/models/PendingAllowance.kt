package com.example.balancebuddy.models

data class PendingAllowance(
    val childId: String,
    val childName: String,
    val amount: Double,
    val dueDate: Long,
    val numberOfPeriods: Int = 1 // How many allowance periods are pending
)
