package com.example.data

import com.example.model.SpeechBlock
import com.example.model.SpeechTurn
import com.example.model.TtsPlan
import com.example.model.VoiceItem
import com.example.model.isLegacyPreviewModel
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import org.json.JSONTokener

/**
 * Pure Kotlin port of the Universal Smart JSON Parser & Converter from the HTML template.
 * Converts any JSON schema (commentary, fullScript, segments, captions, dialogue, or native
 * Gemini v1beta JSON) into a clean Gemini v1beta TTS request payload.
 */
object SmartJsonConverter {

    private val NON_VOICE_VALUES = setOf(
        "live", "auto", "default", "single", "multi", "none", "null", "undefined",
        "standard", "neural", "studio", "custom", "true", "false", "gemini"
    )

    private val SKIP_DEEP_KEYS = setOf(
        "projectinfo", "editingplan", "crop", "zoom", "colorgrade", "speedadjustments",
        "blureffects", "replacementoverlays", "trackingindicators", "segmentstokeep",
        "settings", "config", "metadata", "meta", "renderoptions", "exportsettings",
        "assets", "files", "paths", "urls", "thumbnails", "resolution", "aspectratio"
    )

    private val SPOKEN_CONTAINER_KEYS = listOf(
        "commentary", "narration", "voiceover", "vo", "audio", "speech", "dialogue", "script"
    )

    private val TEXT_KEYS = listOf(
        "fullScript", "full_script", "spokenText", "spoken_text", "transcript",
        "voiceoverText", "narration", "script", "text", "line", "utterance",
        "content", "input", "message", "body", "poem", "story", "caption", "subtitle"
    )

    private val SEGMENT_ARRAY_KEYS = listOf(
        "segments", "turns", "lines", "dialogue", "utterances", "cues",
        "parts", "blocks", "items", "captions", "subtitles", "entries", "scenes"
    )

    private val VOICE_KEYS = listOf(
        "voiceName", "voice_name", "voiceId", "voice_id", "voice", "speakerVoice", "speaker_voice"
    )

    private val STYLE_KEYS = listOf(
        "tone", "style", "direction", "delivery", "mood", "emotion",
        "instructions", "instruction", "voiceStyle", "voice_style",
        "voiceDirection", "voice_direction", "voicePrompt", "voice_prompt", "acting", "stylePrompt"
    )

    private val SPEAKER_KEYS = listOf(
        "speaker", "speakerName", "speaker_name", "character", "role", "author", "name"
    )

    private val SKIP_DEEP_METADATA_KEYS = setOf(
        "voicename", "voice_name", "voice", "voiceengine", "tone", "style", "title", "description"
    )

    private val VOICE_ID_REGEX = Regex("^[a-zA-Z0-9._-]+$")
    private val URL_REGEX = Regex("^https?://", RegexOption.IGNORE_CASE)
    private val WHITESPACE_REGEX = Regex("\\s")
    private val TRAILING_COMMA_REGEX = Regex(",\\s*([}\\]])")

    data class ConverterContext(
        val modelId: String,
        val languageCode: String,
        val audioEncoding: String,
        val sendTemperature: Boolean,
        val temperature: Float,
        val availableVoices: List<VoiceItem>,
        val currentBlocks: List<SpeechBlock>
    )

    private class DeepScanState(
        var bestText: String = "",
        var bestArr: JSONArray? = null,
        var bestArrLen: Int = 0,
        var voice: String = "",
        var style: String = ""
    )

    fun parseFlexibleJson(raw: String): Any {
        var s = raw.trim()
        if (s.isEmpty()) throw IllegalArgumentException("JSON box is empty.")

        val fence = "```"
        if (s.startsWith(fence)) {
            s = s.replace(Regex("^```[a-zA-Z0-9_-]*\\s*"), "")
            s = s.replace(Regex("\\s*```$"), "").trim()
        }

        return try {
            val value = JSONTokener(s).nextValue()
            if (value !is JSONObject && value !is JSONArray) {
                throw JSONException("Expected a JSON object or array.")
            }
            value
        } catch (firstErr: Exception) {
            val cleaned = s
                .replace('\u201C', '"')
                .replace('\u201D', '"')
                .replace('\u2018', '\'')
                .replace('\u2019', '\'')
                .replace(TRAILING_COMMA_REGEX, "$1")
            try {
                val value = JSONTokener(cleaned).nextValue()
                if (value !is JSONObject && value !is JSONArray) {
                    throw JSONException("Expected a JSON object or array.")
                }
                value
            } catch (_: Exception) {
                throw IllegalArgumentException(firstErr.message ?: "Invalid JSON syntax.")
            }
        }
    }

