package com.example.ui

import android.app.Application
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AudioUtils
import com.example.data.GeminiTtsApiClient
import com.example.data.SettingsStorage
import com.example.data.SmartJsonConverter
import com.example.model.AudioStatusKind
import com.example.model.DEFAULT_BASE_URL
import com.example.model.InputMode
import com.example.model.JsonInspectState
import com.example.model.ModelOption
import com.example.model.SpeechBlock
import com.example.model.StudioDefaults
import com.example.model.StudioTab
import com.example.model.VoiceItem
import com.example.model.VoiceType
import com.example.model.VoiceTypeFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class GeneratedAudioState(
    val wavBytes: ByteArray? = null,
    val tempFile: File? = null,
    val filename: String = "gemini-tts-output.wav",
    val mimeLabel: String = "Ready",
    val statusKind: AudioStatusKind = AudioStatusKind.READY,
    val isPlaying: Boolean = false,
    val currentPositionMs: Int = 0,
    val durationMs: Int = 0,
    val waveformBars: List<Float> = emptyList()
) {
    val hasAudio: Boolean get() = wavBytes != null && tempFile != null
}

data class TtsStudioUiState(
    val activeTab: StudioTab = StudioTab.STUDIO,
    val inputMode: InputMode = InputMode.TRANSCRIPT,
    val speechBlocks: List<SpeechBlock> = StudioDefaults.initialSpeechBlocks(),
    val rawJsonText: String = "",
    val jsonInspectState: JsonInspectState = JsonInspectState.Empty,
    val isGenerating: Boolean = false,
    val audioState: GeneratedAudioState = GeneratedAudioState(),
    val errorMessage: String = "",

    // Voices library
    val availableVoices: List<VoiceItem> = StudioDefaults.FALLBACK_VOICES,
    val voiceSearchQuery: String = "",
    val voiceTypeFilter: VoiceTypeFilter = VoiceTypeFilter.ALL,
    val targetSpeakerIndex: Int = 0,
    val isFetchingVoices: Boolean = false,
    val previewingVoiceId: String? = null,
    val voicePendingDelete: VoiceItem? = null,

    // Settings
    val apiKey: String = "",
    val showApiKey: Boolean = false,
    val rememberKey: Boolean = true,
    val baseUrl: String = DEFAULT_BASE_URL,
    val models: List<ModelOption> = StudioDefaults.DEFAULT_MODELS,
    val selectedModelId: String = "gemini-3.8-flash-tts",
    val languageCode: String = "",
    val audioEncoding: String = "LINEAR16",
    val temperature: Float = 1.0f,
    val sendTemperature: Boolean = false,
    val isFetchingAll: Boolean = false,
    val isFetchingModels: Boolean = false,
    val isConnected: Boolean = false,
    val syncedModelCount: Int = 0,
    val syncedVoiceCount: Int = 0,
    val connectionDetail: String = "Not connected yet. Enter your API key and tap Fetch Live."
) {
    val filteredVoices: List<VoiceItem>
        get() {
            val q = voiceSearchQuery.trim().lowercase()
            return availableVoices.filter { v ->
                val matchesType = when (voiceTypeFilter) {
                    VoiceTypeFilter.ALL -> true
                    VoiceTypeFilter.PREBUILT -> v.type == VoiceType.PREBUILT
                    VoiceTypeFilter.CUSTOM -> v.type == VoiceType.CUSTOM
                }
                val matchesQuery = q.isEmpty() ||
                    v.name.lowercase().contains(q) ||
                    v.id.lowercase().contains(q) ||
                    v.description.lowercase().contains(q)
                matchesType && matchesQuery
            }
        }
}

sealed interface StudioEffect {
    data class Toast(val message: String) : StudioEffect
    data class LaunchSaveDocument(val suggestedName: String) : StudioEffect
}

class TtsStudioViewModel(application: Application) : AndroidViewModel(application) {

    private val storage = SettingsStorage(application)
    private val apiClient = GeminiTtsApiClient()

    private val _uiState = MutableStateFlow(loadInitialState())
    val uiState: StateFlow<TtsStudioUiState> = _uiState.asStateFlow()

    private val _effects = MutableSharedFlow<StudioEffect>(extraBufferCapacity = 16)
    val effects: SharedFlow<StudioEffect> = _effects.asSharedFlow()

    private var mainPlayer: MediaPlayer? = null
    private var previewPlayer: MediaPlayer? = null
    private var previewTempFile: File? = null
    private var progressJob: Job? = null
    private var jsonInspectJob: Job? = null

