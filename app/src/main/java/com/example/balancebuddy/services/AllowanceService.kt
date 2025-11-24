package com.example.balancebuddy.services

import com.example.balancebuddy.models.Child
import com.example.balancebuddy.models.PendingAllowance
import com.example.balancebuddy.models.UnpaidAllowance
import java.util.concurrent.TimeUnit

class AllowanceService {

    fun calculatePendingAllowances(children: List<Child>): List<PendingAllowance> {
        val currentTime = System.currentTimeMillis()
        val pendingAllowances = mutableListOf<PendingAllowance>()

        for (child in children) {
            if (child.allowanceAmount <= 0) continue

            val intervalMillis = TimeUnit.DAYS.toMillis(child.allowanceIntervalDays.toLong())
            val lastAllowance = child.lastAllowanceDate ?: child.allowanceStartDate

            // Calculate how many periods have passed since last allowance
            val timeSinceLastAllowance = currentTime - lastAllowance
            val periodsPassed = (timeSinceLastAllowance / intervalMillis).toInt()

            if (periodsPassed > 0) {
                val nextDueDate = lastAllowance + intervalMillis
                pendingAllowances.add(
                    PendingAllowance(
                        childId = child.id,
                        childName = child.name,
                        amount = child.allowanceAmount * periodsPassed,
                        dueDate = nextDueDate,
                        numberOfPeriods = periodsPassed
                    )
                )
            }
        }

        return pendingAllowances.sortedBy { it.dueDate }
    }

    fun getNextAllowanceDate(child: Child): Long? {
        if (child.allowanceAmount <= 0) return null

        val intervalMillis = TimeUnit.DAYS.toMillis(child.allowanceIntervalDays.toLong())
        val lastAllowance = child.lastAllowanceDate ?: child.allowanceStartDate

        return lastAllowance + intervalMillis
    }

    fun isPastDue(child: Child): Boolean {
        val nextDate = getNextAllowanceDate(child) ?: return false
        return System.currentTimeMillis() >= nextDate
    }

    fun calculateUnpaidAllowances(children: List<Child>): List<UnpaidAllowance> {
        val currentTime = System.currentTimeMillis()
        val unpaidAllowances = mutableListOf<UnpaidAllowance>()

        for (child in children) {
            if (child.allowanceAmount <= 0) continue

            val intervalMillis = TimeUnit.DAYS.toMillis(child.allowanceIntervalDays.toLong())

            // Start from either the child's last processed date or their allowance start date
            val startDate = if (child.lastProcessedDate != null && child.lastProcessedDate > child.allowanceStartDate) {
                child.lastProcessedDate
            } else {
                child.allowanceStartDate
            }

            // Calculate each individual allowance period that is due
            var nextDueDate = startDate
            while (nextDueDate <= currentTime) {
                nextDueDate += intervalMillis

                if (nextDueDate <= currentTime) {
                    unpaidAllowances.add(
                        UnpaidAllowance(
                            childId = child.id,
                            childName = child.name,
                            amount = child.allowanceAmount,
                            dueDate = nextDueDate
                        )
                    )
                }
            }
        }

        return unpaidAllowances.sortedBy { it.dueDate }
    }
}
