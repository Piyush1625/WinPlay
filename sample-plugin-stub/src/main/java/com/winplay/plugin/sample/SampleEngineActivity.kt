package com.winplay.plugin.sample

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.winplay.sdk.WinPlayPluginHelper

/**
 * Reference WinPlay External Engine Plugin Activity.
 *
 * Demonstrates the complete `:winplay-sdk` contract:
 * 1. Receives `com.winplay.action.LAUNCH_ENGINE` intent with full typed [com.winplay.sdk.WinPlayLaunchRequest].
 * 2. Displays received paths, mods, touch layout, gamepad profile, and performance overrides.
 * 3. Returns either a clean session exit (`RESULT_OK` + playtime) or a structured crash log
 *    (`RESULT_CANCELED` + `extra.CRASH_LOG_PATH`) back to WinPlay Core's Crash Viewer.
 */
class SampleEngineActivity : Activity() {

    private var startMs: Long = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startMs = System.currentTimeMillis()

        val request = WinPlayPluginHelper.parseLaunchIntent(intent)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.parseColor("#07090F"))
            setPadding(48, 64, 48, 48)
        }

        val titleView = TextView(this).apply {
            text = "WinPlay Reference Engine Plugin (API v1)"
            setTextColor(Color.parseColor("#22D3EE"))
            textSize = 20f
            setTypeface(Typeface.DEFAULT_BOLD)
        }
        root.addView(titleView)

        val details = if (request == null) {
            "No WinPlayLaunchRequest received. Launch this plugin from WinPlay Core."
        } else {
            buildString {
                appendLine("Game Title     : ${request.gameTitle}")
                appendLine("Engine Version : ${request.engineVersion}")
                appendLine("Game Dir Path  : ${request.gameDirPath}")
                appendLine("Game Dir URI   : ${request.gameDirUri}")
                appendLine("Save Dir Path  : ${request.saveDirPath}")
                appendLine("Active Mods    : ${request.modPaths.size} -> ${request.modPaths}")
                appendLine("Debug Mode     : ${request.debugMode}")
                appendLine("Orientation    : ${request.perfProfile.orientationMode}")
                appendLine("Renderer       : ${request.perfProfile.rendererBackend}")
                appendLine("Touch Controls : ${request.touchLayout.controls.size} specs (opacity=${request.touchLayout.opacity})")
                appendLine("Gamepad Profile: ${request.gamepadProfile.profileName} (${request.gamepadProfile.bindings.size} bindings)")
            }
        }

        val infoView = TextView(this).apply {
            text = details
            setTextColor(Color.parseColor("#E2E8F0"))
            textSize = 13f
            typeface = Typeface.MONOSPACE
            setPadding(0, 28, 0, 28)
        }
        root.addView(infoView)

        val exitCleanBtn = Button(this).apply {
            text = "Simulate Clean Exit (Return Playtime)"
            setOnClickListener {
                WinPlayPluginHelper.finishClean(this@SampleEngineActivity, System.currentTimeMillis() - startMs)
            }
        }
        root.addView(exitCleanBtn)

        val crashBtn = Button(this).apply {
            text = "Simulate Engine Crash (Return Traceback)"
            setOnClickListener {
                val sampleTrace = """
                    I'm sorry, but an uncaught exception occurred.
                    While running game code:
                      File "game/script.rpy", line 42, in script
                        show hero happy
                    Exception: Image 'hero happy' not found in ${request?.gameDirPath ?: "<unknown>"}
                """.trimIndent()
                WinPlayPluginHelper.finishWithCrash(
                    activity = this@SampleEngineActivity,
                    summary = "Simulated Ren'Py ScriptError at game/script.rpy:42",
                    traceback = sampleTrace,
                    crashOutputDir = externalCacheDir ?: cacheDir
                )
            }
        }
        root.addView(crashBtn)

        val scroll = ScrollView(this).apply { addView(root) }
        setContentView(scroll)
    }
}
