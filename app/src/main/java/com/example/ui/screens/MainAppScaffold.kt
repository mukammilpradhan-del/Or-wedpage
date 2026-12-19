package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.OndemandVideo
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.model.AnswerLengthMode
import com.example.data.model.AppLanguage
import com.example.data.model.Conversation
import com.example.data.model.ThemePreference
import com.example.data.model.UiState
import com.example.ui.components.AdMobBannerBar
import com.example.ui.components.LanguagePickerDialog
import com.example.ui.components.NoorGeometricMark
import com.example.ui.viewmodel.ChatViewModel
import kotlinx.coroutines.launch

enum class AppDestination(val route: String, val labelRes: Int) {
    CHAT("chat", R.string.app_name),
    DAILY_VIDEOS("daily_videos", R.string.nav_daily_videos),
    CHAT_HISTORY("chat_history", R.string.nav_chat_history),
    QURAN_HADITH("quran_hadith", R.string.nav_quran_hadith),
    ISLAMIC_DUAS("islamic_duas", R.string.nav_islamic_duas),
    SETTINGS("settings", R.string.nav_settings),
    ABOUT_US("about_us", R.string.nav_about_us),
    PRIVACY_POLICY("privacy_policy", R.string.nav_privacy_policy),
    TERMS_CONDITIONS("terms_conditions", R.string.nav_terms_conditions)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppScaffold(
    viewModel: ChatViewModel,
    userEmail: String?,
    userPhone: String?,
    userName: String?,
    linkedProviderIds: List<String>,
    themePreference: ThemePreference,
    onThemeChanged: (ThemePreference) -> Unit,
    answerLengthMode: AnswerLengthMode,
    onAnswerLengthChanged: (AnswerLengthMode) -> Unit,
    appLanguage: AppLanguage,
    onLanguageChanged: (AppLanguage) -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: (onError: (String) -> Unit) -> Unit,
    onDismissGuestLimitDialog: () -> Unit,
    onRequireLogin: () -> Unit
) {
    var currentDestination by rememberSaveable { mutableStateOf(AppDestination.CHAT) }
    var showLanguageDialog by rememberSaveable { mutableStateOf(false) }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    if (showLanguageDialog) {
        LanguagePickerDialog(
            selectedLanguage = appLanguage,
            onLanguageSelected = onLanguageChanged,
            onDismiss = { showLanguageDialog = false }
        )
    }

    val isEmptyChatHome by viewModel.isEmptyHomeState.collectAsStateWithLifecycle()
    val isEmptyHome = currentDestination == AppDestination.CHAT && isEmptyChatHome

    BackHandler(enabled = currentDestination != AppDestination.CHAT) {
        currentDestination = AppDestination.CHAT
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpandedLayout = maxWidth >= 840.dp

        val drawerContent: @Composable () -> Unit = {
            DrawerMenuHost(
                viewModel = viewModel,
                currentDestination = currentDestination,
                onNewChat = {
                    viewModel.startNewChat()
                    currentDestination = AppDestination.CHAT
                    if (!isExpandedLayout) scope.launch { drawerState.close() }
                },
                onNavigate = { dest ->
                    currentDestination = dest
                    if (!isExpandedLayout) scope.launch { drawerState.close() }
                },
                onSelectConversation = { convId ->
                    viewModel.selectConversation(convId)
                    currentDestination = AppDestination.CHAT
                    if (!isExpandedLayout) scope.launch { drawerState.close() }
                }
            )
        }

        val mainScaffold: @Composable () -> Unit = {
            Box(modifier = Modifier.fillMaxSize()) {
                MosqueScaffoldBackdrop(isEmptyHome = isEmptyHome)

                Scaffold(
                    containerColor = Color.Transparent,
                    topBar = {
                        CenterAlignedTopAppBar(
                            colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                                containerColor = Color.Transparent,
                                titleContentColor = if (isEmptyHome) Color.White else MaterialTheme.colorScheme.onBackground,
                                navigationIconContentColor = if (isEmptyHome) Color.White else MaterialTheme.colorScheme.onBackground,
                                actionIconContentColor = if (isEmptyHome) Color.White else MaterialTheme.colorScheme.onBackground
                            ),
                            navigationIcon = {
                                if (!isExpandedLayout) {
                                    IconButton(
                                        onClick = { scope.launch { drawerState.open() } },
                                        modifier = Modifier.testTag("open_drawer_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Menu,
                                            contentDescription = "Open navigation menu"
                                        )
                                    }
                                }
                            },
                            title = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    if (currentDestination == AppDestination.CHAT) {
                                        NoorGeometricMark(size = 20.dp)
                                    }
                                    Text(
                                        text = stringResource(currentDestination.labelRes),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                                    )
                                }
                            },
                            actions = {
                                Surface(
                                    onClick = { currentDestination = AppDestination.DAILY_VIDEOS },
                                    shape = RoundedCornerShape(18.dp),
                                    color = if (isEmptyHome) {
                                        Color.Black.copy(alpha = 0.44f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.90f)
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("top_view_videos_button")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Visibility,
                                            contentDescription = "View Daily Videos",
                                            tint = if (isEmptyHome) Color.White else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = "View",
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (isEmptyHome) Color.White else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(18.dp),
                                    color = if (isEmptyHome) {
                                        Color.Black.copy(alpha = 0.44f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.90f)
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(18.dp))
                                        .clickable { showLanguageDialog = true }
                                        .testTag("top_language_button")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Translate,
                                            contentDescription = stringResource(R.string.choose_language_title),
                                            tint = if (isEmptyHome) Color.White else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = appLanguage.shortCode,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (isEmptyHome) Color.White else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        viewModel.startNewChat()
                                        currentDestination = AppDestination.CHAT
                                    },
                                    modifier = Modifier.testTag("top_new_chat_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.AddComment,
                                        contentDescription = stringResource(R.string.nav_new_chat)
                                    )
                                }
                            }
                        )
                    },
                    bottomBar = {
                        val showScaffoldBanner = currentDestination in setOf(
                            AppDestination.DAILY_VIDEOS,
                            AppDestination.CHAT_HISTORY,
                            AppDestination.SETTINGS,
                            AppDestination.ABOUT_US
                        )
                        if (showScaffoldBanner) {
                            AdMobBannerBar()
                        }
                    }
                ) { innerPadding ->
                    val contentModifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)

                    when (currentDestination) {
                        AppDestination.CHAT -> {
                            ChatDestinationContent(
                                viewModel = viewModel,
                                answerLengthMode = answerLengthMode,
                                onAnswerLengthChanged = onAnswerLengthChanged,
                                appLanguage = appLanguage,
                                onDismissGuestLimitDialog = onDismissGuestLimitDialog,
                                onRequireLogin = onRequireLogin,
                                modifier = contentModifier
                            )
                        }

                        AppDestination.DAILY_VIDEOS -> {
                            DailyVideosScreen(
                                userEmail = userEmail,
                                modifier = contentModifier
                            )
                        }

                        AppDestination.CHAT_HISTORY -> {
                            val conversationsState by viewModel.conversationsState.collectAsStateWithLifecycle()
                            ChatHistoryScreen(
                                conversationsState = conversationsState,
                                onOpenConversation = { convId ->
                                    viewModel.selectConversation(convId)
                                    currentDestination = AppDestination.CHAT
                                },
                                onDeleteConversation = { convId ->
                                    viewModel.deleteConversation(convId)
                                },
                                onStartNewChat = {
                                    viewModel.startNewChat()
                                    currentDestination = AppDestination.CHAT
                                },
                                modifier = contentModifier
                            )
                        }

                        AppDestination.QURAN_HADITH -> {
                            QuranHadithScreen(
                                onAskAboutEntry = { prompt ->
                                    viewModel.setPrefillAndStartNewChat(prompt)
                                    currentDestination = AppDestination.CHAT
                                },
                                modifier = contentModifier
                            )
                        }

                        AppDestination.ISLAMIC_DUAS -> {
                            IslamicDuasScreen(
                                onAskAboutDua = { prompt ->
                                    viewModel.setPrefillAndStartNewChat(prompt)
                                    currentDestination = AppDestination.CHAT
                                },
                                modifier = contentModifier
                            )
                        }

                        AppDestination.SETTINGS -> {
                            SettingsScreen(
                                userEmail = userEmail,
                                userPhone = userPhone,
                                userName = userName,
                                linkedProviderIds = linkedProviderIds,
                                themePreference = themePreference,
                                onThemeChanged = onThemeChanged,
                                appLanguage = appLanguage,
                                onOpenLanguagePicker = { showLanguageDialog = true },
                                onOpenPrivacyPolicy = { currentDestination = AppDestination.PRIVACY_POLICY },
                                onOpenTermsConditions = { currentDestination = AppDestination.TERMS_CONDITIONS },
                                onSignOut = onSignOut,
                                onDeleteAccount = onDeleteAccount,
                                modifier = contentModifier
                            )
                        }

                        AppDestination.ABOUT_US -> {
                            AboutUsScreen(modifier = contentModifier)
                        }

                        AppDestination.PRIVACY_POLICY -> {
                            PrivacyPolicyScreen(modifier = contentModifier)
                        }

                        AppDestination.TERMS_CONDITIONS -> {
                            TermsConditionsScreen(modifier = contentModifier)
                        }
                    }
                }
            }
        }

        if (isExpandedLayout) {
            PermanentNavigationDrawer(
                drawerContent = {
                    PermanentDrawerSheet(
                        drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.width(290.dp)
                    ) {
                        drawerContent()
                    }
                },
                content = mainScaffold
            )
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        drawerContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.width(300.dp)
                    ) {
                        drawerContent()
                    }
                },
                content = mainScaffold
            )
        }
    }
}

