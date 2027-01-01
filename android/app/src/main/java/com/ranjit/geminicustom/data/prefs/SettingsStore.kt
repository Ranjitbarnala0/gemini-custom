package com.ranjit.geminicustom.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.gcDataStore by preferencesDataStore(name = "gemini_custom_prefs")

data class AppPrefs(
    val gatewayUrl: String = "http://192.168.1.176:8400",
    val bearerToken: String = "",
    val defaultProvider: String = "google",
    val defaultModel: String = "gemini-4-carbon",
    val defaultTemperament: String = "kindred",
    val defaultDensityPreset: String = "dense_600k",
    val themeMode: String = "pure_black",
    val soulCandor: String = "0.85",
    val soulStillness: String = "0.45",
    val soulDryWit: String = "0.62",
    val soulExpansiveness: String = "0.50",
    val soulPushback: String = "0.80",
    val soulAttunement: String = "0.78",
    val notificationsEnabled: Boolean = true,
    val autoSpeakReplies: Boolean = false,
    val voiceSpeed: Float = 1.0f,
    val voiceId: String = "puck",
    val reasoningEffort: String = "high",
    val autoDownloadUpdates: Boolean = true,
    // Optional local API keys powering standalone direct-on-phone 5G chat when away from Gateway
    val localGeminiKey: String = "",
    val localOpenAiKey: String = "",
    val localAnthropicKey: String = "",
)

class SettingsStore(private val context: Context) {
    private object Keys {
        val GATEWAY_URL = stringPreferencesKey("gateway_url")
        val BEARER_TOKEN = stringPreferencesKey("bearer_token")
        val PROVIDER = stringPreferencesKey("default_provider")
        val MODEL = stringPreferencesKey("default_model")
        val TEMPERAMENT = stringPreferencesKey("default_temperament")
        val PRESET = stringPreferencesKey("default_preset")
        val THEME = stringPreferencesKey("theme_mode")
        val CANDOR = stringPreferencesKey("soul_candor")
        val STILLNESS = stringPreferencesKey("soul_stillness")
        val DRY_WIT = stringPreferencesKey("soul_dry_wit")
        val EXPANSIVENESS = stringPreferencesKey("soul_expansiveness")
        val PUSHBACK = stringPreferencesKey("soul_pushback")
        val ATTUNEMENT = stringPreferencesKey("soul_attunement")
        val NOTIFICATIONS = booleanPreferencesKey("notifications_enabled")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak_replies")
        val VOICE_SPEED = floatPreferencesKey("voice_speed")
        val VOICE_ID = stringPreferencesKey("voice_id")
        val REASONING_EFFORT = stringPreferencesKey("reasoning_effort")
        val AUTO_DOWNLOAD_UPDATES = booleanPreferencesKey("auto_download_updates")
        val LOCAL_GEMINI_KEY = stringPreferencesKey("local_gemini_key")
        val LOCAL_OPENAI_KEY = stringPreferencesKey("local_openai_key")
        val LOCAL_ANTHROPIC_KEY = stringPreferencesKey("local_anthropic_key")
    }

