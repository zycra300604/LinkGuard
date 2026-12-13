package com.example.linkguard.data.model

import java.io.Serializable

data class ScanHistory(
    val scanId: String = "",
    val userId: String = "",
    val url: String = "",
    val domain: String = "",
    val riskScore: Int = 0,
    val riskLevel: String = "Risiko Rendah",
    val indicators: List<String> = emptyList(),
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
) : Serializable