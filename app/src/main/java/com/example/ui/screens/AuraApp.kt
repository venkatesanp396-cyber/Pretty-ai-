package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.components.HistoryDrawerContent
import com.example.ui.components.SettingsSheet
import com.example.ui.viewmodel.AssistantTab
import com.example.ui.viewmodel.AssistantViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrettyAiApp(
    viewModel: AssistantViewModel
) {
    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val activeConversationId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val streamingReply by viewModel.streamingReply.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isGenerating.collectAsStateWithLifecycle()
    val isEditingPhoto by viewModel.isEditingPhoto.collectAsStateWithLifecycle()
    val attachedPhoto by viewModel.attachedPhoto.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val voiceState by viewModel.voiceState.collectAsStateWithLifecycle()
    val voiceUserTranscript by viewModel.voiceUserTranscript.collectAsStateWithLifecycle()
    val voiceAssistantReply by viewModel.voiceAssistantReply.collectAsStateWithLifecycle()
    val uiError by viewModel.uiError.collectAsStateWithLifecycle()

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val savedPhotoMessage = stringResource(R.string.photo_saved_snackbar)
    var showSettings by remember { mutableStateOf(false) }

    LaunchedEffect(uiError) {
        val message = uiError
        if (!message.isNullOrBlank()) {
            snackbarHostState.showSnackbar(message)
            viewModel.clearUiError()
        }
    }

    BackHandler(enabled = showSettings || drawerState.isOpen || activeTab == AssistantTab.VOICE) {
        when {
            showSettings -> showSettings = false
            drawerState.isOpen -> scope.launch { drawerState.close() }
            activeTab == AssistantTab.VOICE -> viewModel.selectTab(AssistantTab.CHAT)
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            HistoryDrawerContent(
                conversations = conversations,
                activeConversationId = activeConversationId,
                onSelectConversation = { id ->
                    viewModel.selectConversation(id)
                    scope.launch { drawerState.close() }
                },
                onNewChat = {
                    viewModel.startNewConversation()
                    scope.launch { drawerState.close() }
                },
                onDeleteConversation = viewModel::deleteConversation
            )
        }
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            val useNavigationRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.navigationBars,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    CenterAlignedTopAppBar(
                        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                            containerColor = Color.Transparent
                        ),
                        navigationIcon = {
                            IconButton(
                                onClick = { scope.launch { drawerState.open() } },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("open_history_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Menu,
                                    contentDescription = stringResource(R.string.open_history)
                                )
                            }
                        },
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_pretty_ai_logo),
                                    contentDescription = stringResource(R.string.pretty_ai_logo_desc),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleLarge
                                )
                                if (viewModel.isSampleMode) {
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.secondaryContainer
                                    ) {
                                        Text(
                                            text = stringResource(R.string.sample_badge),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        },
                        actions = {
                            IconButton(
                                onClick = { viewModel.startNewConversation() },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("top_new_chat_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = stringResource(R.string.new_chat)
                                )
                            }
                            IconButton(
                                onClick = { showSettings = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("open_settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Settings,
                                    contentDescription = stringResource(R.string.open_settings)
                                )
                            }
                        }
                    )
                },
                bottomBar = {
                    if (!useNavigationRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            NavigationBarItem(
                                selected = activeTab == AssistantTab.CHAT,
                                onClick = { viewModel.selectTab(AssistantTab.CHAT) },
                                icon = {
                                    Icon(
                                        imageVector = if (activeTab == AssistantTab.CHAT) {
                                            Icons.Filled.ChatBubble
                                        } else {
                                            Icons.Outlined.ChatBubbleOutline
                                        },
                                        contentDescription = null
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_chat)) },
                                modifier = Modifier.testTag("nav_tab_chat")
                            )
                            NavigationBarItem(
                                selected = activeTab == AssistantTab.VOICE,
                                onClick = { viewModel.selectTab(AssistantTab.VOICE) },
                                icon = {
                                    Icon(
                                        imageVector = if (activeTab == AssistantTab.VOICE) {
                                            Icons.Filled.GraphicEq
                                        } else {
                                            Icons.Outlined.GraphicEq
                                        },
                                        contentDescription = null
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_voice)) },
                                modifier = Modifier.testTag("nav_tab_voice")
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .consumeWindowInsets(innerPadding)
                ) {
                    if (useNavigationRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            Spacer(modifier = Modifier.weight(1f))
                            NavigationRailItem(
                                selected = activeTab == AssistantTab.CHAT,
                                onClick = { viewModel.selectTab(AssistantTab.CHAT) },
                                icon = {
                                    Icon(
                                        imageVector = if (activeTab == AssistantTab.CHAT) {
                                            Icons.Filled.ChatBubble
                                        } else {
                                            Icons.Outlined.ChatBubbleOutline
                                        },
                                        contentDescription = null
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_chat)) },
                                modifier = Modifier.testTag("rail_tab_chat")
                            )
                            NavigationRailItem(
                                selected = activeTab == AssistantTab.VOICE,
                                onClick = { viewModel.selectTab(AssistantTab.VOICE) },
                                icon = {
                                    Icon(
                                        imageVector = if (activeTab == AssistantTab.VOICE) {
                                            Icons.Filled.GraphicEq
                                        } else {
                                            Icons.Outlined.GraphicEq
                                        },
                                        contentDescription = null
                                    )
                                },
                                label = { Text(stringResource(R.string.nav_voice)) },
                                modifier = Modifier.testTag("rail_tab_voice")
                            )
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    ) {
                        Crossfade(
                            targetState = activeTab,
                            label = "assistant_tab_crossfade"
                        ) { tab ->
                            when (tab) {
                                AssistantTab.CHAT -> ChatScreen(
                                    messages = messages,
                                    streamingReply = streamingReply,
                                    isGenerating = isGenerating,
                                    isEditingPhoto = isEditingPhoto,
                                    isSampleMode = viewModel.isSampleMode,
                                    attachedPhoto = attachedPhoto,
                                    voiceState = voiceState,
                                    onSendMessage = { text -> viewModel.sendChatMessage(text) },
                                    onStopGeneration = viewModel::stopGeneration,
                                    onAttachPhotoUri = viewModel::attachPhotoFromUri,
                                    onClearAttachedPhoto = viewModel::clearAttachedPhoto,
                                    onSavePhoto = { path ->
                                        viewModel.savePhotoToGallery(path) { ok ->
                                            scope.launch {
                                                snackbarHostState.showSnackbar(
                                                    if (ok) savedPhotoMessage else "Unable to save photo."
                                                )
                                            }
                                        }
                                    },
                                    onEditPhotoAgain = viewModel::attachPhotoFromPath,
                                    onStartDictation = viewModel::startChatDictation,
                                    onOpenLiveVoice = { viewModel.selectTab(AssistantTab.VOICE) },
                                    onSpeakToggle = viewModel::speakMessage,
                                    onShowSnackbar = { msg ->
                                        scope.launch {
                                            snackbarHostState.showSnackbar(msg)
                                            viewModel.clearVoiceError()
                                        }
                                    }
                                )
                                AssistantTab.VOICE -> VoiceScreen(
                                    voiceState = voiceState,
                                    isGenerating = isGenerating,
                                    isSampleMode = viewModel.isSampleMode,
                                    autoSpeakEnabled = settings.autoSpeakInVoiceMode,
                                    userTranscript = voiceUserTranscript,
                                    assistantReply = voiceAssistantReply,
                                    onToggleVoice = viewModel::toggleVoiceListening,
                                    onSubmitQuickVoicePrompt = viewModel::submitVoicePrompt,
                                    onStopSpeaking = viewModel::stopSpeaking,
                                    onToggleAutoSpeak = viewModel::setAutoSpeakInVoiceMode,
                                    onSwitchToChat = { viewModel.selectTab(AssistantTab.CHAT) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSettings) {
        SettingsSheet(
            settings = settings,
            isSampleMode = viewModel.isSampleMode,
            activeVoiceName = voiceState.activeVoiceName,
            onDismiss = { showSettings = false },
            onThemeSelected = viewModel::setThemePreference,
            onAutoSpeakChanged = viewModel::setAutoSpeakInVoiceMode,
            onSpeechRateSelected = viewModel::setSpeechRate,
            onClearHistory = viewModel::clearAllConversations
        )
    }
}