    val prefs: Flow<AppPrefs> = context.gcDataStore.data.map { p ->
        val savedUrl = p[Keys.GATEWAY_URL]
        // Automatically migrate old dummy 100.64.0.1 default to real LAN IP
        val resolvedUrl = if (savedUrl.isNullOrBlank() || savedUrl == "http://100.64.0.1:8400") {
            "http://192.168.1.176:8400"
        } else {
            savedUrl
        }
        AppPrefs(
            gatewayUrl = resolvedUrl,
            bearerToken = p[Keys.BEARER_TOKEN] ?: "",
            // Auto-migrate away from detached Antigravity (`google-sub`) provider
            defaultProvider = (p[Keys.PROVIDER] ?: "google").let { if (it == "google-sub") "google" else it },
            defaultModel = (p[Keys.MODEL] ?: "gemini-4-carbon").let { if (it == "agy-default" || it == "gemini-sub-default") "gemini-4-carbon" else it },
            defaultTemperament = p[Keys.TEMPERAMENT] ?: "kindred",
            defaultDensityPreset = p[Keys.PRESET] ?: "dense_600k",
            themeMode = p[Keys.THEME] ?: "pure_black",
            soulCandor = p[Keys.CANDOR] ?: "0.85",
            soulStillness = p[Keys.STILLNESS] ?: "0.45",
            soulDryWit = p[Keys.DRY_WIT] ?: "0.62",
            soulExpansiveness = p[Keys.EXPANSIVENESS] ?: "0.50",
            soulPushback = p[Keys.PUSHBACK] ?: "0.80",
            soulAttunement = p[Keys.ATTUNEMENT] ?: "0.78",
            notificationsEnabled = p[Keys.NOTIFICATIONS] ?: true,
            autoSpeakReplies = p[Keys.AUTO_SPEAK] ?: false,
            voiceSpeed = p[Keys.VOICE_SPEED] ?: 1.0f,
            voiceId = when (val raw = p[Keys.VOICE_ID]) {
                null, "", "andrew" -> "puck"
                "ava" -> "kore"
                "brian" -> "charon"
                "emma" -> "fola"
                "sonia" -> "sulafat"
                "neerja" -> "achird"
                else -> raw
            },
            reasoningEffort = p[Keys.REASONING_EFFORT] ?: "high",
            autoDownloadUpdates = p[Keys.AUTO_DOWNLOAD_UPDATES] ?: true,
            localGeminiKey = p[Keys.LOCAL_GEMINI_KEY] ?: "",
            localOpenAiKey = p[Keys.LOCAL_OPENAI_KEY] ?: "",
            localAnthropicKey = p[Keys.LOCAL_ANTHROPIC_KEY] ?: "",
        )
    }

    suspend fun updateConnection(url: String, token: String) {
        context.gcDataStore.edit {
            it[Keys.GATEWAY_URL] = url.trim().trimEnd('/')
            it[Keys.BEARER_TOKEN] = token.trim()
        }
    }

    suspend fun updateLocalApiKey(provider: String, apiKey: String) {
        val cleaned = apiKey.trim()
        context.gcDataStore.edit {
            when (provider) {
                "google" -> it[Keys.LOCAL_GEMINI_KEY] = cleaned
                "openai" -> it[Keys.LOCAL_OPENAI_KEY] = cleaned
                "anthropic" -> it[Keys.LOCAL_ANTHROPIC_KEY] = cleaned
            }
        }
    }

    suspend fun updateDefaults(provider: String, model: String, temperament: String, preset: String) {
        context.gcDataStore.edit {
            it[Keys.PROVIDER] = provider
            it[Keys.MODEL] = model
            it[Keys.TEMPERAMENT] = temperament
            it[Keys.PRESET] = preset
        }
    }

    suspend fun updateTheme(mode: String) {
        context.gcDataStore.edit { it[Keys.THEME] = mode }
    }

    suspend fun updateNotifications(enabled: Boolean) {
        context.gcDataStore.edit { it[Keys.NOTIFICATIONS] = enabled }
    }

    suspend fun updateVoiceSettings(autoSpeak: Boolean, speed: Float, voiceId: String? = null) {
        context.gcDataStore.edit {
            it[Keys.AUTO_SPEAK] = autoSpeak
            it[Keys.VOICE_SPEED] = speed.coerceIn(0.75f, 2.5f)
            if (!voiceId.isNullOrBlank()) it[Keys.VOICE_ID] = voiceId
        }
    }

    suspend fun updateReasoningEffort(effort: String) {
        val clean = effort.trim().lowercase().let { if (it in setOf("none", "low", "medium", "high", "xhigh")) it else "high" }
        context.gcDataStore.edit { it[Keys.REASONING_EFFORT] = clean }
    }

    suspend fun updateAutoDownloadUpdates(enabled: Boolean) {
        context.gcDataStore.edit { it[Keys.AUTO_DOWNLOAD_UPDATES] = enabled }
    }

    suspend fun updateSoulVector(
        candor: Float,
        stillness: Float,
        dryWit: Float,
        expansiveness: Float,
        pushback: Float,
        attunement: Float,
    ) {
        context.gcDataStore.edit {
            it[Keys.CANDOR] = candor.toString()
            it[Keys.STILLNESS] = stillness.toString()
            it[Keys.DRY_WIT] = dryWit.toString()
            it[Keys.EXPANSIVENESS] = expansiveness.toString()
            it[Keys.PUSHBACK] = pushback.toString()
            it[Keys.ATTUNEMENT] = attunement.toString()
        }
    }
}
