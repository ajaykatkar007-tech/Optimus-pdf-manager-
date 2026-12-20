package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.ReadingTheme
import com.example.data.model.SortOption
import com.example.data.model.ThemeMode
import com.example.data.model.ViewLayout
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "folio_prefs")

data class AppPrefs(
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val defaultViewLayout: ViewLayout = ViewLayout.CONTINUOUS,
    val defaultReadingTheme: ReadingTheme = ReadingTheme.LIGHT,
    val keepScreenOn: Boolean = false,
    val isGridView: Boolean = false,
    val sortOption: SortOption = SortOption.RECENT,
    val seededSamples: Boolean = false
)

class UserPreferences(private val context: Context) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val VIEW_LAYOUT = stringPreferencesKey("view_layout")
        val READING_THEME = stringPreferencesKey("reading_theme")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val GRID_VIEW = booleanPreferencesKey("grid_view")
        val SORT_OPTION = stringPreferencesKey("sort_option")
        val SEEDED_SAMPLES = booleanPreferencesKey("seeded_samples")
    }

    val prefs: Flow<AppPrefs> = context.dataStore.data.map { data ->
        AppPrefs(
            themeMode = data[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.LIGHT,
            defaultViewLayout = data[Keys.VIEW_LAYOUT]?.let { runCatching { ViewLayout.valueOf(it) }.getOrNull() }
                ?: ViewLayout.CONTINUOUS,
            defaultReadingTheme = data[Keys.READING_THEME]?.let { runCatching { ReadingTheme.valueOf(it) }.getOrNull() }
                ?: ReadingTheme.LIGHT,
            keepScreenOn = data[Keys.KEEP_SCREEN_ON] ?: false,
            isGridView = data[Keys.GRID_VIEW] ?: false,
            sortOption = data[Keys.SORT_OPTION]?.let { runCatching { SortOption.valueOf(it) }.getOrNull() }
                ?: SortOption.RECENT,
            seededSamples = data[Keys.SEEDED_SAMPLES] ?: false
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDefaultViewLayout(layout: ViewLayout) {
        context.dataStore.edit { it[Keys.VIEW_LAYOUT] = layout.name }
    }

    suspend fun setDefaultReadingTheme(theme: ReadingTheme) {
        context.dataStore.edit { it[Keys.READING_THEME] = theme.name }
    }

    suspend fun setKeepScreenOn(enabled: Boolean) {
        context.dataStore.edit { it[Keys.KEEP_SCREEN_ON] = enabled }
    }

    suspend fun setGridView(isGrid: Boolean) {
        context.dataStore.edit { it[Keys.GRID_VIEW] = isGrid }
    }

    suspend fun setSortOption(option: SortOption) {
        context.dataStore.edit { it[Keys.SORT_OPTION] = option.name }
    }

    suspend fun markSamplesSeeded() {
        context.dataStore.edit { it[Keys.SEEDED_SAMPLES] = true }
    }
}
