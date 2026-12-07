package com.example

import com.example.data.apihub.ApiAuthType
import com.example.data.apihub.ApiCategory
import com.example.data.apihub.ApiHealthState
import com.example.data.apihub.ApiHubEngine
import com.example.data.apihub.ApiRateLimiter
import com.example.data.apihub.ApiRegistry
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ApiHubTest {

    @Test
    fun registryCoversAllSixteenRequiredCategoriesAndKeyRequirements() {
        assertEquals(16, ApiCategory.entries.size)
        val represented = ApiRegistry.catalog.map { it.category }.toSet()
        assertEquals(ApiCategory.entries.toSet(), represented)

        assertTrue(ApiRegistry.catalog.size >= 28)
        assertTrue(ApiRegistry.catalog.any { !it.requiresAuth })
        assertTrue(ApiRegistry.catalog.any { it.requiresAuth && it.authType == ApiAuthType.API_KEY })

        val weatherMatches = ApiRegistry.searchCatalog("weather", ApiCategory.WEATHER)
        assertTrue(weatherMatches.any { it.id == "open_meteo" })
        assertTrue(weatherMatches.any { it.id == "openweathermap" })
        assertTrue(weatherMatches.all { it.httpsSupported && it.docsUrl.startsWith("https://") })
    }

    @Test
    fun adapterExecutesValidatesCachesAndMonitorsHealthAndErrors() = runBlocking {
        var mode = "OK"
        var networkCalls = 0
        val fakeClient = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                networkCalls++
                val req = chain.request()
                when (mode) {
                    "OK" -> Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body("""{"current":{"temperature_2m":29.4,"relative_humidity_2m":72,"wind_speed_10m":14.2},"latitude":19.07,"longitude":72.87}"""
                            .toResponseBody("application/json".toMediaType()))
                        .build()
                    "BAD_HTML" -> Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body("<html>not json</html>".toResponseBody("text/html".toMediaType()))
                        .build()
                    else -> Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(503)
                        .message("Service Unavailable")
                        .body("error".toResponseBody("text/plain".toMediaType()))
                        .build()
                }
            })
            .build()

        val engine = ApiHubEngine(httpClient = fakeClient)
        val weatherApi = ApiRegistry.findById("open_meteo")!!

        // 1. Live network call
        val first = engine.execute(weatherApi, "Mumbai", null, bypassCache = false)
        assertTrue(first.isSuccess)
        assertFalse(first.getOrThrow().fromCache)
        assertTrue(first.getOrThrow().summary.contains("29.4°C"))
        assertEquals(1, networkCalls)

        // 2. Cache hit avoids duplicate HTTP call
        val second = engine.execute(weatherApi, "Mumbai", null, bypassCache = false)
        assertTrue(second.isSuccess)
        assertTrue(second.getOrThrow().fromCache)
        assertEquals(1, networkCalls)
        assertEquals(ApiHealthState.HEALTHY, engine.healthMetrics.value["open_meteo"]?.healthState)
        assertEquals(1, engine.healthMetrics.value["open_meteo"]?.cacheHits)

        // 3. Invalid non-JSON payload is rejected cleanly
        mode = "BAD_HTML"
        val badJson = engine.execute(weatherApi, "Delhi", null, bypassCache = true)
        assertTrue(badJson.isFailure)
        assertEquals(ApiHealthState.ERROR, engine.healthMetrics.value["open_meteo"]?.healthState)

        // 4. HTTP 503 failure is logged
        mode = "HTTP_503"
        val httpErr = engine.execute(weatherApi, "Pune", null, bypassCache = true)
        assertTrue(httpErr.isFailure)
        assertNotNull(engine.apiLogs.value.firstOrNull { !it.success && it.httpStatus == 503 })
    }

    @Test
    fun unconfiguredKeyRequiredApisBlockCleanlyAndInjectSecretSafelyWithoutLogging() = runBlocking {
        var capturedUrl = ""
        var capturedHeader = ""
        val fakeClient = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                val req = chain.request()
                capturedUrl = req.url.toString()
                capturedHeader = req.header("X-Api-Key").orEmpty()
                val body = when {
                    "openweathermap" in capturedUrl -> """{"name":"Mumbai","main":{"temp":30.0,"humidity":68},"weather":[{"description":"clear sky"}]}"""
                    else -> """{"status":"ok","articles":[{"title":"Android Release"}]}"""
                }
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(body.toResponseBody("application/json".toMediaType()))
                    .build()
            })
            .build()

        val engine = ApiHubEngine(httpClient = fakeClient)
        val owm = ApiRegistry.findById("openweathermap")!!
        val newsApi = ApiRegistry.findById("newsapi")!!

        // Initial state for key-required APIs must be UNCONFIGURED
        assertEquals(ApiHealthState.UNCONFIGURED, engine.healthMetrics.value["openweathermap"]?.healthState)

        // Missing credential fails immediately without hitting network
        val missingRes = engine.execute(owm, "Mumbai", null)
        assertTrue(missingRes.isFailure)
        assertEquals("", capturedUrl)
        assertEquals(ApiHealthState.UNCONFIGURED, engine.healthMetrics.value["openweathermap"]?.healthState)

        // Query-param key injection works and never logs secret in ApiCallLog
        val testToken = "test_only_token_xyz"
        val okOwm = engine.execute(owm, "Mumbai", testToken)
        assertTrue(okOwm.isSuccess)
        assertTrue(capturedUrl.contains("appid=$testToken"))
        assertFalse(engine.apiLogs.value.first().requestSummary.contains(testToken))

        // Header key injection works for X-Api-Key APIs
        val okNews = engine.execute(newsApi, "technology", testToken)
        assertTrue(okNews.isSuccess)
        assertEquals(testToken, capturedHeader)
    }

    @Test
    fun batchTestSeparatesWorkingFailedUnconfiguredAndDisabledApis() = runBlocking {
        val fakeClient = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                val req = chain.request()
                val url = req.url.toString()
                val failThis = "coingecko" in url
                if (failThis) {
                    Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(429)
                        .message("Too Many Requests")
                        .body("rate limited".toResponseBody("text/plain".toMediaType()))
                        .build()
                } else {
                    val json = if (url.contains("topstories") || url.contains("search/shows") ||
                        url.contains("cheapshark") || url.contains("nager") || url.contains("huggingface") ||
                        url.contains("nominatim") || url.contains("dictionaryapi")
                    ) {
                        """[{"id":1,"title":"Mock OK"}]"""
                    } else {
                        """{"slip":{"advice":"OK"},"fact":"OK","title":"OK","extract":"OK","results":[],"docs":[],"items":[],"rates":{"INR":84.0},"current":{"temperature_2m":25.0,"relative_humidity_2m":50,"wind_speed_10m":10.0},"message":"https://dog.ceo/ok.jpg","status":"success","name":"pikachu","id":25,"base_experience":112}"""
                    }
                    Response.Builder()
                        .request(req)
                        .protocol(Protocol.HTTP_1_1)
                        .code(200)
                        .message("OK")
                        .body(json.toResponseBody("application/json".toMediaType()))
                        .build()
                }
            })
            .build()

        val engine = ApiHubEngine(httpClient = fakeClient)
        val report = engine.testAllIntegrations(
            credentials = emptyMap(),
            disabledApiIds = setOf("advice_slip"),
        )

        assertEquals(ApiRegistry.catalog.size, report.totalCount)
        assertEquals(1, report.disabled.size)
        assertEquals("advice_slip", report.disabled.first().entry.id)
        assertEquals(6, report.unconfigured.size)
        assertTrue(report.failed.any { it.entry.id == "coingecko_crypto" && it.healthState == ApiHealthState.RATE_LIMITED })
        assertTrue(report.working.any { it.entry.id == "open_meteo" })
    }

    @Test
    fun rateLimiterEnforcesPerMinuteQuota() = runBlocking {
        val fakeClient = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("""{"slip":{"id":1,"advice":"Ship verified code."}}"""
                        .toResponseBody("application/json".toMediaType()))
                    .build()
            })
            .build()

        val tightApi = ApiRegistry.findById("advice_slip")!!.copy(rateLimitPerMinute = 2)
        val engine = ApiHubEngine(httpClient = fakeClient, rateLimiter = ApiRateLimiter())

        assertTrue(engine.execute(tightApi, "a", null, bypassCache = true).isSuccess)
        assertTrue(engine.execute(tightApi, "b", null, bypassCache = true).isSuccess)
        val third = engine.execute(tightApi, "c", null, bypassCache = true)
        assertTrue(third.isFailure)
        assertEquals(ApiHealthState.RATE_LIMITED, engine.healthMetrics.value[tightApi.id]?.healthState)
    }
}
