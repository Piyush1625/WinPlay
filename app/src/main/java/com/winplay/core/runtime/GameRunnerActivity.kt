package com.winplay.core.runtime

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.webkit.ConsoleMessage
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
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
import androidx.compose.foundation.layout.displayCutoutPadding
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
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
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
import com.winplay.core.audit.AssetTrafficEntry
import com.winplay.core.audit.CoverArtExtractor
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
import com.winplay.core.ui.components.WinPlayIcons
import com.winplay.core.ui.components.WinPlayPlasmaButton
import com.winplay.core.ui.components.WinPlayProceduralCover
import com.winplay.core.ui.components.WinPlayToggle
import com.winplay.core.ui.theme.WinPlayColors
import com.winplay.core.ui.theme.WinPlayTheme
import com.winplay.core.ui.theme.formatByteSize
import com.winplay.sdk.WinPlayCheatProfile
import com.winplay.sdk.WinPlayGamepadProfile
import com.winplay.sdk.WinPlayJson
import com.winplay.sdk.WinPlayPerformanceProfile
import com.winplay.sdk.WinPlayTouchLayout
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

class GameRunnerActivity : ComponentActivity() {

    private var webView: WebView? = null
    private var localServer: LocalGameServer? = null
    private var gamepadMonitor: ConnectedGamepadMonitor? = null
    private var gamepadProcessor: GamepadEventProcessor? = null
    private var audioFocusRequest: AudioFocusRequest? = null
    private var currentBridge: NodeJsPolyfillBridge? = null
    private var bootJob: Job? = null
    private var watchdogJob: Job? = null

    private val activeGameState = mutableStateOf<GameEntity?>(null)
    private var sessionStartMs: Long = 0L

