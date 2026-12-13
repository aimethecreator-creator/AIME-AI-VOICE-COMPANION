package com.example

import com.example.ai.llama.ChatTurn
import com.example.ai.llama.LlamaCppEngine
import com.example.ai.model.CompanionLanguage
import com.example.ai.model.SupportTier
import com.example.ai.model.VerifiedModelCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun `language verification matrix reports Kinyarwanda ASR as unsupported`() {
        val kin = CompanionLanguage.KINYARWANDA
        assertEquals(SupportTier.UNSUPPORTED, kin.asrSupport)
        assertEquals(null, kin.whisperLangCode)
        assertEquals(SupportTier.EXPERIMENTAL, kin.ttsSupport)

        val sw = CompanionLanguage.SWAHILI
        assertEquals(SupportTier.PARTIAL, sw.asrSupport)
        assertEquals(SupportTier.LIMITED, sw.llmSupport)
        assertEquals(SupportTier.VERIFIED, sw.ttsSupport)

        val en = CompanionLanguage.ENGLISH
        assertEquals(SupportTier.VERIFIED, en.asrSupport)
        assertEquals(SupportTier.VERIFIED, en.llmSupport)
        assertEquals(SupportTier.VERIFIED, en.ttsSupport)
    }

    @Test
    fun `model catalog contains Qwen2_5 0_5B Q4_0 and Silero VAD with Apache and MIT licenses`() {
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
}
