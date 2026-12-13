package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.ai.llama.ChatTurn
import com.example.ai.llama.LlamaCppEngine
import com.example.ai.model.CompanionLanguage
import com.example.ai.model.SupportTier
import com.example.ai.model.VerifiedModelCatalog
import com.example.data.local.AimeDatabase
import com.example.data.repository.ConversationRepository
import com.example.data.repository.MemoryRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `app name matches AIMÈ AI`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("AIMÈ AI", appName)
    }

    @Test
    fun `language verification matrix reports Kinyarwanda ASR as unsupported`() {
        val kin = CompanionLanguage.KINYARWANDA
        assertEquals(SupportTier.UNSUPPORTED, kin.asrSupport)
        assertEquals(null, kin.whisperLangCode)
        assertEquals(SupportTier.EXPERIMENTAL, kin.ttsSupport)

        val en = CompanionLanguage.ENGLISH
        assertEquals(SupportTier.VERIFIED, en.asrSupport)
        assertEquals(SupportTier.VERIFIED, en.llmSupport)
        assertEquals(SupportTier.VERIFIED, en.ttsSupport)
    }

    @Test
    fun `model catalog contains Qwen2_5 0_5B Q4_0 and Silero VAD`() {
        val qwen = VerifiedModelCatalog.findById("llm_qwen25_05b_q4_0")
        assertTrue(qwen != null)
        assertEquals("Apache-2.0", qwen?.licenseName)
        assertTrue((qwen?.expectedSizeMb ?: 0) <= 400)

        val vad = VerifiedModelCatalog.findById("vad_silero_v4")
        assertTrue(vad != null)
        assertEquals("MIT", vad?.licenseName)
    }

    @Test
    fun `chatml prompt caps recent turns and injects memory`() {
        val turns = (1..10).map { ChatTurn(isUser = it % 2 == 1, content = "Turn $it") }
        val prompt = LlamaCppEngine.buildQwenChatMlPrompt(
            language = CompanionLanguage.ENGLISH,
            memories = listOf("Preference: Short spoken answers"),
            recentTurns = turns,
            userUtterance = "Hello AIMÈ"
        )
        assertTrue(prompt.contains("Short spoken answers"))
        assertTrue(prompt.contains("<|im_start|>user\nHello AIMÈ<|im_end|>"))
        assertFalse(prompt.contains("Turn 1\n"))
        assertTrue(prompt.contains("Turn 10"))
    }

    @Test
    fun `room database persists conversations messages and memories`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AimeDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val convRepo = ConversationRepository(db.conversationDao())
            val memRepo = MemoryRepository(db.memoryDao())

            val convId = convRepo.createConversation("Morning Chat", "en")
            convRepo.addMessage(convId, isUser = true, content = "Hi offline", languageCode = "en")
            convRepo.addMessage(convId, isUser = false, content = "Hello!", languageCode = "en", inferenceMs = 420L)

            val msgs = convRepo.observeMessages(convId).first()
            assertEquals(2, msgs.size)
            assertEquals("Hello!", msgs[1].content)

            memRepo.addMemory("Lives in Kigali", "Personal")
            val activeMems = memRepo.getActiveMemories()
            assertEquals(1, activeMems.size)
            assertEquals("Lives in Kigali", activeMems.first().content)
        } finally {
            db.close()
        }
    }
}
