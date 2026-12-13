package com.example.linkguard.ui.history

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.linkguard.R
import com.example.linkguard.adapter.ScanAdapter
import com.example.linkguard.data.model.ScanResult
import com.example.linkguard.databinding.FragmentHistoryBinding
import com.example.linkguard.ui.detail.DetailActivity
import com.example.linkguard.utils.Resource
import com.example.linkguard.viewmodel.AuthViewModel
import com.example.linkguard.viewmodel.ScanViewModel
import com.example.linkguard.viewmodel.ViewModelFactory
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar

class HistoryFragment : Fragment() {

    private var _binding: FragmentHistoryBinding? = null
    private val binding get() = _binding!!

    private val authViewModel: AuthViewModel by viewModels { ViewModelFactory(requireContext()) }
    private val scanViewModel: ScanViewModel by viewModels { ViewModelFactory(requireContext()) }

    private lateinit var scanAdapter: ScanAdapter
    private var masterList = listOf<ScanResult>()
    private var currentUserId: String = ""

    private var searchQuery: String = ""
    private var selectedRiskFilter: String = "Semua"

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHistoryBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupRecyclerView()
        setupSearchAndFilters()
        observeViewModels()

        authViewModel.checkCurrentUser()
    }

    private fun setupRecyclerView() {
        scanAdapter = ScanAdapter(
            onItemClick = { scanResult ->
                val intent = Intent(requireContext(), DetailActivity::class.java).apply {
                    putExtra(DetailActivity.EXTRA_SCAN_RESULT, scanResult)
                }
                startActivity(intent)
            },
            onEditClick = { scanResult ->
                showEditNoteDialog(scanResult)
            },
            onDeleteClick = { scanResult ->
                showDeleteConfirmDialog(scanResult)
            }
        )

        binding.rvHistoryScans.layoutManager = LinearLayoutManager(requireContext())
        binding.rvHistoryScans.adapter = scanAdapter
    }

    private fun setupSearchAndFilters() {
        binding.etSearchHistory.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                searchQuery = s?.toString()?.trim()?.lowercase().orEmpty()
                applyFilterAndSearch()
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        binding.chipGroupRiskFilter.setOnCheckedStateChangeListener { _, checkedIds ->
            selectedRiskFilter = when (checkedIds.firstOrNull()) {
                R.id.chipFilterLow -> "Risiko Rendah"
                R.id.chipFilterMed -> "Risiko Sedang"
                R.id.chipFilterHigh -> "Risiko Tinggi"
                else -> "Semua"
            }
            applyFilterAndSearch()
        }
    }

    private fun applyFilterAndSearch() {
        var filtered = masterList

        if (selectedRiskFilter != "Semua") {
            filtered = filtered.filter { it.riskLevel.equals(selectedRiskFilter, ignoreCase = true) }
        }

        if (searchQuery.isNotEmpty()) {
            filtered = filtered.filter {
                it.url.lowercase().contains(searchQuery) || it.domain.lowercase().contains(searchQuery) || it.note.lowercase().contains(searchQuery)
            }
        }

        scanAdapter.submitList(filtered)

        if (filtered.isEmpty()) {
            binding.tvEmptyHistory.setText(
                if (masterList.isEmpty()) R.string.text_empty_history else R.string.text_empty_search
            )
            binding.tvEmptyHistory.visibility = View.VISIBLE
            binding.rvHistoryScans.visibility = View.GONE
        } else {
            binding.tvEmptyHistory.visibility = View.GONE
            binding.rvHistoryScans.visibility = View.VISIBLE
        }
    }

    private fun showEditNoteDialog(scanResult: ScanResult) {
        val dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_edit_note, null)
        val etNote = dialogView.findViewById<EditText>(R.id.etEditNote)
        etNote.setText(scanResult.note)

        MaterialAlertDialogBuilder(requireContext())
            .setTitle(getString(R.string.dialog_edit_title))
            .setView(dialogView)
            .setNegativeButton(getString(R.string.btn_cancel), null)
            .setPositiveButton(getString(R.string.btn_save)) { _, _ ->
                val newNote = etNote.text?.toString()?.trim().orEmpty()
                scanViewModel.updateNote(currentUserId, scanResult.scanId, newNote)
            }
            .show()
    }

    private fun showDeleteConfirmDialog(scanResult: ScanResult) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(getString(R.string.dialog_delete_title))
            .setMessage(getString(R.string.dialog_delete_msg, scanResult.domain))
            .setNegativeButton(getString(R.string.btn_cancel), null)
            .setPositiveButton(getString(R.string.btn_yes_delete)) { _, _ ->
                scanViewModel.deleteScan(currentUserId, scanResult.scanId)
            }
            .show()
    }

    private fun observeViewModels() {
        authViewModel.currentUser.observe(viewLifecycleOwner) { user ->
            if (user != null) {
                currentUserId = user.uid
                scanViewModel.fetchUserScans(currentUserId)
            }
        }

        scanViewModel.userScans.observe(viewLifecycleOwner) { resource ->
            binding.pbLoadingHistory.visibility =
                if (resource is Resource.Loading) View.VISIBLE else View.GONE

            when (resource) {
                is Resource.Loading -> {
                    binding.tvEmptyHistory.visibility = View.GONE
                }
                is Resource.Success -> {
                    masterList = resource.data.orEmpty()
                    applyFilterAndSearch()
                }
                is Resource.Error -> {
                    masterList = resource.data.orEmpty()
                    applyFilterAndSearch()
                    Snackbar.make(
                        binding.root,
                        resource.message ?: getString(R.string.error_load_failed),
                        Snackbar.LENGTH_LONG
                    ).setAction(R.string.btn_retry) {
                        scanViewModel.fetchUserScans(currentUserId)
                    }.show()
                }
            }
        }

        scanViewModel.actionStatus.observe(viewLifecycleOwner) { resource ->
            when (resource) {
                is Resource.Success -> scanViewModel.fetchUserScans(currentUserId)
                is Resource.Error -> Toast.makeText(
                    requireContext(),
                    resource.message ?: getString(R.string.error_save_failed),
                    Toast.LENGTH_LONG
                ).show()
                is Resource.Loading -> { }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (currentUserId.isNotEmpty()) {
            scanViewModel.fetchUserScans(currentUserId)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}