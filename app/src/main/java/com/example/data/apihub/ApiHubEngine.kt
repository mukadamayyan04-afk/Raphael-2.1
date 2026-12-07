package com.example.data.apihub

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

interface ApiAdapter {
    suspend fun execute(
        entry: ApiCatalogEntry,
        query: String,
        credential: String?,
        bypassCache: Boolean = false,
    ): Result<ApiExecutionResult>
}

class ApiRateLimiter {
    private val timestampsByApi = ConcurrentHashMap<String, MutableList<Long>>()

    @Synchronized
    fun checkAndRecord(apiId: String, maxPerMinute: Int, nowMillis: Long = System.currentTimeMillis()): Boolean {
        val windowStart = nowMillis - 60_000L
        val list = timestampsByApi.getOrPut(apiId) { mutableListOf() }
        list.removeAll { it < windowStart }
        if (list.size >= maxPerMinute.coerceAtLeast(1)) {
            return false
        }
        list.add(nowMillis)
        return true
    }
}

class ApiCacheManager(private val ttlMillis: Long = 120_000L) {
    private data class CacheEntry(val result: ApiExecutionResult, val expiresAt: Long)
    private val cache = ConcurrentHashMap<String, CacheEntry>()

    fun get(key: String, nowMillis: Long = System.currentTimeMillis()): ApiExecutionResult? {
        val entry = cache[key] ?: return null
        if (nowMillis > entry.expiresAt) {
            cache.remove(key)
            return null
        }
        return entry.result.copy(fromCache = true, latencyMs = 0L)
    }

    fun put(key: String, result: ApiExecutionResult, nowMillis: Long = System.currentTimeMillis()) {
        cache[key] = CacheEntry(result, nowMillis + ttlMillis)
    }

    fun clear() = cache.clear()
}

