package com.winplay.sdk

import android.app.Activity
import android.content.Intent
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

/**
 * Plug-and-play helper library for external WinPlay Engine Plugin authors.
 * Parses incoming launch intents, installs crash-log interceptors, and returns
 * clean exit or traceback payloads back to WinPlay Core.
 */
object WinPlayPluginHelper {

    fun createLaunchIntent(
        packageName: String,
        activityClassName: String?,
        request: WinPlayLaunchRequest
    ): Intent {
        return Intent(WinPlayContract.ACTION_LAUNCH_ENGINE).apply {
            if (!activityClassName.isNullOrBlank()) {
                setClassName(packageName, activityClassName)
            } else {
                setPackage(packageName)
            }
            putExtra(WinPlayContract.EXTRA_GAME_TITLE, request.gameTitle)
            putExtra(WinPlayContract.EXTRA_GAME_DIR_URI, request.gameDirUri)
            putExtra(WinPlayContract.EXTRA_GAME_DIR_PATH, request.gameDirPath)
            putExtra(WinPlayContract.EXTRA_SAVE_DIR_URI, request.saveDirUri)
            putExtra(WinPlayContract.EXTRA_SAVE_DIR_PATH, request.saveDirPath)
            putExtra(WinPlayContract.EXTRA_ENGINE_VERSION, request.engineVersion)
            putExtra(WinPlayContract.EXTRA_MOD_PATHS, request.modPaths.toTypedArray())
            putExtra(
                WinPlayContract.EXTRA_GAMEPAD_PROFILE,
                WinPlayJson.encodeToString(WinPlayGamepadProfile.serializer(), request.gamepadProfile)
            )
            putExtra(
                WinPlayContract.EXTRA_TOUCH_LAYOUT,
                WinPlayJson.encodeToString(WinPlayTouchLayout.serializer(), request.touchLayout)
            )
            putExtra(
                WinPlayContract.EXTRA_PERF_PROFILE,
                WinPlayJson.encodeToString(WinPlayPerformanceProfile.serializer(), request.perfProfile)
            )
            putExtra(
                WinPlayContract.EXTRA_CHEAT_PROFILE,
                WinPlayJson.encodeToString(WinPlayCheatProfile.serializer(), request.cheatProfile)
            )
            putExtra(WinPlayContract.EXTRA_DEBUG_MODE, request.debugMode)
        }
    }

    fun parseLaunchIntent(intent: Intent?): WinPlayLaunchRequest? {
        if (intent == null) return null
        val gameDirUri = intent.getStringExtra(WinPlayContract.EXTRA_GAME_DIR_URI) ?: ""
        val gameDirPath = intent.getStringExtra(WinPlayContract.EXTRA_GAME_DIR_PATH) ?: gameDirUri
        if (gameDirUri.isBlank() && gameDirPath.isBlank()) return null

        val saveDirUri = intent.getStringExtra(WinPlayContract.EXTRA_SAVE_DIR_URI) ?: ""
        val saveDirPath = intent.getStringExtra(WinPlayContract.EXTRA_SAVE_DIR_PATH) ?: saveDirUri
        val gamepadJson = intent.getStringExtra(WinPlayContract.EXTRA_GAMEPAD_PROFILE)
        val touchJson = intent.getStringExtra(WinPlayContract.EXTRA_TOUCH_LAYOUT)
        val perfJson = intent.getStringExtra(WinPlayContract.EXTRA_PERF_PROFILE)
        val cheatJson = intent.getStringExtra(WinPlayContract.EXTRA_CHEAT_PROFILE)

        return WinPlayLaunchRequest(
            gameTitle = intent.getStringExtra(WinPlayContract.EXTRA_GAME_TITLE) ?: "Untitled Game",
            gameDirUri = gameDirUri,
            gameDirPath = gameDirPath,
            saveDirUri = saveDirUri,
            saveDirPath = saveDirPath,
            engineVersion = intent.getStringExtra(WinPlayContract.EXTRA_ENGINE_VERSION) ?: "",
            modPaths = intent.getStringArrayExtra(WinPlayContract.EXTRA_MOD_PATHS)?.toList() ?: emptyList(),
            gamepadProfile = gamepadJson?.let {
                runCatching { WinPlayJson.decodeFromString(WinPlayGamepadProfile.serializer(), it) }.getOrNull()
            } ?: WinPlayGamepadProfile.defaultRpgMaker(),
            touchLayout = touchJson?.let {
                runCatching { WinPlayJson.decodeFromString(WinPlayTouchLayout.serializer(), it) }.getOrNull()
            } ?: WinPlayTouchLayout.defaultLayout(),
            perfProfile = perfJson?.let {
                runCatching { WinPlayJson.decodeFromString(WinPlayPerformanceProfile.serializer(), it) }.getOrNull()
            } ?: WinPlayPerformanceProfile(),
            cheatProfile = cheatJson?.let {
                runCatching { WinPlayJson.decodeFromString(WinPlayCheatProfile.serializer(), it) }.getOrNull()
            } ?: WinPlayCheatProfile(),
            debugMode = intent.getBooleanExtra(WinPlayContract.EXTRA_DEBUG_MODE, false)
        )
    }

    fun finishClean(activity: Activity, playDurationMs: Long) {
        val data = Intent().apply {
            putExtra(WinPlayContract.EXTRA_PLAY_DURATION_MS, playDurationMs)
        }
        activity.setResult(Activity.RESULT_OK, data)
        activity.finish()
    }

    fun finishWithCrash(
        activity: Activity,
        summary: String,
        traceback: String,
        crashOutputDir: File
    ) {
        crashOutputDir.mkdirs()
        val logFile = File(crashOutputDir, "winplay_crash_${System.currentTimeMillis()}.log")
        runCatching { logFile.writeText("$summary\n\n$traceback") }
        val data = Intent().apply {
            putExtra(WinPlayContract.EXTRA_CRASH_LOG_PATH, logFile.absolutePath)
            putExtra(WinPlayContract.EXTRA_CRASH_SUMMARY, summary)
        }
        activity.setResult(Activity.RESULT_CANCELED, data)
        activity.finish()
    }

    fun finishWithException(activity: Activity, throwable: Throwable, crashOutputDir: File) {
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        finishWithCrash(
            activity = activity,
            summary = "${throwable.javaClass.simpleName}: ${throwable.message ?: "Runtime error"}",
            traceback = sw.toString(),
            crashOutputDir = crashOutputDir
        )
    }

    fun parseReturnResult(resultCode: Int, data: Intent?): WinPlayLaunchResult {
        return WinPlayLaunchResult(
            cleanExit = resultCode == Activity.RESULT_OK,
            crashLogPath = data?.getStringExtra(WinPlayContract.EXTRA_CRASH_LOG_PATH),
            crashSummary = data?.getStringExtra(WinPlayContract.EXTRA_CRASH_SUMMARY),
            playDurationMs = data?.getLongExtra(WinPlayContract.EXTRA_PLAY_DURATION_MS, 0L) ?: 0L
        )
    }
}
