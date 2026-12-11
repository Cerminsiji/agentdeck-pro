package com.skoni.agentdeckpro

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val tagName: String,
    val name: String,
    val htmlUrl: String,
    val isNewer: Boolean
)

object NetworkUtils {
    private val mainHandler = Handler(Looper.getMainLooper())

    fun isVpnActive(context: Context): Boolean {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = manager.activeNetwork ?: return false
        val capabilities = manager.getNetworkCapabilities(network) ?: return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
    }

    fun fetchPublicIp(callback: (Result<String>) -> Unit) {
        Thread {
            val result = runCatching {
                val json = httpGet("https://api.ipify.org?format=json")
                JSONObject(json).optString("ip", "").ifBlank { error("IP kosong") }
            }
            mainHandler.post { callback(result) }
        }.start()
    }

    fun checkGithubUpdate(repo: String, currentVersion: String, callback: (Result<UpdateInfo>) -> Unit) {
        Thread {
            val result = runCatching {
                val cleanRepo = repo.trim().trim('/')
                require(cleanRepo.matches(Regex("""[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+"""))) {
                    "Format repo harus owner/repo"
                }
                val json = JSONObject(
                    httpGet("https://api.github.com/repos/$cleanRepo/releases/latest")
                )
                val tag = json.optString("tag_name", "")
                UpdateInfo(
                    tagName = tag,
                    name = json.optString("name", tag),
                    htmlUrl = json.optString("html_url", ""),
                    isNewer = isVersionNewer(tag, currentVersion)
                )
            }
            mainHandler.post { callback(result) }
        }.start()
    }

    private fun httpGet(url: String): String {
        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000
            readTimeout = 10_000
            requestMethod = "GET"
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "AgentDeckPro/1.0.0")
        }
        try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val body = stream?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) error("HTTP $code: ${body.take(160)}")
            return body
        } finally {
            connection.disconnect()
        }
    }

    private fun isVersionNewer(remoteTag: String, currentVersion: String): Boolean {
        fun parts(value: String): List<Int> = value.trim().removePrefix("v")
            .split('.', '-', '_')
            .mapNotNull { part -> part.takeWhile { it.isDigit() }.toIntOrNull() }
            .ifEmpty { listOf(0) }

        val remote = parts(remoteTag)
        val current = parts(currentVersion)
        val max = maxOf(remote.size, current.size)
        for (index in 0 until max) {
            val r = remote.getOrElse(index) { 0 }
            val c = current.getOrElse(index) { 0 }
            if (r != c) return r > c
        }
        return false
    }
}
