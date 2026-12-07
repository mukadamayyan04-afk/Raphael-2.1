package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AiProviderType
import com.example.data.model.HumorPreference
import com.example.data.model.PersonalityProfile
import com.example.data.model.ResponseLength
import com.example.data.model.VoiceLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.raphaelDataStore: DataStore<Preferences> by preferencesDataStore(name = "raphael_settings")

data class RaphaelSettings(
    val selectedProvider: AiProviderType = AiProviderType.GEMINI,
    val geminiModel: String = "gemini-4-hydrogen",
    val openAiModel: String = "gpt-4o-mini",
    val openRouterModel: String = "google/gemini-2.0-flash-001",
    val openAiApiKey: String = "",
    val openRouterApiKey: String = "",
    val providerFallbackEnabled: Boolean = true,
    val timeoutSeconds: Int = 25,
    val voiceLanguage: VoiceLanguage = VoiceLanguage.ENGLISH,
    val preferFemaleVoice: Boolean = true,
    val ttsSpeechRate: Float = 1.0f,
    val ttsPitch: Float = 1.05f,
    val autoSpeakResponses: Boolean = false,
    val wakePhrase: String = "Hey Raphael",
    val wakePhraseDetectionEnabled: Boolean = false,
    val hologramHighDetail: Boolean = true,
    val hologramShowParticles: Boolean = true,
    val pageSize: Int = 26,
    val autoMemoryEnabled: Boolean = true,
    val privacyRedactSensitiveNotifications: Boolean = true,
    val notificationAnnounceEnabled: Boolean = false,
    val allowedNotificationApps: String = "com.whatsapp,com.google.android.gm,com.android.mms",
    val featureVoiceEnabled: Boolean = true,
    val featureAgentsEnabled: Boolean = true,
    val featurePluginsEnabled: Boolean = true,
    val featureAutomationEnabled: Boolean = true,
    val recentSearches: List<String> = listOf("Redmi 13 5G", "GitHub", "Coroutines"),
    val gitHubToken: String = "",
    val pluginTokens: Map<String, String> = emptyMap(),
    // Guest & Session Identity
    val isGuestSession: Boolean = false,
    val guestUid: String = "",
    // Emotional Intelligence Engine
    val eiEnabled: Boolean = true,
    val eiShowTransparency: Boolean = true,
    val eiMoodCheckInEnabled: Boolean = false,
    val lastMoodCheckIn: String = "Neutral",
    // Personality Engine
    val personalityProfile: PersonalityProfile = PersonalityProfile.ANALYTICAL,
    val responseLength: ResponseLength = ResponseLength.BALANCED,
    val humorPreference: HumorPreference = HumorPreference.NONE,
    // Parallel Multi-Command Engine
    val maxConcurrentTasks: Int = 5,
    val continuousModeEnabled: Boolean = true,
    // API Hub Vault & Toggles
    val disabledApiIds: Set<String> = emptySet(),
    val apiCredentials: Map<String, String> = emptyMap(),
)

class RaphaelPreferences(private val context: Context) {