object ApiResponseValidator {
    fun validateAndSummarize(entry: ApiCatalogEntry, rawBody: String): Result<String> {
        val trimmed = rawBody.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalStateException("${entry.name} returned an empty response body."))
        }
        if (!(trimmed.startsWith("{") || trimmed.startsWith("["))) {
            return Result.failure(IllegalStateException("${entry.name} returned non-JSON payload."))
        }
        return try {
            val summary = when (entry.id) {
                "open_meteo" -> {
                    val obj = JSONObject(trimmed)
                    val curr = obj.optJSONObject("current")
                    if (curr != null) {
                        val temp = curr.optDouble("temperature_2m", Double.NaN)
                        val hum = curr.optInt("relative_humidity_2m", -1)
                        val wind = curr.optDouble("wind_speed_10m", Double.NaN)
                        "Temp: $temp°C, Humidity: $hum%, Wind: $wind km/h (Lat ${obj.optDouble("latitude")}, Lon ${obj.optDouble("longitude")})"
                    } else {
                        "Weather JSON received (${trimmed.length} bytes)"
                    }
                }
                "openweathermap" -> {
                    val obj = JSONObject(trimmed)
                    val main = obj.optJSONObject("main")
                    val weather = obj.optJSONArray("weather")?.optJSONObject(0)?.optString("description").orEmpty()
                    "${obj.optString("name")}: ${main?.optDouble("temp")}°C, $weather, humidity ${main?.optInt("humidity")}%"
                }
                "spaceflight_news" -> {
                    val results = JSONObject(trimmed).optJSONArray("results") ?: JSONArray()
                    buildList {
                        for (i in 0 until minOf(3, results.length())) {
                            val a = results.getJSONObject(i)
                            add("- ${a.optString("title")} (${a.optString("news_site")})")
                        }
                    }.joinToString("\n").ifBlank { "No matching space articles found." }
                }
                "sunrise_sunset" -> {
                    val res = JSONObject(trimmed).optJSONObject("results")
                    "Sunrise: ${res?.optString("sunrise")} • Sunset: ${res?.optString("sunset")} • Solar Noon: ${res?.optString("solar_noon")}"
                }
                "nasa_apod" -> {
                    val obj = JSONObject(trimmed)
                    "${obj.optString("title")} (${obj.optString("date")}): ${obj.optString("explanation").take(260)}"
                }
                "open_library" -> {
                    val docs = JSONObject(trimmed).optJSONArray("docs") ?: JSONArray()
                    buildList {
                        for (i in 0 until minOf(3, docs.length())) {
                            val b = docs.getJSONObject(i)
                            val author = b.optJSONArray("author_name")?.optString(0).orEmpty()
                            val year = b.optInt("first_publish_year", 0)
                            add("- ${b.optString("title")} by $author (${if (year > 0) year else "n.d."})")
                        }
                    }.joinToString("\n").ifBlank { "No matching books found." }
                }
                "hacker_news" -> {
                    val arr = JSONArray(trimmed)
                    "Top ${arr.length()} Hacker News story IDs fetched; leading IDs: ${(0 until minOf(5, arr.length())).joinToString(", ") { arr.optLong(it).toString() }}"
                }
                "gnews_api", "newsapi" -> {
                    val articles = JSONObject(trimmed).optJSONArray("articles") ?: JSONArray()
                    buildList {
                        for (i in 0 until minOf(3, articles.length())) {
                            val a = articles.getJSONObject(i)
                            add("- ${a.optString("title")}")
                        }
                    }.joinToString("\n").ifBlank { "No news articles matched." }
                }
                "wikipedia_summary" -> {
                    val obj = JSONObject(trimmed)
                    "${obj.optString("title")}: ${obj.optString("extract").take(350)}"
                }
                "openalex_works" -> {
                    val works = JSONObject(trimmed).optJSONArray("results") ?: JSONArray()
                    buildList {
                        for (i in 0 until minOf(3, works.length())) {
                            val w = works.getJSONObject(i)
                            add("- ${w.optString("title")} (${w.optInt("publication_year", 0)}, citations=${w.optInt("cited_by_count", 0)})")
                        }
                    }.joinToString("\n").ifBlank { "No scholarly works matched." }
                }
                "open_trivia" -> {
                    val res = JSONObject(trimmed).optJSONArray("results") ?: JSONArray()
                    val first = res.optJSONObject(0)
                    if (first != null) {
                        "Fetched ${res.length()} trivia question(s) — e.g. [${first.optString("category")}] ${first.optString("question")}"
                    } else {
                        "Open Trivia response code ${JSONObject(trimmed).optInt("response_code", -1)}"
                    }
                }
                "tmdb_movies" -> {
                    val res = JSONObject(trimmed).optJSONArray("results") ?: JSONArray()
                    buildList {
                        for (i in 0 until minOf(3, res.length())) {
                            val m = res.getJSONObject(i)
                            add("- ${m.optString("title")} (${m.optString("release_date")}, score=${m.optDouble("vote_average")})")
                        }
                    }.joinToString("\n").ifBlank { "No movies matched." }
                }
                "pokeapi" -> {
                    val obj = JSONObject(trimmed)
                    val types = obj.optJSONArray("types")?.let { arr ->
                        (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.optJSONObject("type")?.optString("name") }
                    }.orEmpty().joinToString("/")
                    "${obj.optString("name")} (#${obj.optInt("id")}) • Types: $types • Base XP: ${obj.optInt("base_experience")}"
                }
                "dog_ceo" -> {
                    val obj = JSONObject(trimmed)
                    "Breed image URL (${obj.optString("status")}): ${obj.optString("message")}"
                }
                "coingecko_crypto" -> {
                    val obj = JSONObject(trimmed)
                    obj.keys().asSequence().joinToString(" | ") { coin ->
                        val p = obj.optJSONObject(coin)
                        "${coin.uppercase()}: $${p?.optDouble("usd")} / ₹${p?.optDouble("inr")}"
                    }.ifBlank { trimmed.take(200) }
                }
                "alpha_vantage" -> {
                    val obj = JSONObject(trimmed)
                    if (obj.has("Error Message") || obj.has("Information")) {
                        val msg = obj.optString("Error Message").ifBlank { obj.optString("Information") }
                        return Result.failure(IllegalStateException("${entry.name}: $msg"))
                    }
                    val quote = obj.optJSONObject("Global Quote")
                    if (quote != null) {
                        "${quote.optString("01. symbol")}: ${quote.optString("05. price")} (${quote.optString("10. change percent")})"
                    } else {
                        "Alpha Vantage JSON received (${trimmed.length} bytes)"
                    }
                }
                "frankfurter_fx" -> {
                    val obj = JSONObject(trimmed)
                    val rates = obj.optJSONObject("rates")
                    "Base ${obj.optString("base")} (${obj.optString("date")}): ${rates?.toString()}"
                }
                "github_rest" -> {
                    val items = JSONObject(trimmed).optJSONArray("items") ?: JSONArray()
                    buildList {
                        for (i in 0 until minOf(3, items.length())) {
                            val r = items.getJSONObject(i)
                            add("- ${r.optString("full_name")} (${r.optInt("stargazers_count")} stars)")
                        }
                    }.joinToString("\n").ifBlank { "No repositories found." }
                }
                "advice_slip" -> {
                    JSONObject(trimmed).optJSONObject("slip")?.optString("advice").orEmpty()
                }
                "cat_fact" -> JSONObject(trimmed).optString("fact")
                else -> {
                    if (trimmed.startsWith("[")) {
                        val arr = JSONArray(trimmed)
                        "Returned JSON array with ${arr.length()} item(s): ${arr.toString().take(280)}"
                    } else {
                        val obj = JSONObject(trimmed)
                        "Keys: ${obj.keys().asSequence().take(5).joinToString(", ")} • ${obj.toString().take(240)}"
                    }
                }
            }
            Result.success(summary.ifBlank { trimmed.take(300) })
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Malformed JSON from ${entry.name}: ${e.message}"))
        }
    }
}

