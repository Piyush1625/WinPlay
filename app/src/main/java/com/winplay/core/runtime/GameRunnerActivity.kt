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
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.winplay.core.WinPlayApp
import com.winplay.core.data.db.GameEntity
import com.winplay.core.scanner.EngineType
import com.winplay.core.ui.components.GamepadMapperDialog
import com.winplay.core.ui.components.PlasmaButtonStyle
import com.winplay.core.ui.components.VirtualTouchOverlay
import com.winplay.core.ui.components.WinPlayAnimatedProgressBar
import com.winplay.core.ui.components.WinPlayAtmosphericCanvas
import com.winplay.core.ui.components.WinPlayFilterPill
import com.winplay.core.ui.components.WinPlayGlassCard
import com.winplay.core.ui.components.WinPlayPlasmaButton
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
 * WinPlay Aether Console Universal Game Runner Activity.
 *
 * Hosts:
 * - RPG Maker MV/MZ (with synchronous `nw.js` + Node `fs` polyfill)
 * - Ren'Py 8.x & 7.x (via In-App Downloaded WebAssembly Runtime Packs + fast cached `/game.zip`)
 * - HTML5, Twine, TyranoBuilder, Unity WebGL (COOP/COEP + `.br`/`.gz`)
 * - Adobe Flash `.swf` (Offline Ruffle WASM Pack or online fallback)
 *
 * Includes Live Universal Cheat Engine, Virtual Touch Layout Editor, Gamepad Mapper,
 * 1-Tap Screenshot Capture, Quick Macro Keyboard, and Live Debugger.
 */
class GameRunnerActivity : ComponentActivity() {

    private var webView: WebView? = null
    private var localServer: LocalGameServer? = null
    private var gamepadMonitor: ConnectedGamepadMonitor? = null
    private var gamepadProcessor: GamepadEventProcessor? = null
    private var audioFocusRequest: AudioFocusRequest? = null

    private var activeGame: GameEntity? = null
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
    private val bootProgressState = mutableFloatStateOf(0.08f)
    private val bootStatusState = mutableStateOf("Initializing Aether Console Runtime...")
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

