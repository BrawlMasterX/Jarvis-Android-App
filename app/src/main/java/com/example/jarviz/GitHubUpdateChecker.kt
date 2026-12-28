package com.example.jarviz

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

data class GitHubReleaseUpdate(
    val version: String,
    val htmlUrl: String
)

object GitHubUpdateChecker {

    fun getCurrentAppVersionName(context: Context): String {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager
                    .getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
                    .versionName
            } else {
                @Suppress("DEPRECATION")
                context.packageManager
                    .getPackageInfo(context.packageName, 0)
                    .versionName
            } ?: "1.0.0"
        } catch (_: Exception) {
            "1.0.0"
        }
    }

    fun checkLatestRelease(
        currentVersion: String,
        repoOwner: String,
        repoName: String
    ): GitHubReleaseUpdate? {
        val url = "https://api.github.com/repos/$repoOwner/$repoName/releases/latest"
        val client = OkHttpClient()
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "Jarviz-App")
            .header("Accept", "application/vnd.github.v3+json")
            .build()

        return try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                val jsonData = response.body?.string() ?: return null
                val jsonObject = JSONObject(jsonData)
                val latestVersion = jsonObject.getString("tag_name").removePrefix("v")
                val downloadUrl = jsonObject.getString("html_url")

                if (isNewerVersion(currentVersion, latestVersion)) {
                    GitHubReleaseUpdate(version = latestVersion, htmlUrl = downloadUrl)
                } else {
                    null
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    fun isNewerVersion(current: String, latest: String): Boolean {
        val curParts = current.removePrefix("v").split(".").map { it.toIntOrNull() ?: 0 }
        val latParts = latest.removePrefix("v").split(".").map { it.toIntOrNull() ?: 0 }
        val maxLength = maxOf(curParts.size, latParts.size)

        for (i in 0 until maxLength) {
            val c = curParts.getOrElse(i) { 0 }
            val l = latParts.getOrElse(i) { 0 }
            if (l > c) return true
            if (c > l) return false
        }
        return false
    }
}
