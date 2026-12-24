package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.SelectOption
import com.example.model.VoiceItem
import com.example.model.VoiceType
import com.example.model.VoiceTypeFilter
import com.example.ui.TtsStudioUiState
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioDropdownField
import com.example.ui.components.StudioFieldColors
import com.example.ui.components.TypeBadge
import com.example.ui.theme.StudioTheme

@Composable
fun VoicesScreen(
    state: TtsStudioUiState,
    onRefreshVoices: () -> Unit,
    onSelectTargetSpeaker: (Int) -> Unit,
    onSearchChange: (String) -> Unit,
    onTypeFilterChange: (VoiceTypeFilter) -> Unit,
    onCopyVoiceId: (VoiceItem) -> Unit,
    onPreviewVoice: (VoiceItem) -> Unit,
    onRequestDeleteVoice: (VoiceItem) -> Unit,
    onConfirmDeleteVoice: () -> Unit,
    onDismissDeleteDialog: () -> Unit,
    onAssignVoice: (VoiceItem) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = StudioTheme.colors
    val filtered = remember(state.availableVoices, state.voiceSearchQuery, state.voiceTypeFilter) {
        state.filteredVoices
    }
    val activeVoiceIds = remember(state.speechBlocks) {
        state.speechBlocks.map { it.voice }.toSet()
    }
    val targetOptions = remember(state.speechBlocks) {
        state.speechBlocks.mapIndexed { idx, block ->
            val label = block.speaker.ifBlank { "Block ${idx + 1}" }
            SelectOption(idx.toString(), "$label (Turn ${idx + 1})")
        }
    }
    val filterOptions = remember {
        VoiceTypeFilter.entries.map { SelectOption(it.name, it.label) }
    }

    StudioCard(modifier = modifier) {
        // Card Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Voice Library (${filtered.size})",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Button(
                onClick = onRefreshVoices,
                enabled = !state.isFetchingVoices,
                shape = RoundedCornerShape(8.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = ext.primarySoft,
                    contentColor = MaterialTheme.colorScheme.primary
                ),
                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("refresh_voices_button")
            ) {
                if (state.isFetchingVoices) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(modifier = Modifier.width(5.dp))
                Text("Refresh", style = MaterialTheme.typography.labelMedium)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Assign To Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Assign to:",
                style = MaterialTheme.typography.labelMedium,
                color = ext.muted
            )
            StudioDropdownField(
                selectedValue = state.targetSpeakerIndex.toString(),
                options = targetOptions,
                onSelected = { idxStr -> idxStr.toIntOrNull()?.let(onSelectTargetSpeaker) },
                containerColor = MaterialTheme.colorScheme.surface,
                testTag = "target_speaker_dropdown",
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Search & Filter
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isWide = maxWidth >= 480.dp
            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = state.voiceSearchQuery,
                        onValueChange = onSearchChange,
                        placeholder = { Text("Search voice, accent, style…", style = MaterialTheme.typography.bodyMedium) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = ext.muted,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = StudioFieldColors(),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("voice_search_input")
                    )
                    StudioDropdownField(
                        selectedValue = state.voiceTypeFilter.name,
                        options = filterOptions,
                        onSelected = { name ->
                            VoiceTypeFilter.entries.firstOrNull { it.name == name }?.let(onTypeFilterChange)
                        },
                        testTag = "voice_type_filter",
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = state.voiceSearchQuery,
                        onValueChange = onSearchChange,
                        placeholder = { Text("Search voice, accent, style…", style = MaterialTheme.typography.bodyMedium) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = ext.muted,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = StudioFieldColors(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("voice_search_input")
                    )
                    StudioDropdownField(
                        selectedValue = state.voiceTypeFilter.name,
                        options = filterOptions,
                        onSelected = { name ->
                            VoiceTypeFilter.entries.firstOrNull { it.name == name }?.let(onTypeFilterChange)
                        },
                        testTag = "voice_type_filter",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (filtered.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.RecordVoiceOver,
                    contentDescription = null,
                    tint = ext.muted.copy(alpha = 0.6f),
                    modifier = Modifier.size(36.dp)
                )
                Text(
                    text = "No voices match your filter.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = ext.muted
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                filtered.forEach { voice ->
                    VoiceLibraryCard(
                        voice = voice,
                        isSelected = voice.id in activeVoiceIds,
                        isPreviewing = state.previewingVoiceId == voice.id,
                        onCopyId = { onCopyVoiceId(voice) },
                        onPreview = { onPreviewVoice(voice) },
                        onDelete = { onRequestDeleteVoice(voice) },
                        onUse = { onAssignVoice(voice) }
                    )
                }
            }
        }
    }

    // Delete confirmation dialog for custom voices
    state.voicePendingDelete?.let { pending ->
        AlertDialog(
            onDismissRequest = onDismissDeleteDialog,
            title = { Text("Delete Custom Voice?", style = MaterialTheme.typography.titleMedium) },
            text = {
                Text(
                    "Delete custom voice \"${pending.name}\" (${pending.id}) from your project?",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = onConfirmDeleteVoice,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.danger,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissDeleteDialog) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun VoiceLibraryCard(
    voice: VoiceItem,
    isSelected: Boolean,
    isPreviewing: Boolean,
    onCopyId: () -> Unit,
    onPreview: () -> Unit,
    onDelete: () -> Unit,
    onUse: () -> Unit
) {
    val ext = StudioTheme.colors
    val isCustom = voice.type == VoiceType.CUSTOM
    val canDelete = isCustom && voice.id.startsWith("voice_")

    Surface(
        color = if (isSelected) ext.primarySoft else MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else ext.border
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("voice_card_${voice.id}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = voice.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    TypeBadge(
                        text = voice.type.badge,
                        isAccent = isCustom
                    )
                }
                Text(
                    text = voice.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.muted,
                    lineHeight = 17.sp
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onCopyId,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(1.dp, ext.border),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 40.dp)
                ) {
                    Text("ID", style = MaterialTheme.typography.labelMedium)
                }

                Spacer(modifier = Modifier.width(6.dp))

                OutlinedButton(
                    onClick = onPreview,
                    shape = RoundedCornerShape(8.dp),
                    border = BorderStroke(
                        1.dp,
                        if (isPreviewing) MaterialTheme.colorScheme.primary else ext.border
                    ),
                    colors = ButtonDefaults.outlinedButtonColors(
                        containerColor = if (isPreviewing) ext.primarySoft else MaterialTheme.colorScheme.surface,
                        contentColor = if (isPreviewing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 40.dp)
                        .testTag("preview_voice_${voice.id}")
                ) {
                    Icon(
                        imageVector = if (isPreviewing) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        contentDescription = if (isPreviewing) "Stop preview" else "Preview ${voice.name}",
                        modifier = Modifier.size(16.dp)
                    )
                }

                if (canDelete) {
                    Spacer(modifier = Modifier.width(6.dp))
                    OutlinedButton(
                        onClick = onDelete,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, ext.dangerBorder),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = ext.dangerSoft,
                            contentColor = ext.danger
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 40.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete custom voice ${voice.name}",
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                Button(
                    onClick = onUse,
                    shape = RoundedCornerShape(8.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 40.dp)
                        .testTag("use_voice_${voice.id}")
                ) {
                    Text("Use", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}
