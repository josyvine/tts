package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.InputMode
import com.example.model.JsonInspectState
import com.example.model.SelectOption
import com.example.model.SpeechBlock
import com.example.model.StudioDefaults
import com.example.model.VoiceItem
import com.example.model.VoiceType
import com.example.ui.TtsStudioUiState
import com.example.ui.components.AudioStatusPill
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioDropdownField
import com.example.ui.components.StudioFieldColors
import com.example.ui.components.StudioWaveformPlayer
import com.example.ui.components.TypeBadge
import com.example.ui.theme.CodeEditorBg
import com.example.ui.theme.CodeEditorBorder
import com.example.ui.theme.CodeEditorPlaceholder
import com.example.ui.theme.CodeEditorText
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.StudioTheme

@Composable
fun StudioScreen(
    state: TtsStudioUiState,
    onSwitchInputMode: (InputMode) -> Unit,
    onLoadDemo: () -> Unit,
    onAddBlock: () -> Unit,
    onRemoveBlock: (String) -> Unit,
    onUpdateSpeaker: (String, String) -> Unit,
    onUpdateVoice: (String, String) -> Unit,
    onUpdateStyle: (String, String) -> Unit,
    onUpdateTextField: (String, TextFieldValue) -> Unit,
    onInsertTag: (String, String) -> Unit,
    onUpdateRawJson: (String) -> Unit,
    onSyncJsonFromBlocks: () -> Unit,
    onConvertJsonInPlace: () -> Unit,
    onLoadJsonIntoBlocks: () -> Unit,
    onFormatRawJson: () -> Unit,
    onGenerateSpeech: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSeekAudio: (Int) -> Unit,
    onDownloadAudio: () -> Unit,
    onCopyJson: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = StudioTheme.colors

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Main Editor Card
        StudioCard {
            SegmentedModeSwitcher(
                selectedMode = state.inputMode,
                onSelect = onSwitchInputMode
            )

            Spacer(modifier = Modifier.height(14.dp))

            AnimatedContent(
                targetState = state.inputMode,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "studio_mode_switch"
            ) { mode ->
                when (mode) {
                    InputMode.TRANSCRIPT -> TranscriptEditorSection(
                        blocks = state.speechBlocks,
                        availableVoices = state.availableVoices,
                        onLoadDemo = onLoadDemo,
                        onAddBlock = onAddBlock,
                        onRemoveBlock = onRemoveBlock,
                        onUpdateSpeaker = onUpdateSpeaker,
                        onUpdateVoice = onUpdateVoice,
                        onUpdateStyle = onUpdateStyle,
                        onUpdateTextField = onUpdateTextField,
                        onInsertTag = onInsertTag
                    )
                    InputMode.JSON -> SmartJsonEditorSection(
                        rawJson = state.rawJsonText,
                        inspectState = state.jsonInspectState,
                        onUpdateRawJson = onUpdateRawJson,
                        onSyncFromBlocks = onSyncJsonFromBlocks,
                        onConvertInPlace = onConvertJsonInPlace,
                        onLoadIntoBlocks = onLoadJsonIntoBlocks,
                        onFormatJson = onFormatRawJson
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Button(
                onClick = onGenerateSpeech,
                enabled = !state.isGenerating,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("generate_speech_button")
            ) {
                if (state.isGenerating) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Synthesizing Audio…", style = MaterialTheme.typography.labelLarge)
                } else {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Generate Speech Audio", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // Generated Audio Output Card (Blue-to-Teal subtle gradient)
        Surface(
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, ext.infoBorder),
            shadowElevation = 1.dp,
            color = Color.Transparent,
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    brush = Brush.linearGradient(listOf(ext.outputStart, ext.outputEnd)),
                    shape = RoundedCornerShape(14.dp)
                )
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Generated Audio",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    AudioStatusPill(
                        label = state.audioState.mimeLabel,
                        kind = state.audioState.statusKind
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                StudioWaveformPlayer(
                    audioState = state.audioState,
                    onTogglePlay = onTogglePlayPause,
                    onSeek = onSeekAudio
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onDownloadAudio,
                        enabled = state.audioState.hasAudio,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("download_wav_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Download WAV",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = onCopyJson,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, ext.border),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("copy_json_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Copy JSON",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SegmentedModeSwitcher(
    selectedMode: InputMode,
    onSelect: (InputMode) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        SegmentTabButton(
            text = "Transcript Blocks",
            selected = selectedMode == InputMode.TRANSCRIPT,
            onClick = { onSelect(InputMode.TRANSCRIPT) },
            testTag = "mode_transcript_tab",
            modifier = Modifier.weight(1f)
        )
        SegmentTabButton(
            text = "Raw JSON Payload",
            selected = selectedMode == InputMode.JSON,
            onClick = { onSelect(InputMode.JSON) },
            testTag = "mode_json_tab",
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun SegmentTabButton(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
        shape = RoundedCornerShape(8.dp),
        shadowElevation = if (selected) 1.dp else 0.dp,
        onClick = onClick,
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(testTag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 10.dp)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium.copy(fontSize = 13.sp),
                color = if (selected) MaterialTheme.colorScheme.onSurface else StudioTheme.colors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TranscriptEditorSection(
    blocks: List<SpeechBlock>,
    availableVoices: List<VoiceItem>,
    onLoadDemo: () -> Unit,
    onAddBlock: () -> Unit,
    onRemoveBlock: (String) -> Unit,
    onUpdateSpeaker: (String, String) -> Unit,
    onUpdateVoice: (String, String) -> Unit,
    onUpdateStyle: (String, String) -> Unit,
    onUpdateTextField: (String, TextFieldValue) -> Unit,
    onInsertTag: (String, String) -> Unit
) {
    val ext = StudioTheme.colors

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Dialogue & Direction",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = onLoadDemo,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, ext.border),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("demo_dialogue_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Group,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Demo 2-Spk", style = MaterialTheme.typography.labelMedium)
                }

                Button(
                    onClick = onAddBlock,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.primarySoft,
                        contentColor = MaterialTheme.colorScheme.primary
                    ),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("add_speaker_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("Speaker", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        blocks.forEachIndexed { idx, block ->
            SpeechBlockCard(
                index = idx,
                totalCount = blocks.size,
                block = block,
                availableVoices = availableVoices,
                onRemove = { onRemoveBlock(block.id) },
                onUpdateSpeaker = { onUpdateSpeaker(block.id, it) },
                onUpdateVoice = { onUpdateVoice(block.id, it) },
                onUpdateStyle = { onUpdateStyle(block.id, it) },
                onUpdateTextField = { onUpdateTextField(block.id, it) },
                onInsertTag = { onInsertTag(block.id, it) }
            )
        }

        val helperText = buildAnnotatedString {
            append("Put tone/emotion in the style box. Tap chips to insert momentary tags like ")
            withStyle(SpanStyle(fontFamily = JetBrainsMono, color = MaterialTheme.colorScheme.primary)) {
                append("<gasp>")
            }
            append(", ")
            withStyle(SpanStyle(fontFamily = JetBrainsMono, color = MaterialTheme.colorScheme.primary)) {
                append("<laugh>")
            }
            append(", or ")
            withStyle(SpanStyle(fontFamily = JetBrainsMono, color = MaterialTheme.colorScheme.primary)) {
                append("<short pause>")
            }
            append(".")
        }
        Text(
            text = helperText,
            style = MaterialTheme.typography.bodySmall,
            color = ext.muted
        )
    }
}

@Composable
private fun SpeechBlockCard(
    index: Int,
    totalCount: Int,
    block: SpeechBlock,
    availableVoices: List<VoiceItem>,
    onRemove: () -> Unit,
    onUpdateSpeaker: (String) -> Unit,
    onUpdateVoice: (String) -> Unit,
    onUpdateStyle: (String) -> Unit,
    onUpdateTextField: (TextFieldValue) -> Unit,
    onInsertTag: (String) -> Unit
) {
    val ext = StudioTheme.colors
    val voiceOptions = remember(availableVoices, block.voice) {
        buildList {
            val hasVoice = availableVoices.any { it.id == block.voice }
            if (!hasVoice && block.voice.isNotBlank()) {
                add(SelectOption(block.voice, "${block.voice} (Selected)"))
            }
            availableVoices.forEach { v ->
                val tag = if (v.type == VoiceType.CUSTOM) "Custom" else "Studio"
                add(SelectOption(v.id, "${v.name} ($tag)"))
            }
        }
    }

    Surface(
        color = ext.blockBg,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, ext.border),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = block.speaker,
                    onValueChange = onUpdateSpeaker,
                    placeholder = { Text("Speaker Name", style = MaterialTheme.typography.bodyMedium) },
                    singleLine = true,
                    shape = RoundedCornerShape(10.dp),
                    textStyle = MaterialTheme.typography.bodyMedium,
                    colors = StudioFieldColors(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("speaker_name_input_$index")
                )

                if (totalCount > 1) {
                    Surface(
                        color = ext.dangerSoft,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, ext.dangerBorder),
                        onClick = onRemove,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .testTag("remove_speaker_button_$index")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Remove speaker block",
                                tint = ext.danger,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "Turn ${index + 1}",
                            style = MaterialTheme.typography.labelMedium.copy(fontSize = 11.sp),
                            color = ext.muted
                        )
                    }
                }
            }

            StudioDropdownField(
                selectedValue = block.voice,
                options = voiceOptions,
                onSelected = onUpdateVoice,
                testTag = "speaker_voice_dropdown_$index"
            )

            OutlinedTextField(
                value = block.style,
                onValueChange = onUpdateStyle,
                placeholder = {
                    Text(
                        "Delivery style (e.g., whispering urgently, cheerful)",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp)
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(10.dp),
                textStyle = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = ext.border,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("speaker_style_input_$index")
            )

            // Horizontal scrollable expression tag chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StudioDefaults.EXPRESSION_TAGS.forEach { tag ->
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(ext.chipBg)
                            .border(1.dp, ext.chipBorder, CircleShape)
                            .clickable { onInsertTag(tag) }
                            .padding(horizontal = 11.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = tag,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMono,
                                fontSize = 11.sp
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1
                        )
                    }
                }
            }

            OutlinedTextField(
                value = block.textField,
                onValueChange = onUpdateTextField,
                placeholder = {
                    Text("Type verbatim transcript to speak…", style = MaterialTheme.typography.bodyMedium)
                },
                minLines = 4,
                maxLines = 10,
                shape = RoundedCornerShape(10.dp),
                textStyle = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                colors = StudioFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 110.dp)
                    .testTag("transcript_input_$index")
            )
        }
    }
}

