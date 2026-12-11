package com.example.tracker.ui.workout

import java.io.ByteArrayInputStream
import java.net.URI

object AdBlocker {
    private val AD_HOSTS = setOf(
        "doubleclick.net",
        "googleadservices.com",
        "googlesyndication.com",
        "adservice.google.com",
        "adnxs.com",
        "amazon-adsystem.com",
        "taboola.com",
        "outbrain.com",
        "popads.net",
        "adform.net",
        "scorecardresearch.com",
        "criteo.com",
        "rubiconproject.com",
        "pubmatic.com",
        "openx.net",
        "advertising.com",
        "media.net",
        "quantserve.com",
        "adroll.com",
        "smartadserver.com"
    )

    private val AD_KEYWORDS = listOf(
        "/pagead/",
        "/ads/",
        "/adserver/",
        "/adservice/",
        "google_ads",
        "adsbygoogle",
        "popunder",
        "popads",
        "ad_box",
        "adbanner"
    )

    fun isAdUrl(url: String): Boolean {
        val lowerUrl = url.lowercase()
        val host = runCatching { URI(lowerUrl).host }.getOrNull() ?: ""

        // Cek domain host
        if (AD_HOSTS.any { host == it || host.endsWith(".$it") }) {
            return true
        }

        // Cek pola kata kunci iklan
        if (AD_KEYWORDS.any { lowerUrl.contains(it) }) {
            return true
        }

        return false
    }

    fun createEmptyResource(): android.webkit.WebResourceResponse {
        return android.webkit.WebResourceResponse(
            "text/plain",
            "UTF-8",
            ByteArrayInputStream(ByteArray(0))
        )
    }

    const val HIDE_ADS_JS = """
        (function() {
            var selectors = [
                '.adsbygoogle',
                'div[id*="google_ads"]',
                'div[id*="ad-box"]',
                'div[class*="ad-box"]',
                'iframe[src*="doubleclick"]',
                'iframe[src*="googlead"]',
                'div[class*="ad-container"]',
                'div[class*="banner-ad"]'
            ];
            selectors.forEach(function(s) {
                var els = document.querySelectorAll(s);
                els.forEach(function(el) {
                    el.style.display = 'none';
                });
            });
        })();
    """
}
