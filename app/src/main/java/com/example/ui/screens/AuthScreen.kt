package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.repository.AuthSecurityPolicy
import com.example.data.repository.PreferencesRepository
import com.example.data.repository.attemptAutoSignIn
import com.example.data.repository.onGoogleSignInClicked
import com.example.ui.components.GoogleProviderIcon
import com.example.ui.components.NoorGeometricMark
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
    onContinueAsGuest: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val preferencesRepository = remember(context) { PreferencesRepository(context.applicationContext) }

    var ageInput by remember { mutableStateOf("") }
    var isGoogleLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var activeLegalDoc by remember { mutableStateOf<LegalDocumentType?>(null) }

    fun requireValidAge(): Int? {
        val result = AuthSecurityPolicy.validateAge(ageInput)
        if (result.errorMessage != null) {
            errorMessage = result.errorMessage
            return null
        }
        return result.age
    }

    fun handleAuthCompleted(validatedAge: Int?) {
        if (validatedAge != null) {
            scope.launch { preferencesRepository.setUserAge(validatedAge) }
        }
        onAuthSuccess()
    }

    if (activeLegalDoc != null) {
        LegalDocumentDialog(
            documentType = activeLegalDoc!!,
            onDismiss = { activeLegalDoc = null }
        )
    }

    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser != null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = onAuthSuccess,
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val mosqueBackdropRequest = remember(context) {
        ImageRequest.Builder(context)
            .data(R.drawable.img_home_mosque)
            .size(1080, 1920)
            .crossfade(false)
            .build()
    }
    val emblemRequest = remember(context) {
        ImageRequest.Builder(context)
            .data(R.drawable.img_ds_hero)
            .size(192)
            .crossfade(false)
            .build()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0D1412)),
        contentAlignment = Alignment.Center
    ) {
        val authOverlayBrush = remember {
            Brush.verticalGradient(
                colors = listOf(
                    Color.Black.copy(alpha = 0.45f),
                    Color.Black.copy(alpha = 0.54f),
                    Color.Black.copy(alpha = 0.84f)
                )
            )
        }
        AsyncImage(
            model = mosqueBackdropRequest,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(authOverlayBrush)
        )

        Column(
            modifier = Modifier
                .safeDrawingPadding()
                .padding(horizontal = 24.dp)
                .widthIn(max = 440.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .size(72.dp)
                    .border(
                        width = 2.dp,
                        color = Color.White.copy(alpha = 0.8f),
                        shape = CircleShape
                    )
                    .testTag("auth_mosque_hero_banner")
            ) {
                AsyncImage(
                    model = emblemRequest,
                    contentDescription = "Deen Sathi Logo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NoorGeometricMark(size = 18.dp)
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = stringResource(R.string.tagline),
                style = MaterialTheme.typography.labelLarge,
                color = Color.White.copy(alpha = 0.90f),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(R.string.sign_in_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.82f),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(22.dp))

            if (errorMessage != null) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color(0xFF2B1418).copy(alpha = 0.92f),
                    border = BorderStroke(1.dp, Color(0xFFFCA5A5).copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                        .testTag("auth_error_banner")
                ) {
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFCA5A5),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color(0xFF111317).copy(alpha = 0.86f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    OutlinedTextField(
                        value = ageInput,
                        onValueChange = { input ->
                            ageInput = input.filter { it.isDigit() }.take(3)
                            errorMessage = null
                        },
                        label = { Text(stringResource(R.string.age_input_label)) },
                        placeholder = { Text(stringResource(R.string.age_input_placeholder)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Cake,
                                contentDescription = null,
                                tint = Color.White.copy(alpha = 0.72f),
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        singleLine = true,
                        enabled = !isGoogleLoading,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(18.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            disabledTextColor = Color.White.copy(alpha = 0.6f),
                            focusedContainerColor = Color(0xFF1A1D23),
                            unfocusedContainerColor = Color(0xFF1A1D23),
                            disabledContainerColor = Color(0xFF1A1D23).copy(alpha = 0.6f),
                            focusedBorderColor = Color(0xFF10A37F),
                            unfocusedBorderColor = Color.White.copy(alpha = 0.18f),
                            focusedLabelColor = Color(0xFF6EE7B7),
                            unfocusedLabelColor = Color.White.copy(alpha = 0.70f),
                            focusedPlaceholderColor = Color.White.copy(alpha = 0.45f),
                            unfocusedPlaceholderColor = Color.White.copy(alpha = 0.45f),
                            cursorColor = Color(0xFF10A37F)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("auth_age_input")
                    )

                    ChatGptAuthButton(
                        text = stringResource(R.string.continue_with_google),
                        isLoading = isGoogleLoading,
                        enabled = !isGoogleLoading,
                        containerColor = Color(0xFF20232A),
                        borderColor = Color.White.copy(alpha = 0.22f),
                        testTag = "google_sign_in_button",
                        icon = { GoogleProviderIcon() },
                        onClick = {
                            val validatedAge = requireValidAge() ?: return@ChatGptAuthButton
                            errorMessage = null
                            isGoogleLoading = true
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                pendingLink = null,
                                onAuthSuccess = {
                                    isGoogleLoading = false
                                    handleAuthCompleted(validatedAge)
                                },
                                onAuthError = { msg ->
                                    isGoogleLoading = false
                                    errorMessage = msg
                                },
                                scope = scope,
                                onAuthCancelled = {
                                    isGoogleLoading = false
                                }
                            )
                        }
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    ChatGptAuthButton(
                        text = "Continue without login",
                        isLoading = false,
                        enabled = !isGoogleLoading,
                        containerColor = Color(0xFF13221B),
                        borderColor = Color(0xFF10A37F).copy(alpha = 0.5f),
                        testTag = "continue_as_guest_button",
                        icon = {
                            Icon(
                                imageVector = androidx.compose.material.icons.Icons.Outlined.ChatBubbleOutline,
                                contentDescription = null,
                                tint = Color(0xFF6EE7B7),
                                modifier = Modifier.size(20.dp)
                            )
                        },
                        onClick = {
                            val validatedAge = requireValidAge() ?: return@ChatGptAuthButton
                            errorMessage = null
                            scope.launch { preferencesRepository.setUserAge(validatedAge) }
                            onContinueAsGuest()
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(R.string.auth_legal_caption),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.70f),
                    textAlign = TextAlign.Center
                )
                Row(
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    TextButton(
                        onClick = { activeLegalDoc = LegalDocumentType.TERMS_AND_CONDITIONS },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("auth_terms_conditions_link")
                    ) {
                        Text(
                            text = stringResource(R.string.terms_of_service_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.92f)
                        )
                    }
                    Text(
                        text = "|",
                        color = Color.White.copy(alpha = 0.45f)
                    )
                    TextButton(
                        onClick = { activeLegalDoc = LegalDocumentType.PRIVACY_POLICY },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("auth_privacy_policy_link")
                    ) {
                        Text(
                            text = stringResource(R.string.nav_privacy_policy),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White.copy(alpha = 0.92f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatGptAuthButton(
    text: String,
    isLoading: Boolean,
    enabled: Boolean,
    containerColor: Color,
    borderColor: Color,
    testTag: String,
    icon: @Composable () -> Unit,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(26.dp),
        border = BorderStroke(1.dp, borderColor),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = Color.White,
            disabledContainerColor = containerColor.copy(alpha = 0.55f),
            disabledContentColor = Color.White.copy(alpha = 0.65f)
        ),
        contentPadding = PaddingValues(horizontal = 18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(50.dp)
            .testTag(testTag)
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                color = Color.White,
                strokeWidth = 2.dp
            )
        } else {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Box(modifier = Modifier.align(Alignment.CenterStart)) {
                    icon()
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                    color = Color.White
                )
            }
        }
    }
}
