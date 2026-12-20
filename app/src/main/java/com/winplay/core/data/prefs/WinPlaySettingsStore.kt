package com.winplay.core.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.winPlayDataStore: DataStore<Preferences> by preferencesDataStore(name = "winplay_prefs")

data class WinPlayAppSettings(
    val darkTheme: Boolean = true,
    val dynamicMaterialYou: Boolean = false,
    val pluginHubManifestUrl: String = DEFAULT_HUB_URL,
    val defaultShowFpsHud: Boolean = true,
    val autoBackupSavesOnLaunch: Boolean = false,
    val preferExternalFlashPlugin: Boolean = false
) {
    companion object {
        const val DEFAULT_HUB_URL =
            "https://raw.githubusercontent.com/Piyush1625/WinPlay/main/hub/plugins.json"
    }
}

class WinPlaySettingsStore(private val context: Context) {

    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val DYNAMIC_MATERIAL = booleanPreferencesKey("dynamic_material")
        val HUB_URL = stringPreferencesKey("hub_manifest_url")
        val SHOW_FPS = booleanPreferencesKey("default_show_fps")
        val AUTO_BACKUP = booleanPreferencesKey("auto_backup_on_launch")
        val PREFER_EXT_FLASH = booleanPreferencesKey("prefer_ext_flash")
    }

    val settings: Flow<WinPlayAppSettings> = context.winPlayDataStore.data.map { p ->
        WinPlayAppSettings(
            darkTheme = p[Keys.DARK_THEME] ?: true,
            dynamicMaterialYou = p[Keys.DYNAMIC_MATERIAL] ?: false,
            pluginHubManifestUrl = p[Keys.HUB_URL] ?: WinPlayAppSettings.DEFAULT_HUB_URL,
            defaultShowFpsHud = p[Keys.SHOW_FPS] ?: true,
            autoBackupSavesOnLaunch = p[Keys.AUTO_BACKUP] ?: false,
            preferExternalFlashPlugin = p[Keys.PREFER_EXT_FLASH] ?: false
        )
    }

    suspend fun setDarkTheme(v: Boolean) = context.winPlayDataStore.edit { it[Keys.DARK_THEME] = v }
    suspend fun setDynamicMaterialYou(v: Boolean) = context.winPlayDataStore.edit { it[Keys.DYNAMIC_MATERIAL] = v }
    suspend fun setHubManifestUrl(url: String) = context.winPlayDataStore.edit { it[Keys.HUB_URL] = url }
    suspend fun setDefaultShowFpsHud(v: Boolean) = context.winPlayDataStore.edit { it[Keys.SHOW_FPS] = v }
    suspend fun setAutoBackupSavesOnLaunch(v: Boolean) = context.winPlayDataStore.edit { it[Keys.AUTO_BACKUP] = v }
    suspend fun setPreferExternalFlashPlugin(v: Boolean) = context.winPlayDataStore.edit { it[Keys.PREFER_EXT_FLASH] = v }
}