    private object Keys {
        val SELECTED_PROVIDER = stringPreferencesKey("selected_provider")
        val GEMINI_MODEL = stringPreferencesKey("gemini_model")
        val OPENAI_MODEL = stringPreferencesKey("openai_model")
        val OPENROUTER_MODEL = stringPreferencesKey("openrouter_model")
        val OPENAI_KEY = stringPreferencesKey("openai_api_key")
        val OPENROUTER_KEY = stringPreferencesKey("openrouter_api_key")
        val PROVIDER_FALLBACK = booleanPreferencesKey("provider_fallback")
        val TIMEOUT_SECONDS = intPreferencesKey("timeout_seconds")
        val VOICE_LANGUAGE = stringPreferencesKey("voice_language")
        val PREFER_FEMALE_VOICE = booleanPreferencesKey("prefer_female_voice")
        val TTS_RATE = floatPreferencesKey("tts_rate")
        val TTS_PITCH = floatPreferencesKey("tts_pitch")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak")
        val WAKE_PHRASE = stringPreferencesKey("wake_phrase")
        val WAKE_PHRASE_ENABLED = booleanPreferencesKey("wake_phrase_enabled")
        val HOLOGRAM_HIGH_DETAIL = booleanPreferencesKey("hologram_high_detail")
        val HOLOGRAM_PARTICLES = booleanPreferencesKey("hologram_particles")
        val PAGE_SIZE = intPreferencesKey("page_size")
        val AUTO_MEMORY = booleanPreferencesKey("auto_memory")
        val REDACT_SENSITIVE_NOTIFS = booleanPreferencesKey("redact_sensitive_notifs")
        val NOTIF_ANNOUNCE = booleanPreferencesKey("notif_announce")
        val ALLOWED_NOTIF_APPS = stringPreferencesKey("allowed_notif_apps")
        val FEATURE_VOICE = booleanPreferencesKey("feature_voice")
        val FEATURE_AGENTS = booleanPreferencesKey("feature_agents")
        val FEATURE_PLUGINS = booleanPreferencesKey("feature_plugins")
        val FEATURE_AUTOMATION = booleanPreferencesKey("feature_automation")
        val RECENT_SEARCHES = stringPreferencesKey("recent_searches")
        val GITHUB_TOKEN = stringPreferencesKey("github_token")
        val IS_GUEST_SESSION = booleanPreferencesKey("is_guest_session")
        val GUEST_UID = stringPreferencesKey("guest_uid")
        val EI_ENABLED = booleanPreferencesKey("ei_enabled")
        val EI_SHOW_TRANSPARENCY = booleanPreferencesKey("ei_show_transparency")
        val EI_MOOD_CHECKIN_ENABLED = booleanPreferencesKey("ei_mood_checkin_enabled")
        val LAST_MOOD_CHECKIN = stringPreferencesKey("last_mood_checkin")
        val PERSONALITY_PROFILE = stringPreferencesKey("personality_profile")
        val RESPONSE_LENGTH = stringPreferencesKey("response_length")
        val HUMOR_PREFERENCE = stringPreferencesKey("humor_preference")
        val MAX_CONCURRENT_TASKS = intPreferencesKey("max_concurrent_tasks")
        val CONTINUOUS_MODE_ENABLED = booleanPreferencesKey("continuous_mode_enabled")
        val DISABLED_API_IDS = stringPreferencesKey("disabled_api_ids")
    }

