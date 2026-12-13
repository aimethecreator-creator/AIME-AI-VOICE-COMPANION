package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.aimeDataStore: DataStore<Preferences> by preferencesDataStore(name = "aime_settings")

data class CompanionSettings(
    val languageCode: String = "en",
    val cpuThreads: Int = 4,
    val contextWindowSize: Int = 512,
    val lowMemorySequentialMode: Boolean = true,
    val useMmap: Boolean = true,
    val useSystemTtsFallback: Boolean = false,
    val vadThreshold: Float = 0.50f,
    val speechSpeed: Float = 1.0f,
    val backgroundContinueEnabled: Boolean = true,
    val usePartialWakeLock: Boolean = true,
    val saveHistoryLocally: Boolean = true,
    val injectPersistentMemory: Boolean = true
)

class SettingsRepository(private val context: Context) {
    private object Keys {
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val CPU_THREADS = intPreferencesKey("cpu_threads")
        val CONTEXT_WINDOW = intPreferencesKey("context_window")
        val LOW_MEM_SEQUENTIAL = booleanPreferencesKey("low_mem_sequential")
        val USE_MMAP = booleanPreferencesKey("use_mmap")
        val SYSTEM_TTS_FALLBACK = booleanPreferencesKey("system_tts_fallback")
        val VAD_THRESHOLD = floatPreferencesKey("vad_threshold")
        val SPEECH_SPEED = floatPreferencesKey("speech_speed")
        val BACKGROUND_CONTINUE = booleanPreferencesKey("background_continue")
        val USE_WAKE_LOCK = booleanPreferencesKey("use_wake_lock")
        val SAVE_HISTORY = booleanPreferencesKey("save_history")
        val INJECT_MEMORY = booleanPreferencesKey("inject_memory")
    }

    val settings: Flow<CompanionSettings> = context.aimeDataStore.data.map { prefs ->
        CompanionSettings(
            languageCode = prefs[Keys.LANGUAGE_CODE] ?: "en",
            cpuThreads = prefs[Keys.CPU_THREADS] ?: 4,
            contextWindowSize = prefs[Keys.CONTEXT_WINDOW] ?: 512,
            lowMemorySequentialMode = prefs[Keys.LOW_MEM_SEQUENTIAL] ?: true,
            useMmap = prefs[Keys.USE_MMAP] ?: true,
            useSystemTtsFallback = prefs[Keys.SYSTEM_TTS_FALLBACK] ?: false,
            vadThreshold = prefs[Keys.VAD_THRESHOLD] ?: 0.50f,
            speechSpeed = prefs[Keys.SPEECH_SPEED] ?: 1.0f,
            backgroundContinueEnabled = prefs[Keys.BACKGROUND_CONTINUE] ?: true,
            usePartialWakeLock = prefs[Keys.USE_WAKE_LOCK] ?: true,
            saveHistoryLocally = prefs[Keys.SAVE_HISTORY] ?: true,
            injectPersistentMemory = prefs[Keys.INJECT_MEMORY] ?: true
        )
    }

    suspend fun setLanguage(code: String) = update { it[Keys.LANGUAGE_CODE] = code }
    suspend fun setCpuThreads(threads: Int) = update { it[Keys.CPU_THREADS] = threads.coerceIn(1, 8) }
    suspend fun setContextWindowSize(size: Int) = update { it[Keys.CONTEXT_WINDOW] = size.coerceIn(256, 2048) }
    suspend fun setLowMemorySequentialMode(enabled: Boolean) = update { it[Keys.LOW_MEM_SEQUENTIAL] = enabled }
    suspend fun setUseMmap(enabled: Boolean) = update { it[Keys.USE_MMAP] = enabled }
    suspend fun setUseSystemTtsFallback(enabled: Boolean) = update { it[Keys.SYSTEM_TTS_FALLBACK] = enabled }
    suspend fun setVadThreshold(threshold: Float) = update { it[Keys.VAD_THRESHOLD] = threshold.coerceIn(0.2f, 0.9f) }
    suspend fun setSpeechSpeed(speed: Float) = update { it[Keys.SPEECH_SPEED] = speed.coerceIn(0.75f, 1.35f) }
    suspend fun setBackgroundContinueEnabled(enabled: Boolean) = update { it[Keys.BACKGROUND_CONTINUE] = enabled }
    suspend fun setUsePartialWakeLock(enabled: Boolean) = update { it[Keys.USE_WAKE_LOCK] = enabled }
    suspend fun setSaveHistoryLocally(enabled: Boolean) = update { it[Keys.SAVE_HISTORY] = enabled }
    suspend fun setInjectPersistentMemory(enabled: Boolean) = update { it[Keys.INJECT_MEMORY] = enabled }

    private suspend fun update(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.aimeDataStore.edit(block)
    }
}
