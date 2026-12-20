package com.winplay.core.runtime

import android.util.Base64
import android.webkit.JavascriptInterface
import com.winplay.sdk.WinPlayCheatProfile
import com.winplay.sdk.WinPlayJson
import com.winplay.sdk.WinPlayPerformanceProfile
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

@Serializable
data class RpgMakerLiveState(
    val detected: Boolean = false,
    val engine: String = "",
    val mapId: Int = 0,
    val gold: Int = 0,
    val partyNames: List<String> = emptyList(),
    val switches: Map<String, Boolean> = emptyMap(),
    val variables: Map<String, String> = emptyMap(),
    val renpyNumericVars: Map<String, String> = emptyMap(),
    val renpyAffectionVars: Map<String, String> = emptyMap(),
    val renpyLabels: List<String> = emptyList(),
    val rpgItems: Map<String, String> = emptyMap(),
    val rpgMaps: Map<String, String> = emptyMap()
)

@Serializable
data class MemoryScanHit(
    val engine: String,
    val kind: String, // "renpy_var", "variable", "twine_var", "gold"
    val key: String,
    val label: String,
    val value: String
)

data class RuntimeConsoleEntry(
    val level: String,
    val message: String,
    val timestampMs: Long = System.currentTimeMillis()
)

/**
 * Synchronous `@JavascriptInterface` Bridge, Self-Healing Runtime Shim,
 * Universal 15-Cheat Trainer, Cheat-Engine Live Memory Scanner, Freeze Lock,
 * Ren'Py Label/Affection/IDBFS Save Bridge, RPG Maker Item/Map Spawner, & nw.js Polyfill (v3.0).
 */
