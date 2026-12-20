package com.winplay.core.runtime

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import coil.compose.AsyncImage
import com.winplay.core.WinPlayApp
import com.winplay.core.data.db.GameEntity
import com.winplay.core.scanner.EngineType
import com.winplay.core.ui.components.GamepadMapperDialog
import com.winplay.core.ui.components.PlasmaButtonStyle
import com.winplay.core.ui.components.VirtualTouchOverlay
import com.winplay.core.ui.components.WinPlayAnimatedProgressBar
import com.winplay.core.ui.components.WinPlayFilterPill
import com.winplay.core.ui.components.WinPlayGlassCard
import com.winplay.core.ui.components.WinPlayGroupDivider
import com.winplay.core.ui.components.WinPlayGroupedCard
import com.winplay.core.ui.components.WinPlayPlasmaButton
import com.winplay.core.ui.components.WinPlayProceduralCover
import com.winplay.core.ui.components.WinPlayToggle
import com.winplay.core.ui.theme.WinPlayColors
import com.winplay.core.ui.theme.WinPlayTheme
import com.winplay.sdk.WinPlayCheatProfile
import com.winplay.sdk.WinPlayGamepadProfile
import com.winplay.sdk.WinPlayJson
import com.winplay.sdk.WinPlayPerformanceProfile
import com.winplay.sdk.WinPlayTouchLayout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Pure Black AMOLED Universal Game Runner Host Activity.
 *
 * - Hosts RPG Maker MV/MZ, Ren'Py 8.x/7.x (with POSIX + Android SAF fallback packing),
 *   HTML5/Twine/Tyrano/Unity WebGL, and Offline Flash (.swf).
 * - Stealth transparent corner triggers keep the gameplay canvas clean while offering 1-tap
 *   access to the Live Cheat Engine and Console Tools Drawer.
 * - Never renders virtual touch controls over boot splash or error screens.
 */
class GameRunnerActivity : ComponentActivity() {

    private var webView: WebView? = null
    private var localServer: LocalGameServer? = null
    private var gamepadMonitor: ConnectedGamepadMonitor? = null
    private var gamepadProcessor: GamepadEventProcessor? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var currentBridge: NodeJsPolyfillBridge? = null

    private val activeGameState = mutableStateOf<GameEntity?>(null)
    private var sessionStartMs: Long = 0L

    private val consoleLogs = mutableStateListOf<RuntimeConsoleEntry>()
    private val liveFps = mutableIntStateOf(0)
    private val rpgState = mutableStateOf(RpgMakerLiveState())
    private val touchLayoutState = mutableStateOf(WinPlayTouchLayout.defaultLayout())
    private val gamepadProfileState = mutableStateOf(WinPlayGamepadProfile.defaultRpgMaker())
    private val perfProfileState = mutableStateOf(WinPlayPerformanceProfile())
    private val cheatProfileState = mutableStateOf(WinPlayCheatProfile())
    private val launchUrlState = mutableStateOf<String?>(null)
    private val loadErrorState = mutableStateOf<String?>(null)
    private val engineReadyState = mutableStateOf(false)
    private val bootProgressState = mutableFloatStateOf(0.06f)
    private val bootStatusState = mutableStateOf("Initializing WinPlay engine...")
    private val activeModCountState = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enterImmersiveMode()
        requestGameAudioFocus()

        val gameId = intent.getStringExtra(EXTRA_GAME_ID)
        val openEditorImmediately = intent.getBooleanExtra(EXTRA_OPEN_LAYOUT_EDITOR, false)
        val openCheatsImmediately = intent.getBooleanExtra(EXTRA_OPEN_CHEATS_DRAWER, false)
        if (gameId.isNullOrBlank()) {
            finish()
            return
        }

        val monitor = ConnectedGamepadMonitor(this).also { it.start() }
        gamepadMonitor = monitor
        sessionStartMs = System.currentTimeMillis()
        val app = WinPlayApp.from(this)