/**
 * Modular Universal API Request Manager + Health Monitor + Batch Connection Tester + Usage Logger.
 */
class ApiHubEngine(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build(),
    private val rateLimiter: ApiRateLimiter = ApiRateLimiter(),
    private val cacheManager: ApiCacheManager = ApiCacheManager(),
    private val urlOverrideBuilder: ((ApiCatalogEntry, String) -> String)? = null,
) : ApiAdapter {

    private val _healthMetrics = MutableStateFlow<Map<String, ApiHealthMetrics>>(
        ApiRegistry.catalog.associate { entry ->
            entry.id to ApiHealthMetrics(
                apiId = entry.id,
                healthState = if (entry.requiresAuth) ApiHealthState.UNCONFIGURED else ApiHealthState.UNKNOWN,
            )
        }
    )
    val healthMetrics: StateFlow<Map<String, ApiHealthMetrics>> = _healthMetrics.asStateFlow()

    private val _apiLogs = MutableStateFlow<List<ApiCallLog>>(emptyList())
    val apiLogs: StateFlow<List<ApiCallLog>> = _apiLogs.asStateFlow()

    fun syncCredentialState(credentials: Map<String, String>) {
        val current = _healthMetrics.value.toMutableMap()
        var changed = false
        ApiRegistry.catalog.forEach { entry ->
            if (entry.requiresAuth) {
                val hasKey = !credentials[entry.id].isNullOrBlank()
                val prev = current[entry.id] ?: ApiHealthMetrics(entry.id)
                if (!hasKey && prev.healthState != ApiHealthState.UNCONFIGURED) {
                    current[entry.id] = prev.copy(healthState = ApiHealthState.UNCONFIGURED, lastError = null)
                    changed = true
                } else if (hasKey && prev.healthState == ApiHealthState.UNCONFIGURED) {
                    current[entry.id] = prev.copy(healthState = ApiHealthState.UNKNOWN, lastError = null)
                    changed = true
                }
            }
        }
        if (changed) {
            _healthMetrics.value = current
        }
    }

    override suspend fun execute(
        entry: ApiCatalogEntry,
        query: String,
        credential: String?,
        bypassCache: Boolean,
    ): Result<ApiExecutionResult> = withContext(Dispatchers.IO) {
        val trimmedCred = credential?.trim()?.takeIf { it.isNotEmpty() }
        if (entry.requiresAuth && trimmedCred == null) {
            val msg = "API key required — configure ${entry.authType.label} in API Hub Vault."
            markUnconfigured(entry.id, msg)
            appendLog(entry, query, 0, 0L, fromCache = false, success = false, error = msg)
            return@withContext Result.failure(IllegalStateException(msg))
        }

        val baseRequestUrl = urlOverrideBuilder?.invoke(entry, query) ?: ApiRegistry.buildRequestUrl(entry, query)
        val wireUrl = if (trimmedCred != null && entry.authType == ApiAuthType.API_KEY && !entry.apiKeyParamName.isNullOrBlank()) {
            val sep = if ('?' in baseRequestUrl) '&' else '?'
            "$baseRequestUrl$sep${entry.apiKeyParamName}=${URLEncoder.encode(trimmedCred, "UTF-8")}"
        } else {
            baseRequestUrl
        }
        val cacheKey = "${entry.id}:$baseRequestUrl:${trimmedCred?.hashCode() ?: 0}"

        if (!bypassCache) {
            cacheManager.get(cacheKey)?.let { cached ->
                recordMetrics(entry.id, httpStatus = 200, latencyMs = 0L, fromCache = true, error = null)
                appendLog(entry, query, 200, 0L, fromCache = true, success = true, error = null)
                return@withContext Result.success(cached)
            }
        }

        if (!rateLimiter.checkAndRecord(entry.id, entry.rateLimitPerMinute)) {
            val msg = "Local rate-limit protection active for ${entry.name} (max ${entry.rateLimitPerMinute}/min)."
            recordMetrics(entry.id, httpStatus = 429, latencyMs = 0L, fromCache = false, error = msg, rateLimited = true)
            appendLog(entry, query, 429, 0L, fromCache = false, success = false, error = msg)
            return@withContext Result.failure(IllegalStateException(msg))
        }

        val startMs = System.currentTimeMillis()
        try {
            val reqBuilder = Request.Builder()
                .url(wireUrl)
                .addHeader("Accept", "application/json")
                .addHeader("User-Agent", "RAPHAEL-Android-Assistant/2.1")

            if (trimmedCred != null) {
                when {
                    entry.authType == ApiAuthType.BEARER_TOKEN ->
                        reqBuilder.addHeader("Authorization", "Bearer $trimmedCred")
                    entry.authType == ApiAuthType.API_KEY && entry.apiKeyParamName.isNullOrBlank() ->
                        reqBuilder.addHeader("X-Api-Key", trimmedCred)
                }
            }

            httpClient.newCall(reqBuilder.get().build()).execute().use { resp ->
                val latency = System.currentTimeMillis() - startMs
                val body = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    val err = "${entry.name} returned HTTP ${resp.code}"
                    recordMetrics(entry.id, resp.code, latency, fromCache = false, error = err, rateLimited = resp.code == 429)
                    appendLog(entry, query, resp.code, latency, fromCache = false, success = false, error = err)
                    return@withContext Result.failure(IllegalStateException(err))
                }

                val summaryRes = ApiResponseValidator.validateAndSummarize(entry, body)
                if (summaryRes.isFailure) {
                    val err = summaryRes.exceptionOrNull()?.message ?: "Validation failed"
                    recordMetrics(entry.id, resp.code, latency, fromCache = false, error = err)
                    appendLog(entry, query, resp.code, latency, fromCache = false, success = false, error = err)
                    return@withContext Result.failure(IllegalStateException(err))
                }

                val result = ApiExecutionResult(
                    apiId = entry.id,
                    apiName = entry.name,
                    httpStatus = resp.code,
                    rawJson = body.take(8000),
                    summary = summaryRes.getOrThrow(),
                    fromCache = false,
                    latencyMs = latency,
                )
                cacheManager.put(cacheKey, result)
                recordMetrics(entry.id, resp.code, latency, fromCache = false, error = null)
                appendLog(entry, query, resp.code, latency, fromCache = false, success = true, error = null)
                Result.success(result)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val latency = System.currentTimeMillis() - startMs
            val err = e.localizedMessage ?: "Network request error"
            recordMetrics(entry.id, httpStatus = 0, latencyMs = latency, fromCache = false, error = err)
            appendLog(entry, query, 0, latency, fromCache = false, success = false, error = err)
            Result.failure(e)
        }
    }

    /**
     * Tests every registered API with bounded concurrency and produces a separated report
     * of Working, Failed, Unconfigured (missing required key), and Disabled integrations.
     */
    suspend fun testAllIntegrations(
        credentials: Map<String, String>,
        disabledApiIds: Set<String>,
        bypassCache: Boolean = true,
    ): ApiTestSuiteReport = coroutineScope {
        syncCredentialState(credentials)
        val semaphore = Semaphore(permits = 4)

        val working = mutableListOf<ApiTestItemResult>()
        val failed = mutableListOf<ApiTestItemResult>()
        val unconfigured = mutableListOf<ApiTestItemResult>()
        val disabled = mutableListOf<ApiTestItemResult>()

        val deferredResults = ApiRegistry.catalog.map { entry ->
            async {
                if (entry.id in disabledApiIds) {
                    return@async "DISABLED" to ApiTestItemResult(
                        entry = entry,
                        healthState = ApiHealthState.UNKNOWN,
                        httpStatus = 0,
                        latencyMs = 0L,
                        message = "Disabled by user in API Hub.",
                    )
                }
                val cred = credentials[entry.id]
                if (entry.requiresAuth && cred.isNullOrBlank()) {
                    markUnconfigured(entry.id, "API key not configured in Vault.")
                    return@async "UNCONFIGURED" to ApiTestItemResult(
                        entry = entry,
                        healthState = ApiHealthState.UNCONFIGURED,
                        httpStatus = 0,
                        latencyMs = 0L,
                        message = "Requires ${entry.authType.label} — configure in Vault.",
                    )
                }
                semaphore.withPermit {
                    val res = execute(entry, entry.sampleQuery, cred, bypassCache = bypassCache)
                    res.fold(
                        onSuccess = { ok ->
                            "WORKING" to ApiTestItemResult(
                                entry = entry,
                                healthState = ApiHealthState.HEALTHY,
                                httpStatus = ok.httpStatus,
                                latencyMs = ok.latencyMs,
                                message = ok.summary.take(140),
                            )
                        },
                        onFailure = { err ->
                            val metrics = _healthMetrics.value[entry.id]
                            val state = metrics?.healthState ?: ApiHealthState.ERROR
                            "FAILED" to ApiTestItemResult(
                                entry = entry,
                                healthState = state,
                                httpStatus = metrics?.lastHttpStatus ?: 0,
                                latencyMs = metrics?.lastLatencyMs ?: 0L,
                                message = err.localizedMessage ?: "Request failed",
                            )
                        }
                    )
                }
            }
        }

        deferredResults.awaitAll().forEach { (bucket, item) ->
            when (bucket) {
                "WORKING" -> working += item
                "FAILED" -> failed += item
                "UNCONFIGURED" -> unconfigured += item
                else -> disabled += item
            }
        }

        ApiTestSuiteReport(
            working = working,
            failed = failed,
            unconfigured = unconfigured,
            disabled = disabled,
        )
    }

    private fun markUnconfigured(apiId: String, message: String) {
        val current = _healthMetrics.value.toMutableMap()
        val prev = current[apiId] ?: ApiHealthMetrics(apiId = apiId)
        current[apiId] = prev.copy(
            healthState = ApiHealthState.UNCONFIGURED,
            lastError = message,
            lastCheckedAtMillis = System.currentTimeMillis(),
        )
        _healthMetrics.value = current
    }

    private fun recordMetrics(
        apiId: String,
        httpStatus: Int,
        latencyMs: Long,
        fromCache: Boolean,
        error: String?,
        rateLimited: Boolean = false,
    ) {
        val current = _healthMetrics.value.toMutableMap()
        val prev = current[apiId] ?: ApiHealthMetrics(apiId = apiId)
        val health = when {
            rateLimited -> ApiHealthState.RATE_LIMITED
            error != null -> ApiHealthState.ERROR
            else -> ApiHealthState.HEALTHY
        }
        current[apiId] = prev.copy(
            healthState = health,
            totalRequests = prev.totalRequests + 1,
            cacheHits = prev.cacheHits + if (fromCache) 1 else 0,
            successCount = prev.successCount + if (error == null) 1 else 0,
            errorCount = prev.errorCount + if (error != null) 1 else 0,
            lastLatencyMs = latencyMs,
            lastHttpStatus = httpStatus,
            lastError = error,
            lastCheckedAtMillis = System.currentTimeMillis(),
        )
        _healthMetrics.value = current
    }

    private fun appendLog(
        entry: ApiCatalogEntry,
        query: String,
        status: Int,
        latencyMs: Long,
        fromCache: Boolean,
        success: Boolean,
        error: String?,
    ) {
        // Never include credentials in requestSummary or errorMessage
        val log = ApiCallLog(
            id = UUID.randomUUID().toString().take(12),
            apiId = entry.id,
            apiName = entry.name,
            requestSummary = query.ifBlank { entry.sampleQuery }.take(80),
            httpStatus = status,
            latencyMs = latencyMs,
            fromCache = fromCache,
            success = success,
            errorMessage = error,
        )
        _apiLogs.value = (listOf(log) + _apiLogs.value).take(80)
    }

    fun clearCache() = cacheManager.clear()
}
