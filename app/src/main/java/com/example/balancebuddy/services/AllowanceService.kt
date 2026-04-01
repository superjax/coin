package com.example.balancebuddy.services

import com.example.balancebuddy.models.AppConfig
import com.example.balancebuddy.models.Child
import com.example.balancebuddy.models.PendingAllowance
import com.example.balancebuddy.models.UnpaidAllowance
import java.util.Calendar
import java.util.concurrent.TimeUnit

class AllowanceService {

    /**
     * Returns all occurrences of targetDayOfWeek strictly after [from] and up to (inclusive) [to].
     * Each timestamp is normalized to noon on that day to avoid DST edge cases.
     */
    private fun targetDayOccurrences(from: Long, to: Long, targetDayOfWeek: Int): List<Long> {
        val result = mutableListOf<Long>()
        val cal = Calendar.getInstance()
        cal.timeInMillis = from
        cal.set(Calendar.HOUR_OF_DAY, 12)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)

        val daysToFirst = (targetDayOfWeek - cal.get(Calendar.DAY_OF_WEEK) + 7) % 7
        // Strictly after: if today is already the target day, advance a full week
        cal.add(Calendar.DAY_OF_YEAR, if (daysToFirst == 0) 7 else daysToFirst)

        while (cal.timeInMillis <= to) {
            result.add(cal.timeInMillis)
            cal.add(Calendar.DAY_OF_YEAR, 7)
        }
        return result
    }

    fun calculatePendingAllowances(children: List<Child>, appConfig: AppConfig = AppConfig()): List<PendingAllowance> {
        val currentTime = System.currentTimeMillis()
        val pendingAllowances = mutableListOf<PendingAllowance>()

        for (child in children) {
            if (child.allowanceAmount <= 0) continue

            val lastAllowance = child.lastAllowanceDate ?: child.allowanceStartDate

            if (appConfig.allowanceDayOfWeek != null) {
                val occurrences = targetDayOccurrences(lastAllowance, currentTime, appConfig.allowanceDayOfWeek)
                if (occurrences.isNotEmpty()) {
                    pendingAllowances.add(
                        PendingAllowance(
                            childId = child.id,
                            childName = child.name,
                            amount = child.allowanceAmount * occurrences.size,
                            dueDate = occurrences.last(),
                            numberOfPeriods = occurrences.size
                        )
                    )
                }
            } else {
                val intervalMillis = TimeUnit.DAYS.toMillis(child.allowanceIntervalDays.toLong())
                val periodsPassed = ((currentTime - lastAllowance) / intervalMillis).toInt()
                if (periodsPassed > 0) {
                    pendingAllowances.add(
                        PendingAllowance(
                            childId = child.id,
                            childName = child.name,
                            amount = child.allowanceAmount * periodsPassed,
                            dueDate = lastAllowance + periodsPassed * intervalMillis,
                            numberOfPeriods = periodsPassed
                        )
                    )
                }
            }
        }

        return pendingAllowances.sortedBy { it.dueDate }
    }

    fun getNextAllowanceDate(child: Child, appConfig: AppConfig = AppConfig()): Long? {
        if (child.allowanceAmount <= 0) return null

        val lastAllowance = child.lastAllowanceDate ?: child.allowanceStartDate

        return if (appConfig.allowanceDayOfWeek != null) {
            val cal = Calendar.getInstance()
            cal.timeInMillis = lastAllowance
            cal.set(Calendar.HOUR_OF_DAY, 12)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            cal.set(Calendar.MILLISECOND, 0)
            val daysToNext = (appConfig.allowanceDayOfWeek - cal.get(Calendar.DAY_OF_WEEK) + 7) % 7
            cal.add(Calendar.DAY_OF_YEAR, if (daysToNext == 0) 7 else daysToNext)
            cal.timeInMillis
        } else {
            lastAllowance + TimeUnit.DAYS.toMillis(child.allowanceIntervalDays.toLong())
        }
    }

    fun isPastDue(child: Child, appConfig: AppConfig = AppConfig()): Boolean {
        val nextDate = getNextAllowanceDate(child, appConfig) ?: return false
        return System.currentTimeMillis() >= nextDate
    }

    fun calculateUnpaidAllowances(children: List<Child>, appConfig: AppConfig = AppConfig()): List<UnpaidAllowance> {
        val currentTime = System.currentTimeMillis()
        val unpaidAllowances = mutableListOf<UnpaidAllowance>()

        for (child in children) {
            if (child.allowanceAmount <= 0) continue

            val startDate = if (child.lastProcessedDate != null && child.lastProcessedDate > child.allowanceStartDate) {
                child.lastProcessedDate
            } else {
                child.allowanceStartDate
            }

            if (appConfig.allowanceDayOfWeek != null) {
                val occurrences = targetDayOccurrences(startDate, currentTime, appConfig.allowanceDayOfWeek)
                for (dueDate in occurrences) {
                    unpaidAllowances.add(
                        UnpaidAllowance(
                            childId = child.id,
                            childName = child.name,
                            amount = child.allowanceAmount,
                            dueDate = dueDate
                        )
                    )
                }
            } else {
                val intervalMillis = TimeUnit.DAYS.toMillis(child.allowanceIntervalDays.toLong())
                var nextDueDate = startDate + intervalMillis
                while (nextDueDate <= currentTime) {
                    unpaidAllowances.add(
                        UnpaidAllowance(
                            childId = child.id,
                            childName = child.name,
                            amount = child.allowanceAmount,
                            dueDate = nextDueDate
                        )
                    )
                    nextDueDate += intervalMillis
                }
            }
        }

        return unpaidAllowances.sortedBy { it.dueDate }
    }
}
