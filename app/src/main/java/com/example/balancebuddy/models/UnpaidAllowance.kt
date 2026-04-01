package com.example.balancebuddy.models

data class UnpaidAllowance(
    val childId: String,
    val childName: String,
    val amount: Double,
    val dueDate: Long,
    var isChecked: Boolean = true
)
