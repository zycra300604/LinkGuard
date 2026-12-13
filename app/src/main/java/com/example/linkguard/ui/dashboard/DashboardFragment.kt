package com.example.linkguard.ui.dashboard

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.linkguard.R
import com.example.linkguard.adapter.ScanAdapter
import com.example.linkguard.analyzer.UrlAnalyzer
import com.example.linkguard.data.model.ScanResult
import com.example.linkguard.databinding.FragmentDashboardBinding
import com.example.linkguard.ui.detail.DetailActivity
import com.example.linkguard.utils.Resource
import com.example.linkguard.viewmodel.AuthViewModel
import com.example.linkguard.viewmodel.ScanViewModel
import com.example.linkguard.viewmodel.ViewModelFactory
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar

class DashboardFragment : Fragment() {

    private var _binding: FragmentDashboardBinding? = null
    private val binding get() = _binding!!

    private val authViewModel: AuthViewModel by viewModels { ViewModelFactory(requireContext()) }
    private val scanViewModel: ScanViewModel by viewModels { ViewModelFactory(requireContext()) }

    private lateinit var scanAdapter: ScanAdapter
    private var currentUserId: String = ""

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDashboardBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupRecyclerView()
        setupListeners()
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
                val intent = Intent(requireContext(), DetailActivity::class.java).apply {
                    putExtra(DetailActivity.EXTRA_SCAN_RESULT, scanResult)
                }
                startActivity(intent)
            },
            onDeleteClick = { scanResult ->
                MaterialAlertDialogBuilder(requireContext())
                    .setTitle(getString(R.string.dialog_delete_title))
                    .setMessage(getString(R.string.dialog_delete_msg, scanResult.domain))
                    .setNegativeButton(getString(R.string.btn_cancel), null)
                    .setPositiveButton(getString(R.string.btn_yes_delete)) { _, _ ->
                        scanViewModel.deleteScan(currentUserId, scanResult.scanId)
                    }
                    .show()
            }
        )

        binding.rvRecentScans.layoutManager = LinearLayoutManager(requireContext())
        binding.rvRecentScans.adapter = scanAdapter
    }

    private fun setupListeners() {
        binding.btnAnalyzeUrl.setOnClickListener {
            val inputUrl = binding.etUrlInput.text?.toString()?.trim().orEmpty()
            if (inputUrl.isEmpty()) {
                binding.tilUrlInput.error = getString(R.string.error_url_required)
                return@setOnClickListener
            }

            binding.tilUrlInput.error = null
            val output = UrlAnalyzer.analyze(inputUrl)

            if (!output.isValidUrl) {
                Toast.makeText(requireContext(), getString(R.string.error_url_invalid), Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val scanResult = ScanResult(
                scanId = "scan_${System.currentTimeMillis()}",
                userId = currentUserId,
                url = output.normalizedUrl,
                domain = output.domain,
                riskScore = output.riskScore,
                riskLevel = output.riskLevel,
                indicators = output.indicators.map { "${it.title}: ${it.description}" },
                createdAt = System.currentTimeMillis()
            )

            val intent = Intent(requireContext(), DetailActivity::class.java).apply {
                putExtra(DetailActivity.EXTRA_SCAN_RESULT, scanResult)
                putExtra(DetailActivity.EXTRA_IS_NEW_ANALYSIS, true)
            }
            startActivity(intent)
        }
    }

    private fun observeViewModels() {
        authViewModel.currentUser.observe(viewLifecycleOwner) { user ->
            if (user != null) {
                currentUserId = user.uid
                binding.tvUserGreeting.text = getString(R.string.greeting_user, user.name)
                scanViewModel.fetchUserScans(currentUserId)
            }
        }

        scanViewModel.userScans.observe(viewLifecycleOwner) { resource ->
            binding.pbLoadingRecent.visibility =
                if (resource is Resource.Loading) View.VISIBLE else View.GONE

            when (resource) {
                is Resource.Loading -> {
                    binding.tvEmptyRecent.visibility = View.GONE
                }
                is Resource.Success -> renderScans(resource.data.orEmpty())
                is Resource.Error -> {
                    // Error state: tampilkan data lokal (jika ada) + pesan yang jelas + tombol coba lagi.
                    renderScans(resource.data.orEmpty())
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
                is Resource.Success -> {
                    Toast.makeText(requireContext(), getString(R.string.toast_scan_deleted), Toast.LENGTH_SHORT).show()
                    scanViewModel.fetchUserScans(currentUserId)
                }
                is Resource.Error -> Toast.makeText(
                    requireContext(),
                    resource.message ?: getString(R.string.error_save_failed),
                    Toast.LENGTH_LONG
                ).show()
                is Resource.Loading -> { }
            }
        }
    }

    private fun renderScans(list: List<ScanResult>) {
        scanAdapter.submitList(list.take(5))

        binding.tvStatTotalCount.text = list.size.toString()
        binding.tvStatLowCount.text = list.count { it.riskLevel == "Risiko Rendah" }.toString()
        binding.tvStatMedCount.text = list.count { it.riskLevel == "Risiko Sedang" }.toString()
        binding.tvStatHighCount.text = list.count { it.riskLevel == "Risiko Tinggi" }.toString()

        if (list.isEmpty()) {
            binding.tvEmptyRecent.visibility = View.VISIBLE
            binding.rvRecentScans.visibility = View.GONE
        } else {
            binding.tvEmptyRecent.visibility = View.GONE
            binding.rvRecentScans.visibility = View.VISIBLE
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