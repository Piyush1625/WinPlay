package com.winplay.core

import android.app.Application
import android.content.Context
import com.winplay.core.data.db.WinPlayDatabase
import com.winplay.core.data.prefs.WinPlaySettingsStore
import com.winplay.core.data.repo.GameLibraryRepository
import com.winplay.core.plugin.PluginDiscoveryService
import com.winplay.core.plugin.PluginHubRepository
import com.winplay.core.plugin.WindowsHandoffManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class WinPlayApp : Application() {

    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var database: WinPlayDatabase
        private set
    lateinit var settingsStore: WinPlaySettingsStore
        private set
    lateinit var repository: GameLibraryRepository
        private set
    lateinit var pluginDiscovery: PluginDiscoveryService
        private set
    lateinit var pluginHub: PluginHubRepository
        private set
    lateinit var windowsHandoff: WindowsHandoffManager
        private set

    override fun onCreate() {
        super.onCreate()
        database = WinPlayDatabase.getInstance(this)
        settingsStore = WinPlaySettingsStore(this)
        repository = GameLibraryRepository(this, database)
        pluginDiscovery = PluginDiscoveryService(this)
        pluginHub = PluginHubRepository(this, pluginDiscovery)
        windowsHandoff = WindowsHandoffManager(this)
    }

    companion object {
        fun from(context: Context): WinPlayApp = context.applicationContext as WinPlayApp
    }
}