    val settingsFlow: Flow<RaphaelSettings> = context.raphaelDataStore.data.map { prefs ->
        val provider = AiProviderType.entries.firstOrNull {
            it.name == prefs[Keys.SELECTED_PROVIDER]
        } ?: AiProviderType.GEMINI

        val lang = VoiceLanguage.entries.firstOrNull {
            it.name == prefs[Keys.VOICE_LANGUAGE]
        } ?: VoiceLanguage.ENGLISH

        val personality = PersonalityProfile.entries.firstOrNull {
            it.name == prefs[Keys.PERSONALITY_PROFILE]
        } ?: PersonalityProfile.ANALYTICAL

        val respLength = ResponseLength.entries.firstOrNull {
            it.name == prefs[Keys.RESPONSE_LENGTH]
        } ?: ResponseLength.BALANCED

        val humor = HumorPreference.entries.firstOrNull {
            it.name == prefs[Keys.HUMOR_PREFERENCE]
        } ?: HumorPreference.NONE

        val recent = prefs[Keys.RECENT_SEARCHES]
            ?.split("||")
            ?.filter { it.isNotBlank() }
            ?: listOf("Redmi 13 5G", "GitHub", "Coroutines")

        val disabledApis = prefs[Keys.DISABLED_API_IDS]
            ?.split("||")
            ?.filter { it.isNotBlank() }
            ?.toSet()
            ?: emptySet()

        val apiCreds = prefs.asMap().entries
            .filter { it.key.name.startsWith("api_hub_cred_") }
            .associate {
                it.key.name.removePrefix("api_hub_cred_") to (it.value as? String).orEmpty()
            }
            .filterValues { it.isNotBlank() }

        RaphaelSettings(
            selectedProvider = provider,
            geminiModel = prefs[Keys.GEMINI_MODEL] ?: "gemini-4-hydrogen",
            openAiModel = prefs[Keys.OPENAI_MODEL] ?: "gpt-4o-mini",
            openRouterModel = prefs[Keys.OPENROUTER_MODEL] ?: "google/gemini-2.0-flash-001",
            openAiApiKey = prefs[Keys.OPENAI_KEY] ?: "",
            openRouterApiKey = prefs[Keys.OPENROUTER_KEY] ?: "",
            providerFallbackEnabled = prefs[Keys.PROVIDER_FALLBACK] ?: true,
            timeoutSeconds = (prefs[Keys.TIMEOUT_SECONDS] ?: 25).coerceIn(10, 60),
            voiceLanguage = lang,
            preferFemaleVoice = prefs[Keys.PREFER_FEMALE_VOICE] ?: true,
            ttsSpeechRate = prefs[Keys.TTS_RATE] ?: 1.0f,
            ttsPitch = prefs[Keys.TTS_PITCH] ?: 1.05f,
            autoSpeakResponses = prefs[Keys.AUTO_SPEAK] ?: false,
            wakePhrase = prefs[Keys.WAKE_PHRASE] ?: "Hey Raphael",
            wakePhraseDetectionEnabled = prefs[Keys.WAKE_PHRASE_ENABLED] ?: false,
            hologramHighDetail = prefs[Keys.HOLOGRAM_HIGH_DETAIL] ?: true,
            hologramShowParticles = prefs[Keys.HOLOGRAM_PARTICLES] ?: true,
            pageSize = (prefs[Keys.PAGE_SIZE] ?: 26).coerceIn(10, 100),
            autoMemoryEnabled = prefs[Keys.AUTO_MEMORY] ?: true,
            privacyRedactSensitiveNotifications = prefs[Keys.REDACT_SENSITIVE_NOTIFS] ?: true,
            notificationAnnounceEnabled = prefs[Keys.NOTIF_ANNOUNCE] ?: false,
            allowedNotificationApps = prefs[Keys.ALLOWED_NOTIF_APPS]
                ?: "com.whatsapp,com.google.android.gm,com.android.mms",
            featureVoiceEnabled = prefs[Keys.FEATURE_VOICE] ?: true,
            featureAgentsEnabled = prefs[Keys.FEATURE_AGENTS] ?: true,
            featurePluginsEnabled = prefs[Keys.FEATURE_PLUGINS] ?: true,
            featureAutomationEnabled = prefs[Keys.FEATURE_AUTOMATION] ?: true,
            recentSearches = recent,
            gitHubToken = prefs[Keys.GITHUB_TOKEN] ?: "",
            isGuestSession = prefs[Keys.IS_GUEST_SESSION] ?: false,
            guestUid = prefs[Keys.GUEST_UID] ?: "",
            eiEnabled = prefs[Keys.EI_ENABLED] ?: true,
            eiShowTransparency = prefs[Keys.EI_SHOW_TRANSPARENCY] ?: true,
            eiMoodCheckInEnabled = prefs[Keys.EI_MOOD_CHECKIN_ENABLED] ?: false,
            lastMoodCheckIn = prefs[Keys.LAST_MOOD_CHECKIN] ?: "Neutral",
            personalityProfile = personality,
            responseLength = respLength,
            humorPreference = humor,
            maxConcurrentTasks = (prefs[Keys.MAX_CONCURRENT_TASKS] ?: 5).coerceIn(1, 10),
            continuousModeEnabled = prefs[Keys.CONTINUOUS_MODE_ENABLED] ?: true,
            disabledApiIds = disabledApis,
            apiCredentials = apiCreds,
        )
    }

