package com.example.model

import androidx.compose.ui.text.input.TextFieldValue
import com.example.security.NativeBridge
import java.util.UUID

val DEFAULT_BASE_URL: String
    get() = NativeBridge.getDefaultApiBaseUrl()

enum class StudioTab(val title: String) {
    STUDIO("Studio"),
    VOICES("Voices"),
    SETTINGS("Settings")
}

enum class InputMode {
    TRANSCRIPT,
    JSON
}

enum class VoiceType(val badge: String) {
    PREBUILT("Prebuilt"),
    CUSTOM("Custom")
}

enum class VoiceTypeFilter(val label: String) {
    ALL("All Voice Types"),
    PREBUILT("Prebuilt Studio Voices"),
    CUSTOM("My Custom / Designed Voices")
}

data class SpeechBlock(
    val id: String = UUID.randomUUID().toString(),
    val speaker: String,
    val voice: String,
    val style: String,
    val textField: TextFieldValue
) {
    val text: String get() = textField.text
}

data class VoiceItem(
    val id: String,
    val name: String,
    val type: VoiceType,
    val description: String
)

data class ModelOption(
    val id: String,
    val displayLabel: String
)

data class SelectOption(
    val value: String,
    val label: String
)

data class SpeechTurn(
    val speaker: String,
    val voice: String,
    val style: String,
    val text: String
)

data class TtsPlan(
    val kind: String, // "native" or "converted"
    val sourceLabel: String,
    val turns: List<SpeechTurn>,
    val payloadJson: String,
    val warnings: List<String>
)

sealed interface JsonInspectState {
    data object Empty : JsonInspectState
    data class Valid(
        val isNative: Boolean,
        val message: String,
        val plan: TtsPlan
    ) : JsonInspectState
    data class Error(val message: String) : JsonInspectState
}

enum class AudioStatusKind {
    READY,
    GENERATING,
    SUCCESS,
    ERROR
}

object StudioDefaults {
    val EXPRESSION_TAGS = listOf(
        "<gasp>",
        "<laugh>",
        "<chuckle>",
        "<sigh>",
        "<cough>",
        "<breath>",
        "<throat-clearing>",
        "<yawn>",
        "<sniff>",
        "<short pause>",
        "<long pause>"
    )

    val DEFAULT_MODELS = listOf(
        ModelOption("gemini-3.8-flash-tts", "gemini-3.8-flash-tts (Default)"),
        ModelOption("gemini-3.8-flash-lite-tts", "gemini-3.8-flash-lite-tts"),
        ModelOption("gemini-3.1-flash-tts-preview", "gemini-3.1-flash-tts-preview"),
        ModelOption("gemini-2.5-flash-preview-tts", "gemini-2.5-flash-preview-tts"),
        ModelOption("gemini-2.5-pro-preview-tts", "gemini-2.5-pro-preview-tts")
    )

    val LANGUAGE_OPTIONS = listOf(
        SelectOption("", "Auto-Detect Language (Recommended)"),
        SelectOption("en-US", "English (US) - en-US"),
        SelectOption("en-IN", "English (India) - en-IN"),
        SelectOption("ml-IN", "Malayalam (India) - ml-IN"),
        SelectOption("hi-IN", "Hindi (India) - hi-IN"),
        SelectOption("ta-IN", "Tamil (India) - ta-IN"),
        SelectOption("te-IN", "Telugu (India) - te-IN"),
        SelectOption("kn-IN", "Kannada (India) - kn-IN"),
        SelectOption("es-ES", "Spanish - es-ES"),
        SelectOption("fr-FR", "French - fr-FR"),
        SelectOption("ja-JP", "Japanese - ja-JP")
    )

    val AUDIO_ENCODING_OPTIONS = listOf(
        SelectOption("LINEAR16", "WAV / LINEAR16 (24 kHz Default)"),
        SelectOption("MULAW", "MULAW (Telephony 8 kHz)"),
        SelectOption("ALAW", "ALAW (Telephony 8 kHz)")
    )

