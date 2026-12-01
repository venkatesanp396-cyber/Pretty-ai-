package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeFloatingActionButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.ui.components.AuraOrbVisualizer
import com.example.ui.components.FirebaseNoticeBanner
import com.example.ui.components.OrbMode
import com.example.voice.VoiceEngineState

private val QuickVoicePrompts = listOf(
    "Who created you?",
    "Why the name Pretty AI?",
    "Plan my evening"
)

@Composable
fun VoiceScreen(
    voiceState: VoiceEngineState,
    isGenerating: Boolean,
    isSampleMode: Boolean,
    autoSpeakEnabled: Boolean,
    userTranscript: String,
    assistantReply: String,
    onToggleVoice: () -> Unit,
    onSubmitQuickVoicePrompt: (String) -> Unit,
    onStopSpeaking: () -> Unit,
    onToggleAutoSpeak: (Boolean) -> Unit,
    onSwitchToChat: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
        if (granted) {
            onToggleVoice()
        }
    }

    val orbMode = when {
        voiceState.isListening -> OrbMode.LISTENING
        isGenerating -> OrbMode.THINKING
        voiceState.isSpeaking -> OrbMode.SPEAKING
        else -> OrbMode.IDLE
    }

    val statusText = when {
        !hasMicPermission -> stringResource(R.string.voice_permission_needed)
        voiceState.isListening -> stringResource(R.string.voice_status_listening)
        isGenerating -> stringResource(R.string.voice_status_thinking)
        voiceState.isSpeaking -> stringResource(R.string.voice_status_speaking)
        else -> stringResource(R.string.voice_status_idle)
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp)
                .padding(horizontal = 20.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (isSampleMode) {
                FirebaseNoticeBanner(modifier = Modifier.padding(bottom = 8.dp))
            }

            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.padding(top = 4.dp)
            ) {
                Text(
                    text = "Pretty AI Live • ${voiceState.activeVoiceName}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                AuraOrbVisualizer(
                    mode = orbMode,
                    rmsNormalized = voiceState.rmsNormalized,
                    modifier = Modifier
                        .sizeIn(maxWidth = 240.dp, maxHeight = 240.dp)
                        .testTag("voice_orb_visualizer")
                )

                Spacer(modifier = Modifier.height(12.dp))

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = when (orbMode) {
                        OrbMode.LISTENING -> MaterialTheme.colorScheme.tertiaryContainer
                        OrbMode.SPEAKING, OrbMode.THINKING -> MaterialTheme.colorScheme.secondaryContainer
                        OrbMode.IDLE -> MaterialTheme.colorScheme.surfaceVariant
                    }
                ) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.labelMedium,
                        color = when (orbMode) {
                            OrbMode.LISTENING -> MaterialTheme.colorScheme.onTertiaryContainer
                            OrbMode.SPEAKING, OrbMode.THINKING -> MaterialTheme.colorScheme.onSecondaryContainer
                            OrbMode.IDLE -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                    )
                }

                if (!hasMicPermission) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Button(
                        onClick = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("grant_mic_permission_button")
                    ) {
                        Text(text = stringResource(R.string.grant_mic_permission))
                    }
                }

                if (!voiceState.isRecognitionAvailable) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.voice_unavailable_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.widthIn(max = 360.dp)
                    )
                }

                if (!voiceState.errorMessage.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Text(
                            text = voiceState.errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                val liveHeard = when {
                    voiceState.isListening && voiceState.partialTranscript.isNotBlank() ->
                        voiceState.partialTranscript
                    userTranscript.isNotBlank() -> userTranscript
                    else -> ""
                }

                if (liveHeard.isNotBlank() || assistantReply.isNotBlank()) {
                    Spacer(modifier = Modifier.height(18.dp))
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        tonalElevation = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("voice_transcript_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (liveHeard.isNotBlank()) {
                                Text(
                                    text = "YOU",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = liveHeard,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (assistantReply.isNotBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = "PRETTY AI",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                    if (isSampleMode) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer
                                        ) {
                                            Text(
                                                text = stringResource(R.string.sample_badge),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = assistantReply,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Quick voice prompts
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
            ) {
                QuickVoicePrompts.forEach { prompt ->
                    AssistChip(
                        onClick = { onSubmitQuickVoicePrompt(prompt) },
                        label = { Text(prompt, style = MaterialTheme.typography.bodySmall) },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                }
            }

            // Gemini Live style bottom circular action cluster
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledTonalIconButton(
                    onClick = { onToggleAutoSpeak(!autoSpeakEnabled) },
                    modifier = Modifier
                        .size(56.dp)
                        .testTag("voice_autospeak_toggle")
                ) {
                    Icon(
                        imageVector = if (autoSpeakEnabled) {
                            Icons.AutoMirrored.Filled.VolumeUp
                        } else {
                            Icons.AutoMirrored.Filled.VolumeOff
                        },
                        contentDescription = stringResource(R.string.voice_auto_speak)
                    )
                }

                LargeFloatingActionButton(
                    onClick = {
                        if (!hasMicPermission) {
                            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        } else {
                            onToggleVoice()
                        }
                    },
                    shape = CircleShape,
                    containerColor = when (orbMode) {
                        OrbMode.LISTENING -> MaterialTheme.colorScheme.tertiary
                        OrbMode.SPEAKING -> MaterialTheme.colorScheme.secondary
                        else -> MaterialTheme.colorScheme.primary
                    },
                    contentColor = when (orbMode) {
                        OrbMode.LISTENING -> MaterialTheme.colorScheme.onTertiary
                        OrbMode.SPEAKING -> MaterialTheme.colorScheme.onSecondary
                        else -> MaterialTheme.colorScheme.onPrimary
                    },
                    modifier = Modifier
                        .size(80.dp)
                        .testTag("voice_primary_mic_button")
                ) {
                    Icon(
                        imageVector = when {
                            voiceState.isSpeaking -> Icons.Filled.Stop
                            voiceState.isListening -> Icons.Filled.GraphicEq
                            else -> Icons.Filled.Mic
                        },
                        contentDescription = when {
                            voiceState.isSpeaking -> stringResource(R.string.stop_speaking)
                            voiceState.isListening -> stringResource(R.string.stop_listening)
                            else -> stringResource(R.string.voice_status_idle)
                        },
                        modifier = Modifier.size(34.dp)
                    )
                }

                FilledTonalIconButton(
                    onClick = {
                        if (voiceState.isSpeaking) {
                            onStopSpeaking()
                        } else {
                            onSwitchToChat()
                        }
                    },
                    modifier = Modifier
                        .size(56.dp)
                        .testTag("voice_secondary_action_button")
                ) {
                    Icon(
                        imageVector = if (voiceState.isSpeaking) {
                            Icons.Filled.Stop
                        } else {
                            Icons.Filled.Close
                        },
                        contentDescription = if (voiceState.isSpeaking) {
                            stringResource(R.string.stop_speaking)
                        } else {
                            stringResource(R.string.nav_chat)
                        }
                    )
                }
            }
        }
    }
}
