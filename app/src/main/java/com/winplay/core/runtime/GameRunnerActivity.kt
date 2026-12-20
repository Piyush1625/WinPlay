package com.winplay.core.runtime

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.graphics.Color as AndroidColor
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.winplay.core.ui.components.VirtualTouchOverlay
import com.winplay.core.ui.theme.WinPlayTheme
import com.winplay.sdk.WinPlayGamepadProfile
import com.winplay.sdk.WinPlayPerformanceProfile
import com.winplay.sdk.WinPlayTouchLayout
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Built-In Universal Web Engine Host Activity.
 *
 * Runs RPG Maker MV/MZ (with synchronous `nw.js` + Node `fs` polyfill), HTML5, Twine,
 * TyranoBuilder, Unity WebGL (COOP/COEP + `.br`/`.gz`), and Adobe Flash `.swf` directly
 * inside an immersive hardware-accelerated WebView backed by [LocalGameServer] + [ModOverlayVfs].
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
    private val launchUrlState = mutableStateOf<String?>(null)
    private val loadErrorState = mutableStateOf<String?>(null)
    private val activeModCountState = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enterImmersiveMode()
        requestGameAudioFocus()

        val gameId = intent.getStringExtra(EXTRA_GAME_ID)
        val openEditorImmediately = intent.getBooleanExtra(EXTRA_OPEN_LAYOUT_EDITOR, false)
        if (gameId.isNullOrBlank()) {
            finish()
            return
        }

        val monitor = ConnectedGamepadMonitor(this).also { it.start() }
        gamepadMonitor = monitor
        sessionStartMs = System.currentTimeMillis()

        val app = WinPlayApp.from(this)
        lifecycleScope.launch {
            val game = app.repository.getGameById(gameId)
            if (game == null) {
                Toast.makeText(this@GameRunnerActivity, "Game not found in library", Toast.LENGTH_SHORT).show()
                finish()
                return@launch
            }
            activeGame = game
            val perf = game.perfProfile()
            val touch = game.touchLayout()
            val pad = game.gamepadProfile()
            perfProfileState.value = perf
            touchLayoutState.value = touch
            gamepadProfileState.value = pad
            gamepadProcessor = GamepadEventProcessor(pad)
            applyOrientation(perf.orientationMode)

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
            val bridge = NodeJsPolyfillBridge(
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
            val server = LocalGameServer(
                vfs = vfs,
                entryRelativePath = serverEntry,
                isFlashSwf = engineType == EngineType.FLASH_SWF,
                perfProfile = perf
            )
            val url = withContext(Dispatchers.IO) {
                runCatching { server.start() }
            }.getOrElse { err ->
                loadErrorState.value = "Failed to start local game server: ${err.message}"
                null
            }
            localServer = server
            launchUrlState.value = url

            setContent {
                WinPlayTheme(darkTheme = true) {
                    GameRunnerHostScreen(
                        game = game,
                        launchUrl = launchUrlState.value,
                        loadError = loadErrorState.value,
                        bridge = bridge,
                        fps = liveFps.intValue,
                        activeModCount = activeModCountState.intValue,
                        touchLayout = touchLayoutState.value,
                        gamepadProfile = gamepadProfileState.value,
                        perfProfile = perfProfileState.value,
                        rpgState = rpgState.value,
                        consoleLogs = consoleLogs,
                        controllersFlow = monitor.controllers,
                        initialEditing = openEditorImmediately,
                        onAttachWebView = { wv -> webView = wv },
                        onVirtualKey = { domKey, code, down -> injectVirtualKey(domKey, code, down) },
                        onTouchLayoutChanged = { updated -> touchLayoutState.value = updated },
                        onSaveTouchLayout = {
                            lifecycleScope.launch {
                                app.repository.updateTouchLayout(game.id, touchLayoutState.value)
                                Toast.makeText(this@GameRunnerActivity, "Touch layout saved", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onSaveGamepadProfile = { updated ->
                            gamepadProfileState.value = updated
                            gamepadProcessor?.updateProfile(updated)
                            lifecycleScope.launch {
                                app.repository.updateGamepadProfile(game.id, updated)
                                Toast.makeText(this@GameRunnerActivity, "Gamepad profile saved", Toast.LENGTH_SHORT).show()
                            }
                        },
                        onRefreshRpgState = {
                            webView?.evaluateJavascript("window.__winplayGetRpgState && window.__winplayGetRpgState();", null)
                        },
                        onPatchRpgState = { kind, id, value ->
                            val safeVal = value.replace("'", "\\'")
                            webView?.evaluateJavascript(
                                "window.__winplayPatchRpgState && window.__winplayPatchRpgState('$kind', $id, '$safeVal');",
                                null
                            )
                        },
                        onQuickSaveBackup = {
                            lifecycleScope.launch {
                                val res = app.repository.createSaveSnapshot(game, "In-Game Quick Snapshot")
                                val msg = if (res.isSuccess) "Save snapshot backed up!" else "No save files found yet"
                                Toast.makeText(this@GameRunnerActivity, msg, Toast.LENGTH_SHORT).show()
                            }
                        },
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

        fun createIntent(context: Context, gameId: String, openLayoutEditor: Boolean = false): Intent {
            return Intent(context, GameRunnerActivity::class.java).apply {
                putExtra(EXTRA_GAME_ID, gameId)
                putExtra(EXTRA_OPEN_LAYOUT_EDITOR, openLayoutEditor)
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
    rpgState: RpgMakerLiveState,
    consoleLogs: List<RuntimeConsoleEntry>,
    controllersFlow: kotlinx.coroutines.flow.StateFlow<List<ConnectedControllerInfo>>,
    initialEditing: Boolean,
    onAttachWebView: (WebView) -> Unit,
    onVirtualKey: (String, Int, Boolean) -> Unit,
    onTouchLayoutChanged: (WinPlayTouchLayout) -> Unit,
    onSaveTouchLayout: () -> Unit,
    onSaveGamepadProfile: (WinPlayGamepadProfile) -> Unit,
    onRefreshRpgState: () -> Unit,
    onPatchRpgState: (String, Int, String) -> Unit,
    onQuickSaveBackup: () -> Unit,
    onCopyLogs: () -> Unit,
    onReload: () -> Unit,
    onExit: () -> Unit
) {
    val controllers by controllersFlow.collectAsState()
    var isEditingLayout by remember { mutableStateOf(initialEditing) }
    var drawerOpen by remember { mutableStateOf(false) }
    var showGamepadDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (loadError != null) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxSize().padding(24.dp)
            ) {
                Text("Runtime Boot Error", color = Color(0xFFFF4D6D), style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                Text(loadError, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(16.dp))
                Button(onClick = onExit) { Text("Return to Library") }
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
                                    bridge.reportConsoleMessage(
                                        "CRASH",
                                        "WebView load error ${error?.errorCode}: ${error?.description}"
                                    )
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

        // Top-Left Floating Status & Menu Trigger Pill
        if (!isEditingLayout) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(12.dp)
            ) {
                Surface(
                    color = Color(0xAA0B1120),
                    shape = CircleShape,
                    modifier = Modifier
                        .border(1.dp, Color(0x6622D3EE), CircleShape)
                        .clickable {
                            drawerOpen = !drawerOpen
                            if (drawerOpen) onRefreshRpgState()
                        }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Menu,
                            contentDescription = "WinPlay Tools",
                            tint = Color(0xFF22D3EE),
                            modifier = Modifier.size(18.dp)
                        )
                        if (perfProfile.showFpsHud) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = "${fps} FPS",
                                color = if (fps >= 45) Color(0xFF10F5A0) else Color(0xFFF59E0B),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        if (controllers.isNotEmpty()) {
                            Spacer(Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Rounded.Gamepad,
                                contentDescription = "Controller Connected",
                                tint = Color(0xFF10F5A0),
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }
        }

        // Slide-out In-Game Tools, Debugger & Live RPG Maker Inspector Drawer
        AnimatedVisibility(
            visible = drawerOpen,
            enter = slideInHorizontally(initialOffsetX = { -it }) + fadeIn(),
            exit = slideOutHorizontally(targetOffsetX = { -it }) + fadeOut(),
            modifier = Modifier.align(Alignment.CenterStart)
        ) {
            InGameToolsDrawer(
                gameTitle = game.title,
                activeModCount = activeModCount,
                touchLayout = touchLayout,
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
                onQuickSaveBackup = onQuickSaveBackup,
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
private fun InGameToolsDrawer(
    gameTitle: String,
    activeModCount: Int,
    touchLayout: WinPlayTouchLayout,
    rpgState: RpgMakerLiveState,
    consoleLogs: List<RuntimeConsoleEntry>,
    onClose: () -> Unit,
    onToggleTouchControls: (Boolean) -> Unit,
    onOpenLayoutEditor: () -> Unit,
    onOpenGamepadMapper: () -> Unit,
    onQuickSaveBackup: () -> Unit,
    onRefreshRpgState: () -> Unit,
    onPatchRpgState: (String, Int, String) -> Unit,
    onCopyLogs: () -> Unit,
    onReload: () -> Unit,
    onExit: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    Surface(
        color = Color(0xF50B0F1A),
        modifier = Modifier
            .fillMaxHeight()
            .width(340.dp)
            .border(1.dp, Color(0x4422D3EE))
    ) {
        Column(modifier = Modifier.fillMaxSize().padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = gameTitle,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        maxLines = 1
                    )
                    Text(
                        text = "WinPlay Runtime • $activeModCount active mod(s)",
                        color = Color(0xFF22D3EE),
                        fontSize = 11.sp
                    )
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                }
            }

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = Color.Transparent,
                contentColor = Color(0xFF22D3EE)
            ) {
                Tab(selected = selectedTab == 0, onClick = { selectedTab = 0 }, text = { Text("Tools", fontSize = 12.sp) })
                Tab(
                    selected = selectedTab == 1,
                    onClick = {
                        selectedTab = 1
                        onRefreshRpgState()
                    },
                    text = { Text("RPG Debug", fontSize = 12.sp) }
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("Logs (${consoleLogs.size})", fontSize = 12.sp) }
                )
            }

            Spacer(Modifier.height(10.dp))

            when (selectedTab) {
                0 -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("On-Screen Touch Gamepad", color = Color.White, fontSize = 13.sp)
                            Switch(checked = touchLayout.enabled, onCheckedChange = onToggleTouchControls)
                        }

                        FilledTonalButton(onClick = onOpenLayoutEditor, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Visual Touch Layout Editor")
                        }
                        FilledTonalButton(onClick = onOpenGamepadMapper, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.Gamepad, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Bluetooth / USB Controller Map")
                        }
                        FilledTonalButton(onClick = onQuickSaveBackup, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Create Save ZIP Snapshot")
                        }
                        OutlinedButton(onClick = onReload, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Reload Game")
                        }
                    }
                    HorizontalDivider(color = Color(0x33FFFFFF))
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = onExit, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.ExitToApp, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Exit to WinPlay Library")
                    }
                }

                1 -> {
                    RpgInspectorTab(
                        rpgState = rpgState,
                        onRefresh = onRefreshRpgState,
                        onPatch = onPatchRpgState,
                        modifier = Modifier.weight(1f)
                    )
                }

                2 -> {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.BugReport, contentDescription = null, tint = Color(0xFFF59E0B), modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Live JS Console / Tracebacks", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            IconButton(onClick = onCopyLogs) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy", tint = Color(0xFF22D3EE), modifier = Modifier.size(18.dp))
                            }
                        }
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF060810))
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (consoleLogs.isEmpty()) {
                                item {
                                    Text(
                                        "No errors or warnings recorded yet.",
                                        color = Color(0xFF64748B),
                                        fontSize = 11.sp,
                                        fontFamily = FontFamily.Monospace
                                    )
                                }
                            }
                            items(consoleLogs.asReversed()) { entry ->
                                val tint = when (entry.level) {
                                    "CRASH", "ERROR" -> Color(0xFFFF5E8E)
                                    "WARN" -> Color(0xFFF59E0B)
                                    else -> Color(0xFF94A3B8)
                                }
                                Text(
                                    text = "[${entry.level}] ${entry.message}",
                                    color = tint,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RpgInspectorTab(
    rpgState: RpgMakerLiveState,
    onRefresh: () -> Unit,
    onPatch: (String, Int, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var goldInput by remember(rpgState.gold) { mutableStateOf(rpgState.gold.toString()) }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Tune, contentDescription = null, tint = Color(0xFF22D3EE), modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (rpgState.detected) "${rpgState.engine} • Map #${rpgState.mapId}" else "RPG Maker Inspector",
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            IconButton(onClick = onRefresh) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = Color(0xFF22D3EE), modifier = Modifier.size(18.dp))
            }
        }

        if (!rpgState.detected) {
            Text(
                text = "Load a save or start a new RPG Maker MV/MZ game, then tap Refresh to inspect & edit Gold, Party HP, Switches, and Variables live.",
                color = Color(0xFF94A3B8),
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 8.dp)
            )
            return
        }

        // Gold Editor + Full Party Heal
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = goldInput,
                onValueChange = { goldInput = it.filter { ch -> ch.isDigit() } },
                label = { Text("Gold") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            FilledTonalButton(onClick = { onPatch("gold", 0, goldInput.ifBlank { "0" }) }) {
                Text("Set")
            }
        }

        Spacer(Modifier.height(6.dp))
        FilledTonalButton(
            onClick = { onPatch("heal_all", 0, "1") },
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.Favorite, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
            Text("Full Party HP/MP Recover")
        }

        Spacer(Modifier.height(8.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
            if (rpgState.partyNames.isNotEmpty()) {
                item {
                    Text("Party: ${rpgState.partyNames.joinToString(" | ")}", color = Color(0xFF10F5A0), fontSize = 11.sp)
                }
            }
            item {
                Text("Switches (Top 80)", color = Color(0xFF22D3EE), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            items(rpgState.switches.entries.toList()) { (label, value) ->
                val id = label.substringBefore(':').filter { it.isDigit() }.toIntOrNull() ?: 0
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(label, color = Color(0xFFE2E8F0), fontSize = 11.sp, modifier = Modifier.weight(1f), maxLines = 1)
                    Switch(
                        checked = value,
                        onCheckedChange = { next -> if (id > 0) onPatch("switch", id, next.toString()) }
                    )
                }
            }
            item {
                Spacer(Modifier.height(6.dp))
                Text("Variables (Top 80)", color = Color(0xFF22D3EE), fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            items(rpgState.variables.entries.toList()) { (label, value) ->
                val id = label.substringBefore(':').filter { it.isDigit() }.toIntOrNull() ?: 0
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(label, color = Color(0xFFE2E8F0), fontSize = 11.sp, modifier = Modifier.weight(1f), maxLines = 1)
                    Text(
                        text = value,
                        color = Color(0xFFF59E0B),
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                    OutlinedButton(onClick = {
                        val next = (value.toIntOrNull() ?: 0) + 1
                        if (id > 0) onPatch("variable", id, next.toString())
                    }) {
                        Text("+1", fontSize = 10.sp)
                    }
                }
            }
        }
    }
}
