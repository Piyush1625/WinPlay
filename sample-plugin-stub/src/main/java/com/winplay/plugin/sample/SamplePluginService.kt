package com.winplay.plugin.sample

import android.app.Service
import android.content.Intent
import android.os.IBinder
import com.winplay.sdk.IWinPlayPluginService
import com.winplay.sdk.WinPlayContract

class SamplePluginService : Service() {

    private val binder = object : IWinPlayPluginService.Stub() {
        override fun getApiVersion(): Int = WinPlayContract.CURRENT_API_VERSION
        override fun getEngineId(): String = WinPlayContract.ENGINE_RENPY_8
        override fun getSupportedVersionsJson(): String = """["8.3","8.2","*"]"""
        override fun getRuntimeTelemetryJson(): String = """{"fps":60,"memoryMb":42,"uptimeSec":1,"status":"ready"}"""
        override fun requestSaveFlush(): Boolean = true
        override fun getLastCrashTraceback(): String = ""
    }

    override fun onBind(intent: Intent?): IBinder = binder
}
