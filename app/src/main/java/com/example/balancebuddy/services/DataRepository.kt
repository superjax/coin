package com.example.balancebuddy.services

import android.content.Context
import com.example.balancebuddy.models.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class DataRepository(context: Context) {
    private val sheetsService = GoogleSheetsService(context)
    private val allowanceService = AllowanceService()

    private val _children = MutableStateFlow<List<Child>>(emptyList())
    val children: StateFlow<List<Child>> = _children

    private val _transactions = MutableStateFlow<List<Transaction>>(emptyList())
    val transactions: StateFlow<List<Transaction>> = _transactions

    private val _appConfig = MutableStateFlow(AppConfig())
    val appConfig: StateFlow<AppConfig> = _appConfig

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    suspend fun initialize(): Boolean {
        _isLoading.value = true
        val success = sheetsService.initialize()
        if (success) {
            refreshData()
        }
        _isLoading.value = false
        return success
    }

    suspend fun refreshData() {
        _isLoading.value = true
        _children.value = sheetsService.getChildren()
        _transactions.value = sheetsService.getTransactions()
        _appConfig.value = sheetsService.getAppConfig()
        _isLoading.value = false
    }

    fun getChildrenWithBalances(): List<ChildWithBalance> {
        val txns = _transactions.value
        return _children.value.map { child ->
            ChildWithBalance(
                child = child,
                balance = child.calculateBalance(txns),
                incomeSinceLastDonation = child.calculateIncomeSinceLastDonation(txns)
            )
        }
    }

    fun getPendingAllowances(): List<PendingAllowance> {
        return allowanceService.calculatePendingAllowances(_children.value, _appConfig.value)
    }

    suspend fun addChild(child: Child) {
        sheetsService.addChild(child)
        refreshData()
    }

    suspend fun updateChild(child: Child) {
        sheetsService.updateChild(child)
        refreshData()
    }

    suspend fun addTransaction(transaction: Transaction) {
        sheetsService.addTransaction(transaction)
        refreshData()
    }

    suspend fun updateTransaction(transaction: Transaction) {
        sheetsService.updateTransaction(transaction)
        refreshData()
    }

    suspend fun deleteTransaction(transactionId: String) {
        sheetsService.deleteTransaction(transactionId)
        refreshData()
    }

    suspend fun updateAppConfig(config: AppConfig) {
        sheetsService.updateAppConfig(config)
        refreshData()
    }

    suspend fun approvePendingAllowance(pending: PendingAllowance) {
        // Create transaction
        val transaction = Transaction(
            id = java.util.UUID.randomUUID().toString(),
            childId = pending.childId,
            type = TransactionType.INCOME,
            amount = pending.amount,
            description = "Allowance (${pending.numberOfPeriods} period${if (pending.numberOfPeriods > 1) "s" else ""})",
            date = System.currentTimeMillis(),
            category = "Allowance"
        )
        addTransaction(transaction)

        // Update child's last allowance date to the due date that was just covered
        val child = _children.value.find { it.id == pending.childId } ?: return
        val updatedChild = child.copy(lastAllowanceDate = pending.dueDate)
        updateChild(updatedChild)
    }

    fun getSpreadsheetUrl(): String? {
        return sheetsService.getSpreadsheetUrl()
    }

    fun getUnpaidAllowances(): List<UnpaidAllowance> {
        return allowanceService.calculateUnpaidAllowances(_children.value, _appConfig.value)
    }

    suspend fun processUnpaidAllowances(unpaidAllowances: List<UnpaidAllowance>) {
        // Create transactions for each checked allowance
        val checkedAllowances = unpaidAllowances.filter { it.isChecked }

        for (allowance in checkedAllowances) {
            val transaction = Transaction(
                id = java.util.UUID.randomUUID().toString(),
                childId = allowance.childId,
                type = TransactionType.INCOME,
                amount = allowance.amount,
                description = "Allowance",
                date = allowance.dueDate,
                category = "Allowance"
            )
            sheetsService.addTransaction(transaction)
        }

        // Update lastProcessedDate for ALL children that had unpaid allowances
        // This ensures that even if nothing was checked, we don't show the same dialog again
        val currentTime = System.currentTimeMillis()
        val childrenToUpdate = unpaidAllowances.map { it.childId }.toSet()

        for (childId in childrenToUpdate) {
            val child = _children.value.find { it.id == childId }
            if (child != null) {
                val updatedChild = child.copy(lastProcessedDate = currentTime)
                sheetsService.updateChild(updatedChild)
            }
        }

        // Refresh data
        refreshData()
    }
}

data class ChildWithBalance(
    val child: Child,
    val balance: Double,
    val incomeSinceLastDonation: Double
)
