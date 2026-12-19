package com.example.ui.components

import android.os.SystemClock
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.repository.AuthSecurityPolicy
import com.example.data.repository.PendingAccountLink
import com.example.data.repository.linkEmailPasswordToCurrentUser
import com.example.data.repository.sendPasswordReset
import com.example.data.repository.sendPhoneOtp
import com.example.data.repository.signInWithEmail
import com.example.data.repository.signUpWithEmail
import com.example.data.repository.verifyPhoneOtpCode
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private val DarkDialogBg = Color(0xFF141619)
private val DarkFieldBg = Color(0xFF1D2026)
private val DarkBorder = Color.White.copy(alpha = 0.14f)
private val DarkTextPrimary = Color(0xFFF5F7FA)
private val DarkTextSecondary = Color(0xFFA7B0BC)
private val DarkAccent = Color(0xFF10A37F)

@Composable
fun EmailAuthModalDialog(
    isLinkingMode: Boolean = false,
    pendingLink: PendingAccountLink? = null,
    onDismiss: () -> Unit,
    onAuthSuccess: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var isSignUp by remember(isLinkingMode) { mutableStateOf(isLinkingMode) }
    var email by remember { mutableStateOf(pendingLink?.email.orEmpty()) }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = { if (!isLoading) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = DarkDialogBg,
            border = BorderStroke(1.dp, DarkBorder),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 440.dp)
                .testTag("email_auth_dialog")
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Email,
                        contentDescription = null,
                        tint = DarkAccent,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = when {
                            isLinkingMode -> stringResource(R.string.link_email_title)
                            isSignUp -> stringResource(R.string.create_account_title)
                            else -> stringResource(R.string.continue_with_email)
                        },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = DarkTextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { if (!isLoading) onDismiss() },
                        modifier = Modifier.testTag("email_auth_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.close),
                            tint = DarkTextSecondary
                        )
                    }
                }

                if (!isLinkingMode) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(DarkFieldBg)
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AuthModeTab(
                            label = stringResource(R.string.sign_in_tab),
                            selected = !isSignUp,
                            onClick = {
                                if (!isLoading) {
                                    isSignUp = false
                                    errorMessage = null
                                    infoMessage = null
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("email_mode_signin_tab")
                        )
                        AuthModeTab(
                            label = stringResource(R.string.create_account_tab),
                            selected = isSignUp,
                            onClick = {
                                if (!isLoading) {
                                    isSignUp = true
                                    errorMessage = null
                                    infoMessage = null
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("email_mode_signup_tab")
                        )
                    }
                }

                OutlinedTextField(
                    value = email,
                    onValueChange = {
                        email = it
                        errorMessage = null
                    },
                    label = { Text(stringResource(R.string.email_address_label)) },
                    placeholder = { Text("name@example.com") },
                    singleLine = true,
                    enabled = !isLoading,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    colors = darkOutlinedTextFieldColors(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("email_auth_email_input")
                )

                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        errorMessage = null
                    },
                    label = { Text(stringResource(R.string.password_label)) },
                    singleLine = true,
                    enabled = !isLoading,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = if (showPassword) "Hide password" else "Show password",
                                tint = DarkTextSecondary
                            )
                        }
                    },
                    colors = darkOutlinedTextFieldColors(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("email_auth_password_input")
                )

                if (isSignUp || isLinkingMode) {
                    OutlinedTextField(
                        value = confirmPassword,
                        onValueChange = {
                            confirmPassword = it
                            errorMessage = null
                        },
                        label = { Text(stringResource(R.string.confirm_password_label)) },
                        singleLine = true,
                        enabled = !isLoading,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        colors = darkOutlinedTextFieldColors(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("email_auth_confirm_password_input")
                    )
                    Text(
                        text = stringResource(R.string.password_requirements_hint),
                        style = MaterialTheme.typography.bodySmall,
                        color = DarkTextSecondary
                    )
                } else {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                        TextButton(
                            enabled = !isLoading,
                            onClick = {
                                errorMessage = null
                                infoMessage = null
                                isLoading = true
                                sendPasswordReset(
                                    email = email,
                                    onSuccess = { msg ->
                                        isLoading = false
                                        infoMessage = msg
                                    },
                                    onError = { err ->
                                        isLoading = false
                                        errorMessage = err
                                    },
                                    scope = scope
                                )
                            },
                            modifier = Modifier.testTag("forgot_password_button")
                        ) {
                            Text(
                                text = stringResource(R.string.forgot_password),
                                style = MaterialTheme.typography.labelMedium,
                                color = DarkAccent
                            )
                        }
                    }
                }

                if (infoMessage != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = DarkAccent.copy(alpha = 0.16f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = infoMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF6EE7B7),
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (errorMessage != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.16f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFFCA5A5),
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Button(
                    onClick = {
                        errorMessage = null
                        infoMessage = null
                        isLoading = true
                        when {
                            isLinkingMode -> linkEmailPasswordToCurrentUser(
                                email = email,
                                password = password,
                                confirmPassword = confirmPassword,
                                onSuccess = {
                                    isLoading = false
                                    onAuthSuccess()
                                },
                                onError = { err ->
                                    isLoading = false
                                    errorMessage = err
                                },
                                scope = scope
                            )
                            isSignUp -> signUpWithEmail(
                                email = email,
                                password = password,
                                confirmPassword = confirmPassword,
                                pendingLink = pendingLink,
                                onAuthSuccess = {
                                    isLoading = false
                                    onAuthSuccess()
                                },
                                onAuthError = { err ->
                                    isLoading = false
                                    errorMessage = err
                                },
                                scope = scope
                            )
                            else -> signInWithEmail(
                                email = email,
                                password = password,
                                pendingLink = pendingLink,
                                onAuthSuccess = {
                                    isLoading = false
                                    onAuthSuccess()
                                },
                                onAuthError = { err ->
                                    isLoading = false
                                    errorMessage = err
                                },
                                scope = scope
                            )
                        }
                    },
                    enabled = !isLoading,
                    shape = RoundedCornerShape(26.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = Color(0xFF0D0F12)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("email_auth_submit_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = Color(0xFF0D0F12),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text(
                            text = when {
                                isLinkingMode -> stringResource(R.string.link_email_action)
                                isSignUp -> stringResource(R.string.create_account_tab)
                                else -> stringResource(R.string.sign_in_tab)
                            },
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PhoneAuthModalDialog(
    isLinkingMode: Boolean = false,
    pendingLink: PendingAccountLink? = null,
    onDismiss: () -> Unit,
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var countryCode by remember { mutableStateOf("+91") }
    var phoneNumber by remember { mutableStateOf("") }
    var otpCode by remember { mutableStateOf("") }
    var verificationId by remember { mutableStateOf<String?>(null) }
    var resendToken by remember { mutableStateOf<PhoneAuthProvider.ForceResendingToken?>(null) }
    var otpIssuedAtElapsedMs by remember { mutableLongStateOf(0L) }
    var remainingSeconds by remember { mutableIntStateOf(0) }
    var failedAttempts by remember { mutableIntStateOf(0) }
    var lockoutUntilElapsedMs by remember { mutableLongStateOf(0L) }
    var lockoutRemainingSeconds by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var formattedTargetPhone by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(verificationId, otpIssuedAtElapsedMs, lockoutUntilElapsedMs) {
        while (verificationId != null || lockoutUntilElapsedMs > 0L) {
            val now = SystemClock.elapsedRealtime()
            if (verificationId != null && otpIssuedAtElapsedMs > 0L) {
                remainingSeconds = AuthSecurityPolicy.remainingOtpSeconds(otpIssuedAtElapsedMs, now)
            }
            if (lockoutUntilElapsedMs > 0L) {
                val remLock = ((lockoutUntilElapsedMs - now).coerceAtLeast(0L) / 1000L).toInt()
                lockoutRemainingSeconds = remLock
                if (remLock <= 0) {
                    lockoutUntilElapsedMs = 0L
                    failedAttempts = 0
                }
            }
            delay(500L)
        }
    }

    val isOtpStep = verificationId != null
    val isOtpExpired = isOtpStep && remainingSeconds <= 0
    val isLockedOut = lockoutRemainingSeconds > 0

    Dialog(
        onDismissRequest = { if (!isLoading) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = DarkDialogBg,
            border = BorderStroke(1.dp, DarkBorder),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .widthIn(max = 440.dp)
                .testTag("phone_auth_dialog")
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Phone,
                        contentDescription = null,
                        tint = DarkAccent,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = if (isLinkingMode) {
                            stringResource(R.string.link_phone_title)
                        } else {
                            stringResource(R.string.continue_with_phone)
                        },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = DarkTextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { if (!isLoading) onDismiss() },
                        modifier = Modifier.testTag("phone_auth_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Close,
                            contentDescription = stringResource(R.string.close),
                            tint = DarkTextSecondary
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = DarkAccent.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, DarkAccent.copy(alpha = 0.28f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.Shield,
                                contentDescription = null,
                                tint = DarkAccent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.phone_security_badge),
                                style = MaterialTheme.typography.labelSmall,
                                color = DarkTextPrimary
                            )
                        }
                        Text(
                            text = "Note: If OTP SMS is not received, ensure Phone Authentication is enabled in Firebase Console and SHA-1 is registered, or use Google / Email sign-in for instant access.",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = DarkTextSecondary
                        )
                    }
                }

                if (!isOtpStep) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = countryCode,
                            onValueChange = { input ->
                                val digits = input.filter { it.isDigit() }.take(4)
                                countryCode = if (digits.isEmpty()) "+" else "+$digits"
                                errorMessage = null
                            },
                            label = { Text(stringResource(R.string.country_code_label)) },
                            singleLine = true,
                            enabled = !isLoading,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            colors = darkOutlinedTextFieldColors(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .width(104.dp)
                                .testTag("country_code_input")
                        )
                        OutlinedTextField(
                            value = phoneNumber,
                            onValueChange = { input ->
                                phoneNumber = input.filter { it.isDigit() }.take(14)
                                errorMessage = null
                            },
                            label = { Text(stringResource(R.string.phone_number_label)) },
                            placeholder = { Text("9876543210") },
                            singleLine = true,
                            enabled = !isLoading,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            colors = darkOutlinedTextFieldColors(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("phone_number_input")
                        )
                    }

                    if (errorMessage != null) {
                        DarkErrorBanner(errorMessage.orEmpty())
                    }

                    Button(
                        onClick = {
                            if (isLockedOut) {
                                errorMessage = "Too many attempts. Wait ${lockoutRemainingSeconds}s before requesting a new OTP."
                                return@Button
                            }
                            val normalized = AuthSecurityPolicy.normalizePhoneNumber(countryCode, phoneNumber)
                            if (normalized == null) {
                                errorMessage = "Enter a valid country code and phone number."
                                return@Button
                            }
                            errorMessage = null
                            isLoading = true
                            formattedTargetPhone = normalized
                            sendPhoneOtp(
                                context = context,
                                e164Phone = normalized,
                                resendToken = null,
                                pendingLink = pendingLink,
                                onCodeSent = { verId, token, issuedAt ->
                                    isLoading = false
                                    verificationId = verId
                                    resendToken = token
                                    otpIssuedAtElapsedMs = issuedAt
                                    remainingSeconds = AuthSecurityPolicy.OTP_TIMEOUT_SECONDS.toInt()
                                    otpCode = ""
                                    failedAttempts = 0
                                },
                                onAutoVerified = {
                                    isLoading = false
                                    onAuthSuccess()
                                },
                                onError = { err ->
                                    isLoading = false
                                    errorMessage = err
                                },
                                scope = scope
                            )
                        },
                        enabled = !isLoading && !isLockedOut,
                        shape = RoundedCornerShape(26.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color(0xFF0D0F12)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("send_otp_button")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = Color(0xFF0D0F12),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.send_otp),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }
                } else {
                    val masked = AuthSecurityPolicy.maskPhoneNumber(formattedTargetPhone.orEmpty())
                    Text(
                        text = stringResource(R.string.otp_sent_to, masked),
                        style = MaterialTheme.typography.bodySmall,
                        color = DarkTextSecondary
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Timer,
                            contentDescription = null,
                            tint = when {
                                isOtpExpired -> Color(0xFFFCA5A5)
                                remainingSeconds <= 10 -> Color(0xFFFCD34D)
                                else -> DarkAccent
                            },
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (isOtpExpired) {
                                stringResource(R.string.otp_expired_message)
                            } else {
                                stringResource(R.string.otp_countdown_label, remainingSeconds)
                            },
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = when {
                                isOtpExpired -> Color(0xFFFCA5A5)
                                remainingSeconds <= 10 -> Color(0xFFFCD34D)
                                else -> DarkTextPrimary
                            },
                            modifier = Modifier.testTag("otp_countdown_text")
                        )
                    }

                    OutlinedTextField(
                        value = otpCode,
                        onValueChange = { input ->
                            otpCode = input.filter { it.isDigit() }.take(6)
                            errorMessage = null
                        },
                        label = { Text(stringResource(R.string.otp_input_label)) },
                        placeholder = { Text("123456") },
                        singleLine = true,
                        enabled = !isLoading && !isOtpExpired && !isLockedOut,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = DarkTextSecondary
                            )
                        },
                        colors = darkOutlinedTextFieldColors(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("otp_code_input")
                    )

                    if (failedAttempts > 0 && !isLockedOut) {
                        val remainingAttempts = (AuthSecurityPolicy.MAX_OTP_ATTEMPTS - failedAttempts).coerceAtLeast(0)
                        Text(
                            text = "Attempts remaining: $remainingAttempts",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFCD34D)
                        )
                    }

                    if (errorMessage != null) {
                        DarkErrorBanner(errorMessage.orEmpty())
                    }

                    Button(
                        onClick = {
                            val activeVerId = verificationId ?: return@Button
                            errorMessage = null
                            isLoading = true
                            verifyPhoneOtpCode(
                                verificationId = activeVerId,
                                smsCode = otpCode,
                                issuedAtElapsedMs = otpIssuedAtElapsedMs,
                                pendingLink = pendingLink,
                                onSuccess = {
                                    isLoading = false
                                    onAuthSuccess()
                                },
                                onError = { err ->
                                    isLoading = false
                                    failedAttempts += 1
                                    if (failedAttempts >= AuthSecurityPolicy.MAX_OTP_ATTEMPTS) {
                                        verificationId = null
                                        lockoutUntilElapsedMs = SystemClock.elapsedRealtime() +
                                            AuthSecurityPolicy.OTP_RESEND_LOCKOUT_SECONDS * 1000L
                                        lockoutRemainingSeconds = AuthSecurityPolicy.OTP_RESEND_LOCKOUT_SECONDS
                                        errorMessage = "Maximum OTP attempts reached. Wait ${AuthSecurityPolicy.OTP_RESEND_LOCKOUT_SECONDS}s before trying again."
                                    } else {
                                        errorMessage = err
                                    }
                                },
                                scope = scope
                            )
                        },
                        enabled = !isLoading && !isOtpExpired && !isLockedOut && otpCode.length == 6,
                        shape = RoundedCornerShape(26.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color(0xFF0D0F12)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("verify_otp_button")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = Color(0xFF0D0F12),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.verify_otp),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        TextButton(
                            enabled = !isLoading,
                            onClick = {
                                verificationId = null
                                otpCode = ""
                                errorMessage = null
                            },
                            modifier = Modifier.testTag("change_phone_button")
                        ) {
                            Text(
                                text = stringResource(R.string.change_number),
                                color = DarkTextSecondary
                            )
                        }

                        OutlinedButton(
                            enabled = !isLoading && isOtpExpired && !isLockedOut,
                            onClick = {
                                val target = formattedTargetPhone ?: return@OutlinedButton
                                errorMessage = null
                                isLoading = true
                                sendPhoneOtp(
                                    context = context,
                                    e164Phone = target,
                                    resendToken = resendToken,
                                    pendingLink = pendingLink,
                                    onCodeSent = { verId, token, issuedAt ->
                                        isLoading = false
                                        verificationId = verId
                                        resendToken = token
                                        otpIssuedAtElapsedMs = issuedAt
                                        remainingSeconds = AuthSecurityPolicy.OTP_TIMEOUT_SECONDS.toInt()
                                        otpCode = ""
                                        failedAttempts = 0
                                    },
                                    onAutoVerified = {
                                        isLoading = false
                                        onAuthSuccess()
                                    },
                                    onError = { err ->
                                        isLoading = false
                                        errorMessage = err
                                    },
                                    scope = scope
                                )
                            },
                            shape = RoundedCornerShape(20.dp),
                            border = BorderStroke(1.dp, DarkBorder),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = DarkTextPrimary,
                                disabledContentColor = DarkTextSecondary.copy(alpha = 0.45f)
                            ),
                            modifier = Modifier.testTag("resend_otp_button")
                        ) {
                            Text(stringResource(R.string.resend_otp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthModeTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Color(0xFF2B303A) else Color.Transparent)
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = if (selected) DarkTextPrimary else DarkTextSecondary,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun DarkErrorBanner(message: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.error.copy(alpha = 0.16f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = Color(0xFFFCA5A5),
            modifier = Modifier.padding(12.dp)
        )
    }
}

@Composable
private fun darkOutlinedTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = DarkTextPrimary,
    unfocusedTextColor = DarkTextPrimary,
    disabledTextColor = DarkTextSecondary,
    focusedContainerColor = DarkFieldBg,
    unfocusedContainerColor = DarkFieldBg,
    disabledContainerColor = DarkFieldBg.copy(alpha = 0.6f),
    focusedBorderColor = DarkAccent,
    unfocusedBorderColor = DarkBorder,
    disabledBorderColor = DarkBorder.copy(alpha = 0.5f),
    focusedLabelColor = DarkAccent,
    unfocusedLabelColor = DarkTextSecondary,
    focusedPlaceholderColor = DarkTextSecondary.copy(alpha = 0.7f),
    unfocusedPlaceholderColor = DarkTextSecondary.copy(alpha = 0.7f),
    cursorColor = DarkAccent
)