        // Show immediate Aether Console boot screen while preparing VFS / Ren'Py pack
        setContent {
            WinPlayTheme(darkTheme = true) {
                val gameSnapshot = activeGame
                if (gameSnapshot == null || (launchUrlState.value == null && loadErrorState.value == null)) {
                    AetherBootSplash(
                        title = gameSnapshot?.title ?: "WinPlay Runtime",
                        status = bootStatusState.value,
                        progress = bootProgressState.floatValue
                    )
                } else {
                    GameRunnerHostScreen(
                        game = gameSnapshot,
                        launchUrl = launchUrlState.value,
                        loadError = loadErrorState.value,
                        bridge = currentBridge!!,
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
                        onVirtualKey = { domKey, code, down -> injectVirtualKey(domKey, code, down) },
                        onTouchLayoutChanged = { updated -> touchLayoutState.value = updated },
                        onSaveTouchLayout = {
                            lifecycleScope.launch {
                                app.repository.updateTouchLayout(gameSnapshot.id, touchLayoutState.value)
                                Toast.makeText(this@GameRunnerActivity, "Touch layout saved", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onSaveGamepadProfile = { updated ->
                            gamepadProfileState.value = updated
                            gamepadProcessor?.updateProfile(updated)
                            lifecycleScope.launch {
                                app.repository.updateGamepadProfile(gameSnapshot.id, updated)
                                Toast.makeText(this@GameRunnerActivity, "Gamepad profile saved", Toast.LENGTH_SHORT).show()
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
                            Toast.makeText(this@GameRunnerActivity, "Cheat applied!", Toast.LENGTH_SHORT).show()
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
                                val res = app.repository.createSaveSnapshot(gameSnapshot, "In-Game Quick Snapshot")
                                val msg = if (res.isSuccess) "Save ZIP snapshot created!" else "No save files found yet"
                                Toast.makeText(this@GameRunnerActivity, msg, Toast.LENGTH_SHORT).show()
                            }
                        },
                        onCaptureScreenshot = { captureGameScreenshot(gameSnapshot.title) },
                        onToggleSoftKeyboard = { toggleSoftKeyboard() },
                        onCopyLogs = {
                            val text = consoleLogs.joinToString("\n") { "[${it.level}] ${it.message}" }
                            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("WinPlay Console Log", text))
                            Toast.makeText(this@GameRunnerActivity, "Copied ${consoleLogs.size} log lines", Toast.LENGTH_SHORT).show()
                        },
                        onReload = { webView?.reload() },
                        onExit = { finish() }
                    )
                }
            }
        }

        lifecycleScope.launch {
            val game = app.repository.getGameById(gameId)
            if (game == null) {
                Toast.makeText(this@GameRunnerActivity, "Game not found in library", Toast.LENGTH_SHORT).show()
                finish()
                return@launch
            }
            activeGame = game
            val appSettings = app.settingsStore.settings.first()
            val perf = game.perfProfile()
            val touch = game.touchLayout()
            val pad = game.gamepadProfile()
            // Merge global cheat defaults if game hasn't enabled its own yet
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

            bootProgressState.floatValue = 0.22f
            bootStatusState.value = "Indexing game files & active mod layers..."

            val enabledMods = app.repository.getEnabledModsForGame(game.id)
            val modDirs = enabledMods.map { File(it.modDirPath) }.filter { it.isDirectory }
            val gameRoot = File(game.rootPath)
            val isWwwSubdir = game.entryRelativePath.startsWith("www/", ignoreCase = true) &&
                File(gameRoot, "www").isDirectory
            val contentRoot = if (isWwwSubdir) File(gameRoot, "www") else gameRoot
            val serverEntry = if (isWwwSubdir) game.entryRelativePath.removePrefix("www/") else game.entryRelativePath

            val vfs = withContext(Dispatchers.IO) {
                ModOverlayVfs(
                    baseDir = contentRoot,
                    modDirs = modDirs,
                    caseInsensitive = perf.enableCaseInsensitiveVfs
                )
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
                onRpgStateSnapshot = { state -> runOnUiThread { rpgState.value = state } }
            )

            val engineType = EngineType.byId(game.engineTypeId)
            var runtimePackDir: File? = null
            var renpyZip: File? = null

            if (engineType == EngineType.RENPY_8 || engineType == EngineType.RENPY_7) {
                runtimePackDir = app.runtimePacks.getRuntimeDir(engineType.pluginEngineId)
                    ?: app.runtimePacks.getRuntimeDir(EngineType.RENPY_8.pluginEngineId)
                if (runtimePackDir == null) {
                    loadErrorState.value = "Download the Ren'Py Instant Engine Pack (12.8 MB) inside Plugin Hub first — installs in seconds!"
                    return@launch
                }
                bootStatusState.value = "Mounting Ren'Py WebAssembly Runtime & Game Pack..."
                val packRes = withContext(Dispatchers.IO) {
                    RenPyWebPackBuilder.buildOrReuseGameZip(
                        gameId = game.id,
                        gameRoot = gameRoot,
                        modDirs = modDirs,
                        cacheRoot = cacheDir,
                        onProgress = { p, label ->
                            runOnUiThread {
                                bootProgressState.floatValue = 0.25f + p * 0.65f
                                bootStatusState.value = label
                            }
                        }
                    )
                }
                if (packRes.isFailure) {
                    loadErrorState.value = "Could not package Ren'Py game folder: ${packRes.exceptionOrNull()?.message}"
                    return@launch
                }
                renpyZip = packRes.getOrThrow()
            } else if (engineType == EngineType.FLASH_SWF) {
                runtimePackDir = app.runtimePacks.getRuntimeDir(EngineType.FLASH_SWF.pluginEngineId)
            }

            bootProgressState.floatValue = 0.94f
            bootStatusState.value = "Starting embedded Ktor CIO game server..."

            val server = LocalGameServer(
                vfs = vfs,
                entryRelativePath = serverEntry,
                isFlashSwf = engineType == EngineType.FLASH_SWF,
                perfProfile = perf,
                initialCheatProfile = effectiveCheat,
                runtimePackDir = runtimePackDir,
                renpyGameZip = renpyZip
            )
            val url = withContext(Dispatchers.IO) {
                runCatching { server.start() }
            }.getOrElse { err ->
                loadErrorState.value = "Failed to start local game server: ${err.message}"
                null
            }
            localServer = server
            launchUrlState.value = url
        }
    }

    private var currentBridge: NodeJsPolyfillBridge? = null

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
            val outDir = File(getExternalFilesDir(android.os.Environment.DIRECTORY_PICTURES) ?: filesDir, "WinPlay").apply {
                mkdirs()
            }
            val safeTitle = gameTitle.replace(Regex("[^a-zA-Z0-9._-]"), "_").take(30)
            val outFile = File(outDir, "${safeTitle}_${System.currentTimeMillis()}.png")
            FileOutputStream(outFile).use { fos -> bmp.compress(Bitmap.CompressFormat.PNG, 100, fos) }
            bmp.recycle()
            Toast.makeText(this, "Screenshot saved: ${outFile.name}", Toast.LENGTH_SHORT).show()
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
            wv.evaluateJavascript(
                "window.__winplayInjectKey && window.__winplayInjectKey('$safeKey', $legacyKeyCode, $isDown);",
                null
            )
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

    override fun onPause() {
        super.onPause()
        webView?.onPause()
    }

    override fun onResume() {
        super.onResume()
        enterImmersiveMode()
        webView?.onResume()
    }

    override fun onDestroy() {
        val game = activeGame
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
            runCatching {
                (getSystemService(Context.AUDIO_SERVICE) as AudioManager).abandonAudioFocusRequest(req)
            }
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
        ): Intent {
            return Intent(context, GameRunnerActivity::class.java).apply {
                putExtra(EXTRA_GAME_ID, gameId)
                putExtra(EXTRA_OPEN_LAYOUT_EDITOR, openLayoutEditor)
                putExtra(EXTRA_OPEN_CHEATS_DRAWER, openCheatsDrawer)
            }
        }
    }
}

