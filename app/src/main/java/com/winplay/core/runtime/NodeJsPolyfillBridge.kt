package com.winplay.core.runtime

import android.util.Base64
import android.webkit.JavascriptInterface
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
    val variables: Map<String, String> = emptyMap()
)

data class RuntimeConsoleEntry(
    val level: String,
    val message: String,
    val timestampMs: Long = System.currentTimeMillis()
)

/**
 * Synchronous `@JavascriptInterface` Bridge & `nw.js` / Node.js Polyfill Generator.
 *
 * Solves one of the hardest real-world RPG Maker MV/MZ Android traps:
 * `StorageManager` calls Node's `fs.existsSync`, `fs.readFileSync`, `fs.writeFileSync`, and
 * `fs.mkdirSync` **synchronously**. Async `fetch()` cannot emulate synchronous JS returns,
 * whereas Android WebView's `@JavascriptInterface` invokes Kotlin synchronously on a dedicated
 * binder thread—giving RPG Maker MV/MZ genuine desktop-grade file saves without freezing UI.
 *
 * Security & Integrity:
 * - All reads resolve through [ModOverlayVfs] (save dir first, then mods, then base game).
 * - All writes are strictly sandboxed into [saveDir] (never mutating base game files!).
 */
class NodeJsPolyfillBridge(
    private val vfs: ModOverlayVfs,
    private val gameRootDir: File,
    private val saveDir: File,
    private val onConsoleLog: (RuntimeConsoleEntry) -> Unit = {},
    private val onFpsUpdate: (Int) -> Unit = {},
    private val onRpgStateSnapshot: (RpgMakerLiveState) -> Unit = {}
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val vfsWriteOverlayDir = File(saveDir, "_vfs_writes")

    init {
        saveDir.mkdirs()
    }

    /**
     * Maps a JS path (which may look like `/game/www/save/file1.rmmzsave`, `./save/global.rpgsave`,
     * `C:\Game\www\save\config.rpgsave`, or an absolute `saveDir` path) to a sandboxed writable File.
     */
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

    /**
     * Resolves a read path checking:
     * 1. Save directory (and save write overlay)
     * 2. ModOverlayVfs (enabled mods -> base game, case-insensitive)
     */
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
            // Also check legacy save files inside base game directory on first run
            vfs.resolve(rel)?.let { return it }
            return null
        }
        if (rel.equals("save", ignoreCase = true)) {
            return saveDir
        }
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

        // Strip Windows drive letters like C:/Game/www/save/file1.rpgsave
        if (cleaned.length >= 2 && cleaned[1] == ':') {
            cleaned = cleaned.substring(2)
        }
        cleaned = cleaned.trimStart('/')
        if (cleaned.startsWith("www/", ignoreCase = true) && vfs.baseDir.name.equals("www", ignoreCase = true)) {
            cleaned = cleaned.substring(4)
        }
        return ModOverlayVfs.normalizeRelativePath(cleaned) ?: ""
    }

    // ---- Synchronous @JavascriptInterface Bridge Methods ----

    @JavascriptInterface
    fun getSaveDir(): String = "/winplay/save"

    @JavascriptInterface
    fun getGameDir(): String = "/winplay/game"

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
        return runCatching {
            Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
        }.getOrNull()
    }

    @JavascriptInterface
    fun readFileUtf8Sync(path: String): String? {
        val file = resolveReadableFile(path) ?: return null
        if (!file.isFile) return null
        return runCatching { file.readText(Charsets.UTF_8) }.getOrNull()
    }

    @JavascriptInterface
    fun writeFileBase64Sync(path: String, base64Data: String): Boolean {
        return runCatching {
            val target = resolveWritableFile(path)
            target.parentFile?.mkdirs()
            val bytes = Base64.decode(base64Data, Base64.DEFAULT)
            target.writeBytes(bytes)
            true
        }.getOrDefault(false)
    }

    @JavascriptInterface
    fun writeFileUtf8Sync(path: String, textData: String): Boolean {
        return runCatching {
            val target = resolveWritableFile(path)
            target.parentFile?.mkdirs()
            target.writeText(textData, Charsets.UTF_8)
            true
        }.getOrDefault(false)
    }

    @JavascriptInterface
    fun mkdirSync(path: String): Boolean {
        return runCatching {
            val target = resolveWritableFile(path)
            target.mkdirs() || target.isDirectory
        }.getOrDefault(true)
    }

    @JavascriptInterface
    fun unlinkSync(path: String): Boolean {
        return runCatching {
            val target = resolveWritableFile(path)
            if (target.exists() && target.isFile) target.delete() else true
        }.getOrDefault(false)
    }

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

    companion object {
        const val JS_BRIDGE_NAME = "WinPlayNativeFs"

        /**
         * Generates `/__winplay/shim.js`, injected into `<head>` before any game script runs.
         * Implements synchronous `nw.js` + Node `fs`/`path`/`os`/`process`/`Buffer`,
         * legacy `KeyboardEvent.keyCode` injection, FPS telemetry, live console capture,
         * and RPG Maker MV/MZ runtime inspector hooks.
         */
        fun buildInjectedShimJs(perfProfile: WinPlayPerformanceProfile): String {
            val enableNw = perfProfile.enableNwJsPolyfill
            val forceCanvas2d = perfProfile.rendererBackend == "CANVAS_2D"
            return """
                (function() {
                  if (window.__WINPLAY_SHIM_LOADED__) return;
                  window.__WINPLAY_SHIM_LOADED__ = true;
                  const nativeFs = window.$JS_BRIDGE_NAME;

                  // 1. Live Console & Error Telemetry Capture
                  function sendLog(level, args) {
                    try {
                      const msg = Array.from(args).map(a => {
                        if (a instanceof Error) return a.stack || a.message;
                        if (typeof a === 'object') { try { return JSON.stringify(a); } catch (_) { return String(a); } }
                        return String(a);
                      }).join(' ');
                      if (nativeFs && nativeFs.reportConsoleMessage) nativeFs.reportConsoleMessage(level, msg);
                    } catch (_) {}
                  }
                  const origErr = console.error.bind(console);
                  const origWarn = console.warn.bind(console);
                  console.error = function() { sendLog('ERROR', arguments); origErr.apply(console, arguments); };
                  console.warn = function() { sendLog('WARN', arguments); origWarn.apply(console, arguments); };
                  window.addEventListener('error', function(ev) {
                    sendLog('CRASH', [ev.message + ' (' + (ev.filename || '') + ':' + (ev.lineno || 0) + ')', ev.error]);
                  });
                  window.addEventListener('unhandledrejection', function(ev) {
                    sendLog('CRASH', ['UnhandledPromiseRejection:', ev.reason]);
                  });

                  // 2. Real-time FPS Counter via requestAnimationFrame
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
                      requestAnimationFrame(tick);
                    }
                    requestAnimationFrame(tick);
                  })();

                  // 3. Optional Canvas 2D Fallback for broken WebGL GPU drivers
                  if ($forceCanvas2d) {
                    const origGetContext = HTMLCanvasElement.prototype.getContext;
                    HTMLCanvasElement.prototype.getContext = function(type, attrs) {
                      if (type === 'webgl' || type === 'webgl2' || type === 'experimental-webgl') {
                        return null;
                      }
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
                      const ev = new KeyboardEvent(type, {
                        key: domKey,
                        code: domKey,
                        bubbles: true,
                        cancelable: true
                      });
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
                    } catch (e) {
                      sendLog('WARN', ['Key inject failed:', e]);
                    }
                  };

                  // 5. RPG Maker MV/MZ Live Variable, Switch, Gold & Party Inspector
                  window.__winplayGetRpgState = function() {
                    try {
                      const detected = !!(window.${'$'}gameParty && window.${'$'}gameSwitches && window.${'$'}gameVariables);
                      if (!detected) {
                        const empty = JSON.stringify({ detected: false });
                        if (nativeFs && nativeFs.reportRpgStateJson) nativeFs.reportRpgStateJson(empty);
                        return empty;
                      }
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
                      const members = (window.${'$'}gameParty.members ? window.${'$'}gameParty.members() : []).map(m =>
                        (m.name ? m.name() : 'Actor') + ' HP:' + (m.hp || 0) + '/' + (m.mhp || 0)
                      );
                      const payload = JSON.stringify({
                        detected: true,
                        engine: window.Utils && window.Utils.RPGMAKER_NAME ? window.Utils.RPGMAKER_NAME : 'RPGMaker',
                        mapId: window.${'$'}gameMap ? (window.${'$'}gameMap.mapId ? window.${'$'}gameMap.mapId() : 0) : 0,
                        gold: window.${'$'}gameParty._gold || 0,
                        partyNames: members,
                        switches: switches,
                        variables: variables
                      });
                      if (nativeFs && nativeFs.reportRpgStateJson) nativeFs.reportRpgStateJson(payload);
                      return payload;
                    } catch (e) {
                      sendLog('WARN', ['RPG inspector read failed:', e]);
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
                      } else if (kind === 'heal_all' && window.${'$'}gameParty && window.${'$'}gameParty.members) {
                        window.${'$'}gameParty.members().forEach(a => { if (a.recoverAll) a.recoverAll(); });
                      }
                      window.__winplayGetRpgState();
                      return true;
                    } catch (e) {
                      sendLog('ERROR', ['RPG patch failed:', e]);
                      return false;
                    }
                  };

                  // 6. Synchronous nw.js + Node.js Polyfill (fs, path, os, process, Buffer)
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
                    join: function() {
                      return Array.from(arguments).filter(Boolean).join('/').replace(/\/+/g, '/');
                    },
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
                    existsSync: function(p) { return !!nativeFs.existsSync(String(p)); },
                    mkdirSync: function(p) { nativeFs.mkdirSync(String(p)); },
                    unlinkSync: function(p) { nativeFs.unlinkSync(String(p)); },
                    readdirSync: function(p) {
                      try { return JSON.parse(nativeFs.readdirSyncJson(String(p)) || '[]'); }
                      catch (_) { return []; }
                    },
                    statSync: function(p) {
                      const info = JSON.parse(nativeFs.statSyncJson(String(p)) || '{}');
                      return {
                        size: info.size || 0,
                        mtimeMs: info.mtimeMs || 0,
                        mtime: new Date(info.mtimeMs || 0),
                        isDirectory: () => !!info.isDir,
                        isFile: () => !!info.exists && !info.isDir
                      };
                    },
                    readFileSync: function(p, opts) {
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
                    writeFileSync: function(p, data, opts) {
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
                    renameSync: function(oldP, newP) {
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

                  const osMod = {
                    platform: () => 'win32',
                    homedir: () => '/winplay/save',
                    tmpdir: () => '/winplay/save',
                    EOL: '\n'
                  };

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
                        sendLog('WARN', ['Unsupported require() module requested:', modName]);
                        return {};
                    }
                  };
                })();
            """.trimIndent()
        }
    }
}
