package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

private val NEWLINE_REGEX = Regex("[\\r\\n]+")

@Keep
@IgnoreExtraProperties
data class WebSource(
    val title: String = "",
    val url: String = "",
    val domain: String = ""
) {
    fun normalizedUrl(): String {
        val cleaned = url.replace(NEWLINE_REGEX, "").trim()
        return if (cleaned.startsWith("https://", ignoreCase = true)) {
            "https://" + cleaned.substring(8)
        } else {
            cleaned
        }
    }

    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "title" to title.replace(NEWLINE_REGEX, " ").trim().ifBlank { "Google Source" }.take(240),
        "url" to normalizedUrl().take(1200),
        "domain" to domain.replace(NEWLINE_REGEX, " ").trim().take(120)
    )
}

private val PRIVATE_OR_LOCAL_IPV4_REGEX = Regex(
    "^(?:127\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}|10\\.\\d{1,3}\\.\\d{1,3}\\.\\d{1,3}|192\\.168\\.\\d{1,3}\\.\\d{1,3}|169\\.254\\.\\d{1,3}\\.\\d{1,3}|0\\.0\\.0\\.0|172\\.(?:1[6-9]|2\\d|3[0-1])\\.\\d{1,3}\\.\\d{1,3})$"
)

fun isSafeHttpUrl(url: String): Boolean {
    val trimmed = url.replace(NEWLINE_REGEX, "").trim()
    if (trimmed.length < 10 || !trimmed.startsWith("https://", ignoreCase = true)) return false
    val uri = runCatching { java.net.URI(trimmed) }.getOrNull() ?: return false
    val scheme = uri.scheme?.lowercase() ?: return false
    if (scheme != "https") return false
    if (!uri.userInfo.isNullOrBlank()) return false
    val host = uri.host?.lowercase()?.trimEnd('.') ?: return false
    if (host.isBlank()) return false
    if (host == "localhost" ||
        host.endsWith(".local") ||
        host.endsWith(".internal") ||
        host == "::1" ||
        host == "[::1]" ||
        PRIVATE_OR_LOCAL_IPV4_REGEX.matches(host)
    ) {
        return false
    }
    return true
}

@Keep
@IgnoreExtraProperties
data class VideoRecommendation(
    val videoId: String = "",
    val title: String = "",
    val channelName: String = "",
    val duration: String = "",
    val thumbnailUrl: String = "",
    val videoUrl: String = ""
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "videoId" to videoId.take(32),
        "title" to title.take(300),
        "channelName" to channelName.take(200),
        "duration" to duration.take(40),
        "thumbnailUrl" to thumbnailUrl.take(500),
        "videoUrl" to videoUrl.take(500)
    )
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val conversationId: String = "",
    val role: String = ROLE_USER,
    val content: String = "",
    val videos: List<VideoRecommendation> = emptyList(),
    val sources: List<WebSource> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val isUser: Boolean get() = role == ROLE_USER
    val isAssistant: Boolean get() = role == ROLE_ASSISTANT

    companion object {
        const val ROLE_USER = "user"
        const val ROLE_ASSISTANT = "assistant"
    }
}

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val lastMessagePreview: String = "",
    val messageCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class ThemePreference(val label: String) {
    SYSTEM("System default"),
    LIGHT("Light mode"),
    DARK("Dark mode")
}

enum class AnswerLengthMode(val label: String, val hint: String) {
    VERY_SHORT("Very Short", "1–2 sentences"),
    SHORT("Short", "Most important info"),
    LONG("Long", "Detailed with examples")
}

enum class AppLanguage(
    val nativeLabel: String,
    val englishName: String,
    val shortCode: String,
    val aiDirectiveName: String
) {
    AUTO("Auto (Match Question)", "Automatic", "Auto", "Auto"),
    ENGLISH("English", "English", "EN", "English"),
    HINDI("हिन्दी", "Hindi", "HI", "Hindi (Devanagari script)"),
    HINGLISH("Hinglish", "Hinglish (Hindi in English letters)", "HI-EN", "Hinglish (Hindi written in Roman/English script)"),
    URDU("اردو", "Urdu", "UR", "Urdu"),
    ARABIC("العربية", "Arabic", "AR", "Arabic"),
    BENGALI("বাংলা", "Bengali", "BN", "Bengali"),
    TAMIL("தமிழ்", "Tamil", "TA", "Tamil"),
    TELUGU("తెలుగు", "Telugu", "TE", "Telugu"),
    MARATHI("मराठी", "Marathi", "MR", "Marathi"),
    GUJARATI("ગુજરાતી", "Gujarati", "GU", "Gujarati"),
    KANNADA("ಕನ್ನಡ", "Kannada", "KN", "Kannada"),
    MALAYALAM("മലയാളം", "Malayalam", "ML", "Malayalam"),
    PUNJABI("ਪੰਜਾਬੀ", "Punjabi", "PA", "Punjabi"),
    ODIA("ଓଡ଼ିଆ", "Odia", "OR", "Odia"),
    ASSAMESE("অসমীয়া", "Assamese", "AS", "Assamese"),
    KASHMIRI("کٲشُر", "Kashmiri", "KS", "Kashmiri"),
    PERSIAN("فارسی", "Persian (Farsi)", "FA", "Persian (Farsi)"),
    PASHTO("پښتو", "Pashto", "PS", "Pashto"),
    INDONESIAN("Bahasa Indonesia", "Indonesian", "ID", "Indonesian"),
    MALAY("Bahasa Melayu", "Malay", "MS", "Malay"),
    TURKISH("Türkçe", "Turkish", "TR", "Turkish"),
    UZBEK("Oʻzbekcha", "Uzbek", "UZ", "Uzbek"),
    SOMALI("Soomaali", "Somali", "SO", "Somali"),
    HAUSA("Hausa", "Hausa", "HA", "Hausa"),
    SWAHILI("Kiswahili", "Swahili", "SW", "Swahili"),
    FRENCH("Français", "French", "FR", "French"),
    SPANISH("Español", "Spanish", "ES", "Spanish"),
    GERMAN("Deutsch", "German", "DE", "German"),
    PORTUGUESE("Português", "Portuguese", "PT", "Portuguese"),
    ITALIAN("Italiano", "Italian", "IT", "Italian"),
    RUSSIAN("Русский", "Russian", "RU", "Russian"),
    CHINESE("中文", "Chinese", "ZH", "Chinese (Simplified)"),
    JAPANESE("日本語", "Japanese", "JA", "Japanese"),
    KOREAN("한국어", "Korean", "KO", "Korean");

    fun matchesSearch(query: String): Boolean {
        val q = query.trim()
        if (q.isEmpty()) return true
        return nativeLabel.contains(q, ignoreCase = true) ||
            englishName.contains(q, ignoreCase = true) ||
            shortCode.contains(q, ignoreCase = true)
    }

    fun youtubeSearchHint(): String? = when (this) {
        AUTO, ENGLISH -> null
        HINGLISH -> "Hindi"
        else -> englishName.substringBefore(" (")
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