    suspend fun startGuestSession(): String {
        var resolvedGuestUid = ""
        context.raphaelDataStore.edit { prefs ->
            val existing = prefs[Keys.GUEST_UID].orEmpty()
            resolvedGuestUid = existing.ifBlank {
                "guest_local_${UUID.randomUUID().toString().replace("-", "").take(12)}"
            }
            prefs[Keys.GUEST_UID] = resolvedGuestUid
            prefs[Keys.IS_GUEST_SESSION] = true
        }
        return resolvedGuestUid
    }

    suspend fun endGuestSession(clearGuestUid: Boolean = false) {
        context.raphaelDataStore.edit { prefs ->
            prefs[Keys.IS_GUEST_SESSION] = false
            if (clearGuestUid) {
                prefs.remove(Keys.GUEST_UID)
            }
        }
    }

    suspend fun updateEmotionalIntelligence(
        enabled: Boolean,
        showTransparency: Boolean,
        moodCheckInEnabled: Boolean,
        lastMoodCheckIn: String,
    ) {
        context.raphaelDataStore.edit {
            it[Keys.EI_ENABLED] = enabled
            it[Keys.EI_SHOW_TRANSPARENCY] = showTransparency
            it[Keys.EI_MOOD_CHECKIN_ENABLED] = moodCheckInEnabled
            it[Keys.LAST_MOOD_CHECKIN] = lastMoodCheckIn
        }
    }

    suspend fun updatePersonality(
        profile: PersonalityProfile,
        length: ResponseLength,
        humor: HumorPreference,
    ) {
        context.raphaelDataStore.edit {
            it[Keys.PERSONALITY_PROFILE] = profile.name
            it[Keys.RESPONSE_LENGTH] = length.name
            it[Keys.HUMOR_PREFERENCE] = humor.name
        }
    }

    suspend fun updateOrchestratorControls(maxConcurrentTasks: Int, continuousModeEnabled: Boolean) {
        context.raphaelDataStore.edit {
            it[Keys.MAX_CONCURRENT_TASKS] = maxConcurrentTasks.coerceIn(1, 10)
            it[Keys.CONTINUOUS_MODE_ENABLED] = continuousModeEnabled
        }
    }

    suspend fun setApiEnabled(apiId: String, enabled: Boolean) {
        context.raphaelDataStore.edit { prefs ->
            val current = prefs[Keys.DISABLED_API_IDS]
                ?.split("||")
                ?.filter { it.isNotBlank() }
                ?.toMutableSet()
                ?: mutableSetOf()
            if (enabled) current.remove(apiId) else current.add(apiId)
            prefs[Keys.DISABLED_API_IDS] = current.joinToString("||")
        }
    }

    suspend fun saveApiCredential(apiId: String, secret: String) {
        context.raphaelDataStore.edit { prefs ->
            val key = stringPreferencesKey("api_hub_cred_$apiId")
            if (secret.isBlank()) prefs.remove(key) else prefs[key] = secret.trim()
        }
    }

    suspend fun updateProvider(provider: AiProviderType) {
        context.raphaelDataStore.edit { it[Keys.SELECTED_PROVIDER] = provider.name }
    }

    suspend fun updateModels(geminiModel: String, openAiModel: String, openRouterModel: String) {
        context.raphaelDataStore.edit {
            it[Keys.GEMINI_MODEL] = geminiModel
            it[Keys.OPENAI_MODEL] = openAiModel
            it[Keys.OPENROUTER_MODEL] = openRouterModel
        }
    }

    suspend fun updateProviderKeys(openAiKey: String, openRouterKey: String) {
        context.raphaelDataStore.edit {
            it[Keys.OPENAI_KEY] = openAiKey.trim()
            it[Keys.OPENROUTER_KEY] = openRouterKey.trim()
        }
    }