    fun formatJsonPretty(raw: String): String {
        val parsed = parseFlexibleJson(raw)
        return when (parsed) {
            is JSONObject -> parsed.toString(2)
            is JSONArray -> parsed.toString(2)
            else -> parsed.toString()
        }
    }

    private fun firstStringByKeys(obj: JSONObject?, keys: List<String>): String {
        if (obj == null) return ""
        for (k in keys) {
            if (!obj.has(k) || obj.isNull(k)) continue
            val v = obj.opt(k)
            if (v is String && v.trim().isNotEmpty()) return v.trim()
            if (v is JSONArray && v.length() > 0 && isAllStrings(v)) {
                val joined = (0 until v.length())
                    .mapNotNull { v.optString(it).trim().takeIf { str -> str.isNotEmpty() } }
                    .joinToString(", ")
                if (joined.isNotEmpty()) return joined
            }
        }
        val lowerMap = mutableMapOf<String, Any?>()
        val iter = obj.keys()
        while (iter.hasNext()) {
            val k = iter.next()
            lowerMap[k.lowercase()] = if (obj.isNull(k)) null else obj.opt(k)
        }
        for (k in keys) {
            val v = lowerMap[k.lowercase()]
            if (v is String && v.trim().isNotEmpty()) return v.trim()
        }
        return ""
    }

    private fun isAllStrings(arr: JSONArray): Boolean {
        for (i in 0 until arr.length()) {
            if (arr.opt(i) !is String) return false
        }
        return true
    }

    private fun resolveVoiceCandidate(rawVoice: String?, availableVoices: List<VoiceItem>): String {
        if (rawVoice.isNullOrBlank()) return ""
        val clean = rawVoice.trim()
        if (clean.lowercase() in NON_VOICE_VALUES) return ""
        if (clean.startsWith("voice_") || clean.startsWith("voicekey_")) return clean

        val match = availableVoices.firstOrNull {
            it.id.equals(clean, ignoreCase = true) || it.name.equals(clean, ignoreCase = true)
        }
        if (match != null) return match.id

        if (!WHITESPACE_REGEX.containsMatchIn(clean) && VOICE_ID_REGEX.matches(clean) && clean.length >= 3) {
            return clean
        }
        return ""
    }

    private fun isKnownGeminiVoice(voiceId: String, availableVoices: List<VoiceItem>): Boolean {
        if (voiceId.isBlank()) return false
        if (voiceId.startsWith("voice_") || voiceId.startsWith("voicekey_")) return true
        return availableVoices.any { it.id.equals(voiceId, ignoreCase = true) }
    }

    private fun pickDefaultVoice(ctx: ConverterContext, fallbackIdx: Int = 0): String {
        ctx.currentBlocks.getOrNull(fallbackIdx)?.voice?.takeIf { it.isNotBlank() }?.let { return it }
        return if (fallbackIdx % 2 == 1) {
            "Puck"
        } else {
            ctx.currentBlocks.firstOrNull()?.voice?.takeIf { it.isNotBlank() } ?: "Kore"
        }
    }

    fun buildVoiceConfig(voiceId: String, modelId: String): JSONObject {
        val isCustom = voiceId.startsWith("voice_") || voiceId.startsWith("voicekey_")
        return if (!isLegacyPreviewModel(modelId) || isCustom) {
            JSONObject().put("voice", voiceId)
        } else {
            JSONObject().put("prebuiltVoiceConfig", JSONObject().put("voiceName", voiceId))
        }
    }

    private fun normalizeNativeVoiceConfig(vc: JSONObject?, ctx: ConverterContext): JSONObject {
        if (vc == null) return JSONObject().put("voice", pickDefaultVoice(ctx, 0))
        val voiceId = vc.optString("voice").takeIf { it.isNotBlank() }
            ?: vc.optJSONObject("prebuiltVoiceConfig")?.optString("voiceName")?.takeIf { it.isNotBlank() }
            ?: vc.optJSONObject("prebuilt_voice_config")?.optString("voice_name")?.takeIf { it.isNotBlank() }
            ?: vc.optJSONObject("prebuilt_voice_config")?.optString("voiceName")?.takeIf { it.isNotBlank() }
            ?: vc.optString("voiceName").takeIf { it.isNotBlank() }
            ?: vc.optString("voice_name").takeIf { it.isNotBlank() }
            ?: pickDefaultVoice(ctx, 0)
        return buildVoiceConfig(voiceId, ctx.modelId)
    }

