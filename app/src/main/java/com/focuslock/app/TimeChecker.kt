package com.focuslock.app

import java.net.HttpURLConnection
import java.net.URL

/**
 * Gets the REAL current time from the internet, so changing the phone's clock
 * can't end the lock early. Falls back to the device clock if offline — and when
 * offline we treat the lock as STILL ACTIVE (fail-closed), so you can't cheat by
 * turning off wifi.
 */
object TimeChecker {

    /** Returns trusted epoch seconds, or null if it could not be fetched. */
    fun fetchOnlineEpochSec(): Long? {
        // Use an HTTPS endpoint's Date header — simple and firewall-friendly.
        val urls = listOf("https://www.google.com", "https://www.cloudflare.com")
        for (u in urls) {
            try {
                val conn = (URL(u).openConnection() as HttpURLConnection).apply {
                    requestMethod = "HEAD"
                    connectTimeout = 4000
                    readTimeout = 4000
                }
                val date = conn.date // ms since epoch, from server Date header
                conn.disconnect()
                if (date > 0L) return date / 1000L
            } catch (_: Exception) {
                // try next
            }
        }
        return null
    }
}