    init {
        syncJsonFromBlocks(silent = true)
    }

    private fun loadInitialState(): TtsStudioUiState {
        val remember = storage.loadRememberKey()
        val savedKey = if (remember) storage.loadApiKey() else ""
        val detail = if (savedKey.isNotBlank()) {
            "Saved API key loaded. Tap Fetch Live to sync models & voices."
        } else {
            "Not connected yet. Enter your API key and tap Fetch Live."
        }
        return TtsStudioUiState(
            apiKey = savedKey,
            rememberKey = remember,
            baseUrl = storage.loadBaseUrl(),
            selectedModelId = storage.loadSelectedModel(),
            languageCode = storage.loadLanguageCode(),
            audioEncoding = storage.loadAudioEncoding(),
            temperature = storage.loadTemperature(),
            sendTemperature = storage.loadSendTemperature(),
            connectionDetail = detail
        )
    }

    private fun converterContext(state: TtsStudioUiState = _uiState.value) =
        SmartJsonConverter.ConverterContext(
            modelId = state.selectedModelId,
            languageCode = state.languageCode,
            audioEncoding = state.audioEncoding,
            sendTemperature = state.sendTemperature,
            temperature = state.temperature,
            availableVoices = state.availableVoices,
            currentBlocks = state.speechBlocks
        )

    private fun emitToast(message: String) {
        _effects.tryEmit(StudioEffect.Toast(message))
    }

    private fun persistApiKeyIfAllowed(key: String = _uiState.value.apiKey.trim()) {
        if (key.isNotEmpty() && _uiState.value.rememberKey) {
            storage.saveApiKey(key)
        }
    }