    private fun extractVoiceIdFromConfig(vc: JSONObject?): String {
        if (vc == null) return ""
        return vc.optString("voice").takeIf { it.isNotBlank() }
            ?: vc.optJSONObject("prebuiltVoiceConfig")?.optString("voiceName")?.takeIf { it.isNotBlank() }
            ?: ""
    }

    private fun normalizeNativeGeminiPayload(obj: JSONObject, ctx: ConverterContext): TtsPlan? {
        val rawContents = obj.optJSONArray("contents") ?: return null
        if (rawContents.length() == 0) return null

        val cleanContents = JSONArray()
        for (i in 0 until rawContents.length()) {
            val item = rawContents.opt(i)
            if (item is String) {
                if (item.trim().isNotEmpty()) {
                    cleanContents.put(
                        JSONObject()
                            .put("role", "user")
                            .put("parts", JSONArray().put(JSONObject().put("text", item)))
                    )
                }
                continue
            }
            if (item !is JSONObject) continue
            val rawParts = item.optJSONArray("parts") ?: JSONArray()
            val cleanParts = JSONArray()
            for (j in 0 until rawParts.length()) {
                val p = rawParts.opt(j)
                if (p is String) {
                    if (p.trim().isNotEmpty()) cleanParts.put(JSONObject().put("text", p))
                    continue
                }
                if (p !is JSONObject) continue
                val text = if (p.isNull("text")) "" else p.optString("text", "")
                if (text.trim().isEmpty()) continue
                val partObj = JSONObject().put("text", text)
                val metaIn = p.optJSONObject("speechMetadata") ?: p.optJSONObject("speech_metadata")
                if (metaIn != null) {
                    val meta = JSONObject()
                    val spk = metaIn.optString("speaker", "").trim()
                    val st = metaIn.optString("style", "").trim()
                    if (spk.isNotEmpty()) meta.put("speaker", spk)
                    if (st.isNotEmpty()) meta.put("style", st)
                    if (meta.length() > 0) partObj.put("speechMetadata", meta)
                }
                cleanParts.put(partObj)
            }
            if (cleanParts.length() > 0) {
                cleanContents.put(
                    JSONObject()
                        .put("role", item.optString("role", "user").ifBlank { "user" })
                        .put("parts", cleanParts)
                )
            }
        }
        if (cleanContents.length() == 0) return null

        val gcIn = obj.optJSONObject("generationConfig")
            ?: obj.optJSONObject("generation_config")
            ?: JSONObject()
        val scIn = gcIn.optJSONObject("speechConfig")
            ?: gcIn.optJSONObject("speech_config")
            ?: JSONObject()

        val cleanSpeechConfig = JSONObject()
        val lang = scIn.optString("languageCode").takeIf { it.isNotBlank() }
            ?: scIn.optString("language_code").takeIf { it.isNotBlank() }
            ?: ctx.languageCode
        if (lang.isNotBlank()) cleanSpeechConfig.put("languageCode", lang)

        val multiIn = scIn.optJSONObject("multiSpeakerVoiceConfig")
            ?: scIn.optJSONObject("multi_speaker_voice_config")
        val spkListIn = multiIn?.optJSONArray("speakerVoiceConfigs")
            ?: multiIn?.optJSONArray("speaker_voice_configs")

        if (spkListIn != null && spkListIn.length() > 0) {
            val cleanedSpeakers = JSONArray()
            for (i in 0 until spkListIn.length()) {
                val s = spkListIn.optJSONObject(i) ?: continue
                val speakerName = s.optString("speaker", "Speaker ${i + 1}").trim().ifBlank { "Speaker ${i + 1}" }
                val vc = s.optJSONObject("voiceConfig") ?: s.optJSONObject("voice_config")
                cleanedSpeakers.put(
                    JSONObject()
                        .put("speaker", speakerName)
                        .put("voiceConfig", normalizeNativeVoiceConfig(vc, ctx))
                )
            }
            cleanSpeechConfig.put(
                "multiSpeakerVoiceConfig",
                JSONObject().put("speakerVoiceConfigs", cleanedSpeakers)
            )
        } else {
            val vc = scIn.optJSONObject("voiceConfig") ?: scIn.optJSONObject("voice_config")
            cleanSpeechConfig.put("voiceConfig", normalizeNativeVoiceConfig(vc, ctx))
        }

        val cleanGenConfig = JSONObject()
            .put("responseModalities", JSONArray().put("AUDIO"))
            .put("speechConfig", cleanSpeechConfig)

        if (ctx.sendTemperature && gcIn.has("temperature") && !gcIn.isNull("temperature")) {
            val tempVal = gcIn.optDouble("temperature", Double.NaN)
            if (!tempVal.isNaN()) cleanGenConfig.put("temperature", tempVal)
        }

        val mime = gcIn.optString("responseMimeType").takeIf { it.isNotBlank() }
            ?: gcIn.optString("response_mime_type").takeIf { it.isNotBlank() }
        if (mime == "audio/mulaw" || mime == "audio/alaw") {
            cleanGenConfig.put("responseMimeType", mime)
        } else {
            when (ctx.audioEncoding) {
                "MULAW" -> cleanGenConfig.put("responseMimeType", "audio/mulaw")
                "ALAW" -> cleanGenConfig.put("responseMimeType", "audio/alaw")
            }
        }

        val payload = JSONObject()
            .put("contents", cleanContents)
            .put("generationConfig", cleanGenConfig)

        val spkVoiceMap = mutableMapOf<String, String>()
        cleanSpeechConfig.optJSONObject("multiSpeakerVoiceConfig")
            ?.optJSONArray("speakerVoiceConfigs")
            ?.let { list ->
                for (i in 0 until list.length()) {
                    val s = list.optJSONObject(i) ?: continue
                    val vId = extractVoiceIdFromConfig(s.optJSONObject("voiceConfig"))
                    if (vId.isNotBlank()) spkVoiceMap[s.optString("speaker")] = vId
                }
            }
        val defaultVoice = extractVoiceIdFromConfig(cleanSpeechConfig.optJSONObject("voiceConfig"))
            .ifBlank { pickDefaultVoice(ctx, 0) }

        val turns = mutableListOf<SpeechTurn>()
        for (i in 0 until cleanContents.length()) {
            val c = cleanContents.optJSONObject(i) ?: continue
            val parts = c.optJSONArray("parts") ?: continue
            for (j in 0 until parts.length()) {
                val p = parts.optJSONObject(j) ?: continue
                val meta = p.optJSONObject("speechMetadata")
                val spk = meta?.optString("speaker")?.takeIf { it.isNotBlank() } ?: "Speaker 1"
                turns.add(
                    SpeechTurn(
                        speaker = spk,
                        voice = spkVoiceMap[spk] ?: defaultVoice,
                        style = meta?.optString("style", "") ?: "",
                        text = p.optString("text", "")
                    )
                )
            }
        }

        val strippedKeys = mutableListOf<String>()
        val keyIter = obj.keys()
        while (keyIter.hasNext()) {
            val k = keyIter.next()
            if (k !in setOf("contents", "generationConfig", "generation_config")) {
                strippedKeys.add(k)
            }
        }

        val isStripped = strippedKeys.isNotEmpty()
        val label = if (isStripped) {
            val preview = strippedKeys.take(3).joinToString(", ")
            "Gemini JSON (stripped: $preview${if (strippedKeys.size > 3) "…" else ""})"
        } else {
            "Native Gemini v1beta JSON"
        }

        return TtsPlan(
            kind = if (isStripped) "converted" else "native",
            sourceLabel = label,
            turns = turns,
            payloadJson = payload.toString(2),
            warnings = emptyList()
        )
    }

