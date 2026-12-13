package com.example

import android.app.Application
import com.example.ai.MemoryOrchestrator
import com.example.ai.download.ModelDownloadManager
import com.example.ai.llama.LlamaCppEngine
import com.example.ai.sherpa.SherpaOnnxEngine
import com.example.data.local.AimeDatabase
import com.example.data.repository.ConversationRepository
import com.example.data.repository.MemoryRepository
import com.example.data.repository.SettingsRepository
import com.example.service.VoicePipelineCoordinator

class AimeApplication : Application() {

    val database by lazy { AimeDatabase.getInstance(this) }
    val conversationRepository by lazy { ConversationRepository(database.conversationDao()) }
    val memoryRepository by lazy { MemoryRepository(database.memoryDao()) }
    val settingsRepository by lazy { SettingsRepository(this) }

    val llamaEngine by lazy { LlamaCppEngine() }
    val sherpaEngine by lazy { SherpaOnnxEngine() }
    val memoryOrchestrator by lazy { MemoryOrchestrator(this, llamaEngine, sherpaEngine) }
    val modelDownloadManager by lazy { ModelDownloadManager(this) }

    val voiceCoordinator by lazy {
        VoicePipelineCoordinator(
            context = this,
            llamaEngine = llamaEngine,
            sherpaEngine = sherpaEngine,
            memoryOrchestrator = memoryOrchestrator,
            modelManager = modelDownloadManager,
            conversationRepository = conversationRepository,
            memoryRepository = memoryRepository,
            settingsRepository = settingsRepository
        )
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        memoryOrchestrator.onTrimMemory(level)
    }

    override fun onLowMemory() {
        super.onLowMemory()
        memoryOrchestrator.onTrimMemory(android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL)
    }
}
