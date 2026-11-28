package com.kaizhe123.wifimap

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdate(val version: String, val notes: String, val apkUrl: String, val mandatory: Boolean)

object UpdateChecker {
    private const val RELEASE_API = "https://api.github.com/repos/Kaizhe123/Wifimap/releases/latest"

    fun check(currentVersion: String): AppUpdate? {
        val connection = URL(RELEASE_API).openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = 10_000
        connection.readTimeout = 10_000
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
        connection.setRequestProperty("User-Agent", "SignalMap-Android")
        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
            val release = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
            if (release.optBoolean("draft") || release.optBoolean("prerelease")) return null
            val latest = release.optString("tag_name").removePrefix("v")
            if (latest.isBlank() || compareVersions(latest, currentVersion) <= 0) return null

            val assets = release.optJSONArray("assets") ?: return null
            var apkUrl: String? = null
            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                if (asset.optString("name").endsWith(".apk", ignoreCase = true)) {
                    apkUrl = asset.optString("browser_download_url")
                    break
                }
            }
            val safeUrl = apkUrl?.takeIf { it.startsWith("https://github.com/") } ?: return null
            val notes = release.optString("body").ifBlank { "Bug fixes and improvements." }
            return AppUpdate(latest, notes, safeUrl, notes.contains("[mandatory]", ignoreCase = true))
        } finally {
            connection.disconnect()
        }
    }

    private fun compareVersions(a: String, b: String): Int {
        val left = a.split(".", "-", "+").map { it.toIntOrNull() ?: 0 }
        val right = b.split(".", "-", "+").map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(left.size, right.size)) {
            val diff = (left.getOrNull(i) ?: 0).compareTo(right.getOrNull(i) ?: 0)
            if (diff != 0) return diff
        }
        return 0
    }
}