    private fun extractTurnsFromSegmentArray(
        arr: JSONArray,
        inheritedVoice: String,
        inheritedStyle: String,
        ctx: ConverterContext,
        warnings: MutableList<String>
    ): List<SpeechTurn> {
        val rawTurns = mutableListOf<SpeechTurn>()
        for (i in 0 until arr.length()) {
            val item = arr.opt(i)
            if (item is String) {
                val t = item.trim()
                if (t.isNotEmpty()) {
                    rawTurns.add(SpeechTurn("", inheritedVoice, inheritedStyle, t))
                }
                continue
            }
            if (item !is JSONObject) continue
            val text = firstStringByKeys(item, TEXT_KEYS)
            if (text.isEmpty()) continue
            val spk = firstStringByKeys(item, SPEAKER_KEYS)
            val itemVoiceRaw = firstStringByKeys(item, VOICE_KEYS)
            val itemVoice = resolveVoiceCandidate(itemVoiceRaw, ctx.availableVoices).ifBlank { inheritedVoice }
            val itemStyle = firstStringByKeys(item, STYLE_KEYS).ifBlank { inheritedStyle }
            rawTurns.add(SpeechTurn(spk, itemVoice, itemStyle, text))
        }

        if (rawTurns.isEmpty()) return emptyList()

        val speakerSet = rawTurns.map { it.speaker }.filter { it.isNotBlank() }.toSet()
        val hasPerTurnStyles = rawTurns.map { it.style }.filter { it.isNotBlank() }.toSet().size > 1
        val hasPerTurnVoices = rawTurns.map { it.voice }.filter { it.isNotBlank() }.toSet().size > 1

        if (speakerSet.size > 1 || hasPerTurnVoices) {
            val spkVoiceMap = mutableMapOf<String, String>()
            val result = rawTurns.map { t ->
                val spk = t.speaker.ifBlank { "Speaker 1" }
                if (!spkVoiceMap.containsKey(spk)) {
                    val idx = spkVoiceMap.size
                    spkVoiceMap[spk] = t.voice.ifBlank { pickDefaultVoice(ctx, idx) }
                }
                val finalVoice = if (t.voice.isNotBlank() && isKnownGeminiVoice(t.voice, ctx.availableVoices)) {
                    t.voice
                } else {
                    spkVoiceMap[spk] ?: pickDefaultVoice(ctx, 0)
                }
                SpeechTurn(spk, finalVoice, t.style, t.text)
            }
            if (speakerSet.size > 2) {
                warnings.add("Gemini TTS supports up to 2 speakers cleanly; found ${speakerSet.size}.")
            }
            return result
        }

        if (!hasPerTurnStyles && rawTurns.size > 1) {
            return listOf(
                SpeechTurn(
                    speaker = rawTurns[0].speaker.ifBlank { "Speaker 1" },
                    voice = rawTurns[0].voice.ifBlank { inheritedVoice }.ifBlank { pickDefaultVoice(ctx, 0) },
                    style = rawTurns[0].style.ifBlank { inheritedStyle },
                    text = rawTurns.joinToString(" ") { it.text }
                )
            )
        }

        return rawTurns.map { t ->
            SpeechTurn(
                speaker = t.speaker.ifBlank { "Speaker 1" },
                voice = t.voice.ifBlank { inheritedVoice }.ifBlank { pickDefaultVoice(ctx, 0) },
                style = t.style.ifBlank { inheritedStyle },
                text = t.text
            )
        }
    }

