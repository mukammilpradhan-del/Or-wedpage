package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AnswerLengthMode
import com.example.data.model.AppLanguage
import com.example.data.model.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.noorDataStore: DataStore<Preferences> by preferencesDataStore(name = "noor_preferences")

data class UserPreferences(
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val answerLengthMode: AnswerLengthMode = AnswerLengthMode.SHORT,
    val appLanguage: AppLanguage = AppLanguage.AUTO,
    val isGuestMode: Boolean = false,
    val guestQuestionsCount: Int = 0
)

class PreferencesRepository(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme_preference")
    private val answerLengthKey = stringPreferencesKey("answer_length_mode")
    private val appLanguageKey = stringPreferencesKey("app_language")
    private val userAgeKey = intPreferencesKey("user_age")
    private val isGuestModeKey = booleanPreferencesKey("is_guest_mode")
    private val guestQuestionsCountKey = intPreferencesKey("guest_questions_count")

    val userPreferences: Flow<UserPreferences> = context.noorDataStore.data.map { prefs ->
        val rawTheme = prefs[themeKey]
        val rawLength = prefs[answerLengthKey]
        val rawLang = prefs[appLanguageKey]
        val isGuest = prefs[isGuestModeKey] ?: false
        val guestCount = prefs[guestQuestionsCountKey] ?: 0
        UserPreferences(
            themePreference = ThemePreference.entries.firstOrNull { it.name == rawTheme } ?: ThemePreference.SYSTEM,
            answerLengthMode = AnswerLengthMode.entries.firstOrNull { it.name == rawLength } ?: AnswerLengthMode.SHORT,
            appLanguage = AppLanguage.entries.firstOrNull { it.name == rawLang } ?: AppLanguage.AUTO,
            isGuestMode = isGuest,
            guestQuestionsCount = guestCount
        )
    }

    val themePreference: Flow<ThemePreference> = context.noorDataStore.data.map { prefs ->
        val raw = prefs[themeKey]
        ThemePreference.entries.firstOrNull { it.name == raw } ?: ThemePreference.SYSTEM
    }

    val answerLengthMode: Flow<AnswerLengthMode> = context.noorDataStore.data.map { prefs ->
        val raw = prefs[answerLengthKey]
        AnswerLengthMode.entries.firstOrNull { it.name == raw } ?: AnswerLengthMode.SHORT
    }

    val appLanguage: Flow<AppLanguage> = context.noorDataStore.data.map { prefs ->
        val raw = prefs[appLanguageKey]
        AppLanguage.entries.firstOrNull { it.name == raw } ?: AppLanguage.AUTO
    }

    val userAge: Flow<Int?> = context.noorDataStore.data.map { prefs ->
        prefs[userAgeKey]?.takeIf { it in AuthSecurityPolicy.MIN_AGE..AuthSecurityPolicy.MAX_AGE }
    }

    suspend fun setThemePreference(preference: ThemePreference) {
        context.noorDataStore.edit { prefs ->
            prefs[themeKey] = preference.name
        }
    }

    suspend fun setAnswerLengthMode(mode: AnswerLengthMode) {
        context.noorDataStore.edit { prefs ->
            prefs[answerLengthKey] = mode.name
        }
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        context.noorDataStore.edit { prefs ->
            prefs[appLanguageKey] = language.name
        }
    }

    suspend fun setUserAge(age: Int) {
        if (age !in AuthSecurityPolicy.MIN_AGE..AuthSecurityPolicy.MAX_AGE) return
        context.noorDataStore.edit { prefs ->
            prefs[userAgeKey] = age
        }
    }

    suspend fun clearUserAge() {
        context.noorDataStore.edit { prefs ->
            prefs.remove(userAgeKey)
        }
    }

    suspend fun setGuestMode(isGuest: Boolean) {
        context.noorDataStore.edit { prefs ->
            prefs[isGuestModeKey] = isGuest
            if (!isGuest) {
                prefs[guestQuestionsCountKey] = 0
            }
        }
    }

    suspend fun incrementGuestQuestionsCount() {
        context.noorDataStore.edit { prefs ->
            val current = prefs[guestQuestionsCountKey] ?: 0
            prefs[guestQuestionsCountKey] = current + 1
        }
    }

    suspend fun clearGuestState() {
        context.noorDataStore.edit { prefs ->
            prefs[isGuestModeKey] = false
            prefs[guestQuestionsCountKey] = 0
        }
    }
}