    private val consoleLogs = mutableStateListOf<RuntimeConsoleEntry>()
    private val networkLogs = mutableStateListOf<AssetTrafficEntry>()
    private val memoryScanHits = mutableStateListOf<MemoryScanHit>()
    private val liveFps = mutableIntStateOf(0)
    private val liveRamMb = mutableIntStateOf(0)
    private val liveTempC = mutableFloatStateOf(0f)
    private val rpgState = mutableStateOf(RpgMakerLiveState())
    private val touchLayoutState = mutableStateOf(WinPlayTouchLayout.defaultLayout())
    private val gamepadProfileState = mutableStateOf(WinPlayGamepadProfile.defaultRpgMaker())
    private val perfProfileState = mutableStateOf(WinPlayPerformanceProfile())
    private val cheatProfileState = mutableStateOf(WinPlayCheatProfile())
    private val launchUrlState = mutableStateOf<String?>(null)
    private val loadErrorState = mutableStateOf<String?>(null)
    private val missingEnginePackState = mutableStateOf(false)
    private val rendererCrashedState = mutableStateOf<String?>(null)
    private val stallWarningState = mutableStateOf<String?>(null)
    private val engineReadyState = mutableStateOf(false)
    private val bootProgressState = mutableFloatStateOf(0.06f)
    private val bootStatusState = mutableStateOf("Initializing WinPlay v5 engine...")
    private val bootModeTagState = mutableStateOf("")
    private val activeModCountState = mutableIntStateOf(0)
    private val webViewReloadNonce = mutableIntStateOf(0)
    private val drawerOpenExternalSignal = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enterImmersiveMode()
        requestGameAudioFocus()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (!engineReadyState.value) {
                    finish()
                } else {
                    drawerOpenExternalSignal.intValue += 1
                }
            }
        })

        val gameId = intent.getStringExtra(EXTRA_GAME_ID)
        val playSandbox = intent.getBooleanExtra(EXTRA_PLAY_SANDBOX, false)
        val openEditorImmediately = intent.getBooleanExtra(EXTRA_OPEN_LAYOUT_EDITOR, false)
        val openCheatsImmediately = intent.getBooleanExtra(EXTRA_OPEN_CHEATS_DRAWER, false)
        if (!playSandbox && gameId.isNullOrBlank()) {
            finish()
            return
        }

        val monitor = ConnectedGamepadMonitor(this).also { it.start() }
        gamepadMonitor = monitor
        sessionStartMs = System.currentTimeMillis()
        val app = WinPlayApp.from(this)

        lifecycleScope.launch {
            while (true) {
                sampleTelemetry()
                delay(2500L)
            }
        }

        setContent {
            WinPlayTheme(darkTheme = true) {
                val gameSnapshot = activeGameState.value
                val bridgeSnapshot = currentBridge

                if (gameSnapshot == null || (bridgeSnapshot == null && loadErrorState.value == null)) {
                    ObsidianBootSplash(
                        game = gameSnapshot,
                        status = bootStatusState.value,
                        modeTag = bootModeTagState.value,
                        progress = bootProgressState.floatValue,
                        activeModCount = activeModCountState.intValue,
                        cheatsArmed = cheatProfileState.value.masterEnabled,
                        errorCount = consoleLogs.count { it.level == "ERROR" || it.level == "CRASH" },
                        stallWarning = stallWarningState.value,
                        onRebuildAndRetry = { rebuildAndRelaunch(app) },
                        onOpenLogs = null,
                        onCancel = { finish() }
                    )
                } else {
                    GameRunnerHostScreen(
                        game = gameSnapshot,
                        launchUrl = launchUrlState.value,
                        loadError = loadErrorState.value,
                        missingEnginePack = missingEnginePackState.value,
                        rendererCrashedMessage = rendererCrashedState.value,
                        stallWarning = stallWarningState.value,
                        engineReady = engineReadyState.value,
                        bootProgress = bootProgressState.floatValue,
                        bootStatus = bootStatusState.value,
                        bootModeTag = bootModeTagState.value,
                        reloadNonce = webViewReloadNonce.intValue,
                        externalMenuSignal = drawerOpenExternalSignal.intValue,
                        bridge = bridgeSnapshot,
                        fps = liveFps.intValue,
                        ramMb = liveRamMb.intValue,
                        tempC = liveTempC.floatValue,
                        activeModCount = activeModCountState.intValue,
                        touchLayout = touchLayoutState.value,
                        gamepadProfile = gamepadProfileState.value,
                        perfProfile = perfProfileState.value,
                        cheatProfile = cheatProfileState.value,
                        rpgState = rpgState.value,
                        memoryScanHits = memoryScanHits,
                        consoleLogs = consoleLogs,
                        networkLogs = networkLogs,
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
                                }, 850L)
                            }
                        },
                        onRendererProcessGone = { didCrash ->
                            runOnUiThread {
                                detachAndDestroyWebView(webView)
                                webView = null
                                rendererCrashedState.value = if (didCrash) {
                                    "WebView graphics renderer crashed (RenderProcessGone)."
                                } else {
                                    "Android terminated the WebView renderer due to memory pressure (OOM). Lower resolution scale or close background apps."
                                }
                            }
                        },
                        onRebuildAndRetry = { rebuildAndRelaunch(app) },
                        onOpenEnginesHub = {
                            setResult(RESULT_OPEN_ENGINES_HUB)
                            finish()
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
                        onUpdatePerfProfile = { updated ->
                            perfProfileState.value = updated
                            lifecycleScope.launch { app.repository.updatePerfProfile(gameSnapshot.id, updated) }
                            val cap = if (updated.batterySaverMode) 30 else updated.targetFpsCap
                            webView?.evaluateJavascript("window.__winplayFpsCap = $cap;", null)
                        },
                        onUpdateCheatProfile = { updated ->
                            val wasDangerous = !cheatProfileState.value.oneHitKill && updated.oneHitKill
                            if (wasDangerous && updated.autoBackupBeforeInject) {
                                lifecycleScope.launch {
                                    app.repository.createSaveSnapshot(gameSnapshot, "Auto-Backup Before Cheat")
                                }
                            }
                            cheatProfileState.value = updated
                            pushCheatProfileToWebView(updated)
                            lifecycleScope.launch { app.repository.updateCheatProfile(gameSnapshot.id, updated) }
                        },
                        onTriggerCheatAction = { action, value ->
                            webView?.evaluateJavascript(
                                "window.__winplayTriggerCheatAction && window.__winplayTriggerCheatAction('$action', $value);",
                                null
                            )
                            Toast.makeText(this@GameRunnerActivity, "Cheat injected", Toast.LENGTH_SHORT).show()
                        },
                        onScanMemory = { mode, target ->
                            val safe = target.replace("'", "")
                            webView?.evaluateJavascript("window.__winplayScanMemory && window.__winplayScanMemory('$mode', '$safe');", null)
                        },
                        onToggleFreezePin = { key, value ->
                            val cur = cheatProfileState.value
                            val nextPins = cur.pinnedFreezeVars.toMutableMap()
                            if (nextPins.containsKey(key)) nextPins.remove(key) else nextPins[key] = value
                            val updated = cur.copy(masterEnabled = true, pinnedFreezeVars = nextPins)
                            cheatProfileState.value = updated
                            pushCheatProfileToWebView(updated)
                            lifecycleScope.launch { app.repository.updateCheatProfile(gameSnapshot.id, updated) }
                        },
                        onRefreshRpgState = {
                            webView?.evaluateJavascript("window.__winplayGetRpgState && window.__winplayGetRpgState();", null)
                        },
                        onPatchRpgState = { kind, idStr, value ->
                            val safeId = idStr.replace("'", "\\'")
                            val safeVal = value.replace("'", "\\'")
                            val argId = if (kind == "renpy_var" || kind == "renpy_jump") "'$safeId'" else safeId.ifBlank { "0" }
                            webView?.evaluateJavascript(
                                "window.__winplayPatchRpgState && window.__winplayPatchRpgState('$kind', $argId, '$safeVal');",
                                null
                            )
                        },
                        onQuickSaveBackup = {
                            webView?.evaluateJavascript("window.__winplayMirrorRenPySaves && window.__winplayMirrorRenPySaves();", null)
                            webView?.evaluateJavascript("window.__winplayMirrorWebSaves && window.__winplayMirrorWebSaves();", null)
                            lifecycleScope.launch {
                                delay(250L)
                                val res = app.repository.createSaveSnapshot(gameSnapshot, "In-Game Snapshot")
                                val msg = if (res.isSuccess) "Save ZIP backed up" else "No save files found yet"
                                Toast.makeText(this@GameRunnerActivity, msg, Toast.LENGTH_SHORT).show()
                            }
                        },
                        onCaptureScreenshot = { captureGameScreenshot(gameSnapshot.title) },
                        onToggleSoftKeyboard = { toggleSoftKeyboard() },
                        onCopyLogs = {
                            val text = buildString {
                                (rendererCrashedState.value ?: loadErrorState.value)?.let { appendLine(it) }
                                consoleLogs.forEach { appendLine("[${it.level}] ${it.message}") }
                            }.trim()
                            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("WinPlay Error Log", text))
                            Toast.makeText(this@GameRunnerActivity, "Copied error & traceback", Toast.LENGTH_SHORT).show()
                        },
                        onReload = {
                            rendererCrashedState.value = null
                            loadErrorState.value = null
                            stallWarningState.value = null
                            engineReadyState.value = false
                            bootProgressState.floatValue = 0.52f
                            bootStatusState.value = "Reloading game engine..."
                            webViewReloadNonce.intValue += 1
                        },
                        onExit = { finish() }
                    )
                }
            }
        }

        launchFromIntent(app, intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        launchFromIntent(WinPlayApp.from(this), intent)
    }

    private fun launchFromIntent(app: WinPlayApp, targetIntent: Intent) {
        val playSandbox = targetIntent.getBooleanExtra(EXTRA_PLAY_SANDBOX, false)
        val gameId = targetIntent.getStringExtra(EXTRA_GAME_ID)
        if (!playSandbox && gameId.isNullOrBlank()) return

        sessionStartMs = System.currentTimeMillis()
        consoleLogs.clear()
        networkLogs.clear()
        loadErrorState.value = null
        missingEnginePackState.value = false
        rendererCrashedState.value = null
        stallWarningState.value = null
        engineReadyState.value = false
        bootProgressState.floatValue = 0.06f

        startSerializedBoot {
            if (playSandbox) {
                bootBuiltinSandbox(app)
            } else {
                bootGameSession(app, gameId!!)
            }
        }
    }

    private fun startSerializedBoot(block: suspend () -> Unit) {
        bootJob?.cancel()
        watchdogJob?.cancel()
        bootJob = lifecycleScope.launch {
            try {
                block()
            } catch (_: CancellationException) {
            }
        }
    }

    private fun rebuildAndRelaunch(app: WinPlayApp) {
        val game = activeGameState.value ?: return
        rendererCrashedState.value = null
        loadErrorState.value = null
        missingEnginePackState.value = false
        stallWarningState.value = null
        engineReadyState.value = false
        bootProgressState.floatValue = 0.08f
        bootStatusState.value = "Rebuilding pack cleanly..."
        startSerializedBoot {
            bootGameSession(
                app = app,
                gameId = game.id,
                forceRebuildPack = true,
                useFreshPort = true
            )
        }
    }

    private suspend fun bootBuiltinSandbox(app: WinPlayApp) {
        val sandboxDir = File(cacheDir, "winplay_sandbox").apply { mkdirs() }
        val demoGame = GameEntity(
            id = SANDBOX_GAME_ID,
            title = "WinPlay Live Engine Sandbox",
            engineTypeId = EngineType.HTML5_WEB.id,
            engineVersion = "Core v5.0",
            rootPath = sandboxDir.absolutePath,
            treeUri = "",
            entryRelativePath = "index.html",
            saveDirPath = File(sandboxDir, "saves").apply { mkdirs() }.absolutePath
        )
        activeGameState.value = demoGame
        val appSettings = app.settingsStore.settings.first()
        val perf = WinPlayPerformanceProfile(
            showFpsHud = appSettings.defaultShowFpsHud,
            showExtendedTelemetry = appSettings.showExtendedTelemetry,
            targetFpsCap = appSettings.defaultFpsCap
        )
        perfProfileState.value = perf
        touchLayoutState.value = WinPlayTouchLayout.defaultLayout()
        gamepadProfileState.value = WinPlayGamepadProfile.defaultRpgMaker()
        cheatProfileState.value = appSettings.globalCheatProfile
        gamepadProcessor = GamepadEventProcessor(gamepadProfileState.value)
        applyOrientation("LANDSCAPE")
        bootModeTagState.value = "LIVE SANDBOX • INSTANT BOOT"
        bootProgressState.floatValue = 0.65f
        bootStatusState.value = "Launching interactive WinPlay sandbox..."

        val vfs = ModOverlayVfs(baseDir = sandboxDir)
        currentBridge = NodeJsPolyfillBridge(
            vfs = vfs,
            gameRootDir = sandboxDir,
            saveDir = File(demoGame.saveDirPath),
            onConsoleLog = { e -> runOnUiThread { if (consoleLogs.size > 200) consoleLogs.removeAt(0); consoleLogs.add(e) } },
            onFpsUpdate = { f -> runOnUiThread { liveFps.intValue = f } },
            onRpgStateSnapshot = { s -> runOnUiThread { rpgState.value = s } },
            onEngineReady = { runOnUiThread { bootProgressState.floatValue = 1f; engineReadyState.value = true } },
            onMemoryScanResults = { hits -> runOnUiThread { memoryScanHits.clear(); memoryScanHits.addAll(hits) } }
        )
        teardownActiveSession()
        val server = LocalGameServer(
            vfs = vfs,
            entryRelativePath = "index.html",
            isFlashSwf = false,
            isBuiltinSandbox = true,
            perfProfile = perf,
            initialCheatProfile = cheatProfileState.value,
            injectNodeNwPolyfill = false,
            preferredPort = 0
        )
        val url = withContext(Dispatchers.IO) { runCatching { server.start() }.getOrNull() }
        localServer = server
        webViewReloadNonce.intValue += 1
        launchUrlState.value = url
    }

    private suspend fun bootGameSession(
        app: WinPlayApp,
        gameId: String,
        overridePerf: WinPlayPerformanceProfile? = null,
        forceRebuildPack: Boolean = false,
        useFreshPort: Boolean = false
    ) {
        val game = app.repository.getGameById(gameId)
        if (game == null) {
            Toast.makeText(this@GameRunnerActivity, "Game not found", Toast.LENGTH_SHORT).show()
            finish()
            return
        }
        activeGameState.value = game
        val appSettings = app.settingsStore.settings.first()
        val gameRoot = File(game.rootPath)
        val engineType = EngineType.byId(game.engineTypeId)

        val perf = (overridePerf ?: game.perfProfile()).let { p ->
            p.copy(
                showFpsHud = p.showFpsHud && appSettings.defaultShowFpsHud,
                showExtendedTelemetry = p.showExtendedTelemetry || appSettings.showExtendedTelemetry,
                batterySaverMode = p.batterySaverMode || appSettings.batterySaverGlobal,
                targetFpsCap = if (p.targetFpsCap == 0) appSettings.defaultFpsCap else p.targetFpsCap
            )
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
        bootStatusState.value = "Preparing VFS & mod layers..."

        val enabledMods = app.repository.getEnabledModsForGame(game.id)
        val modDirs = enabledMods.map { File(it.modDirPath) }.filter { it.isDirectory }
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
                    stallWarningState.value = null
                    engineReadyState.value = true
                }
            },
            onBootError = { msg ->
                runOnUiThread {
                    if (!engineReadyState.value && loadErrorState.value == null) {
                        loadErrorState.value = msg
                    }
                }
            },
            onMemoryScanResults = { hits ->
                runOnUiThread {
                    memoryScanHits.clear()
                    memoryScanHits.addAll(hits)
                }
            }
        )

        var runtimePackDir: File? = null
        var renpyPack: RenPyPackResult? = null

        if (engineType == EngineType.RENPY_8 || engineType == EngineType.RENPY_7) {
            runtimePackDir = app.runtimePacks.getRuntimeDir(engineType.pluginEngineId)
                ?: app.runtimePacks.getRuntimeDir(EngineType.RENPY_8.pluginEngineId)
            if (runtimePackDir == null) {
                missingEnginePackState.value = true
                loadErrorState.value = "Ren'Py Engine Pack is not installed. Open Engines and install 'Ren'Py 8.3 Instant Engine Pack'."
                return
            }
            bootStatusState.value = "Indexing Ren'Py scripts & .rpa archives..."
            val packsRoot = RenPyWebPackBuilder.defaultPacksRoot(this@GameRunnerActivity)
            val runtimeHasOwnRenPyDir = File(runtimePackDir, "renpy/bootstrap.py").isFile
            val packRes = withContext(Dispatchers.IO) {
                RenPyWebPackBuilder.buildOrReuseInstantPack(
                    gameId = game.id,
                    gameRoot = gameRoot,
                    modDirs = modDirs,
                    cacheRoot = packsRoot,
                    progressiveStreaming = perf.renpyProgressiveStreaming,
                    forceRebuild = forceRebuildPack,
                    bundleGameRenPyDir = perf.bundleGameRenPyRuntime || !runtimeHasOwnRenPyDir,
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
                return
            }
            renpyPack = packRes.getOrThrow()
            // Step 1 Guard: Verify game.zip exists and is non-empty before starting server (prevents HTTP 404).
            if (!renpyPack.zipFile.isFile || renpyPack.zipFile.length() < 256L) {
                bootStatusState.value = "Verifying & rebuilding Ren'Py pack..."
                val retryRes = withContext(Dispatchers.IO) {
                    RenPyWebPackBuilder.buildOrReuseInstantPack(
                        gameId = game.id,
                        gameRoot = gameRoot,
                        modDirs = modDirs,
                        cacheRoot = packsRoot,
                        progressiveStreaming = perf.renpyProgressiveStreaming,
                        forceRebuild = true,
                        bundleGameRenPyDir = perf.bundleGameRenPyRuntime || !runtimeHasOwnRenPyDir,
                        context = this@GameRunnerActivity,
                        treeUriString = game.treeUri
                    )
                }
                if (retryRes.isFailure) {
                    loadErrorState.value = retryRes.exceptionOrNull()?.message ?: "Ren'Py game.zip could not be verified on disk."
                    return
                }
                renpyPack = retryRes.getOrThrow()
                if (!renpyPack.zipFile.isFile || renpyPack.zipFile.length() < 256L) {
                    loadErrorState.value = "Ren'Py game.zip is missing or empty after rebuild. Check free storage or switch to Track B Native Plugin."
                    return
                }
            }
            bootModeTagState.value = if (renpyPack.progressiveMode) {
                "PROGRESSIVE STREAM • ${formatByteSize(renpyPack.packSizeBytes)} core (${renpyPack.remoteAssetCount} streamed)"
            } else {
                "COMPACT PACK • ${formatByteSize(renpyPack.packSizeBytes)}"
            }
            if (game.coverPath.isNullOrBlank() && renpyPack.rpaReader != null) {
                lifecycleScope.launch(Dispatchers.IO) {
                    val coversDir = File(filesDir, "winplay_covers")
                    val extracted = CoverArtExtractor.extractRealCoverArt(gameRoot, engineType, coversDir, game.id, renpyPack.rpaReader)
                    if (extracted != null) app.repository.setCoverArtFile(game.id, extracted)
                }
            }
        } else if (engineType == EngineType.FLASH_SWF) {
            runtimePackDir = app.runtimePacks.getRuntimeDir(EngineType.FLASH_SWF.pluginEngineId)
        }

        bootProgressState.floatValue = 0.50f
        bootStatusState.value = if (engineType == EngineType.RENPY_8 || engineType == EngineType.RENPY_7) {
            "Starting Ren'Py WebAssembly runtime..."
        } else {
            "Booting embedded game engine..."
        }

        teardownActiveSession()
        val isRpgMakerWeb = engineType == EngineType.RPG_MAKER_MV || engineType == EngineType.RPG_MAKER_MZ
        val server = LocalGameServer(
            vfs = vfs,
            entryRelativePath = serverEntry,
            isFlashSwf = engineType == EngineType.FLASH_SWF,
            perfProfile = perf,
            initialCheatProfile = effectiveCheat,
            injectNodeNwPolyfill = isRpgMakerWeb,
            runtimePackDir = runtimePackDir,
            renpyGameZip = renpyPack?.zipFile,
            renpyGameDir = renpyPack?.gameDir,
            rpaReader = renpyPack?.rpaReader,
            preferredPort = if (useFreshPort) 0 else LocalGameServer.deterministicPortForGame(game.id),
            onAssetTraffic = { entry ->
                runOnUiThread {
                    if (networkLogs.size > 200) networkLogs.removeAt(0)
                    networkLogs.add(entry)
                }
            }
        )
        val url = withContext(Dispatchers.IO) {
            runCatching { server.start() }
        }.getOrElse { err ->
            loadErrorState.value = "Local game server failed to start: ${err.message}"
            null
        }
        localServer = server
        webViewReloadNonce.intValue += 1
        launchUrlState.value = url
        startBootWatchdog()
    }

    private fun detachAndDestroyWebView(target: WebView?) {
        target ?: return
        runCatching {
            target.stopLoading()
            target.removeJavascriptInterface(NodeJsPolyfillBridge.JS_BRIDGE_NAME)
            (target.parent as? ViewGroup)?.removeView(target)
            target.post { runCatching { target.destroy() } }
        }
    }

    private suspend fun teardownActiveSession() {
        withContext(Dispatchers.Main) {
            launchUrlState.value = null
            val oldWv = webView
            webView = null
            detachAndDestroyWebView(oldWv)
        }
        withContext(Dispatchers.IO) {
            localServer?.stop()
            localServer = null
        }
        delay(120L)
    }

    private fun startBootWatchdog() {
        watchdogJob?.cancel()
        watchdogJob = lifecycleScope.launch {
            var lastProg = bootProgressState.floatValue
            var stagnantSeconds = 0
            while (!engineReadyState.value && loadErrorState.value == null && rendererCrashedState.value == null) {
                delay(2000L)
                val nowProg = bootProgressState.floatValue
                if (nowProg > lastProg + 0.01f) {
                    lastProg = nowProg
                    stagnantSeconds = 0
                    stallWarningState.value = null
                } else {
                    stagnantSeconds += 2
                    if (stagnantSeconds >= 28 && stallWarningState.value == null) {
                        val lastErr = consoleLogs.lastOrNull { it.level == "ERROR" || it.level == "CRASH" }?.message
                        val failedReq = networkLogs.lastOrNull { it.statusCode >= 400 }
                        stallWarningState.value = when {
                            !lastErr.isNullOrBlank() -> "Boot stalled after error: ${lastErr.take(140)}"
                            failedReq != null -> "Missing asset HTTP ${failedReq.statusCode}: ${failedReq.path}"
                            else -> "Engine boot has paused at ${(nowProg * 100).toInt()}% (${bootStatusState.value}). Open Logs to inspect output or Rebuild Pack."
                        }
                    }
                }
            }
        }
    }

    private fun sampleTelemetry() {
        runCatching {
            val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val mi = ActivityManager.MemoryInfo()
            am.getMemoryInfo(mi)
            liveRamMb.intValue = ((mi.totalMem - mi.availMem) / (1024L * 1024L)).toInt()
            val bat = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val tempTenths = bat?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
            liveTempC.floatValue = tempTenths / 10f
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
        val safeKey = domKey.replace("'", "\'")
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

    override fun onPause() {
        super.onPause()
        webView?.evaluateJavascript("window.__winplaySetAudioPaused && window.__winplaySetAudioPaused(true);", null)
        webView?.evaluateJavascript("window.__winplayMirrorRenPySaves && window.__winplayMirrorRenPySaves();", null)
        webView?.evaluateJavascript("window.__winplayMirrorWebSaves && window.__winplayMirrorWebSaves();", null)
        webView?.onPause()
    }

    override fun onResume() {
        super.onResume()
        enterImmersiveMode()
        webView?.onResume()
        webView?.evaluateJavascript("window.__winplaySetAudioPaused && window.__winplaySetAudioPaused(false);", null)
    }

    override fun onDestroy() {
        bootJob?.cancel()
        watchdogJob?.cancel()
        val game = activeGameState.value
        val elapsed = (System.currentTimeMillis() - sessionStartMs).coerceAtLeast(0L)
        if (game != null && game.id != SANDBOX_GAME_ID && elapsed > 1000L) {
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
        detachAndDestroyWebView(webView)
        webView = null
        localServer?.stop()
        localServer = null
        super.onDestroy()
    }

    companion object {
        const val EXTRA_GAME_ID = "winplay.extra.GAME_ID"
        const val EXTRA_OPEN_LAYOUT_EDITOR = "winplay.extra.OPEN_LAYOUT_EDITOR"
        const val EXTRA_OPEN_CHEATS_DRAWER = "winplay.extra.OPEN_CHEATS_DRAWER"
        const val EXTRA_PLAY_SANDBOX = "winplay.extra.PLAY_SANDBOX"
        const val SANDBOX_GAME_ID = "__winplay_builtin_sandbox__"
        const val RESULT_OPEN_ENGINES_HUB = 9001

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

        fun createSandboxIntent(context: Context): Intent =
            Intent(context, GameRunnerActivity::class.java).apply {
                putExtra(EXTRA_PLAY_SANDBOX, true)
            }
    }
}

@Composable
private fun ObsidianBootSplash(
    game: GameEntity?,
    status: String,
    modeTag: String,
    progress: Float,
    activeModCount: Int,
    cheatsArmed: Boolean,
    errorCount: Int = 0,
    stallWarning: String? = null,
    onRebuildAndRetry: () -> Unit,
    onOpenLogs: (() -> Unit)? = null,
    onCancel: () -> Unit
) {
    val engine = remember(game?.engineTypeId) { game?.let { EngineType.byId(it.engineTypeId) } }
    val accent = engine?.let { Color(it.accentHex) } ?: WinPlayColors.AccentIndigo
    val pct = (progress * 100f).toInt().coerceIn(0, 100)
    val stage1Done = progress >= 0.14f
    val stage2Done = progress >= 0.50f
    val stage3Done = progress >= 0.99f

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(accent.copy(alpha = 0.16f), WinPlayColors.ObsidianVoid)
                )
            )
            .displayCutoutPadding()
            .padding(20.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(20.dp),
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth(0.90f)
                .clip(RoundedCornerShape(22.dp))
                .background(WinPlayColors.CardSurfaceGradient)
                .border(1.dp, WinPlayColors.SpecularBorderBrush, RoundedCornerShape(22.dp))
                .padding(20.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(width = 114.dp, height = 152.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
            ) {
                val coverFile = game?.coverPath?.let { File(it) }?.takeIf { it.isFile }
                if (coverFile != null) {
                    AsyncImage(
                        model = coverFile,
                        contentDescription = game?.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    WinPlayProceduralCover(
                        title = game?.title ?: "WinPlay",
                        engineBadge = engine?.shortBadge ?: "CORE",
                        accent = accent,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Column(
                verticalArrangement = Arrangement.spacedBy(9.dp),
                modifier = Modifier.weight(1f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(accent.copy(alpha = 0.18f))
                            .border(1.dp, accent.copy(alpha = 0.50f), CircleShape)
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = engine?.shortBadge ?: "ENGINE",
                            color = accent,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                    if (modeTag.isNotBlank()) {
                        Text(
                            text = modeTag,
                            color = WinPlayColors.AccentCyan,
                            fontSize = 9.5.sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Text(
                    text = game?.title ?: "Preparing Engine",
                    color = WinPlayColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(40.dp)) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            drawArc(
                                color = Color.White.copy(alpha = 0.10f),
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
                            )
                            drawArc(
                                brush = WinPlayColors.HeroPrimaryGradient,
                                startAngle = -90f,
                                sweepAngle = 360f * progress.coerceIn(0.05f, 1f),
                                useCenter = false,
                                style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round)
                            )
                        }
                        Text("$pct%", color = Color.White, fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(status, color = WinPlayColors.TextSecondary, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        WinPlayAnimatedProgressBar(progress = progress, accent = accent, modifier = Modifier.fillMaxWidth())
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    BootStepLine("1. Mount VFS & $activeModCount Mod Layer(s)", done = stage1Done, active = !stage1Done)
                    BootStepLine("2. Package & Stream Runtime Assets", done = stage2Done, active = stage1Done && !stage2Done)
                    BootStepLine(
                        "3. Start Renderer${if (cheatsArmed) " + Trainer Hooks" else ""}",
                        done = stage3Done,
                        active = stage2Done && !stage3Done
                    )
                }

                if (stallWarning != null) {
                    Text(
                        text = stallWarning,
                        color = WinPlayColors.StatusGold,
                        fontSize = 11.sp,
                        lineHeight = 15.sp
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (stallWarning != null || errorCount > 0) {
                        WinPlayPlasmaButton(
                            text = "Rebuild Pack",
                            onClick = onRebuildAndRetry,
                            icon = Icons.Rounded.Refresh,
                            style = PlasmaButtonStyle.GOLD,
                            compact = true
                        )
                    }
                    if (onOpenLogs != null) {
                        WinPlayPlasmaButton(
                            text = "Logs ($errorCount)",
                            onClick = onOpenLogs,
                            icon = Icons.Rounded.BugReport,
                            style = PlasmaButtonStyle.GHOST,
                            compact = true
                        )
                    }
                    WinPlayPlasmaButton("Cancel", onCancel, style = PlasmaButtonStyle.GHOST, compact = true)
                }
            }
        }
    }
}

@Composable
private fun BootStepLine(label: String, done: Boolean, active: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(
            imageVector = if (done) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
            contentDescription = null,
            tint = when {
                done -> WinPlayColors.StatusGreen
                active -> WinPlayColors.AccentCyan
                else -> WinPlayColors.TextMuted
            },
            modifier = Modifier.size(13.dp)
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
    missingEnginePack: Boolean,
    rendererCrashedMessage: String?,
    stallWarning: String?,
    engineReady: Boolean,
    bootProgress: Float,
    bootStatus: String,
    bootModeTag: String,
    reloadNonce: Int,
    externalMenuSignal: Int,
    bridge: NodeJsPolyfillBridge?,
    fps: Int,
    ramMb: Int,
    tempC: Float,
    activeModCount: Int,
    touchLayout: WinPlayTouchLayout,
    gamepadProfile: WinPlayGamepadProfile,
    perfProfile: WinPlayPerformanceProfile,
    cheatProfile: WinPlayCheatProfile,
    rpgState: RpgMakerLiveState,
    memoryScanHits: List<MemoryScanHit>,
    consoleLogs: List<RuntimeConsoleEntry>,
    networkLogs: List<AssetTrafficEntry>,
    controllersFlow: kotlinx.coroutines.flow.StateFlow<List<ConnectedControllerInfo>>,
    initialEditing: Boolean,
    initialCheatsDrawer: Boolean,
    onAttachWebView: (WebView) -> Unit,
    onNonRenPyPageFinished: () -> Unit,
    onRendererProcessGone: (Boolean) -> Unit,
    onRebuildAndRetry: () -> Unit,
    onOpenEnginesHub: () -> Unit,
    onVirtualKey: (String, Int, Boolean) -> Unit,
    onTouchLayoutChanged: (WinPlayTouchLayout) -> Unit,
    onSaveTouchLayout: () -> Unit,
    onSaveGamepadProfile: (WinPlayGamepadProfile) -> Unit,
    onUpdatePerfProfile: (WinPlayPerformanceProfile) -> Unit,
    onUpdateCheatProfile: (WinPlayCheatProfile) -> Unit,
    onTriggerCheatAction: (String, Long) -> Unit,
    onScanMemory: (String, String) -> Unit,
    onToggleFreezePin: (String, String) -> Unit,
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

    LaunchedEffect(externalMenuSignal) {
        if (externalMenuSignal > 0) {
            drawerOpen = !drawerOpen
            if (drawerOpen) onRefreshRpgState()
        }
    }

    val stealthGestureMod = if (engineReady && cheatProfile.stealthThreeFingerGesture && !drawerOpen && !isEditingLayout) {
        Modifier.pointerInput(cheatProfile.stealthThreeFingerGesture) {
            awaitPointerEventScope {
                var triggered = false
                while (true) {
                    val ev = awaitPointerEvent(PointerEventPass.Initial)
                    val pressedCount = ev.changes.count { it.pressed }
                    if (pressedCount >= 3 && !triggered) {
                        triggered = true
                        drawerTab = 1
                        drawerOpen = true
                        onRefreshRpgState()
                    } else if (pressedCount == 0) {
                        triggered = false
                    }
                }
            }
        }
    } else Modifier

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WinPlayColors.ObsidianVoid)
            .then(stealthGestureMod)
    ) {
        val activeCrash = rendererCrashedMessage ?: loadError
        if (activeCrash != null) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize().displayCutoutPadding().padding(20.dp)
            ) {
                WinPlayGlassCard(
                    accentColor = WinPlayColors.StatusRed,
                    cornerRadius = 20.dp,
                    modifier = Modifier.fillMaxWidth(0.90f)
                ) {
                    Column(
                        horizontalAlignment = Alignment.Start,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth().padding(20.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = WinPlayColors.StatusRed,
                                modifier = Modifier.size(24.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (rendererCrashedMessage != null) "WebView Renderer Terminated" else "Launch Error",
                                    color = WinPlayColors.TextPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${game.title} • ${EngineType.byId(game.engineTypeId).displayName}",
                                    color = WinPlayColors.TextSecondary,
                                    fontSize = 11.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(WinPlayColors.ObsidianVoid)
                                .border(1.dp, WinPlayColors.GlassBorderSubtle, RoundedCornerShape(12.dp))
                                .padding(12.dp)
                        ) {
                            Text(
                                text = activeCrash.take(700),
                                color = WinPlayColors.TextPrimary,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace,
                                lineHeight = 15.5.sp,
                                maxLines = 8,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        val isRenPyTitle = EngineType.byId(game.engineTypeId).let { it == EngineType.RENPY_8 || it == EngineType.RENPY_7 }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (missingEnginePack || (rendererCrashedMessage != null && isRenPyTitle)) {
                                WinPlayPlasmaButton(
                                    text = if (isRenPyTitle) "Install Native Plugin" else "Open Engines",
                                    onClick = onOpenEnginesHub,
                                    icon = WinPlayIcons.EngineHub,
                                    style = PlasmaButtonStyle.PRIMARY,
                                    compact = true
                                )
                            } else {
                                WinPlayPlasmaButton(
                                    text = "Rebuild & Retry",
                                    onClick = onRebuildAndRetry,
                                    icon = Icons.Rounded.DeleteSweep,
                                    style = PlasmaButtonStyle.EMERALD,
                                    compact = true
                                )
                            }
                            WinPlayPlasmaButton("Copy Error", onCopyLogs, icon = Icons.Rounded.ContentCopy, style = PlasmaButtonStyle.GHOST, compact = true)
                            WinPlayPlasmaButton("Library", onExit, style = PlasmaButtonStyle.GHOST, compact = true)
                        }
                    }
                }
            }
            return@Box
        }

        if (launchUrl != null && bridge != null) {
            androidx.compose.runtime.key(reloadNonce) {
                AndroidView(
                    modifier = Modifier.fillMaxSize(),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            setBackgroundColor(AndroidColor.BLACK)
                            setLayerType(View.LAYER_TYPE_HARDWARE, null)
                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                databaseEnabled = true
                                allowFileAccess = true
                                allowContentAccess = true
                                mediaPlaybackRequiresUserGesture = false
                                cacheMode = if (perfProfile.enableWasmDiskCache) WebSettings.LOAD_DEFAULT else WebSettings.LOAD_NO_CACHE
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

                                override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                                    onRendererProcessGone(detail?.didCrash() == true)
                                    return true
                                }
                            }
                            onAttachWebView(this)
                            loadUrl(launchUrl)
                        }
                    }
                )
            }
        }

        if (engineReady && perfProfile.batterySaverMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x33000000))
            )
        }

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

        if (engineReady && !isEditingLayout && !drawerOpen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .displayCutoutPadding()
                    .padding(10.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .size(36.dp)
                        .alpha(0.45f)
                        .clip(RoundedCornerShape(11.dp))
                        .background(WinPlayColors.ObsidianCard.copy(alpha = 0.88f))
                        .border(1.dp, WinPlayColors.GlassBorderStrong, RoundedCornerShape(11.dp))
                        .clickable {
                            drawerTab = 0
                            drawerOpen = true
                            onRefreshRpgState()
                        }
                ) {
                    Icon(WinPlayIcons.MenuDeck, contentDescription = "Console Menu", tint = Color.White, modifier = Modifier.size(16.dp))
                }

                if (perfProfile.showFpsHud || perfProfile.showExtendedTelemetry) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .alpha(0.42f)
                            .clip(CircleShape)
                            .background(WinPlayColors.ObsidianCard.copy(alpha = 0.88f))
                            .border(1.dp, WinPlayColors.GlassBorderSubtle, CircleShape)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(WinPlayIcons.TelemetryPulse, contentDescription = null, tint = WinPlayColors.AccentCyan, modifier = Modifier.size(11.dp))
                        val telemetryText = if (perfProfile.showExtendedTelemetry) {
                            "${fps}fps • ${ramMb}MB • ${"%.1f".format(tempC)}°C"
                        } else {
                            "${fps} fps"
                        }
                        Text(telemetryText, color = Color.White, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                    }
                }

                val cheatCornerAlignment = when (cheatProfile.stealthCornerPosition.uppercase()) {
                    "BOTTOM_RIGHT" -> Alignment.BottomEnd
                    "BOTTOM_LEFT" -> Alignment.BottomStart
                    else -> Alignment.TopEnd
                }
                val cheatAlpha = cheatProfile.stealthCornerOpacity.coerceIn(0.06f, 0.85f)

                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(cheatCornerAlignment)
                        .size(36.dp)
                        .alpha(cheatAlpha)
                        .clip(CircleShape)
                        .background(WinPlayColors.ObsidianCard.copy(alpha = 0.88f))
                        .border(1.dp, if (cheatProfile.masterEnabled) WinPlayColors.StatusGold else WinPlayColors.GlassBorderStrong, CircleShape)
                        .clickable {
                            drawerTab = 1
                            drawerOpen = true
                            onRefreshRpgState()
                        }
                ) {
                    Icon(
                        imageVector = WinPlayIcons.TrainerBolt,
                        contentDescription = "Stealth Cheat Trigger",
                        tint = if (cheatProfile.masterEnabled) WinPlayColors.StatusGold else Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = !engineReady && activeCrash == null,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(260)),
            modifier = Modifier.fillMaxSize()
        ) {
            ObsidianBootSplash(
                game = game,
                status = bootStatus,
                modeTag = bootModeTag,
                progress = bootProgress,
                activeModCount = activeModCount,
                cheatsArmed = cheatProfile.masterEnabled,
                errorCount = consoleLogs.count { it.level == "ERROR" || it.level == "CRASH" },
                stallWarning = stallWarning,
                onRebuildAndRetry = onRebuildAndRetry,
                onOpenLogs = {
                    drawerTab = 4
                    drawerOpen = true
                },
                onCancel = onExit
            )
        }

        AnimatedVisibility(
            visible = drawerOpen,
            enter = slideInHorizontally(initialOffsetX = { -it }) + fadeIn(),
            exit = slideOutHorizontally(targetOffsetX = { -it }) + fadeOut(),
            modifier = Modifier.align(Alignment.CenterStart)
        ) {
            ObsidianInGameDrawer(
                gameTitle = game.title,
                activeModCount = activeModCount,
                selectedTab = drawerTab,
                onSelectTab = {
                    drawerTab = it
                    if (it == 1 || it == 2) onRefreshRpgState()
                },
                touchLayout = touchLayout,
                perfProfile = perfProfile,
                cheatProfile = cheatProfile,
                rpgState = rpgState,
                memoryScanHits = memoryScanHits,
                consoleLogs = consoleLogs,
                networkLogs = networkLogs,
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
                onUpdatePerfProfile = onUpdatePerfProfile,
                onUpdateCheatProfile = onUpdateCheatProfile,
                onTriggerCheatAction = onTriggerCheatAction,
                onScanMemory = onScanMemory,
                onToggleFreezePin = onToggleFreezePin,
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
                onRebuildAndRetry = {
                    drawerOpen = false
                    onRebuildAndRetry()
                },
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
private fun ObsidianInGameDrawer(
    gameTitle: String,
    activeModCount: Int,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    touchLayout: WinPlayTouchLayout,
    perfProfile: WinPlayPerformanceProfile,
    cheatProfile: WinPlayCheatProfile,
    rpgState: RpgMakerLiveState,
    memoryScanHits: List<MemoryScanHit>,
    consoleLogs: List<RuntimeConsoleEntry>,
    networkLogs: List<AssetTrafficEntry>,
    onClose: () -> Unit,
    onToggleTouchControls: (Boolean) -> Unit,
    onOpenLayoutEditor: () -> Unit,
    onOpenGamepadMapper: () -> Unit,
    onUpdatePerfProfile: (WinPlayPerformanceProfile) -> Unit,
    onUpdateCheatProfile: (WinPlayCheatProfile) -> Unit,
    onTriggerCheatAction: (String, Long) -> Unit,
    onScanMemory: (String, String) -> Unit,
    onToggleFreezePin: (String, String) -> Unit,
    onQuickSaveBackup: () -> Unit,
    onCaptureScreenshot: () -> Unit,
    onToggleSoftKeyboard: () -> Unit,
    onQuickMacroKey: (String, Int) -> Unit,
    onRefreshRpgState: () -> Unit,
    onPatchRpgState: (String, String, String) -> Unit,
    onCopyLogs: () -> Unit,
    onRebuildAndRetry: () -> Unit,
    onReload: () -> Unit,
    onExit: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .width(348.dp)
            .background(WinPlayColors.ObsidianBase)
            .border(1.dp, WinPlayColors.GlassBorderStrong)
            .displayCutoutPadding()
            .padding(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(gameTitle, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 14.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("WinPlay v4.0 • $activeModCount mod(s)", color = WinPlayColors.AccentCyan, fontSize = 10.5.sp)
            }
            IconButton(onClick = onClose, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(18.dp))
            }
        }

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(vertical = 8.dp)
        ) {
            item { WinPlayFilterPill("Controls", selectedTab == 0, { onSelectTab(0) }, WinPlayColors.AccentIndigo) }
            item { WinPlayFilterPill("Cheats", selectedTab == 1, { onSelectTab(1) }, WinPlayColors.StatusGold) }
            item { WinPlayFilterPill("Scanner", selectedTab == 2, { onSelectTab(2) }, WinPlayColors.StatusGreen) }
            item { WinPlayFilterPill("Net (${networkLogs.size})", selectedTab == 3, { onSelectTab(3) }, WinPlayColors.AccentCyan) }
            item { WinPlayFilterPill("Logs (${consoleLogs.size})", selectedTab == 4, { onSelectTab(4) }, WinPlayColors.StatusRed) }
        }

        when (selectedTab) {
            0 -> {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                            WinPlayPlasmaButton("Quick Save (F5)", { onQuickMacroKey("F5", 116) }, Modifier.weight(1f), Icons.Rounded.Save, PlasmaButtonStyle.EMERALD, compact = true)
                            WinPlayPlasmaButton("Quick Load (F9)", { onQuickMacroKey("F9", 120) }, Modifier.weight(1f), Icons.Rounded.Refresh, PlasmaButtonStyle.GHOST, compact = true)
                        }
                    }
                    item {
                        WinPlayGroupedCard {
                            DrawerToggleRow("On-Screen Buttons", touchLayout.enabled, onToggleTouchControls)
                            WinPlayGroupDivider()
                            DrawerToggleRow("Battery Saver (30 FPS + Dim)", perfProfile.batterySaverMode) {
                                onUpdatePerfProfile(perfProfile.copy(batterySaverMode = it))
                            }
                            WinPlayGroupDivider()
                            DrawerToggleRow("Extended RAM & Temp HUD", perfProfile.showExtendedTelemetry) {
                                onUpdatePerfProfile(perfProfile.copy(showExtendedTelemetry = it))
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
                    item { WinPlayPlasmaButton("Mirror & Backup Save ZIP", onQuickSaveBackup, Modifier.fillMaxWidth(), WinPlayIcons.SaveVault, PlasmaButtonStyle.GHOST, compact = true) }
                    item {
                        Text("QUICK KEYS", color = WinPlayColors.TextMuted, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(5.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            val macros = listOf("Esc" to 27, "Space" to 32, "Enter" to 13, "Ctrl" to 17, "Shift+O" to 79, "H" to 72)
                            items(macros) { (label, code) ->
                                WinPlayFilterPill(label, false, { onQuickMacroKey(label, code) })
                            }
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            WinPlayPlasmaButton("Reload", onReload, Modifier.weight(1f), Icons.Rounded.Refresh, PlasmaButtonStyle.GHOST, compact = true)
                            WinPlayPlasmaButton("Rebuild Pack", onRebuildAndRetry, Modifier.weight(1f), Icons.Rounded.DeleteSweep, PlasmaButtonStyle.GOLD, compact = true)
                        }
                    }
                }
                HorizontalDivider(color = WinPlayColors.GlassBorderSubtle, modifier = Modifier.padding(vertical = 8.dp))
                WinPlayPlasmaButton("Exit to Library", onExit, Modifier.fillMaxWidth(), Icons.Rounded.ExitToApp, PlasmaButtonStyle.DANGER, compact = true)
            }

            1 -> LiveCheatDrawerTab(cheatProfile, onUpdateCheatProfile, onTriggerCheatAction, Modifier.weight(1f))

            2 -> LiveScannerDrawerTab(
                rpgState = rpgState,
                scanHits = memoryScanHits,
                pinnedVars = cheatProfile.pinnedFreezeVars,
                onScan = onScanMemory,
                onTogglePin = onToggleFreezePin,
                onRefresh = onRefreshRpgState,
                onPatch = onPatchRpgState,
                modifier = Modifier.weight(1f)
            )

            3 -> {
                Column(modifier = Modifier.weight(1f)) {
                    Text("LIVE ASSET STREAM WATERFALL", color = WinPlayColors.AccentCyan, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 0.8.sp)
                    Spacer(Modifier.height(6.dp))
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(12.dp))
                            .background(WinPlayColors.ObsidianVoid)
                            .border(1.dp, WinPlayColors.GlassBorderSubtle, RoundedCornerShape(12.dp))
                            .padding(10.dp)
                    ) {
                        if (networkLogs.isEmpty()) {
                            item { Text("No local HTTP requests logged yet.", color = WinPlayColors.TextMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace) }
                        }
                        items(networkLogs.asReversed()) { req ->
                            val statusColor = when {
                                req.statusCode >= 400 -> WinPlayColors.StatusRed
                                req.source == "RPA" -> WinPlayColors.StatusGreen
                                req.source == "MOD" -> WinPlayColors.StatusGold
                                else -> WinPlayColors.AccentCyan
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("${req.statusCode}", color = statusColor, fontSize = 10.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                                Text("[${req.source}]", color = WinPlayColors.TextSecondary, fontSize = 9.5.sp, fontFamily = FontFamily.Monospace)
                                Text(req.path, color = Color.White, fontSize = 10.sp, fontFamily = FontFamily.Monospace, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                Text("${req.latencyMs}ms", color = WinPlayColors.TextMuted, fontSize = 9.5.sp, fontFamily = FontFamily.Monospace)
                            }
                        }
                    }
                }
            }

            4 -> {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.BugReport, contentDescription = null, tint = WinPlayColors.StatusRed, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Console & Tracebacks", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                        }
                        IconButton(onClick = onCopyLogs, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(WinPlayColors.ObsidianVoid)
                            .border(1.dp, WinPlayColors.GlassBorderSubtle, RoundedCornerShape(12.dp))
                            .padding(10.dp),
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
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        WinPlayPlasmaButton("Rebuild Pack", onRebuildAndRetry, Modifier.weight(1f), Icons.Rounded.DeleteSweep, PlasmaButtonStyle.GOLD, compact = true)
                        WinPlayPlasmaButton("Copy Logs", onCopyLogs, Modifier.weight(1f), Icons.Rounded.ContentCopy, PlasmaButtonStyle.GHOST, compact = true)
                    }
                }
            }
        }
    }
}