    private fun effectiveBaseUrl(): String {
        return _uiState.value.baseUrl.trim().trimEnd('/').ifBlank { DEFAULT_BASE_URL }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = "") }
    }

    private fun showError(msg: String) {
        _uiState.update { it.copy(errorMessage = msg) }
    }

    // =========================================================================
    // Navigation & Input Mode
    // =========================================================================
    fun switchTab(tab: StudioTab) {
        _uiState.update { state ->
            val safeTargetIdx = state.targetSpeakerIndex.coerceIn(0, (state.speechBlocks.size - 1).coerceAtLeast(0))
            state.copy(activeTab = tab, errorMessage = "", targetSpeakerIndex = safeTargetIdx)
        }
    }

    fun switchInputMode(mode: InputMode) {
        _uiState.update { it.copy(inputMode = mode) }
        if (mode == InputMode.JSON) {
            if (_uiState.value.rawJsonText.isBlank()) {
                syncJsonFromBlocks(silent = true)
            } else {
                inspectRawJsonNow()
            }
        }
    }

    // =========================================================================
    // Studio Speech Blocks
    // =========================================================================
    fun updateBlockSpeaker(blockId: String, speaker: String) {
        _uiState.update { state ->
            state.copy(
                speechBlocks = state.speechBlocks.map {
                    if (it.id == blockId) it.copy(speaker = speaker) else it
                }
            )
        }
    }

    fun updateBlockVoice(blockId: String, voiceId: String) {
        _uiState.update { state ->
            state.copy(
                speechBlocks = state.speechBlocks.map {
                    if (it.id == blockId) it.copy(voice = voiceId) else it
                }
            )
        }
    }

    fun updateBlockStyle(blockId: String, style: String) {
        _uiState.update { state ->
            state.copy(
                speechBlocks = state.speechBlocks.map {
                    if (it.id == blockId) it.copy(style = style) else it
                }
            )
        }
    }

    fun updateBlockTextField(blockId: String, value: TextFieldValue) {
        _uiState.update { state ->
            state.copy(
                speechBlocks = state.speechBlocks.map {
                    if (it.id == blockId) it.copy(textField = value) else it
                }
            )
        }
    }

    fun insertTagAtCursor(blockId: String, tag: String) {
        _uiState.update { state ->
            state.copy(
                speechBlocks = state.speechBlocks.map { block ->
                    if (block.id != blockId) return@map block
                    val tfv = block.textField
                    val full = tfv.text
                    val start = tfv.selection.min.coerceIn(0, full.length)
                    val end = tfv.selection.max.coerceIn(start, full.length)
                    val before = full.substring(0, start)
                    val after = full.substring(end)
                    val padBefore = if (before.isNotEmpty() && !before.last().isWhitespace()) " " else ""
                    val padAfter = " "
                    val inserted = "$before$padBefore$tag$padAfter$after"
                    val nextCursor = (before + padBefore + tag + padAfter).length
                    block.copy(
                        textField = TextFieldValue(
                            text = inserted,
                            selection = TextRange(nextCursor)
                        )
                    )
                }
            )
        }
    }

    fun addSpeechBlock() {
        _uiState.update { state ->
            val nextNum = state.speechBlocks.size + 1
            val newBlock = SpeechBlock(
                speaker = "Speaker $nextNum",
                voice = if (nextNum % 2 == 0) "Puck" else "Kore",
                style = "Calm and conversational",
                textField = TextFieldValue("Sounds great! <short pause> Let's get started.")
            )
            state.copy(speechBlocks = state.speechBlocks + newBlock)
        }
    }

    fun removeSpeechBlock(blockId: String) {
        _uiState.update { state ->
            if (state.speechBlocks.size <= 1) return@update state
            val updated = state.speechBlocks.filterNot { it.id == blockId }
            val safeTargetIdx = state.targetSpeakerIndex.coerceIn(0, updated.lastIndex)
            state.copy(speechBlocks = updated, targetSpeakerIndex = safeTargetIdx)
        }
    }

    fun loadSampleDialogue() {
        _uiState.update { state ->
            state.copy(
                speechBlocks = StudioDefaults.sampleDialogueBlocks(),
                targetSpeakerIndex = 0
            )
        }
        if (_uiState.value.inputMode == InputMode.JSON) {
            syncJsonFromBlocks(silent = true)
        }
        emitToast("Loaded 2-speaker demo")
    }

    // =========================================================================
    // Smart JSON Mode
    // =========================================================================
    fun updateRawJson(newText: String) {
        _uiState.update { it.copy(rawJsonText = newText) }
        jsonInspectJob?.cancel()
        jsonInspectJob = viewModelScope.launch {
            delay(220)
            inspectRawJsonNow()
        }
    }

    private fun inspectRawJsonNow() {
        val state = _uiState.value
        val raw = state.rawJsonText.trim()
        if (raw.isEmpty()) {
            _uiState.update { it.copy(jsonInspectState = JsonInspectState.Empty) }
            return
        }
        val result = runCatching {
            val parsed = SmartJsonConverter.parseFlexibleJson(raw)
            SmartJsonConverter.extractTtsPlanFromAnyJson(parsed, converterContext(state))
        }
        result.fold(
            onSuccess = { plan ->
                val summary = SmartJsonConverter.buildInspectSummary(plan)
                _uiState.update {
                    it.copy(
                        jsonInspectState = JsonInspectState.Valid(
                            isNative = plan.kind == "native",
                            message = summary,
                            plan = plan
                        )
                    )
                }
            },
            onFailure = { err ->
                _uiState.update {
                    it.copy(
                        jsonInspectState = JsonInspectState.Error(
                            "JSON error: ${err.message ?: "Invalid syntax"}"
                        )
                    )
                }
            }
        )
    }

    fun syncJsonFromBlocks(silent: Boolean = false) {
        val json = SmartJsonConverter.buildPayloadFromBlocks(converterContext())
        _uiState.update { it.copy(rawJsonText = json) }
        inspectRawJsonNow()
        if (!silent) emitToast("Synced JSON from blocks")
    }

    fun convertJsonInPlace() {
        dismissError()
        val state = _uiState.value
        runCatching {
            val parsed = SmartJsonConverter.parseFlexibleJson(state.rawJsonText)
            SmartJsonConverter.extractTtsPlanFromAnyJson(parsed, converterContext(state))
        }.fold(
            onSuccess = { plan ->
                _uiState.update { it.copy(rawJsonText = plan.payloadJson) }
                inspectRawJsonNow()
                emitToast("Converted to Gemini TTS JSON!")
            },
            onFailure = { err ->
                showError("Cannot convert JSON: ${err.message}")
            }
        )
    }

    fun loadJsonIntoBlocks() {
        dismissError()
        val state = _uiState.value
        runCatching {
            val parsed = SmartJsonConverter.parseFlexibleJson(state.rawJsonText)
            val plan = SmartJsonConverter.extractTtsPlanFromAnyJson(parsed, converterContext(state))
            if (plan.turns.isEmpty()) throw IllegalArgumentException("No spoken turns found.")
            plan.turns.mapIndexed { idx, t ->
                SpeechBlock(
                    speaker = t.speaker.ifBlank { "Speaker ${idx + 1}" },
                    voice = t.voice.ifBlank { if (idx % 2 == 1) "Puck" else "Kore" },
                    style = t.style,
                    textField = TextFieldValue(t.text)
                )
            }
        }.fold(
            onSuccess = { newBlocks ->
                _uiState.update {
                    it.copy(
                        speechBlocks = newBlocks,
                        inputMode = InputMode.TRANSCRIPT,
                        targetSpeakerIndex = 0
                    )
                }
                val suffix = if (newBlocks.size > 1) "s" else ""
                emitToast("Loaded ${newBlocks.size} turn$suffix into Blocks!")
            },
            onFailure = { err ->
                showError("Cannot load into Blocks: ${err.message}")
            }
        )
    }

    fun formatRawJson() {
        dismissError()
        runCatching {
            SmartJsonConverter.formatJsonPretty(_uiState.value.rawJsonText)
        }.fold(
            onSuccess = { formatted ->
                _uiState.update { it.copy(rawJsonText = formatted) }
                inspectRawJsonNow()
                emitToast("JSON formatted")
            },
            onFailure = { err ->
                showError("Invalid JSON: ${err.message}")
            }
        )
    }

    fun getCopyableJson(): Pair<String, String> {
        val state = _uiState.value
        val ctx = converterContext(state)
        return if (state.inputMode == InputMode.JSON) {
            runCatching {
                val parsed = SmartJsonConverter.parseFlexibleJson(state.rawJsonText)
                val plan = SmartJsonConverter.extractTtsPlanFromAnyJson(parsed, ctx)
                val toastLabel = if (plan.kind == "native") "JSON copied!" else "Converted Gemini JSON copied!"
                plan.payloadJson to toastLabel
            }.getOrElse {
                state.rawJsonText to "Raw text copied!"
            }
        } else {
            SmartJsonConverter.buildPayloadFromBlocks(ctx) to "JSON copied!"
        }
    }

    // =========================================================================
    // Speech Generation & Audio Player
    // =========================================================================
    fun generateSpeech() {
        dismissError()
        val state = _uiState.value
        val key = state.apiKey.trim()
        if (key.isEmpty()) {
            switchTab(StudioTab.SETTINGS)
            showError("Please enter your Gemini API key in Settings first.")
            return
        }
        persistApiKeyIfAllowed(key)

        val ctx = converterContext(state)
        val payloadPair = runCatching {
            if (state.inputMode == InputMode.JSON) {
                val parsed = SmartJsonConverter.parseFlexibleJson(state.rawJsonText)
                val plan = SmartJsonConverter.extractTtsPlanFromAnyJson(parsed, ctx)
                inspectRawJsonNow()
                val note = if (plan.kind != "native") "Auto-converted (${plan.sourceLabel})" else ""
                plan.payloadJson to note
            } else {
                SmartJsonConverter.buildPayloadFromBlocks(ctx) to ""
            }
        }

        val (payloadJson, autoNote) = payloadPair.getOrElse { err ->
            showError("Invalid JSON input: ${err.message}")
            return
        }

        val model = state.selectedModelId
        _uiState.update {
            it.copy(
                isGenerating = true,
                audioState = it.audioState.copy(
                    mimeLabel = "Generating...",
                    statusKind = AudioStatusKind.GENERATING
                )
            )
        }

        viewModelScope.launch {
            val result = apiClient.generateSpeech(effectiveBaseUrl(), key, model, payloadJson)
            result.fold(
                onSuccess = { response ->
                    val decodeResult = withContext(Dispatchers.Default) {
                        runCatching {
                            val wavBytes = AudioUtils.base64ToPlayableWavBytes(
                                response.base64Data,
                                response.mimeType
                            )
                            val tempFile = AudioUtils.writeTempWav(
                                getApplication(),
                                "gemini_tts",
                                wavBytes
                            )
                            val bars = AudioUtils.extractWaveformBars(wavBytes, barCount = 44)
                            Triple(wavBytes, tempFile, bars)
                        }
                    }

                    decodeResult.fold(
                        onSuccess = { (wavBytes, tempFile, bars) ->
                            val cleanMime = response.mimeType.substringBefore(";").ifBlank { "audio/wav" }
                            val filename = "$model-${System.currentTimeMillis()}.wav"

                            // Delete previous temp file cleanly
                            val oldFile = _uiState.value.audioState.tempFile
                            _uiState.update {
                                it.copy(
                                    isGenerating = false,
                                    audioState = GeneratedAudioState(
                                        wavBytes = wavBytes,
                                        tempFile = tempFile,
                                        filename = filename,
                                        mimeLabel = "$cleanMime · Ready",
                                        statusKind = AudioStatusKind.SUCCESS,
                                        waveformBars = bars
                                    )
                                )
                            }
                            if (oldFile != null && oldFile.absolutePath != tempFile.absolutePath) {
                                oldFile.delete()
                            }
                            startMainAudioPlayback(tempFile, autoPlay = true)
                            emitToast(if (autoNote.isNotEmpty()) "Audio ready · $autoNote" else "Audio ready!")
                        },
                        onFailure = { decodeErr ->
                            showError("Audio decode error: ${decodeErr.message}")
                            _uiState.update {
                                it.copy(
                                    isGenerating = false,
                                    audioState = it.audioState.copy(
                                        mimeLabel = "Error",
                                        statusKind = AudioStatusKind.ERROR
                                    )
                                )
                            }
                        }
                    )
                },
                onFailure = { err ->
                    showError("Generation failed: ${err.message}")
                    _uiState.update {
                        it.copy(
                            isGenerating = false,
                            audioState = it.audioState.copy(
                                mimeLabel = "Error",
                                statusKind = AudioStatusKind.ERROR
                            )
                        )
                    }
                }
            )
        }
    }

    private fun stopPreviewPlayer() {
        runCatching {
            previewPlayer?.stop()
            previewPlayer?.release()
        }
        previewPlayer = null
        previewTempFile?.delete()
        previewTempFile = null
        _uiState.update { it.copy(previewingVoiceId = null) }
    }

    private fun startMainAudioPlayback(file: File, autoPlay: Boolean) {
        stopPreviewPlayer()
        progressJob?.cancel()
        runCatching {
            mainPlayer?.stop()
            mainPlayer?.release()
        }
        mainPlayer = null

        runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setDataSource(file.absolutePath)
                setOnPreparedListener { player ->
                    val dur = player.duration.coerceAtLeast(0)
                    _uiState.update {
                        it.copy(
                            audioState = it.audioState.copy(
                                durationMs = dur,
                                currentPositionMs = 0,
                                isPlaying = autoPlay
                            )
                        )
                    }
                    if (autoPlay) {
                        player.start()
                        startProgressPolling()
                    }
                }
                setOnCompletionListener {
                    progressJob?.cancel()
                    _uiState.update {
                        it.copy(
                            audioState = it.audioState.copy(
                                isPlaying = false,
                                currentPositionMs = it.audioState.durationMs
                            )
                        )
                    }
                }
                setOnErrorListener { _, _, _ ->
                    progressJob?.cancel()
                    _uiState.update {
                        it.copy(audioState = it.audioState.copy(isPlaying = false))
                    }
                    true
                }
                prepareAsync()
            }
            mainPlayer = mp
        }.onFailure { err ->
            showError("Playback error: ${err.message}")
        }
    }

    private fun startProgressPolling() {
        progressJob?.cancel()
        progressJob = viewModelScope.launch {
            while (isActive) {
                val mp = mainPlayer ?: break
                val playing = runCatching { mp.isPlaying }.getOrDefault(false)
                if (!playing) break
                val pos = runCatching { mp.currentPosition }.getOrDefault(0)
                val dur = runCatching { mp.duration }.getOrDefault(_uiState.value.audioState.durationMs)
                _uiState.update {
                    it.copy(
                        audioState = it.audioState.copy(
                            currentPositionMs = pos,
                            durationMs = dur.coerceAtLeast(0),
                            isPlaying = true
                        )
                    )
                }
                delay(100)
            }
        }
    }

    fun togglePlayPause() {
        val audio = _uiState.value.audioState
        val tempFile = audio.tempFile ?: return
        stopPreviewPlayer()

        val mp = mainPlayer
        if (mp == null) {
            startMainAudioPlayback(tempFile, autoPlay = true)
            return
        }

        val isCurrentlyPlaying = runCatching { mp.isPlaying }.getOrDefault(false)
        if (isCurrentlyPlaying) {
            runCatching { mp.pause() }
            progressJob?.cancel()
            _uiState.update { it.copy(audioState = it.audioState.copy(isPlaying = false)) }
        } else {
            if (audio.durationMs > 0 && audio.currentPositionMs >= audio.durationMs - 120) {
                runCatching { mp.seekTo(0) }
            }
            runCatching { mp.start() }
            _uiState.update { it.copy(audioState = it.audioState.copy(isPlaying = true)) }
            startProgressPolling()
        }
    }

    fun seekAudio(positionMs: Int) {
        val mp = mainPlayer ?: return
        val clamped = positionMs.coerceIn(0, _uiState.value.audioState.durationMs)
        runCatching { mp.seekTo(clamped) }
        _uiState.update {
            it.copy(audioState = it.audioState.copy(currentPositionMs = clamped))
        }
    }

    fun downloadGeneratedAudio() {
        val audio = _uiState.value.audioState
        val bytes = audio.wavBytes ?: return
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                AudioUtils.saveWavViaMediaStore(getApplication(), audio.filename, bytes)
            }
            result.fold(
                onSuccess = { savedMessage ->
                    if (savedMessage != null) {
                        emitToast(savedMessage)
                    } else {
                        _effects.tryEmit(StudioEffect.LaunchSaveDocument(audio.filename))
                    }
                },
                onFailure = { err ->
                    showError("Save failed: ${err.message}")
                }
            )
        }
    }

    fun writeGeneratedAudioToUri(uri: Uri) {
        val bytes = _uiState.value.audioState.wavBytes ?: return
        viewModelScope.launch {
            val res = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use {
                        it.write(bytes)
                    } ?: throw IllegalStateException("Cannot open destination URI.")
                }
            }
            res.fold(
                onSuccess = { emitToast("WAV saved successfully!") },
                onFailure = { err -> showError("Save failed: ${err.message}") }
            )
        }
    }

    // =========================================================================
    // Voices Library
    // =========================================================================
    fun setTargetSpeakerIndex(idx: Int) {
        val maxIdx = (_uiState.value.speechBlocks.size - 1).coerceAtLeast(0)
        _uiState.update { it.copy(targetSpeakerIndex = idx.coerceIn(0, maxIdx)) }
    }

    fun updateVoiceSearch(query: String) {
        _uiState.update { it.copy(voiceSearchQuery = query) }
    }

    fun updateVoiceTypeFilter(filter: VoiceTypeFilter) {
        _uiState.update { it.copy(voiceTypeFilter = filter) }
    }

    fun assignVoice(voice: VoiceItem) {
        _uiState.update { state ->
            val targetIdx = state.targetSpeakerIndex.coerceIn(0, (state.speechBlocks.size - 1).coerceAtLeast(0))
            val updatedBlocks = state.speechBlocks.mapIndexed { idx, block ->
                if (idx == targetIdx) block.copy(voice = voice.id) else block
            }
            state.copy(
                speechBlocks = updatedBlocks,
                activeTab = StudioTab.STUDIO,
                errorMessage = ""
            )
        }
        emitToast("Assigned ${voice.name}")
    }

    fun previewVoice(voice: VoiceItem) {
        if (_uiState.value.previewingVoiceId == voice.id) {
            stopPreviewPlayer()
            return
        }
        val state = _uiState.value
        val key = state.apiKey.trim()
        if (key.isEmpty()) {
            switchTab(StudioTab.SETTINGS)
            showError("Enter your API key in Settings to preview voices.")
            return
        }
        persistApiKeyIfAllowed(key)
        dismissError()
        stopPreviewPlayer()

        // Pause main player if playing so preview is clear
        if (mainPlayer?.isPlaying == true) {
            runCatching { mainPlayer?.pause() }
            progressJob?.cancel()
            _uiState.update { it.copy(audioState = it.audioState.copy(isPlaying = false)) }
        }

        val model = state.selectedModelId
        _uiState.update { it.copy(previewingVoiceId = voice.id) }
        emitToast("Previewing ${voice.name}...")

        val payload = JSONObject()
            .put(
                "contents",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put(
                            "parts",
                            JSONArray().put(
                                JSONObject().put("text", "Hi! I am ${voice.name}. Ready whenever you are.")
                            )
                        )
                )
            )
            .put(
                "generationConfig",
                JSONObject()
                    .put("responseModalities", JSONArray().put("AUDIO"))
                    .put(
                        "speechConfig",
                        JSONObject().put(
                            "voiceConfig",
                            SmartJsonConverter.buildVoiceConfig(voice.id, model)
                        )
                    )
            )
            .toString()

        viewModelScope.launch {
            val result = apiClient.generateSpeech(effectiveBaseUrl(), key, model, payload)
            result.fold(
                onSuccess = { response ->
                    val fileResult = withContext(Dispatchers.Default) {
                        runCatching {
                            val wavBytes = AudioUtils.base64ToPlayableWavBytes(
                                response.base64Data,
                                response.mimeType
                            )
                            AudioUtils.writeTempWav(getApplication(), "preview", wavBytes)
                        }
                    }
                    fileResult.fold(
                        onSuccess = { file ->
                            if (_uiState.value.previewingVoiceId != voice.id) {
                                file.delete()
                                return@fold
                            }
                            previewTempFile = file
                            runCatching {
                                previewPlayer = MediaPlayer().apply {
                                    setAudioAttributes(
                                        AudioAttributes.Builder()
                                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                                            .setUsage(AudioAttributes.USAGE_MEDIA)
                                            .build()
                                    )
                                    setDataSource(file.absolutePath)
                                    setOnPreparedListener { it.start() }
                                    setOnCompletionListener { stopPreviewPlayer() }
                                    setOnErrorListener { _, _, _ ->
                                        stopPreviewPlayer()
                                        true
                                    }
                                    prepareAsync()
                                }
                            }.onFailure {
                                stopPreviewPlayer()
                                showError("Preview playback failed: ${it.message}")
                            }
                        },
                        onFailure = { err ->
                            stopPreviewPlayer()
                            showError("Preview error: ${err.message}")
                        }
                    )
                },
                onFailure = { err ->
                    stopPreviewPlayer()
                    showError("Preview error: ${err.message}")
                }
            )
        }
    }

    fun requestDeleteVoice(voice: VoiceItem) {
        if (voice.type != VoiceType.CUSTOM || !voice.id.startsWith("voice_")) return
        _uiState.update { it.copy(voicePendingDelete = voice) }
    }

    fun dismissDeleteDialog() {
        _uiState.update { it.copy(voicePendingDelete = null) }
    }

    fun confirmDeleteVoice() {
        val voice = _uiState.value.voicePendingDelete ?: return
        _uiState.update { it.copy(voicePendingDelete = null) }
        val key = _uiState.value.apiKey.trim()
        if (key.isEmpty()) {
            showError("Enter your API key in Settings first.")
            return
        }
        dismissError()
        viewModelScope.launch {
            val result = apiClient.deleteCustomVoice(effectiveBaseUrl(), key, voice.id)
            result.fold(
                onSuccess = {
                    _uiState.update { state ->
                        state.copy(
                            availableVoices = state.availableVoices.filterNot { it.id == voice.id }
                        )
                    }
                    emitToast("Custom voice deleted")
                },
                onFailure = { err ->
                    showError("Delete failed: ${err.message}")
                }
            )
        }
    }

    // =========================================================================
    // Settings & Live Sync
    // =========================================================================
    fun updateApiKey(key: String) {
        _uiState.update { it.copy(apiKey = key) }
        if (_uiState.value.rememberKey) {
            storage.saveApiKey(key.trim())
        }
    }

    fun toggleKeyVisibility() {
        _uiState.update { it.copy(showApiKey = !it.showApiKey) }
    }

    fun setRememberKey(remember: Boolean) {
        storage.saveRememberKey(remember)
        _uiState.update { it.copy(rememberKey = remember) }
        if (!remember) {
            storage.clearApiKey()
            emitToast("Saved key removed")
        } else {
            persistApiKeyIfAllowed()
        }
    }

    fun clearSavedKey() {
        storage.clearApiKey()
        _uiState.update {
            it.copy(
                apiKey = "",
                isConnected = false,
                syncedModelCount = 0,
                syncedVoiceCount = 0,
                connectionDetail = "API key cleared. Enter a new key and tap Fetch Live."
            )
        }
        emitToast("API key cleared")
    }

    fun updateBaseUrl(url: String) {
        storage.saveBaseUrl(url)
        _uiState.update { it.copy(baseUrl = url) }
    }

    fun selectModel(modelId: String) {
        storage.saveSelectedModel(modelId)
        _uiState.update { it.copy(selectedModelId = modelId) }
        if (_uiState.value.inputMode == InputMode.JSON) {
            inspectRawJsonNow()
        }
        emitToast("Model: $modelId")
    }

    fun selectLanguageCode(code: String) {
        storage.saveLanguageCode(code)
        _uiState.update { it.copy(languageCode = code) }
    }

    fun selectAudioEncoding(encoding: String) {
        storage.saveAudioEncoding(encoding)
        _uiState.update { it.copy(audioEncoding = encoding) }
    }

    fun updateTemperature(value: Float) {
        val rounded = (Math.round(value * 10f) / 10f).coerceIn(0f, 2f)
        storage.saveTemperature(rounded)
        _uiState.update { it.copy(temperature = rounded) }
    }

    fun setSendTemperature(send: Boolean) {
        storage.saveSendTemperature(send)
        _uiState.update { it.copy(sendTemperature = send) }
    }

    fun fetchAllLive() {
        dismissError()
        val key = _uiState.value.apiKey.trim()
        if (key.isEmpty()) {
            showError("Please enter your Gemini API key first.")
            return
        }
        persistApiKeyIfAllowed(key)
        _uiState.update { it.copy(isFetchingAll = true) }

        viewModelScope.launch {
            val modelsJob = async { fetchLiveModelsInternal(silent = true) }
            val voicesJob = async { fetchLiveVoicesInternal(silent = true) }
            modelsJob.await()
            voicesJob.await()
            val s = _uiState.value
            _uiState.update { it.copy(isFetchingAll = false) }
            if (s.syncedModelCount > 0 || s.syncedVoiceCount > 0) {
                emitToast("Live models & voices synced")
            }
        }
    }

    fun fetchLiveModels(silent: Boolean = false) {
        if (!silent) dismissError()
        val key = _uiState.value.apiKey.trim()
        if (key.isEmpty()) {
            showError("Enter your API key in Settings to fetch live models.")
            return
        }
        persistApiKeyIfAllowed(key)
        viewModelScope.launch {
            fetchLiveModelsInternal(silent)
        }
    }

    private suspend fun fetchLiveModelsInternal(silent: Boolean) {
        val key = _uiState.value.apiKey.trim()
        _uiState.update { it.copy(isFetchingModels = true) }
        val result = apiClient.fetchLiveModels(effectiveBaseUrl(), key)
        result.fold(
            onSuccess = { modelsList ->
                _uiState.update { state ->
                    val keepPrev = modelsList.any { it.id == state.selectedModelId }
                    val newSelected = if (keepPrev) state.selectedModelId else modelsList.first().id
                    val voicePart = if (state.syncedVoiceCount > 0) " · ${state.syncedVoiceCount} live voices" else ""
                    state.copy(
                        models = modelsList,
                        selectedModelId = newSelected,
                        syncedModelCount = modelsList.size,
                        isConnected = true,
                        isFetchingModels = false,
                        connectionDetail = "Connected · ${modelsList.size} TTS models$voicePart"
                    )
                }
                if (!silent) emitToast("Loaded ${modelsList.size} TTS models")
            },
            onFailure = { err ->
                _uiState.update { it.copy(isFetchingModels = false) }
                showError("Model fetch error: ${err.message}")
            }
        )
    }

    fun fetchLiveVoices(silent: Boolean = false) {
        if (!silent) dismissError()
        val key = _uiState.value.apiKey.trim()
        if (key.isEmpty()) {
            showError("Enter your API key in Settings first.")
            return
        }
        persistApiKeyIfAllowed(key)
        viewModelScope.launch {
            fetchLiveVoicesInternal(silent)
        }
    }

    private suspend fun fetchLiveVoicesInternal(silent: Boolean) {
        val key = _uiState.value.apiKey.trim()
        _uiState.update { it.copy(isFetchingVoices = true) }
        val result = apiClient.fetchLiveVoices(effectiveBaseUrl(), key)
        result.fold(
            onSuccess = { fetched ->
                if (fetched.isNotEmpty()) {
                    val mergedMap = linkedMapOf<String, VoiceItem>()
                    fetched.forEach { mergedMap[it.id] = it }
                    StudioDefaults.FALLBACK_VOICES.forEach { fallback ->
                        if (!mergedMap.containsKey(fallback.id)) mergedMap[fallback.id] = fallback
                    }
                    val sorted = mergedMap.values.sortedWith(
                        compareBy<VoiceItem> { if (it.type == VoiceType.CUSTOM) 0 else 1 }
                            .thenBy { it.name.lowercase() }
                    )
                    _uiState.update { state ->
                        val modelPart = if (state.syncedModelCount > 0) " · ${state.syncedModelCount} TTS models" else ""
                        state.copy(
                            availableVoices = sorted,
                            syncedVoiceCount = fetched.size,
                            isConnected = true,
                            isFetchingVoices = false,
                            connectionDetail = "Connected$modelPart · ${fetched.size} live voices"
                        )
                    }
                    if (!silent) emitToast("Synced ${fetched.size} live voices")
                } else {
                    _uiState.update { it.copy(isFetchingVoices = false) }
                    if (!silent) emitToast("No remote voices returned; showing built-in catalog")
                }
            },
            onFailure = { err ->
                _uiState.update { it.copy(isFetchingVoices = false) }
                if (!silent) showError("Voices fetch note: ${err.message}. Showing built-in catalog.")
            }
        )
    }

    override fun onCleared() {
        super.onCleared()
        progressJob?.cancel()
        jsonInspectJob?.cancel()
        runCatching {
            mainPlayer?.stop()
            mainPlayer?.release()
        }
        stopPreviewPlayer()
        _uiState.value.audioState.tempFile?.delete()
    }
}