        setContent {
            WinPlayTheme(darkTheme = true) {
                val gameSnapshot = activeGameState.value
                val bridgeSnapshot = currentBridge
                if (gameSnapshot == null || (bridgeSnapshot == null && loadErrorState.value == null)) {
                    AmoledBootSplash(
                        game = gameSnapshot,
                        status = bootStatusState.value,
                        progress = bootProgressState.floatValue,
                        activeModCount = activeModCountState.intValue,
                        cheatsArmed = cheatProfileState.value.masterEnabled,
                        errorCount = consoleLogs.count { it.level == "ERROR" || it.level == "CRASH" },
                        onOpenLogs = null,
                        onCancel = { finish() }
                    )
                } else {
                    GameRunnerHostScreen(
                        game = gameSnapshot,
                        launchUrl = launchUrlState.value,
                        loadError = loadErrorState.value,
                        engineReady = engineReadyState.value,
                        bootProgress = bootProgressState.floatValue,
                        bootStatus = bootStatusState.value,
                        bridge = bridgeSnapshot,
                        fps = liveFps.intValue,
                        activeModCount = activeModCountState.intValue,
                        touchLayout = touchLayoutState.value,
                        gamepadProfile = gamepadProfileState.value,
                        perfProfile = perfProfileState.value,
                        cheatProfile = cheatProfileState.value,
                        rpgState = rpgState.value,
                        consoleLogs = consoleLogs,
                        controllersFlow = monitor.controllers,
                        initialEditing = openEditorImmediately,
                        initialCheatsDrawer = openCheatsImmediately,
                        onAttachWebView = { wv -> webView = wv },
                        onNonRenPyPageFinished = {
                            val eng = EngineType.byId(gameSnapshot.engineTypeId)
                            if (eng != EngineType.RENPY_8 && eng != EngineType.RENPY_7) {
                                webView?.postDelayed({
                                    if (!engineReadyState.value) {
                                        bootProgressState.floatValue = 1f
                                        engineReadyState.value = true
                                    }
                                }, 900L)
                            }
                        },
                        onVirtualKey = { domKey, code, down -> injectVirtualKey(domKey, code, down) },
                        onTouchLayoutChanged = { updated -> touchLayoutState.value = updated },
                        onSaveTouchLayout = {
                            lifecycleScope.launch {
                                app.repository.updateTouchLayout(gameSnapshot.id, touchLayoutState.value)
                                Toast.makeText(this@GameRunnerActivity, "Button layout saved", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onSaveGamepadProfile = { updated ->
                            gamepadProfileState.value = updated
                            gamepadProcessor?.updateProfile(updated)
                            lifecycleScope.launch {
                                app.repository.updateGamepadProfile(gameSnapshot.id, updated)
                                Toast.makeText(this@GameRunnerActivity, "Controller profile saved", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onUpdateCheatProfile = { updated ->
                            cheatProfileState.value = updated
                            pushCheatProfileToWebView(updated)
                            lifecycleScope.launch {
                                app.repository.updateCheatProfile(gameSnapshot.id, updated)
                            }
                        },
                        onTriggerCheatAction = { action, value ->
                            webView?.evaluateJavascript(
                                "window.__winplayTriggerCheatAction && window.__winplayTriggerCheatAction('$action', $value);",
                                null
                            )
                            Toast.makeText(this@GameRunnerActivity, "Cheat injected", Toast.LENGTH_SHORT).show()
                        },
                        onRefreshRpgState = {
                            webView?.evaluateJavascript("window.__winplayGetRpgState && window.__winplayGetRpgState();", null)
                        },
                        onPatchRpgState = { kind, idStr, value ->
                            val safeId = idStr.replace("'", "\\'")
                            val safeVal = value.replace("'", "\\'")
                            val argId = if (kind == "renpy_var") "'$safeId'" else safeId.ifBlank { "0" }
                            webView?.evaluateJavascript(
                                "window.__winplayPatchRpgState && window.__winplayPatchRpgState('$kind', $argId, '$safeVal');",
                                null
                            )
                        },
                        onQuickSaveBackup = {
                            lifecycleScope.launch {
                                val res = app.repository.createSaveSnapshot(gameSnapshot, "In-Game Snapshot")
                                val msg = if (res.isSuccess) "Save ZIP backed up" else "No save files found yet"
                                Toast.makeText(this@GameRunnerActivity, msg, Toast.LENGTH_SHORT).show()
                            }
                        },
                        onCaptureScreenshot = { captureGameScreenshot(gameSnapshot.title) },
                        onToggleSoftKeyboard = { toggleSoftKeyboard() },
                        onCopyLogs = {
                            val text = consoleLogs.joinToString("\n") { "[${it.level}] ${it.message}" }
                            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("WinPlay Console Log", text))
                            Toast.makeText(this@GameRunnerActivity, "Copied ${consoleLogs.size} lines", Toast.LENGTH_SHORT).show()
                        },
                        onReload = {
                            engineReadyState.value = false
                            bootProgressState.floatValue = 0.54f
                            bootStatusState.value = "Reloading game engine..."
                            webView?.reload()
                        },
                        onExit = { finish() }
                    )
                }
            }
        }

        lifecycleScope.launch {
            val game = app.repository.getGameById(gameId)
            if (game == null) {
                Toast.makeText(this@GameRunnerActivity, "Game not found", Toast.LENGTH_SHORT).show()
                finish()
                return@launch
            }
            activeGameState.value = game
            val appSettings = app.settingsStore.settings.first()
            val perf = game.perfProfile().let { p ->
                p.copy(showFpsHud = p.showFpsHud && appSettings.defaultShowFpsHud)
            }
            val touch = game.touchLayout()
            val pad = game.gamepadProfile()
            val rawCheat = game.cheatProfile()
            val effectiveCheat = if (!rawCheat.masterEnabled && appSettings.globalCheatProfile.masterEnabled) {
                appSettings.globalCheatProfile
            } else {
                rawCheat
            }

            perfProfileState.value = perf
            touchLayoutState.value = touch
            gamepadProfileState.value = pad
            cheatProfileState.value = effectiveCheat
            gamepadProcessor = GamepadEventProcessor(pad)
            applyOrientation(perf.orientationMode)

            bootProgressState.floatValue = 0.14f
            bootStatusState.value = "Indexing game files & mod layers..."

            val enabledMods = app.repository.getEnabledModsForGame(game.id)
            val modDirs = enabledMods.map { File(it.modDirPath) }.filter { it.isDirectory }
            val gameRoot = File(game.rootPath)
            val isWwwSubdir = game.entryRelativePath.startsWith("www/", ignoreCase = true) &&
                File(gameRoot, "www").isDirectory
            val contentRoot = if (isWwwSubdir) File(gameRoot, "www") else gameRoot
            val serverEntry = if (isWwwSubdir) game.entryRelativePath.removePrefix("www/") else game.entryRelativePath

            val vfs = withContext(Dispatchers.IO) {
                ModOverlayVfs(baseDir = contentRoot, modDirs = modDirs, caseInsensitive = perf.enableCaseInsensitiveVfs)
            }
            activeModCountState.intValue = enabledMods.size

            val saveDir = File(game.saveDirPath).apply { mkdirs() }
            currentBridge = NodeJsPolyfillBridge(
                vfs = vfs,
                gameRootDir = gameRoot,
                saveDir = saveDir,
                onConsoleLog = { entry ->
                    runOnUiThread {
                        if (consoleLogs.size > 300) consoleLogs.removeAt(0)
                        consoleLogs.add(entry)
                    }
                },
                onFpsUpdate = { fps -> runOnUiThread { liveFps.intValue = fps } },
                onRpgStateSnapshot = { state -> runOnUiThread { rpgState.value = state } },
                onBootProgress = { webFraction, stage ->
                    runOnUiThread {
                        if (!engineReadyState.value) {
                            val mapped = 0.52f + webFraction.coerceIn(0f, 1f) * 0.46f
                            if (mapped >= bootProgressState.floatValue) {
                                bootProgressState.floatValue = mapped
                            }
                            if (stage.isNotBlank()) bootStatusState.value = stage
                        }
                    }
                },
                onEngineReady = {
                    runOnUiThread {
                        bootProgressState.floatValue = 1.0f
                        bootStatusState.value = "Ready"
                        engineReadyState.value = true
                    }
                },
                onBootError = { msg ->
                    runOnUiThread {
                        if (!engineReadyState.value && loadErrorState.value == null) {
                            loadErrorState.value = msg
                        }
                    }
                }
            )

            val engineType = EngineType.byId(game.engineTypeId)
            var runtimePackDir: File? = null
            var renpyZip: File? = null

            if (engineType == EngineType.RENPY_8 || engineType == EngineType.RENPY_7) {
                runtimePackDir = app.runtimePacks.getRuntimeDir(engineType.pluginEngineId)
                    ?: app.runtimePacks.getRuntimeDir(EngineType.RENPY_8.pluginEngineId)
                if (runtimePackDir == null) {
                    loadErrorState.value = "Ren'Py Engine Pack not installed. Open Engines and tap Download on 'Ren'Py 8.3 Instant Engine Pack'."
                    return@launch
                }
                bootStatusState.value = "Mounting Ren'Py game assets..."
                val packRes = withContext(Dispatchers.IO) {
                    RenPyWebPackBuilder.buildOrReuseGameZip(
                        gameId = game.id,
                        gameRoot = gameRoot,
                        modDirs = modDirs,
                        cacheRoot = cacheDir,
                        context = this@GameRunnerActivity,
                        treeUriString = game.treeUri,
                        onProgress = { p, label ->
                            runOnUiThread {
                                bootProgressState.floatValue = 0.14f + p * 0.34f
                                bootStatusState.value = label
                            }
                        }
                    )
                }
                if (packRes.isFailure) {
                    loadErrorState.value = packRes.exceptionOrNull()?.message ?: "Could not package Ren'Py game folder."
                    return@launch
                }
                renpyZip = packRes.getOrThrow()
            } else if (engineType == EngineType.FLASH_SWF) {
                runtimePackDir = app.runtimePacks.getRuntimeDir(EngineType.FLASH_SWF.pluginEngineId)
            }

            bootProgressState.floatValue = 0.50f
            bootStatusState.value = if (engineType == EngineType.RENPY_8 || engineType == EngineType.RENPY_7) {
                "Starting Ren'Py WebAssembly runtime..."
            } else {
                "Booting embedded game engine..."
            }

            val isRpgMakerWeb = engineType == EngineType.RPG_MAKER_MV || engineType == EngineType.RPG_MAKER_MZ
            val server = LocalGameServer(
                vfs = vfs,
                entryRelativePath = serverEntry,
                isFlashSwf = engineType == EngineType.FLASH_SWF,
                perfProfile = perf,
                initialCheatProfile = effectiveCheat,
                injectNodeNwPolyfill = isRpgMakerWeb,
                runtimePackDir = runtimePackDir,
                renpyGameZip = renpyZip,
                preferredPort = LocalGameServer.deterministicPortForGame(game.id)
            )
            val url = withContext(Dispatchers.IO) {
                runCatching { server.start() }
            }.getOrElse { err ->
                loadErrorState.value = "Server startup failed: ${err.message}"
                null
            }
            localServer = server
            launchUrlState.value = url
        }
    }

    private fun pushCheatProfileToWebView(profile: WinPlayCheatProfile) {
        val wv = webView ?: return
        val encoded = WinPlayJson.encodeToString(WinPlayCheatProfile.serializer(), profile)
            .replace("\\", "\\\\")
            .replace("'", "\\'")
        wv.post {
            wv.evaluateJavascript("window.__winplayUpdateCheats && window.__winplayUpdateCheats('$encoded');", null)
        }
    }

    private fun captureGameScreenshot(gameTitle: String) {
        val wv = webView ?: return
        runCatching {
            val bmp = Bitmap.createBitmap(wv.width.coerceAtLeast(1), wv.height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            wv.draw(canvas)
            val outDir = File(getExternalFilesDir(android.os.Environment.DIRECTORY_PICTURES) ?: filesDir, "WinPlay").apply { mkdirs() }
            val safeTitle = gameTitle.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(30)
            val outFile = File(outDir, "${safeTitle}_${System.currentTimeMillis()}.png")
            FileOutputStream(outFile).use { fos -> bmp.compress(Bitmap.CompressFormat.PNG, 100, fos) }
            bmp.recycle()
            Toast.makeText(this, "Saved screenshot: ${outFile.name}", Toast.LENGTH_SHORT).show()
        }.onFailure { err ->
            Toast.makeText(this, "Screenshot failed: ${err.message}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun toggleSoftKeyboard() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        webView?.requestFocus()
        @Suppress("DEPRECATION")
        imm.toggleSoftInput(InputMethodManager.SHOW_FORCED, 0)
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        val processor = gamepadProcessor
        if (processor != null && GamepadEventProcessor.isGamepadSource(event.source)) {
            val mapped = processor.processAndroidKeyEvent(event)
            if (mapped.isNotEmpty()) {
                mapped.forEach { ev -> injectVirtualKey(ev.domKey, ev.legacyKeyCode, ev.isDown) }
                return true
            }
        }
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
        val processor = gamepadProcessor
        if (processor != null) {
            val mapped = processor.processAndroidMotionEvent(event)
            if (mapped.isNotEmpty()) {
                mapped.forEach { ev -> injectVirtualKey(ev.domKey, ev.legacyKeyCode, ev.isDown) }
                return true
            }
        }
        return super.dispatchGenericMotionEvent(event)
    }

    private fun injectVirtualKey(domKey: String, legacyKeyCode: Int, isDown: Boolean) {
        val wv = webView ?: return
        val safeKey = domKey.replace("'", "\\'")
        wv.post {
            wv.evaluateJavascript("window.__winplayInjectKey && window.__winplayInjectKey('$safeKey', $legacyKeyCode, $isDown);", null)
        }
    }

    private fun applyOrientation(mode: String) {
        requestedOrientation = when (mode.uppercase()) {
            "LANDSCAPE" -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            "PORTRAIT" -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            else -> ActivityInfo.SCREEN_ORIENTATION_FULL_USER
        }
    }

    private fun enterImmersiveMode() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.hide(WindowInsetsCompat.Type.systemBars())
        controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    private fun requestGameAudioFocus() {
        val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()
        val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(attrs)
            .setOnAudioFocusChangeListener { }
            .build()
        audioFocusRequest = req
        runCatching { am.requestAudioFocus(req) }
    }

    override fun onPause() { super.onPause(); webView?.onPause() }
    override fun onResume() { super.onResume(); enterImmersiveMode(); webView?.onResume() }

    override fun onDestroy() {
        val game = activeGameState.value
        val elapsed = (System.currentTimeMillis() - sessionStartMs).coerceAtLeast(0L)
        if (game != null && elapsed > 1000L) {
            val app = WinPlayApp.from(this)
            val crashes = consoleLogs.filter { it.level == "CRASH" || it.level == "ERROR" }
            app.applicationScope.launch {
                app.repository.recordSession(game.id, elapsed)
                if (crashes.isNotEmpty()) {
                    app.repository.saveCrashLog(
                        gameId = game.id,
                        engineId = game.engineTypeId,
                        summary = crashes.last().message.take(180),
                        traceback = crashes.joinToString("\n") { "[${it.level}] ${it.message}" }
                    )
                }
            }
        }
        audioFocusRequest?.let { req ->
            runCatching { (getSystemService(Context.AUDIO_SERVICE) as AudioManager).abandonAudioFocusRequest(req) }
        }
        gamepadMonitor?.stop()
        webView?.apply {
            stopLoading()
            removeJavascriptInterface(NodeJsPolyfillBridge.JS_BRIDGE_NAME)
            destroy()
        }
        webView = null
        localServer?.stop()
        localServer = null
        super.onDestroy()
    }

    companion object {
        const val EXTRA_GAME_ID = "winplay.extra.GAME_ID"
        const val EXTRA_OPEN_LAYOUT_EDITOR = "winplay.extra.OPEN_LAYOUT_EDITOR"
        const val EXTRA_OPEN_CHEATS_DRAWER = "winplay.extra.OPEN_CHEATS_DRAWER"

        fun createIntent(
            context: Context,
            gameId: String,
            openLayoutEditor: Boolean = false,
            openCheatsDrawer: Boolean = false
        ): Intent = Intent(context, GameRunnerActivity::class.java).apply {
            putExtra(EXTRA_GAME_ID, gameId)
            putExtra(EXTRA_OPEN_LAYOUT_EDITOR, openLayoutEditor)
            putExtra(EXTRA_OPEN_CHEATS_DRAWER, openCheatsDrawer)
        }
    }
}

@Composable
private fun AmoledBootSplash(
    game: GameEntity?,
    status: String,
    progress: Float,
    activeModCount: Int,
    cheatsArmed: Boolean,
    errorCount: Int = 0,
    onOpenLogs: (() -> Unit)? = null,
    onCancel: () -> Unit
) {
    val engine = remember(game?.engineTypeId) { game?.let { EngineType.byId(it.engineTypeId) } }
    val pct = (progress * 100f).toInt().coerceIn(0, 100)
    val stage1Done = progress >= 0.14f
    val stage2Done = progress >= 0.50f
    val stage3Done = progress >= 0.99f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WinPlayColors.AmoledBlack)
            .padding(24.dp)
    ) {
        // Subtle top-right action cluster (Error Logs pill if errors occur + Cancel exit)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.align(Alignment.TopEnd)
        ) {
            if (errorCount > 0 && onOpenLogs != null) {
                WinPlayFilterPill(
                    label = "Logs ($errorCount)",
                    selected = true,
                    onClick = onOpenLogs,
                    accentColor = WinPlayColors.StatusRed
                )
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(WinPlayColors.SurfaceLow)
                    .border(1.dp, WinPlayColors.HairlineBorder, CircleShape)
                    .clickable(onClick = onCancel)
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Cancel Launch", tint = WinPlayColors.TextSecondary, modifier = Modifier.size(16.dp))
            }
        }

        // Structured Horizontal Console Launch Card (SINGLE unified loading experience)
        WinPlayGlassCard(
            cornerRadius = 18.dp,
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth(0.86f)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier.fillMaxWidth().padding(20.dp)
            ) {
                // Left: Cover Art Inside Circular Progress Ring
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(92.dp)) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawArc(
                            color = WinPlayColors.HairlineBorder,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = Color.White,
                            startAngle = -90f,
                            sweepAngle = 360f * progress.coerceIn(0.04f, 1f),
                            useCenter = false,
                            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(76.dp)
                            .clip(CircleShape)
                            .border(1.dp, WinPlayColors.HairlineBorder, CircleShape)
                    ) {
                        val cover = game?.coverPath?.let { File(it) }?.takeIf { it.isFile }
                        if (cover != null) {
                            AsyncImage(model = cover, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        } else {
                            WinPlayProceduralCover(
                                title = game?.title ?: "WP",
                                engineBadge = engine?.shortBadge ?: "CORE",
                                accent = Color(engine?.accentHex ?: 0xFF3B82F6),
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }

                // Right: Unified 3-Stage Launch Pipeline
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = game?.title ?: "Preparing Engine",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "$pct%",
                            color = Color.White,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        BootMetaChip(engine?.shortBadge ?: "ENGINE", WinPlayColors.TextPrimary)
                        if (activeModCount > 0) BootMetaChip("$activeModCount MODS", WinPlayColors.AccentBlue)
                        if (cheatsArmed) BootMetaChip("TRAINER ARMED", WinPlayColors.StatusGold)
                    }

                    WinPlayAnimatedProgressBar(progress = progress, accent = WinPlayColors.AccentWhite)

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        BootStageRow(
                            label = "Storage & mod layers indexed",
                            done = stage1Done,
                            active = !stage1Done
                        )
                        BootStageRow(
                            label = if (!stage2Done && stage1Done) status else "Game assets mounted & local server live",
                            done = stage2Done,
                            active = stage1Done && !stage2Done
                        )
                        BootStageRow(
                            label = if (stage2Done && !stage3Done) status else "Initialize runtime & render first frame",
                            done = stage3Done,
                            active = stage2Done && !stage3Done
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BootMetaChip(text: String, tint: Color) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(6.dp))
            .background(WinPlayColors.SurfaceMid)
            .border(1.dp, WinPlayColors.HairlineBorder, RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 2.dp)
    ) {
        Text(text, color = tint, fontSize = 9.5.sp, fontWeight = FontWeight.Medium, fontFamily = FontFamily.Monospace)
    }
}

@Composable
private fun BootStageRow(label: String, done: Boolean, active: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(
            imageVector = if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = null,
            tint = when {
                done -> WinPlayColors.StatusGreen
                active -> Color.White
                else -> WinPlayColors.TextMuted
            },
            modifier = Modifier.size(12.dp)
        )
        Text(
            text = label,
            color = when {
                done -> WinPlayColors.TextSecondary
                active -> Color.White
                else -> WinPlayColors.TextMuted
            },
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun GameRunnerHostScreen(
    game: GameEntity,
    launchUrl: String?,
    loadError: String?,
    engineReady: Boolean,
    bootProgress: Float,
    bootStatus: String,
    bridge: NodeJsPolyfillBridge?,
    fps: Int,
    activeModCount: Int,
    touchLayout: WinPlayTouchLayout,
    gamepadProfile: WinPlayGamepadProfile,
    perfProfile: WinPlayPerformanceProfile,
    cheatProfile: WinPlayCheatProfile,
    rpgState: RpgMakerLiveState,
    consoleLogs: List<RuntimeConsoleEntry>,
    controllersFlow: kotlinx.coroutines.flow.StateFlow<List<ConnectedControllerInfo>>,
    initialEditing: Boolean,
    initialCheatsDrawer: Boolean,
    onAttachWebView: (WebView) -> Unit,
    onNonRenPyPageFinished: () -> Unit,
    onVirtualKey: (String, Int, Boolean) -> Unit,
    onTouchLayoutChanged: (WinPlayTouchLayout) -> Unit,
    onSaveTouchLayout: () -> Unit,
    onSaveGamepadProfile: (WinPlayGamepadProfile) -> Unit,
    onUpdateCheatProfile: (WinPlayCheatProfile) -> Unit,
    onTriggerCheatAction: (String, Long) -> Unit,
    onRefreshRpgState: () -> Unit,
    onPatchRpgState: (String, String, String) -> Unit,
    onQuickSaveBackup: () -> Unit,
    onCaptureScreenshot: () -> Unit,
    onToggleSoftKeyboard: () -> Unit,
    onCopyLogs: () -> Unit,
    onReload: () -> Unit,
    onExit: () -> Unit
) {
    val controllers by controllersFlow.collectAsState()
    var isEditingLayout by remember { mutableStateOf(false) }
    var drawerOpen by remember { mutableStateOf(false) }
    var drawerTab by remember { mutableIntStateOf(if (initialCheatsDrawer) 1 else 0) }
    var showGamepadDialog by remember { mutableStateOf(false) }

    LaunchedEffect(engineReady) {
        if (engineReady) {
            if (initialEditing) isEditingLayout = true
            if (initialCheatsDrawer) {
                drawerTab = 1
                drawerOpen = true
                onRefreshRpgState()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WinPlayColors.AmoledBlack)
    ) {
        if (loadError != null) {
            // Clean Pure Black Error Card — ZERO virtual buttons overlapping!
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize().padding(24.dp)
            ) {
                WinPlayGlassCard(accentColor = WinPlayColors.StatusRed, cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth(0.84f)) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth().padding(20.dp)
                    ) {
                        Text("Runtime Setup Required", color = WinPlayColors.StatusRed, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                        Text(loadError, color = WinPlayColors.TextSecondary, fontSize = 12.sp)
                        Spacer(Modifier.height(2.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (consoleLogs.isNotEmpty()) {
                                WinPlayPlasmaButton(text = "Copy Logs", onClick = onCopyLogs, icon = Icons.Rounded.ContentCopy, style = PlasmaButtonStyle.GHOST, compact = true)
                            }
                            WinPlayPlasmaButton(text = "Return to WinPlay", onClick = onExit, style = PlasmaButtonStyle.PRIMARY, compact = true)
                        }
                    }
                }
            }
            return@Box
        }

        // 1. Live WebView Engine Layer (mounts immediately as soon as local server starts; loads cleanly under the single boot screen!)
        if (launchUrl != null && bridge != null) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        setBackgroundColor(AndroidColor.BLACK)
                        setLayerType(
                            if (perfProfile.rendererBackend == "SOFTWARE") View.LAYER_TYPE_SOFTWARE else View.LAYER_TYPE_HARDWARE,
                            null
                        )
                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            databaseEnabled = true
                            allowFileAccess = true
                            allowContentAccess = true
                            mediaPlaybackRequiresUserGesture = false
                            cacheMode = WebSettings.LOAD_NO_CACHE
                            useWideViewPort = true
                            loadWithOverviewMode = true
                            setSupportZoom(false)
                            if (perfProfile.customUserAgent.isNotBlank()) userAgentString = perfProfile.customUserAgent
                        }
                        addJavascriptInterface(bridge, NodeJsPolyfillBridge.JS_BRIDGE_NAME)
                        webChromeClient = object : WebChromeClient() {
                            override fun onConsoleMessage(cm: ConsoleMessage?): Boolean {
                                if (cm != null && cm.messageLevel() != ConsoleMessage.MessageLevel.LOG) {
                                    bridge.reportConsoleMessage(cm.messageLevel().name, "${cm.message()} (${cm.lineNumber()})")
                                }
                                return true
                            }
                        }
                        webViewClient = object : WebViewClient() {
                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                onNonRenPyPageFinished()
                            }

                            override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                                if (request?.isForMainFrame == true) {
                                    bridge.reportConsoleMessage("CRASH", "WebView error ${error?.errorCode}: ${error?.description}")
                                }
                            }
                        }
                        onAttachWebView(this)
                        loadUrl(launchUrl)
                    }
                }
            )
        }

        // 2. Virtual Touch Controls & Stealth Corner Triggers ONLY appear AFTER the engine renders its first frame!
        if (engineReady) {
            VirtualTouchOverlay(
                layout = touchLayout,
                isEditing = isEditingLayout,
                hasPhysicalController = controllers.isNotEmpty(),
                onVirtualKey = onVirtualKey,
                onLayoutChanged = onTouchLayoutChanged,
                onFinishEditing = {
                    isEditingLayout = false
                    onSaveTouchLayout()
                }
            )
        }

        // STEALTH TRANSPARENT CORNER TRIGGERS (Only when game is live & playable!)
        if (engineReady && !isEditingLayout && !drawerOpen) {
            // 1. Subtle Top-Left Menu Handle + Optional Minimal FPS Counter
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp)
                    .alpha(0.28f)
                    .clip(CircleShape)
                    .background(Color(0xCC000000))
                    .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                    .clickable {
                        drawerTab = 0
                        drawerOpen = true
                        onRefreshRpgState()
                    }
                    .padding(horizontal = 9.dp, vertical = 5.dp)
            ) {
                Icon(Icons.Rounded.Menu, contentDescription = "Menu", tint = Color.White, modifier = Modifier.size(14.dp))
                if (perfProfile.showFpsHud) {
                    Spacer(Modifier.width(5.dp))
                    Text("${fps}fps", color = Color.White, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                }
            }

            // 2. Stealth Transparent Corner CHEAT Trigger (whisper-subtle in user-selected corner!)
            val cheatCornerAlignment = when (cheatProfile.stealthCornerPosition.uppercase()) {
                "TOP_LEFT" -> Alignment.TopStart
                "BOTTOM_RIGHT" -> Alignment.BottomEnd
                "BOTTOM_LEFT" -> Alignment.BottomStart
                else -> Alignment.TopEnd
            }
            val cheatAlpha = cheatProfile.stealthCornerOpacity.coerceIn(0.06f, 0.85f)

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(cheatCornerAlignment)
                    .padding(
                        top = if (cheatProfile.stealthCornerPosition == "TOP_LEFT") 44.dp else 8.dp,
                        start = 8.dp,
                        end = 8.dp,
                        bottom = 8.dp
                    )
                    .size(30.dp)
                    .alpha(cheatAlpha)
                    .clip(CircleShape)
                    .background(Color(0xCC000000))
                    .border(1.dp, if (cheatProfile.masterEnabled) WinPlayColors.StatusGold else Color.White.copy(alpha = 0.3f), CircleShape)
                    .clickable {
                        drawerTab = 1
                        drawerOpen = true
                        onRefreshRpgState()
                    }
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = "Stealth Cheat Trigger",
                    tint = if (cheatProfile.masterEnabled) WinPlayColors.StatusGold else Color.White,
                    modifier = Modifier.size(15.dp)
                )
            }
        }

        // 3. SINGLE Unified Pure-Black Boot Splash — overlays WebView until engineReady, then smoothly dissolves!
        AnimatedVisibility(
            visible = !engineReady && loadError == null,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(280)),
            modifier = Modifier.fillMaxSize()
        ) {
            AmoledBootSplash(
                game = game,
                status = bootStatus,
                progress = bootProgress,
                activeModCount = activeModCount,
                cheatsArmed = cheatProfile.masterEnabled,
                errorCount = consoleLogs.count { it.level == "ERROR" || it.level == "CRASH" },
                onOpenLogs = {
                    drawerTab = 3
                    drawerOpen = true
                },
                onCancel = onExit
            )
        }

        // Pure Black AMOLED Slide-Out Console Tools & Live Cheat Drawer
        AnimatedVisibility(
            visible = drawerOpen,
            enter = slideInHorizontally(initialOffsetX = { -it }) + fadeIn(),
            exit = slideOutHorizontally(targetOffsetX = { -it }) + fadeOut(),
            modifier = Modifier.align(Alignment.CenterStart)
        ) {
            AmoledInGameDrawer(
                gameTitle = game.title,
                activeModCount = activeModCount,
                selectedTab = drawerTab,
                onSelectTab = {
                    drawerTab = it
                    if (it == 1 || it == 2) onRefreshRpgState()
                },
                touchLayout = touchLayout,
                cheatProfile = cheatProfile,
                rpgState = rpgState,
                consoleLogs = consoleLogs,
                onClose = { drawerOpen = false },
                onToggleTouchControls = { enabled ->
                    onTouchLayoutChanged(touchLayout.copy(enabled = enabled))
                    onSaveTouchLayout()
                },
                onOpenLayoutEditor = {
                    drawerOpen = false
                    isEditingLayout = true
                },
                onOpenGamepadMapper = {
                    drawerOpen = false
                    showGamepadDialog = true
                },
                onUpdateCheatProfile = onUpdateCheatProfile,
                onTriggerCheatAction = onTriggerCheatAction,
                onQuickSaveBackup = onQuickSaveBackup,
                onCaptureScreenshot = onCaptureScreenshot,
                onToggleSoftKeyboard = onToggleSoftKeyboard,
                onQuickMacroKey = { key, code ->
                    onVirtualKey(key, code, true)
                    onVirtualKey(key, code, false)
                },
                onRefreshRpgState = onRefreshRpgState,
                onPatchRpgState = onPatchRpgState,
                onCopyLogs = onCopyLogs,
                onReload = {
                    drawerOpen = false
                    onReload()
                },
                onExit = onExit
            )
        }

        if (showGamepadDialog) {
            GamepadMapperDialog(
                initialProfile = gamepadProfile,
                onDismiss = { showGamepadDialog = false },
                onSave = { updated ->
                    onSaveGamepadProfile(updated)
                    showGamepadDialog = false
                }
            )
        }
    }
}

