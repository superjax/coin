package com.example.balancebuddy

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.CheckBox
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.balancebuddy.databinding.DialogUnpaidAllowancesBinding
import com.example.balancebuddy.databinding.FragmentChildDetailBinding
import com.example.balancebuddy.models.Child
import com.example.balancebuddy.models.Transaction
import com.example.balancebuddy.models.TransactionType
import com.example.balancebuddy.ui.MainViewModel
import com.example.balancebuddy.ui.TransactionsAdapter
import com.example.balancebuddy.ui.UnpaidAllowancesAdapter
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.util.*

class ChildDetailFragment : Fragment() {

    private var _binding: FragmentChildDetailBinding? = null
    private val binding get() = _binding!!
    private val viewModel: MainViewModel by activityViewModels()
    private lateinit var adapter: TransactionsAdapter
    private val currencyFormat = NumberFormat.getCurrencyInstance(Locale.US)

    private var childId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        childId = arguments?.getString("childId")
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentChildDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupRecyclerView()
        observeData()
        checkForUnpaidAllowances()

        binding.addTransactionFab.setOnClickListener {
            showAddTransactionDialog()
        }

        binding.menuButton.setOnClickListener {
            showChildOptionsMenu()
        }

        // Hide the main activity FAB
        (requireActivity() as? MainActivity)?.findViewById<View>(R.id.fab)?.visibility = View.GONE
    }

    private fun setupRecyclerView() {
        adapter = TransactionsAdapter(onTransactionClick = { transaction ->
            showTransactionOptionsDialog(transaction)
        })
        binding.transactionsRecyclerView.layoutManager = LinearLayoutManager(context)
        binding.transactionsRecyclerView.adapter = adapter
    }

    private fun observeData() {
        val currentChildId = childId ?: return

        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.childrenWithBalances.collect { children ->
                val childWithBalance = children.find { it.child.id == currentChildId }
                childWithBalance?.let { cwb ->
                    binding.childNameText.text = cwb.child.name
                    binding.balanceText.text = currencyFormat.format(cwb.balance)
                    binding.incomeSinceDonationText.text =
                        "Income since last donation: ${currencyFormat.format(cwb.incomeSinceLastDonation)}"

                    val intervalText = when (cwb.child.allowanceIntervalDays) {
                        7 -> "weekly"
                        14 -> "bi-weekly"
                        30 -> "monthly"
                        else -> "every ${cwb.child.allowanceIntervalDays} days"
                    }
                    binding.allowanceInfoText.text =
                        "Allowance: ${currencyFormat.format(cwb.child.allowanceAmount)} $intervalText"
                }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.transactions.collect { allTransactions ->
                val childTransactions = allTransactions.filter { it.childId == currentChildId }
                if (childTransactions.isEmpty()) {
                    binding.emptyView.visibility = View.VISIBLE
                    binding.transactionsRecyclerView.visibility = View.GONE
                } else {
                    binding.emptyView.visibility = View.GONE
                    binding.transactionsRecyclerView.visibility = View.VISIBLE
                    adapter.updateData(childTransactions)
                }
            }
        }
    }

    private fun showAddTransactionDialog() {
        val currentChildId = childId ?: return
        val dialogView = layoutInflater.inflate(R.layout.dialog_add_transaction, null)

        val typeInput = dialogView.findViewById<AutoCompleteTextView>(R.id.transactionTypeInput)
        val amountInput = dialogView.findViewById<TextInputEditText>(R.id.transactionAmountInput)
        val descriptionInput = dialogView.findViewById<TextInputEditText>(R.id.transactionDescriptionInput)
        val dateInput = dialogView.findViewById<TextInputEditText>(R.id.transactionDateInput)
        val tithingExemptCheckbox = dialogView.findViewById<CheckBox>(R.id.tithingExemptCheckbox)

        // Setup dropdown for transaction type
        val types = arrayOf("Income", "Expense", "Donation")
        val typeAdapter = ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, types)
        typeInput.setAdapter(typeAdapter)
        typeInput.setText("Income", false)
        tithingExemptCheckbox.visibility = View.VISIBLE

        typeInput.setOnItemClickListener { _, _, _, _ ->
            tithingExemptCheckbox.visibility =
                if (typeInput.text.toString() == "Income") View.VISIBLE else View.GONE
            if (tithingExemptCheckbox.visibility == View.GONE) tithingExemptCheckbox.isChecked = false
        }

        // Set child name in label
        val childName = viewModel.childrenWithBalances.value.find { it.child.id == currentChildId }?.child?.name
        dialogView.findViewById<android.widget.TextView>(R.id.childNameLabel)?.text =
            "Transaction for: $childName"

        // Setup date picker
        val calendar = Calendar.getInstance()
        var selectedDateMillis = calendar.timeInMillis
        val dateFormat = java.text.SimpleDateFormat("MMM dd, yyyy", Locale.US)
        dateInput.setText(dateFormat.format(Date(selectedDateMillis)))

        dateInput.setOnClickListener {
            val datePicker = android.app.DatePickerDialog(
                requireContext(),
                { _, year, month, dayOfMonth ->
                    calendar.set(year, month, dayOfMonth)
                    selectedDateMillis = calendar.timeInMillis
                    dateInput.setText(dateFormat.format(Date(selectedDateMillis)))
                },
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
            )
            datePicker.show()
        }

        val amountLayout = amountInput.parent.parent as com.google.android.material.textfield.TextInputLayout
        val descriptionLayout = descriptionInput.parent.parent as com.google.android.material.textfield.TextInputLayout

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle("Add Transaction")
            .setView(dialogView)
            .setPositiveButton("Add", null)
            .setNegativeButton("Cancel", null)
            .create()

        dialog.setOnShowListener {
            val addButton = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            addButton.setOnClickListener {
                // Clear previous errors
                amountLayout.error = null
                descriptionLayout.error = null

                val typeText = typeInput.text.toString()
                val type = when (typeText) {
                    "Income" -> TransactionType.INCOME
                    "Expense" -> TransactionType.EXPENSE
                    "Donation" -> TransactionType.DONATION
                    else -> TransactionType.INCOME
                }

                val amountText = amountInput.text.toString().trim()
                val description = descriptionInput.text.toString().trim()

                var hasError = false

                // Validate amount
                val amount = amountText.toDoubleOrNull()
                if (amountText.isBlank()) {
                    amountLayout.error = "Amount is required"
                    hasError = true
                } else if (amount == null || amount <= 0) {
                    amountLayout.error = "Please enter a valid amount greater than 0"
                    hasError = true
                }

                // Validate description
                if (description.isBlank()) {
                    descriptionLayout.error = "Description is required"
                    hasError = true
                }

                if (!hasError) {
                    viewModel.addTransaction(
                        childId = currentChildId,
                        type = type,
                        amount = amount ?: 0.0,
                        description = description,
                        category = typeText,
                        date = selectedDateMillis,
                        tithingExempt = tithingExemptCheckbox.isChecked
                    )
                    dialog.dismiss()
                }
            }
        }

        dialog.show()
    }

    private fun showTransactionOptionsDialog(transaction: Transaction) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Transaction Options")
            .setItems(arrayOf("Edit", "Delete")) { _, which ->
                when (which) {
                    0 -> showEditTransactionDialog(transaction)
                    1 -> showDeleteConfirmationDialog(transaction)
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showEditTransactionDialog(transaction: Transaction) {
        val dialogView = layoutInflater.inflate(R.layout.dialog_add_transaction, null)

        val typeInput = dialogView.findViewById<AutoCompleteTextView>(R.id.transactionTypeInput)
        val amountInput = dialogView.findViewById<TextInputEditText>(R.id.transactionAmountInput)
        val descriptionInput = dialogView.findViewById<TextInputEditText>(R.id.transactionDescriptionInput)
        val dateInput = dialogView.findViewById<TextInputEditText>(R.id.transactionDateInput)
        val tithingExemptCheckbox = dialogView.findViewById<CheckBox>(R.id.tithingExemptCheckbox)

        // Setup dropdown for transaction type
        val types = arrayOf("Income", "Expense", "Donation")
        val typeAdapter = ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, types)
        typeInput.setAdapter(typeAdapter)

        // Pre-fill with existing transaction data
        val typeText = when (transaction.type) {
            TransactionType.INCOME -> "Income"
            TransactionType.EXPENSE -> "Expense"
            TransactionType.DONATION -> "Donation"
        }
        typeInput.setText(typeText, false)
        amountInput.setText(transaction.amount.toString())
        descriptionInput.setText(transaction.description)

        tithingExemptCheckbox.visibility =
            if (transaction.type == TransactionType.INCOME) View.VISIBLE else View.GONE
        tithingExemptCheckbox.isChecked = transaction.tithingExempt

        typeInput.setOnItemClickListener { _, _, _, _ ->
            tithingExemptCheckbox.visibility =
                if (typeInput.text.toString() == "Income") View.VISIBLE else View.GONE
            if (tithingExemptCheckbox.visibility == View.GONE) tithingExemptCheckbox.isChecked = false
        }

        // Set child name in label
        val childName = viewModel.childrenWithBalances.value.find { it.child.id == transaction.childId }?.child?.name
        dialogView.findViewById<android.widget.TextView>(R.id.childNameLabel)?.text =
            "Edit Transaction for: $childName"

        // Setup date picker
        val calendar = Calendar.getInstance()
        calendar.timeInMillis = transaction.date
        var selectedDateMillis = transaction.date
        val dateFormat = java.text.SimpleDateFormat("MMM dd, yyyy", Locale.US)
        dateInput.setText(dateFormat.format(Date(selectedDateMillis)))

        dateInput.setOnClickListener {
            val datePicker = android.app.DatePickerDialog(
                requireContext(),
                { _, year, month, dayOfMonth ->
                    calendar.set(year, month, dayOfMonth)
                    selectedDateMillis = calendar.timeInMillis
                    dateInput.setText(dateFormat.format(Date(selectedDateMillis)))
                },
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
            )
            datePicker.show()
        }

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Edit Transaction")
            .setView(dialogView)
            .setPositiveButton("Save") { _, _ ->
                val newTypeText = typeInput.text.toString()
                val newType = when (newTypeText) {
                    "Income" -> TransactionType.INCOME
                    "Expense" -> TransactionType.EXPENSE
                    "Donation" -> TransactionType.DONATION
                    else -> TransactionType.INCOME
                }

                val newAmount = amountInput.text.toString().toDoubleOrNull() ?: 0.0
                val newDescription = descriptionInput.text.toString()

                if (newAmount > 0 && newDescription.isNotBlank()) {
                    val updatedTransaction = transaction.copy(
                        type = newType,
                        amount = newAmount,
                        description = newDescription,
                        category = newTypeText,
                        date = selectedDateMillis,
                        tithingExempt = tithingExemptCheckbox.isChecked
                    )
                    viewModel.updateTransaction(updatedTransaction)
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showDeleteConfirmationDialog(transaction: Transaction) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Delete Transaction")
            .setMessage("Are you sure you want to delete this transaction?\n\n${transaction.description}\n${currencyFormat.format(transaction.amount)}")
            .setPositiveButton("Delete") { _, _ ->
                viewModel.deleteTransaction(transaction.id)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun checkForUnpaidAllowances() {
        val currentChildId = childId ?: return
        val allUnpaidAllowances = viewModel.getUnpaidAllowances()

        // Filter to only this child's unpaid allowances
        val childUnpaidAllowances = allUnpaidAllowances.filter { it.childId == currentChildId }

        if (childUnpaidAllowances.isNotEmpty()) {
            showUnpaidAllowancesDialog(childUnpaidAllowances)
        }
    }

    private fun showUnpaidAllowancesDialog(unpaidAllowances: List<com.example.balancebuddy.models.UnpaidAllowance>) {
        val dialogBinding = DialogUnpaidAllowancesBinding.inflate(layoutInflater)

        val adapter = UnpaidAllowancesAdapter(unpaidAllowances)
        dialogBinding.unpaidAllowancesRecyclerView.layoutManager = LinearLayoutManager(requireContext())
        dialogBinding.unpaidAllowancesRecyclerView.adapter = adapter

        AlertDialog.Builder(requireContext())
            .setView(dialogBinding.root)
            .setPositiveButton("Apply") { _, _ ->
                viewModel.processUnpaidAllowances(unpaidAllowances)
                viewModel.refreshData()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showChildOptionsMenu() {
        val currentChildId = childId ?: return

        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Child Options")
            .setItems(arrayOf("Adjust Allowance")) { _, which ->
                when (which) {
                    0 -> showAdjustAllowanceDialog()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showAdjustAllowanceDialog() {
        val currentChildId = childId ?: return
        val child = viewModel.childrenWithBalances.value.find { it.child.id == currentChildId }?.child ?: return

        val dialogView = layoutInflater.inflate(R.layout.dialog_adjust_allowance, null)

        val amountInput = dialogView.findViewById<TextInputEditText>(R.id.allowanceAmountInput)
        val frequencyInput = dialogView.findViewById<AutoCompleteTextView>(R.id.allowanceFrequencyInput)

        // Setup dropdown for frequency
        val frequencies = mapOf(
            "Weekly" to 7,
            "Bi-weekly" to 14,
            "Monthly" to 30
        )
        val frequencyAdapter = ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, frequencies.keys.toList())
        frequencyInput.setAdapter(frequencyAdapter)

        // Pre-fill with current values
        amountInput.setText(child.allowanceAmount.toString())
        val currentFrequency = when (child.allowanceIntervalDays) {
            7 -> "Weekly"
            14 -> "Bi-weekly"
            30 -> "Monthly"
            else -> "Weekly"
        }
        frequencyInput.setText(currentFrequency, false)

        val amountLayout = amountInput.parent.parent as com.google.android.material.textfield.TextInputLayout

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle("Adjust Allowance")
            .setView(dialogView)
            .setPositiveButton("Save", null)
            .setNegativeButton("Cancel", null)
            .create()

        dialog.setOnShowListener {
            val saveButton = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            saveButton.setOnClickListener {
                // Clear previous errors
                amountLayout.error = null

                val amountText = amountInput.text.toString().trim()
                val selectedFrequency = frequencyInput.text.toString()

                var hasError = false

                // Validate amount
                val amount = amountText.toDoubleOrNull()
                if (amountText.isBlank()) {
                    amountLayout.error = "Amount is required"
                    hasError = true
                } else if (amount == null || amount < 0) {
                    amountLayout.error = "Please enter a valid amount"
                    hasError = true
                }

                if (!hasError) {
                    val intervalDays = frequencies[selectedFrequency] ?: 7
                    val updatedChild = child.copy(
                        allowanceAmount = amount ?: 0.0,
                        allowanceIntervalDays = intervalDays
                    )
                    viewModel.updateChild(updatedChild)
                    dialog.dismiss()
                }
            }
        }

        dialog.show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        // Show the main activity FAB again when leaving
        (requireActivity() as? MainActivity)?.findViewById<View>(R.id.fab)?.visibility = View.VISIBLE
        _binding = null
    }

    companion object {
        fun newInstance(childId: String): ChildDetailFragment {
            val fragment = ChildDetailFragment()
            val args = Bundle()
            args.putString("childId", childId)
            fragment.arguments = args
            return fragment
        }
    }
}
