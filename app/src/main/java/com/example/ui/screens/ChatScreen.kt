package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.AnswerLengthMode
import com.example.data.model.AppLanguage
import com.example.data.model.ChatMessage
import com.example.data.model.UiState
import com.example.data.model.WebSource
import com.example.ui.components.AdMobBannerBar
import com.example.ui.components.GroundedSourcesSection
import com.example.ui.components.MarkdownMessageText
import com.example.ui.components.NoorGeometricMark
import com.example.ui.components.WatchAndLearnSection
import com.example.ui.viewmodel.StreamingUiState
import kotlinx.coroutines.delay

@Composable
fun ChatScreen(
    messagesState: UiState<List<ChatMessage>>,
    streamingState: StreamingUiState,
    answerLengthMode: AnswerLengthMode,
    onAnswerLengthChanged: (AnswerLengthMode) -> Unit,
    appLanguage: AppLanguage = AppLanguage.AUTO,
    prefillPrompt: String?,
    onPrefillConsumed: () -> Unit,
    onSendMessage: (String, Uri?) -> Unit,
    onStopGeneration: () -> Unit,
    onRegenerateResponse: (ChatMessage) -> Unit,
    onRetryLastPrompt: () -> Unit,
    onClearError: () -> Unit,
    onDismissGuestLimitDialog: () -> Unit,
    onRequireLogin: () -> Unit,
    modifier: Modifier = Modifier
) {
    var inputText by rememberSaveable { mutableStateOf("") }
    var selectedImageUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    var isComposerVisible by rememberSaveable { mutableStateOf(false) }
    var shouldFocusInput by remember { mutableStateOf(false) }
    val inputFocusRequester = remember { FocusRequester() }
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedImageUri = uri
            isComposerVisible = true
        }
    }
    val listState = rememberLazyListState()
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current

    var isListening by remember { mutableStateOf(false) }
    val speechResultLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        isListening = false
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val spokenText = result.data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if (!spokenText.isNullOrBlank()) {
                inputText = if (inputText.isBlank()) spokenText else "$inputText $spokenText"
                isComposerVisible = true
                shouldFocusInput = true
            }
        }
    }

    val speechRecognizerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            runCatching {
                val intent = Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE_MODEL, android.speech.RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE, java.util.Locale.getDefault())
                    putExtra(android.speech.RecognizerIntent.EXTRA_PROMPT, "Speak your question / سوال بولیں")
                }
                speechResultLauncher.launch(intent)
                isListening = true
            }.onFailure {
                isListening = false
                Toast.makeText(context, "Voice input not available on this device", Toast.LENGTH_SHORT).show()
            }
        } else {
            Toast.makeText(context, "Microphone permission is required for voice input", Toast.LENGTH_SHORT).show()
        }
    }

    val isAskingActive = !streamingState.isGenerating &&
        (isComposerVisible || inputText.isNotBlank() || selectedImageUri != null)

    BackHandler(enabled = isAskingActive && inputText.isBlank() && selectedImageUri == null) {
        isComposerVisible = false
    }

    LaunchedEffect(prefillPrompt) {
        if (!prefillPrompt.isNullOrBlank()) {
            inputText = prefillPrompt
            isComposerVisible = true
            shouldFocusInput = true
            onPrefillConsumed()
        }
    }

    val messages = (messagesState as? UiState.Success)?.data.orEmpty()

    val hasPendingUser = !streamingState.pendingUserPrompt.isNullOrBlank() ||
        streamingState.pendingUserImageUri != null
    val hasPendingAssistant = (streamingState.isGenerating && streamingState.regeneratingMessageId == null) ||
        (!streamingState.isGenerating && streamingState.streamingText.isNotBlank() && streamingState.regeneratingMessageId == null)
    val hasPendingTurn = hasPendingUser || hasPendingAssistant

    LaunchedEffect(messages.size, hasPendingTurn) {
        if (messages.isNotEmpty() || hasPendingTurn) {
            val totalCount = messages.size + (if (hasPendingUser) 1 else 0) + (if (hasPendingAssistant) 1 else 0)
            val targetIndex = (totalCount - 1).coerceAtLeast(0)
            listState.animateScrollToItem(targetIndex)
        }
    }

    val streamScrollBucket = streamingState.streamingText.length / 180
    LaunchedEffect(streamScrollBucket) {
        if (streamingState.isGenerating && streamScrollBucket > 0) {
            val totalCount = messages.size + (if (hasPendingUser) 1 else 0) + (if (hasPendingAssistant) 1 else 0)
            val targetIndex = (totalCount - 1).coerceAtLeast(0)
            listState.scrollToItem(targetIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
            .navigationBarsPadding()
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            when (messagesState) {
                is UiState.Loading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }

                is UiState.Error -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = messagesState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                is UiState.Success -> {
                    if (messages.isEmpty() && !hasPendingTurn) {
                        WelcomeEmptyState(
                            onSuggestionClicked = { prompt ->
                                onSendMessage(prompt, null)
                            },
                            modifier = Modifier
                                .widthIn(max = 700.dp)
                                .fillMaxSize()
                        )
                    } else {
                        val lastAssistantIndex = remember(messages) {
                            messages.indexOfLast { it.isAssistant }
                        }
                        LazyColumn(
                            state = listState,
                            modifier = Modifier
                                .widthIn(max = 720.dp)
                                .fillMaxSize(),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(18.dp)
                        ) {
                            itemsIndexed(
                                items = messages,
                                key = { _, msg -> msg.id.ifBlank { "${msg.role}_${msg.createdAt}_${msg.content.hashCode()}" } },
                                contentType = { _, msg -> if (msg.isUser) "user_msg" else "assistant_msg" }
                            ) { index, message ->
                                val isBeingRegenerated =
                                    streamingState.isGenerating && streamingState.regeneratingMessageId == message.id

                                if (message.isUser) {
                                    UserMessageBubble(
                                        text = message.content,
                                        imageUri = streamingState.attachedImageUriByMessageId[message.id]
                                    )
                                } else {
                                    val isLastAssistant = index == lastAssistantIndex
                                    val onCopyAction = remember(message.id, message.content, context) {
                                        {
                                            clipboardManager.setText(AnnotatedString(message.content))
                                            Toast.makeText(
                                                context,
                                                context.getString(R.string.copied_to_clipboard),
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                    val onShareAction = remember(message.id, message.content, message.sources, message.videos, context) {
                                        {
                                            val shareBody = buildString {
                                                append(message.content)
                                                if (message.sources.isNotEmpty()) {
                                                    append("\n\nSources:\n")
                                                    message.sources.forEach { src ->
                                                        append("• ${src.title}: ${src.url}\n")
                                                    }
                                                }
                                                if (message.videos.isNotEmpty()) {
                                                    append("\n\nWatch & Learn:\n")
                                                    message.videos.forEach { vid ->
                                                        append("• ${vid.title}: ${vid.videoUrl}\n")
                                                    }
                                                }
                                            }
                                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, shareBody)
                                            }
                                            context.startActivity(Intent.createChooser(sendIntent, "Share Deen Sathi Answer"))
                                        }
                                    }
                                    val onRegenerateAction = remember(message, onRegenerateResponse) {
                                        { onRegenerateResponse(message) }
                                    }
                                    AssistantMessageBlock(
                                        content = if (isBeingRegenerated) {
                                            streamingState.streamingText.ifBlank { "Regenerating answer…" }
                                        } else {
                                            message.content
                                        },
                                        sources = if (isBeingRegenerated) streamingState.streamingSources else message.sources,
                                        searchEntryPointHtml = if (isBeingRegenerated) {
                                            streamingState.streamingSearchEntryPointHtml
                                        } else {
                                            streamingState.searchEntryPointByMessageId[message.id]
                                        },
                                        videos = if (isBeingRegenerated) emptyList() else message.videos,
                                        isSearchingVideos = (isBeingRegenerated && streamingState.isSearchingVideos) ||
                                            (streamingState.loadingVideosMessageId == message.id && message.videos.isEmpty()),
                                        isStreaming = isBeingRegenerated,
                                        showRegenerate = isLastAssistant && !streamingState.isGenerating,
                                        onCopy = onCopyAction,
                                        onShare = onShareAction,
                                        onRegenerate = onRegenerateAction
                                    )
                                }
                            }

                            if (hasPendingUser) {
                                item(key = "pending_user", contentType = "user_msg") {
                                    UserMessageBubble(
                                        text = streamingState.pendingUserPrompt.orEmpty(),
                                        imageUri = streamingState.pendingUserImageUri
                                    )
                                }
                            }

                            val showStreamingOrFallbackAssistant =
                                (streamingState.isGenerating && streamingState.regeneratingMessageId == null) ||
                                    (!streamingState.isGenerating &&
                                        streamingState.streamingText.isNotBlank() &&
                                        streamingState.regeneratingMessageId == null)

                            if (showStreamingOrFallbackAssistant) {
                                item(key = "streaming_assistant", contentType = "assistant_msg") {
                                    val assistantText = streamingState.streamingText
                                        .ifBlank { "Searching Google & reflecting on authentic sources…" }
                                    AssistantMessageBlock(
                                        content = assistantText,
                                        sources = streamingState.streamingSources,
                                        searchEntryPointHtml = streamingState.streamingSearchEntryPointHtml,
                                        videos = streamingState.streamingVideos,
                                        isSearchingVideos = streamingState.isSearchingVideos,
                                        isStreaming = streamingState.isGenerating,
                                        showRegenerate = false,
                                        onCopy = {
                                            clipboardManager.setText(AnnotatedString(assistantText))
                                            Toast.makeText(
                                                context,
                                                context.getString(R.string.copied_to_clipboard),
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        },
                                        onShare = {
                                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                type = "text/plain"
                                                putExtra(Intent.EXTRA_TEXT, assistantText)
                                            }
                                            context.startActivity(Intent.createChooser(sendIntent, "Share Deen Sathi Answer"))
                                        },
                                        onRegenerate = {}
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (streamingState.errorMessage != null) {
            Surface(
                color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .align(Alignment.CenterHorizontally)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = streamingState.errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f)
                    )
                    if (!streamingState.lastFailedPrompt.isNullOrBlank()) {
                        TextButton(onClick = onRetryLastPrompt) {
                            Text("Retry")
                        }
                    }
                    TextButton(onClick = onClearError) {
                        Text("Dismiss")
                    }
                }
            }
        }

        if (streamingState.showGuestLimitDialog) {
            androidx.compose.material3.AlertDialog(
                onDismissRequest = onDismissGuestLimitDialog,
                title = { Text("You've reached your free guest limit!") },
                text = { Text("You've asked 5 free guest questions. Create an account or log in with Google to continue using Deen Sathi with unlimited access and saved chat history.") },
                confirmButton = {
                    androidx.compose.material3.Button(
                        onClick = {
                            onDismissGuestLimitDialog()
                            onRequireLogin()
                        },
                        modifier = Modifier.testTag("guest_limit_login_button")
                    ) {
                        Text("Login / Sign Up")
                    }
                },
                dismissButton = {
                    androidx.compose.material3.TextButton(
                        onClick = onDismissGuestLimitDialog,
                        modifier = Modifier.testTag("guest_limit_cancel_button")
                    ) {
                        Text("Cancel")
                    }
                },
                modifier = Modifier.testTag("guest_limit_dialog")
            )
        }

        if (streamingState.isGenerating) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(24.dp))
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(24.dp)
                        )
                        .clickable(onClick = onStopGeneration)
                        .testTag("stop_generation_button")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Stop,
                            contentDescription = stringResource(R.string.stop_generating_button),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = stringResource(R.string.stop_generating_button),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        } else {
            // Keep Very Short / Short / Long modes visible; tapping a mode also opens the search bar
            AnswerLengthSelectorBar(
                selectedMode = answerLengthMode,
                enabled = true,
                onModeSelected = { mode ->
                    onAnswerLengthChanged(mode)
                    if (!isAskingActive) {
                        isComposerVisible = true
                        shouldFocusInput = true
                    }
                }
            )

            AnimatedVisibility(visible = !isAskingActive) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        tonalElevation = 3.dp,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(26.dp))
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(26.dp)
                            )
                            .clickable {
                                isComposerVisible = true
                                shouldFocusInput = true
                            }
                            .testTag("open_ask_bar_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(19.dp)
                            )
                            Text(
                                text = stringResource(R.string.ask_question_button),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            if (!isAskingActive && messages.isNotEmpty() && !hasPendingTurn) {
                AdMobBannerBar(
                    applyNavigationBarsPadding = false,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            AnimatedVisibility(visible = isAskingActive) {
                LaunchedEffect(isAskingActive, shouldFocusInput) {
                    if (isAskingActive && shouldFocusInput) {
                        delay(60L)
                        runCatching { inputFocusRequester.requestFocus() }
                        shouldFocusInput = false
                    }
                }
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Attached Image Preview Chip above Input Bar
                    if (selectedImageUri != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                tonalElevation = 1.dp,
                                modifier = Modifier
                                    .widthIn(max = 720.dp)
                                    .fillMaxWidth()
                                    .border(
                                        width = 1.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant,
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .testTag("attached_image_preview_card")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    val previewRequest = remember(selectedImageUri, context) {
                                        ImageRequest.Builder(context)
                                            .data(selectedImageUri)
                                            .size(160)
                                            .build()
                                    }
                                    AsyncImage(
                                        model = previewRequest,
                                        contentDescription = stringResource(R.string.image_attached_hint),
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(52.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.surfaceVariant)
                                    )
                                    Text(
                                        text = stringResource(R.string.image_attached_hint),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = { selectedImageUri = null },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("remove_attached_image_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = stringResource(R.string.remove_image_description),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Bottom ChatGPT-style Input Bar
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(26.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 2.dp,
                            modifier = Modifier
                                .widthIn(max = 720.dp)
                                .fillMaxWidth()
                                .border(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(26.dp)
                                )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 6.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                IconButton(
                                    onClick = {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .padding(bottom = 2.dp)
                                        .testTag("add_image_button")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (selectedImageUri != null) {
                                                    MaterialTheme.colorScheme.primaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
                                                }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Add,
                                            contentDescription = stringResource(R.string.add_image_description),
                                            tint = if (selectedImageUri != null) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            modifier = Modifier.size(21.dp)
                                        )
                                    }
                                }

                                IconButton(
                                    onClick = {
                                        speechRecognizerLauncher.launch(android.Manifest.permission.RECORD_AUDIO)
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .padding(bottom = 2.dp)
                                        .testTag("voice_input_button")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isListening) {
                                                    MaterialTheme.colorScheme.errorContainer
                                                } else {
                                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
                                                }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Mic,
                                            contentDescription = "Voice input microphone",
                                            tint = if (isListening) {
                                                MaterialTheme.colorScheme.onErrorContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                            modifier = Modifier.size(21.dp)
                                        )
                                    }
                                }

                                TextField(
                                    value = inputText,
                                    onValueChange = { inputText = it },
                                    placeholder = {
                                        Text(
                                            text = localizedInputPlaceholder(appLanguage),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    },
                                    maxLines = 5,
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.Sentences,
                                        imeAction = ImeAction.Send
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onSend = {
                                            val canSend = inputText.isNotBlank() || selectedImageUri != null
                                            if (canSend) {
                                                val prompt = inputText
                                                val imageToSend = selectedImageUri
                                                inputText = ""
                                                selectedImageUri = null
                                                isComposerVisible = false
                                                onSendMessage(prompt, imageToSend)
                                            }
                                        }
                                    ),
                                    colors = TextFieldDefaults.colors(
                                        focusedContainerColor = Color.Transparent,
                                        unfocusedContainerColor = Color.Transparent,
                                        focusedIndicatorColor = Color.Transparent,
                                        unfocusedIndicatorColor = Color.Transparent
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .focusRequester(inputFocusRequester)
                                        .testTag("chat_input_field")
                                )

                                Spacer(modifier = Modifier.width(4.dp))

                                val canSend = inputText.isNotBlank() || selectedImageUri != null
                                if (!canSend) {
                                    IconButton(
                                        onClick = { isComposerVisible = false },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .padding(bottom = 2.dp)
                                            .testTag("hide_search_bar_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = stringResource(R.string.hide_search_bar_description),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                } else {
                                    IconButton(
                                        onClick = {
                                            val prompt = inputText
                                            val imageToSend = selectedImageUri
                                            inputText = ""
                                            selectedImageUri = null
                                            isComposerVisible = false
                                            onSendMessage(prompt, imageToSend)
                                        },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .padding(bottom = 2.dp)
                                            .testTag("send_message_button")
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Send,
                                                contentDescription = "Send message",
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.size(19.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WelcomeEmptyState(
    onSuggestionClicked: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 8.dp)
                .testTag("home_mosque_hero_banner"),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.Black.copy(alpha = 0.52f),
                modifier = Modifier.border(
                    width = 1.dp,
                    color = Color.White.copy(alpha = 0.28f),
                    shape = RoundedCornerShape(20.dp)
                )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    NoorGeometricMark(size = 15.dp)
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "As-salamu alaykum",
                style = MaterialTheme.typography.headlineLarge.copy(fontWeight = FontWeight.Bold),
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Your intelligent Islamic companion for Quran, Hadith, Namaz & Duas",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.90f),
                textAlign = TextAlign.Center
            )
        }

        Spacer(modifier = Modifier.height(22.dp))

        val suggestions = listOf(
            "Explain Surah Al-Fatihah and its core lessons",
            "What are the profound benefits of Ayatul Kursi?",
            "Step-by-step guide on how to perform Wudu",
            "Powerful Dua for seeking patience and inner peace"
        )

        Column(
            modifier = Modifier
                .widthIn(max = 600.dp)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            suggestions.forEach { suggestion ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.Black.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSuggestionClicked(suggestion) }
                        .testTag("suggestion_chip_${suggestion.take(10).hashCode()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                            modifier = Modifier.size(28.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Search,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                        Text(
                            text = suggestion,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                            color = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun UserMessageBubble(
    text: String,
    imageUri: Uri? = null
) {
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.CenterEnd
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = 18.dp,
                bottomEnd = 4.dp
            ),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            modifier = Modifier.widthIn(max = 520.dp)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (imageUri != null) {
                    val context = LocalContext.current
                    val bubbleImageRequest = remember(imageUri, context) {
                        ImageRequest.Builder(context)
                            .data(imageUri)
                            .size(800)
                            .build()
                    }
                    AsyncImage(
                        model = bubbleImageRequest,
                        contentDescription = "Attached user image",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                    )
                }
                if (text.isNotBlank()) {
                    Text(
                        text = text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 2.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AssistantMessageBlock(
    content: String,
    sources: List<WebSource>,
    searchEntryPointHtml: String?,
    videos: List<com.example.data.model.VideoRecommendation>,
    isSearchingVideos: Boolean,
    isStreaming: Boolean,
    showRegenerate: Boolean,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onRegenerate: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(bottom = 8.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center
            ) {
                NoorGeometricMark(size = 16.dp)
            }
            Text(
                text = "Deen Sathi",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            if (isStreaming) {
                CircularProgressIndicator(
                    modifier = Modifier.size(13.dp),
                    strokeWidth = 1.8.dp,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        MarkdownMessageText(markdown = content)

        GroundedSourcesSection(
            sources = sources,
            searchEntryPointHtml = searchEntryPointHtml
        )

        WatchAndLearnSection(
            videos = videos,
            isLoading = isSearchingVideos
        )

        if (!isStreaming) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                MessageActionChip(
                    icon = Icons.Outlined.ContentCopy,
                    label = stringResource(R.string.action_copy),
                    tag = "copy_answer_button",
                    onClick = onCopy
                )
                MessageActionChip(
                    icon = Icons.Outlined.Share,
                    label = stringResource(R.string.action_share),
                    tag = "share_answer_button",
                    onClick = onShare
                )
                if (showRegenerate) {
                    MessageActionChip(
                        icon = Icons.Outlined.Refresh,
                        label = stringResource(R.string.action_regenerate),
                        tag = "regenerate_answer_button",
                        onClick = onRegenerate
                    )
                }
            }
        }
    }
}

@Composable
private fun MessageActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(16.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AnswerLengthSelectorBar(
    selectedMode: AnswerLengthMode,
    enabled: Boolean,
    onModeSelected: (AnswerLengthMode) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
            modifier = Modifier.border(
                width = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                shape = RoundedCornerShape(12.dp)
            )
        ) {
            Text(
                text = "${stringResource(R.string.answer_length_label)}: ${selectedMode.label} · ${selectedMode.hint}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .padding(horizontal = 10.dp, vertical = 3.dp)
                    .testTag("answer_length_hint_caption")
            )
        }

        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.90f),
            tonalElevation = 2.dp,
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(24.dp)
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnswerLengthMode.entries.forEach { mode ->
                    val isSelected = mode == selectedMode
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            Color.Transparent
                        },
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(20.dp))
                            .semantics {
                                selected = isSelected
                                contentDescription = "${mode.label}: ${mode.hint}"
                            }
                            .clickable(enabled = enabled) { onModeSelected(mode) }
                            .testTag("answer_length_${mode.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                ),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun localizedInputPlaceholder(language: AppLanguage): String = when (language) {
    AppLanguage.HINDI -> "कोई भी सवाल पूछें (इस्लाम, विज्ञान, गणित, रोज़मर्रा)…"
    AppLanguage.HINGLISH -> "Koi bhi sawal poochein (Islam, science, math, daily life)…"
    AppLanguage.URDU -> "کوئی بھی سوال پوچھیں (اسلام، سائنس، ریاضی، روزمرہ زندگی)…"
    AppLanguage.ARABIC -> "اسأل أي سؤال (الإسلام، العلوم، الرياضيات، الحياة اليومية)…"
    else -> stringResource(R.string.input_placeholder)
}
