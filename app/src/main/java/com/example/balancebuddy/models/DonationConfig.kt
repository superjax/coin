package com.example.balancebuddy.models

data class AppConfig(
    val donationPercentage: Double = 10.0, // Default 10%
    val allowanceDayOfWeek: Int? = null // Day of week (1=Sunday, 7=Saturday), null means any day
)
