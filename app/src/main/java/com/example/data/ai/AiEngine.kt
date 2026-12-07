package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.AiProviderType
import com.example.data.model.ChatMessage
import com.example.data.model.ProviderTelemetry
import com.example.data.model.ThinkingMode
import com.example.data.model.ThinkingResolution
import com.example.data.prefs.RaphaelSettings
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

private const val TAG = "RaphaelAiEngine"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val SAFE_CACHE_TTL_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class AiStreamEvent(
    val accumulatedText: String,
    val providerUsed: AiProviderType,
    val modelUsed: String,
    val isComplete: Boolean,
    val fromCache: Boolean = false,
)

private data class CachedAiResponse(
    val text: String,
    val providerUsed: AiProviderType,
    val modelUsed: String,
    val cachedAtMillis: Long,
)

class AiEngine {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val responseCache = ConcurrentHashMap<String, CachedAiResponse>()
    private val inFlightKeys = ConcurrentHashMap<String, Long>()

    private val _telemetry = MutableStateFlow(
        mapOf(
            AiProviderType.GEMINI to ProviderTelemetry(AiProviderType.GEMINI, status = "App Check Ready"),
            AiProviderType.OPENAI to ProviderTelemetry(AiProviderType.OPENAI, status = "API Key Required"),
            AiProviderType.OPENROUTER to ProviderTelemetry(AiProviderType.OPENROUTER, status = "API Key Required"),
        )
    )
    val telemetry: StateFlow<Map<AiProviderType, ProviderTelemetry>> = _telemetry.asStateFlow()

    fun isDuplicateInFlight(cacheKey: String, windowMs: Long = 1_500L): Boolean {
        val now = System.currentTimeMillis()
        val prev = inFlightKeys[cacheKey]
        if (prev != null && (now - prev) < windowMs) return true
        inFlightKeys[cacheKey] = now
        return false
    }

    fun clearInFlight(cacheKey: String) {
        inFlightKeys.remove(cacheKey)
    }

    fun buildSafeCacheKey(
        provider: AiProviderType,
        modelName: String,
        thinkingMode: ThinkingMode,
        promptText: String,
        systemInstruction: String,
    ): String {
        val normalizedPrompt = promptText.trim().lowercase()
        val sysHash = systemInstruction.hashCode()
        return "${provider.name}|$modelName|${thinkingMode.name}|$sysHash|$normalizedPrompt"
    }

    private fun createGeminiModel(
        modelName: String,
        systemInstructionText: String?,
        thinkingMode: ThinkingMode = ThinkingMode.BALANCED,
    ): GenerativeModel {
        val safeModel = when (modelName) {
            "gemini-4-hydrogen", "gemini-3.5-flash-lite", "gemini-3.8-flash", "gemini-4-argon" -> modelName
            else -> "gemini-4-hydrogen"
        }
        val level = when (thinkingMode) {
            ThinkingMode.FAST -> ThinkingLevel.MINIMAL
            ThinkingMode.DEEP -> if (safeModel == "gemini-3.5-flash-lite") ThinkingLevel.MEDIUM else ThinkingLevel.HIGH
            ThinkingMode.BALANCED, ThinkingMode.AUTO ->
                if (safeModel == "gemini-3.5-flash-lite") ThinkingLevel.MINIMAL else ThinkingLevel.LOW
        }
        return Firebase.ai.generativeModel(
            modelName = safeModel,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = systemInstructionText?.takeIf { it.isNotBlank() }?.let {
                content { text(it) }
            },
        )
    }