@Composable
private fun MosqueScaffoldBackdrop(isEmptyHome: Boolean) {
    val context = LocalContext.current
    val backgroundColor = MaterialTheme.colorScheme.background
    val mosqueBackdropRequest = remember(context) {
        ImageRequest.Builder(context)
            .data(R.drawable.img_home_mosque)
            .size(1080, 1920)
            .crossfade(false)
            .build()
    }
    val emptyHomeBrush = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color.Black.copy(alpha = 0.36f),
                Color.Black.copy(alpha = 0.30f),
                Color.Black.copy(alpha = 0.68f)
            )
        )
    }
    val activeContentBrush = remember(backgroundColor) {
        Brush.verticalGradient(
            colors = listOf(
                backgroundColor.copy(alpha = 0.78f),
                backgroundColor.copy(alpha = 0.86f)
            )
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isEmptyHome) Color(0xFF0D1412) else backgroundColor)
    ) {
        AsyncImage(
            model = mosqueBackdropRequest,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(if (isEmptyHome) emptyHomeBrush else activeContentBrush)
        )
    }
}

@Composable
private fun ChatDestinationContent(
    viewModel: ChatViewModel,
    answerLengthMode: AnswerLengthMode,
    onAnswerLengthChanged: (AnswerLengthMode) -> Unit,
    appLanguage: AppLanguage,
    onDismissGuestLimitDialog: () -> Unit,
    onRequireLogin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val streamingState by viewModel.streamingState.collectAsStateWithLifecycle()
    val prefillPrompt by viewModel.prefillPrompt.collectAsStateWithLifecycle()

    ChatScreen(
        messagesState = messagesState,
        streamingState = streamingState,
        answerLengthMode = answerLengthMode,
        onAnswerLengthChanged = onAnswerLengthChanged,
        appLanguage = appLanguage,
        prefillPrompt = prefillPrompt,
        onPrefillConsumed = viewModel::consumePrefillPrompt,
        onSendMessage = { prompt, imageUri ->
            viewModel.sendMessage(prompt, answerLengthMode, imageUri, appLanguage)
        },
        onStopGeneration = viewModel::stopGeneration,
        onRegenerateResponse = { msg ->
            viewModel.regenerateResponse(msg, answerLengthMode, appLanguage)
        },
        onRetryLastPrompt = {
            viewModel.retryLastPrompt(answerLengthMode, appLanguage)
        },
        onClearError = viewModel::clearError,
        onDismissGuestLimitDialog = onDismissGuestLimitDialog,
        onRequireLogin = onRequireLogin,
        modifier = modifier
    )
}

