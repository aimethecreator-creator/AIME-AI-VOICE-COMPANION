package com.example.ui

import android.app.Application
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.AimeApplication
import com.example.ai.DeviceMemoryTelemetry
import com.example.ai.download.ModelInstallState
import com.example.ai.model.ModelArtifactSpec
import com.example.data.local.ConversationEntity
import com.example.data.local.MemoryEntity
import com.example.data.local.MessageEntity
import com.example.data.repository.CompanionSettings
import com.example.service.VoiceCompanionService
import com.example.service.VoiceSessionUiState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AimeViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as AimeApplication
    private val coordinator = app.voiceCoordinator
    private val conversationRepo = app.conversationRepository
    private val memoryRepo = app.memoryRepository
    private val settingsRepo = app.settingsRepository
    private val modelManager = app.modelDownloadManager
    private val memoryOrchestrator = app.memoryOrchestrator

    val voiceState: StateFlow<VoiceSessionUiState> = coordinator.sessionState

    val memoryTelemetry: StateFlow<DeviceMemoryTelemetry> = memoryOrchestrator.telemetry

    val settings: StateFlow<CompanionSettings> = settingsRepo.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = CompanionSettings()
    )

    val conversations: StateFlow<List<ConversationEntity>> = conversationRepo.conversations.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    private val _selectedConversationId = MutableStateFlow<Long?>(null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeMessages: StateFlow<List<MessageEntity>> = _selectedConversationId
        .flatMapLatest { id ->
            val resolvedId = id ?: voiceState.value.activeConversationId
            if (resolvedId == null) flowOf(emptyList())
            else conversationRepo.observeMessages(resolvedId)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val memories: StateFlow<List<MemoryEntity>> = memoryRepo.memories.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val modelStates: StateFlow<Map<String, ModelInstallState>> = modelManager.states

    init {
        viewModelScope.launch {
            val existing = conversationRepo.ensureActiveConversation(settings.value.languageCode)
            _selectedConversationId.value = existing
            coordinator.setActiveConversationId(existing)
        }
    }

    fun startVoiceConversation() {
        ContextCompat.startForegroundService(app, VoiceCompanionService.startIntent(app))
        memoryOrchestrator.refresh()
    }

    fun pauseVoiceConversation() {
        app.startService(VoiceCompanionService.pauseIntent(app))
    }

    fun resumeVoiceConversation() {
        ContextCompat.startForegroundService(app, VoiceCompanionService.resumeIntent(app))
    }

    fun stopVoiceConversation() {
        app.startService(VoiceCompanionService.stopIntent(app))
        memoryOrchestrator.refresh()
    }

    fun sendTextPrompt(text: String) {
        coordinator.submitTextTurn(text)
    }

    fun startNewConversation() {
        viewModelScope.launch {
            val id = conversationRepo.createConversation(
                title = "Voice Session",
                languageCode = settings.value.languageCode
            )
            _selectedConversationId.value = id
            coordinator.setActiveConversationId(id)
        }
    }

    fun selectConversation(id: Long) {
        _selectedConversationId.value = id
        coordinator.setActiveConversationId(id)
    }

    fun deleteConversation(id: Long) {
        viewModelScope.launch {
            conversationRepo.deleteConversation(id)
            if (_selectedConversationId.value == id) {
                val nextId = conversationRepo.ensureActiveConversation(settings.value.languageCode)
                _selectedConversationId.value = nextId
                coordinator.setActiveConversationId(nextId)
            }
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            conversationRepo.clearAllHistory()
            val nextId = conversationRepo.ensureActiveConversation(settings.value.languageCode)
            _selectedConversationId.value = nextId
            coordinator.setActiveConversationId(nextId)
        }
    }

    fun addMemory(content: String, category: String) {
        viewModelScope.launch { memoryRepo.addMemory(content, category) }
    }

    fun toggleMemoryPinned(memory: MemoryEntity) {
        viewModelScope.launch { memoryRepo.togglePinned(memory) }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch { memoryRepo.deleteMemory(id) }
    }

    fun clearAllMemories() {
        viewModelScope.launch { memoryRepo.clearAllMemories() }
    }

    fun downloadModel(spec: ModelArtifactSpec) = modelManager.startDownload(spec)
    fun cancelModelDownload(modelId: String) = modelManager.cancelDownload(modelId)
    fun deleteModel(spec: ModelArtifactSpec) = modelManager.deleteModel(spec)
    fun availableStorageMb(): Long = modelManager.availableStorageMb()
    fun usedModelsStorageMb(): Long = modelManager.totalInstalledStorageMb()

    fun refreshMemoryStats() {
        memoryOrchestrator.refresh()
    }

    fun releaseUnusedNativeMemory() {
        viewModelScope.launch { memoryOrchestrator.releaseUnused(keepVad = false) }
    }

    fun setLanguage(code: String) = viewModelScope.launch { settingsRepo.setLanguage(code) }
    fun setCpuThreads(threads: Int) = viewModelScope.launch { settingsRepo.setCpuThreads(threads) }
    fun setContextWindow(size: Int) = viewModelScope.launch { settingsRepo.setContextWindowSize(size) }
    fun setLowMemorySequential(enabled: Boolean) = viewModelScope.launch { settingsRepo.setLowMemorySequentialMode(enabled) }
    fun setUseMmap(enabled: Boolean) = viewModelScope.launch { settingsRepo.setUseMmap(enabled) }
    fun setSystemTtsFallback(enabled: Boolean) = viewModelScope.launch { settingsRepo.setUseSystemTtsFallback(enabled) }
    fun setVadThreshold(threshold: Float) = viewModelScope.launch { settingsRepo.setVadThreshold(threshold) }
    fun setSpeechSpeed(speed: Float) = viewModelScope.launch { settingsRepo.setSpeechSpeed(speed) }
    fun setBackgroundContinue(enabled: Boolean) = viewModelScope.launch { settingsRepo.setBackgroundContinueEnabled(enabled) }
    fun setUseWakeLock(enabled: Boolean) = viewModelScope.launch { settingsRepo.setUsePartialWakeLock(enabled) }
    fun setSaveHistory(enabled: Boolean) = viewModelScope.launch { settingsRepo.setSaveHistoryLocally(enabled) }
    fun setInjectMemory(enabled: Boolean) = viewModelScope.launch { settingsRepo.setInjectPersistentMemory(enabled) }

    fun llamaSystemInfo(): String = app.llamaEngine.systemInfo()
}
