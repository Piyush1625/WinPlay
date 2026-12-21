package com.winplay.core.runtime

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Process
import android.widget.Toast
import org.renpy.android.PythonSDLActivity
import org.renpy.android.WinPlayRenPyBuildInfo
import java.io.File

/**
 * Built-In Native ARM64 Ren'Py 8.6.1 Runtime Activity (All-In-One WinPlay Core).
 *
 * Runs official open-source Ren'Py Python 3.12 + SDL2 + OpenGL ES (`librenpython.so`)
 * directly inside WinPlay's own APK in an isolated `:renpy` process:
 * - Zero separate app installed in the Android launcher
 * - Zero `game.zip` packing (reads `.rpa`, `.rpy`, `.rpyc`, images & audio directly from POSIX storage)
 * - Zero Android WebView renderer OOM crashes on large PC visual novels
 */
class NativeRenPyActivity : PythonSDLActivity() {

    private var gameDirPath: String = ""
    private var saveDirPath: String = ""
    private var gameTitle: String = "Ren'Py Game"

    override fun onCreate(savedInstanceState: Bundle?) {
        gameDirPath = intent.getStringExtra(EXTRA_GAME_DIR).orEmpty()
        saveDirPath = intent.getStringExtra(EXTRA_SAVE_DIR).orEmpty()
        gameTitle = intent.getStringExtra(EXTRA_GAME_TITLE).orEmpty().ifBlank { "Ren'Py Game" }

        if (!WinPlayRenPyBuildInfo.IS_BUNDLED) {
            super.onCreate(savedInstanceState)
            Toast.makeText(
                this,
                "Embedded native Ren'Py runtime is only included in CI release APKs.",
                Toast.LENGTH_LONG
            ).show()
            finish()
            return
        }

        if (gameDirPath.isBlank() || !File(gameDirPath).isDirectory) {
            super.onCreate(savedInstanceState)
            Toast.makeText(
                this,
                "Game folder unreadable: $gameDirPath. Enable All Files Access in WinPlay Settings.",
                Toast.LENGTH_LONG
            ).show()
            finish()
            return
        }

        super.onCreate(savedInstanceState)
    }

    override fun preparePython() {
        super.preparePython()
        val root = File(gameDirPath)
        val gameSubdir = RenPyWebPackBuilder.findPosixGameDir(root) ?: File(root, "game")
        val resolvedBase = gameSubdir.parentFile ?: root
        val resolvedSaves = saveDirPath.takeIf { it.isNotBlank() }
            ?: File(gameSubdir, "saves").apply { mkdirs() }.absolutePath

        nativeSetEnv("WINPLAY_GAME_DIR", resolvedBase.absolutePath)
        nativeSetEnv("WINPLAY_GAME_SUBDIR", gameSubdir.absolutePath)
        nativeSetEnv("WINPLAY_SAVE_DIR", resolvedSaves)
        nativeSetEnv("WINPLAY_GAME_TITLE", gameTitle)
        nativeSetEnv("RENPY_PROJECT_GAME_DIR", gameSubdir.absolutePath)
    }

    override fun onDestroy() {
        super.onDestroy()
        // Dedicated `:renpy` process: cleanly release native SDL2/Python heap when returning to WinPlay Library.
        if (WinPlayRenPyBuildInfo.IS_BUNDLED && isFinishing) {
            Process.killProcess(Process.myPid())
        }
    }

    companion object {
        const val EXTRA_GAME_DIR = "com.winplay.native_renpy.GAME_DIR"
        const val EXTRA_SAVE_DIR = "com.winplay.native_renpy.SAVE_DIR"
        const val EXTRA_GAME_TITLE = "com.winplay.native_renpy.GAME_TITLE"

        fun isBundled(): Boolean = WinPlayRenPyBuildInfo.IS_BUNDLED

        fun createIntent(
            context: Context,
            gameDirPath: String,
            saveDirPath: String,
            gameTitle: String
        ): Intent = Intent(context, NativeRenPyActivity::class.java).apply {
            putExtra(EXTRA_GAME_DIR, gameDirPath)
            putExtra(EXTRA_SAVE_DIR, saveDirPath)
            putExtra(EXTRA_GAME_TITLE, gameTitle)
        }
    }
}
