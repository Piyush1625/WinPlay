package com.winplay.core.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.winplay.sdk.WinPlayCheatProfile
import com.winplay.sdk.WinPlayJson
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.winPlayDataStore: DataStore<Preferences> by preferencesDataStore(name = "winplay_prefs")

data class WinPlayAppSettings(
    val darkTheme: Boolean = true,
    val dynamicMaterialYou: Boolean = false,
    val pluginHubManifestUrl: String = DEFAULT_HUB_URL,
    val defaultShowFpsHud: Boolean = true,
    val showExtendedTelemetry: Boolean = false,
    val autoBackupSavesOnLaunch: Boolean = false,
    val preferExternalFlashPlugin: Boolean = false,
    val libraryGridView: Boolean = true,
    val librarySortMode: String = "RECENT",
    val ambientAnimations: Boolean = true,
    val autoSelfHeal: Boolean = true,
    val defaultFpsCap: Int = 60,
    val batterySaverGlobal: Boolean = false,
    val gamepadUiNavigation: Boolean = true,
    val cloudSyncFolderUri: String = "",
    val rtpBaseDirPath: String = "",
    val globalCheatProfile: WinPlayCheatProfile = WinPlayCheatProfile()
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
        val EXTENDED_TELEMETRY = booleanPreferencesKey("extended_telemetry")
        val AUTO_BACKUP = booleanPreferencesKey("auto_backup_on_launch")
        val PREFER_EXT_FLASH = booleanPreferencesKey("prefer_ext_flash")
        val LIBRARY_GRID = booleanPreferencesKey("library_grid_view")
        val LIBRARY_SORT = stringPreferencesKey("library_sort_mode")
        val AMBIENT_ANIM = booleanPreferencesKey("ambient_animations")
        val AUTO_SELF_HEAL = booleanPreferencesKey("auto_self_heal")
        val DEFAULT_FPS_CAP = intPreferencesKey("default_fps_cap")
        val BATTERY_SAVER = booleanPreferencesKey("battery_saver_global")
        val GAMEPAD_UI_NAV = booleanPreferencesKey("gamepad_ui_nav")
        val CLOUD_SYNC_URI = stringPreferencesKey("cloud_sync_uri")
        val RTP_BASE_DIR = stringPreferencesKey("rtp_base_dir")
        val GLOBAL_CHEAT = stringPreferencesKey("global_cheat_profile")
    }

    val settings: Flow<WinPlayAppSettings> = context.winPlayDataStore.data.map { p ->
        val cheat = p[Keys.GLOBAL_CHEAT]?.let { raw ->
            runCatching { WinPlayJson.decodeFromString(WinPlayCheatProfile.serializer(), raw) }.getOrNull()
        } ?: WinPlayCheatProfile()

        WinPlayAppSettings(
            darkTheme = p[Keys.DARK_THEME] ?: true,
            dynamicMaterialYou = p[Keys.DYNAMIC_MATERIAL] ?: false,
            pluginHubManifestUrl = p[Keys.HUB_URL] ?: WinPlayAppSettings.DEFAULT_HUB_URL,
            defaultShowFpsHud = p[Keys.SHOW_FPS] ?: true,
            showExtendedTelemetry = p[Keys.EXTENDED_TELEMETRY] ?: false,
            autoBackupSavesOnLaunch = p[Keys.AUTO_BACKUP] ?: false,
            preferExternalFlashPlugin = p[Keys.PREFER_EXT_FLASH] ?: false,
            libraryGridView = p[Keys.LIBRARY_GRID] ?: true,
            librarySortMode = p[Keys.LIBRARY_SORT] ?: "RECENT",
            ambientAnimations = p[Keys.AMBIENT_ANIM] ?: true,
            autoSelfHeal = p[Keys.AUTO_SELF_HEAL] ?: true,
            defaultFpsCap = p[Keys.DEFAULT_FPS_CAP] ?: 60,
            batterySaverGlobal = p[Keys.BATTERY_SAVER] ?: false,
            gamepadUiNavigation = p[Keys.GAMEPAD_UI_NAV] ?: true,
            cloudSyncFolderUri = p[Keys.CLOUD_SYNC_URI] ?: "",
            rtpBaseDirPath = p[Keys.RTP_BASE_DIR] ?: "",
            globalCheatProfile = cheat
        )
    }

    suspend fun setDarkTheme(v: Boolean) = context.winPlayDataStore.edit { it[Keys.DARK_THEME] = v }
    suspend fun setDynamicMaterialYou(v: Boolean) = context.winPlayDataStore.edit { it[Keys.DYNAMIC_MATERIAL] = v }
    suspend fun setHubManifestUrl(url: String) = context.winPlayDataStore.edit { it[Keys.HUB_URL] = url }
    suspend fun setDefaultShowFpsHud(v: Boolean) = context.winPlayDataStore.edit { it[Keys.SHOW_FPS] = v }
    suspend fun setShowExtendedTelemetry(v: Boolean) = context.winPlayDataStore.edit { it[Keys.EXTENDED_TELEMETRY] = v }
    suspend fun setAutoBackupSavesOnLaunch(v: Boolean) = context.winPlayDataStore.edit { it[Keys.AUTO_BACKUP] = v }
    suspend fun setPreferExternalFlashPlugin(v: Boolean) = context.winPlayDataStore.edit { it[Keys.PREFER_EXT_FLASH] = v }
    suspend fun setLibraryGridView(v: Boolean) = context.winPlayDataStore.edit { it[Keys.LIBRARY_GRID] = v }
    suspend fun setLibrarySortMode(mode: String) = context.winPlayDataStore.edit { it[Keys.LIBRARY_SORT] = mode }
    suspend fun setAmbientAnimations(v: Boolean) = context.winPlayDataStore.edit { it[Keys.AMBIENT_ANIM] = v }
    suspend fun setAutoSelfHeal(v: Boolean) = context.winPlayDataStore.edit { it[Keys.AUTO_SELF_HEAL] = v }
    suspend fun setDefaultFpsCap(cap: Int) = context.winPlayDataStore.edit { it[Keys.DEFAULT_FPS_CAP] = cap }
    suspend fun setBatterySaverGlobal(v: Boolean) = context.winPlayDataStore.edit { it[Keys.BATTERY_SAVER] = v }
    suspend fun setGamepadUiNavigation(v: Boolean) = context.winPlayDataStore.edit { it[Keys.GAMEPAD_UI_NAV] = v }
    suspend fun setCloudSyncFolderUri(uri: String) = context.winPlayDataStore.edit { it[Keys.CLOUD_SYNC_URI] = uri }
    suspend fun setRtpBaseDirPath(path: String) = context.winPlayDataStore.edit { it[Keys.RTP_BASE_DIR] = path }
    suspend fun setGlobalCheatProfile(profile: WinPlayCheatProfile) = context.winPlayDataStore.edit {
        it[Keys.GLOBAL_CHEAT] = WinPlayJson.encodeToString(WinPlayCheatProfile.serializer(), profile)
    }
}
