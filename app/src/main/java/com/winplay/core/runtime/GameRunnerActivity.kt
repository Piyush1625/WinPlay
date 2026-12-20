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
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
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
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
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
import com.winplay.core.audit.AiDiagnosis
import com.winplay.core.audit.AiRepairAction
import com.winplay.core.audit.AssetTrafficEntry
import com.winplay.core.audit.SelfHealEvent
import com.winplay.core.audit.WinPlaySelfHealer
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Pure Black AMOLED Universal Game Runner Host Activity (WinPlay v3.0).
 *
 * Key Breakthroughs:
 * - Instant ~1–2s Ren'Py boot via Progressive Download + Zero-Copy `.rpa` Virtual Streaming.
 * - `onRenderProcessGone()` crash/OOM interceptor + 30s Boot Watchdog + WinPlay Self-Healer
 *   (NEVER silently kills the activity back to Library!).
 * - Dedicated non-overlapping display-cutout-safe HUD slots:
 *   Top-Left = Menu ONLY | Top-Center = Telemetry ONLY | Top-Right = Stealth Cheat Trigger!
 * - 3-Finger Stealth Tap Gesture + Android Back-Button Safety Drawer + 5-Tab Console Drawer
 *   (Controls, 15 Cheats, Live Memory Scanner/Affection/Labels/Items/Teleport, Network Waterfall, AI & Logs).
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
    private val rendererCrashedState = mutableStateOf<String?>(null)
    private val stallWarningState = mutableStateOf<String?>(null)
    private val engineReadyState = mutableStateOf(false)
    private val bootProgressState = mutableFloatStateOf(0.06f)
    private val bootStatusState = mutableStateOf("Initializing WinPlay engine...")
    private val bootModeTagState = mutableStateOf("")
    private val activeModCountState = mutableIntStateOf(0)
    private val webViewReloadNonce = mutableIntStateOf(0)
    private val drawerOpenExternalSignal = mutableIntStateOf(0)
    private val liveAiDiagnosisState = mutableStateOf<AiDiagnosis?>(null)
    private var autoHealAttemptedThisLaunch = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enterImmersiveMode()
        requestGameAudioFocus()

        // Intercept Android Back gesture so players NEVER accidentally kill an unsaved session!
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

        // Lightweight RAM & Thermal sampler (2s cadence, zero jank)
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
                val selfHealFeed by WinPlaySelfHealer.events.collectAsState()

                if (gameSnapshot == null || (bridgeSnapshot == null && loadErrorState.value == null)) {
                    AmoledBootSplash(
                        game = gameSnapshot,
                        status = bootStatusState.value,
                        modeTag = bootModeTagState.value,
                        progress = bootProgressState.floatValue,
                        activeModCount = activeModCountState.intValue,
                        cheatsArmed = cheatProfileState.value.masterEnabled,
                        errorCount = consoleLogs.count { it.level == "ERROR" || it.level == "CRASH" },
                        stallDiagnosis = stallWarningState.value,
                        onAutoRecoverSafeMode = { triggerSafeModeRecovery(app) },
                        onOpenLogs = null,
                        onCancel = { finish() }
                    )
                } else {
                    GameRunnerHostScreen(
                        game = gameSnapshot,
                        launchUrl = launchUrlState.value,
                        loadError = loadErrorState.value,
                        rendererCrashedMessage = rendererCrashedState.value,
                        liveAiDiagnosis = liveAiDiagnosisState.value,
                        stallDiagnosis = stallWarningState.value,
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
                        selfHealEvents = selfHealFeed,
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
                                val raw = if (didCrash) {
                                    "WebView graphics renderer crashed (RenderProcessGone)."
                                } else {
                                    "Android killed WebView renderer (OOM memory pressure)."
                                }
                                handleRuntimeFailureWithAi(app, raw, isRendererGone = true)
                            }
                        },
                        onAutoRecoverSafeMode = { triggerSafeModeRecovery(app) },
                        onApplyAiDiagnosis = { diag -> executeAiRepairAction(app, diag) },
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

        // Launch game pipeline (or instant 0.2s built-in interactive sandbox!)
        lifecycleScope.launch {
            if (playSandbox) {
                bootBuiltinSandbox(app)
            } else {
                bootGameSession(app, gameId!!)
            }
        }
    }

    private suspend fun bootBuiltinSandbox(app: WinPlayApp) {
        val sandboxDir = File(cacheDir, "winplay_sandbox").apply { mkdirs() }
        val demoGame = GameEntity(
            id = SANDBOX_GAME_ID,
            title = "WinPlay Live Engine Sandbox",
            engineTypeId = EngineType.HTML5_WEB.id,
            engineVersion = "Core v3.2",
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
        bootModeTagState.value = "INSTANT SANDBOX • 0.2s BOOT"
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

        var perf = (overridePerf ?: game.perfProfile()).let { p ->
            p.copy(
                showFpsHud = p.showFpsHud && appSettings.defaultShowFpsHud,
                showExtendedTelemetry = p.showExtendedTelemetry || appSettings.showExtendedTelemetry,
                batterySaverMode = p.batterySaverMode || appSettings.batterySaverGlobal,
                targetFpsCap = if (p.targetFpsCap == 0) appSettings.defaultFpsCap else p.targetFpsCap,
                selfHealEnabled = p.selfHealEnabled && appSettings.autoSelfHeal
            )
        }

        // Autonomous Self-Healer Pre-Flight Checks (RAM / OOM Guard + 120Hz Refresh Pacing!)
        if (perf.selfHealEnabled) {
            val memAssess = withContext(Dispatchers.IO) {
                WinPlaySelfHealer.assessPreFlightMemory(this@GameRunnerActivity, gameRoot, perf)
            }
            if (memAssess.forceProgressiveStreaming && !perf.renpyProgressiveStreaming) {
                perf = perf.copy(renpyProgressiveStreaming = true)
            }
            if (memAssess.recommendedResolutionScale < perf.resolutionScale) {
                perf = perf.copy(resolutionScale = memAssess.recommendedResolutionScale)
            }
            val displayHz = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) display?.refreshRate ?: 60f else 60f
            }.getOrDefault(60f)
            perf = WinPlaySelfHealer.healRefreshRateForEngine(engineType, displayHz, perf)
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
        bootStatusState.value = "Preparing lazy VFS & mod layers..."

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
                        handleRuntimeFailureWithAi(app, msg, isRendererGone = false)
                    }
                }
            },
            onSelfHealFromJs = { cat, issue, fix ->
                WinPlaySelfHealer.recordHeal(cat, issue, fix)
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
                loadErrorState.value = "Ren'Py Engine Pack not installed. Open Engines and tap Install on 'Ren'Py 8.3 Instant Engine Pack'."
                return
            }
            bootStatusState.value = "Reading Ren'Py scripts & .rpa indexes..."
            val packRes = withContext(Dispatchers.IO) {
                RenPyWebPackBuilder.buildOrReuseInstantPack(
                    gameId = game.id,
                    gameRoot = gameRoot,
                    modDirs = modDirs,
                    cacheRoot = cacheDir,
                    progressiveStreaming = perf.renpyProgressiveStreaming,
                    forceRebuild = forceRebuildPack,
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
                val errMsg = packRes.exceptionOrNull()?.message ?: "Could not package Ren'Py game folder."
                liveAiDiagnosisState.value = WinPlaySelfHealer.analyzeErrorLog(errMsg, game.id, game.title)
                loadErrorState.value = errMsg
                return
            }
            renpyPack = packRes.getOrThrow()
            bootModeTagState.value = if (renpyPack.progressiveMode) {
                "INSTANT STREAM • ${formatByteSize(renpyPack.packSizeBytes)} core (${renpyPack.remoteAssetCount} streamed)"
            } else {
                "COMPACT PACK • ${formatByteSize(renpyPack.packSizeBytes)}"
            }
            // Auto-extract real cover art straight from RPA if game had none!
            if (game.coverPath.isNullOrBlank() && renpyPack.rpaReader != null) {
                lifecycleScope.launch(Dispatchers.IO) {
                    val coversDir = File(filesDir, "winplay_covers")
                    val extracted = WinPlaySelfHealer.autoExtractRealCoverArt(gameRoot, engineType, coversDir, game.id, renpyPack.rpaReader)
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
            val errMsg = "Server startup failed: ${err.message}"
            liveAiDiagnosisState.value = WinPlaySelfHealer.analyzeErrorLog(errMsg, game.id, game.title)
            loadErrorState.value = errMsg
            null
        }
        localServer = server
        webViewReloadNonce.intValue += 1
        launchUrlState.value = url
        startBootWatchdog()
    }

    private suspend fun teardownActiveSession() {
        withContext(Dispatchers.Main) {
            launchUrlState.value = null
            webView?.apply {
                stopLoading()
                removeJavascriptInterface(NodeJsPolyfillBridge.JS_BRIDGE_NAME)
                destroy()
            }
            webView = null
        }
        withContext(Dispatchers.IO) {
            localServer?.stop()
            localServer = null
        }
        delay(150L)
    }

    private fun handleRuntimeFailureWithAi(app: WinPlayApp, rawError: String, isRendererGone: Boolean) {
        val game = activeGameState.value
        val combined = buildString {
            appendLine(rawError)
            consoleLogs.takeLast(6).forEach { appendLine("[${it.level}] ${it.message}") }
        }
        val diag = WinPlaySelfHealer.analyzeErrorLog(combined, game?.id, game?.title)
        liveAiDiagnosisState.value = diag

        if (diag.autoApplicable && !autoHealAttemptedThisLaunch && perfProfileState.value.selfHealEnabled) {
            autoHealAttemptedThisLaunch = true
            WinPlaySelfHealer.recordHeal(
                category = "AI Auto-Doctor",
                issue = "${diag.title} (${diag.confidencePercent}% match)",
                fix = diag.recommendedFix
            )
            executeAiRepairAction(app, diag)
            return
        }

        if (isRendererGone) {
            webView?.destroy()
            webView = null
            rendererCrashedState.value = rawError
        } else {
            loadErrorState.value = rawError
        }
    }

    private fun executeAiRepairAction(app: WinPlayApp, diagnosis: AiDiagnosis) {
        if (diagnosis.action == AiRepairAction.INSTALL_RENPY_PACK) {
            setResult(RESULT_OPEN_ENGINES_HUB)
            finish()
            return
        }
        if (diagnosis.action == AiRepairAction.REQUEST_STORAGE_ACCESS) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                val permIntent = Intent(android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                    data = android.net.Uri.parse("package:$packageName")
                }
                runCatching { startActivity(permIntent) }.onFailure {
                    startActivity(Intent(android.provider.Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                }
            }
            return
        }
        val game = activeGameState.value ?: return
        val updatedPerf = WinPlaySelfHealer.applyRepairToProfile(perfProfileState.value, diagnosis.action)
        val forceRebuild = diagnosis.action == AiRepairAction.REBUILD_RENPY_PACK_WITH_MAINPY ||
            diagnosis.action == AiRepairAction.PRUNE_STALE_CACHES
        val freshPort = diagnosis.action == AiRepairAction.RETRY_FRESH_LOOPBACK_PORT || forceRebuild

        rendererCrashedState.value = null
        loadErrorState.value = null
        stallWarningState.value = null
        engineReadyState.value = false
        bootProgressState.floatValue = 0.08f
        bootStatusState.value = "WinPlay AI (${diagnosis.confidencePercent}%): ${diagnosis.actionLabel}..."

        lifecycleScope.launch {
            if (diagnosis.action == AiRepairAction.PRUNE_STALE_CACHES) {
                withContext(Dispatchers.IO) { RenPyWebPackBuilder.clearPackCache(cacheDir) }
            }
            app.repository.updatePerfProfile(game.id, updatedPerf)
            bootGameSession(
                app = app,
                gameId = game.id,
                overridePerf = updatedPerf,
                forceRebuildPack = forceRebuild,
                useFreshPort = freshPort
            )
        }
    }

    private fun startBootWatchdog() {
        lifecycleScope.launch {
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
                    if (stagnantSeconds >= 30 && stallWarningState.value == null) {
                        stallWarningState.value = WinPlaySelfHealer.diagnoseBootStall(
                            status = bootStatusState.value,
                            progress = nowProg,
                            consoleLogs = consoleLogs,
                            networkLogs = networkLogs
                        )
                    }
                }
            }
        }
    }

    private fun triggerSafeModeRecovery(app: WinPlayApp) {
        val game = activeGameState.value ?: return
        val healedPerf = WinPlaySelfHealer.buildCrashRecoveryProfile(perfProfileState.value, didCrash = rendererCrashedState.value != null)
        rendererCrashedState.value = null
        loadErrorState.value = null
        stallWarningState.value = null
        engineReadyState.value = false
        bootProgressState.floatValue = 0.10f
        bootStatusState.value = "WinPlay AI: Rebooting in Low-RAM Safe Mode..."
        lifecycleScope.launch {
            app.repository.updatePerfProfile(game.id, healedPerf)
            bootGameSession(
                app = app,
                gameId = game.id,
                overridePerf = healedPerf,
                forceRebuildPack = true,
                useFreshPort = true
            )
        }
    }

    private fun sampleTelemetry() {
        runCatching {
            val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val mi = ActivityManager.MemoryInfo()
            am.getMemoryInfo(mi)
            val usedMb = ((mi.totalMem - mi.availMem) / (1024L * 1024L)).toInt()
            liveRamMb.intValue = usedMb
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

    override fun onPause() {
        super.onPause()
        webView?.evaluateJavascript("window.__winplaySetAudioPaused && window.__winplaySetAudioPaused(true);", null)
        webView?.evaluateJavascript("window.__winplayMirrorRenPySaves && window.__winplayMirrorRenPySaves();", null)
        webView?.onPause()
    }

    override fun onResume() {
        super.onResume()
        enterImmersiveMode()
        webView?.onResume()
        webView?.evaluateJavascript("window.__winplaySetAudioPaused && window.__winplaySetAudioPaused(false);", null)
    }

    override fun onDestroy() {
        val game = activeGameState.value
        val elapsed = (System.currentTimeMillis() - sessionStartMs).coerceAtLeast(0L)
        if (game != null && game.id != SANDBOX_GAME_ID && elapsed > 1000L) {
            val app = WinPlayApp.from(this)
            val crashes = consoleLogs.filter { it.level == "CRASH" || it.level == "ERROR" }
            val latestHeal = WinPlaySelfHealer.events.value.lastOrNull()?.fixApplied.orEmpty()
            app.applicationScope.launch {
                app.repository.recordSession(game.id, elapsed)
                if (latestHeal.isNotBlank()) app.repository.updateSelfHealSummary(game.id, latestHeal)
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
private fun AmoledBootSplash(
    game: GameEntity?,
    status: String,
    modeTag: String,
    progress: Float,
    activeModCount: Int,
    cheatsArmed: Boolean,
    errorCount: Int = 0,
    stallDiagnosis: String? = null,
    onAutoRecoverSafeMode: () -> Unit,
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
            .displayCutoutPadding()
            .padding(20.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.align(Alignment.TopEnd)
        ) {
            if (errorCount > 0 && onOpenLogs != null) {
                WinPlayFilterPill("Logs ($errorCount)", true, onOpenLogs, WinPlayColors.StatusRed)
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
                Icon(Icons.Rounded.Close, contentDescription = "Cancel", tint = WinPlayColors.TextSecondary, modifier = Modifier.size(16.dp))
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.align(Alignment.Center).fillMaxWidth(0.88f)
        ) {
            WinPlayGlassCard(cornerRadius = 18.dp, modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    modifier = Modifier.fillMaxWidth().padding(18.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.size(88.dp)) {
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
                                .size(72.dp)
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

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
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
                            Text("$pct%", color = Color.White, fontFamily = FontFamily.Monospace, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            BootMetaChip(engine?.shortBadge ?: "ENGINE", WinPlayColors.TextPrimary)
                            if (modeTag.isNotBlank()) BootMetaChip(modeTag.take(28), WinPlayColors.StatusGreen)
                            if (activeModCount > 0) BootMetaChip("$activeModCount MODS", WinPlayColors.AccentBlue)
                            if (cheatsArmed) BootMetaChip("CHEATS", WinPlayColors.StatusGold)
                        }

                        WinPlayAnimatedProgressBar(progress = progress, accent = WinPlayColors.AccentWhite)

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            BootStageRow("Lazy VFS & self-heal RAM guard ready", stage1Done, !stage1Done)
                            BootStageRow(if (!stage2Done && stage1Done) status else "Progressive core pack & local server live", stage2Done, stage1Done && !stage2Done)
                            BootStageRow(if (stage2Done && !stage3Done) status else "Initialize runtime & render first frame", stage3Done, stage2Done && !stage3Done)
                        }
                    }
                }
            }

            if (stallDiagnosis != null) {
                WinPlayGlassCard(accentColor = WinPlayColors.StatusGold, cornerRadius = 14.dp, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth().padding(12.dp)
                    ) {
                        Icon(WinPlayIcons.AiShield, contentDescription = null, tint = WinPlayColors.StatusGold, modifier = Modifier.size(18.dp))
                        Text(stallDiagnosis, color = WinPlayColors.TextPrimary, fontSize = 11.5.sp, modifier = Modifier.weight(1f))
                        WinPlayPlasmaButton("AI Safe Mode", onAutoRecoverSafeMode, style = PlasmaButtonStyle.GOLD, compact = true)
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
        Text(text, color = tint, fontSize = 9.sp, fontWeight = FontWeight.Medium, fontFamily = FontFamily.Monospace, maxLines = 1)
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
    rendererCrashedMessage: String?,
    liveAiDiagnosis: AiDiagnosis?,
    stallDiagnosis: String?,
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
    selfHealEvents: List<SelfHealEvent>,
    controllersFlow: kotlinx.coroutines.flow.StateFlow<List<ConnectedControllerInfo>>,
    initialEditing: Boolean,
    initialCheatsDrawer: Boolean,
    onAttachWebView: (WebView) -> Unit,
    onNonRenPyPageFinished: () -> Unit,
    onRendererProcessGone: (Boolean) -> Unit,
    onAutoRecoverSafeMode: () -> Unit,
    onApplyAiDiagnosis: (AiDiagnosis) -> Unit,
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

    // 3-Finger Stealth Tap Gesture (opens Cheats Drawer even with 0% visible button!)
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
            .background(WinPlayColors.AmoledBlack)
            .then(stealthGestureMod)
    ) {
        // Error / Renderer Crash Recovery Screen with Live AI Diagnosis (NEVER overlaps touch buttons!)
        val activeCrash = rendererCrashedMessage ?: loadError
        if (activeCrash != null) {
            val diag = liveAiDiagnosis ?: remember(activeCrash) { WinPlaySelfHealer.analyzeErrorLog(activeCrash, game.id, game.title) }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize().displayCutoutPadding().padding(20.dp)
            ) {
                WinPlayGlassCard(
                    accentColor = if (rendererCrashedMessage != null) WinPlayColors.StatusGold else WinPlayColors.StatusRed,
                    cornerRadius = 18.dp,
                    modifier = Modifier.fillMaxWidth(0.88f)
                ) {
                    Column(
                        horizontalAlignment = Alignment.Start,
                        verticalArrangement = Arrangement.spacedBy(9.dp),
                        modifier = Modifier.fillMaxWidth().padding(18.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                                Icon(
                                    imageVector = WinPlayIcons.AiShield,
                                    contentDescription = null,
                                    tint = WinPlayColors.StatusGold,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = diag.title,
                                    color = Color.White,
                                    fontSize = 14.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "${diag.confidencePercent}% AI MATCH",
                                color = WinPlayColors.StatusGold,
                                fontSize = 9.sp,
                                fontFamily = FontFamily.Monospace,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(diag.rootCause, color = WinPlayColors.TextPrimary, fontSize = 11.5.sp, lineHeight = 15.sp)
                        Text("Recommended Fix: ${diag.recommendedFix}", color = WinPlayColors.StatusGreen, fontSize = 11.sp, lineHeight = 14.5.sp)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(WinPlayColors.AmoledBlack)
                                .border(1.dp, WinPlayColors.HairlineBorder, RoundedCornerShape(10.dp))
                                .padding(10.dp)
                        ) {
                            Text(
                                text = activeCrash.take(420),
                                color = WinPlayColors.TextSecondary,
                                fontSize = 10.sp,
                                fontFamily = FontFamily.Monospace,
                                maxLines = 5,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.height(2.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            val showPrimaryAiBtn = diag.action != AiRepairAction.NONE &&
                                diag.action != AiRepairAction.SWITCH_LOW_RAM_SAFE_MODE
                            if (showPrimaryAiBtn) {
                                WinPlayPlasmaButton(
                                    text = diag.actionLabel,
                                    onClick = { onApplyAiDiagnosis(diag) },
                                    icon = WinPlayIcons.AiShield,
                                    style = PlasmaButtonStyle.EMERALD,
                                    compact = true
                                )
                            } else {
                                WinPlayPlasmaButton(
                                    text = "Retry Safe Mode",
                                    onClick = onAutoRecoverSafeMode,
                                    icon = WinPlayIcons.AiShield,
                                    style = PlasmaButtonStyle.GOLD,
                                    compact = true
                                )
                            }
                            if (consoleLogs.isNotEmpty() || activeCrash.isNotBlank()) {
                                WinPlayPlasmaButton("Copy Error", onCopyLogs, icon = Icons.Rounded.ContentCopy, style = PlasmaButtonStyle.GHOST, compact = true)
                            }
                            WinPlayPlasmaButton("Library", onExit, style = PlasmaButtonStyle.PRIMARY, compact = true)
                        }
                    }
                }
            }
            return@Box
        }

        // 1. Live WebView Layer (re-mounts cleanly on reloadNonce!)
        if (launchUrl != null && bridge != null) {
            androidx.compose.runtime.key(reloadNonce) {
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
                                    return true // Handled! Prevents Android from silently exiting back to Library!
                                }
                            }
                            onAttachWebView(this)
                            loadUrl(launchUrl)
                        }
                    }
                )
            }
        }

        // Optional Battery Saver AMOLED Night Dim Layer (non-blocking touch pass-through!)
        if (engineReady && perfProfile.batterySaverMode) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x33000000))
            )
        }

        // 2. Virtual Touch Controls (strictly gated behind engineReady)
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

        // 3. DEDICATED NON-OVERLAPPING SAFE-AREA HUD SLOTS (ZERO ICON COLLISION!)
        if (engineReady && !isEditingLayout && !drawerOpen) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .displayCutoutPadding()
                    .padding(10.dp)
            ) {
                // SLOT A — TOP-LEFT: Pure Menu Trigger ONLY (never shares space with FPS!)
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .size(34.dp)
                        .alpha(0.38f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xD9000000))
                        .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                        .clickable {
                            drawerTab = 0
                            drawerOpen = true
                            onRefreshRpgState()
                        }
                ) {
                    Icon(WinPlayIcons.MenuDeck, contentDescription = "Console Menu", tint = Color.White, modifier = Modifier.size(16.dp))
                }

                // SLOT B — TOP-CENTER: Dedicated Telemetry Capsule ONLY (strictly separated from Menu & Cheats!)
                if (perfProfile.showFpsHud || perfProfile.showExtendedTelemetry) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .alpha(0.36f)
                            .clip(CircleShape)
                            .background(Color(0xCC000000))
                            .border(1.dp, Color.White.copy(alpha = 0.20f), CircleShape)
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(WinPlayIcons.TelemetryPulse, contentDescription = null, tint = WinPlayColors.StatusGreen, modifier = Modifier.size(11.dp))
                        val telemetryText = if (perfProfile.showExtendedTelemetry) {
                            "${fps}fps • ${ramMb}MB • ${"%.1f".format(tempC)}°C"
                        } else {
                            "${fps} fps"
                        }
                        Text(telemetryText, color = Color.White, fontSize = 10.sp, fontFamily = FontFamily.Monospace)
                    }
                }

                // SLOT C — TOP-RIGHT / BOTTOM-RIGHT / BOTTOM-LEFT: Dedicated Stealth Cheat Trigger
                // (Explicitly never uses Top-Left so it can NEVER collide with Slot A Menu!)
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
                        .size(34.dp)
                        .alpha(cheatAlpha)
                        .clip(CircleShape)
                        .background(Color(0xD9000000))
                        .border(1.dp, if (cheatProfile.masterEnabled) WinPlayColors.StatusGold else Color.White.copy(alpha = 0.30f), CircleShape)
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

        // 4. SINGLE Unified Pure-Black Boot Splash — smoothly dissolves on first rendered frame!
        AnimatedVisibility(
            visible = !engineReady && activeCrash == null,
            enter = fadeIn(tween(150)),
            exit = fadeOut(tween(260)),
            modifier = Modifier.fillMaxSize()
        ) {
            AmoledBootSplash(
                game = game,
                status = bootStatus,
                modeTag = bootModeTag,
                progress = bootProgress,
                activeModCount = activeModCount,
                cheatsArmed = cheatProfile.masterEnabled,
                errorCount = consoleLogs.count { it.level == "ERROR" || it.level == "CRASH" },
                stallDiagnosis = stallDiagnosis,
                onAutoRecoverSafeMode = onAutoRecoverSafeMode,
                onOpenLogs = {
                    drawerTab = 4
                    drawerOpen = true
                },
                onCancel = onExit
            )
        }

        // 5. Pure Black AMOLED 5-Tab In-Game Console Drawer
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
                perfProfile = perfProfile,
                cheatProfile = cheatProfile,
                rpgState = rpgState,
                memoryScanHits = memoryScanHits,
                consoleLogs = consoleLogs,
                networkLogs = networkLogs,
                selfHealEvents = selfHealEvents,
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
                onApplyAiDiagnosis = { diag ->
                    drawerOpen = false
                    onApplyAiDiagnosis(diag)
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
private fun AmoledInGameDrawer(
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
    selfHealEvents: List<SelfHealEvent>,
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
    onApplyAiDiagnosis: (AiDiagnosis) -> Unit,
    onReload: () -> Unit,
    onExit: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .width(344.dp)
            .background(WinPlayColors.AmoledBlack)
            .border(1.dp, WinPlayColors.HairlineBorder)
            .displayCutoutPadding()
            .padding(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(gameTitle, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("WinPlay v3 • $activeModCount mod(s) • ${selfHealEvents.size} AI heal(s)", color = WinPlayColors.TextSecondary, fontSize = 10.sp)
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
            item { WinPlayFilterPill("Scanner", selectedTab == 2, { onSelectTab(2) }, WinPlayColors.StatusGreen) }
            item { WinPlayFilterPill("Net (${networkLogs.size})", selectedTab == 3, { onSelectTab(3) }, WinPlayColors.AccentBlue) }
            item { WinPlayFilterPill("AI & Logs (${consoleLogs.size})", selectedTab == 4, { onSelectTab(4) }, WinPlayColors.StatusRed) }
        }

        when (selectedTab) {
            0 -> {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                    item {
                        // Quick Save State & Bookmark Strip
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
                    item { WinPlayPlasmaButton("Reload Game Engine", onReload, Modifier.fillMaxWidth(), Icons.Rounded.Refresh, PlasmaButtonStyle.GHOST, compact = true) }
                }
                HorizontalDivider(color = WinPlayColors.HairlineBorder, modifier = Modifier.padding(vertical = 8.dp))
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
                // Live Asset Network Waterfall Monitor (Feature #55)
                Column(modifier = Modifier.weight(1f)) {
                    Text("LIVE ASSET STREAM WATERFALL", color = WinPlayColors.AccentBlue, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.8.sp)
                    Spacer(Modifier.height(6.dp))
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(WinPlayColors.SurfaceLow)
                            .border(1.dp, WinPlayColors.HairlineBorder, RoundedCornerShape(10.dp))
                            .padding(8.dp)
                    ) {
                        if (networkLogs.isEmpty()) {
                            item { Text("No local HTTP requests logged yet.", color = WinPlayColors.TextMuted, fontSize = 11.sp, fontFamily = FontFamily.Monospace) }
                        }
                        items(networkLogs.asReversed()) { req ->
                            val statusColor = when {
                                req.statusCode >= 400 -> WinPlayColors.StatusRed
                                req.source == "RPA" -> WinPlayColors.StatusGreen
                                req.source == "MOD" -> WinPlayColors.StatusGold
                                else -> WinPlayColors.AccentBlue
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
                // WinPlay Advanced AI Doctor + Self-Healing Feed + Console Tracebacks
                val latestErrText = remember(consoleLogs.size) {
                    consoleLogs.filter { it.level == "CRASH" || it.level == "ERROR" }
                        .takeLast(5)
                        .joinToString("\n") { it.message }
                }
                val liveDiag = remember(latestErrText) {
                    if (latestErrText.isNotBlank()) WinPlaySelfHealer.analyzeErrorLog(latestErrText) else null
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (liveDiag != null) {
                        WinPlayGlassCard(accentColor = WinPlayColors.StatusGold, cornerRadius = 11.dp, modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text("AI Doctor: ${liveDiag.title}", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    Text("${liveDiag.confidencePercent}%", color = WinPlayColors.StatusGold, fontSize = 9.5.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold)
                                }
                                Text(liveDiag.recommendedFix, color = WinPlayColors.StatusGreen, fontSize = 10.sp)
                                if (liveDiag.action != AiRepairAction.NONE) {
                                    WinPlayPlasmaButton(
                                        text = "Apply AI Fix: ${liveDiag.actionLabel}",
                                        onClick = { onApplyAiDiagnosis(liveDiag) },
                                        icon = WinPlayIcons.AiShield,
                                        style = PlasmaButtonStyle.EMERALD,
                                        compact = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                    if (selfHealEvents.isNotEmpty()) {
                        WinPlayGroupedCard(title = "WinPlay AI Auto-Fixes (${selfHealEvents.size})") {
                            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                selfHealEvents.takeLast(4).asReversed().forEach { ev ->
                                    Column {
                                        Text("${ev.category}: ${ev.issueDetected}", color = WinPlayColors.StatusGold, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                                        Text("→ ${ev.fixApplied}", color = WinPlayColors.StatusGreen, fontSize = 10.sp)
                                    }
                                }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(WinPlayIcons.AiShield, contentDescription = null, tint = WinPlayColors.StatusGold, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Console & Tracebacks", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        IconButton(onClick = onCopyLogs, modifier = Modifier.size(30.dp)) {
                            Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", tint = Color.White, modifier = Modifier.size(16.dp))
                        }
                    }
                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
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