    private val fallbackGeminiModelTemplate: GenerativeModel by lazy {
        createGeminiModel("gemini-3.5-flash-lite", null, ThinkingMode.FAST)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
        }
        return false
    }

    private fun updateTelemetry(
        provider: AiProviderType,
        status: String,
        latencyMs: Long? = null,
        isError: Boolean = false,
        errorMessage: String? = null,
    ) {
        val current = _telemetry.value.toMutableMap()
        val prev = current[provider] ?: ProviderTelemetry(provider)
        current[provider] = prev.copy(
            status = status,
            lastLatencyMs = latencyMs ?: prev.lastLatencyMs,
            requestCount = prev.requestCount + if (latencyMs != null || isError) 1 else 0,
            errorCount = prev.errorCount + if (isError) 1 else 0,
            lastError = errorMessage,
        )
        _telemetry.value = current
    }

    fun streamChatResponse(
        promptText: String,
        history: List<ChatMessage>,
        attachedImage: Bitmap?,
        attachedDocumentText: String?,
        systemInstruction: String,
        settings: RaphaelSettings,
        thinkingResolution: ThinkingResolution? = null,
        allowSafeCache: Boolean = false,
    ): Flow<AiStreamEvent> = flow {
        val provider = settings.selectedProvider
        val effectiveThinking = thinkingResolution?.resolvedMode
            ?: if (settings.thinkingMode == ThinkingMode.AUTO) ThinkingMode.BALANCED else settings.thinkingMode
        val effectiveGeminiModel = thinkingResolution?.recommendedGeminiModel ?: settings.geminiModel

        val fullPrompt = buildString {
            if (!attachedDocumentText.isNullOrBlank()) {
                append("[Attached Document Content]\n")
                append(attachedDocumentText.take(12000))
                append("\n\n")
            }
            append(promptText)
        }

        val canUseCache = allowSafeCache &&
            attachedImage == null &&
            attachedDocumentText.isNullOrBlank() &&
            history.isEmpty() &&
            (thinkingResolution?.allowCache != false)

        val cacheKey = if (canUseCache) {
            buildSafeCacheKey(provider, effectiveGeminiModel, effectiveThinking, fullPrompt, systemInstruction)
        } else null

        if (cacheKey != null) {
            val cached = responseCache[cacheKey]
            if (cached != null && (System.currentTimeMillis() - cached.cachedAtMillis) <= SAFE_CACHE_TTL_MS) {
                emit(
                    AiStreamEvent(
                        accumulatedText = cached.text,
                        providerUsed = cached.providerUsed,
                        modelUsed = cached.modelUsed,
                        isComplete = true,
                        fromCache = true,
                    )
                )
                return@flow
            }
        }

        var latestCompleted: AiStreamEvent? = null
        val startTime = System.currentTimeMillis()
        try {
            when (provider) {
                AiProviderType.GEMINI -> {
                    streamGeminiWithFailover(
                        promptText = fullPrompt,
                        history = history,
                        attachedImage = attachedImage,
                        systemInstruction = systemInstruction,
                        primaryModelName = effectiveGeminiModel,
                        thinkingMode = effectiveThinking,
                        timeoutMs = (settings.timeoutSeconds * 1000L).coerceIn(10_000L, 45_000L),
                    ).collect {
                        if (it.isComplete) latestCompleted = it
                        emit(it)
                    }
                    updateTelemetry(
                        AiProviderType.GEMINI,
                        status = "Connected",
                        latencyMs = System.currentTimeMillis() - startTime,
                    )
                }
                AiProviderType.OPENAI -> {
                    if (settings.openAiApiKey.isBlank()) {
                        if (settings.providerFallbackEnabled) {
                            Log.w(TAG, "OpenAI key not configured; failing over to Gemini")
                            streamGeminiWithFailover(
                                promptText = fullPrompt,
                                history = history,
                                attachedImage = attachedImage,
                                systemInstruction = systemInstruction,
                                primaryModelName = effectiveGeminiModel,
                                thinkingMode = effectiveThinking,
                                timeoutMs = PRIMARY_TIMEOUT_MS,
                            ).collect {
                                if (it.isComplete) latestCompleted = it
                                emit(it)
                            }
                        } else {
                            throw IllegalStateException("OpenAI API key is not configured in AI Providers.")
                        }
                    } else {
                        streamOpenAiCompatible(
                            endpoint = "https://api.openai.com/v1/chat/completions",
                            apiKey = settings.openAiApiKey,
                            model = settings.openAiModel,
                            provider = AiProviderType.OPENAI,
                            promptText = fullPrompt,
                            history = history,
                            systemInstruction = systemInstruction,
                            extraHeaders = emptyMap(),
                        ).collect {
                            if (it.isComplete) latestCompleted = it
                            emit(it)
                        }
                        updateTelemetry(
                            AiProviderType.OPENAI,
                            status = "Connected",
                            latencyMs = System.currentTimeMillis() - startTime,
                        )
                    }
                }
                AiProviderType.OPENROUTER -> {
                    if (settings.openRouterApiKey.isBlank()) {
                        if (settings.providerFallbackEnabled) {
                            Log.w(TAG, "OpenRouter key not configured; failing over to Gemini")
                            streamGeminiWithFailover(
                                promptText = fullPrompt,
                                history = history,
                                attachedImage = attachedImage,
                                systemInstruction = systemInstruction,
                                primaryModelName = effectiveGeminiModel,
                                thinkingMode = effectiveThinking,
                                timeoutMs = PRIMARY_TIMEOUT_MS,
                            ).collect {
                                if (it.isComplete) latestCompleted = it
                                emit(it)
                            }
                        } else {
                            throw IllegalStateException("OpenRouter API key is not configured in AI Providers.")
                        }
                    } else {
                        streamOpenAiCompatible(
                            endpoint = "https://openrouter.ai/api/v1/chat/completions",
                            apiKey = settings.openRouterApiKey,
                            model = settings.openRouterModel,
                            provider = AiProviderType.OPENROUTER,
                            promptText = fullPrompt,
                            history = history,
                            systemInstruction = systemInstruction,
                            extraHeaders = mapOf("X-Title" to "RAPHAEL AI Assistant"),
                        ).collect {
                            if (it.isComplete) latestCompleted = it
                            emit(it)
                        }
                        updateTelemetry(
                            AiProviderType.OPENROUTER,
                            status = "Connected",
                            latencyMs = System.currentTimeMillis() - startTime,
                        )
                    }
                }
            }
            if (cacheKey != null && latestCompleted != null && latestCompleted!!.accumulatedText.isNotBlank()) {
                responseCache[cacheKey] = CachedAiResponse(
                    text = latestCompleted!!.accumulatedText,
                    providerUsed = latestCompleted!!.providerUsed,
                    modelUsed = latestCompleted!!.modelUsed,
                    cachedAtMillis = System.currentTimeMillis(),
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            updateTelemetry(
                provider = provider,
                status = "Error",
                isError = true,
                errorMessage = e.localizedMessage ?: "Provider error",
            )
            if (provider != AiProviderType.GEMINI && settings.providerFallbackEnabled) {
                Log.w(TAG, "${provider.displayName} failed; falling back to Google Gemini", e)
                streamGeminiWithFailover(
                    promptText = fullPrompt,
                    history = history,
                    attachedImage = attachedImage,
                    systemInstruction = systemInstruction,
                    primaryModelName = effectiveGeminiModel,
                    thinkingMode = effectiveThinking,
                    timeoutMs = PRIMARY_TIMEOUT_MS,
                ).collect { emit(it) }
                return@flow
            }
            throw e
        }
    }.flowOn(Dispatchers.IO)

    private fun streamGeminiWithFailover(
        promptText: String,
        history: List<ChatMessage>,
        attachedImage: Bitmap?,
        systemInstruction: String,
        primaryModelName: String,
        thinkingMode: ThinkingMode,
        timeoutMs: Long,
    ): Flow<AiStreamEvent> = flow {
        val primary = createGeminiModel(primaryModelName, systemInstruction, thinkingMode)
        val fallback = createGeminiModel("gemini-3.5-flash-lite", systemInstruction, ThinkingMode.FAST)

        val geminiHistory: List<Content> = history
            .filter { !it.failed && it.content.isNotBlank() && (it.role == "user" || it.role == "model") }
            .takeLast(16)
            .map { msg ->
                content(msg.role) { text(msg.content) }
            }

        val inputContent = content("user") {
            if (attachedImage != null) {
                image(attachedImage)
            }
            text(promptText)
        }

        suspend fun runAttempt(model: GenerativeModel, modelId: String, attemptTimeout: Long): String {
            val buffer = StringBuilder()
            withTimeout(attemptTimeout) {
                val flowStream = if (geminiHistory.isNotEmpty() && attachedImage == null) {
                    model.startChat(history = geminiHistory).sendMessageStream(promptText)
                } else {
                    model.generateContentStream(inputContent)
                }
                flowStream.collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                        emit(
                            AiStreamEvent(
                                accumulatedText = buffer.toString(),
                                providerUsed = AiProviderType.GEMINI,
                                modelUsed = modelId,
                                isComplete = false,
                            )
                        )
                    }
                }
            }
            return buffer.toString()
        }

        val finalResult: Pair<String, String> = try {
            val text = runAttempt(primary, primaryModelName, timeoutMs)
            text to primaryModelName
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary Gemini model timed out; failing over to gemini-3.5-flash-lite", e)
            val text = runAttempt(fallback, "gemini-3.5-flash-lite", FALLBACK_TIMEOUT_MS)
            text to "gemini-3.5-flash-lite"
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e) || primaryModelName == "gemini-3.5-flash-lite") {
                throw e
            }
            Log.w(TAG, "Primary Gemini model transient failure; failing over to gemini-3.5-flash-lite", e)
            val text = runAttempt(fallback, "gemini-3.5-flash-lite", FALLBACK_TIMEOUT_MS)
            text to "gemini-3.5-flash-lite"
        }

        if (finalResult.first.isBlank()) {
            throw IllegalStateException("Model returned an empty response.")
        }
        emit(
            AiStreamEvent(
                accumulatedText = finalResult.first,
                providerUsed = AiProviderType.GEMINI,
                modelUsed = finalResult.second,
                isComplete = true,
            )
        )
    }

    private fun streamOpenAiCompatible(
        endpoint: String,
        apiKey: String,
        model: String,
        provider: AiProviderType,
        promptText: String,
        history: List<ChatMessage>,
        systemInstruction: String,
        extraHeaders: Map<String, String>,
    ): Flow<AiStreamEvent> = flow {
        val messages = JSONArray().apply {
            if (systemInstruction.isNotBlank()) {
                put(JSONObject().put("role", "system").put("content", systemInstruction))
            }
            history.filter { !it.failed && it.content.isNotBlank() }.takeLast(14).forEach { msg ->
                val mappedRole = if (msg.role == "model") "assistant" else "user"
                put(JSONObject().put("role", mappedRole).put("content", msg.content))
            }
            put(JSONObject().put("role", "user").put("content", promptText))
        }

        val bodyJson = JSONObject()
            .put("model", model)
            .put("messages", messages)
            .put("stream", true)

        val requestBuilder = Request.Builder()
            .url(endpoint)
            .addHeader("Authorization", "Bearer $apiKey")
            .addHeader("Content-Type", "application/json")
        extraHeaders.forEach { (k, v) -> requestBuilder.addHeader(k, v) }

        val request = requestBuilder
            .post(bodyJson.toString().toRequestBody("application/json".toMediaType()))
            .build()

        val response = httpClient.newCall(request).execute()
        response.use { resp ->
            if (!resp.isSuccessful) {
                val errBody = resp.body?.string().orEmpty().take(300)
                throw IllegalStateException("${provider.displayName} HTTP ${resp.code}: $errBody")
            }
            val body = resp.body ?: throw IllegalStateException("Empty response body from ${provider.displayName}")
            val buffer = StringBuilder()
            BufferedReader(InputStreamReader(body.byteStream())).use { reader ->
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val line = reader.readLine() ?: break
                    if (!line.startsWith("data:")) continue
                    val data = line.removePrefix("data:").trim()
                    if (data == "[DONE]") break
                    if (data.isBlank()) continue
                    try {
                        val json = JSONObject(data)
                        val choices = json.optJSONArray("choices") ?: continue
                        if (choices.length() > 0) {
                            val deltaObj = choices.getJSONObject(0).optJSONObject("delta")
                            val delta = deltaObj?.optString("content", "").orEmpty()
                            if (delta.isNotEmpty()) {
                                buffer.append(delta)
                                emit(
                                    AiStreamEvent(
                                        accumulatedText = buffer.toString(),
                                        providerUsed = provider,
                                        modelUsed = model,
                                        isComplete = false,
                                    )
                                )
                            }
                        }
                    } catch (_: Exception) {
                        // Ignore malformed SSE keepalive frames
                    }
                }
            }
            if (buffer.isBlank()) {
                throw IllegalStateException("${provider.displayName} returned an empty stream.")
            }
            emit(
                AiStreamEvent(
                    accumulatedText = buffer.toString(),
                    providerUsed = provider,
                    modelUsed = model,
                    isComplete = true,
                )
            )
        }
    }

    suspend fun testConnection(
        provider: AiProviderType,
        settings: RaphaelSettings,
    ): Result<String> = withContext(Dispatchers.IO) {
        val start = System.currentTimeMillis()
        try {
            when (provider) {
                AiProviderType.GEMINI -> {
                    val response = withTimeout(PRIMARY_TIMEOUT_MS) {
                        fallbackGeminiModelTemplate.generateContent("Reply with strictly: ONLINE")
                    }
                    val elapsed = System.currentTimeMillis() - start
                    val text = response.text?.trim().orEmpty()
                    updateTelemetry(AiProviderType.GEMINI, "Connected", elapsed)
                    Result.success("Gemini App Check verified (${elapsed}ms): $text")
                }
                AiProviderType.OPENAI -> {
                    if (settings.openAiApiKey.isBlank()) {
                        return@withContext Result.failure(IllegalStateException("Enter an OpenAI API key first."))
                    }
                    val req = Request.Builder()
                        .url("https://api.openai.com/v1/models")
                        .addHeader("Authorization", "Bearer ${settings.openAiApiKey}")
                        .get()
                        .build()
                    httpClient.newCall(req).execute().use { resp ->
                        val elapsed = System.currentTimeMillis() - start
                        if (resp.isSuccessful) {
                            updateTelemetry(AiProviderType.OPENAI, "Connected", elapsed)
                            Result.success("OpenAI verified (${elapsed}ms)")
                        } else {
                            val msg = "OpenAI HTTP ${resp.code}"
                            updateTelemetry(AiProviderType.OPENAI, "Error", isError = true, errorMessage = msg)
                            Result.failure(IllegalStateException(msg))
                        }
                    }
                }
                AiProviderType.OPENROUTER -> {
                    if (settings.openRouterApiKey.isBlank()) {
                        return@withContext Result.failure(IllegalStateException("Enter an OpenRouter API key first."))
                    }
                    val req = Request.Builder()
                        .url("https://openrouter.ai/api/v1/auth/key")
                        .addHeader("Authorization", "Bearer ${settings.openRouterApiKey}")
                        .get()
                        .build()
                    httpClient.newCall(req).execute().use { resp ->
                        val elapsed = System.currentTimeMillis() - start
                        if (resp.isSuccessful) {
                            updateTelemetry(AiProviderType.OPENROUTER, "Connected", elapsed)
                            Result.success("OpenRouter verified (${elapsed}ms)")
                        } else {
                            val msg = "OpenRouter HTTP ${resp.code}"
                            updateTelemetry(AiProviderType.OPENROUTER, "Error", isError = true, errorMessage = msg)
                            Result.failure(IllegalStateException(msg))
                        }
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Connection test failed for $provider", e)
            updateTelemetry(provider, "Error", isError = true, errorMessage = e.localizedMessage)
            Result.failure(e)
        }
    }
}