    val FALLBACK_VOICES = listOf(
        VoiceItem("Kore", "Kore", VoiceType.PREBUILT, "Firm & clear · Medium pitch"),
        VoiceItem("Puck", "Puck", VoiceType.PREBUILT, "Upbeat & lively · Medium-high pitch"),
        VoiceItem("Charon", "Charon", VoiceType.PREBUILT, "Informative & deep · Low pitch"),
        VoiceItem("Aoede", "Aoede", VoiceType.PREBUILT, "Breezy & warm · Medium pitch"),
        VoiceItem("Fenrir", "Fenrir", VoiceType.PREBUILT, "Excitable & bold · Low-medium pitch"),
        VoiceItem("Leda", "Leda", VoiceType.PREBUILT, "Youthful & bright · Medium-high pitch"),
        VoiceItem("Orus", "Orus", VoiceType.PREBUILT, "Firm & steady · Low pitch"),
        VoiceItem("Zephyr", "Zephyr", VoiceType.PREBUILT, "Bright & friendly · Medium pitch"),
        VoiceItem("Fola", "Fola", VoiceType.PREBUILT, "Expressive & natural · Medium pitch"),
        VoiceItem("Sola", "Sola", VoiceType.PREBUILT, "Gentle & relaxed · Very high pitch"),
        VoiceItem("Lumi", "Lumi", VoiceType.PREBUILT, "Warm & approachable · Low pitch"),
        VoiceItem("Koda", "Koda", VoiceType.PREBUILT, "Direct & helpful · Medium-low pitch"),
        VoiceItem("Nika", "Nika", VoiceType.PREBUILT, "Warm & approachable · Medium pitch"),
        VoiceItem("Tavi", "Tavi", VoiceType.PREBUILT, "Quiet & intimate · Medium-high pitch"),
        VoiceItem("Kira", "Kira", VoiceType.PREBUILT, "Cool & confident · Medium pitch"),
        VoiceItem("Ludo", "Ludo", VoiceType.PREBUILT, "Confident & clear · Low pitch"),
        VoiceItem("Mako", "Mako", VoiceType.PREBUILT, "Energetic & colorful · Low pitch"),
        VoiceItem("Brio", "Brio", VoiceType.PREBUILT, "Quiet & intimate · Medium-low pitch"),
        VoiceItem("Bodi", "Bodi", VoiceType.PREBUILT, "Quiet & intimate · Low pitch"),
        VoiceItem("Callirrhoe", "Callirrhoe", VoiceType.PREBUILT, "Easy-going · Medium pitch"),
        VoiceItem("Autonoe", "Autonoe", VoiceType.PREBUILT, "Bright · Medium pitch"),
        VoiceItem("Enceladus", "Enceladus", VoiceType.PREBUILT, "Breathy · Low pitch"),
        VoiceItem("Iapetus", "Iapetus", VoiceType.PREBUILT, "Clear · Low-medium pitch"),
        VoiceItem("Umbriel", "Umbriel", VoiceType.PREBUILT, "Easy-going · Low pitch"),
        VoiceItem("Algieba", "Algieba", VoiceType.PREBUILT, "Smooth · Low pitch"),
        VoiceItem("Despina", "Despina", VoiceType.PREBUILT, "Smooth · Medium pitch"),
        VoiceItem("Erinome", "Erinome", VoiceType.PREBUILT, "Clear · Medium pitch"),
        VoiceItem("Algenib", "Algenib", VoiceType.PREBUILT, "Gravelly · Low pitch"),
        VoiceItem("Rasalgethi", "Rasalgethi", VoiceType.PREBUILT, "Informative · Medium pitch"),
        VoiceItem("Laomedeia", "Laomedeia", VoiceType.PREBUILT, "Upbeat · Medium-high pitch"),
        VoiceItem("Achernar", "Achernar", VoiceType.PREBUILT, "Soft · High pitch"),
        VoiceItem("Alnilam", "Alnilam", VoiceType.PREBUILT, "Firm · Low-medium pitch"),
        VoiceItem("Schedar", "Schedar", VoiceType.PREBUILT, "Even · Low-medium pitch"),
        VoiceItem("Gacrux", "Gacrux", VoiceType.PREBUILT, "Mature · Medium pitch"),
        VoiceItem("Pulcherrima", "Pulcherrima", VoiceType.PREBUILT, "Forward · Medium-high pitch"),
        VoiceItem("Achird", "Achird", VoiceType.PREBUILT, "Friendly · Medium pitch"),
        VoiceItem("Zubenelgenubi", "Zubenelgenubi", VoiceType.PREBUILT, "Casual · Low-medium pitch"),
        VoiceItem("Vindemiatrix", "Vindemiatrix", VoiceType.PREBUILT, "Gentle · Medium pitch"),
        VoiceItem("Sadachbia", "Sadachbia", VoiceType.PREBUILT, "Lively · Low pitch"),
        VoiceItem("Sadaltager", "Sadaltager", VoiceType.PREBUILT, "Knowledgeable · Medium pitch"),
        VoiceItem("Sulafat", "Sulafat", VoiceType.PREBUILT, "Warm · Medium pitch")
    )

    fun initialSpeechBlocks(): List<SpeechBlock> = listOf(
        SpeechBlock(
            speaker = "Speaker 1",
            voice = "Kore",
            style = "Warm, cheerful, and natural",
            textField = TextFieldValue(
                "<chuckle> That's a great idea! <short pause> Let's test Gemini's dedicated text-to-speech right now."
            )
        )
    )

    fun sampleDialogueBlocks(): List<SpeechBlock> = listOf(
        SpeechBlock(
            speaker = "Maya",
            voice = "Kore",
            style = "Warm, curious, and conversational",
            textField = TextFieldValue(
                "Wait a second... <short pause> did you just hear how natural this new voice model sounds?"
            )
        ),
        SpeechBlock(
            speaker = "Dev",
            voice = "Puck",
            style = "Upbeat and excited",
            textField = TextFieldValue(
                "<laugh> Right? Putting the style notes outside the transcript keeps every single line crystal clear!"
            )
        )
    )
}

fun isLegacyPreviewModel(modelId: String?): Boolean {
    if (modelId.isNullOrBlank()) return false
    return Regex("gemini-2\\.5|gemini-3\\.1", RegexOption.IGNORE_CASE).containsMatchIn(modelId)
}
