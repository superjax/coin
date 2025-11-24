package com.example.balancebuddy

import android.os.Bundle
import androidx.fragment.app.Fragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.balancebuddy.databinding.FragmentSecondBinding
import com.example.balancebuddy.ui.MainViewModel
import com.example.balancebuddy.ui.PendingAllowancesAdapter
import com.example.balancebuddy.services.DataRepository
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

class SecondFragment : Fragment() {

    private var _binding: FragmentSecondBinding? = null
    private val binding get() = _binding!!
    private val viewModel: MainViewModel by activityViewModels {
        MainViewModel.Factory(DataRepository(requireContext()))
    }
    private lateinit var adapter: PendingAllowancesAdapter

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSecondBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupRecyclerView()
        observeData()

        binding.approveAllButton.setOnClickListener {
            approveAll()
        }
    }

    private fun setupRecyclerView() {
        adapter = PendingAllowancesAdapter(onApprove = { pending ->
            viewModel.approvePendingAllowance(pending)
            Snackbar.make(binding.root, "Allowance approved for ${pending.childName}", Snackbar.LENGTH_SHORT).show()
        })
        binding.pendingAllowancesRecyclerView.layoutManager = LinearLayoutManager(context)
        binding.pendingAllowancesRecyclerView.adapter = adapter
    }

    private fun observeData() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.pendingAllowances.collect { pending ->
                if (pending.isEmpty()) {
                    binding.emptyView.visibility = View.VISIBLE
                    binding.pendingAllowancesRecyclerView.visibility = View.GONE
                    binding.approveAllButton.visibility = View.GONE
                } else {
                    binding.emptyView.visibility = View.GONE
                    binding.pendingAllowancesRecyclerView.visibility = View.VISIBLE
                    binding.approveAllButton.visibility = View.VISIBLE
                    adapter.updateData(pending)
                }
            }
        }
    }

    private fun approveAll() {
        viewLifecycleOwner.lifecycleScope.launch {
            val pending = viewModel.pendingAllowances.value
            pending.forEach { allowance ->
                viewModel.approvePendingAllowance(allowance)
            }
            Snackbar.make(binding.root, "All allowances approved", Snackbar.LENGTH_SHORT).show()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
