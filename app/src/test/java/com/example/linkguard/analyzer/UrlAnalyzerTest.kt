package com.example.linkguard.analyzer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlAnalyzerTest {

    @Test
    fun testSafeHttpsUrl_LowRisk() {
        val result = UrlAnalyzer.analyze("https://www.google.com")
        assertTrue(result.isValidUrl)
        assertEquals("www.google.com", result.domain)
        assertEquals(0, result.riskScore)
        assertEquals("Risiko Rendah", result.riskLevel)
        assertTrue(result.indicators.isEmpty())
    }

    @Test
    fun testHttpProtocol_IncreasesScore() {
        val result = UrlAnalyzer.analyze("http://example.org")
        assertTrue(result.isValidUrl)
        assertEquals(1, result.riskScore)
        assertEquals("Risiko Rendah", result.riskLevel)
        assertEquals(1, result.indicators.size)
        assertEquals("Protokol Tidak Terenkripsi (HTTP)", result.indicators[0].title)
    }

    @Test
    fun testIpAddressHost_IncreasesScoreByTwo() {
        val result = UrlAnalyzer.analyze("https://192.168.1.1/dashboard")
        assertTrue(result.isValidUrl)
        assertEquals(2, result.riskScore)
        assertEquals("Risiko Sedang", result.riskLevel)
        assertTrue(result.indicators.any { it.title.contains("IP") })
    }

    @Test
    fun testAtSymbolAndKeywords_HighRisk() {
        // http (+1), @ (+2), login (+1) -> total 4 -> Risiko Tinggi
        val result = UrlAnalyzer.analyze("http://google.com@phishing-site.com/login-verify")
        assertTrue(result.isValidUrl)
        assertTrue(result.riskScore >= 4)
        assertEquals("Risiko Tinggi", result.riskLevel)
    }

    @Test
    fun testPunycodeDomain_IncreasesScoreByTwo() {
        val result = UrlAnalyzer.analyze("https://xn--p1ai-e4a.com/account")
        assertTrue(result.isValidUrl)
        assertTrue(result.indicators.any { it.title.contains("Punycode") })
    }

    @Test
    fun testInvalidUrl_ReturnsInvalidStatus() {
        val result = UrlAnalyzer.analyze("")
        assertFalse(result.isValidUrl)
        assertEquals("URL Tidak Valid", result.riskLevel)
    }
}