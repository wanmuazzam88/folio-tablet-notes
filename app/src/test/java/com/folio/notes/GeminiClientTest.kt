package com.folio.notes

import com.folio.notes.ai.GeminiChatTurn
import com.folio.notes.ai.GeminiClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GeminiClientTest {

    @Test
    fun buildPayloadIncludesSystemInstructionImageAndHistory() {
        val payload = GeminiClient.buildGenerateContentPayload(
            imageBase64 = "ZmFrZUJhc2U2NA==",
            history = listOf(
                GeminiChatTurn(isUser = true, text = "Solve this"),
                GeminiChatTurn(isUser = false, text = "x = 2 or x = 3")
            ),
            newUserPrompt = "Explain the factoring step"
        )

        assertTrue(payload.contains("systemInstruction"))
        assertTrue(payload.contains("inlineData"))
        assertTrue(payload.contains("ZmFrZUJhc2U2NA=="))
        assertTrue(payload.contains("\"role\":\"model\""))
        assertTrue(payload.contains("Explain the factoring step"))
    }

    @Test
    fun parseResponseExtractsCandidateTextAndHandlesErrors() {
        val okJson = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      { "text": "Step 1: Factor (x - 2)(x - 3) = 0." },
                      { "text": "Step 2: x = 2 or x = 3." }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val ok = GeminiClient.parseGenerateContentResponse(okJson)
        assertTrue(ok.isSuccess)
        assertEquals("Step 1: Factor (x - 2)(x - 3) = 0.\nStep 2: x = 2 or x = 3.", ok.getOrNull())

        val errJson = """
            {
              "error": {
                "code": 403,
                "message": "API key not valid."
              }
            }
        """.trimIndent()
        val err = GeminiClient.parseGenerateContentResponse(errJson)
        assertTrue(err.isFailure)
        assertEquals("API key not valid.", err.exceptionOrNull()?.message)
    }
}
