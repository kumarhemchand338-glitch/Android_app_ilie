package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "ilie_prefs")

class AppPreferences(private val context: Context) {
    private val onboardingDoneKey = booleanPreferencesKey("onboarding_done")
    private val recentSearchesKey = stringSetPreferencesKey("recent_searches")
    private val languageKey = stringPreferencesKey("preferred_language")
    private val darkModeKey = booleanPreferencesKey("dark_mode")

    val onboardingCompleted: Flow<Boolean> = context.dataStore.data.map { it[onboardingDoneKey] ?: false }
    val recentSearches: Flow<List<String>> = context.dataStore.data.map {
        (it[recentSearchesKey] ?: emptySet()).toList()
    }
    val preferredLanguage: Flow<String> = context.dataStore.data.map { it[languageKey] ?: "English" }
    val darkMode: Flow<Boolean> = context.dataStore.data.map { it[darkModeKey] ?: false }

    suspend fun setOnboardingCompleted(done: Boolean) {
        context.dataStore.edit { it[onboardingDoneKey] = done }
    }

    suspend fun addRecentSearch(query: String) {
        val clean = query.trim()
        if (clean.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = (prefs[recentSearchesKey] ?: emptySet()).toMutableSet()
            current.add(clean)
            prefs[recentSearchesKey] = current.take(10).toSet()
        }
    }

    suspend fun clearRecentSearches() {
        context.dataStore.edit { it.remove(recentSearchesKey) }
    }

    suspend fun setLanguage(lang: String) {
        context.dataStore.edit { it[languageKey] = lang }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        context.dataStore.edit { it[darkModeKey] = enabled }
    }
}