@Composable
private fun DrawerMenuHost(
    viewModel: ChatViewModel,
    currentDestination: AppDestination,
    onNewChat: () -> Unit,
    onNavigate: (AppDestination) -> Unit,
    onSelectConversation: (String) -> Unit
) {
    val conversationsState by viewModel.conversationsState.collectAsStateWithLifecycle()
    val activeConversationId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val recentConversations = remember(conversationsState) {
        (conversationsState as? UiState.Success)?.data.orEmpty().take(12)
    }
    DrawerMenuBody(
        currentDestination = currentDestination,
        activeConversationId = activeConversationId,
        recentConversations = recentConversations,
        onNewChat = onNewChat,
        onNavigate = onNavigate,
        onSelectConversation = onSelectConversation
    )
}

@Composable
private fun DrawerMenuBody(
    currentDestination: AppDestination,
    activeConversationId: String?,
    recentConversations: List<Conversation>,
    onNewChat: () -> Unit,
    onNavigate: (AppDestination) -> Unit,
    onSelectConversation: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            NoorGeometricMark(size = 24.dp)
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        DrawerItemRow(
            icon = Icons.Outlined.AddComment,
            label = stringResource(R.string.nav_new_chat),
            selected = currentDestination == AppDestination.CHAT && activeConversationId == null,
            tag = "drawer_new_chat",
            onClick = onNewChat
        )
        DrawerItemRow(
            icon = Icons.Outlined.History,
            label = stringResource(R.string.nav_chat_history),
            selected = currentDestination == AppDestination.CHAT_HISTORY,
            tag = "drawer_chat_history",
            onClick = { onNavigate(AppDestination.CHAT_HISTORY) }
        )
        DrawerItemRow(
            icon = Icons.AutoMirrored.Outlined.MenuBook,
            label = stringResource(R.string.nav_quran_hadith),
            selected = currentDestination == AppDestination.QURAN_HADITH,
            tag = "drawer_quran_hadith",
            onClick = { onNavigate(AppDestination.QURAN_HADITH) }
        )
        DrawerItemRow(
            icon = Icons.Outlined.AutoStories,
            label = stringResource(R.string.nav_islamic_duas),
            selected = currentDestination == AppDestination.ISLAMIC_DUAS,
            tag = "drawer_islamic_duas",
            onClick = { onNavigate(AppDestination.ISLAMIC_DUAS) }
        )
        DrawerItemRow(
            icon = Icons.Outlined.OndemandVideo,
            label = stringResource(R.string.nav_daily_videos),
            selected = currentDestination == AppDestination.DAILY_VIDEOS,
            tag = "drawer_daily_videos",
            onClick = { onNavigate(AppDestination.DAILY_VIDEOS) }
        )

        if (recentConversations.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Recent Chats",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
            )

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(
                    items = recentConversations,
                    key = { it.id },
                    contentType = { "recent_conv" }
                ) { conv ->
                    val isSelected = currentDestination == AppDestination.CHAT && activeConversationId == conv.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectConversation(conv.id) }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ChatBubbleOutline,
                            contentDescription = null,
                            tint = if (isSelected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = conv.title.ifBlank { "Untitled Chat" },
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            color = if (isSelected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        } else {
            Spacer(modifier = Modifier.weight(1f))
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(modifier = Modifier.height(6.dp))

        DrawerItemRow(
            icon = Icons.Outlined.Settings,
            label = stringResource(R.string.nav_settings),
            selected = currentDestination == AppDestination.SETTINGS,
            tag = "drawer_settings",
            onClick = { onNavigate(AppDestination.SETTINGS) }
        )
        DrawerItemRow(
            icon = Icons.Outlined.Info,
            label = stringResource(R.string.nav_about_us),
            selected = currentDestination == AppDestination.ABOUT_US,
            tag = "drawer_about_us",
            onClick = { onNavigate(AppDestination.ABOUT_US) }
        )
        DrawerItemRow(
            icon = Icons.Outlined.PrivacyTip,
            label = stringResource(R.string.nav_privacy_policy),
            selected = currentDestination == AppDestination.PRIVACY_POLICY,
            tag = "drawer_privacy_policy",
            onClick = { onNavigate(AppDestination.PRIVACY_POLICY) }
        )
        DrawerItemRow(
            icon = Icons.Outlined.Description,
            label = stringResource(R.string.nav_terms_conditions),
            selected = currentDestination == AppDestination.TERMS_CONDITIONS,
            tag = "drawer_terms_conditions",
            onClick = { onNavigate(AppDestination.TERMS_CONDITIONS) }
        )
    }
}

@Composable
private fun DrawerItemRow(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    NavigationDrawerItem(
        icon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp)
            )
        },
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                )
            )
        },
        selected = selected,
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        colors = NavigationDrawerItemDefaults.colors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
            selectedIconColor = MaterialTheme.colorScheme.primary,
            selectedTextColor = MaterialTheme.colorScheme.onPrimaryContainer
        ),
        modifier = Modifier
            .height(48.dp)
            .testTag(tag)
    )
}
