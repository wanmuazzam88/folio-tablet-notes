package com.folio.notes.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.util.Base64

data class GeminiChatTurn(
    val isUser: Boolean,
    val text: String,
    val isError: Boolean = false
)

object GeminiClient {

    private val jsonParser = Json { ignoreUnknownKeys = true }

    private const val SYSTEM_PROMPT =
        "You are Gemini inside Folio, a tablet note-taking and study companion. " +
            "The user highlighted a region of their handwritten notes, math equation, diagram, or imported PDF. " +
            "Explain concepts clearly, solve equations step-by-step when asked, and keep formatting clean and readable " +
            "(avoid noisy raw markdown symbols unless helpful for math clarity)."

    fun buildGenerateContentPayload(
        imageBase64: String?,
        history: List<GeminiChatTurn>,
        newUserPrompt: String
    ): String {
        val root = buildJsonObject {
            putJsonObject("systemInstruction") {
                putJsonArray("parts") {
                    add(buildJsonObject { put("text", SYSTEM_PROMPT) })
                }
            }
            putJsonArray("contents") {
                val turnsToSend = history.filterNot { it.isError }
                var imageAttached = false

                for (turn in turnsToSend) {
                    add(
                        buildJsonObject {
                            put("role", if (turn.isUser) "user" else "model")
                            putJsonArray("parts") {
                                if (turn.isUser && !imageAttached && imageBase64 != null) {
                                    add(buildInlineImagePart(imageBase64))
                                    imageAttached = true
                                }
                                add(buildJsonObject { put("text", turn.text) })
                            }
                        }
                    )
                }

                // Append the new user turn
                add(
                    buildJsonObject {
                        put("role", "user")
                        putJsonArray("parts") {
                            if (!imageAttached && imageBase64 != null) {
                                add(buildInlineImagePart(imageBase64))
                            }
                            add(buildJsonObject { put("text", newUserPrompt) })
                        }
                    }
                )
            }
        }
        return root.toString()
    }

    fun parseGenerateContentResponse(responseJson: String): Result<String> {
        return runCatching {
            val root = jsonParser.parseToJsonElement(responseJson).jsonObject

            val errorObj = root["error"] as? JsonObject
            if (errorObj != null) {
                val msg = errorObj["message"]?.jsonPrimitive?.contentOrNull
                    ?: "Gemini API returned an error"
                error(msg)
            }

            val candidates = root["candidates"] as? JsonArray
            if (candidates.isNullOrEmpty()) {
                val blockReason = root["promptFeedback"]
                    ?.jsonObject
                    ?.get("blockReason")
                    ?.jsonPrimitive
                    ?.contentOrNull
                error(
                    if (blockReason != null) "Request blocked: $blockReason"
                    else "Gemini returned an empty response."
                )
            }

            val firstCandidate = candidates[0].jsonObject
            val parts = firstCandidate["content"]?.jsonObject?.get("parts") as? JsonArray
            val text = parts.orEmpty()
                .mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }
                .joinToString("\n")
                .trim()

            if (text.isEmpty()) {
                val finishReason = firstCandidate["finishReason"]?.jsonPrimitive?.contentOrNull
                error(
                    if (finishReason != null) "No text returned (reason: $finishReason)"
                    else "Gemini returned no text."
                )
            }
            text
        }
    }

    suspend fun askGemini(
        apiKey: String,
        modelId: String,
        imagePngBytes: ByteArray?,
        history: List<GeminiChatTurn>,
        prompt: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            if (cleanKey.isEmpty()) error("Gemini API key is missing. Add your key in Settings.")

            val base64Image = imagePngBytes?.let { bytes ->
                Base64.getEncoder().encodeToString(bytes)
            }
            val payload = buildGenerateContentPayload(
                imageBase64 = base64Image,
                history = history,
                newUserPrompt = prompt
            )

            val endpoint = "https://generativelanguage.googleapis.com/v1beta/models/$modelId:generateContent"
            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 15_000
                readTimeout = 45_000
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("x-goog-api-key", cleanKey)
            }

            try {
                OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                    writer.write(payload)
                }

                val code = conn.responseCode
                val bodyStream = if (code in 200..299) conn.inputStream else conn.errorStream
                val bodyText = bodyStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

                if (code !in 200..299) {
                    val parsedMsg = parseGenerateContentResponse(bodyText).exceptionOrNull()?.message
                    val fallback = when (code) {
                        400 -> "Bad request (check model or image format)."
                        401, 403 -> "Invalid or unauthorized Gemini API key."
                        429 -> "Gemini API rate limit or quota exceeded. Try again shortly."
                        else -> "Gemini API HTTP $code"
                    }
                    error(parsedMsg ?: fallback)
                }

                parseGenerateContentResponse(bodyText).getOrThrow()
            } finally {
                conn.disconnect()
            }
        }
    }

    private fun buildInlineImagePart(imageBase64: String): JsonObject = buildJsonObject {
        putJsonObject("inlineData") {
            put("mimeType", "image/png")
            put("data", imageBase64)
        }
    }
}