    private fun deepScanForSpeech(
        node: Any?,
        state: DeepScanState,
        ctx: ConverterContext,
        depth: Int
    ) {
        if (node == null || depth > 5) return
        if (node is String) {
            val clean = node.trim()
            if (clean.length > state.bestText.length &&
                clean.contains(' ') &&
                !URL_REGEX.containsMatchIn(clean)
            ) {
                state.bestText = clean
            }
            return
        }
        if (node is JSONArray) {
            var allValid = node.length() > 0
            var joinedLen = 0
            for (i in 0 until node.length()) {
                val x = node.opt(i)
                when {
                    x is String -> joinedLen += x.length
                    x is JSONObject -> {
                        val t = firstStringByKeys(x, TEXT_KEYS)
                        if (t.isNotEmpty()) joinedLen += t.length else allValid = false
                    }
                    else -> allValid = false
                }
            }
            if (allValid && joinedLen > state.bestArrLen) {
                state.bestArr = node
                state.bestArrLen = joinedLen
            }
            val limit = minOf(node.length(), 50)
            for (i in 0 until limit) {
                deepScanForSpeech(node.opt(i), state, ctx, depth + 1)
            }
            return
        }
        if (node is JSONObject) {
            if (state.voice.isEmpty()) {
                val v = resolveVoiceCandidate(firstStringByKeys(node, VOICE_KEYS), ctx.availableVoices)
                if (v.isNotEmpty() && isKnownGeminiVoice(v, ctx.availableVoices)) state.voice = v
            }
            if (state.style.isEmpty()) {
                val st = firstStringByKeys(node, STYLE_KEYS)
                if (st.isNotEmpty()) state.style = st
            }
            val preferredText = firstStringByKeys(node, TEXT_KEYS)
            if (preferredText.length > state.bestText.length) {
                state.bestText = preferredText
            }
            val iter = node.keys()
            while (iter.hasNext()) {
                val k = iter.next()
                val kl = k.lowercase()
                if (kl in SKIP_DEEP_KEYS || kl in SKIP_DEEP_METADATA_KEYS) continue
                deepScanForSpeech(node.opt(k), state, ctx, depth + 1)
            }
        }
    }

