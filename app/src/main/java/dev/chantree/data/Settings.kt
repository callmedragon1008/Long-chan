package dev.chantree.data

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import java.util.Locale
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class ThemeMode { SYSTEM, LIGHT, DARK }

private val Context.dataStore by preferencesDataStore("settings")

class Settings(private val context: Context) {
    private val themeKey = stringPreferencesKey("theme")
    private val favoritesKey = stringSetPreferencesKey("favorites")

    val themeMode: Flow<ThemeMode> = context.dataStore.data.map { p ->
        p[themeKey]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.SYSTEM
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[themeKey] = mode.name }
    }

    private val targetKey = stringPreferencesKey("translate_target")

    /** ML Kit language code to translate posts into; defaults to the app/phone language, else English. */
    val targetLanguage: Flow<String> = context.dataStore.data.map { it[targetKey] ?: defaultTargetLanguage() }

    private fun defaultTargetLanguage(): String {
        val lang = (AppCompatDelegate.getApplicationLocales()[0] ?: Locale.getDefault()).language
        return if (targetLanguages.any { it.first == lang }) lang else "en"
    }

    suspend fun setTargetLanguage(code: String) {
        context.dataStore.edit { it[targetKey] = code }
    }

    private val fullImageKey = stringPreferencesKey("full_images")

    val fullImageMode: Flow<FullImageMode> = context.dataStore.data.map { p ->
        p[fullImageKey]?.let { runCatching { FullImageMode.valueOf(it) }.getOrNull() } ?: FullImageMode.WIFI
    }

    suspend fun setFullImageMode(mode: FullImageMode) {
        context.dataStore.edit { it[fullImageKey] = mode.name }
    }

    val favorites: Flow<Set<String>> = context.dataStore.data.map { it[favoritesKey] ?: emptySet() }

    suspend fun toggleFavorite(board: String) {
        context.dataStore.edit { p ->
            val cur = p[favoritesKey] ?: emptySet()
            p[favoritesKey] = if (board in cur) cur - board else cur + board
        }
    }
}