@Composable
private fun AmoledInGameDrawer(
    gameTitle: String,
    activeModCount: Int,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    touchLayout: WinPlayTouchLayout,
    cheatProfile: WinPlayCheatProfile,
    rpgState: RpgMakerLiveState,
    consoleLogs: List<RuntimeConsoleEntry>,
    onClose: () -> Unit,
    onToggleTouchControls: (Boolean) -> Unit,
    onOpenLayoutEditor: () -> Unit,
    onOpenGamepadMapper: () -> Unit,
    onUpdateCheatProfile: (WinPlayCheatProfile) -> Unit,
    onTriggerCheatAction: (String, Long) -> Unit,
    onQuickSaveBackup: () -> Unit,
    onCaptureScreenshot: () -> Unit,
    onToggleSoftKeyboard: () -> Unit,
    onQuickMacroKey: (String, Int) -> Unit,
    onRefreshRpgState: () -> Unit,
    onPatchRpgState: (String, String, String) -> Unit,
    onCopyLogs: () -> Unit,
    onReload: () -> Unit,
    onExit: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .width(332.dp)
            .background(WinPlayColors.AmoledBlack)
            .border(1.dp, WinPlayColors.HairlineBorder)
            .padding(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(gameTitle, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1)
                Text("WinPlay Runtime • $activeModCount mod(s)", color = WinPlayColors.TextSecondary, fontSize = 10.5.sp)
            }
            IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(vertical = 8.dp)
        ) {
            item { WinPlayFilterPill("Controls", selectedTab == 0, { onSelectTab(0) }) }
            item { WinPlayFilterPill("Cheats", selectedTab == 1, { onSelectTab(1) }, WinPlayColors.StatusGold) }
            item { WinPlayFilterPill("RAM", selectedTab == 2, { onSelectTab(2) }, WinPlayColors.StatusGreen) }
            item { WinPlayFilterPill("Logs (${consoleLogs.size})", selectedTab == 3, { onSelectTab(3) }, WinPlayColors.StatusRed) }
        }

        when (selectedTab) {
            0 -> {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    item {
                        WinPlayGroupedCard {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Text("On-Screen Buttons", color = Color.White, fontSize = 12.5.sp)
                                WinPlayToggle(checked = touchLayout.enabled, onCheckedChange = onToggleTouchControls)
                            }
                        }
                    }
                    item { WinPlayPlasmaButton("Adjust On-Screen Buttons", onOpenLayoutEditor, Modifier.fillMaxWidth(), Icons.Rounded.Edit, PlasmaButtonStyle.PRIMARY, compact = true) }
                    item { WinPlayPlasmaButton("Physical Controller Map", onOpenGamepadMapper, Modifier.fillMaxWidth(), Icons.Rounded.Gamepad, PlasmaButtonStyle.GHOST, compact = true) }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            WinPlayPlasmaButton("Screenshot", onCaptureScreenshot, Modifier.weight(1f), Icons.Rounded.CameraAlt, PlasmaButtonStyle.GHOST, compact = true)
                            WinPlayPlasmaButton("Keyboard", onToggleSoftKeyboard, Modifier.weight(1f), Icons.Rounded.Keyboard, PlasmaButtonStyle.GHOST, compact = true)
                        }
                    }
                    item { WinPlayPlasmaButton("Backup Save ZIP", onQuickSaveBackup, Modifier.fillMaxWidth(), Icons.Rounded.Save, PlasmaButtonStyle.GHOST, compact = true) }
                    item {
                        Text("QUICK KEYS", color = WinPlayColors.TextMuted, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(5.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            val macros = listOf("F5" to 116, "F9" to 120, "Esc" to 27, "Space" to 32, "Enter" to 13, "Ctrl" to 17)
                            items(macros) { (label, code) ->
                                WinPlayFilterPill(label, false, { onQuickMacroKey(label, code) })
                            }
                        }
                    }
                    item { WinPlayPlasmaButton("Reload Game", onReload, Modifier.fillMaxWidth(), Icons.Rounded.Refresh, PlasmaButtonStyle.GHOST, compact = true) }
                }
                HorizontalDivider(color = WinPlayColors.HairlineBorder, modifier = Modifier.padding(vertical = 8.dp))
                WinPlayPlasmaButton("Exit to Library", onExit, Modifier.fillMaxWidth(), Icons.Rounded.ExitToApp, PlasmaButtonStyle.DANGER, compact = true)
            }

            1 -> {
                LiveCheatDrawerTab(cheatProfile, onUpdateCheatProfile, onTriggerCheatAction, Modifier.weight(1f))
            }

            2 -> {
                LiveInspectorDrawerTab(rpgState, onRefreshRpgState, onPatchRpgState, Modifier.weight(1f))
            }

            3 -> {
                Column(modifier = Modifier.weight(1f)) {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.BugReport, contentDescription = null, tint = WinPlayColors.StatusGold, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Console & Tracebacks", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        IconButton(onClick = onCopyLogs, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(WinPlayColors.SurfaceLow)
                            .border(1.dp, WinPlayColors.HairlineBorder, RoundedCornerShape(10.dp))
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (consoleLogs.isEmpty()) {
                            item { Text("No warnings or crashes logged.", color = WinPlayColors.TextMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace) }
                        }
                        items(consoleLogs.asReversed()) { entry ->
                            val tint = when (entry.level) {
                                "CRASH", "ERROR" -> WinPlayColors.StatusRed
                                "WARN" -> WinPlayColors.StatusGold
                                else -> WinPlayColors.TextSecondary
                            }
                            Text("[${entry.level}] ${entry.message}", color = tint, fontSize = 10.5.sp, fontFamily = FontFamily.Monospace)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveCheatDrawerTab(
    cheat: WinPlayCheatProfile,
    onUpdate: (WinPlayCheatProfile) -> Unit,
    onTriggerAction: (String, Long) -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = modifier.fillMaxWidth()) {
        item {
            WinPlayGroupedCard {
                DrawerCheatRow("Master Cheat Engine", "Activate live hooks", cheat.masterEnabled) {
                    onUpdate(cheat.copy(masterEnabled = it))
                }
                WinPlayGroupDivider()
                DrawerCheatRow("Money Cheat (\$${cheat.moneyAmount})", "Lock cash & currency", cheat.moneyCheat) {
                    onUpdate(cheat.copy(masterEnabled = true, moneyCheat = it))
                }
                WinPlayGroupDivider()
                DrawerCheatRow("Unlimited Life", "Infinite HP, MP & Energy", cheat.unlimitedLife) {
                    onUpdate(cheat.copy(masterEnabled = true, unlimitedLife = it))
                }
                WinPlayGroupDivider()
                DrawerCheatRow("Unlimited Gold", "Lock gold at 9,999,999", cheat.unlimitedGold) {
                    onUpdate(cheat.copy(masterEnabled = true, unlimitedGold = it))
                }
                WinPlayGroupDivider()
                DrawerCheatRow("1-Hit Kill", "9,999,999 damage to foes", cheat.oneHitKill) {
                    onUpdate(cheat.copy(masterEnabled = true, oneHitKill = it))
                }
                WinPlayGroupDivider()
                DrawerCheatRow("No Encounters", "Skip random map battles", cheat.noEncounters) {
                    onUpdate(cheat.copy(masterEnabled = true, noEncounters = it))
                }
                WinPlayGroupDivider()
                DrawerCheatRow("Walk Through Walls", "Disable collision walls", cheat.walkThroughWalls) {
                    onUpdate(cheat.copy(masterEnabled = true, walkThroughWalls = it))
                }
                WinPlayGroupDivider()
                DrawerCheatRow("Ren'Py Console & Skip", "Unlock dev console + skip", cheat.renpyDevConsole) {
                    onUpdate(cheat.copy(masterEnabled = true, renpyDevConsole = it, renpyForceSkip = it))
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(1.0f, 2.0f, 3.0f, 4.0f).forEach { spd ->
                    WinPlayFilterPill("${spd.toInt()}x", cheat.speedMultiplier == spd, {
                        onUpdate(cheat.copy(masterEnabled = true, speedMultiplier = spd))
                    }, WinPlayColors.StatusGold)
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                WinPlayPlasmaButton("Inject \$${cheat.moneyAmount} Now", { onTriggerAction("inject_money", cheat.moneyAmount) }, Modifier.fillMaxWidth(), Icons.Rounded.MonetizationOn, PlasmaButtonStyle.GOLD, compact = true)
                WinPlayPlasmaButton("Full Party Heal", { onTriggerAction("heal_all", 0L) }, Modifier.fillMaxWidth(), Icons.Rounded.Favorite, PlasmaButtonStyle.EMERALD, compact = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    WinPlayPlasmaButton("Max Lv 99", { onTriggerAction("max_level_all", 0L) }, Modifier.weight(1f), null, PlasmaButtonStyle.GHOST, compact = true)
                    WinPlayPlasmaButton("All Items x99", { onTriggerAction("unlock_all_items", 0L) }, Modifier.weight(1f), null, PlasmaButtonStyle.GHOST, compact = true)
                }
            }
        }
    }
}

@Composable
private fun DrawerCheatRow(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, color = Color.White, fontWeight = FontWeight.Medium, fontSize = 12.5.sp)
            Text(subtitle, color = WinPlayColors.TextSecondary, fontSize = 10.sp)
        }
        WinPlayToggle(checked = checked, onCheckedChange = onChange, activeColor = WinPlayColors.StatusGold)
    }
}

@Composable
private fun LiveInspectorDrawerTab(
    rpgState: RpgMakerLiveState,
    onRefresh: () -> Unit,
    onPatch: (String, String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Tune, contentDescription = null, tint = WinPlayColors.StatusGreen, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (rpgState.detected) "${rpgState.engine} RAM" else "Variable Scanner", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            IconButton(onClick = onRefresh, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Scan", tint = Color.White, modifier = Modifier.size(16.dp))
            }
        }
        if (!rpgState.detected) {
            Text("Start or load a save inside RPG Maker or Ren'Py, then tap Refresh to edit live variables.", color = WinPlayColors.TextSecondary, fontSize = 11.5.sp, modifier = Modifier.padding(top = 6.dp))
            return
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(5.dp), modifier = Modifier.weight(1f)) {
            if (rpgState.renpyNumericVars.isNotEmpty()) {
                item { Text("REN'PY STORE", color = WinPlayColors.StatusGold, fontSize = 10.sp, fontWeight = FontWeight.SemiBold) }
                items(rpgState.renpyNumericVars.entries.toList()) { (k, v) ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(k, color = Color.White, fontSize = 11.sp, modifier = Modifier.weight(1f), maxLines = 1)
                        Text(v, color = WinPlayColors.StatusGold, fontFamily = FontFamily.Monospace, fontSize = 11.sp, modifier = Modifier.padding(end = 6.dp))
                        WinPlayFilterPill("+10K", false, {
                            val next = (v.toDoubleOrNull()?.toLong() ?: 0L) + 10_000L
                            onPatch("renpy_var", k, next.toString())
                        }, WinPlayColors.StatusGold)
                    }
                }
            }
            if (rpgState.switches.isNotEmpty()) {
                item { Text("SWITCHES", color = WinPlayColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.SemiBold) }
                items(rpgState.switches.entries.toList()) { (label, value) ->
                    val id = label.substringBefore(':').filter { it.isDigit() }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(label, color = Color.White, fontSize = 11.sp, modifier = Modifier.weight(1f), maxLines = 1)
                        WinPlayToggle(checked = value, onCheckedChange = { next -> if (id.isNotBlank()) onPatch("switch", id, next.toString()) }, activeColor = WinPlayColors.StatusGreen)
                    }
                }
            }
            if (rpgState.variables.isNotEmpty()) {
                item { Text("VARIABLES", color = WinPlayColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.SemiBold) }
                items(rpgState.variables.entries.toList()) { (label, value) ->
                    val id = label.substringBefore(':').filter { it.isDigit() }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(label, color = Color.White, fontSize = 11.sp, modifier = Modifier.weight(1f), maxLines = 1)
                        Text(value, color = WinPlayColors.StatusGold, fontFamily = FontFamily.Monospace, fontSize = 11.sp, modifier = Modifier.padding(end = 6.dp))
                        WinPlayFilterPill("+100", false, {
                            val next = (value.toIntOrNull() ?: 0) + 100
                            if (id.isNotBlank()) onPatch("variable", id, next.toString())
                        })
                    }
                }
            }
        }
    }
}