    fun buildGeminiPayloadObject(turns: List<SpeechTurn>, ctx: ConverterContext): JSONObject {
        val safeTurns = if (turns.isNotEmpty()) {
            turns
        } else {
            listOf(SpeechTurn("Speaker 1", pickDefaultVoice(ctx, 0), "", ""))
        }

        val uniqueSpeakers = mutableListOf<Pair<String, String>>()
        val seen = mutableSetOf<String>()
        safeTurns.forEach { t ->
            val spk = t.speaker.trim().ifBlank { "Speaker 1" }
            if (seen.add(spk)) {
                val v = t.voice.ifBlank { pickDefaultVoice(ctx, uniqueSpeakers.size) }
                uniqueSpeakers.add(spk to v)
            }
        }

        val isMulti = uniqueSpeakers.size > 1
        val parts = JSONArray()
        safeTurns.forEach { t ->
            val part = JSONObject().put("text", t.text)
            val meta = JSONObject()
            if (isMulti) meta.put("speaker", t.speaker.trim().ifBlank { "Speaker 1" })
            if (t.style.trim().isNotEmpty()) meta.put("style", t.style.trim())
            if (meta.length() > 0) part.put("speechMetadata", meta)
            parts.put(part)
        }

        val speechConfig = JSONObject()
        if (ctx.languageCode.isNotBlank()) {
            speechConfig.put("languageCode", ctx.languageCode)
        }

        if (isMulti) {
            val spkConfigs = JSONArray()
            uniqueSpeakers.forEach { (speaker, voice) ->
                spkConfigs.put(
                    JSONObject()
                        .put("speaker", speaker)
                        .put("voiceConfig", buildVoiceConfig(voice, ctx.modelId))
                )
            }
            speechConfig.put(
                "multiSpeakerVoiceConfig",
                JSONObject().put("speakerVoiceConfigs", spkConfigs)
            )
        } else {
            speechConfig.put(
                "voiceConfig",
                buildVoiceConfig(uniqueSpeakers[0].second, ctx.modelId)
            )
        }

        val generationConfig = JSONObject()
            .put("responseModalities", JSONArray().put("AUDIO"))
            .put("speechConfig", speechConfig)

        if (ctx.sendTemperature) {
            // Round to 1 decimal matching UI slider display
            val rounded = Math.round(ctx.temperature * 10.0) / 10.0
            generationConfig.put("temperature", rounded)
        }
        when (ctx.audioEncoding) {
            "MULAW" -> generationConfig.put("responseMimeType", "audio/mulaw")
            "ALAW" -> generationConfig.put("responseMimeType", "audio/alaw")
        }

        val contentObj = JSONObject()
            .put("role", "user")
            .put("parts", parts)

        return JSONObject()
            .put("contents", JSONArray().put(contentObj))
            .put("generationConfig", generationConfig)
    }

    fun buildPayloadFromBlocks(ctx: ConverterContext): String {
        val turns = ctx.currentBlocks.map {
            SpeechTurn(it.speaker, it.voice, it.style, it.text)
        }
        return buildGeminiPayloadObject(turns, ctx).toString(2)
    }