    suspend fun updateProviderOptions(fallbackEnabled: Boolean, timeoutSeconds: Int) {
        context.raphaelDataStore.edit {
            it[Keys.PROVIDER_FALLBACK] = fallbackEnabled
            it[Keys.TIMEOUT_SECONDS] = timeoutSeconds.coerceIn(10, 60)
        }
    }

    suspend fun updateVoiceSettings(
        language: VoiceLanguage,
        preferFemale: Boolean,
        rate: Float,
        pitch: Float,
        autoSpeak: Boolean,
        wakePhrase: String,
        wakeEnabled: Boolean,
    ) {
        context.raphaelDataStore.edit {
            it[Keys.VOICE_LANGUAGE] = language.name
            it[Keys.PREFER_FEMALE_VOICE] = preferFemale
            it[Keys.TTS_RATE] = rate.coerceIn(0.6f, 1.8f)
            it[Keys.TTS_PITCH] = pitch.coerceIn(0.6f, 1.6f)
            it[Keys.AUTO_SPEAK] = autoSpeak
            it[Keys.WAKE_PHRASE] = wakePhrase.ifBlank { "Hey Raphael" }
            it[Keys.WAKE_PHRASE_ENABLED] = wakeEnabled
        }
    }

    suspend fun updateAppearanceAndPerformance(
        highDetail: Boolean,
        showParticles: Boolean,
        pageSize: Int,
    ) {
        context.raphaelDataStore.edit {
            it[Keys.HOLOGRAM_HIGH_DETAIL] = highDetail
            it[Keys.HOLOGRAM_PARTICLES] = showParticles
            it[Keys.PAGE_SIZE] = pageSize.coerceIn(10, 100)
        }
    }

    suspend fun updatePrivacyAndNotifications(
        autoMemory: Boolean,
        redactSensitive: Boolean,
        announceEnabled: Boolean,
        allowedApps: String,
    ) {
        context.raphaelDataStore.edit {
            it[Keys.AUTO_MEMORY] = autoMemory
            it[Keys.REDACT_SENSITIVE_NOTIFS] = redactSensitive
            it[Keys.NOTIF_ANNOUNCE] = announceEnabled
            it[Keys.ALLOWED_NOTIF_APPS] = allowedApps
        }
    }

    suspend fun updateFeatureFlags(
        voice: Boolean,
        agents: Boolean,
        plugins: Boolean,
        automation: Boolean,
    ) {
        context.raphaelDataStore.edit {
            it[Keys.FEATURE_VOICE] = voice
            it[Keys.FEATURE_AGENTS] = agents
            it[Keys.FEATURE_PLUGINS] = plugins
            it[Keys.FEATURE_AUTOMATION] = automation
        }
    }

    suspend fun addRecentSearch(query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        context.raphaelDataStore.edit { prefs ->
            val current = prefs[Keys.RECENT_SEARCHES]
                ?.split("||")
                ?.filter { it.isNotBlank() }
                ?.toMutableList()
                ?: mutableListOf("Redmi 13 5G", "GitHub", "Coroutines")
            current.removeAll { it.equals(clean, ignoreCase = true) }
            current.add(0, clean)
            prefs[Keys.RECENT_SEARCHES] = current.take(8).joinToString("||")
        }
    }

    suspend fun updateGitHubToken(token: String) {
        context.raphaelDataStore.edit { it[Keys.GITHUB_TOKEN] = token.trim() }
    }

    suspend fun savePluginCredential(pluginKey: String, credential: String) {
        context.raphaelDataStore.edit {
            it[stringPreferencesKey("plugin_cred_$pluginKey")] = credential.trim()
        }
    }

    fun observePluginCredential(pluginKey: String): Flow<String> {
        return context.raphaelDataStore.data.map { prefs ->
            prefs[stringPreferencesKey("plugin_cred_$pluginKey")] ?: ""
        }
    }
}
