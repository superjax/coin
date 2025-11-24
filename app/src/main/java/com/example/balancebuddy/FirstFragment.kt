package com.example.balancebuddy

import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.balancebuddy.databinding.DialogUnpaidAllowancesBinding
import com.example.balancebuddy.databinding.FragmentFirstBinding
import com.example.balancebuddy.ui.ChildrenAdapter
import com.example.balancebuddy.ui.MainViewModel
import com.example.balancebuddy.ui.UnpaidAllowancesAdapter
import com.example.balancebuddy.services.DataRepository
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.launch

class FirstFragment : Fragment() {

    private var _binding: FragmentFirstBinding? = null
    private val binding get() = _binding!!
    private val viewModel: MainViewModel by activityViewModels {
        MainViewModel.Factory(DataRepository(requireContext()))
    }
    private lateinit var adapter: ChildrenAdapter

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentFirstBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupRecyclerView()
        observeData()

        binding.reviewButton.setOnClickListener {
            showUnpaidAllowancesDialog()
        }

        setupFab()
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshData()
        setupFab()
    }

    private fun setupFab() {
        // Update FAB in MainActivity to add children
        val activity = requireActivity() as? MainActivity
        activity?.let { mainActivity ->
            val fab = mainActivity.findViewById<com.google.android.material.floatingactionbutton.FloatingActionButton>(R.id.fab)
            fab?.setOnClickListener {
                showAddChildDialog()
            }
        }
    }

    private fun setupRecyclerView() {
        adapter = ChildrenAdapter(onChildClick = { childWithBalance ->
            val bundle = Bundle().apply {
                putString("childId", childWithBalance.child.id)
            }
            findNavController().navigate(R.id.action_FirstFragment_to_ChildDetailFragment, bundle)
        })
        binding.childrenRecyclerView.layoutManager = LinearLayoutManager(context)
        binding.childrenRecyclerView.adapter = adapter
    }

    private fun observeData() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.childrenWithBalances.collect { children ->
                if (children.isEmpty()) {
                    binding.emptyView.visibility = View.VISIBLE
                    binding.childrenRecyclerView.visibility = View.GONE
                } else {
                    binding.emptyView.visibility = View.GONE
                    binding.childrenRecyclerView.visibility = View.VISIBLE
                }
                // Update adapter with unpaid allowances
                val unpaidAllowances = viewModel.getUnpaidAllowances()
                adapter.updateData(children, unpaidAllowances)

                // Update banner
                if (unpaidAllowances.isNotEmpty()) {
                    binding.pendingAllowancesBanner.visibility = View.VISIBLE
                    binding.pendingAllowancesText.text = "${unpaidAllowances.size} pending allowance${if (unpaidAllowances.size > 1) "s" else ""}"
                } else {
                    binding.pendingAllowancesBanner.visibility = View.GONE
                }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.isLoading.collect { isLoading ->
                binding.progressBar.visibility = if (isLoading) View.VISIBLE else View.GONE
            }
        }
    }

    private fun showUnpaidAllowancesDialog() {
        val unpaidAllowances = viewModel.getUnpaidAllowances()
        if (unpaidAllowances.isEmpty()) {
            return
        }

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

    private fun showAddChildDialog() {
        try {
            val dialogView = layoutInflater.inflate(R.layout.dialog_add_child, null)
            val nameInput = dialogView.findViewById<TextInputEditText>(R.id.childNameInput)
            val allowanceInput = dialogView.findViewById<TextInputEditText>(R.id.allowanceInput)
            val intervalInput = dialogView.findViewById<TextInputEditText>(R.id.intervalInput)

            MaterialAlertDialogBuilder(requireContext())
                .setTitle("Add Child")
                .setView(dialogView)
                .setPositiveButton("Add") { _, _ ->
                    val name = nameInput.text.toString()
                    val allowance = allowanceInput.text.toString().toDoubleOrNull() ?: 0.0
                    val interval = intervalInput.text.toString().toIntOrNull() ?: 7

                    if (name.isNotBlank()) {
                        viewModel.addChild(name, allowance, interval)
                    }
                }
                .setNegativeButton("Cancel", null)
                .show()
        } catch (e: Exception) {
            com.google.android.material.snackbar.Snackbar.make(
                binding.root,
                "Error showing dialog: ${e.message}",
                com.google.android.material.snackbar.Snackbar.LENGTH_LONG
            ).show()
            e.printStackTrace()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
