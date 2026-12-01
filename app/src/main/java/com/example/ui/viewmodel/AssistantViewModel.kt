package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.ai.AssistantRepository
import com.example.data.ai.ChatTurn
import com.example.data.ai.FirebaseAssistantRepository
import com.example.data.local.AppDatabase
import com.example.data.local.AssistantSettings
import com.example.data.local.ConversationEntity
import com.example.data.local.ConversationRepository
import com.example.data.local.MessageEntity
import com.example.data.local.MessageRole
import com.example.data.local.PreferencesRepository
import com.example.ui.theme.ThemePreference
import com.example.util.PhotoStorage
import com.example.voice.VoiceEngine
import com.example.voice.VoiceEngineState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class AssistantTab {
    CHAT,
    VOICE
}

private const val TAG = "AssistantViewModel"

@OptIn(ExperimentalCoroutinesApi::class)
class AssistantViewModel(
    private val appContext: Context,
    private val conversationRepository: ConversationRepository,
    private val preferencesRepository: PreferencesRepository,
    private val assistantRepository: AssistantRepository,
    private val voiceEngine: VoiceEngine
) : ViewModel() {

    private val _activeTab = MutableStateFlow(AssistantTab.CHAT)
    val activeTab: StateFlow<AssistantTab> = _activeTab.asStateFlow()

    private val _activeConversationId = MutableStateFlow<Long?>(null)
    val activeConversationId: StateFlow<Long?> = _activeConversationId.asStateFlow()

    val conversations: StateFlow<List<ConversationEntity>> =
        conversationRepository.conversations.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val messages: StateFlow<List<MessageEntity>> =
        _activeConversationId
            .flatMapLatest { id ->
                if (id == null) flowOf(emptyList())
                else conversationRepository.observeMessages(id)
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000),
                initialValue = emptyList()
            )

    val settings: StateFlow<AssistantSettings> =
        preferencesRepository.settings.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = AssistantSettings()
        )

    val voiceState: StateFlow<VoiceEngineState> = voiceEngine.state

    private val _streamingReply = MutableStateFlow<String?>(null)
    val streamingReply: StateFlow<String?> = _streamingReply.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _isEditingPhoto = MutableStateFlow(false)
    val isEditingPhoto: StateFlow<Boolean> = _isEditingPhoto.asStateFlow()

    private val _attachedPhoto = MutableStateFlow<Bitmap?>(null)
    val attachedPhoto: StateFlow<Bitmap?> = _attachedPhoto.asStateFlow()

    private val _voiceUserTranscript = MutableStateFlow("")
    val voiceUserTranscript: StateFlow<String> = _voiceUserTranscript.asStateFlow()

    private val _voiceAssistantReply = MutableStateFlow("")
    val voiceAssistantReply: StateFlow<String> = _voiceAssistantReply.asStateFlow()

    private val _uiError = MutableStateFlow<String?>(null)
    val uiError: StateFlow<String?> = _uiError.asStateFlow()

    val isSampleMode: Boolean = assistantRepository.isSampleMode

    private var generationJob: Job? = null

    init {
        viewModelScope.launch {
            conversations.collect { list ->
                if (_activeConversationId.value == null && list.isNotEmpty()) {
                    _activeConversationId.value = list.first().id
                }
            }
        }
    }

    fun selectTab(tab: AssistantTab) {
        if (_activeTab.value != tab) {
            voiceEngine.stopListening()
            _activeTab.value = tab
        }
    }

    fun selectConversation(id: Long) {
        generationJob?.cancel()
        _streamingReply.value = null
        _isGenerating.value = false
        _isEditingPhoto.value = false
        _activeConversationId.value = id
    }

    fun startNewConversation() {
        generationJob?.cancel()
        _streamingReply.value = null
        _isGenerating.value = false
        _isEditingPhoto.value = false
        _attachedPhoto.value = null
        _voiceUserTranscript.value = ""
        _voiceAssistantReply.value = ""
        viewModelScope.launch {
            val id = conversationRepository.createConversation("New chat")
            _activeConversationId.value = id
        }
    }

    fun deleteConversation(id: Long) {
        viewModelScope.launch {
            conversationRepository.deleteConversation(id)
            if (_activeConversationId.value == id) {
                _activeConversationId.value = null
            }
        }
    }

    fun clearAllConversations() {
        generationJob?.cancel()
        _streamingReply.value = null
        _isGenerating.value = false
        _isEditingPhoto.value = false
        _attachedPhoto.value = null
        _voiceUserTranscript.value = ""
        _voiceAssistantReply.value = ""
        viewModelScope.launch {
            conversationRepository.clearAll()
            _activeConversationId.value = null
        }
    }

    fun attachPhotoFromUri(uri: Uri) {
        viewModelScope.launch {
            try {
                val bitmap = PhotoStorage.decodeUriToScaledBitmap(appContext, uri)
                _attachedPhoto.value = bitmap
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load selected photo", e)
                _uiError.value = e.localizedMessage ?: "Unable to load selected photo."
            }
        }
    }

    fun attachPhotoFromPath(path: String) {
        viewModelScope.launch {
            try {
                val bitmap = PhotoStorage.decodeFileToBitmap(path)
                _attachedPhoto.value = bitmap
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to load photo for editing", e)
                _uiError.value = e.localizedMessage ?: "Unable to load photo for editing."
            }
        }
    }

    fun clearAttachedPhoto() {
        _attachedPhoto.value = null
    }

    fun sendChatMessage(rawPrompt: String, isVoiceInput: Boolean = false) {
        val attached = _attachedPhoto.value
        val prompt = rawPrompt.trim()
        if (_isGenerating.value) return

        if (attached != null) {
            val instruction = prompt.ifBlank { "Enhance this photo naturally with crisp detail." }
            _attachedPhoto.value = null
            submitPhotoEdit(
                inputBitmap = attached,
                instruction = instruction,
                isVoiceInput = isVoiceInput
            )
        } else {
            if (prompt.isBlank()) return
            submitPrompt(prompt = prompt, isVoiceMode = false, isVoiceInput = isVoiceInput)
        }
    }

    private fun submitPhotoEdit(
        inputBitmap: Bitmap,
        instruction: String,
        isVoiceInput: Boolean
    ) {
        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            _uiError.value = null
            _isGenerating.value = true
            _isEditingPhoto.value = true
            _streamingReply.value = ""

            try {
                val conversationId = _activeConversationId.value
                    ?: conversationRepository.createConversation("New chat").also {
                        _activeConversationId.value = it
                    }

                val inputPath = PhotoStorage.saveBitmapToInternalFile(appContext, inputBitmap)
                conversationRepository.addMessage(
                    conversationId = conversationId,
                    role = MessageRole.USER,
                    content = instruction,
                    localImagePath = inputPath,
                    isVoiceInput = isVoiceInput,
                    isSampleResponse = false
                )

                val editedBitmap = assistantRepository.editPhoto(
                    inputBitmap = inputBitmap,
                    instruction = instruction
                )
                val outputPath = PhotoStorage.saveBitmapToInternalFile(appContext, editedBitmap)
                conversationRepository.addMessage(
                    conversationId = conversationId,
                    role = MessageRole.ASSISTANT,
                    content = "Here's your edited photo for \"$instruction\".",
                    localImagePath = outputPath,
                    isVoiceInput = false,
                    isSampleResponse = assistantRepository.isSampleMode
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Photo editing timed out", e)
                _uiError.value = "Photo editing timed out after 60 seconds. Please try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Photo editing failed", e)
                _uiError.value = e.localizedMessage ?: "Photo editing failed."
            } finally {
                _streamingReply.value = null
                _isGenerating.value = false
                _isEditingPhoto.value = false
            }
        }
    }

    fun submitVoicePrompt(rawPrompt: String) {
        val prompt = rawPrompt.trim()
        if (prompt.isBlank() || _isGenerating.value) return
        _voiceUserTranscript.value = prompt
        submitPrompt(prompt = prompt, isVoiceMode = true, isVoiceInput = true)
    }

    private fun submitPrompt(prompt: String, isVoiceMode: Boolean, isVoiceInput: Boolean) {
        generationJob?.cancel()
        generationJob = viewModelScope.launch {
            _uiError.value = null
            _isGenerating.value = true
            _isEditingPhoto.value = false
            _streamingReply.value = ""
            if (isVoiceMode) {
                _voiceAssistantReply.value = ""
            }

            try {
                val conversationId = _activeConversationId.value
                    ?: conversationRepository.createConversation("New chat").also {
                        _activeConversationId.value = it
                    }

                val historySnapshot = conversationRepository
                    .getMessagesSnapshot(conversationId)
                    .map { entity ->
                        ChatTurn(
                            role = if (entity.role == MessageRole.USER.name) {
                                MessageRole.USER
                            } else {
                                MessageRole.ASSISTANT
                            },
                            content = entity.content
                        )
                    }

                conversationRepository.addMessage(
                    conversationId = conversationId,
                    role = MessageRole.USER,
                    content = prompt,
                    isVoiceInput = isVoiceInput,
                    isSampleResponse = false
                )

                var finalReply = ""
                assistantRepository.sendMessageStream(
                    history = historySnapshot,
                    prompt = prompt,
                    isVoiceMode = isVoiceMode
                ).collect { chunk ->
                    finalReply = chunk.accumulatedText
                    _streamingReply.value = finalReply
                    if (isVoiceMode) {
                        _voiceAssistantReply.value = finalReply
                    }
                }

                if (finalReply.isNotBlank()) {
                    conversationRepository.addMessage(
                        conversationId = conversationId,
                        role = MessageRole.ASSISTANT,
                        content = finalReply,
                        isVoiceInput = false,
                        isSampleResponse = assistantRepository.isSampleMode
                    )
                    if (isVoiceMode && settings.value.autoSpeakInVoiceMode) {
                        voiceEngine.speak(
                            text = finalReply,
                            speechRate = settings.value.speechRate
                        )
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Assistant generation timed out", e)
                _uiError.value = "Response timed out after 60 seconds. Please try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Assistant generation failed", e)
                _uiError.value = e.localizedMessage ?: "Failed to generate assistant response."
            } finally {
                _streamingReply.value = null
                _isGenerating.value = false
            }
        }
    }

    fun savePhotoToGallery(localPath: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            val saved = PhotoStorage.saveFileToGallery(appContext, localPath)
            onResult(saved)
        }
    }

    fun stopGeneration() {
        val partial = _streamingReply.value
        val conversationId = _activeConversationId.value
        generationJob?.cancel()
        _isGenerating.value = false
        _isEditingPhoto.value = false
        _streamingReply.value = null
        if (!partial.isNullOrBlank() && conversationId != null) {
            viewModelScope.launch {
                conversationRepository.addMessage(
                    conversationId = conversationId,
                    role = MessageRole.ASSISTANT,
                    content = partial,
                    isVoiceInput = false,
                    isSampleResponse = assistantRepository.isSampleMode
                )
            }
        }
    }

    fun startChatDictation(onResult: (String) -> Unit) {
        if (voiceState.value.isListening) {
            voiceEngine.stopListening()
        } else {
            voiceEngine.startListening { transcript ->
                onResult(transcript)
            }
        }
    }

    fun toggleVoiceListening() {
        val current = voiceState.value
        when {
            current.isSpeaking -> voiceEngine.stopSpeaking()
            current.isListening -> voiceEngine.stopListening()
            else -> {
                voiceEngine.startListening { transcript ->
                    submitVoicePrompt(transcript)
                }
            }
        }
    }

    fun speakMessage(messageId: Long, text: String) {
        val current = voiceState.value
        if (current.isSpeaking && current.speakingMessageId == messageId) {
            voiceEngine.stopSpeaking()
        } else {
            voiceEngine.speak(
                text = text,
                speechRate = settings.value.speechRate,
                messageId = messageId
            )
        }
    }

    fun stopSpeaking() {
        voiceEngine.stopSpeaking()
    }

    fun clearVoiceError() {
        voiceEngine.clearError()
    }

    fun clearUiError() {
        _uiError.value = null
    }

    fun setThemePreference(theme: ThemePreference) {
        viewModelScope.launch { preferencesRepository.setThemePreference(theme) }
    }

    fun setAutoSpeakInVoiceMode(enabled: Boolean) {
        viewModelScope.launch { preferencesRepository.setAutoSpeakInVoiceMode(enabled) }
    }

    fun setSpeechRate(rate: Float) {
        viewModelScope.launch { preferencesRepository.setSpeechRate(rate) }
    }

    override fun onCleared() {
        super.onCleared()
        voiceEngine.release()
    }

    companion object {
        fun provideFactory(context: Context): ViewModelProvider.Factory {
            val appContext = context.applicationContext
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val db = AppDatabase.getInstance(appContext)
                    return AssistantViewModel(
                        appContext = appContext,
                        conversationRepository = ConversationRepository(db.assistantDao()),
                        preferencesRepository = PreferencesRepository(appContext),
                        assistantRepository = FirebaseAssistantRepository(),
                        voiceEngine = VoiceEngine(appContext)
                    ) as T
                }
            }
        }
    }
}
