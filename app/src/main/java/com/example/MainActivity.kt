package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.StudioTab
import com.example.ui.StudioEffect
import com.example.ui.TtsStudioViewModel
import com.example.ui.components.ErrorBanner
import com.example.ui.components.StudioTopBar
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.screens.VoicesScreen
import com.example.ui.theme.StudioTheme
import com.example.ui.theme.TtsStudioTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TtsStudioTheme {
                TtsStudioApp()
            }
        }
    }
}

@Composable
fun TtsStudioApp(
    viewModel: TtsStudioViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val saveDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("audio/wav")
    ) { uri ->
        if (uri != null) {
            viewModel.writeGeneratedAudioToUri(uri)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is StudioEffect.Toast -> {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(
                        message = effect.message,
                        duration = SnackbarDuration.Short
                    )
                }
                is StudioEffect.LaunchSaveDocument -> {
                    saveDocumentLauncher.launch(effect.suggestedName)
                }
            }
        }
    }

    fun copyToClipboard(text: String, toastMessage: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("TTS Studio", text))
        scope.launch {
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = toastMessage,
                duration = SnackbarDuration.Short
            )
        }
    }

    // Back button returns from secondary tabs (Voices / Settings) to Studio
    BackHandler(enabled = state.activeTab != StudioTab.STUDIO) {
        viewModel.switchTab(StudioTab.STUDIO)
    }

    val scrollState = rememberScrollState()
    LaunchedEffect(state.activeTab) {
        scrollState.scrollTo(0)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val isExpanded = maxWidth >= 840.dp
        val ext = StudioTheme.colors

        val mainBody: @Composable (Modifier) -> Unit = { bodyModifier ->
            Column(modifier = bodyModifier.fillMaxSize()) {
                StudioTopBar(
                    title = state.activeTab.title,
                    isConnected = state.isConnected,
                    showBrandMark = true,
                    onStatusClick = { viewModel.switchTab(StudioTab.SETTINGS) }
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(scrollState),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 760.dp)
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        ErrorBanner(
                            message = state.errorMessage,
                            onDismiss = viewModel::dismissError
                        )

                        AnimatedContent(
                            targetState = state.activeTab,
                            transitionSpec = { fadeIn() togetherWith fadeOut() },
                            label = "tab_content"
                        ) { tab ->
                            when (tab) {
                                StudioTab.STUDIO -> StudioScreen(
                                    state = state,
                                    onSwitchInputMode = viewModel::switchInputMode,
                                    onLoadDemo = viewModel::loadSampleDialogue,
                                    onAddBlock = viewModel::addSpeechBlock,
                                    onRemoveBlock = viewModel::removeSpeechBlock,
                                    onUpdateSpeaker = viewModel::updateBlockSpeaker,
                                    onUpdateVoice = viewModel::updateBlockVoice,
                                    onUpdateStyle = viewModel::updateBlockStyle,
                                    onUpdateTextField = viewModel::updateBlockTextField,
                                    onInsertTag = viewModel::insertTagAtCursor,
                                    onUpdateRawJson = viewModel::updateRawJson,
                                    onSyncJsonFromBlocks = { viewModel.syncJsonFromBlocks(silent = false) },
                                    onConvertJsonInPlace = viewModel::convertJsonInPlace,
                                    onLoadJsonIntoBlocks = viewModel::loadJsonIntoBlocks,
                                    onFormatRawJson = viewModel::formatRawJson,
                                    onGenerateSpeech = viewModel::generateSpeech,
                                    onTogglePlayPause = viewModel::togglePlayPause,
                                    onSeekAudio = viewModel::seekAudio,
                                    onDownloadAudio = viewModel::downloadGeneratedAudio,
                                    onCopyJson = {
                                        val (text, label) = viewModel.getCopyableJson()
                                        copyToClipboard(text, label)
                                    }
                                )
                                StudioTab.VOICES -> VoicesScreen(
                                    state = state,
                                    onRefreshVoices = { viewModel.fetchLiveVoices(silent = false) },
                                    onSelectTargetSpeaker = viewModel::setTargetSpeakerIndex,
                                    onSearchChange = viewModel::updateVoiceSearch,
                                    onTypeFilterChange = viewModel::updateVoiceTypeFilter,
                                    onCopyVoiceId = { voice ->
                                        copyToClipboard(voice.id, "Copied: ${voice.id}")
                                    },
                                    onPreviewVoice = viewModel::previewVoice,
                                    onRequestDeleteVoice = viewModel::requestDeleteVoice,
                                    onConfirmDeleteVoice = viewModel::confirmDeleteVoice,
                                    onDismissDeleteDialog = viewModel::dismissDeleteDialog,
                                    onAssignVoice = viewModel::assignVoice
                                )
                                StudioTab.SETTINGS -> SettingsScreen(
                                    state = state,
                                    onUpdateApiKey = viewModel::updateApiKey,
                                    onToggleKeyVisibility = viewModel::toggleKeyVisibility,
                                    onFetchAllLive = viewModel::fetchAllLive,
                                    onUpdateBaseUrl = viewModel::updateBaseUrl,
                                    onRememberKeyChange = viewModel::setRememberKey,
                                    onClearSavedKey = viewModel::clearSavedKey,
                                    onSelectModel = viewModel::selectModel,
                                    onFetchLiveModels = { viewModel.fetchLiveModels(silent = false) },
                                    onSelectLanguage = viewModel::selectLanguageCode,
                                    onSelectEncoding = viewModel::selectAudioEncoding,
                                    onUpdateTemperature = viewModel::updateTemperature,
                                    onSendTempChange = viewModel::setSendTemperature
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(24.dp))
                    }
                }
            }
        }

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                SnackbarHost(hostState = snackbarHostState) { data ->
                    Snackbar(
                        containerColor = Color(0xFF0F172A),
                        contentColor = Color.White,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Box(
                            modifier = Modifier.fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = data.visuals.message,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            },
            bottomBar = {
                if (!isExpanded) {
                    Column {
                        HorizontalDivider(thickness = 1.dp, color = ext.border)
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                            tonalElevation = 0.dp,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            StudioTab.entries.forEach { tab ->
                                val selected = state.activeTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.switchTab(tab) },
                                    icon = {
                                        Icon(
                                            imageVector = tabIcon(tab, selected),
                                            contentDescription = tab.title
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.title,
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = ext.primarySoft,
                                        unselectedIconColor = ext.muted,
                                        unselectedTextColor = ext.muted
                                    ),
                                    modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            if (isExpanded) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.height(16.dp))
                        StudioTab.entries.forEach { tab ->
                            val selected = state.activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.switchTab(tab) },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.title
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.title,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = ext.primarySoft,
                                    unselectedIconColor = ext.muted,
                                    unselectedTextColor = ext.muted
                                ),
                                modifier = Modifier.testTag("rail_${tab.name.lowercase()}")
                            )
                        }
                    }
                    VerticalDivider(thickness = 1.dp, color = ext.border)
                    mainBody(Modifier.weight(1f))
                }
            } else {
                mainBody(Modifier.padding(innerPadding))
            }
        }
    }
}

private fun tabIcon(tab: StudioTab, selected: Boolean) = when (tab) {
    StudioTab.STUDIO -> if (selected) Icons.Rounded.Mic else Icons.Outlined.Mic
    StudioTab.VOICES -> if (selected) Icons.Rounded.Group else Icons.Outlined.Group
    StudioTab.SETTINGS -> if (selected) Icons.Rounded.Settings else Icons.Outlined.Settings
}
