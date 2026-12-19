package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.model.AnswerLengthMode
import com.example.data.model.ThemePreference
import com.example.data.repository.ChatRepository
import com.example.data.repository.IslamicAiRepository
import com.example.data.repository.PreferencesRepository
import com.example.data.repository.UserPreferences
import com.example.data.repository.YouTubeSearchRepository
import com.example.data.repository.authStateFlow
import com.example.data.repository.deleteCurrentUserAccount
import com.example.data.repository.signOutUser
import com.example.firebase.configureAppCheck
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.MainAppScaffold
import com.example.ui.theme.NoorAiTheme
import com.example.ui.viewmodel.ChatViewModel
import com.google.android.gms.ads.MobileAds
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.persistentCacheSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before UI, ViewModels, or Firebase ops
        configureAppCheck(this, intent)

        // Initialize Google Mobile Ads SDK on a background thread so cold start stays fast
        val appContext = applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            runCatching {
                MobileAds.initialize(appContext) {}
            }
        }

        enableEdgeToEdge()
        setContent {
            DeenSathiRoot()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        configureAppCheck(this, intent)
    }
}

private object FirestoreProvider {
    @Volatile
    private var initializedDb: FirebaseFirestore? = null

    fun get(context: android.content.Context): FirebaseFirestore {
        initializedDb?.let { return it }
        return synchronized(this) {
            initializedDb ?: run {
                val databaseId = context.applicationContext.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                runCatching {
                    db.firestoreSettings = firestoreSettings {
                        setLocalCacheSettings(
                            persistentCacheSettings {
                                setSizeBytes(50L * 1024L * 1024L)
                            }
                        )
                    }
                }
                initializedDb = db
                db
            }
        }
    }
}

@Composable
fun DeenSathiRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val preferencesRepository = remember(context) {
        PreferencesRepository(context.applicationContext)
    }
    val aiRepository = remember { IslamicAiRepository() }
    val userPrefs by preferencesRepository.userPreferences
        .collectAsStateWithLifecycle(initialValue = UserPreferences())
    val themePreference = userPrefs.themePreference
    var pendingLengthMode by remember { mutableStateOf<AnswerLengthMode?>(null) }
    LaunchedEffect(userPrefs.answerLengthMode) {
        if (pendingLengthMode == userPrefs.answerLengthMode) {
            pendingLengthMode = null
        }
    }
    val answerLengthMode = pendingLengthMode ?: userPrefs.answerLengthMode
    val appLanguage = userPrefs.appLanguage

    // Prewarm Firestore persistent cache off the main thread during startup;
    // Firebase.ai models remain strictly lazy until first inference.
    LaunchedEffect(context) {
        withContext(Dispatchers.IO) {
            FirestoreProvider.get(context.applicationContext)
        }
    }

    val useDarkTheme = when (themePreference) {
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
    }

    NoorAiTheme(darkTheme = useDarkTheme) {
        val auth = remember { Firebase.auth }
        val currentUser by auth.authStateFlow()
            .collectAsStateWithLifecycle(initialValue = auth.currentUser)
        val user = currentUser
        val userPrefs by preferencesRepository.userPreferences
            .collectAsStateWithLifecycle(initialValue = UserPreferences())

        val isGuest = userPrefs.isGuestMode && user == null

        LaunchedEffect(user, userPrefs.isGuestMode) {
            if (user != null && userPrefs.isGuestMode) {
                preferencesRepository.clearGuestState()
            }
        }

        val uid = user?.uid ?: if (isGuest) "guest_local_user" else null

        if (uid == null) {
            AuthScreen(
                onAuthSuccess = { /* AuthStateListener updates currentUser reactively */ },
                onContinueAsGuest = {
                    scope.launch { preferencesRepository.setGuestMode(true) }
                }
            )
        } else {
            val credentialManager = remember(context) { CredentialManager.create(context) }

            key(uid) {
                val chatViewModel: ChatViewModel = viewModel(
                    key = uid,
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY]) {
                                "APPLICATION_KEY missing from CreationExtras"
                            }
                            ChatViewModel(
                                chatRepository = ChatRepository(
                                    dbProvider = { FirestoreProvider.get(app.applicationContext) }
                                ),
                                aiRepository = aiRepository,
                                youTubeRepository = YouTubeSearchRepository(app.applicationContext.cacheDir),
                                currentUserId = uid,
                                appContext = app.applicationContext
                            )
                        }
                    }
                )

                val linkedProviders = user?.providerData
                    ?.map { it.providerId }
                    ?.filter { it != "firebase" }
                    .orEmpty()

                MainAppScaffold(
                    viewModel = chatViewModel,
                    userEmail = user?.email,
                    userPhone = user?.phoneNumber,
                    userName = if (isGuest) "Guest User (5 free limit)" else user?.displayName,
                    linkedProviderIds = linkedProviders,
                    themePreference = themePreference,
                    onThemeChanged = { pref ->
                        scope.launch { preferencesRepository.setThemePreference(pref) }
                    },
                    answerLengthMode = answerLengthMode,
                    onAnswerLengthChanged = { mode ->
                        pendingLengthMode = mode
                        scope.launch { preferencesRepository.setAnswerLengthMode(mode) }
                    },
                    appLanguage = appLanguage,
                    onLanguageChanged = { language ->
                        scope.launch { preferencesRepository.setAppLanguage(language) }
                    },
                    onSignOut = {
                        scope.launch {
                            preferencesRepository.clearGuestState()
                            preferencesRepository.clearUserAge()
                        }
                        signOutUser(
                            credentialManager = credentialManager,
                            scope = scope
                        )
                    },
                    onDeleteAccount = { onError ->
                        scope.launch {
                            if (isGuest) {
                                preferencesRepository.clearGuestState()
                                preferencesRepository.clearUserAge()
                                chatViewModel.deleteAllUserData()
                            } else {
                                val result = deleteCurrentUserAccount(
                                    context = context,
                                    credentialManager = credentialManager,
                                    deleteUserData = { chatViewModel.deleteAllUserData() }
                                )
                                if (result.isSuccess) {
                                    preferencesRepository.clearUserAge()
                                } else if (result.isFailure) {
                                    onError(
                                        result.exceptionOrNull()?.localizedMessage
                                            ?: "Failed to delete account."
                                    )
                                }
                            }
                        }
                    },
                    onDismissGuestLimitDialog = chatViewModel::dismissGuestLimitDialog,
                    onRequireLogin = {
                        scope.launch { preferencesRepository.clearGuestState() }
                    }
                )
            }
        }
    }
}
