package com.winplay.core.plugin

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import java.io.File

data class WindowsContainerApp(
    val packageName: String,
    val displayName: String,
    val description: String,
    val installed: Boolean
)

class WindowsHandoffManager(private val context: Context) {

    private val knownContainers = listOf(
        Triple("com.winlator", "Winlator", "Official Box64 + Wine + Turnip DXVK container"),
        Triple("com.winlator.cmod", "Winlator CMod", "Community Mod with Glibc & controller enhancements"),
        Triple("com.winlator.glibc", "Winlator Glibc", "Glibc runtime fork for high Unity/Unreal compatibility"),
        Triple("com.winlator.frost", "Winlator Frost", "Performance-tuned Winlator fork"),
        Triple("com.winlator.debug", "Winlator Dev", "Debug/nightly Winlator build"),
        Triple("com.xiaoji.egggame", "GameHub", "Turnkey Proton/Wine mobile PC game runner"),
        Triple("com.gamehub.app", "GameHub", "Mobile Windows container runner"),
        Triple("com.termux.x11", "Mobox / Termux:X11", "Termux Box64 + Wine X11 display bridge")
    )

    fun detectInstalledContainers(): List<WindowsContainerApp> {
        return knownContainers.map { (pkg, name, desc) ->
            WindowsContainerApp(
                packageName = pkg,
                displayName = name,
                description = desc,
                installed = isPackageInstalled(pkg)
            )
        }.filter { it.installed }
    }

    fun launchHandoff(containerPackage: String, exeAbsolutePath: String, gameTitle: String): Result<String> {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("WinPlay Windows EXE Path", exeAbsolutePath))

        val launchIntent = context.packageManager.getLaunchIntentForPackage(containerPackage)?.apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            putExtra("winplay.exe_path", exeAbsolutePath)
            putExtra("winplay.game_title", gameTitle)
        } ?: return Result.failure(IllegalStateException("Container $containerPackage is not installed."))

        return runCatching {
            context.startActivity(launchIntent)
            "Launched $containerPackage • Copied .exe path to clipboard"
        }
    }

    fun generateWinlatorDesktopFile(gameTitle: String, exeAbsolutePath: String): Result<File> = runCatching {
        val outDir = File(context.getExternalFilesDir(null) ?: context.filesDir, "winlator_shortcuts").apply { mkdirs() }
        val safeName = gameTitle.replace(Regex("[^a-zA-Z0-9._ -]"), "_").trim().ifBlank { "WinPlayGame" }
        val winePath = exeAbsolutePath
            .replace("/storage/emulated/0/", "D:\\")
            .replace('/', '\\')
        val outFile = File(outDir, "$safeName.desktop")
        outFile.writeText(
            """
            [Desktop Entry]
            Name=$gameTitle
            Exec=env WINEPREFIX="/home/xuser/.wine" wine "$winePath"
            Type=Application
            StartupNotify=true
            """.trimIndent() + "\n",
            Charsets.UTF_8
        )
        outFile
    }

    @Suppress("DEPRECATION")
    private fun isPackageInstalled(packageName: String): Boolean {
        return runCatching {
            val pm = context.packageManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                pm.getPackageInfo(packageName, 0)
            }
            true
        }.getOrDefault(false)
    }
}