class NodeJsPolyfillBridge(
    private val vfs: ModOverlayVfs,
    private val gameRootDir: File,
    private val saveDir: File,
    private val onConsoleLog: (RuntimeConsoleEntry) -> Unit = {},
    private val onFpsUpdate: (Int) -> Unit = {},
    private val onRpgStateSnapshot: (RpgMakerLiveState) -> Unit = {},
    private val onBootProgress: (Float, String) -> Unit = { _, _ -> },
    private val onEngineReady: () -> Unit = {},
    private val onBootError: (String) -> Unit = {},
    private val onMemoryScanResults: (List<MemoryScanHit>) -> Unit = {}
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val vfsWriteOverlayDir = File(saveDir, "_vfs_writes")

    init {
        saveDir.mkdirs()
    }

    internal fun resolveWritableFile(rawJsPath: String): File {
        val rel = normalizeToRelativeOrSave(rawJsPath)
        val target = if (rel.startsWith("save/", ignoreCase = true) || rel.equals("save", ignoreCase = true)) {
            val sub = rel.removePrefix("save").removePrefix("SAVE").trimStart('/')
            if (sub.isEmpty()) saveDir else File(saveDir, sub)
        } else if (rel.startsWith("_save_root/")) {
            File(saveDir, rel.removePrefix("_save_root/"))
        } else {
            File(vfsWriteOverlayDir, rel.ifBlank { "default.dat" })
        }
        val canonicalBase = saveDir.canonicalPath
        val canonicalTarget = runCatching { target.canonicalPath }.getOrElse { File(saveDir, target.name).canonicalPath }
        return if (canonicalTarget.startsWith(canonicalBase)) target else File(saveDir, target.name)
    }

    internal fun resolveReadableFile(rawJsPath: String): File? {
        val rel = normalizeToRelativeOrSave(rawJsPath)
        if (rel.startsWith("_save_root/")) {
            val f = File(saveDir, rel.removePrefix("_save_root/"))
            if (f.exists()) return f
        }
        if (rel.startsWith("save/", ignoreCase = true)) {
            val sub = rel.removePrefix("save/").removePrefix("SAVE/")
            val saveFile = File(saveDir, sub)
            if (saveFile.exists()) return saveFile
            vfs.resolve(rel)?.let { return it }
            return null
        }
        if (rel.equals("save", ignoreCase = true)) return saveDir
        val overlayWrite = File(vfsWriteOverlayDir, rel)
        if (overlayWrite.isFile) return overlayWrite
        return vfs.resolve(rel)
    }

    private fun normalizeToRelativeOrSave(raw: String): String {
        var cleaned = raw.trim().replace('\\', '/')
        val saveCanon = runCatching { saveDir.canonicalPath.replace('\\', '/') }.getOrDefault(saveDir.path)
        val gameCanon = runCatching { gameRootDir.canonicalPath.replace('\\', '/') }.getOrDefault(gameRootDir.path)
        val baseCanon = runCatching { vfs.baseDir.canonicalPath.replace('\\', '/') }.getOrDefault(vfs.baseDir.path)

        when {
            cleaned.startsWith(saveCanon) -> {
                val sub = cleaned.removePrefix(saveCanon).trimStart('/')
                return if (sub.isEmpty()) "save" else "_save_root/$sub"
            }
            cleaned.startsWith(baseCanon) -> cleaned = cleaned.removePrefix(baseCanon)
            cleaned.startsWith(gameCanon) -> cleaned = cleaned.removePrefix(gameCanon)
            cleaned.startsWith("/winplay/save") -> {
                val sub = cleaned.removePrefix("/winplay/save").trimStart('/')
                return if (sub.isEmpty()) "save" else "save/$sub"
            }
            cleaned.startsWith("/winplay/game") -> cleaned = cleaned.removePrefix("/winplay/game")
        }

        if (cleaned.length >= 2 && cleaned[1] == ':') cleaned = cleaned.substring(2)
        cleaned = cleaned.trimStart('/')
        if (cleaned.startsWith("www/", ignoreCase = true) && vfs.baseDir.name.equals("www", ignoreCase = true)) {
            cleaned = cleaned.substring(4)
        }
        return ModOverlayVfs.normalizeRelativePath(cleaned) ?: ""
    }

    @JavascriptInterface fun getSaveDir(): String = "/winplay/save"
    @JavascriptInterface fun getGameDir(): String = "/winplay/game"

    @JavascriptInterface
    fun existsSync(path: String): Boolean {
        val rel = normalizeToRelativeOrSave(path)
        if (rel == "save" || rel.isEmpty()) return true
        val readable = resolveReadableFile(path)
        if (readable != null && readable.exists()) return true
        return vfs.isDirectory(rel)
    }

    @JavascriptInterface
    fun isDirectorySync(path: String): Boolean {
        val rel = normalizeToRelativeOrSave(path)
        if (rel == "save" || rel.isEmpty()) return true
        val readable = resolveReadableFile(path)
        if (readable != null) return readable.isDirectory
        return vfs.isDirectory(rel)
    }

    @JavascriptInterface
    fun readFileBase64Sync(path: String): String? {
        val file = resolveReadableFile(path) ?: return null
        if (!file.isFile) return null
        return runCatching { Base64.encodeToString(file.readBytes(), Base64.NO_WRAP) }.getOrNull()
    }

    @JavascriptInterface
    fun readFileUtf8Sync(path: String): String? {
        val file = resolveReadableFile(path) ?: return null
        if (!file.isFile) return null
        return runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
    }

    @JavascriptInterface
    fun writeFileBase64Sync(path: String, base64Data: String): Boolean = runCatching {
        val target = resolveWritableFile(path)
        target.parentFile?.mkdirs()
        target.writeBytes(Base64.decode(base64Data, Base64.DEFAULT))
        true
    }.getOrDefault(false)

    @JavascriptInterface
    fun writeFileUtf8Sync(path: String, textData: String): Boolean = runCatching {
        val target = resolveWritableFile(path)
        target.parentFile?.mkdirs()
        target.writeText(textData, Charsets.UTF_8)
        true
    }.getOrDefault(false)

    @JavascriptInterface
    fun mkdirSync(path: String): Boolean = runCatching {
        val target = resolveWritableFile(path)
        target.mkdirs() || target.isDirectory
    }.getOrDefault(true)

    @JavascriptInterface
    fun unlinkSync(path: String): Boolean = runCatching {
        val target = resolveWritableFile(path)
        if (target.exists() && target.isFile) target.delete() else true
    }.getOrDefault(false)

    @JavascriptInterface
    fun readdirSyncJson(path: String): String {
        val rel = normalizeToRelativeOrSave(path)
        val entries = linkedSetOf<String>()
        if (rel == "save" || rel.startsWith("_save_root/")) {
            val dir = if (rel == "save") saveDir else File(saveDir, rel.removePrefix("_save_root/"))
            dir.listFiles()?.forEach { entries.add(it.name) }
        }
        entries.addAll(vfs.listDirectoryMerged(rel))
        return json.encodeToString(entries.toList().sorted())
    }

    @JavascriptInterface
    fun statSyncJson(path: String): String {
        val file = resolveReadableFile(path)
        val isDir = file?.isDirectory ?: isDirectorySync(path)
        val size = if (file != null && file.isFile) file.length() else 0L
        val mtime = file?.lastModified() ?: 0L
        return """{"exists":${file != null || isDir},"isDir":$isDir,"size":$size,"mtimeMs":$mtime}"""
    }

    /**
     * Mirrors Ren'Py IDBFS saves or Flash `.sol` saves straight into WinPlay's real disk `saveDir`
     * so Save Vault backups & Cloud Sync capture them cleanly!
     */
    @JavascriptInterface
    fun mirrorExternalSaveBase64(relFileName: String, base64Data: String): Boolean = runCatching {
        val clean = ModOverlayVfs.normalizeRelativePath(relFileName) ?: return false
        if (clean.isEmpty()) return false
        val out = File(saveDir, clean)
        out.parentFile?.mkdirs()
        out.writeBytes(Base64.decode(base64Data, Base64.DEFAULT))
        true
    }.getOrDefault(false)

    @JavascriptInterface
    fun reportConsoleMessage(level: String, message: String) {
        onConsoleLog(RuntimeConsoleEntry(level = level, message = message.take(4096)))
    }

    @JavascriptInterface
    fun reportFps(fps: Int) {
        onFpsUpdate(fps.coerceIn(0, 240))
    }

    @JavascriptInterface
    fun reportRpgStateJson(stateJson: String) {
        runCatching {
            val state = json.decodeFromString(RpgMakerLiveState.serializer(), stateJson)
            onRpgStateSnapshot(state)
        }
    }

    @JavascriptInterface
    fun reportMemoryScanJson(hitsJson: String) {
        runCatching {
            val list = json.decodeFromString(kotlinx.serialization.builtins.ListSerializer(MemoryScanHit.serializer()), hitsJson)
            onMemoryScanResults(list)
        }
    }

    @JavascriptInterface
    fun reportBootProgress(fraction: Float, stage: String) {
        onBootProgress(fraction.coerceIn(0f, 1f), stage.take(120))
    }

    @JavascriptInterface
    fun reportEngineReady() {
        onEngineReady()
    }

    @JavascriptInterface
    fun reportBootError(message: String) {
        onBootError(message.take(2048))
    }

    companion object {
        const val JS_BRIDGE_NAME = "WinPlayNativeFs"

        fun buildInjectedShimJs(
            perfProfile: WinPlayPerformanceProfile,
            initialCheats: WinPlayCheatProfile = WinPlayCheatProfile(),
            injectNodeNwPolyfill: Boolean = true
        ): String {
            val enableNw = perfProfile.enableNwJsPolyfill && injectNodeNwPolyfill
            val forceCanvas2d = perfProfile.rendererBackend == "CANVAS_2D"
            val effectiveFpsCap = if (perfProfile.batterySaverMode) 30 else perfProfile.targetFpsCap.coerceIn(0, 120)
            val resScale = perfProfile.resolutionScale.coerceIn(0.5f, 1.0f)
            val videoFallback = perfProfile.videoFallbackShim
            val initialCheatJson = WinPlayJson.encodeToString(WinPlayCheatProfile.serializer(), initialCheats)
            return """
                (function() {
                  if (window.__WINPLAY_SHIM_LOADED__) return;
                  window.__WINPLAY_SHIM_LOADED__ = true;
                  const nativeFs = window.$JS_BRIDGE_NAME;

                  // 1. Live Console, Emscripten stdout/stderr & Python Traceback Telemetry Capture
                  const recentEngineOut = [];
                  function pushEngineLine(line) {
                    if (!line) return;
                    const s = String(line).trim();
                    if (!s) return;
                    recentEngineOut.push(s);
                    if (recentEngineOut.length > 40) recentEngineOut.shift();
                  }
                  function sendLog(level, args) {
                    try {
                      const msg = Array.from(args).map(a => {
                        if (a instanceof Error) return a.stack || a.message;
                        if (typeof a === 'object') { try { return JSON.stringify(a); } catch (_) { return String(a); } }
                        return String(a);
                      }).join(' ');
                      pushEngineLine(msg);
                      if (nativeFs && nativeFs.reportConsoleMessage) nativeFs.reportConsoleMessage(level, msg);
                    } catch (_) {}
                  }
                  const origLog = console.log.bind(console);
                  const origErr = console.error.bind(console);
                  const origWarn = console.warn.bind(console);
                  console.log = function() {
                    try {
                      const txt = Array.from(arguments).map(String).join(' ');
                      pushEngineLine(txt);
                      if (/(traceback|error:|exception|errno|importerror|modulenotfound|attributeerror|syntaxerror)/i.test(txt)) {
                        if (nativeFs && nativeFs.reportConsoleMessage) nativeFs.reportConsoleMessage('ERROR', txt);
                      }
                    } catch (_) {}
                    origLog.apply(console, arguments);
                  };
                  console.error = function() { sendLog('ERROR', arguments); origErr.apply(console, arguments); };
                  console.warn = function() { sendLog('WARN', arguments); origWarn.apply(console, arguments); };
                  function readEmscriptenTraceback() {
                    const out = [];
                    try {
                      if (window.FS && window.FS.readFile) {
                        for (const p of ['/traceback.txt', '/log.txt', '/game/traceback.txt']) {
                          try {
                            const txt = window.FS.readFile(p, { encoding: 'utf8' });
                            if (txt && txt.trim()) out.push('--- ' + p + ' ---\n' + txt.trim().slice(-1400));
                          } catch (_) {}
                        }
                      }
                    } catch (_) {}
                    if (out.length === 0 && recentEngineOut.length > 0) {
                      out.push(recentEngineOut.slice(-14).join('\n'));
                    }
                    return out.join('\n').trim();
                  }
                  window.addEventListener('error', function(ev) {
                    sendLog('CRASH', [ev.message + ' (' + (ev.filename || '') + ':' + (ev.lineno || 0) + ')', ev.error]);
                  });
                  window.addEventListener('unhandledrejection', function(ev) {
                    sendLog('CRASH', ['UnhandledPromiseRejection:', ev.reason]);
                  });

                  // 1b. Resolution Scaling (GPU Battery & OOM Optimizer)
                  const targetResScale = $resScale;
                  if (targetResScale < 0.99) {
                    try {
                      const baseDpr = window.devicePixelRatio || 1;
                      const scaledDpr = Math.max(0.5, baseDpr * targetResScale);
                      Object.defineProperty(window, 'devicePixelRatio', { get: () => scaledDpr, configurable: true });
                    } catch (_) {}
                  }

                  // 1c. WebAudio Auto-Unlock + Background Pause/Resume Self-Healer
                  const trackedAudioCtxs = [];
                  const OrigAudioCtx = window.AudioContext || window.webkitAudioContext;
                  if (OrigAudioCtx) {
                    const WrappedAudioCtx = function() {
                      const ctx = new OrigAudioCtx(...arguments);
                      trackedAudioCtxs.push(ctx);
                      return ctx;
                    };
                    WrappedAudioCtx.prototype = OrigAudioCtx.prototype;
                    window.AudioContext = WrappedAudioCtx;
                    if (window.webkitAudioContext) window.webkitAudioContext = WrappedAudioCtx;
                  }
                  function unlockAllAudio() {
                    trackedAudioCtxs.forEach(c => { if (c && c.state === 'suspended') { try { c.resume(); } catch (_) {} } });
                  }
                  window.addEventListener('pointerdown', unlockAllAudio, { passive: true });
                  window.addEventListener('touchstart', unlockAllAudio, { passive: true });
                  window.__winplaySetAudioPaused = function(paused) {
                    trackedAudioCtxs.forEach(c => {
                      if (!c) return;
                      try { if (paused && c.state === 'running') c.suspend(); else if (!paused && c.state === 'suspended') c.resume(); } catch (_) {}
                    });
                  };

                  // 1d. Video Codec Fallback Self-Healer (prevents black-screen hang on unsupported PC .ogv/.avi/.wmv)
                  if ($videoFallback) {
                    document.addEventListener('error', function(ev) {
                      const el = ev.target;
                      if (el && el.tagName === 'VIDEO') {
                        try {
                          if (nativeFs && nativeFs.reportConsoleMessage) {
                            nativeFs.reportConsoleMessage('WARN', 'Skipped unsupported video format: ' + (el.currentSrc || el.src || 'video'));
                          }
                          el.dispatchEvent(new Event('ended'));
                        } catch (_) {}
                      }
                    }, true);
                  }

                  // 1e. Self-Healing Local Loopback Fetch Auto-Retrier (prevents transient Failed to fetch on game.zip!)
                  if (typeof window.fetch === 'function' && !window.fetch.__wpRetryWrapped) {
                    const origFetch = window.fetch.bind(window);
                    window.fetch = async function(input, init) {
                      const urlStr = typeof input === 'string' ? input : (input && input.url ? input.url : '');
                      const isLocal = urlStr.startsWith('/') || urlStr.startsWith('game.zip') || urlStr.startsWith('http://127.0.0.1') || !urlStr.includes('://');
                      const maxAttempts = isLocal ? 3 : 1;
                      let lastErr = null;
                      for (let attempt = 1; attempt <= maxAttempts; attempt++) {
                        try {
                          return await origFetch(input, init);
                        } catch (err) {
                          lastErr = err;
                          if (attempt < maxAttempts) {
                            if (nativeFs && nativeFs.reportConsoleMessage) {
                              nativeFs.reportConsoleMessage('WARN', 'Retrying local fetch (' + attempt + '): ' + urlStr);
                            }
                            await new Promise(r => setTimeout(r, 300 * attempt));
                          }
                        }
                      }
                      throw lastErr;
                    };
                    window.fetch.__wpRetryWrapped = true;
                  }

                  // 2. Real-time FPS Counter & Optional 60/30 FPS Frame Pacer (Fixes 120Hz double-speed!)
                  window.__winplayFpsCap = $effectiveFpsCap;
                  const origRaf = window.requestAnimationFrame.bind(window);
                  let lastPacedFrame = 0;
                  if (window.__winplayFpsCap > 0 && window.__winplayFpsCap < 110) {
                    window.requestAnimationFrame = function(cb) {
                      return origRaf(function step(ts) {
                        const cap = window.__winplayFpsCap;
                        if (cap > 0) {
                          const minDelta = 1000 / cap - 1.5;
                          if (ts - lastPacedFrame < minDelta) {
                            origRaf(step);
                            return;
                          }
                        }
                        lastPacedFrame = ts;
                        cb(ts);
                      });
                    };
                  }
                  (function startFpsLoop() {
                    let frames = 0;
                    let last = performance.now();
                    function tick(now) {
                      frames++;
                      if (now - last >= 1000) {
                        const fps = Math.round((frames * 1000) / (now - last));
                        if (nativeFs && nativeFs.reportFps) nativeFs.reportFps(fps);
                        frames = 0;
                        last = now;
                      }
                      origRaf(tick);
                    }
                    origRaf(tick);
                  })();

                  // 2b. Unified Boot Progress, Ren'Py DOM Cleanup & Emscripten FS.mkdirTree Self-Healer
                  (function startUnifiedBootBridge() {
                    let bootFinished = false;
                    let bootErrored = false;
                    let lastProgressSent = -1;

                    function stripRenPyClutter() {
                      const ctx = document.getElementById('ContextContainer');
                      if (ctx && ctx.parentNode) ctx.parentNode.removeChild(ctx);
                      const pre = document.getElementById('presplash');
                      if (pre) pre.style.display = 'none';
                    }

                    function patchEmscriptenFsMkdir() {
                      if (window.FS && window.FS.writeFile && !window.FS.__wpSafeWrite) {
                        const origWrite = window.FS.writeFile;
                        window.FS.writeFile = function(path, data, opts) {
                          try {
                            const slash = String(path).lastIndexOf('/');
                            if (slash > 0 && window.FS.mkdirTree) {
                              window.FS.mkdirTree(String(path).slice(0, slash));
                            }
                          } catch (_) {}
                          return origWrite.call(this, path, data, opts);
                        };
                        window.FS.__wpSafeWrite = true;
                      }
                    }

                    function notifyProgress(frac, label) {
                      if (bootFinished || !nativeFs || !nativeFs.reportBootProgress) return;
                      const clamped = Math.max(0, Math.min(1, Number(frac) || 0));
                      if (clamped >= lastProgressSent - 0.01) {
                        lastProgressSent = Math.max(lastProgressSent, clamped);
                        try { nativeFs.reportBootProgress(clamped, String(label || 'Loading engine...')); } catch (_) {}
                      }
                    }

                    function notifyReady() {
                      if (bootFinished) return;
                      bootFinished = true;
                      stripRenPyClutter();
                      if (bootPollTimer) { clearInterval(bootPollTimer); bootPollTimer = null; }
                      try {
                        if (nativeFs && nativeFs.reportEngineReady) nativeFs.reportEngineReady();
                      } catch (_) {}
                    }

                    function notifyError(msg) {
                      if (bootFinished || bootErrored) return;
                      bootErrored = true;
                      if (bootPollTimer) { clearInterval(bootPollTimer); bootPollTimer = null; }
                      try {
                        if (nativeFs && nativeFs.reportBootError) nativeFs.reportBootError(String(msg || 'Engine failed to initialize.'));
                      } catch (_) {}
                    }

                    function tryHookRenPy() {
                      stripRenPyClutter();
                      patchEmscriptenFsMkdir();
                      if (typeof window.presplashEnd === 'function' && !window.presplashEnd.__wpWrapped) {
                        const origEnd = window.presplashEnd;
                        window.presplashEnd = function() {
                          try { origEnd.apply(this, arguments); } catch (_) {}
                          notifyReady();
                        };
                        window.presplashEnd.__wpWrapped = true;
                      }
                      if (typeof window.progress === 'function' && !window.progress.__wpWrapped) {
                        const origProg = window.progress;
                        window.progress = function(done, total) {
                          try { origProg.apply(this, arguments); } catch (_) {}
                          if (total > 0) {
                            const ratio = Math.max(0, Math.min(1, done / total));
                            const txtEl = document.getElementById('statusTextDiv');
                            const raw = txtEl ? (txtEl.textContent || '').trim().toLowerCase() : '';
                            if (raw.includes('game')) {
                              if (ratio >= 0.995) {
                                notifyProgress(0.94, "Starting Ren'Py Python runtime...");
                              } else {
                                notifyProgress(0.45 + ratio * 0.45, "Loading game core (" + Math.round(ratio * 100) + "%)...");
                              }
                            } else {
                              notifyProgress(ratio * 0.45, "Loading Ren'Py engine (" + Math.round(ratio * 100) + "%)...");
                            }
                          }
                        };
                        window.progress.__wpWrapped = true;
                      }
                    }

                    let nonRenPyTicks = 0;
                    let bootPollTimer = setInterval(function() {
                      if (bootFinished) { clearInterval(bootPollTimer); bootPollTimer = null; return; }
                      tryHookRenPy();

                      const isRenPyPage = !!document.getElementById('statusProgress') || typeof window.presplashEnd === 'function';
                      if (isRenPyPage) {
                        const txtEl = document.getElementById('statusTextDiv');
                        const raw = txtEl ? (txtEl.textContent || '').trim() : '';
                        if (raw && /(could not|aborted unexpectedly|exited unexpectedly|traceback|does not support)/i.test(raw)) {
                          const tb = readEmscriptenTraceback();
                          const fullErr = tb ? (raw + '\n' + tb) : raw;
                          sendLog('CRASH', [fullErr]);
                          notifyError(fullErr);
                        }
                        return;
                      }

                      if (window.SceneManager && window.SceneManager._scene) {
                        notifyProgress(1.0, 'Engine ready');
                        notifyReady();
                        return;
                      }

                      if (document.readyState === 'complete') {
                        nonRenPyTicks++;
                        if (nonRenPyTicks >= 3) {
                          notifyProgress(1.0, 'Engine ready');
                          notifyReady();
                        }
                      }
                    }, 150);

                    document.addEventListener('DOMContentLoaded', tryHookRenPy);
                  })();


                  // 2d. HTML5 / Twine / WebGL localStorage <-> Persistent Disk Save Mirror
                  (function restoreMirroredWebSaves() {
                    try {
                      if (!nativeFs || !nativeFs.readFileUtf8Sync || !window.localStorage) return;
                      if (window.localStorage.length === 0) {
                        const raw = nativeFs.readFileUtf8Sync('/winplay/save/web_localstorage.json');
                        if (raw) {
                          const parsed = JSON.parse(raw);
                          if (parsed && typeof parsed === 'object') {
                            for (const k of Object.keys(parsed)) {
                              if (typeof parsed[k] === 'string') window.localStorage.setItem(k, parsed[k]);
                            }
                          }
                        }
                      }
                    } catch (_) {}
                  })();
                  window.__winplayMirrorWebSaves = function() {
                    try {
                      if (!nativeFs || !nativeFs.writeFileUtf8Sync || !window.localStorage) return 0;
                      const dump = {};
                      let n = 0;
                      for (let i = 0; i < window.localStorage.length; i++) {
                        const k = window.localStorage.key(i);
                        if (k) { dump[k] = window.localStorage.getItem(k); n++; }
                      }
                      if (n > 0) {
                        nativeFs.writeFileUtf8Sync('/winplay/save/web_localstorage.json', JSON.stringify(dump));
                      }
                      return n;
                    } catch (_) { return 0; }
                  };

                  // 2c. Ren'Py IDBFS -> Real Disk Save Mirror (for WinPlay Save Vault & Cloud Sync!)
                  window.__winplayMirrorRenPySaves = function() {
                    try {
                      if (!window.FS || !nativeFs || !nativeFs.mirrorExternalSaveBase64) return 0;
                      let count = 0;
                      function walk(dir, prefix) {
                        let entries = [];
                        try { entries = window.FS.readdir(dir); } catch (_) { return; }
                        for (const nm of entries) {
                          if (nm === '.' || nm === '..') continue;
                          const full = dir + '/' + nm;
                          try {
                            const st = window.FS.stat(full);
                            if (window.FS.isDir(st.mode)) {
                              walk(full, prefix ? (prefix + '/' + nm) : nm);
                            } else if (nm.endsWith('.save') || nm === 'persistent' || nm.endsWith('.json')) {
                              const data = window.FS.readFile(full);
                              let bin = '';
                              for (let i = 0; i < data.length; i += 0x8000) {
                                bin += String.fromCharCode.apply(null, data.subarray(i, i + 0x8000));
                              }
                              nativeFs.mirrorExternalSaveBase64('renpy_idbfs/' + (prefix ? prefix + '/' : '') + nm, btoa(bin));
                              count++;
                            }
                          } catch (_) {}
                        }
                      }
                      walk('/home/web_user/.renpy', '');
                      return count;
                    } catch (_) { return 0; }
                  };

                  // 3. Optional Canvas 2D Fallback
                  if ($forceCanvas2d) {
                    const origGetContext = HTMLCanvasElement.prototype.getContext;
                    HTMLCanvasElement.prototype.getContext = function(type, attrs) {
                      if (type === 'webgl' || type === 'webgl2' || type === 'experimental-webgl') return null;
                      return origGetContext.call(this, type, attrs);
                    };
                  }

                  // 4. Legacy KeyboardEvent.keyCode + RPG Maker Input Bridge
                  const keyCodeToRpgButton = {
                    37: 'left', 38: 'up', 39: 'right', 40: 'down',
                    90: 'ok', 13: 'ok', 32: 'ok',
                    88: 'escape', 27: 'escape', 45: 'escape',
                    16: 'shift', 17: 'control', 33: 'pageup', 34: 'pagedown', 9: 'tab'
                  };
                  window.__winplayInjectKey = function(domKey, legacyKeyCode, isDown) {
                    try {
                      const type = isDown ? 'keydown' : 'keyup';
                      const ev = new KeyboardEvent(type, { key: domKey, code: domKey, bubbles: true, cancelable: true });
                      Object.defineProperty(ev, 'keyCode', { get: () => legacyKeyCode });
                      Object.defineProperty(ev, 'which', { get: () => legacyKeyCode });
                      window.dispatchEvent(ev);
                      document.dispatchEvent(ev);
                      if (window.Input && window.Input._currentState) {
                        const mapped = keyCodeToRpgButton[legacyKeyCode];
                        if (mapped) {
                          window.Input._currentState[mapped] = !!isDown;
                          if (isDown) {
                            window.Input._latestButton = mapped;
                            window.Input._pressedTime = 0;
                          }
                        }
                      }
                    } catch (e) {}
                  };

                  // 5. UNIVERSAL 15-CHEAT LIVE TRAINER + MEMORY SCANNER + FREEZE LOCKS
                  window.__winplayCheats = $initialCheatJson;
                  let hooksInstalled = false;
                  let renpyBusy = false;
                  let lastScanMap = null;

                  function installEngineHooks() {
                    if (hooksInstalled) return;
                    // RPG Maker MV / MZ Hooks
                    if (window.Game_Battler && window.Game_Battler.prototype && window.Game_Battler.prototype.gainHp) {
                      const origGainHp = window.Game_Battler.prototype.gainHp;
                      window.Game_Battler.prototype.gainHp = function(value) {
                        const c = window.__winplayCheats || {};
                        if (c.masterEnabled && c.unlimitedLife && this.isActor && this.isActor() && value < 0) {
                          return origGainHp.call(this, 0);
                        }
                        if (c.masterEnabled && c.oneHitKill && this.isEnemy && this.isEnemy() && value < 0) {
                          return origGainHp.call(this, -9999999);
                        }
                        return origGainHp.call(this, value);
                      };
                      hooksInstalled = true;
                    }
                    if (window.Game_Actor && window.Game_Actor.prototype && window.Game_Actor.prototype.gainExp && !window.Game_Actor.prototype.__wpXpHook) {
                      const origGainExp = window.Game_Actor.prototype.gainExp;
                      window.Game_Actor.prototype.__wpXpHook = true;
                      window.Game_Actor.prototype.gainExp = function(exp) {
                        const c = window.__winplayCheats || {};
                        const mult = (c.masterEnabled && c.xpMultiplier && c.xpMultiplier > 1.05) ? Number(c.xpMultiplier) : 1;
                        return origGainExp.call(this, Math.round(exp * mult));
                      };
                    }
                    if (window.Game_Party && window.Game_Party.prototype && window.Game_Party.prototype.loseGold && !window.Game_Party.prototype.__wpFreeShop) {
                      const origLoseGold = window.Game_Party.prototype.loseGold;
                      window.Game_Party.prototype.__wpFreeShop = true;
                      window.Game_Party.prototype.loseGold = function(amount) {
                        const c = window.__winplayCheats || {};
                        if (c.masterEnabled && (c.freeShopping || c.unlimitedGold)) return;
                        return origLoseGold.call(this, amount);
                      };
                    }
                    if (window.Game_Action && window.Game_Action.prototype && window.Game_Action.prototype.itemCri && !window.Game_Action.prototype.__wpCritHook) {
                      const origCri = window.Game_Action.prototype.itemCri;
                      window.Game_Action.prototype.__wpCritHook = true;
                      window.Game_Action.prototype.itemCri = function(target) {
                        const c = window.__winplayCheats || {};
                        if (c.masterEnabled && c.alwaysCritMaxStats && this.subject && this.subject().isActor && this.subject().isActor()) return 1.0;
                        return origCri.call(this, target);
                      };
                    }
                    if (window.BattleManager && window.BattleManager.processEscape && !window.BattleManager.__wpEscapeHook) {
                      const origEsc = window.BattleManager.processEscape.bind(window.BattleManager);
                      window.BattleManager.__wpEscapeHook = true;
                      window.BattleManager.processEscape = function() {
                        const c = window.__winplayCheats || {};
                        if (c.masterEnabled && c.instantEscapeBattle) {
                          window.BattleManager._escapeRatio = 1.0;
                        }
                        return origEsc();
                      };
                    }
                    if (window.Game_Player && window.Game_Player.prototype && window.Game_Player.prototype.executeEncounter) {
                      const origEnc = window.Game_Player.prototype.executeEncounter;
                      window.Game_Player.prototype.executeEncounter = function() {
                        const c = window.__winplayCheats || {};
                        if (c.masterEnabled && c.noEncounters) return false;
                        return origEnc.call(this);
                      };
                    }
                    if (window.SceneManager && window.SceneManager.updateScene && !window.SceneManager.__wpSpeedHook) {
                      const origUpdate = window.SceneManager.updateScene.bind(window.SceneManager);
                      window.SceneManager.__wpSpeedHook = true;
                      window.SceneManager.updateScene = function() {
                        origUpdate();
                        const c = window.__winplayCheats || {};
                        if (c.masterEnabled && c.speedMultiplier && c.speedMultiplier > 1.1) {
                          const extra = Math.min(3, Math.floor(c.speedMultiplier) - 1);
                          for (let i = 0; i < extra; i++) origUpdate();
                        }
                      };
                    }
                  }

                  function applyCheatsToRenPy(c) {
                    if (!window.renpy_exec || renpyBusy) return;
                    const lines = [];
                    if (c.renpyDevConsole) {
                      lines.push("config.developer = True");
                      lines.push("config.console = True");
                    }
                    if (c.renpyForceSkip) {
                      lines.push("config.allow_skipping = True");
                      lines.push("_preferences.skip_unseen = True");
                    }
                    if (c.renpyForceRollback) {
                      lines.push("config.rollback_enabled = True");
                      lines.push("config.hard_rollback_limit = 256");
                    }
                    if (c.renpyUnlockGallery) {
                      lines.push(
                        "for _k in list(persistent.__dict__.keys()):\n" +
                        "  _lk = _k.lower()\n" +
                        "  if any(_w in _lk for _w in ('unlock','gallery','cg','scene','ending','seen')):\n" +
                        "    if isinstance(persistent.__dict__[_k], bool): persistent.__dict__[_k] = True"
                      );
                    }
                    const moneyTarget = c.unlimitedGold ? 9999999 : (c.moneyCheat ? (Number(c.moneyAmount) || 999999) : null);
                    if (moneyTarget !== null) {
                      lines.push(
                        "for _k in list(renpy.store.__dict__.keys()):\n" +
                        "  _lk = _k.lower()\n" +
                        "  if any(_w in _lk for _w in ('money','gold','cash','coin','credit','dollar','gem','yen','currency')):\n" +
                        "    _v = renpy.store.__dict__[_k]\n" +
                        "    if isinstance(_v, (int, float)) and not isinstance(_v, bool) and _v < " + moneyTarget + ":\n" +
                        "      renpy.store.__dict__[_k] = " + moneyTarget
                      );
                    }
                    if (c.unlimitedLife || c.infiniteMpTp) {
                      lines.push(
                        "for _k in list(renpy.store.__dict__.keys()):\n" +
                        "  _lk = _k.lower()\n" +
                        "  if any(_w in _lk for _w in ('hp','health','life','lives','energy','stamina','mana','mp','ap')):\n" +
                        "    _v = renpy.store.__dict__[_k]\n" +
                        "    if isinstance(_v, (int, float)) and not isinstance(_v, bool) and _v < 999:\n" +
                        "      renpy.store.__dict__[_k] = 999"
                      );
                    }
                    if (c.alwaysCritMaxStats) {
                      lines.push(
                        "for _k in list(renpy.store.__dict__.keys()):\n" +
                        "  _lk = _k.lower()\n" +
                        "  if any(_w in _lk for _w in ('str','atk','def','agi','int','charisma','charm','luck','skill','level')):\n" +
                        "    _v = renpy.store.__dict__[_k]\n" +
                        "    if isinstance(_v, (int, float)) and not isinstance(_v, bool) and _v < 99:\n" +
                        "      renpy.store.__dict__[_k] = 99"
                      );
                    }
                    // Freeze-Lock Manager for Ren'Py variables!
                    const pins = c.pinnedFreezeVars || {};
                    for (const pk of Object.keys(pins)) {
                      if (/^[a-zA-Z_][a-zA-Z0-9_]*$/.test(pk)) {
                        const num = Number(pins[pk]);
                        if (!isNaN(num)) lines.push("if '" + pk + "' in renpy.store.__dict__: renpy.store.__dict__['" + pk + "'] = " + num);
                      }
                    }
                    if (lines.length === 0) return;
                    renpyBusy = true;
                    try {
                      window.renpy_exec(lines.join("\n") + "\nresult = True").finally(() => { renpyBusy = false; });
                    } catch (_) { renpyBusy = false; }
                  }

                  function applyCheatsToWebEngines(c) {
                    const stores = [];
                    try { if (window.SugarCube && window.SugarCube.State && window.SugarCube.State.variables) stores.push(window.SugarCube.State.variables); } catch (_) {}
                    try { if (window.TYRANO && window.TYRANO.kag && window.TYRANO.kag.stat && window.TYRANO.kag.stat.f) stores.push(window.TYRANO.kag.stat.f); } catch (_) {}
                    const moneyTarget = c.unlimitedGold ? 9999999 : (c.moneyCheat ? (Number(c.moneyAmount) || 999999) : null);
                    const pins = c.pinnedFreezeVars || {};
                    for (const st of stores) {
                      for (const k of Object.keys(st)) {
                        if (pins[k] !== undefined && !isNaN(Number(pins[k]))) { st[k] = Number(pins[k]); continue; }
                        const lk = k.toLowerCase();
                        if (typeof st[k] !== 'number') continue;
                        if (moneyTarget !== null && /(money|gold|cash|coin|credit|dollar|gem)/.test(lk) && st[k] < moneyTarget) {
                          st[k] = moneyTarget;
                        }
                        if ((c.unlimitedLife || c.infiniteMpTp) && /(hp|health|life|lives|energy|stamina|mana|mp)/.test(lk) && st[k] < 999) {
                          st[k] = 999;
                        }
                      }
                    }
                  }

                  function enforceActiveCheats() {
                    try {
                      installEngineHooks();
                      const c = window.__winplayCheats || {};
                      if (!c.masterEnabled) return;

                      if (window.${'$'}gameParty) {
                        if (c.unlimitedGold && window.${'$'}gameParty._gold < 9999999) {
                          window.${'$'}gameParty._gold = 9999999;
                        } else if (c.moneyCheat && window.${'$'}gameParty._gold < (Number(c.moneyAmount) || 999999)) {
                          window.${'$'}gameParty._gold = Number(c.moneyAmount) || 999999;
                        }
                        if ((c.unlimitedLife || c.infiniteMpTp) && window.${'$'}gameParty.members) {
                          window.${'$'}gameParty.members().forEach(a => {
                            if (c.unlimitedLife && a && a.mhp && a.hp < a.mhp) a.setHp(a.mhp);
                            if ((c.unlimitedLife || c.infiniteMpTp) && a && a.mmp && a.mp < a.mmp) a.setMp(a.mmp);
                            if ((c.unlimitedLife || c.infiniteMpTp) && a && a.setTp) a.setTp(100);
                          });
                        }
                      }
                      if (window.${'$'}gamePlayer && c.walkThroughWalls) {
                        window.${'$'}gamePlayer._through = true;
                      }
                      if (window.${'$'}gameVariables && c.pinnedFreezeVars) {
                        for (const k of Object.keys(c.pinnedFreezeVars)) {
                          if (k.startsWith('var:')) {
                            const id = Number(k.slice(4));
                            const num = Number(c.pinnedFreezeVars[k]);
                            if (!isNaN(id) && !isNaN(num)) window.${'$'}gameVariables.setValue(id, num);
                          }
                        }
                      }
                      applyCheatsToWebEngines(c);
                    } catch (_) {}
                  }

                  setInterval(enforceActiveCheats, 450);
                  setInterval(function() {
                    const c = window.__winplayCheats || {};
                    if (c.masterEnabled) applyCheatsToRenPy(c);
                  }, 1800);

                  window.__winplayUpdateCheats = function(jsonStr) {
                    try {
                      window.__winplayCheats = JSON.parse(jsonStr);
                      enforceActiveCheats();
                      if (window.__winplayCheats.masterEnabled) applyCheatsToRenPy(window.__winplayCheats);
                      if (window.${'$'}gamePlayer && !window.__winplayCheats.walkThroughWalls) {
                        window.${'$'}gamePlayer._through = false;
                      }
                      window.__winplayGetRpgState();
                      return true;
                    } catch (e) {
                      sendLog('WARN', ['Cheat update failed:', e]);
                      return false;
                    }
                  };

                  window.__winplayTriggerCheatAction = function(action, val) {
                    try {
                      if (action === 'inject_money') {
                        const amt = Number(val) || 999999;
                        if (window.${'$'}gameParty) window.${'$'}gameParty._gold = amt;
                        applyCheatsToRenPy({ moneyCheat: true, moneyAmount: amt });
                        applyCheatsToWebEngines({ moneyCheat: true, moneyAmount: amt });
                      } else if (action === 'unlimited_gold_burst') {
                        if (window.${'$'}gameParty) window.${'$'}gameParty._gold = 9999999;
                        applyCheatsToRenPy({ unlimitedGold: true });
                        applyCheatsToWebEngines({ unlimitedGold: true });
                      } else if (action === 'heal_all') {
                        if (window.${'$'}gameParty && window.${'$'}gameParty.members) {
                          window.${'$'}gameParty.members().forEach(a => { if (a.recoverAll) a.recoverAll(); });
                        }
                        applyCheatsToRenPy({ unlimitedLife: true, infiniteMpTp: true });
                      } else if (action === 'max_level_all') {
                        if (window.${'$'}gameParty && window.${'$'}gameParty.members) {
                          window.${'$'}gameParty.members().forEach(a => {
                            if (a.changeLevel) a.changeLevel(a.maxLevel ? a.maxLevel() : 99, false);
                            if (a.recoverAll) a.recoverAll();
                          });
                        }
                      } else if (action === 'unlock_all_items') {
                        if (window.${'$'}gameParty && window.${'$'}dataItems) {
                          window.${'$'}dataItems.forEach(it => { if (it && it.id) window.${'$'}gameParty.gainItem(it, 99); });
                        }
                      } else if (action === 'escape_battle') {
                        if (window.BattleManager && window.BattleManager.processAbort) window.BattleManager.processAbort();
                      } else if (action === 'unlock_gallery') {
                        applyCheatsToRenPy({ renpyUnlockGallery: true });
                      }
                      window.__winplayGetRpgState();
                      return true;
                    } catch (e) {
                      sendLog('WARN', ['Cheat action failed:', e]);
                      return false;
                    }
                  };

                  // 5b. Live Cheat Engine Value Scanner (Exact / Increased / Decreased / Reset)
                  window.__winplayScanMemory = function(mode, targetStr) {
                    const target = Number(targetStr);
                    function emit(currentMap) {
                      const hits = [];
                      for (const key of Object.keys(currentMap)) {
                        const item = currentMap[key];
                        const prev = lastScanMap ? lastScanMap[key] : null;
                        let match = false;
                        if (mode === 'reset' || mode === 'all') match = true;
                        else if (mode === 'exact') match = !isNaN(target) && Number(item.value) === target;
                        else if (mode === 'increased') match = prev !== null && prev !== undefined && Number(item.value) > Number(prev.value);
                        else if (mode === 'decreased') match = prev !== null && prev !== undefined && Number(item.value) < Number(prev.value);
                        if (match) hits.push(item);
                      }
                      lastScanMap = currentMap;
                      const out = JSON.stringify(hits.slice(0, 60));
                      if (nativeFs && nativeFs.reportMemoryScanJson) nativeFs.reportMemoryScanJson(out);
                    }
                    try {
                      if (window.${'$'}gameParty && window.${'$'}gameVariables) {
                        const map = {};
                        map['gold'] = { engine: 'RPGMaker', kind: 'gold', key: '0', label: 'Party Gold', value: String(window.${'$'}gameParty._gold || 0) };
                        const vData = window.${'$'}gameVariables._data || [];
                        const vNames = (window.${'$'}dataSystem && window.${'$'}dataSystem.variables) || [];
                        for (let i = 1; i < Math.min(300, Math.max(vData.length, vNames.length)); i++) {
                          if (typeof vData[i] === 'number') {
                            map['var:' + i] = { engine: 'RPGMaker', kind: 'variable', key: String(i), label: vNames[i] ? (i + ': ' + vNames[i]) : ('Var #' + i), value: String(vData[i]) };
                          }
                        }
                        emit(map);
                        return;
                      }
                      if (window.renpy_exec) {
                        const py = "import json\n_o = {}\nfor _k, _v in renpy.store.__dict__.items():\n  if not _k.startswith('_') and isinstance(_v, (int, float)) and not isinstance(_v, bool):\n    _o[_k] = _v\nresult = json.dumps(_o)";
                        window.renpy_exec(py).then(res => {
                          const parsed = typeof res === 'string' ? JSON.parse(res || '{}') : {};
                          const map = {};
                          for (const k of Object.keys(parsed)) {
                            map[k] = { engine: "Ren'Py", kind: 'renpy_var', key: k, label: k, value: String(parsed[k]) };
                          }
                          emit(map);
                        }).catch(() => {});
                        return;
                      }
                      emit({});
                    } catch (_) { emit({}); }
                  };

                  // 6. RPG Maker MV/MZ + Ren'Py Store / Affection / Label / Item / Map Inspector
                  window.__winplayGetRpgState = function() {
                    try {
                      const isRpg = !!(window.${'$'}gameParty && window.${'$'}gameSwitches && window.${'$'}gameVariables);
                      if (isRpg) {
                        const switches = {};
                        const swData = window.${'$'}gameSwitches._data || [];
                        const swNames = (window.${'$'}dataSystem && window.${'$'}dataSystem.switches) || [];
                        for (let i = 1; i <= Math.min(80, Math.max(swData.length, swNames.length)); i++) {
                          const nm = swNames[i] ? (i + ': ' + swNames[i]) : ('Switch #' + i);
                          switches[nm] = !!swData[i];
                        }
                        const variables = {};
                        const varData = window.${'$'}gameVariables._data || [];
                        const varNames = (window.${'$'}dataSystem && window.${'$'}dataSystem.variables) || [];
                        for (let i = 1; i <= Math.min(80, Math.max(varData.length, varNames.length)); i++) {
                          const nm = varNames[i] ? (i + ': ' + varNames[i]) : ('Var #' + i);
                          variables[nm] = String(varData[i] !== undefined ? varData[i] : 0);
                        }
                        const rpgItems = {};
                        if (window.${'$'}dataItems) {
                          window.${'$'}dataItems.slice(1, 61).forEach(it => { if (it && it.id && it.name) rpgItems[String(it.id)] = it.name; });
                        }
                        const rpgMaps = {};
                        if (window.${'$'}dataMapInfos) {
                          window.${'$'}dataMapInfos.slice(1, 61).forEach(mp => { if (mp && mp.id && mp.name) rpgMaps[String(mp.id)] = mp.name; });
                        }
                        const members = (window.${'$'}gameParty.members ? window.${'$'}gameParty.members() : []).map(m =>
                          (m.name ? m.name() : 'Actor') + ' Lv' + (m.level || 1) + ' HP:' + (m.hp || 0) + '/' + (m.mhp || 0)
                        );
                        const payload = JSON.stringify({
                          detected: true,
                          engine: window.Utils && window.Utils.RPGMAKER_NAME ? window.Utils.RPGMAKER_NAME : 'RPGMaker',
                          mapId: window.${'$'}gameMap ? (window.${'$'}gameMap.mapId ? window.${'$'}gameMap.mapId() : 0) : 0,
                          gold: window.${'$'}gameParty._gold || 0,
                          partyNames: members,
                          switches: switches,
                          variables: variables,
                          renpyNumericVars: {},
                          renpyAffectionVars: {},
                          renpyLabels: [],
                          rpgItems: rpgItems,
                          rpgMaps: rpgMaps
                        });
                        if (nativeFs && nativeFs.reportRpgStateJson) nativeFs.reportRpgStateJson(payload);
                        return payload;
                      }
                      if (window.renpy_exec) {
                        const py = "import json\n_nums, _aff = {}, {}\nfor _k, _v in renpy.store.__dict__.items():\n  if not _k.startswith('_') and isinstance(_v, (int, float)) and not isinstance(_v, bool):\n    _lk = _k.lower()\n    if any(_w in _lk for _w in ('love','affection','aff','trust','rel','lust','heart','bond','corr','points')):\n      _aff[_k] = str(_v)\n    if len(_nums) < 60: _nums[_k] = str(_v)\n_lbls = [l for l in sorted(renpy.get_all_labels()) if not l.startswith('_')][:50]\nresult = json.dumps({'nums': _nums, 'aff': _aff, 'labels': _lbls})";
                        window.renpy_exec(py).then(res => {
                          const parsed = typeof res === 'string' ? JSON.parse(res || '{}') : {};
                          const nums = parsed.nums || {};
                          const payload = JSON.stringify({
                            detected: true,
                            engine: "Ren'Py WASM",
                            mapId: 0,
                            gold: Number(nums.money || nums.gold || nums.cash || 0) || 0,
                            partyNames: [],
                            switches: {},
                            variables: {},
                            renpyNumericVars: nums,
                            renpyAffectionVars: parsed.aff || {},
                            renpyLabels: parsed.labels || [],
                            rpgItems: {},
                            rpgMaps: {}
                          });
                          if (nativeFs && nativeFs.reportRpgStateJson) nativeFs.reportRpgStateJson(payload);
                        }).catch(() => {});
                        return '{"detected":true,"engine":"RenPy"}';
                      }
                      const empty = JSON.stringify({ detected: false });
                      if (nativeFs && nativeFs.reportRpgStateJson) nativeFs.reportRpgStateJson(empty);
                      return empty;
                    } catch (e) {
                      return '{"detected":false}';
                    }
                  };

                  window.__winplayPatchRpgState = function(kind, id, value) {
                    try {
                      if (kind === 'gold' && window.${'$'}gameParty) {
                        window.${'$'}gameParty._gold = Number(value) || 0;
                      } else if (kind === 'switch' && window.${'$'}gameSwitches) {
                        window.${'$'}gameSwitches.setValue(Number(id), value === true || value === 'true');
                      } else if (kind === 'variable' && window.${'$'}gameVariables) {
                        const num = Number(value);
                        window.${'$'}gameVariables.setValue(Number(id), isNaN(num) ? String(value) : num);
                      } else if (kind === 'give_item' && window.${'$'}gameParty && window.${'$'}dataItems) {
                        const it = window.${'$'}dataItems[Number(id)];
                        if (it) window.${'$'}gameParty.gainItem(it, Number(value) || 10);
                      } else if (kind === 'teleport' && window.${'$'}gamePlayer) {
                        window.${'$'}gamePlayer.reserveTransfer(Number(id), 1, 1, 2, 0);
                      } else if (kind === 'renpy_var' && window.renpy_set) {
                        const num = Number(value);
                        window.renpy_set(String(id), isNaN(num) ? String(value) : num, false);
                      } else if (kind === 'renpy_jump' && window.renpy_exec) {
                        const safeLabel = String(id).replace(/[^a-zA-Z0-9_]/g, '');
                        if (safeLabel) window.renpy_exec("renpy.jump('" + safeLabel + "')\nresult = True");
                      } else if (kind === 'heal_all') {
                        window.__winplayTriggerCheatAction('heal_all', 0);
                      }
                      window.__winplayGetRpgState();
                      return true;
                    } catch (e) {
                      sendLog('ERROR', ['Patch failed:', e]);
                      return false;
                    }
                  };

                  // 7. Synchronous nw.js + Node.js Polyfill (RPG Maker MV/MZ only!)
                  if (!$enableNw || !nativeFs) return;

                  function b64ToBytes(b64) {
                    const bin = atob(b64);
                    const out = new Uint8Array(bin.length);
                    for (let i = 0; i < bin.length; i++) out[i] = bin.charCodeAt(i);
                    return out;
                  }
                  function bytesToB64(bytes) {
                    let bin = '';
                    const chunk = 0x8000;
                    for (let i = 0; i < bytes.length; i += chunk) {
                      bin += String.fromCharCode.apply(null, bytes.subarray(i, i + chunk));
                    }
                    return btoa(bin);
                  }

                  if (typeof window.Buffer === 'undefined') {
                    class WinPlayBuffer extends Uint8Array {
                      toString(enc) {
                        if (enc === 'base64') return bytesToB64(this);
                        return new TextDecoder('utf-8').decode(this);
                      }
                      static from(input, enc) {
                        if (typeof input === 'string') {
                          if (enc === 'base64') return new WinPlayBuffer(b64ToBytes(input));
                          return new WinPlayBuffer(new TextEncoder().encode(input));
                        }
                        if (input instanceof ArrayBuffer) return new WinPlayBuffer(new Uint8Array(input));
                        if (ArrayBuffer.isView(input)) return new WinPlayBuffer(new Uint8Array(input.buffer, input.byteOffset, input.byteLength));
                        return new WinPlayBuffer(input || []);
                      }
                      static alloc(size) { return new WinPlayBuffer(size); }
                      static isBuffer(obj) { return obj instanceof WinPlayBuffer || obj instanceof Uint8Array; }
                    }
                    window.Buffer = WinPlayBuffer;
                  }

                  const pathMod = {
                    sep: '/',
                    delimiter: ':',
                    join: function() { return Array.from(arguments).filter(Boolean).join('/').replace(/\/+/g, '/'); },
                    resolve: function() {
                      const joined = Array.from(arguments).filter(Boolean).join('/').replace(/\/+/g, '/');
                      return joined.startsWith('/') ? joined : '/winplay/game/' + joined;
                    },
                    dirname: function(p) {
                      const s = String(p || '').replace(/\\/g, '/').replace(/\/+$/, '');
                      const idx = s.lastIndexOf('/');
                      return idx <= 0 ? '/' : s.slice(0, idx);
                    },
                    basename: function(p, ext) {
                      const s = String(p || '').replace(/\\/g, '/').replace(/\/+$/, '');
                      let b = s.slice(s.lastIndexOf('/') + 1);
                      if (ext && b.endsWith(ext)) b = b.slice(0, -ext.length);
                      return b;
                    },
                    extname: function(p) {
                      const b = pathMod.basename(p);
                      const i = b.lastIndexOf('.');
                      return i > 0 ? b.slice(i) : '';
                    }
                  };

                  const fsMod = {
                    existsSync: (p) => !!nativeFs.existsSync(String(p)),
                    mkdirSync: (p) => { nativeFs.mkdirSync(String(p)); },
                    unlinkSync: (p) => { nativeFs.unlinkSync(String(p)); },
                    readdirSync: (p) => {
                      try { return JSON.parse(nativeFs.readdirSyncJson(String(p)) || '[]'); }
                      catch (_) { return []; }
                    },
                    statSync: (p) => {
                      const info = JSON.parse(nativeFs.statSyncJson(String(p)) || '{}');
                      return {
                        size: info.size || 0,
                        mtimeMs: info.mtimeMs || 0,
                        mtime: new Date(info.mtimeMs || 0),
                        isDirectory: () => !!info.isDir,
                        isFile: () => !!info.exists && !info.isDir
                      };
                    },
                    readFileSync: (p, opts) => {
                      const enc = typeof opts === 'string' ? opts : (opts && opts.encoding);
                      if (enc && enc.toLowerCase().includes('utf')) {
                        const txt = nativeFs.readFileUtf8Sync(String(p));
                        if (txt === null || txt === undefined) throw new Error('ENOENT: ' + p);
                        return txt;
                      }
                      const b64 = nativeFs.readFileBase64Sync(String(p));
                      if (b64 === null || b64 === undefined) throw new Error('ENOENT: ' + p);
                      const buf = window.Buffer.from(b64, 'base64');
                      return enc ? buf.toString(enc) : buf;
                    },
                    writeFileSync: (p, data, opts) => {
                      const enc = typeof opts === 'string' ? opts : (opts && opts.encoding);
                      if (typeof data === 'string' && (!enc || enc.toLowerCase().includes('utf'))) {
                        nativeFs.writeFileUtf8Sync(String(p), data);
                      } else if (typeof data === 'string') {
                        nativeFs.writeFileBase64Sync(String(p), data);
                      } else {
                        const bytes = data instanceof Uint8Array ? data : new Uint8Array(data);
                        nativeFs.writeFileBase64Sync(String(p), bytesToB64(bytes));
                      }
                    },
                    renameSync: (oldP, newP) => {
                      const b64 = nativeFs.readFileBase64Sync(String(oldP));
                      if (b64 != null) {
                        nativeFs.writeFileBase64Sync(String(newP), b64);
                        nativeFs.unlinkSync(String(oldP));
                      }
                    },
                    promises: {
                      readFile: async (p, o) => fsMod.readFileSync(p, o),
                      writeFile: async (p, d, o) => fsMod.writeFileSync(p, d, o),
                      mkdir: async (p) => fsMod.mkdirSync(p),
                      unlink: async (p) => fsMod.unlinkSync(p),
                      readdir: async (p) => fsMod.readdirSync(p)
                    }
                  };

                  const osMod = { platform: () => 'win32', homedir: () => '/winplay/save', tmpdir: () => '/winplay/save', EOL: '\n' };
                  const fakeWin = {
                    show: () => {}, hide: () => {}, focus: () => {}, close: () => {},
                    enterFullscreen: () => {}, leaveFullscreen: () => {}, toggleFullscreen: () => {},
                    resizeTo: () => {}, moveTo: () => {}, setResizable: () => {},
                    on: () => {}, once: () => {}, removeListener: () => {},
                    width: window.innerWidth, height: window.innerHeight
                  };
                  const nwApi = {
                    App: { dataPath: '/winplay/save', argv: [], fullArgv: [], manifest: { name: 'WinPlayGame' } },
                    Window: { get: () => fakeWin }
                  };
                  window.nw = nwApi;
                  window.process = {
                    platform: 'win32',
                    arch: 'x64',
                    versions: { node: '18.18.0', nw: '0.82.0', chromium: '124.0.0.0' },
                    env: { HOME: '/winplay/save', USERPROFILE: '/winplay/save' },
                    cwd: () => '/winplay/game',
                    mainModule: { filename: '/winplay/game/index.html' },
                    on: () => {},
                    exit: () => {}
                  };
                  const origRequire = window.require;
                  window.require = function(modName) {
                    switch (modName) {
                      case 'fs': return fsMod;
                      case 'path': return pathMod;
                      case 'os': return osMod;
                      case 'process': return window.process;
                      case 'nw.gui': return nwApi;
                      default:
                        if (typeof origRequire === 'function') return origRequire(modName);
                        return {};
                    }
                  };
                })();
            """.trimIndent()
        }
    }
}
