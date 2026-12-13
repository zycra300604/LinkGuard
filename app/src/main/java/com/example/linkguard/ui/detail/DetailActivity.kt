package com.example.linkguard.ui.detail

import android.content.Context
import android.graphics.Typeface
import android.Manifest
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.example.linkguard.R
import com.example.linkguard.data.model.ScanResult
import com.example.linkguard.databinding.ActivityDetailBinding
import com.example.linkguard.utils.NotificationHelper
import com.example.linkguard.utils.Resource
import com.example.linkguard.viewmodel.AuthViewModel
import com.example.linkguard.viewmodel.ScanViewModel
import com.example.linkguard.viewmodel.ViewModelFactory

class DetailActivity : AppCompatActivity() {

    companion object {
        const val EXTRA_SCAN_RESULT = "EXTRA_SCAN_RESULT"
        const val EXTRA_IS_NEW_ANALYSIS = "EXTRA_IS_NEW_ANALYSIS"
    }

    private lateinit var binding: ActivityDetailBinding
    private val authViewModel: AuthViewModel by viewModels { ViewModelFactory(this) }
    private val scanViewModel: ScanViewModel by viewModels { ViewModelFactory(this) }

    private var currentScanResult: ScanResult? = null
    private var isNewAnalysis: Boolean = false
    private var currentUserId: String = ""

    // Notifikasi hanya untuk analisis BARU dan tidak diulang saat layar diputar.
    private var shouldNotify = false

    // Izin POST_NOTIFICATIONS (Android 13+) diminta saat runtime.
    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            val scan = currentScanResult
            if (granted && scan != null) {
                NotificationHelper.showHighRiskAlert(this, scan.url, scan.domain, scan.riskScore)
            } else if (!granted) {
                Toast.makeText(this, getString(R.string.toast_notif_denied), Toast.LENGTH_LONG).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        @Suppress("DEPRECATION")
        currentScanResult = intent.getSerializableExtra(EXTRA_SCAN_RESULT) as? ScanResult
        isNewAnalysis = intent.getBooleanExtra(EXTRA_IS_NEW_ANALYSIS, false)
        shouldNotify = isNewAnalysis && savedInstanceState == null

        if (currentScanResult == null) {
            finish()
            return
        }

        setupToolbar()
        displayAnalysisDetails()
        setupListeners()
        observeViewModels()

        authViewModel.checkCurrentUser()
    }

    private fun setupToolbar() {
        setSupportActionBar(binding.topToolbarDetail)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.setDisplayShowHomeEnabled(true)

        binding.topToolbarDetail.setNavigationOnClickListener {
            finish()
        }
    }

    private fun displayAnalysisDetails() {
        val scan = currentScanResult ?: return

        binding.tvDetailDomain.text = scan.domain
        binding.tvDetailFullUrl.text = scan.url
        binding.tvDetailRiskScore.text = getString(R.string.score_format, scan.riskScore)
        binding.tvDetailRiskBadge.text = scan.riskLevel
        binding.etDetailNote.setText(scan.note)

        when (scan.riskLevel) {
            "Risiko Tinggi" -> {
                binding.tvDetailRiskBadge.setTextColor(ContextCompat.getColor(this, R.color.risk_high))
                binding.tvDetailRiskBadge.setBackgroundColor(ContextCompat.getColor(this, R.color.risk_high_bg))
                binding.cardRiskHeader.strokeColor = ContextCompat.getColor(this, R.color.risk_high)

                if (shouldNotify) {
                    shouldNotify = false
                    notifyHighRisk(scan)
                }
            }
            "Risiko Sedang" -> {
                binding.tvDetailRiskBadge.setTextColor(ContextCompat.getColor(this, R.color.risk_medium))
                binding.tvDetailRiskBadge.setBackgroundColor(ContextCompat.getColor(this, R.color.risk_medium_bg))
                binding.cardRiskHeader.strokeColor = ContextCompat.getColor(this, R.color.risk_medium)
            }
            else -> {
                binding.tvDetailRiskBadge.setTextColor(ContextCompat.getColor(this, R.color.risk_low))
                binding.tvDetailRiskBadge.setBackgroundColor(ContextCompat.getColor(this, R.color.risk_low_bg))
                binding.cardRiskHeader.strokeColor = ContextCompat.getColor(this, R.color.risk_low)
            }
        }

        binding.containerIndicators.removeAllViews()
        if (scan.indicators.isEmpty()) {
            val emptyTv = TextView(this).apply {
                text = getString(R.string.text_no_indicators)
                setTextColor(ContextCompat.getColor(context, R.color.text_secondary_cyber))
                textSize = 14f
                setPadding(0, 12, 0, 12)
            }
            binding.containerIndicators.addView(emptyTv)
        } else {
            for (indicatorText in scan.indicators) {
                val cardView = createIndicatorCardView(this, indicatorText)
                binding.containerIndicators.addView(cardView)
            }
        }
    }

    private fun notifyHighRisk(scan: ScanResult) {
        if (NotificationHelper.hasPermission(this)) {
            NotificationHelper.showHighRiskAlert(this, scan.url, scan.domain, scan.riskScore)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun createIndicatorCardView(context: Context, text: String): View {
        val card = com.google.android.material.card.MaterialCardView(context).apply {
            setCardBackgroundColor(ContextCompat.getColor(context, R.color.card_cyber))
            strokeColor = ContextCompat.getColor(context, R.color.card_stroke_cyber)
            strokeWidth = 1
            radius = 12f
            useCompatPadding = true
        }

        val layout = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 16, 16, 16)
        }

        val parts = text.split(":", limit = 2)
        val titleText = parts.getOrNull(0)?.trim() ?: text
        val descText = parts.getOrNull(1)?.trim() ?: ""

        val tvTitle = TextView(context).apply {
            this.text = "⚠️ $titleText"
            setTextColor(ContextCompat.getColor(context, R.color.risk_medium))
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
        }

        val tvDesc = TextView(context).apply {
            this.text = descText
            setTextColor(ContextCompat.getColor(context, R.color.text_secondary_cyber))
            textSize = 12f
            setPadding(0, 4, 0, 0)
        }

        layout.addView(tvTitle)
        if (descText.isNotEmpty()) {
            layout.addView(tvDesc)
        }
        card.addView(layout)

        return card
    }

    private fun setupListeners() {
        binding.btnSaveScan.setOnClickListener {
            val scan = currentScanResult ?: return@setOnClickListener
            val note = binding.etDetailNote.text?.toString()?.trim().orEmpty()
            val updatedResult = scan.copy(userId = currentUserId, note = note)

            scanViewModel.saveScan(updatedResult)
        }
    }

    private fun observeViewModels() {
        authViewModel.currentUser.observe(this) { user ->
            if (user != null) {
                currentUserId = user.uid
            }
        }

        scanViewModel.saveResult.observe(this) { resource ->
            when (resource) {
                is Resource.Loading -> {
                    binding.btnSaveScan.isEnabled = false
                }
                is Resource.Success -> {
                    binding.btnSaveScan.isEnabled = true
                    Toast.makeText(this, getString(R.string.toast_scan_saved), Toast.LENGTH_SHORT).show()
                    finish()
                }
                is Resource.Error -> {
                    binding.btnSaveScan.isEnabled = true
                    Toast.makeText(
                        this,
                        resource.message ?: getString(R.string.error_save_failed),
                        Toast.LENGTH_LONG
                    ).show()
                    // Data sudah aman di perangkat (akan disinkronkan nanti) -> boleh kembali.
                    if (resource.data != null) finish()
                }
            }
        }
    }
}