package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R

enum class LegalDocumentType {
    PRIVACY_POLICY,
    TERMS_AND_CONDITIONS
}

private data class LegalSection(
    val heading: String,
    val body: String
)

private val privacyPolicySections = listOf(
    LegalSection(
        heading = "Overview",
        body = "Welcome to Deen Sathi. Your privacy is important to us. This Privacy Policy explains how we collect, use, store, and protect your personal information when you use our Islamic AI application."
    ),
    LegalSection(
        heading = "1. Information We Collect",
        body = "We may collect the following information:\n• Name and email address through Google Login (or your chosen sign-in method).\n• Account information and unique user ID.\n• Questions and messages submitted to our AI chatbot.\n• App usage information and basic technical data.\n• Language preferences and app settings."
    ),
    LegalSection(
        heading = "2. How We Use Your Information",
        body = "We use collected information to:\n• Create and manage user accounts.\n• Provide Islamic AI chatbot services.\n• Improve application performance.\n• Save chat history (if enabled).\n• Maintain application security.\n• Respond to user support requests."
    ),
    LegalSection(
        heading = "3. Google Login",
        body = "Our application may use Google Sign-In for authentication. We only request the information necessary to authenticate users and manage their accounts. We do not collect Google passwords."
    ),
    LegalSection(
        heading = "4. AI Chatbot and Third-Party Services",
        body = "When you submit a question to our AI chatbot, the question may be processed by a third-party AI service provider. Information shared with that provider will be handled according to its privacy policy and our service configuration. We do not intentionally share unnecessary personal information."
    ),
    LegalSection(
        heading = "5. Data Security",
        body = "We use reasonable technical and organizational security measures to protect user information, including:\n• Secure authentication.\n• Encrypted data transmission (HTTPS).\n• Restricted database access.\n• Secure API key management.\n• Protection against unauthorized access.\n\nHowever, no online system can guarantee 100% security."
    ),
    LegalSection(
        heading = "6. Advertising (Google AdMob)",
        body = "To keep Deen Sathi completely free for all users without requiring a paid subscription, we display non-intrusive banner advertisements through Google AdMob on selected screens (such as Daily Islamic Videos, Chat History, Settings, and active answer reading views). Quran & Hadith, Islamic Duas, and login screens remain ad-free. Google AdMob may use your device's Advertising ID and general technical signals to serve and measure ads in accordance with Google's Privacy Policy. You can reset or limit personalized ads at any time in your Android device's Privacy / Ads settings."
    ),
    LegalSection(
        heading = "7. Data Sharing",
        body = "We do not sell users' personal information. We may share limited information with service providers (such as Firebase and Google AdMob) when necessary to operate the application, display ads, comply with legal requirements, or protect our users and services."
    ),
    LegalSection(
        heading = "8. Data Retention and Deletion",
        body = "We retain personal information only for as long as necessary to provide our services or meet legal requirements. Users may delete their account directly in Settings → Delete account or request account and personal data deletion by contacting us at our support email."
    ),
    LegalSection(
        heading = "9. Children's Privacy",
        body = "Our application is designed to provide Islamic educational information for users above age 10. We do not knowingly collect unnecessary personal information from young children. If we discover that personal information has been collected improperly, we will take appropriate steps to address it."
    ),
    LegalSection(
        heading = "10. User Rights",
        body = "Depending on applicable law, users may request to:\n• Access their personal information.\n• Correct inaccurate information.\n• Delete their account and associated data.\n• Opt out of personalized advertising via device settings.\n• Ask questions about how their information is used."
    ),
    LegalSection(
        heading = "11. Changes to This Policy",
        body = "We may update this Privacy Policy when our services or legal requirements change. Updated policies will be published on this page."
    ),
    LegalSection(
        heading = "12. Contact Us",
        body = "For privacy-related questions or data deletion requests, contact us:\nApp Name: Deen Sathi\nEmail: mukammilpradhan@gmail.com\n\nBy using our application, you acknowledge that you have read this Privacy Policy."
    )
)