@Composable
private fun DrawerToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp)
    ) {
        Text(label, color = Color.White, fontSize = 12.sp, modifier = Modifier.weight(1f).padding(end = 8.dp))
        WinPlayToggle(checked = checked, onCheckedChange = onChange)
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
                DrawerCheatRow("Master Cheat Engine", "Activate live hooks", cheat.masterEnabled) { onUpdate(cheat.copy(masterEnabled = it)) }
                WinPlayGroupDivider()
                DrawerCheatRow("Money Cheat (\$${cheat.moneyAmount})", "Lock cash & currency", cheat.moneyCheat) { onUpdate(cheat.copy(masterEnabled = true, moneyCheat = it)) }
                WinPlayGroupDivider()
                DrawerCheatRow("Unlimited Life", "Infinite HP & God Mode", cheat.unlimitedLife) { onUpdate(cheat.copy(masterEnabled = true, unlimitedLife = it)) }
                WinPlayGroupDivider()
                DrawerCheatRow("Unlimited Gold", "Lock gold at 9,999,999", cheat.unlimitedGold) { onUpdate(cheat.copy(masterEnabled = true, unlimitedGold = it)) }
                WinPlayGroupDivider()
                DrawerCheatRow("Infinite Mana / MP / TP", "Full MP, Energy & 100 TP", cheat.infiniteMpTp) { onUpdate(cheat.copy(masterEnabled = true, infiniteMpTp = it)) }
                WinPlayGroupDivider()
                DrawerCheatRow("Free Shopping", "Buy anything at zero cost", cheat.freeShopping) { onUpdate(cheat.copy(masterEnabled = true, freeShopping = it)) }
                WinPlayGroupDivider()
                DrawerCheatRow("Always Crit & Max Stats", "100% critical + stat boost", cheat.alwaysCritMaxStats) { onUpdate(cheat.copy(masterEnabled = true, alwaysCritMaxStats = it)) }
                WinPlayGroupDivider()
                DrawerCheatRow("1-Hit Kill", "9,999,999 instant damage", cheat.oneHitKill) { onUpdate(cheat.copy(masterEnabled = true, oneHitKill = it)) }
                WinPlayGroupDivider()
                DrawerCheatRow("No Encounters", "Skip random map battles", cheat.noEncounters) { onUpdate(cheat.copy(masterEnabled = true, noEncounters = it)) }
                WinPlayGroupDivider()
                DrawerCheatRow("Walk Through Walls", "Disable map collision", cheat.walkThroughWalls) { onUpdate(cheat.copy(masterEnabled = true, walkThroughWalls = it)) }
                WinPlayGroupDivider()
                DrawerCheatRow("Instant Escape Battle", "100% flee success", cheat.instantEscapeBattle) { onUpdate(cheat.copy(masterEnabled = true, instantEscapeBattle = it)) }
                WinPlayGroupDivider()
                DrawerCheatRow("Ren'Py Console & Skip", "Unlock dev console + skip", cheat.renpyDevConsole) { onUpdate(cheat.copy(masterEnabled = true, renpyDevConsole = it, renpyForceSkip = it)) }
                WinPlayGroupDivider()
                DrawerCheatRow("Ren'Py Unlock Gallery", "Unlock persistent CG flags", cheat.renpyUnlockGallery) { onUpdate(cheat.copy(masterEnabled = true, renpyUnlockGallery = it)) }
                WinPlayGroupDivider()
                DrawerCheatRow("Ren'Py Force Rollback", "Allow dialogue rewind", cheat.renpyForceRollback) { onUpdate(cheat.copy(masterEnabled = true, renpyForceRollback = it)) }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("SPEEDHACK & XP BOOST", color = WinPlayColors.TextMuted, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1.0f, 2.0f, 3.0f, 4.0f).forEach { spd ->
                        WinPlayFilterPill("${spd.toInt()}x Spd", cheat.speedMultiplier == spd, {
                            onUpdate(cheat.copy(masterEnabled = true, speedMultiplier = spd))
                        }, WinPlayColors.StatusGold)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(1.0f, 2.0f, 5.0f, 10.0f).forEach { xp ->
                        WinPlayFilterPill("${xp.toInt()}x XP", cheat.xpMultiplier == xp, {
                            onUpdate(cheat.copy(masterEnabled = true, xpMultiplier = xp))
                        }, WinPlayColors.AccentBlue)
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                WinPlayPlasmaButton("Inject \$${cheat.moneyAmount} Now", { onTriggerAction("inject_money", cheat.moneyAmount) }, Modifier.fillMaxWidth(), WinPlayIcons.MoneyVault, PlasmaButtonStyle.GOLD, compact = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    WinPlayPlasmaButton("Full Heal", { onTriggerAction("heal_all", 0L) }, Modifier.weight(1f), WinPlayIcons.HeartShield, PlasmaButtonStyle.EMERALD, compact = true)
                    WinPlayPlasmaButton("Escape Fight", { onTriggerAction("escape_battle", 0L) }, Modifier.weight(1f), WinPlayIcons.EscapeDoor, PlasmaButtonStyle.GHOST, compact = true)
                }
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
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(title, color = Color.White, fontWeight = FontWeight.Medium, fontSize = 12.sp)
            Text(subtitle, color = WinPlayColors.TextSecondary, fontSize = 9.5.sp)
        }
        WinPlayToggle(checked = checked, onCheckedChange = onChange, activeColor = WinPlayColors.StatusGold)
    }
}

