package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.SelectOption
import com.example.model.StudioDefaults
import com.example.ui.TtsStudioUiState
import com.example.ui.components.StudioCard
import com.example.ui.components.StudioDropdownField
import com.example.ui.components.StudioFieldColors
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.StudioTheme

@Composable
fun SettingsScreen(
    state: TtsStudioUiState,
    onUpdateApiKey: (String) -> Unit,
    onToggleKeyVisibility: () -> Unit,
    onFetchAllLive: () -> Unit,
    onUpdateBaseUrl: (String) -> Unit,
    onRememberKeyChange: (Boolean) -> Unit,
    onClearSavedKey: () -> Unit,
    onSelectModel: (String) -> Unit,
    onFetchLiveModels: () -> Unit,
    onSelectLanguage: (String) -> Unit,
    onSelectEncoding: (String) -> Unit,
    onUpdateTemperature: (Float) -> Unit,
    onSendTempChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = StudioTheme.colors
    val modelOptions = remember(state.models) {
        state.models.map { SelectOption(it.id, it.displayLabel) }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Card 1: API Connection
        StudioCard {
            Text(
                text = "API Connection",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Gemini API Key",
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = state.apiKey,
                    onValueChange = onUpdateApiKey,
                    placeholder = {
                        Text("Paste Gemini API Key (AIza…)", style = MaterialTheme.typography.bodyMedium)
                    },
                    singleLine = true,
                    visualTransformation = if (state.showApiKey) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(
                            onClick = onToggleKeyVisibility,
                            modifier = Modifier.testTag("toggle_api_key_visibility")
                        ) {
                            Icon(
                                imageVector = if (state.showApiKey) {
                                    Icons.Rounded.VisibilityOff
                                } else {
                                    Icons.Rounded.Visibility
                                },
                                contentDescription = if (state.showApiKey) "Hide API key" else "Show API key",
                                tint = ext.muted,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = StudioFieldColors(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("api_key_input")
                )

                Button(
                    onClick = onFetchAllLive,
                    enabled = !state.isFetchingAll,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    modifier = Modifier
                        .heightIn(min = 52.dp)
                        .testTag("fetch_live_button")
                ) {
                    if (state.isFetchingAll) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Loading…", style = MaterialTheme.typography.labelMedium)
                    } else {
                        Text("Fetch Live", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Connection detail box
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (state.isConnected) ext.successBg else MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 10.dp, vertical = 9.dp)
            ) {
                Text(
                    text = state.connectionDetail,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (state.isConnected) ext.successText else ext.muted
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "API Endpoint Base URL",
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))

            OutlinedTextField(
                value = state.baseUrl,
                onValueChange = onUpdateBaseUrl,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                shape = RoundedCornerShape(10.dp),
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono, fontSize = 12.sp),
                colors = StudioFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("api_base_url_input")
            )
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = buildAnnotatedString {
                    append("Gemini Dedicated TTS requires ")
                    withStyle(SpanStyle(fontFamily = JetBrainsMono, color = MaterialTheme.colorScheme.primary)) {
                        append("v1beta")
                    }
                    append(".")
                },
                style = MaterialTheme.typography.bodySmall,
                color = ext.muted
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onRememberKeyChange(!state.rememberKey) }
                    .padding(vertical = 2.dp)
            ) {
                Checkbox(
                    checked = state.rememberKey,
                    onCheckedChange = onRememberKeyChange,
                    modifier = Modifier.testTag("remember_key_checkbox")
                )
                Text(
                    text = "Save API key locally on this device",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            OutlinedButton(
                onClick = onClearSavedKey,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, ext.dangerBorder),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = ext.dangerSoft,
                    contentColor = ext.danger
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("clear_api_key_button")
            ) {
                Text("Clear Saved API Key", style = MaterialTheme.typography.labelLarge)
            }
        }

        // Card 2: Model Selection
        StudioCard {
            Text(
                text = "Model Selection",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Active TTS Model",
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StudioDropdownField(
                    selectedValue = state.selectedModelId,
                    options = modelOptions,
                    onSelected = onSelectModel,
                    testTag = "model_select_dropdown",
                    modifier = Modifier.weight(1f)
                )

                Button(
                    onClick = onFetchLiveModels,
                    enabled = !state.isFetchingModels,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.primarySoft,
                        contentColor = MaterialTheme.colorScheme.primary
                    ),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                    modifier = Modifier
                        .heightIn(min = 52.dp)
                        .testTag("refresh_models_button")
                ) {
                    if (state.isFetchingModels) {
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
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Models", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        // Card 3: Speech & Audio Configuration
        StudioCard {
            Text(
                text = "Speech & Audio Configuration",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(12.dp))

            Text(
                text = "Language Code (BCP-47 Optional)",
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            StudioDropdownField(
                selectedValue = state.languageCode,
                options = StudioDefaults.LANGUAGE_OPTIONS,
                onSelected = onSelectLanguage,
                testTag = "language_code_dropdown"
            )

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "Output Audio Encoding",
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            StudioDropdownField(
                selectedValue = state.audioEncoding,
                options = StudioDefaults.AUDIO_ENCODING_OPTIONS,
                onSelected = onSelectEncoding,
                testTag = "audio_encoding_dropdown"
            )
            Spacer(modifier = Modifier.height(5.dp))
            Text(
                text = "Unary Gemini 3.8 requests return WAV. MULAW/ALAW are decoded to playable WAV in the native player.",
                style = MaterialTheme.typography.bodySmall,
                color = ext.muted
            )

            Spacer(modifier = Modifier.height(14.dp))

            val formattedTemp = "%.1f".format(state.temperature)
            Text(
                text = "Temperature ($formattedTemp)",
                style = MaterialTheme.typography.labelLarge.copy(fontSize = 13.sp),
                color = MaterialTheme.colorScheme.onSurface
            )
            Slider(
                value = state.temperature,
                onValueChange = onUpdateTemperature,
                valueRange = 0f..2f,
                steps = 19,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("temperature_slider")
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onSendTempChange(!state.sendTemperature) }
            ) {
                Checkbox(
                    checked = state.sendTemperature,
                    onCheckedChange = onSendTempChange,
                    modifier = Modifier.testTag("send_temp_checkbox")
                )
                Text(
                    text = "Send temperature in payload (legacy 2.5 / 3.1 models)",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = "Gemini 3.8 TTS ignores custom sampling temperature, so it is omitted by default.",
                style = MaterialTheme.typography.bodySmall,
                color = ext.muted
            )
        }
    }
}