private val termsConditionsSections = listOf(
    LegalSection(
        heading = "1. Educational Purpose",
        body = "Deen Sathi is an Islamic learning and study companion designed to help you explore Quranic verses, Hadith references, Duas, and general Islamic knowledge. While we strive for accuracy, AI-generated responses are for informational and educational study only and do not constitute formal religious rulings (Fatwa) or legal advice. For personal or complex Fiqh matters, please consult a qualified local Islamic scholar."
    ),
    LegalSection(
        heading = "2. Account Responsibility",
        body = "Access to saved conversations requires signing in with a supported account method (Google, Apple, Microsoft, Email, or Phone). You are responsible for keeping your device and sign-in credentials secure and for all activity conducted through your signed-in session."
    ),
    LegalSection(
        heading = "3. Respectful & Lawful Use",
        body = "You agree to use Deen Sathi respectfully and lawfully. You must not attempt to bypass app security or Firebase App Check protections, automate excessive requests, or submit harmful, abusive, or illegal content."
    ),
    LegalSection(
        heading = "4. External References & Videos",
        body = "Answers may include cited web links and YouTube educational video recommendations. Deen Sathi does not own or endorse all third-party websites or external videos, and availability of external content may change over time."
    ),
    LegalSection(
        heading = "5. Service Availability & Termination",
        body = "We may update, improve, or modify features at any time to keep the app reliable and compliant. You may stop using the app or permanently delete your account and stored data at any time from Settings."
    )
)

@Composable
fun PrivacyPolicyScreen(modifier: Modifier = Modifier) {
    LegalDocumentScreenBody(
        title = stringResource(R.string.nav_privacy_policy),
        effectiveDate = "Effective Date: December 3, 2026",
        icon = Icons.Outlined.PrivacyTip,
        sections = privacyPolicySections,
        testTag = "privacy_policy_screen",
        modifier = modifier
    )
}

@Composable
fun TermsConditionsScreen(modifier: Modifier = Modifier) {
    LegalDocumentScreenBody(
        title = stringResource(R.string.nav_terms_conditions),
        effectiveDate = "Effective Date: December 2026",
        icon = Icons.Outlined.Description,
        sections = termsConditionsSections,
        testTag = "terms_conditions_screen",
        modifier = modifier
    )
}

@Composable
fun LegalDocumentDialog(
    documentType: LegalDocumentType,
    onDismiss: () -> Unit
) {
    val isPrivacy = documentType == LegalDocumentType.PRIVACY_POLICY
    val title = if (isPrivacy) {
        stringResource(R.string.nav_privacy_policy)
    } else {
        stringResource(R.string.nav_terms_conditions)
    }
    val icon = if (isPrivacy) Icons.Outlined.PrivacyTip else Icons.Outlined.Description
    val sections = if (isPrivacy) privacyPolicySections else termsConditionsSections

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 24.dp)
                .widthIn(max = 560.dp)
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = RoundedCornerShape(22.dp)
                )
                .testTag("legal_document_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isPrivacy) {
                                "Deen Sathi · Effective Date: December 3, 2026"
                            } else {
                                "Deen Sathi · Effective Date: December 2026"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    sections.forEach { section ->
                        LegalSectionCard(section = section)
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("close_legal_dialog_button")
                    ) {
                        Text(stringResource(R.string.close))
                    }
                }
            }
        }
    }
}

@Composable
private fun LegalDocumentScreenBody(
    title: String,
    effectiveDate: String,
    icon: ImageVector,
    sections: List<LegalSection>,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag(testTag),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = effectiveDate,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            sections.forEach { section ->
                LegalSectionCard(section = section)
            }
        }
    }
}

@Composable
private fun LegalSectionCard(section: LegalSection) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(16.dp)
            )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = section.heading,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = section.body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
