package com.example.linkguard.analyzer

import java.net.URI
import java.util.Locale
import java.util.regex.Pattern

data class IndicatorResult(
    val title: String,
    val points: Int,
    val description: String
)

data class AnalysisOutput(
    val rawUrl: String,
    val normalizedUrl: String,
    val domain: String,
    val riskScore: Int,
    val riskLevel: String,
    val indicators: List<IndicatorResult>,
    val isValidUrl: Boolean
)

object UrlAnalyzer {

    private val IP_ADDRESS_PATTERN = Pattern.compile(
        "^([01]?\\d\\d?|2[0-4]\\d|25[0-5])\\." +
                "([01]?\\d\\d?|2[0-4]\\d|25[0-5])\\." +
                "([01]?\\d\\d?|2[0-4]\\d|25[0-5])\\." +
                "([01]?\\d\\d?|2[0-4]\\d|25[0-5])$"
    )

    private val SUSPICIOUS_KEYWORDS = listOf(
        "login", "verify", "password", "account", "bank", "update", "secure",
        "paypal", "claim", "free", "prize", "gift", "billing", "support",
        "token", "wallet", "signin", "auth", "credential", "suspend", "confirm"
    )

    fun analyze(inputUrl: String): AnalysisOutput {
        val trimmed = inputUrl.trim()
        if (trimmed.isEmpty()) {
            return createInvalidOutput(inputUrl, "URL tidak boleh kosong.")
        }

        val normalized = normalizeUrl(trimmed)
        val uri: URI
        try {
            uri = URI(normalized)
        } catch (_: Exception) {
            return createInvalidOutput(inputUrl, "Format URL tidak valid.")
        }

        val host = uri.host?.lowercase(Locale.ROOT) ?: ""
        if (host.isEmpty()) {
            return createInvalidOutput(inputUrl, "Domain tidak ditemukan pada URL.")
        }

        val indicators = mutableListOf<IndicatorResult>()
        var score = 0

        // 1. Check HTTP vs HTTPS (+1)
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: ""
        if (scheme == "http") {
            score += 1
            indicators.add(
                IndicatorResult(
                    title = "Protokol Tidak Terenkripsi (HTTP)",
                    points = 1,
                    description = "Tautan menggunakan protokol HTTP biasa yang tidak terenkripsi HTTPS."
                )
            )
        }

        // 2. Check IP Address Host (+2)
        if (IP_ADDRESS_PATTERN.matcher(host).matches()) {
            score += 2
            indicators.add(
                IndicatorResult(
                    title = "Host Berupa Alamat IP",
                    points = 2,
                    description = "Host menggunakan alamat IP langsung ($host) bukannya nama domain resmi."
                )
            )
        }

        // 3. Check '@' Character in URL (+2)
        if (trimmed.contains("@")) {
            score += 2
            indicators.add(
                IndicatorResult(
                    title = "Karakter Mengelabui (@)",
                    points = 2,
                    description = "URL mengandung karakter '@' yang dapat menyembunyikan identitas host asli."
                )
            )
        }

        // 4. Check Punycode (`xn--`) (+2)
        if (host.contains("xn--")) {
            score += 2
            indicators.add(
                IndicatorResult(
                    title = "Domain Punycode (xn--)",
                    points = 2,
                    description = "Domain menggunakan format Punycode yang kerap dipakai dalam serangan homograph phishing."
                )
            )
        }

        // 5. Check Suspicious Keywords (+1)
        val lowerUrl = normalized.lowercase(Locale.ROOT)
        val matchedKeyword = SUSPICIOUS_KEYWORDS.find { lowerUrl.contains(it) }
        if (matchedKeyword != null) {
            score += 1
            indicators.add(
                IndicatorResult(
                    title = "Kata Kunci Sensitif ('$matchedKeyword')",
                    points = 1,
                    description = "URL mengandung kata kunci sensitif '$matchedKeyword' yang sering digunakan pada halaman phishing."
                )
            )
        }

        val riskLevel = when {
            score >= 4 -> "Risiko Tinggi"
            score >= 2 -> "Risiko Sedang"
            else -> "Risiko Rendah"
        }

        return AnalysisOutput(
            rawUrl = inputUrl,
            normalizedUrl = normalized,
            domain = host,
            riskScore = score,
            riskLevel = riskLevel,
            indicators = indicators,
            isValidUrl = true
        )
    }

    private fun normalizeUrl(url: String): String {
        return if (!url.startsWith("http://", ignoreCase = true) &&
            !url.startsWith("https://", ignoreCase = true)
        ) {
            "https://$url"
        } else {
            url
        }
    }

    private fun createInvalidOutput(rawUrl: String, reason: String): AnalysisOutput {
        return AnalysisOutput(
            rawUrl = rawUrl,
            normalizedUrl = rawUrl,
            domain = "Tidak Valid",
            riskScore = 0,
            riskLevel = "URL Tidak Valid",
            indicators = listOf(
                IndicatorResult(
                    title = "URL Tidak Valid",
                    points = 0,
                    description = reason
                )
            ),
            isValidUrl = false
        )
    }
}