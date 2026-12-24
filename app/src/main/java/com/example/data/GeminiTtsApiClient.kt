package com.example.data

import com.example.model.ModelOption
import com.example.model.VoiceItem
import com.example.model.VoiceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class GeneratedAudioResponse(
    val base64Data: String,
    val mimeType: String
)

class GeminiTtsApiClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    suspend fun fetchLiveModels(baseUrl: String, apiKey: String): Result<List<ModelOption>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cleanBase = baseUrl.trim().trimEnd('/')
                val allModels = mutableListOf<JSONObject>()
                var pageToken = ""

                do {
                    val urlBuilder = "$cleanBase/models".toHttpUrlOrNull()?.newBuilder()
                        ?: throw IllegalArgumentException("Invalid API base URL: $cleanBase")
                    urlBuilder.addQueryParameter("pageSize", "200")
                    if (pageToken.isNotEmpty()) {
                        urlBuilder.addQueryParameter("pageToken", pageToken)
                    }

                    val request = Request.Builder()
                        .url(urlBuilder.build())
                        .header("x-goog-api-key", apiKey)
                        .get()
                        .build()

                    client.newCall(request).execute().use { response ->
                        val body = response.body?.string().orEmpty()
                        val data = runCatching { JSONObject(body) }.getOrNull()
                        if (!response.isSuccessful) {
                            val errMsg = data?.optJSONObject("error")?.optString("message")
                                ?.takeIf { it.isNotBlank() } ?: "HTTP ${response.code}"
                            throw IllegalStateException(errMsg)
                        }
                        val modelsArr = data?.optJSONArray("models")
                        if (modelsArr != null) {
                            for (i in 0 until modelsArr.length()) {
                                modelsArr.optJSONObject(i)?.let { allModels.add(it) }
                            }
                        }
                        pageToken = data?.optString("nextPageToken", "") ?: ""
                    }
                } while (pageToken.isNotEmpty())

                val ttsModels = allModels.filter { m ->
                    val name = m.optString("name", "").lowercase()
                    val methods = m.optJSONArray("supportedGenerationMethods")
                    var supportsSpeech = false
                    if (methods != null) {
                        for (i in 0 until methods.length()) {
                            if (methods.optString(i) == "generateSpeech") supportsSpeech = true
                        }
                    }
                    name.contains("tts") || supportsSpeech
                }

                val mapped = ttsModels.mapNotNull { m ->
                    val cleanId = m.optString("name", "").removePrefix("models/").trim()
                    if (cleanId.isEmpty()) return@mapNotNull null
                    val displayName = m.optString("displayName", "").trim()
                    val label = if (displayName.isNotEmpty()) "$cleanId ($displayName)" else cleanId
                    ModelOption(cleanId, label)
                }

                mapped.ifEmpty {
                    listOf(
                        ModelOption("gemini-3.8-flash-tts", "gemini-3.8-flash-tts (Gemini 3.8 Flash TTS)"),
                        ModelOption("gemini-3.8-flash-lite-tts", "gemini-3.8-flash-lite-tts (Gemini 3.8 Flash-Lite TTS)")
                    )
                }
            }
        }

    suspend fun fetchLiveVoices(baseUrl: String, apiKey: String): Result<List<VoiceItem>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val cleanBase = baseUrl.trim().trimEnd('/')
                val fetched = mutableListOf<VoiceItem>()
                var pageToken = ""

                do {
                    val urlBuilder = "$cleanBase/voices".toHttpUrlOrNull()?.newBuilder()
                        ?: throw IllegalArgumentException("Invalid API base URL: $cleanBase")
                    urlBuilder.addQueryParameter("pageSize", "100")
                    if (pageToken.isNotEmpty()) {
                        urlBuilder.addQueryParameter("pageToken", pageToken)
                    }

                    val request = Request.Builder()
                        .url(urlBuilder.build())
                        .header("x-goog-api-key", apiKey)
                        .get()
                        .build()

                    client.newCall(request).execute().use { response ->
                        val body = response.body?.string().orEmpty()
                        val data = runCatching { JSONObject(body) }.getOrNull()
                        if (!response.isSuccessful) {
                            val errMsg = data?.optJSONObject("error")?.optString("message")
                                ?.takeIf { it.isNotBlank() } ?: "HTTP ${response.code}"
                            throw IllegalStateException(errMsg)
                        }
                        val arr = data?.optJSONArray("voices")
                        if (arr != null) {
                            for (i in 0 until arr.length()) {
                                val v = arr.optJSONObject(i) ?: continue
                                val rawId = (v.optString("id").ifBlank { v.optString("name") })
                                    .removePrefix("voices/")
                                    .trim()
                                if (rawId.isEmpty()) continue
                                val vType = v.optString("type", "").lowercase()
                                val isCustom = rawId.startsWith("voice_") ||
                                    rawId.startsWith("voicekey_") ||
                                    vType.contains("prompted") ||
                                    vType.contains("replicated")
                                val metaParts = listOf(
                                    v.optString("description"),
                                    v.optString("style"),
                                    v.optString("pitch"),
                                    v.optString("gender"),
                                    v.optString("accent"),
                                    v.optString("region")
                                        .ifBlank { v.optString("language_code") }
                                        .ifBlank { v.optString("languageCode") }
                                ).filter { it.isNotBlank() }

                                val displayName = v.optString("display_name")
                                    .ifBlank { v.optString("displayName") }
                                    .ifBlank { rawId }
                                val desc = if (metaParts.isNotEmpty()) {
                                    metaParts.joinToString(" · ")
                                } else {
                                    if (isCustom) "Custom API Voice" else "Prebuilt Studio Voice"
                                }
                                fetched.add(
                                    VoiceItem(
                                        id = rawId,
                                        name = displayName,
                                        type = if (isCustom) VoiceType.CUSTOM else VoiceType.PREBUILT,
                                        description = desc
                                    )
                                )
                            }
                        }
                        pageToken = data?.optString("nextPageToken", "") ?: ""
                    }
                } while (pageToken.isNotEmpty())

                fetched
            }
        }

    suspend fun generateSpeech(
        baseUrl: String,
        apiKey: String,
        modelId: String,
        payloadJson: String
    ): Result<GeneratedAudioResponse> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanBase = baseUrl.trim().trimEnd('/')
            val encodedModel = URLEncoder.encode(modelId, "UTF-8")
            val url = "$cleanBase/models/$encodedModel:generateContent"

            val request = Request.Builder()
                .url(url)
                .header("x-goog-api-key", apiKey)
                .post(payloadJson.toRequestBody(jsonMediaType))
                .build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                val data = runCatching { JSONObject(body) }.getOrNull()
                if (!response.isSuccessful) {
                    val errMsg = data?.optJSONObject("error")?.optString("message")
                        ?.takeIf { it.isNotBlank() } ?: "HTTP ${response.code}"
                    throw IllegalStateException(errMsg)
                }

                val parts = data?.optJSONArray("candidates")
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")

                var inlineData: JSONObject? = null
                if (parts != null) {
                    for (i in 0 until parts.length()) {
                        val candidate = parts.optJSONObject(i)?.optJSONObject("inlineData")
                        if (candidate != null && candidate.optString("data").isNotBlank()) {
                            inlineData = candidate
                            break
                        }
                    }
                }

                if (inlineData == null) {
                    throw IllegalStateException(
                        "No audio returned by model. Check your model selection and payload."
                    )
                }

                GeneratedAudioResponse(
                    base64Data = inlineData.optString("data"),
                    mimeType = inlineData.optString("mimeType", "audio/wav").ifBlank { "audio/wav" }
                )
            }
        }
    }

    suspend fun deleteCustomVoice(
        baseUrl: String,
        apiKey: String,
        voiceId: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanBase = baseUrl.trim().trimEnd('/')
            val encodedId = URLEncoder.encode(voiceId, "UTF-8")
            val url = "$cleanBase/voices/$encodedId"

            val request = Request.Builder()
                .url(url)
                .header("x-goog-api-key", apiKey)
                .delete()
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val body = response.body?.string().orEmpty()
                    val data = runCatching { JSONObject(body) }.getOrNull()
                    val errMsg = data?.optJSONObject("error")?.optString("message")
                        ?.takeIf { it.isNotBlank() } ?: "HTTP ${response.code}"
                    throw IllegalStateException(errMsg)
                }
            }
        }
    }
}
