package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AnswerLengthMode
import com.example.data.model.AppLanguage
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.UiState
import com.example.data.model.VideoRecommendation
import com.example.data.model.WebSource
import com.example.data.repository.ChatRepository
import com.example.data.repository.IslamicAiRepository
import com.example.data.repository.PreferencesRepository
import com.example.data.repository.YouTubeSearchRepository
import com.example.data.security.SecurityMonitor
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

data class StreamingUiState(
    val isGenerating: Boolean = false,
    val pendingUserPrompt: String? = null,
    val pendingUserImageUri: Uri? = null,
    val streamingText: String = "",
    val streamingSources: List<WebSource> = emptyList(),
    val streamingVideos: List<VideoRecommendation> = emptyList(),
    val streamingSearchEntryPointHtml: String? = null,
    val searchEntryPointByMessageId: Map<String, String> = emptyMap(),
    val attachedImageUriByMessageId: Map<String, Uri> = emptyMap(),
    val isSearchingVideos: Boolean = false,
    val loadingVideosMessageId: String? = null,
    val regeneratingMessageId: String? = null,
    val lastFailedPrompt: String? = null,
    val lastFailedImageUri: Uri? = null,
    val errorMessage: String? = null,
    val showGuestLimitDialog: Boolean = false
)

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModel(
    private val chatRepository: ChatRepository,
    private val aiRepository: IslamicAiRepository,
    private val youTubeRepository: YouTubeSearchRepository,
    private val currentUserId: String,
    private val appContext: Context? = null
) : ViewModel() {

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    private val _streamingState = MutableStateFlow(StreamingUiState())
    val streamingState: StateFlow<StreamingUiState> = _streamingState.asStateFlow()

    private val _prefillPrompt = MutableStateFlow<String?>(null)
    val prefillPrompt: StateFlow<String?> = _prefillPrompt.asStateFlow()

    private var generationJob: Job? = null
    @Volatile
    private var activeVideoJob: Deferred<List<VideoRecommendation>>? = null
    private var lastAnswerLengthMode: AnswerLengthMode = AnswerLengthMode.SHORT
    private var lastAppLanguage: AppLanguage = AppLanguage.AUTO

    val conversationsState: StateFlow<UiState<List<Conversation>>> =
        chatRepository.observeConversations(currentUserId)
            .map<List<Conversation>, UiState<List<Conversation>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing conversations", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load chat history."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val messagesState: StateFlow<UiState<List<ChatMessage>>> =
        _activeConversationId.flatMapLatest { convId ->
            if (convId == null) {
                flowOf(UiState.Success(emptyList()))
            } else {
                chatRepository.observeMessages(currentUserId, convId)
                    .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing messages", rootError)
                        emit(UiState.Error(rootError.localizedMessage ?: "Failed to load messages."))
                    }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Success(emptyList())
        )

    // Derived empty-home boolean so MainAppScaffold doesn't recompose on every streaming chunk
    val isEmptyHomeState: StateFlow<Boolean> = combine(
        messagesState,
        _streamingState.map {
            !it.isGenerating &&
                it.pendingUserPrompt.isNullOrBlank() &&
                it.pendingUserImageUri == null &&
                it.streamingText.isBlank()
        }.distinctUntilChanged()
    ) { msgState, idleEmptyStream ->
        msgState is UiState.Success && msgState.data.isEmpty() && idleEmptyStream
    }.distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = true
        )

    fun startNewChat() {
        stopGeneration()
        _activeConversationId.value = null
        _streamingState.value = StreamingUiState()
    }

    fun selectConversation(conversationId: String) {
        if (_activeConversationId.value == conversationId) return
        stopGeneration()
        _activeConversationId.value = conversationId
        _streamingState.value = StreamingUiState()
    }

    fun setPrefillAndStartNewChat(prompt: String) {
        startNewChat()
        _prefillPrompt.value = prompt
    }

    fun consumePrefillPrompt() {
        _prefillPrompt.value = null
    }

    fun clearError() {
        _streamingState.update { it.copy(errorMessage = null) }
    }

    fun dismissGuestLimitDialog() {
        _streamingState.update { it.copy(showGuestLimitDialog = false) }
    }

    fun retryLastPrompt(
        answerLengthMode: AnswerLengthMode = lastAnswerLengthMode,
        appLanguage: AppLanguage = lastAppLanguage
    ) {
        val prompt = _streamingState.value.lastFailedPrompt ?: return
        val imageUri = _streamingState.value.lastFailedImageUri
        sendMessage(prompt, answerLengthMode, imageUri, appLanguage)
    }

    fun stopGeneration() {
        generationJob?.cancel()
        generationJob = null
        activeVideoJob?.cancel()
        activeVideoJob = null
        _streamingState.update {
            it.copy(
                isGenerating = false,
                pendingUserPrompt = null,
                pendingUserImageUri = null,
                streamingText = "",
                streamingSources = emptyList(),
                streamingVideos = emptyList(),
                streamingSearchEntryPointHtml = null,
                isSearchingVideos = false,
                loadingVideosMessageId = null,
                regeneratingMessageId = null
            )
        }
    }

    fun sendMessage(
        rawPrompt: String,
        answerLengthMode: AnswerLengthMode = AnswerLengthMode.SHORT,
        imageUri: Uri? = null,
        appLanguage: AppLanguage = AppLanguage.AUTO
    ) {
        val trimmed = rawPrompt.trim().take(IslamicAiRepository.MAX_USER_PROMPT_CHARS)
        if ((trimmed.isBlank() && imageUri == null) || _streamingState.value.isGenerating) return
        executeSendMessage(trimmed, answerLengthMode, imageUri, appLanguage)
    }

    private fun executeSendMessage(
        rawPrompt: String,
        answerLengthMode: AnswerLengthMode,
        imageUri: Uri?,
        appLanguage: AppLanguage
    ) {
        val trimmed = rawPrompt.trim().take(IslamicAiRepository.MAX_USER_PROMPT_CHARS)
        val rateLimitError = SecurityMonitor.checkAndRecordAiRequest()
        if (rateLimitError != null) {
            _streamingState.update { it.copy(errorMessage = rateLimitError) }
            return
        }
        val prompt = trimmed.ifBlank { "Please read and explain this Islamic image or text." }
        lastAnswerLengthMode = answerLengthMode
        lastAppLanguage = appLanguage

        val existingMessages = (messagesState.value as? UiState.Success)?.data.orEmpty()
        val preservedSuggestions = _streamingState.value.searchEntryPointByMessageId
        var imageMap = _streamingState.value.attachedImageUriByMessageId
        val initialConvId = _activeConversationId.value

        val shouldSearchVideos = !aiRepository.isSimpleGreeting(prompt)

        generationJob = viewModelScope.launch {
            _streamingState.value = StreamingUiState(
                isGenerating = true,
                pendingUserPrompt = prompt,
                pendingUserImageUri = imageUri,
                streamingText = "",
                searchEntryPointByMessageId = preservedSuggestions,
                attachedImageUriByMessageId = imageMap,
                isSearchingVideos = shouldSearchVideos
            )

            var convId: String? = initialConvId
            var savedUserInFirestore = false
            var firestoreWarning: String? = null

            // Search YouTube asynchronously in viewModelScope so supervisorScope never blocks completion or error handling
            val videoDeferred = if (shouldSearchVideos) {
                viewModelScope.async(Dispatchers.IO) {
                    withTimeoutOrNull(VIDEO_SEARCH_TIMEOUT_MS) {
                        val searchQuery = aiRepository.extractYouTubeSearchQuery(
                            existingMessages,
                            prompt,
                            appLanguage
                        )
                        youTubeRepository.searchEducationalVideos(searchQuery, maxResults = 2)
                    }.orEmpty()
                }.also { activeVideoJob = it }
            } else {
                null
            }
            var userSaveDeferred: Deferred<Result<Pair<String, String>>>? = null

            try {
                var finalAnswer = ""
                var finalSources: List<WebSource> = emptyList()
                var finalSearchEntryPointHtml: String? = null
                var videos: List<VideoRecommendation> = emptyList()

                supervisorScope {
                    // Decode optional attached image off main thread while Firestore save starts
                    val bitmapDeferred = async(Dispatchers.IO) {
                        if (imageUri != null && appContext != null) {
                            aiRepository.loadResizedBitmap(appContext, imageUri)
                        } else {
                            null
                        }
                    }

                    // 1. Save user prompt to Firestore in parallel (never blocks Gemini TTFT)
                    val saveJob = async(Dispatchers.IO) {
                        if (initialConvId == null) {
                            chatRepository.createConversationWithFirstMessage(currentUserId, prompt)
                        } else {
                            chatRepository.addMessage(
                                userId = currentUserId,
                                conversationId = initialConvId,
                                role = ChatMessage.ROLE_USER,
                                content = prompt,
                                videos = emptyList(),
                                sources = emptyList(),
                                newMessageCount = (existingMessages.size + 1).toLong()
                            ).map { msgId -> initialConvId to msgId }
                        }
                    }.also { userSaveDeferred = it }

                    val attachedBitmap = bitmapDeferred.await()

                    // 2. Stream Gemini AI immediately with smooth ~80ms UI emit batching
                    var lastUiEmitMs = 0L
                    aiRepository.streamIslamicAnswer(
                        historyMessages = existingMessages,
                        userQuestion = prompt,
                        answerLengthMode = answerLengthMode,
                        appLanguage = appLanguage,
                        imageBitmap = attachedBitmap
                    ).collect { chunk ->
                        finalAnswer = chunk.text
                        finalSources = chunk.webSources
                        finalSearchEntryPointHtml = chunk.searchEntryPointHtml
                        val now = System.currentTimeMillis()
                        if (now - lastUiEmitMs >= STREAM_UI_EMIT_INTERVAL_MS) {
                            lastUiEmitMs = now
                            _streamingState.update {
                                it.copy(
                                    streamingText = chunk.text,
                                    streamingSources = chunk.webSources,
                                    streamingSearchEntryPointHtml = chunk.searchEntryPointHtml
                                )
                            }
                        }
                    }
                    // Ensure final complete text is emitted immediately when stream finishes
                    _streamingState.update {
                        it.copy(
                            streamingText = finalAnswer,
                            streamingSources = finalSources,
                            streamingSearchEntryPointHtml = finalSearchEntryPointHtml
                        )
                    }

                    // 3. Collect Firestore user save result
                    val saveOutcome = saveJob.await()
                    if (saveOutcome.isSuccess) {
                        val savedPair = saveOutcome.getOrNull()
                        convId = savedPair?.first
                        val savedUserMsgId = savedPair?.second
                        if (imageUri != null && !savedUserMsgId.isNullOrBlank()) {
                            imageMap = imageMap + (savedUserMsgId to imageUri)
                        }
                        savedUserInFirestore = true
                        if (convId != null && _activeConversationId.value == null) {
                            _activeConversationId.value = convId
                        }
                        _streamingState.update {
                            it.copy(
                                pendingUserPrompt = null,
                                pendingUserImageUri = null,
                                attachedImageUriByMessageId = imageMap
                            )
                        }
                    } else {
                        firestoreWarning = saveOutcome.exceptionOrNull()?.localizedMessage
                            ?: "Could not save message to cloud."
                    }

                    // 4. Grab YouTube videos immediately if already completed (at most 80ms grace, never block completion)
                    val quickVideos = if (videoDeferred == null) {
                        emptyList()
                    } else {
                        withTimeoutOrNull(POST_STREAM_VIDEO_GRACE_MS) { videoDeferred.await() }
                    }
                    if (quickVideos != null) {
                        videos = quickVideos
                    }

                    // 5. Save assistant answer immediately so UI finishes with zero artificial lag
                    val activeId = convId
                    if (activeId != null && savedUserInFirestore) {
                        val aiMsgResult = chatRepository.addMessage(
                            userId = currentUserId,
                            conversationId = activeId,
                            role = ChatMessage.ROLE_ASSISTANT,
                            content = finalAnswer,
                            videos = videos,
                            sources = finalSources,
                            newMessageCount = (existingMessages.size + 2).toLong()
                        )
                        if (aiMsgResult.isSuccess) {
                            val savedMsgId = aiMsgResult.getOrNull()
                            val updatedMap = if (!savedMsgId.isNullOrBlank() && !finalSearchEntryPointHtml.isNullOrBlank()) {
                                preservedSuggestions + (savedMsgId to finalSearchEntryPointHtml!!)
                            } else {
                                preservedSuggestions
                            }
                            val pendingLateVideos = quickVideos == null && videoDeferred != null && !savedMsgId.isNullOrBlank()
                            _streamingState.value = StreamingUiState(
                                searchEntryPointByMessageId = updatedMap,
                                attachedImageUriByMessageId = imageMap,
                                loadingVideosMessageId = if (pendingLateVideos) savedMsgId else null
                            )

                            // If YouTube hadn't finished yet, attach videos quietly in background
                            if (pendingLateVideos) {
                                val targetMsgId = savedMsgId!!
                                viewModelScope.launch {
                                    val lateVideos = withContext(Dispatchers.IO) {
                                        runCatching { videoDeferred!!.await() }.getOrDefault(emptyList())
                                    }
                                    activeVideoJob = null
                                    if (lateVideos.isNotEmpty()) {
                                        withContext(Dispatchers.IO) {
                                            chatRepository.updateAssistantMessage(
                                                userId = currentUserId,
                                                conversationId = activeId,
                                                messageId = targetMsgId,
                                                content = finalAnswer,
                                                videos = lateVideos,
                                                sources = finalSources
                                            )
                                        }
                                    }
                                    _streamingState.update { state ->
                                        if (state.loadingVideosMessageId == targetMsgId) {
                                            state.copy(loadingVideosMessageId = null)
                                        } else {
                                            state
                                        }
                                    }
                                }
                            } else {
                                activeVideoJob = null
                            }
                            return@supervisorScope
                        } else {
                            firestoreWarning = aiMsgResult.exceptionOrNull()?.localizedMessage
                                ?: "Answer generated, but failed to save to cloud history."
                        }
                    }

                    // Fallback if Firestore write failed: keep generated answer visible on screen
                    if (quickVideos == null && videoDeferred != null) {
                        videos = runCatching { videoDeferred.await() }.getOrDefault(emptyList())
                    }
                    activeVideoJob = null
                    _streamingState.value = StreamingUiState(
                        isGenerating = false,
                        pendingUserPrompt = if (savedUserInFirestore) null else prompt,
                        pendingUserImageUri = if (savedUserInFirestore) null else imageUri,
                        streamingText = finalAnswer,
                        streamingSources = finalSources,
                        streamingVideos = videos,
                        streamingSearchEntryPointHtml = finalSearchEntryPointHtml,
                        searchEntryPointByMessageId = preservedSuggestions,
                        attachedImageUriByMessageId = imageMap,
                        errorMessage = firestoreWarning
                    )
                }
            } catch (e: TimeoutCancellationException) {
                videoDeferred?.cancel()
                activeVideoJob = null
                if (!savedUserInFirestore && userSaveDeferred?.isCompleted == true) {
                    val savedPair = runCatching { userSaveDeferred?.getCompleted()?.getOrNull() }.getOrNull()
                    if (savedPair != null) {
                        savedUserInFirestore = true
                        if (_activeConversationId.value == null) _activeConversationId.value = savedPair.first
                    }
                }
                Log.e(TAG, "AI generation timed out", e)
                _streamingState.value = StreamingUiState(
                    pendingUserPrompt = if (savedUserInFirestore) null else prompt,
                    pendingUserImageUri = if (savedUserInFirestore) null else imageUri,
                    searchEntryPointByMessageId = preservedSuggestions,
                    attachedImageUriByMessageId = imageMap,
                    lastFailedPrompt = prompt,
                    lastFailedImageUri = imageUri,
                    errorMessage = "Response timed out. Please try again."
                )
            } catch (e: CancellationException) {
                videoDeferred?.cancel()
                activeVideoJob = null
                throw e
            } catch (e: Exception) {
                videoDeferred?.cancel()
                activeVideoJob = null
                if (!savedUserInFirestore && userSaveDeferred?.isCompleted == true) {
                    val savedPair = runCatching { userSaveDeferred?.getCompleted()?.getOrNull() }.getOrNull()
                    if (savedPair != null) {
                        savedUserInFirestore = true
                        if (_activeConversationId.value == null) _activeConversationId.value = savedPair.first
                    }
                }
                Log.e(TAG, "Failed to generate Islamic AI response", e)
                _streamingState.value = StreamingUiState(
                    pendingUserPrompt = if (savedUserInFirestore) null else prompt,
                    pendingUserImageUri = if (savedUserInFirestore) null else imageUri,
                    searchEntryPointByMessageId = preservedSuggestions,
                    attachedImageUriByMessageId = imageMap,
                    lastFailedPrompt = prompt,
                    lastFailedImageUri = imageUri,
                    errorMessage = e.localizedMessage ?: "Unable to generate a response right now."
                )
            }
        }
    }

    fun regenerateResponse(
        assistantMessage: ChatMessage,
        answerLengthMode: AnswerLengthMode = lastAnswerLengthMode,
        appLanguage: AppLanguage = lastAppLanguage
    ) {
        val convId = _activeConversationId.value ?: return
        if (_streamingState.value.isGenerating) return
        val rateLimitError = SecurityMonitor.checkAndRecordAiRequest()
        if (rateLimitError != null) {
            _streamingState.update { it.copy(errorMessage = rateLimitError) }
            return
        }
        lastAnswerLengthMode = answerLengthMode
        lastAppLanguage = appLanguage

        val allMessages = (messagesState.value as? UiState.Success)?.data.orEmpty()
        val targetIndex = allMessages.indexOfFirst { it.id == assistantMessage.id }
        if (targetIndex <= 0) return

        val precedingUserMsg = allMessages.subList(0, targetIndex)
            .lastOrNull { it.isUser } ?: return
        val historyBeforeUser = allMessages.subList(
            0,
            allMessages.indexOfFirst { it.id == precedingUserMsg.id }.coerceAtLeast(0)
        )
        val preservedSuggestions = _streamingState.value.searchEntryPointByMessageId

        val shouldSearchVideos = !aiRepository.isSimpleGreeting(precedingUserMsg.content)

        generationJob = viewModelScope.launch {
            _streamingState.value = StreamingUiState(
                isGenerating = true,
                streamingText = "",
                searchEntryPointByMessageId = preservedSuggestions,
                isSearchingVideos = shouldSearchVideos,
                regeneratingMessageId = assistantMessage.id
            )
            val videoDeferred = if (shouldSearchVideos) {
                viewModelScope.async(Dispatchers.IO) {
                    withTimeoutOrNull(VIDEO_SEARCH_TIMEOUT_MS) {
                        val searchQuery = aiRepository.extractYouTubeSearchQuery(
                            historyBeforeUser,
                            precedingUserMsg.content,
                            appLanguage
                        )
                        youTubeRepository.searchEducationalVideos(searchQuery, maxResults = 2)
                    }.orEmpty()
                }.also { activeVideoJob = it }
            } else {
                null
            }
            try {
                var regeneratedText = ""
                var regeneratedSources: List<WebSource> = emptyList()
                var regeneratedEntryPointHtml: String? = null

                var lastUiEmitMs = 0L
                aiRepository.streamIslamicAnswer(
                    historyMessages = historyBeforeUser,
                    userQuestion = precedingUserMsg.content,
                    answerLengthMode = answerLengthMode,
                    appLanguage = appLanguage
                )
                    .collect { chunk ->
                        regeneratedText = chunk.text
                        regeneratedSources = chunk.webSources
                        regeneratedEntryPointHtml = chunk.searchEntryPointHtml
                        val now = System.currentTimeMillis()
                        if (now - lastUiEmitMs >= STREAM_UI_EMIT_INTERVAL_MS) {
                            lastUiEmitMs = now
                            _streamingState.update {
                                it.copy(
                                    streamingText = chunk.text,
                                    streamingSources = chunk.webSources,
                                    streamingSearchEntryPointHtml = chunk.searchEntryPointHtml
                                )
                            }
                        }
                    }

                val quickVideos = if (videoDeferred == null) {
                    emptyList()
                } else {
                    withTimeoutOrNull(POST_STREAM_VIDEO_GRACE_MS) { videoDeferred.await() }
                }
                val videos = quickVideos.orEmpty()

                val updateResult = chatRepository.updateAssistantMessage(
                    userId = currentUserId,
                    conversationId = convId,
                    messageId = assistantMessage.id,
                    content = regeneratedText,
                    videos = videos,
                    sources = regeneratedSources
                )
                if (updateResult.isFailure) {
                    videoDeferred?.cancel()
                    activeVideoJob = null
                    val err = updateResult.exceptionOrNull()
                    _streamingState.value = StreamingUiState(
                        searchEntryPointByMessageId = preservedSuggestions,
                        errorMessage = err?.localizedMessage ?: "Failed to update regenerated answer."
                    )
                    return@launch
                }

                val updatedMap = if (!regeneratedEntryPointHtml.isNullOrBlank()) {
                    preservedSuggestions + (assistantMessage.id to regeneratedEntryPointHtml!!)
                } else {
                    preservedSuggestions - assistantMessage.id
                }
                val pendingLateVideos = quickVideos == null && videoDeferred != null
                _streamingState.value = StreamingUiState(
                    searchEntryPointByMessageId = updatedMap,
                    loadingVideosMessageId = if (pendingLateVideos) assistantMessage.id else null
                )

                if (pendingLateVideos) {
                    viewModelScope.launch {
                        val lateVideos = withContext(Dispatchers.IO) {
                            runCatching { videoDeferred!!.await() }.getOrDefault(emptyList())
                        }
                        activeVideoJob = null
                        if (lateVideos.isNotEmpty()) {
                            withContext(Dispatchers.IO) {
                                chatRepository.updateAssistantMessage(
                                    userId = currentUserId,
                                    conversationId = convId,
                                    messageId = assistantMessage.id,
                                    content = regeneratedText,
                                    videos = lateVideos,
                                    sources = regeneratedSources
                                )
                            }
                        }
                        _streamingState.update { state ->
                            if (state.loadingVideosMessageId == assistantMessage.id) {
                                state.copy(loadingVideosMessageId = null)
                            } else {
                                state
                            }
                        }
                    }
                } else {
                    activeVideoJob = null
                }
            } catch (e: TimeoutCancellationException) {
                videoDeferred?.cancel()
                activeVideoJob = null
                Log.e(TAG, "Regeneration timed out", e)
                _streamingState.value = StreamingUiState(
                    searchEntryPointByMessageId = preservedSuggestions,
                    errorMessage = "Regeneration timed out. Please try again."
                )
            } catch (e: CancellationException) {
                videoDeferred?.cancel()
                activeVideoJob = null
                throw e
            } catch (e: Exception) {
                videoDeferred?.cancel()
                activeVideoJob = null
                Log.e(TAG, "Failed to regenerate response", e)
                _streamingState.value = StreamingUiState(
                    searchEntryPointByMessageId = preservedSuggestions,
                    errorMessage = e.localizedMessage ?: "Failed to regenerate answer."
                )
            }
        }
    }

    fun deleteConversation(conversationId: String) {
        viewModelScope.launch {
            if (_activeConversationId.value == conversationId) {
                startNewChat()
            }
            val result = chatRepository.deleteConversation(currentUserId, conversationId)
            if (result.isFailure) {
                _streamingState.update {
                    it.copy(
                        errorMessage = result.exceptionOrNull()?.localizedMessage
                            ?: "Could not delete conversation."
                    )
                }
            }
        }
    }

    suspend fun deleteAllUserData(): Result<Unit> {
        stopGeneration()
        _activeConversationId.value = null
        return chatRepository.deleteAllUserData(currentUserId)
    }

    companion object {
        private const val TAG = "ChatViewModel"
        private const val STREAM_UI_EMIT_INTERVAL_MS = 50L
        private const val POST_STREAM_VIDEO_GRACE_MS = 120L
        private const val VIDEO_SEARCH_TIMEOUT_MS = 10_000L
    }
}
