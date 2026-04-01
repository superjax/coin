package com.example.balancebuddy.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.balancebuddy.models.*
import com.example.balancebuddy.services.ChildWithBalance
import com.example.balancebuddy.services.DataRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

class MainViewModel(private val repository: DataRepository) : ViewModel() {

    val children: StateFlow<List<Child>> = repository.children
    val transactions: StateFlow<List<Transaction>> = repository.transactions
    val appConfig: StateFlow<AppConfig> = repository.appConfig
    val isLoading: StateFlow<Boolean> = repository.isLoading

    private val _childrenWithBalances = MutableStateFlow<List<ChildWithBalance>>(emptyList())
    val childrenWithBalances: StateFlow<List<ChildWithBalance>> = _childrenWithBalances

    private val _pendingAllowances = MutableStateFlow<List<PendingAllowance>>(emptyList())
    val pendingAllowances: StateFlow<List<PendingAllowance>> = _pendingAllowances

    suspend fun initialize(): Boolean {
        val success = repository.initialize()
        if (success) {
            updateDerivedData()
        }
        return success
    }

    fun refreshData() {
        viewModelScope.launch {
            repository.refreshData()
            updateDerivedData()
        }
    }

    private fun updateDerivedData() {
        _childrenWithBalances.value = repository.getChildrenWithBalances()
        _pendingAllowances.value = repository.getPendingAllowances()
    }

    fun addChild(name: String, allowanceAmount: Double, intervalDays: Int) {
        viewModelScope.launch {
            val child = Child(
                id = java.util.UUID.randomUUID().toString(),
                name = name,
                allowanceAmount = allowanceAmount,
                allowanceIntervalDays = intervalDays,
                allowanceStartDate = System.currentTimeMillis()
            )
            repository.addChild(child)
            updateDerivedData()
        }
    }

    fun updateChild(child: Child) {
        viewModelScope.launch {
            repository.updateChild(child)
            updateDerivedData()
        }
    }

    fun addTransaction(childId: String, type: TransactionType, amount: Double, description: String, category: String, date: Long = System.currentTimeMillis(), tithingExempt: Boolean = false) {
        viewModelScope.launch {
            val transaction = Transaction(
                id = java.util.UUID.randomUUID().toString(),
                childId = childId,
                type = type,
                amount = amount,
                description = description,
                date = date,
                category = category,
                tithingExempt = tithingExempt
            )
            repository.addTransaction(transaction)
            updateDerivedData()
        }
    }

    fun updateTransaction(transaction: Transaction) {
        viewModelScope.launch {
            repository.updateTransaction(transaction)
            updateDerivedData()
        }
    }

    fun deleteTransaction(transactionId: String) {
        viewModelScope.launch {
            repository.deleteTransaction(transactionId)
            updateDerivedData()
        }
    }

    fun approvePendingAllowance(pending: PendingAllowance) {
        viewModelScope.launch {
            repository.approvePendingAllowance(pending)
            updateDerivedData()
        }
    }

    fun updateDonationPercentage(percentage: Double) {
        viewModelScope.launch {
            repository.updateAppConfig(appConfig.value.copy(donationPercentage = percentage))
        }
    }

    fun updateAllowanceDayOfWeek(dayOfWeek: Int?) {
        viewModelScope.launch {
            repository.updateAppConfig(appConfig.value.copy(allowanceDayOfWeek = dayOfWeek))
            updateDerivedData()
        }
    }

    fun getUnpaidAllowances(): List<UnpaidAllowance> {
        return repository.getUnpaidAllowances()
    }

    fun processUnpaidAllowances(unpaidAllowances: List<UnpaidAllowance>) {
        viewModelScope.launch {
            repository.processUnpaidAllowances(unpaidAllowances)
            updateDerivedData()
        }
    }

    fun openSpreadsheet(context: Context) {
        repository.getSpreadsheetUrl()?.let { url ->
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            context.startActivity(intent)
        }
    }

    class Factory(private val repository: DataRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
                return MainViewModel(repository) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }
}
