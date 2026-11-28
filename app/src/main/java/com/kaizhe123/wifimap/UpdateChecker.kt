package com.kaizhe123.wifimap

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class AppUpdate(val version: String, val notes: String, val apkUrl: String, val mandatory: Boolean, val directApk: Boolean)

object UpdateChecker {
    private const val API_ROOT = "https://api.github.com/repos/Kaizhe123/Wifimap"
    private const val RELEASE_API = "$API_ROOT/releases/latest"
    private const val WORKFLOW_RUNS_API = "$API_ROOT/actions/workflows/android.yml/runs?branch=main&status=success&per_page=1"

    fun check(currentVersion: String, currentBuildNumber: Long): AppUpdate? {
        val releaseUpdate = runCatching { checkRelease(currentVersion) }.getOrNull()
        if (releaseUpdate != null) return releaseUpdate
        return runCatching { checkLatestActionsBuild(currentBuildNumber) }.getOrNull()
    }

    private fun checkRelease(currentVersion: String): AppUpdate? {
        val release = getJson(RELEASE_API)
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
        return AppUpdate(latest, notes, safeUrl, notes.contains("[mandatory]", ignoreCase = true), true)
    }

    private fun checkLatestActionsBuild(currentBuildNumber: Long): AppUpdate? {
        val runs = getJson(WORKFLOW_RUNS_API).optJSONArray("workflow_runs") ?: return null
        if (runs.length() == 0) return null
        val run = runs.getJSONObject(0)
        val latestBuildNumber = run.optLong("run_number", 0L)
        if (latestBuildNumber <= currentBuildNumber) return null
        val runId = run.optLong("id", 0L)
        val runUrl = run.optString("html_url")
        if (runId <= 0L || !runUrl.startsWith("https://github.com/Kaizhe123/Wifimap/actions/runs/")) return null

        val artifacts = getJson("$API_ROOT/actions/runs/$runId/artifacts").optJSONArray("artifacts") ?: return null
        val hasApk = (0 until artifacts.length()).any { index ->
            val artifact = artifacts.getJSONObject(index)
            artifact.optString("name") == "signal-map-debug-apk" && !artifact.optBoolean("expired", true)
        }
        if (!hasApk) return null

        val shortSha = run.optString("head_sha").take(7)
        val notes = "A newer test APK was built by GitHub Actions. Open the build page, download the signal-map-debug-apk artifact, extract the ZIP, and install app-debug.apk."
        return AppUpdate("Test build #$latestBuildNumber ($shortSha)", notes, runUrl, false, false)
    }

    private fun getJson(url: String): JSONObject {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.requestMethod = "GET"
        connection.connectTimeout = 10_000
        connection.readTimeout = 10_000
        connection.setRequestProperty("Accept", "application/vnd.github+json")
        connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
        connection.setRequestProperty("User-Agent", "SignalMap-Android")
        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                throw IllegalStateException("GitHub returned HTTP ${connection.responseCode}")
            }
            return JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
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