@Composable
private fun AetherBootSplash(title: String, status: String, progress: Float) {
    Box(modifier = Modifier.fillMaxSize()) {
        WinPlayAtmosphericCanvas(animate = true, darkTheme = true)
        WinPlayGlassCard(
            accentColor = WinPlayColors.PlasmaCyan,
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth(0.84f)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = WinPlayColors.PlasmaCyan,
                    modifier = Modifier.size(36.dp)
                )
                Text(title, color = WinPlayColors.TextPrimary, style = MaterialTheme.typography.titleLarge)
                Text(status, color = WinPlayColors.TextSecondary, fontSize = 12.sp)
                WinPlayAnimatedProgressBar(progress = progress, accent = WinPlayColors.PlasmaCyan)
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun GameRunnerHostScreen(
    game: GameEntity,
    launchUrl: String?,
    loadError: String?,
    bridge: NodeJsPolyfillBridge,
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
    var isEditingLayout by remember { mutableStateOf(initialEditing) }
    var drawerOpen by remember { mutableStateOf(initialCheatsDrawer) }
    var drawerTab by remember { mutableIntStateOf(if (initialCheatsDrawer) 1 else 0) }
    var showGamepadDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (loadError != null) {
            WinPlayAtmosphericCanvas(animate = true, darkTheme = true)
            WinPlayGlassCard(
                accentColor = WinPlayColors.CrimsonRose,
                modifier = Modifier.align(Alignment.Center).padding(24.dp).fillMaxWidth()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(24.dp)
                ) {
                    Text("Runtime Setup Required", color = WinPlayColors.CrimsonRose, style = MaterialTheme.typography.titleLarge)
                    Text(loadError, color = WinPlayColors.TextPrimary, style = MaterialTheme.typography.bodyMedium)
                    WinPlayPlasmaButton(text = "Return to WinPlay", onClick = onExit, style = PlasmaButtonStyle.PRIMARY)
                }
            }
        } else if (launchUrl != null) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { ctx ->
                    WebView(ctx).apply {
                        setBackgroundColor(AndroidColor.BLACK)
                        if (perfProfile.rendererBackend == "SOFTWARE") {
                            setLayerType(View.LAYER_TYPE_SOFTWARE, null)
                        } else {
                            setLayerType(View.LAYER_TYPE_HARDWARE, null)
                        }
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
                            if (perfProfile.customUserAgent.isNotBlank()) {
                                userAgentString = perfProfile.customUserAgent
                            }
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
                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?
                            ) {
                                if (request?.isForMainFrame == true) {
                                    bridge.reportConsoleMessage("CRASH", "WebView load error ${error?.errorCode}: ${error?.description}")
                                }
                            }
                        }
                        onAttachWebView(this)
                        loadUrl(launchUrl)
                    }
                }
            )
        }

        // Virtual Touch Overlay & Visual Layout Editor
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

        // Top-Left Floating Aether Console HUD Pill + Dedicated 1-Tap Gold CHEAT Pill
        if (!isEditingLayout && loadError == null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
            ) {
                Surface(
                    color = Color(0xBB070D1C),
                    shape = CircleShape,
                    modifier = Modifier
                        .border(1.dp, WinPlayColors.PlasmaCyan.copy(alpha = 0.5f), CircleShape)
                        .clickable {
                            drawerTab = 0
                            drawerOpen = !drawerOpen
                            if (drawerOpen) onRefreshRpgState()
                        }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Icon(Icons.Rounded.Menu, contentDescription = "Menu", tint = WinPlayColors.PlasmaCyan, modifier = Modifier.size(17.dp))
                        if (perfProfile.showFpsHud) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "${fps} FPS",
                                color = if (fps >= 45) WinPlayColors.NeonMint else WinPlayColors.CheatGold,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        if (controllers.isNotEmpty()) {
                            Spacer(Modifier.width(6.dp))
                            Icon(Icons.Rounded.Gamepad, contentDescription = null, tint = WinPlayColors.NeonMint, modifier = Modifier.size(14.dp))
                        }
                    }
                }

                // 1-Tap Gold Cheat Engine Pill
                Surface(
                    color = if (cheatProfile.masterEnabled) Color(0xDD2E1D00) else Color(0xBB070D1C),
                    shape = CircleShape,
                    modifier = Modifier
                        .border(
                            1.dp,
                            if (cheatProfile.masterEnabled) WinPlayColors.CheatGold else WinPlayColors.CheatGold.copy(alpha = 0.45f),
                            CircleShape
                        )
                        .clickable {
                            drawerTab = 1
                            drawerOpen = true
                            onRefreshRpgState()
                        }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                    ) {
                        Icon(Icons.Rounded.Bolt, contentDescription = "Cheats", tint = WinPlayColors.CheatGold, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (cheatProfile.masterEnabled) "CHEATS ON" else "CHEATS",
                            color = WinPlayColors.CheatGold,
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }

        // Slide-Out Aether Tools, Live Cheat Engine & Debugger Drawer
        AnimatedVisibility(
            visible = drawerOpen,
            enter = slideInHorizontally(initialOffsetX = { -it }) + fadeIn(),
            exit = slideOutHorizontally(targetOffsetX = { -it }) + fadeOut(),
            modifier = Modifier.align(Alignment.CenterStart)
        ) {
            AetherInGameDrawer(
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
private fun AetherInGameDrawer(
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
    Box(
        modifier = Modifier
            .fillMaxHeight()
            .width(346.dp)
            .background(
                Brush.verticalGradient(listOf(Color(0xF6080E1E), Color(0xFA050812)))
            )
            .border(1.dp, WinPlayColors.PlasmaCyan.copy(alpha = 0.32f))
            .padding(14.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(gameTitle, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, maxLines = 1)
                    Text(
                        text = "AETHER ENGINE • $activeModCount MOD(S)",
                        color = WinPlayColors.PlasmaCyan,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                }
            }

            // Custom Sleek Drawer Tab Pills
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(vertical = 8.dp)
            ) {
                item { WinPlayFilterPill("Controls", selectedTab == 0, { onSelectTab(0) }, WinPlayColors.PlasmaCyan) }
                item { WinPlayFilterPill("Cheats", selectedTab == 1, { onSelectTab(1) }, WinPlayColors.CheatGold) }
                item { WinPlayFilterPill("Inspector", selectedTab == 2, { onSelectTab(2) }, WinPlayColors.NeonMint) }
                item { WinPlayFilterPill("Logs (${consoleLogs.size})", selectedTab == 3, { onSelectTab(3) }, WinPlayColors.CrimsonRose) }
            }

            when (selectedTab) {
                0 -> {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.weight(1f)) {
                        item {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)
                            ) {
                                Text("On-Screen Touch Gamepad", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                                WinPlayToggle(checked = touchLayout.enabled, onCheckedChange = onToggleTouchControls)
                            }
                        }
                        item {
                            WinPlayPlasmaButton("Visual Touch Layout Editor", onOpenLayoutEditor, Modifier.fillMaxWidth(), Icons.Rounded.Edit, PlasmaButtonStyle.GHOST, compact = true)
                        }
                        item {
                            WinPlayPlasmaButton("Bluetooth / USB Controller Map", onOpenGamepadMapper, Modifier.fillMaxWidth(), Icons.Rounded.Gamepad, PlasmaButtonStyle.GHOST, compact = true)
                        }
                        item {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                WinPlayPlasmaButton("Screenshot", onCaptureScreenshot, Modifier.weight(1f), Icons.Rounded.CameraAlt, PlasmaButtonStyle.GHOST, compact = true)
                                WinPlayPlasmaButton("Keyboard", onToggleSoftKeyboard, Modifier.weight(1f), Icons.Rounded.Keyboard, PlasmaButtonStyle.GHOST, compact = true)
                            }
                        }
                        item {
                            WinPlayPlasmaButton("Save ZIP Snapshot", onQuickSaveBackup, Modifier.fillMaxWidth(), Icons.Rounded.Save, PlasmaButtonStyle.EMERALD, compact = true)
                        }
                        item {
                            Text("QUICK MACRO KEYS", color = WinPlayColors.TextSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
                            Spacer(Modifier.height(6.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                val macros = listOf("F5" to 116, "F9" to 120, "Esc" to 27, "Space" to 32, "Enter" to 13, "Ctrl" to 17)
                                items(macros) { (label, code) ->
                                    WinPlayFilterPill(label, false, { onQuickMacroKey(label, code) }, WinPlayColors.HyperViolet)
                                }
                            }
                        }
                        item {
                            WinPlayPlasmaButton("Reload Game", onReload, Modifier.fillMaxWidth(), Icons.Rounded.Refresh, PlasmaButtonStyle.GHOST, compact = true)
                        }
                    }
                    HorizontalDivider(color = Color(0x22FFFFFF), modifier = Modifier.padding(vertical = 8.dp))
                    WinPlayPlasmaButton("Exit to WinPlay Console", onExit, Modifier.fillMaxWidth(), Icons.Rounded.ExitToApp, PlasmaButtonStyle.DANGER, compact = true)
                }

                1 -> {
                    LiveCheatDrawerTab(
                        cheat = cheatProfile,
                        onUpdate = onUpdateCheatProfile,
                        onTriggerAction = onTriggerCheatAction,
                        modifier = Modifier.weight(1f)
                    )
                }

                2 -> {
                    LiveInspectorDrawerTab(
                        rpgState = rpgState,
                        onRefresh = onRefreshRpgState,
                        onPatch = onPatchRpgState,
                        modifier = Modifier.weight(1f)
                    )
                }

                3 -> {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.BugReport, contentDescription = null, tint = WinPlayColors.CheatGold, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Live Console / Tracebacks", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            IconButton(onClick = onCopyLogs) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", tint = WinPlayColors.PlasmaCyan, modifier = Modifier.size(18.dp))
                            }
                        }
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF04070E))
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (consoleLogs.isEmpty()) {
                                item {
                                    Text("No runtime warnings or crashes captured.", color = WinPlayColors.TextMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                                }
                            }
                            items(consoleLogs.asReversed()) { entry ->
                                val tint = when (entry.level) {
                                    "CRASH", "ERROR" -> WinPlayColors.CrimsonRose
                                    "WARN" -> WinPlayColors.CheatGold
                                    else -> WinPlayColors.TextSecondary
                                }
                                Text("[${entry.level}] ${entry.message}", color = tint, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                            }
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
    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = modifier.fillMaxWidth()) {
        item {
            WinPlayGlassCard(accentColor = WinPlayColors.CheatGold, cornerRadius = 16.dp, modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth().padding(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("MASTER CHEAT ENGINE", color = WinPlayColors.CheatGold, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                        Text("Activates real-time memory hooks", color = WinPlayColors.TextSecondary, fontSize = 11.sp)
                    }
                    WinPlayToggle(
                        checked = cheat.masterEnabled,
                        onCheckedChange = { onUpdate(cheat.copy(masterEnabled = it)) },
                        activeColor = WinPlayColors.CheatGold
                    )
                }
            }
        }

        item {
            DrawerCheatSwitch("Money Cheat (\$${cheat.moneyAmount})", "Lock / boost cash & currency", cheat.moneyCheat) {
                onUpdate(cheat.copy(masterEnabled = true, moneyCheat = it))
            }
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(100_000L to "100K", 999_999L to "999K", 9_999_999L to "9.9M").forEach { (amt, lbl) ->
                    WinPlayFilterPill(
                        label = "\$$lbl",
                        selected = cheat.moneyAmount == amt,
                        onClick = { onUpdate(cheat.copy(masterEnabled = true, moneyCheat = true, moneyAmount = amt)) },
                        accentColor = WinPlayColors.CheatGold
                    )
                }
            }
        }

        item {
            DrawerCheatSwitch("Unlimited Life (God Mode)", "Infinite HP, MP, TP & Energy — blocks damage", cheat.unlimitedLife) {
                onUpdate(cheat.copy(masterEnabled = true, unlimitedLife = it))
            }
        }
        item {
            DrawerCheatSwitch("Unlimited Gold", "Locks Gold & Coins at 9,999,999 permanently", cheat.unlimitedGold) {
                onUpdate(cheat.copy(masterEnabled = true, unlimitedGold = it))
            }
        }
        item {
            DrawerCheatSwitch("1-Hit Kill", "Instant 9,999,999 damage to all enemies", cheat.oneHitKill) {
                onUpdate(cheat.copy(masterEnabled = true, oneHitKill = it))
            }
        }
        item {
            DrawerCheatSwitch("No Random Encounters", "Explore dungeons freely without random battles", cheat.noEncounters) {
                onUpdate(cheat.copy(masterEnabled = true, noEncounters = it))
            }
        }
        item {
            DrawerCheatSwitch("Walk Through Walls (Noclip)", "Pass through obstacles & locked boundaries", cheat.walkThroughWalls) {
                onUpdate(cheat.copy(masterEnabled = true, walkThroughWalls = it))
            }
        }
        item {
            DrawerCheatSwitch("Ren'Py Dev Console & Force Skip", "Unlocks developer tools & skip unseen dialogue", cheat.renpyDevConsole) {
                onUpdate(cheat.copy(masterEnabled = true, renpyDevConsole = it, renpyForceSkip = it))
            }
        }
        item {
            Text("GAME SPEEDHACK", color = WinPlayColors.CheatGold, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(1.0f, 2.0f, 3.0f, 4.0f).forEach { spd ->
                    WinPlayFilterPill(
                        label = "${spd.toInt()}x",
                        selected = cheat.speedMultiplier == spd,
                        onClick = { onUpdate(cheat.copy(masterEnabled = true, speedMultiplier = spd)) },
                        accentColor = WinPlayColors.CheatGold
                    )
                }
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            Text("INSTANT 1-TAP INJECTIONS", color = WinPlayColors.PlasmaCyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Spacer(Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                WinPlayPlasmaButton("Inject \$${cheat.moneyAmount} Now", { onTriggerAction("inject_money", cheat.moneyAmount) }, Modifier.fillMaxWidth(), Icons.Rounded.MonetizationOn, PlasmaButtonStyle.GOLD, compact = true)
                WinPlayPlasmaButton("Full Party Heal & Max Energy", { onTriggerAction("heal_all", 0L) }, Modifier.fillMaxWidth(), Icons.Rounded.Favorite, PlasmaButtonStyle.EMERALD, compact = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WinPlayPlasmaButton("Max Lv 99", { onTriggerAction("max_level_all", 0L) }, Modifier.weight(1f), null, PlasmaButtonStyle.GHOST, compact = true)
                    WinPlayPlasmaButton("All Items x99", { onTriggerAction("unlock_all_items", 0L) }, Modifier.weight(1f), null, PlasmaButtonStyle.GHOST, compact = true)
                }
            }
        }
    }
}

@Composable
private fun DrawerCheatSwitch(title: String, subtitle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text(subtitle, color = WinPlayColors.TextSecondary, fontSize = 10.5.sp)
        }
        WinPlayToggle(checked = checked, onCheckedChange = onChange, activeColor = WinPlayColors.CheatGold)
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
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Tune, contentDescription = null, tint = WinPlayColors.NeonMint, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (rpgState.detected) "${rpgState.engine} Live RAM" else "Variable Scanner",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            IconButton(onClick = onRefresh) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Scan", tint = WinPlayColors.PlasmaCyan, modifier = Modifier.size(18.dp))
            }
        }

        if (!rpgState.detected) {
            Text(
                text = "Start or load a save inside RPG Maker MV/MZ or Ren'Py, then tap Scan to edit switches, variables, and Ren'Py store values live.",
                color = WinPlayColors.TextSecondary,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 8.dp)
            )
            return
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
            if (rpgState.partyNames.isNotEmpty()) {
                item {
                    Text(rpgState.partyNames.joinToString(" | "), color = WinPlayColors.NeonMint, fontSize = 11.sp)
                }
            }
            if (rpgState.renpyNumericVars.isNotEmpty()) {
                item { Text("REN'PY STORE VARIABLES", color = WinPlayColors.CheatGold, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                items(rpgState.renpyNumericVars.entries.toList()) { (k, v) ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(k, color = Color.White, fontSize = 11.5.sp, modifier = Modifier.weight(1f), maxLines = 1)
                        Text(v, color = WinPlayColors.CheatGold, fontFamily = FontFamily.Monospace, fontSize = 11.5.sp, modifier = Modifier.padding(end = 6.dp))
                        WinPlayFilterPill("+10K", false, {
                            val next = (v.toDoubleOrNull()?.toLong() ?: 0L) + 10_000L
                            onPatch("renpy_var", k, next.toString())
                        }, WinPlayColors.CheatGold)
                    }
                }
            }
            if (rpgState.switches.isNotEmpty()) {
                item { Text("RPG MAKER SWITCHES", color = WinPlayColors.PlasmaCyan, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                items(rpgState.switches.entries.toList()) { (label, value) ->
                    val id = label.substringBefore(':').filter { it.isDigit() }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(label, color = Color(0xFFE2E8F0), fontSize = 11.sp, modifier = Modifier.weight(1f), maxLines = 1)
                        WinPlayToggle(
                            checked = value,
                            onCheckedChange = { next -> if (id.isNotBlank()) onPatch("switch", id, next.toString()) },
                            activeColor = WinPlayColors.NeonMint
                        )
                    }
                }
            }
            if (rpgState.variables.isNotEmpty()) {
                item { Text("RPG MAKER VARIABLES", color = WinPlayColors.PlasmaCyan, fontSize = 10.sp, fontWeight = FontWeight.Bold) }
                items(rpgState.variables.entries.toList()) { (label, value) ->
                    val id = label.substringBefore(':').filter { it.isDigit() }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(label, color = Color(0xFFE2E8F0), fontSize = 11.sp, modifier = Modifier.weight(1f), maxLines = 1)
                        Text(value, color = WinPlayColors.CheatGold, fontFamily = FontFamily.Monospace, fontSize = 11.sp, modifier = Modifier.padding(end = 6.dp))
                        WinPlayFilterPill("+100", false, {
                            val next = (value.toIntOrNull() ?: 0) + 100
                            if (id.isNotBlank()) onPatch("variable", id, next.toString())
                        }, WinPlayColors.PlasmaCyan)
                    }
                }
            }
        }
    }
}