@Composable
private fun SmartJsonEditorSection(
    rawJson: String,
    inspectState: JsonInspectState,
    onUpdateRawJson: (String) -> Unit,
    onSyncFromBlocks: () -> Unit,
    onConvertInPlace: () -> Unit,
    onLoadIntoBlocks: () -> Unit,
    onFormatJson: () -> Unit
) {
    val ext = StudioTheme.colors

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Smart JSON Input",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            TypeBadge(text = "Auto-Convert", isAccent = true)
        }

        // Responsive 4-button toolbar (2x2 on narrow phones, 4x1 on wide)
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isWide = maxWidth >= 460.dp
            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    JsonToolbarButton("From Blocks", isPrimarySoft = true, onClick = onSyncFromBlocks, modifier = Modifier.weight(1f))
                    JsonToolbarButton("Convert TTS", isPrimarySoft = false, onClick = onConvertInPlace, modifier = Modifier.weight(1f))
                    JsonToolbarButton("To Blocks", isPrimarySoft = false, onClick = onLoadIntoBlocks, modifier = Modifier.weight(1f))
                    JsonToolbarButton("Format", isPrimarySoft = false, onClick = onFormatJson, modifier = Modifier.weight(1f))
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        JsonToolbarButton("From Blocks", isPrimarySoft = true, onClick = onSyncFromBlocks, modifier = Modifier.weight(1f))
                        JsonToolbarButton("Convert TTS", isPrimarySoft = false, onClick = onConvertInPlace, modifier = Modifier.weight(1f))
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        JsonToolbarButton("To Blocks", isPrimarySoft = false, onClick = onLoadIntoBlocks, modifier = Modifier.weight(1f))
                        JsonToolbarButton("Format", isPrimarySoft = false, onClick = onFormatJson, modifier = Modifier.weight(1f))
                    }
                }
            }
        }

        // Smart JSON Detection Strip
        when (inspectState) {
            JsonInspectState.Empty -> Unit
            is JsonInspectState.Valid -> {
                val bg = if (inspectState.isNative) ext.successBg else ext.infoBg
                val border = if (inspectState.isNative) ext.successDot.copy(alpha = 0.4f) else ext.infoBorder
                val fg = if (inspectState.isNative) ext.successText else ext.infoText
                Surface(
                    color = bg,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, border),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = if (inspectState.isNative) Icons.Rounded.Code else Icons.Rounded.AutoFixHigh,
                            contentDescription = null,
                            tint = fg,
                            modifier = Modifier
                                .padding(top = 1.dp)
                                .size(16.dp)
                        )
                        Text(
                            text = inspectState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = fg
                        )
                    }
                }
            }
            is JsonInspectState.Error -> {
                Surface(
                    color = ext.dangerSoft,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, ext.dangerBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = inspectState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.danger,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp)
                    )
                }
            }
        }

        // Dark monospace code editor
        OutlinedTextField(
            value = rawJson,
            onValueChange = onUpdateRawJson,
            placeholder = {
                Text(
                    "Paste ANY JSON here — video/editing JSON, commentary JSON, OpenAI/ElevenLabs JSON, caption arrays, or Gemini v1beta JSON…",
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                    color = CodeEditorPlaceholder
                )
            },
            minLines = 12,
            maxLines = 24,
            shape = RoundedCornerShape(10.dp),
            textStyle = MaterialTheme.typography.bodySmall.copy(
                fontFamily = JetBrainsMono,
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = CodeEditorText
            ),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = CodeEditorBorder,
                focusedContainerColor = CodeEditorBg,
                unfocusedContainerColor = CodeEditorBg,
                focusedTextColor = CodeEditorText,
                unfocusedTextColor = CodeEditorText,
                cursorColor = Color(0xFF60A5FA)
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 250.dp)
                .testTag("raw_json_input")
        )

        val helper = buildAnnotatedString {
            append("Accepts ")
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onSurface)) {
                append("any JSON schema")
            }
            append(" (including ")
            listOf("commentary", "fullScript", "segments", "captions", "dialogue").forEachIndexed { idx, key ->
                withStyle(SpanStyle(fontFamily = JetBrainsMono, color = MaterialTheme.colorScheme.primary)) {
                    append(key)
                }
                if (idx < 4) append(", ")
            }
            append(", or native Gemini JSON). Automatically strips unrelated fields before sending.")
        }
        Text(
            text = helper,
            style = MaterialTheme.typography.bodySmall,
            color = ext.muted
        )
    }
}

@Composable
private fun JsonToolbarButton(
    text: String,
    isPrimarySoft: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = StudioTheme.colors
    if (isPrimarySoft) {
        Button(
            onClick = onClick,
            shape = RoundedCornerShape(8.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = ext.primarySoft,
                contentColor = MaterialTheme.colorScheme.primary
            ),
            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
            modifier = modifier.heightIn(min = 48.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Sync,
                contentDescription = null,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(text, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    } else {
        OutlinedButton(
            onClick = onClick,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(1.dp, ext.border),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface
            ),
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
            modifier = modifier.heightIn(min = 48.dp)
        ) {
            Text(text, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