    fun extractTtsPlanFromAnyJson(parsed: Any, ctx: ConverterContext): TtsPlan {
        val warnings = mutableListOf<String>()

        if (parsed is JSONObject && parsed.optJSONArray("contents") != null) {
            normalizeNativeGeminiPayload(parsed, ctx)?.let { return it }
        }

        if (parsed is JSONArray) {
            val turns = extractTurnsFromSegmentArray(parsed, pickDefaultVoice(ctx, 0), "", ctx, warnings)
            if (turns.isEmpty()) throw IllegalArgumentException("No spoken text found inside JSON array.")
            return TtsPlan(
                kind = "converted",
                sourceLabel = "Array JSON",
                turns = turns,
                payloadJson = buildGeminiPayloadObject(turns, ctx).toString(2),
                warnings = warnings
            )
        }

        if (parsed !is JSONObject) {
            throw IllegalArgumentException("Expected a JSON object or array containing text to speak.")
        }

        val rootVoice = resolveVoiceCandidate(firstStringByKeys(parsed, VOICE_KEYS), ctx.availableVoices)
        val rootStyle = firstStringByKeys(parsed, STYLE_KEYS)

        for (key in SPOKEN_CONTAINER_KEYS) {
            if (!parsed.has(key) || parsed.isNull(key)) continue
            val node = parsed.opt(key) ?: continue

            if (node is String && node.trim().isNotEmpty()) {
                val voice = if (rootVoice.isNotEmpty() && isKnownGeminiVoice(rootVoice, ctx.availableVoices)) {
                    rootVoice
                } else {
                    pickDefaultVoice(ctx, 0)
                }
                val turns = listOf(SpeechTurn("Speaker 1", voice, rootStyle, node.trim()))
                return TtsPlan(
                    kind = "converted",
                    sourceLabel = key,
                    turns = turns,
                    payloadJson = buildGeminiPayloadObject(turns, ctx).toString(2),
                    warnings = warnings
                )
            }

            if (node is JSONArray && node.length() > 0) {
                val voice = if (rootVoice.isNotEmpty() && isKnownGeminiVoice(rootVoice, ctx.availableVoices)) {
                    rootVoice
                } else {
                    pickDefaultVoice(ctx, 0)
                }
                val turns = extractTurnsFromSegmentArray(node, voice, rootStyle, ctx, warnings)
                if (turns.isNotEmpty()) {
                    return TtsPlan(
                        kind = "converted",
                        sourceLabel = key,
                        turns = turns,
                        payloadJson = buildGeminiPayloadObject(turns, ctx).toString(2),
                        warnings = warnings
                    )
                }
            }

            if (node is JSONObject) {
                val rawVoice = firstStringByKeys(node, VOICE_KEYS).ifBlank { rootVoice }
                val resolvedVoice = resolveVoiceCandidate(rawVoice, ctx.availableVoices)
                val finalVoice = resolvedVoice.ifBlank { pickDefaultVoice(ctx, 0) }
                if (rawVoice.isNotBlank() &&
                    rawVoice.lowercase() !in NON_VOICE_VALUES &&
                    !isKnownGeminiVoice(resolvedVoice, ctx.availableVoices)
                ) {
                    warnings.add("Voice \"$rawVoice\" not in catalog; sending as-is or adjust in Blocks.")
                }
                val style = firstStringByKeys(node, STYLE_KEYS).ifBlank { rootStyle }
                val fullText = firstStringByKeys(node, TEXT_KEYS)

                var segArr: JSONArray? = null
                for (sk in SEGMENT_ARRAY_KEYS) {
                    val candidate = node.optJSONArray(sk)
                    if (candidate != null && candidate.length() > 0) {
                        segArr = candidate
                        break
                    }
                }

                if (segArr != null) {
                    val segTurns = extractTurnsFromSegmentArray(segArr, finalVoice, style, ctx, warnings)
                    val hasMultiSpeaker = segTurns.map { it.speaker }.toSet().size > 1
                    val hasDistinctStyles = segTurns.map { it.style }.filter { it.isNotBlank() }.toSet().size > 1
                    if (fullText.isNotEmpty() && !hasMultiSpeaker && !hasDistinctStyles) {
                        val turns = listOf(SpeechTurn("Speaker 1", finalVoice, style, fullText))
                        return TtsPlan(
                            kind = "converted",
                            sourceLabel = "$key.fullScript",
                            turns = turns,
                            payloadJson = buildGeminiPayloadObject(turns, ctx).toString(2),
                            warnings = warnings
                        )
                    }
                    if (segTurns.isNotEmpty()) {
                        return TtsPlan(
                            kind = "converted",
                            sourceLabel = "$key.segments",
                            turns = segTurns,
                            payloadJson = buildGeminiPayloadObject(segTurns, ctx).toString(2),
                            warnings = warnings
                        )
                    }
                }

                if (fullText.isNotEmpty()) {
                    val turns = listOf(SpeechTurn("Speaker 1", finalVoice, style, fullText))
                    return TtsPlan(
                        kind = "converted",
                        sourceLabel = key,
                        turns = turns,
                        payloadJson = buildGeminiPayloadObject(turns, ctx).toString(2),
                        warnings = warnings
                    )
                }
            }
        }

        val flatText = firstStringByKeys(parsed, TEXT_KEYS)
        val rawFlatVoice = firstStringByKeys(parsed, VOICE_KEYS)
        val resolvedFlatVoice = resolveVoiceCandidate(rawFlatVoice, ctx.availableVoices)
        val flatVoice = when {
            rootVoice.isNotEmpty() && isKnownGeminiVoice(rootVoice, ctx.availableVoices) -> rootVoice
            resolvedFlatVoice.isNotEmpty() && isKnownGeminiVoice(resolvedFlatVoice, ctx.availableVoices) -> resolvedFlatVoice
            else -> pickDefaultVoice(ctx, 0)
        }
        if (rawFlatVoice.isNotBlank() &&
            rawFlatVoice.lowercase() !in NON_VOICE_VALUES &&
            !isKnownGeminiVoice(resolvedFlatVoice, ctx.availableVoices)
        ) {
            warnings.add("Voice \"$rawFlatVoice\" isn't a Gemini voice; using $flatVoice.")
        }

        if (flatText.isNotEmpty()) {
            val turns = listOf(SpeechTurn("Speaker 1", flatVoice, rootStyle, flatText))
            return TtsPlan(
                kind = "converted",
                sourceLabel = "flat JSON",
                turns = turns,
                payloadJson = buildGeminiPayloadObject(turns, ctx).toString(2),
                warnings = warnings
            )
        }

        for (sk in SEGMENT_ARRAY_KEYS) {
            val arr = parsed.optJSONArray(sk)
            if (arr != null && arr.length() > 0) {
                val turns = extractTurnsFromSegmentArray(arr, flatVoice, rootStyle, ctx, warnings)
                if (turns.isNotEmpty()) {
                    return TtsPlan(
                        kind = "converted",
                        sourceLabel = sk,
                        turns = turns,
                        payloadJson = buildGeminiPayloadObject(turns, ctx).toString(2),
                        warnings = warnings
                    )
                }
            }
        }

        val deep = DeepScanState()
        deepScanForSpeech(parsed, deep, ctx, 0)
        deep.bestArr?.let { arr ->
            if (deep.bestArrLen >= deep.bestText.length) {
                val turns = extractTurnsFromSegmentArray(
                    arr,
                    deep.voice.ifBlank { pickDefaultVoice(ctx, 0) },
                    deep.style.ifBlank { rootStyle },
                    ctx,
                    warnings
                )
                if (turns.isNotEmpty()) {
                    return TtsPlan(
                        kind = "converted",
                        sourceLabel = "auto-detected array",
                        turns = turns,
                        payloadJson = buildGeminiPayloadObject(turns, ctx).toString(2),
                        warnings = warnings
                    )
                }
            }
        }
        if (deep.bestText.isNotEmpty()) {
            val turns = listOf(
                SpeechTurn(
                    speaker = "Speaker 1",
                    voice = deep.voice.ifBlank { pickDefaultVoice(ctx, 0) },
                    style = deep.style.ifBlank { rootStyle },
                    text = deep.bestText
                )
            )
            return TtsPlan(
                kind = "converted",
                sourceLabel = "auto-extracted",
                turns = turns,
                payloadJson = buildGeminiPayloadObject(turns, ctx).toString(2),
                warnings = warnings
            )
        }

        throw IllegalArgumentException("Could not find any spoken script/text field inside this JSON.")
    }

    fun buildInspectSummary(plan: TtsPlan): String {
        val totalChars = plan.turns.sumOf { it.text.length }
        val voicesSummary = plan.turns.map { it.voice }.distinct().joinToString(", ")
        val hasStyle = plan.turns.any { it.style.isNotBlank() }
        val prefix = if (plan.kind == "native") "✓" else "Auto-convert:"
        val turnLabel = if (plan.turns.size > 1) "${plan.turns.size} turns" else "1 turn"
        val stylePart = if (hasStyle) " · Style set" else ""
        val warningPart = if (plan.warnings.isNotEmpty()) " (${plan.warnings.first()})" else ""
        return "$prefix ${plan.sourceLabel} · Voice: $voicesSummary$stylePart · $turnLabel · $totalChars chars$warningPart"
    }
}
