package com.example.data.plugins

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class PluginEngine {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun testAndVerifyPlugin(
        pluginKey: String,
        credential: String,
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            when (pluginKey) {
                "github" -> {
                    val url = if (credential.isNotBlank()) "https://api.github.com/user" else "https://api.github.com/zen"
                    val reqBuilder = Request.Builder()
                        .url(url)
                        .addHeader("Accept", "application/vnd.github+json")
                        .addHeader("User-Agent", "RAPHAEL-Android")
                    if (credential.isNotBlank()) {
                        reqBuilder.addHeader("Authorization", "Bearer $credential")
                    }
                    client.newCall(reqBuilder.get().build()).execute().use { resp ->
                        val body = resp.body?.string().orEmpty()
                        if (resp.isSuccessful) {
                            val summary = if (credential.isNotBlank()) {
                                val login = JSONObject(body).optString("login", "authenticated")
                                "Connected as @$login"
                            } else {
                                "Connected (Public GitHub REST API verified)"
                            }
                            Result.success(summary)
                        } else {
                            Result.failure(IllegalStateException("GitHub API HTTP ${resp.code}"))
                        }
                    }
                }
                "web_search" -> {
                    val req = Request.Builder()
                        .url("https://api.duckduckgo.com/?q=Android&format=json&no_html=1")
                        .addHeader("User-Agent", "RAPHAEL-Android")
                        .get()
                        .build()
                    client.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) {
                            Result.success("Connected (Live Web Search endpoint verified)")
                        } else {
                            Result.failure(IllegalStateException("Web Search HTTP ${resp.code}"))
                        }
                    }
                }
                "slack" -> {
                    if (credential.isBlank()) return@withContext Result.failure(IllegalStateException("Slack Bot/User token required."))
                    val req = Request.Builder()
                        .url("https://slack.com/api/auth.test")
                        .addHeader("Authorization", "Bearer $credential")
                        .get()
                        .build()
                    client.newCall(req).execute().use { resp ->
                        val json = JSONObject(resp.body?.string().orEmpty())
                        if (resp.isSuccessful && json.optBoolean("ok")) {
                            Result.success("Connected to team ${json.optString("team", "Slack")}")
                        } else {
                            Result.failure(IllegalStateException("Slack auth failed: ${json.optString("error", "HTTP ${resp.code}")}"))
                        }
                    }
                }
                "notion" -> {
                    if (credential.isBlank()) return@withContext Result.failure(IllegalStateException("Notion integration token required."))
                    val req = Request.Builder()
                        .url("https://api.notion.com/v1/users/me")
                        .addHeader("Authorization", "Bearer $credential")
                        .addHeader("Notion-Version", "2022-06-28")
                        .get()
                        .build()
                    client.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) {
                            Result.success("Notion token verified")
                        } else {
                            Result.failure(IllegalStateException("Notion HTTP ${resp.code}"))
                        }
                    }
                }
                "telegram" -> {
                    if (credential.isBlank()) return@withContext Result.failure(IllegalStateException("Telegram Bot token required."))
                    val req = Request.Builder()
                        .url("https://api.telegram.org/bot$credential/getMe")
                        .get()
                        .build()
                    client.newCall(req).execute().use { resp ->
                        val json = JSONObject(resp.body?.string().orEmpty())
                        if (resp.isSuccessful && json.optBoolean("ok")) {
                            val botUser = json.optJSONObject("result")?.optString("username").orEmpty()
                            Result.success("Connected bot @$botUser")
                        } else {
                            Result.failure(IllegalStateException("Telegram verification failed (HTTP ${resp.code})"))
                        }
                    }
                }
                "discord" -> {
                    if (!credential.startsWith("https://discord.com/api/webhooks/")) {
                        return@withContext Result.failure(IllegalStateException("Enter a valid Discord Webhook URL."))
                    }
                    val req = Request.Builder().url(credential).get().build()
                    client.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) {
                            val name = JSONObject(resp.body?.string().orEmpty()).optString("name", "Webhook")
                            Result.success("Verified Discord webhook: $name")
                        } else {
                            Result.failure(IllegalStateException("Discord Webhook HTTP ${resp.code}"))
                        }
                    }
                }
                "dropbox" -> {
                    if (credential.isBlank()) return@withContext Result.failure(IllegalStateException("Dropbox access token required."))
                    val req = Request.Builder()
                        .url("https://api.dropboxapi.com/2/users/get_current_account")
                        .addHeader("Authorization", "Bearer $credential")
                        .post(okhttp3.RequestBody.create(null, ByteArray(0)))
                        .build()
                    client.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) {
                            Result.success("Dropbox account verified")
                        } else {
                            Result.failure(IllegalStateException("Dropbox HTTP ${resp.code}"))
                        }
                    }
                }
                "google_drive", "gmail", "google_calendar" -> {
                    Result.failure(
                        IllegalStateException(
                            "Google Workspace OAuth requires project OAuth client configuration in Cloud Console. " +
                                "Google Calendar events can still be launched natively via Android Intents."
                        )
                    )
                }
                "database_connector" -> {
                    if (!credential.startsWith("https://")) {
                        return@withContext Result.failure(IllegalStateException("Enter an HTTPS REST database endpoint URL."))
                    }
                    val req = Request.Builder().url(credential).get().build()
                    client.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) {
                            Result.success("REST endpoint reachable (HTTP ${resp.code})")
                        } else {
                            Result.failure(IllegalStateException("Endpoint returned HTTP ${resp.code}"))
                        }
                    }
                }
                else -> Result.failure(IllegalStateException("Unsupported connector: $pluginKey"))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun searchWeb(query: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val encoded = URLEncoder.encode(query.trim(), "UTF-8")
            val req = Request.Builder()
                .url("https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1&skip_disambig=1")
                .addHeader("User-Agent", "RAPHAEL-Android")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Web search failed (HTTP ${resp.code})"))
                }
                val body = resp.body?.string().orEmpty()
                val json = JSONObject(body)
                val sb = StringBuilder()
                val heading = json.optString("Heading")
                val abstractText = json.optString("AbstractText")
                val abstractUrl = json.optString("AbstractURL")
                if (heading.isNotBlank()) sb.append("Topic: $heading\n")
                if (abstractText.isNotBlank()) sb.append("Summary: $abstractText\n")
                if (abstractUrl.isNotBlank()) sb.append("Source: $abstractUrl\n")

                val related = json.optJSONArray("RelatedTopics")
                if (related != null && related.length() > 0) {
                    sb.append("\nRelated findings:\n")
                    for (i in 0 until minOf(4, related.length())) {
                        val item = related.optJSONObject(i) ?: continue
                        val text = item.optString("Text")
                        val firstUrl = item.optString("FirstURL")
                        if (text.isNotBlank()) {
                            sb.append("- $text")
                            if (firstUrl.isNotBlank()) sb.append(" ($firstUrl)")
                            sb.append("\n")
                        }
                    }
                }
                val resultText = sb.toString().trim()
                Result.success(
                    resultText.ifBlank { "No instant web summary returned for '$query'." }
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun searchGitHubRepos(query: String, token: String): Result<String> = withContext(Dispatchers.IO) {
        try {
            val encoded = URLEncoder.encode(query.trim(), "UTF-8")
            val reqBuilder = Request.Builder()
                .url("https://api.github.com/search/repositories?q=$encoded&per_page=5")
                .addHeader("Accept", "application/vnd.github+json")
                .addHeader("User-Agent", "RAPHAEL-Android")
            if (token.isNotBlank()) {
                reqBuilder.addHeader("Authorization", "Bearer $token")
            }
            client.newCall(reqBuilder.get().build()).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("GitHub search failed (HTTP ${resp.code})"))
                }
                val json = JSONObject(resp.body?.string().orEmpty())
                val items = json.optJSONArray("items")
                if (items == null || items.length() == 0) {
                    return@withContext Result.success("No repositories matched '$query'.")
                }
                val sb = StringBuilder()
                for (i in 0 until items.length()) {
                    val repo = items.getJSONObject(i)
                    sb.append("- **${repo.optString("full_name")}** (${repo.optInt("stargazers_count")} stars): ")
                        .append(repo.optString("description", "No description"))
                        .append("\n  ${repo.optString("html_url")}\n")
                }
                Result.success(sb.toString().trim())
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
