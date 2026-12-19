package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "lincore_prefs")

data class UserPreferences(
    val darkTheme: Boolean = true,
    val terminalPaletteId: String = "obsidian",
    val terminalFontSizeSp: Float = 12.5f,
    val showExtraKeysBar: Boolean = true,
    val autoScroll: Boolean = true,
    val customProotPath: String = "",
    val powerProfileMode: String = "adaptive",
    val hideStatusBar: Boolean = true,
    val dockAppIds: List<String> = DEFAULT_DOCK_APP_IDS,
)

val DEFAULT_DOCK_APP_IDS = listOf("files", "browser", "terminal", "editor", "ui_studio", "distros")

class PreferencesManager(private val context: Context) {
    companion object {
        private val KEY_DARK_THEME = booleanPreferencesKey("dark_theme")
        private val KEY_PALETTE = stringPreferencesKey("terminal_palette")
        private val KEY_FONT_SIZE = floatPreferencesKey("terminal_font_size")
        private val KEY_EXTRA_KEYS = booleanPreferencesKey("show_extra_keys")
        private val KEY_AUTO_SCROLL = booleanPreferencesKey("auto_scroll")
        private val KEY_PROOT_PATH = stringPreferencesKey("custom_proot_path")
        private val KEY_POWER_MODE = stringPreferencesKey("power_profile_mode")
        private val KEY_HIDE_STATUS_BAR = booleanPreferencesKey("hide_status_bar")
        private val KEY_DOCK_APP_IDS = stringPreferencesKey("dock_app_ids")
    }

    val preferences: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val rawDock = prefs[KEY_DOCK_APP_IDS]
        val parsedDock = if (rawDock == null) {
            DEFAULT_DOCK_APP_IDS
        } else if (rawDock.isBlank()) {
            emptyList()
        } else {
            rawDock.split(",").map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        }
        UserPreferences(
            darkTheme = prefs[KEY_DARK_THEME] ?: true,
            terminalPaletteId = prefs[KEY_PALETTE] ?: "obsidian",
            terminalFontSizeSp = prefs[KEY_FONT_SIZE] ?: 12.5f,
            showExtraKeysBar = prefs[KEY_EXTRA_KEYS] ?: true,
            autoScroll = prefs[KEY_AUTO_SCROLL] ?: true,
            customProotPath = prefs[KEY_PROOT_PATH] ?: "",
            powerProfileMode = prefs[KEY_POWER_MODE] ?: "adaptive",
            hideStatusBar = prefs[KEY_HIDE_STATUS_BAR] ?: true,
            dockAppIds = parsedDock,
        )
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.dataStore.edit { it[KEY_DARK_THEME] = enabled }
    }

    suspend fun setTerminalPalette(id: String) {
        context.dataStore.edit { it[KEY_PALETTE] = id }
    }

    suspend fun setTerminalFontSize(sizeSp: Float) {
        context.dataStore.edit { it[KEY_FONT_SIZE] = sizeSp.coerceIn(9f, 22f) }
    }

    suspend fun setShowExtraKeys(show: Boolean) {
        context.dataStore.edit { it[KEY_EXTRA_KEYS] = show }
    }

    suspend fun setAutoScroll(enabled: Boolean) {
        context.dataStore.edit { it[KEY_AUTO_SCROLL] = enabled }
    }

    suspend fun setCustomProotPath(path: String) {
        context.dataStore.edit { it[KEY_PROOT_PATH] = path.trim() }
    }

    suspend fun setPowerProfileMode(modeId: String) {
        context.dataStore.edit { it[KEY_POWER_MODE] = modeId }
    }

    suspend fun setHideStatusBar(hide: Boolean) {
        context.dataStore.edit { it[KEY_HIDE_STATUS_BAR] = hide }
    }

    suspend fun setDockAppIds(ids: List<String>) {
        context.dataStore.edit { it[KEY_DOCK_APP_IDS] = ids.distinct().joinToString(",") }
    }
}