@Composable
private fun LiveScannerDrawerTab(
    rpgState: RpgMakerLiveState,
    scanHits: List<MemoryScanHit>,
    pinnedVars: Map<String, String>,
    onScan: (String, String) -> Unit,
    onTogglePin: (String, String) -> Unit,
    onRefresh: () -> Unit,
    onPatch: (String, String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var scanDraft by remember { mutableStateOf("") }

    Column(modifier = modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(WinPlayIcons.MemoryRadar, contentDescription = null, tint = WinPlayColors.StatusGreen, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (rpgState.detected) "${rpgState.engine} RAM Scanner" else "Live Memory Scanner", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
            IconButton(onClick = onRefresh, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = Color.White, modifier = Modifier.size(16.dp))
            }
        }

        // Exact / Increased / Decreased Live Value Search
        OutlinedTextField(
            value = scanDraft,
            onValueChange = { scanDraft = it.filter { ch -> ch.isDigit() || ch == '-' }.take(12) },
            placeholder = { Text("Exact value to scan (e.g. 500)...", color = WinPlayColors.TextMuted, fontSize = 11.sp) },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = WinPlayColors.StatusGreen,
                unfocusedBorderColor = WinPlayColors.HairlineBorder,
                focusedContainerColor = WinPlayColors.SurfaceLow,
                unfocusedContainerColor = WinPlayColors.SurfaceLow
            ),
            modifier = Modifier.fillMaxWidth()
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item { WinPlayFilterPill("Exact", false, { onScan("exact", scanDraft) }, WinPlayColors.StatusGreen) }
            item { WinPlayFilterPill("Inc ↑", false, { onScan("increased", "") }, WinPlayColors.AccentBlue) }
            item { WinPlayFilterPill("Dec ↓", false, { onScan("decreased", "") }, WinPlayColors.StatusGold) }
            item { WinPlayFilterPill("List All", false, { onScan("reset", "") }) }
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
            if (scanHits.isNotEmpty()) {
                item { Text("SCAN MATCHES (${scanHits.size})", color = WinPlayColors.StatusGreen, fontSize = 9.5.sp, fontWeight = FontWeight.Bold) }
                items(scanHits) { hit ->
                    val pinKey = if (hit.kind == "variable") "var:${hit.key}" else hit.key
                    val isPinned = pinnedVars.containsKey(pinKey)
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(hit.label, color = Color.White, fontSize = 10.5.sp, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(hit.value, color = WinPlayColors.StatusGold, fontFamily = FontFamily.Monospace, fontSize = 10.5.sp, modifier = Modifier.padding(end = 4.dp))
                        IconButton(onClick = { onTogglePin(pinKey, hit.value) }, modifier = Modifier.size(26.dp)) {
                            Icon(Icons.Rounded.PushPin, contentDescription = "Freeze", tint = if (isPinned) WinPlayColors.StatusGold else WinPlayColors.TextMuted, modifier = Modifier.size(14.dp))
                        }
                        WinPlayFilterPill("+999", false, {
                            val next = (hit.value.toDoubleOrNull()?.toLong() ?: 0L) + 999L
                            onPatch(hit.kind, hit.key, next.toString())
                        }, WinPlayColors.StatusGold)
                    }
                }
            }

            if (rpgState.renpyAffectionVars.isNotEmpty()) {
                item { Text("REN'PY AFFECTION & RELATIONSHIPS", color = WinPlayColors.StatusGold, fontSize = 9.5.sp, fontWeight = FontWeight.Bold) }
                items(rpgState.renpyAffectionVars.entries.toList()) { (k, v) ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(k, color = Color.White, fontSize = 11.sp, modifier = Modifier.weight(1f), maxLines = 1)
                        Text(v, color = WinPlayColors.StatusGreen, fontFamily = FontFamily.Monospace, fontSize = 11.sp, modifier = Modifier.padding(end = 6.dp))
                        WinPlayFilterPill("+10", false, {
                            val next = (v.toDoubleOrNull()?.toLong() ?: 0L) + 10L
                            onPatch("renpy_var", k, next.toString())
                        }, WinPlayColors.StatusGreen)
                    }
                }
            }

            if (rpgState.renpyLabels.isNotEmpty()) {
                item { Text("REN'PY SCENE / LABEL JUMPER", color = WinPlayColors.AccentBlue, fontSize = 9.5.sp, fontWeight = FontWeight.Bold) }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(rpgState.renpyLabels.take(25)) { lbl ->
                            WinPlayFilterPill(lbl, false, { onPatch("renpy_jump", lbl, "") }, WinPlayColors.AccentBlue)
                        }
                    }
                }
            }

            if (rpgState.rpgItems.isNotEmpty()) {
                item { Text("RPG MAKER ITEM SPAWNER (+10)", color = WinPlayColors.StatusGold, fontSize = 9.5.sp, fontWeight = FontWeight.Bold) }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(rpgState.rpgItems.entries.toList().take(30)) { (id, name) ->
                            WinPlayFilterPill(name.take(16), false, { onPatch("give_item", id, "10") }, WinPlayColors.StatusGold)
                        }
                    }
                }
            }

            if (rpgState.rpgMaps.isNotEmpty()) {
                item { Text("RPG MAKER MAP TELEPORTER", color = WinPlayColors.AccentBlue, fontSize = 9.5.sp, fontWeight = FontWeight.Bold) }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(rpgState.rpgMaps.entries.toList().take(25)) { (id, name) ->
                            WinPlayFilterPill("#$id ${name.take(12)}", false, { onPatch("teleport", id, "") }, WinPlayColors.AccentBlue)
                        }
                    }
                }
            }

            if (rpgState.switches.isNotEmpty()) {
                item { Text("SWITCHES", color = WinPlayColors.TextSecondary, fontSize = 9.5.sp, fontWeight = FontWeight.Bold) }
                items(rpgState.switches.entries.toList().take(30)) { (label, value) ->
                    val id = label.substringBefore(':').filter { it.isDigit() }
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text(label, color = Color.White, fontSize = 10.5.sp, modifier = Modifier.weight(1f), maxLines = 1)
                        WinPlayToggle(checked = value, onCheckedChange = { next -> if (id.isNotBlank()) onPatch("switch", id, next.toString()) }, activeColor = WinPlayColors.StatusGreen)
                    }
                }
            }
        }
    }
}