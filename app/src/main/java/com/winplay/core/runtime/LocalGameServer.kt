package com.winplay.core.runtime

import com.winplay.core.audit.AssetTrafficEntry
import com.winplay.core.audit.WinPlaySelfHealer
import com.winplay.sdk.WinPlayCheatProfile
import com.winplay.sdk.WinPlayPerformanceProfile
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.server.cio.CIO
import io.ktor.server.cio.CIOApplicationEngine
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.http.content.LocalFileContent
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.head
import io.ktor.server.routing.routing
import io.ktor.utils.io.ByteWriteChannel
import io.ktor.utils.io.writeFully
import java.io.File
import java.io.RandomAccessFile
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.net.URLEncoder

/**
 * Embedded Ktor 3.0 CIO Local HTTP Game Server for WinPlay (v3.0).
 *
 * Key Architecture Guarantees:
 * 1. Exact `Content-Length` via [LocalFileContent] & `OutgoingContent.WriteChannelContent`
 *    (ZERO chunked-encoding header conflicts -> prevents WebView `TypeError: network error`).
 * 2. Zero-Copy Ren'Py `.rpa` Progressive Streaming: serves `/game/{path...}` directly from
 *    Mods -> Loose `game/` disk -> [RpaVirtualReader] byte-slice straight out of `.rpa`!
 * 3. Deterministic per-game loopback port (`46000..54999`) so IDBFS / localStorage saves persist.
 * 4. Selective WASM disk caching (`Cache-Control: public, max-age=604800` for immutable `.wasm`/`.data`).
 * 5. Live Network Waterfall telemetry callback ([onAssetTraffic]) & Self-Healing extension swap!
 */
class LocalGameServer(
    private val vfs: ModOverlayVfs,
    private val entryRelativePath: String,
    private val isFlashSwf: Boolean,
    private val isBuiltinSandbox: Boolean = false,
    private val perfProfile: WinPlayPerformanceProfile,
    private val initialCheatProfile: WinPlayCheatProfile = WinPlayCheatProfile(),
    private val injectNodeNwPolyfill: Boolean = false,
    private val runtimePackDir: File? = null,
    private val renpyGameZip: File? = null,
    private val renpyGameDir: File? = null,
    private val rpaReader: RpaVirtualReader? = null,
    private val preferredPort: Int = 0,
    private val onAssetTraffic: (AssetTrafficEntry) -> Unit = {}
) {
    private var server: EmbeddedServer<CIOApplicationEngine, CIOApplicationEngine.Configuration>? = null
    private var boundPort: Int = 0

    private val isRenPyWasmMode: Boolean
        get() = runtimePackDir != null && renpyGameZip != null && File(runtimePackDir, "index.html").isFile

    private val hasOfflineRuffle: Boolean
        get() = isFlashSwf && runtimePackDir != null && File(runtimePackDir, "ruffle.js").isFile

    val baseUrl: String
        get() = "http://127.0.0.1:$boundPort"

    val launchUrl: String
        get() = when {
            isBuiltinSandbox -> "$baseUrl/__winplay/sandbox.html"
            isRenPyWasmMode -> "$baseUrl/index.html"
            isFlashSwf -> "$baseUrl/__winplay/flash.html"
            else -> "$baseUrl/${entryRelativePath.trimStart('/')}"
        }

    fun start(): String {
        if (server != null) return launchUrl
        boundPort = if (preferredPort in 1024..65535) {
            runCatching { ServerSocket(preferredPort).use { it.localPort } }
                .getOrElse { ServerSocket(0).use { it.localPort } }
        } else {
            ServerSocket(0).use { it.localPort }
        }
        val shouldInjectNode = injectNodeNwPolyfill && !isRenPyWasmMode && !isFlashSwf
        val effectiveCoep = isRenPyWasmMode || hasOfflineRuffle || perfProfile.enableCoopCoep
        val shimJs = NodeJsPolyfillBridge.buildInjectedShimJs(
            perfProfile = perfProfile,
            initialCheats = initialCheatProfile,
            injectNodeNwPolyfill = shouldInjectNode
        )
        val normalizedEntry = entryRelativePath.trimStart('/').lowercase()

        val engine = embeddedServer(CIO, port = boundPort, host = "127.0.0.1") {
            routing {
                get("/__winplay/shim.js") {
                    applySecurityHeaders(call, enableCoep = effectiveCoep)
                    call.response.header(HttpHeaders.CacheControl, "no-store")
                    call.respondText(shimJs, ContentType.Application.JavaScript)
                }

                get("/service-worker.js") {
                    if (isRenPyWasmMode) {
                        applySecurityHeaders(call, enableCoep = true)
                        call.response.header(HttpHeaders.CacheControl, "no-store")
                        call.respondText(
                            """
                            self.addEventListener('install', () => self.skipWaiting());
                            self.addEventListener('activate', () => { self.registration.unregister(); });
                            """.trimIndent(),
                            ContentType.Application.JavaScript
                        )
                        return@get
                    }
                    val targetFile = vfs.resolve("service-worker.js")
                    if (targetFile == null || !targetFile.isFile) {
                        call.respond(HttpStatusCode.NotFound)
                    } else {
                        applySecurityHeaders(call)
                        serveStaticFile(call, targetFile, sourceTag = "DISK")
                    }
                }

                get("/__winplay/sandbox.html") {
                    applySecurityHeaders(call, enableCoep = false)
                    call.response.header(HttpHeaders.CacheControl, "no-store")
                    call.respondText(buildBuiltinSandboxHtml(), ContentType.Text.Html)
                }

                get("/__winplay/flash.html") {
                    applySecurityHeaders(call, enableCoep = hasOfflineRuffle)
                    val encodedSwf = URLEncoder.encode(entryRelativePath.trimStart('/'), "UTF-8")
                        .replace("+", "%20")
                    call.respondText(
                        buildFlashWrapperHtml(encodedSwf, useOfflineRuffle = hasOfflineRuffle),
                        ContentType.Text.Html
                    )
                }

                get("/__winplay/runtime/{path...}") {
                    val t0 = System.currentTimeMillis()
                    val dir = runtimePackDir
                    val rel = decodeSegments(call.parameters.getAll("path").orEmpty())
                    val target = dir?.let { resolveSafeFile(it, rel) }
                    if (target == null || !target.isFile) {
                        recordTraffic("/__winplay/runtime/$rel", 404, "MISS", 0L, t0)
                        call.respond(HttpStatusCode.NotFound, "Runtime asset not found: $rel")
                        return@get
                    }
                    applySecurityHeaders(call, enableCoep = hasOfflineRuffle)
                    serveStaticFile(call, target, sourceTag = "RUNTIME", immutableRuntime = isImmutableRuntimeAsset(target.name))
                    recordTraffic("/__winplay/runtime/$rel", 200, "RUNTIME", target.length(), t0)
                }

                // Stream compact Ren'Py game.zip with exact Content-Length via LocalFileContent
                head("/game.zip") {
                    val zip = renpyGameZip
                    if (zip == null || !zip.isFile) {
                        call.respond(HttpStatusCode.NotFound)
                        return@head
                    }
                    applySecurityHeaders(call, enableCoep = true)
                    call.response.header(HttpHeaders.ContentLength, zip.length().toString())
                    call.response.header(HttpHeaders.AcceptRanges, "bytes")
                    call.respond(HttpStatusCode.OK)
                }

                get("/game.zip") {
                    val t0 = System.currentTimeMillis()
                    val zip = renpyGameZip
                    if (zip == null || !zip.isFile) {
                        recordTraffic("/game.zip", 404, "MISS", 0L, t0)
                        call.respond(HttpStatusCode.NotFound, "Ren'Py game.zip not mounted")
                        return@get
                    }
                    applySecurityHeaders(call, enableCoep = true)
                    call.response.header(HttpHeaders.CacheControl, "no-store")
                    call.respond(LocalFileContent(zip, ContentType.Application.Zip))
                    recordTraffic("/game.zip", 200, "PACK", zip.length(), t0)
                }

                // Progressive On-Demand Streaming Endpoint for Ren'Py Web (`webloader.py` -> `GET /game/<relpath>`)
                // Priority: 1) Active Mod Layer -> 2) Loose Disk File -> 3) Zero-Copy .rpa Virtual Byte Slice!
                get("/game/{path...}") {
                    val t0 = System.currentTimeMillis()
                    val relPath = decodeSegments(call.parameters.getAll("path").orEmpty())
                    val clean = ModOverlayVfs.normalizeRelativePath(relPath)
                    if (clean.isNullOrBlank()) {
                        call.respond(HttpStatusCode.BadRequest)
                        return@get
                    }
                    if (isRenPyWasmMode) {
                        applySecurityHeaders(call, enableCoep = true)
                        // 1. Check Mod Overlay / Base VFS (`game/<clean>` or `<clean>`)
                        val modHit = vfs.resolveDetailed("game/$clean", allowExtensionHeal = perfProfile.selfHealEnabled)
                            ?: vfs.resolveDetailed(clean, allowExtensionHeal = perfProfile.selfHealEnabled)
                        if (modHit != null && modHit.source == "MOD") {
                            serveStaticFile(call, modHit.file, sourceTag = "MOD")
                            recordTraffic("/game/$clean", 200, "MOD", modHit.file.length(), t0)
                            return@get
                        }
                        // 2. Check loose file inside renpyGameDir
                        val loose = renpyGameDir?.let { resolveSafeFile(it, clean) }
                        if (loose != null && loose.isFile) {
                            serveStaticFile(call, loose, sourceTag = "DISK")
                            recordTraffic("/game/$clean", 200, "DISK", loose.length(), t0)
                            return@get
                        }
                        // 3. Zero-Copy Byte Slice directly out of .rpa archive!
                        val rpaEntry = rpaReader?.resolve(clean)
                        if (rpaEntry != null) {
                            serveRpaEntrySlice(call, rpaEntry)
                            recordTraffic("/game/$clean", 200, "RPA", rpaEntry.totalLength, t0)
                            return@get
                        }
                        // 4. Fallback to VFS disk / healed extension hit
                        if (modHit != null) {
                            modHit.healedNote?.let { note ->
                                WinPlaySelfHealer.recordHeal("Asset Auto-Heal", "Missing /game/$clean", note)
                            }
                            serveStaticFile(call, modHit.file, sourceTag = modHit.source)
                            recordTraffic("/game/$clean", 200, modHit.source, modHit.file.length(), t0)
                            return@get
                        }
                        recordTraffic("/game/$clean", 404, "MISS", 0L, t0)
                        call.respond(HttpStatusCode.NotFound, "Ren'Py asset not found: $clean")
                        return@get
                    }

                    // Non-Ren'Py game that happens to have a `game/` folder
                    val vfsHit = vfs.resolveDetailed("game/$clean", allowExtensionHeal = perfProfile.selfHealEnabled)
                    if (vfsHit == null) {
                        recordTraffic("/game/$clean", 404, "MISS", 0L, t0)
                        call.respond(HttpStatusCode.NotFound)
                    } else {
                        applySecurityHeaders(call)
                        serveStaticFile(call, vfsHit.file, sourceTag = vfsHit.source)
                        recordTraffic("/game/$clean", 200, vfsHit.source, vfsHit.file.length(), t0)
                    }
                }

                get("/") {
                    if (isRenPyWasmMode) {
                        serveHtmlWithShim(call, File(runtimePackDir!!, "index.html"), enableCoep = true, isRenPyEntry = true)
                        return@get
                    }
                    val targetFile = vfs.resolve(entryRelativePath) ?: vfs.resolve("index.html")
                    if (targetFile == null) {
                        call.respond(HttpStatusCode.NotFound, "Entry file not found: $entryRelativePath")
                    } else {
                        serveHtmlWithShim(call, targetFile)
                    }
                }

                get("/{path...}") {
                    val t0 = System.currentTimeMillis()
                    val relPath = decodeSegments(call.parameters.getAll("path").orEmpty())

                    if (isRenPyWasmMode) {
                        val runtimeFile = resolveSafeFile(runtimePackDir!!, relPath)
                        if (runtimeFile != null && runtimeFile.isFile) {
                            applySecurityHeaders(call, enableCoep = true)
                            if (runtimeFile.extension.equals("html", true)) {
                                serveHtmlWithShim(call, runtimeFile, enableCoep = true, isRenPyEntry = true)
                            } else {
                                serveStaticFile(
                                    call,
                                    runtimeFile,
                                    sourceTag = "RUNTIME",
                                    immutableRuntime = isImmutableRuntimeAsset(runtimeFile.name)
                                )
                            }
                            recordTraffic("/$relPath", 200, "RUNTIME", runtimeFile.length(), t0)
                            return@get
                        }
                    }

                    val resolved = vfs.resolveDetailed(relPath, allowExtensionHeal = perfProfile.selfHealEnabled)
                    if (resolved == null || !resolved.file.isFile) {
                        recordTraffic("/$relPath", 404, "MISS", 0L, t0)
                        call.respond(HttpStatusCode.NotFound, "Not found: $relPath")
                        return@get
                    }
                    resolved.healedNote?.let { note ->
                        WinPlaySelfHealer.recordHeal("Asset Auto-Heal", "Missing /$relPath", note)
                    }

                    applySecurityHeaders(call)
                    if (relPath.lowercase() == normalizedEntry || resolved.file.extension.equals("html", true)) {
                        serveHtmlWithShim(call, resolved.file)
                        recordTraffic("/$relPath", 200, resolved.source, resolved.file.length(), t0)
                        return@get
                    }

                    serveStaticFile(call, resolved.file, sourceTag = resolved.source)
                    recordTraffic("/$relPath", 200, resolved.source, resolved.file.length(), t0)
                }
            }
        }
        engine.start(wait = false)
        server = engine
        waitUntilListening(boundPort)
        return launchUrl
    }

    private fun waitUntilListening(port: Int) {
        val deadline = System.currentTimeMillis() + 1800L
        while (System.currentTimeMillis() < deadline) {
            val ready = runCatching {
                Socket().use { s ->
                    s.connect(InetSocketAddress("127.0.0.1", port), 150)
                    true
                }
            }.getOrDefault(false)
            if (ready) return
            runCatching { Thread.sleep(25L) }
        }
    }

    fun stop() {
        runCatching { server?.stop(gracePeriodMillis = 200, timeoutMillis = 1000) }
        server = null
    }

    private fun decodeSegments(segments: List<String>): String =
        segments.joinToString("/") { seg ->
            runCatching { URLDecoder.decode(seg, "UTF-8") }.getOrDefault(seg)
        }

    private fun isImmutableRuntimeAsset(fileName: String): Boolean {
        val l = fileName.lowercase()
        return perfProfile.enableWasmDiskCache && (l.endsWith(".wasm") || l.endsWith(".data") || l == "renpy.js" || l == "ruffle.js")
    }

    private fun recordTraffic(path: String, code: Int, source: String, bytes: Long, startMs: Long) {
        onAssetTraffic(
            AssetTrafficEntry(
                path = path,
                statusCode = code,
                source = source,
                bytes = bytes,
                latencyMs = (System.currentTimeMillis() - startMs).coerceAtLeast(0L)
            )
        )
    }

    /**
     * Zero-Copy Byte-Slice HTTP Stream directly out of a Ren'Py `.rpa` archive!
     */
    private suspend fun serveRpaEntrySlice(
        call: io.ktor.server.application.ApplicationCall,
        entry: RpaEntry
    ) {
        val (contentType, contentEncoding) = detectMimeAndEncoding(entry.relativePath)
        if (contentEncoding != null) {
            call.response.header(HttpHeaders.ContentEncoding, contentEncoding)
        }
        call.response.header(HttpHeaders.CacheControl, "public, max-age=3600")
        val content = object : OutgoingContent.WriteChannelContent() {
            override val contentType: ContentType = contentType
            override val status: HttpStatusCode = HttpStatusCode.OK
            override val contentLength: Long = entry.totalLength

            override suspend fun writeTo(channel: ByteWriteChannel) {
                if (entry.prefix.isNotEmpty()) {
                    channel.writeFully(entry.prefix, 0, entry.prefix.size)
                }
                if (entry.length > 0L) {
                    RandomAccessFile(entry.archiveFile, "r").use { raf ->
                        raf.seek(entry.offset)
                        val buf = ByteArray(64 * 1024)
                        var remaining = entry.length
                        while (remaining > 0L) {
                            val toRead = minOf(buf.size.toLong(), remaining).toInt()
                            val n = raf.read(buf, 0, toRead)
                            if (n <= 0) break
                            channel.writeFully(buf, 0, n)
                            remaining -= n
                        }
                    }
                }
            }
        }
        call.respond(content)
    }

    private suspend fun serveStaticFile(
        call: io.ktor.server.application.ApplicationCall,
        targetFile: File,
        sourceTag: String = "DISK",
        immutableRuntime: Boolean = false
    ) {
        val (contentType, contentEncoding) = detectMimeAndEncoding(targetFile.name)
        if (contentEncoding != null) {
            call.response.header(HttpHeaders.ContentEncoding, contentEncoding)
        }
        call.response.header(HttpHeaders.AcceptRanges, "bytes")
        call.response.header(
            HttpHeaders.CacheControl,
            if (immutableRuntime) "public, max-age=604800, immutable" else "no-store"
        )
        call.response.header("X-WinPlay-Source", sourceTag)

        val rangeHeader = call.request.headers[HttpHeaders.Range]
        if (rangeHeader != null && rangeHeader.startsWith("bytes=") && contentEncoding == null) {
            serveByteRange(call, targetFile, rangeHeader, contentType)
        } else if (targetFile.length() <= 256 * 1024L) {
            call.respondBytes(targetFile.readBytes(), contentType, HttpStatusCode.OK)
        } else {
            call.respond(LocalFileContent(targetFile, contentType))
        }
    }

    private fun resolveSafeFile(root: File, rawRel: String): File? {
        val clean = ModOverlayVfs.normalizeRelativePath(rawRel) ?: return null
        if (clean.isEmpty()) return null
        val canonRoot = runCatching { root.canonicalPath }.getOrNull() ?: return null
        val candidate = File(root, clean)
        val canonCand = runCatching { candidate.canonicalPath }.getOrNull() ?: return null
        return if (canonCand.startsWith(canonRoot) && candidate.isFile) candidate else null
    }

    private fun applySecurityHeaders(
        call: io.ktor.server.application.ApplicationCall,
        enableCoep: Boolean = perfProfile.enableCoopCoep
    ) {
        call.response.header(HttpHeaders.AccessControlAllowOrigin, "*")
        if (enableCoep) {
            call.response.header("Cross-Origin-Opener-Policy", "same-origin")
            call.response.header("Cross-Origin-Embedder-Policy", "require-corp")
            call.response.header("Cross-Origin-Resource-Policy", "cross-origin")
        }
    }

    private suspend fun serveHtmlWithShim(
        call: io.ktor.server.application.ApplicationCall,
        htmlFile: File,
        enableCoep: Boolean = perfProfile.enableCoopCoep,
        isRenPyEntry: Boolean = false
    ) {
        applySecurityHeaders(call, enableCoep = enableCoep)
        call.response.header(HttpHeaders.CacheControl, "no-store")
        var rawHtml = htmlFile.readText(Charsets.UTF_8)
        if (isRenPyEntry) {
            rawHtml = rawHtml.replace(
                Regex("""navigator\.serviceWorker\.register\([^)]*\)\s*;?"""),
                "/* WinPlay loopback: ServiceWorker disabled */"
            )
        }
        val scriptTag = """<script src="/__winplay/shim.js"></script>"""
        val renpyStyle = if (isRenPyEntry) {
            """
            <style id="winplay-amoled-override">
              html, body, #canvas { background: #000000 !important; margin: 0 !important; padding: 0 !important; overflow: hidden !important; }
              #ContextContainer, #ContextButton, #ContextMenu, #presplash, #statusDiv { display: none !important; visibility: hidden !important; opacity: 0 !important; pointer-events: none !important; width: 0 !important; height: 0 !important; }
            </style>
            """.trimIndent()
        } else ""

        val headOpenRegex = Regex("<head[^>]*>", RegexOption.IGNORE_CASE)
        val headCloseRegex = Regex("</head>", RegexOption.IGNORE_CASE)
        var patched = rawHtml
        if (!patched.contains("/__winplay/shim.js")) {
            val headOpen = headOpenRegex.find(patched)
            patched = if (headOpen != null) {
                patched.replaceRange(headOpen.range, "${headOpen.value}\n$scriptTag")
            } else {
                "$scriptTag\n$patched"
            }
        }
        if (renpyStyle.isNotEmpty() && !patched.contains("winplay-amoled-override")) {
            val headClose = headCloseRegex.find(patched)
            patched = if (headClose != null) {
                patched.replaceRange(headClose.range, "$renpyStyle\n${headClose.value}")
            } else {
                "$patched\n$renpyStyle"
            }
        }
        call.respondText(patched, ContentType.Text.Html)
    }

    private suspend fun serveByteRange(
        call: io.ktor.server.application.ApplicationCall,
        file: File,
        rangeHeader: String,
        contentType: ContentType
    ) {
        val total = file.length()
        val spec = rangeHeader.removePrefix("bytes=").substringBefore(',').trim()
        val parts = spec.split('-')
        val start = parts.getOrNull(0)?.toLongOrNull() ?: 0L
        val end = parts.getOrNull(1)?.toLongOrNull()?.coerceAtMost(total - 1) ?: (total - 1)
        if (start < 0 || start >= total || end < start) {
            call.response.header(HttpHeaders.ContentRange, "bytes */$total")
            call.respond(HttpStatusCode.RequestedRangeNotSatisfiable)
            return
        }
        val length = end - start + 1
        call.response.header(HttpHeaders.ContentRange, "bytes $start-$end/$total")

        val rangeContent = object : OutgoingContent.WriteChannelContent() {
            override val contentType: ContentType = contentType
            override val status: HttpStatusCode = HttpStatusCode.PartialContent
            override val contentLength: Long = length

            override suspend fun writeTo(channel: ByteWriteChannel) {
                RandomAccessFile(file, "r").use { raf ->
                    raf.seek(start)
                    val buf = ByteArray(64 * 1024)
                    var remaining = length
                    while (remaining > 0) {
                        val read = raf.read(buf, 0, minOf(buf.size.toLong(), remaining).toInt())
                        if (read <= 0) break
                        channel.writeFully(buf, 0, read)
                        remaining -= read
                    }
                }
            }
        }
        call.respond(rangeContent)
    }

    private fun buildBuiltinSandboxHtml(): String {
        val d = '$'
        return """
        <!DOCTYPE html>
        <html lang="en">
        <head>
          <meta charset="utf-8" />
          <meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no" />
          <script src="/__winplay/shim.js"></script>
          <style>
            html,body{margin:0;padding:0;width:100%;height:100%;background:#000;color:#fff;font-family:system-ui,sans-serif;overflow:hidden;user-select:none}
            canvas{display:block;width:100vw;height:100vh}
            #hud{position:fixed;left:50%;bottom:16px;transform:translateX(-50%);background:rgba(12,12,18,0.88);border:1px solid rgba(255,255,255,0.16);border-radius:14px;padding:8px 14px;display:flex;gap:14px;font-size:12px;font-family:monospace;pointer-events:none}
            .gold{color:#FACC15}.hp{color:#4ADE80}.key{color:#60A5FA}
          </style>
        </head>
        <body>
          <canvas id="c"></canvas>
          <div id="hud">
            <span class="hp" id="hHp">HP 100/100</span>
            <span class="gold" id="hGold">GOLD 500</span>
            <span class="key" id="hKey">KEY: —</span>
          </div>
          <script>
            const actor = { _name:'Hero', _hp:100, _mhp:100, _mp:50, _mmp:50, _tp:25, _level:5, _exp:120, isActor:()=>true, isEnemy:()=>false,
              gainHp(v){ this._hp = Math.max(0, Math.min(this._mhp, this._hp + v)); },
              recoverAll(){ this._hp = this._mhp; this._mp = this._mmp; },
              changeLevel(lv){ this._level = lv; }
            };
            window.${d}gameParty = { _gold: 500, members:()=>[actor], gainGold(n){ this._gold += n; }, loseGold(n){ this._gold = Math.max(0, this._gold - n); }, gainItem(){} };
            window.${d}gameVariables = { _data: [0, 500, 100, 5, 25], value(i){ return this._data[i]||0; }, setValue(i,v){ this._data[i]=v; } };
            window.${d}gameSwitches = { _data: [false, true, false, true], value(i){ return !!this._data[i]; }, setValue(i,v){ this._data[i]=!!v; } };
            window.${d}dataSystem = { variables:['','Gold','PlayerHP','Level','Affection'], switches:['','IntroDone','BossDoor','GodChest'] };
            window.${d}gamePlayer = { _through:false, _moveSpeed:4 };
            window.SceneManager = { _scene: {} };

            const canvas = document.getElementById('c');
            const ctx = canvas.getContext('2d');
            let px = 0.5, py = 0.5, vx = 0, vy = 0, lastKey = 'Ready';
            const keys = {};
            const orbs = Array.from({length: 8}, (_,i)=>({x:0.15+Math.random()*0.7, y:0.2+Math.random()*0.6, r:9}));
            function resize(){ canvas.width = innerWidth * (devicePixelRatio||1); canvas.height = innerHeight * (devicePixelRatio||1); }
            addEventListener('resize', resize); resize();
            addEventListener('keydown', e => { keys[e.key]=true; lastKey=e.key+' ('+e.keyCode+')'; if(e.key==='z'||e.key==='Enter'||e.key===' ') { window.${d}gameParty._gold += 25; actor._hp = Math.max(10, actor._hp - 5); } });
            addEventListener('keyup', e => { keys[e.key]=false; });

            function loop() {
              const spd = (window.__winplayCheats && window.__winplayCheats.masterEnabled ? (window.__winplayCheats.speedMultiplier||1) : 1) * 0.0055;
              vx = (keys['ArrowRight']?1:0) - (keys['ArrowLeft']?1:0);
              vy = (keys['ArrowDown']?1:0) - (keys['ArrowUp']?1:0);
              px = Math.max(0.06, Math.min(0.94, px + vx * spd));
              py = Math.max(0.12, Math.min(0.86, py + vy * spd));
              const w = canvas.width, h = canvas.height;
              ctx.fillStyle = '#050508'; ctx.fillRect(0,0,w,h);
              ctx.strokeStyle = 'rgba(255,255,255,0.04)'; ctx.lineWidth = 1;
              for(let x=0;x<w;x+=48){ctx.beginPath();ctx.moveTo(x,0);ctx.lineTo(x,h);ctx.stroke();}
              for(let y=0;y<h;y+=48){ctx.beginPath();ctx.moveTo(0,y);ctx.lineTo(w,y);ctx.stroke();}
              ctx.fillStyle = '#9CA3AF'; ctx.font = (14*(devicePixelRatio||1))+'px system-ui'; ctx.textAlign='center';
              ctx.fillText('WINPLAY LIVE ENGINE SANDBOX  •  Test D-Pad, Controller, Cheats & HUD', w/2, 42*(devicePixelRatio||1));
              for (const o of orbs) {
                const dx = (px-o.x)*w, dy = (py-o.y)*h;
                if (Math.hypot(dx,dy) < 28*(devicePixelRatio||1)) { o.x=0.15+Math.random()*0.7; o.y=0.2+Math.random()*0.6; window.${d}gameParty._gold += 100; }
                ctx.fillStyle = '#FACC15'; ctx.beginPath(); ctx.arc(o.x*w, o.y*h, o.r*(devicePixelRatio||1), 0, Math.PI*2); ctx.fill();
              }
              ctx.fillStyle = '#3B82F6'; ctx.beginPath(); ctx.arc(px*w, py*h, 16*(devicePixelRatio||1), 0, Math.PI*2); ctx.fill();
              ctx.strokeStyle = '#FFFFFF'; ctx.lineWidth = 2*(devicePixelRatio||1); ctx.stroke();
              document.getElementById('hHp').textContent = 'HP ' + actor._hp + '/' + actor._mhp + '  LV ' + actor._level;
              document.getElementById('hGold').textContent = 'GOLD ' + window.${d}gameParty._gold;
              document.getElementById('hKey').textContent = 'KEY: ' + lastKey;
              requestAnimationFrame(loop);
            }
            requestAnimationFrame(loop);
            if (window.WinPlayNativeFs && window.WinPlayNativeFs.reportEngineReady) {
              setTimeout(() => window.WinPlayNativeFs.reportEngineReady(), 120);
            }
          </script>
        </body>
        </html>
        """.trimIndent()
    }

    private fun buildFlashWrapperHtml(encodedSwfPath: String, useOfflineRuffle: Boolean): String {
        val ruffleScriptSrc = if (useOfflineRuffle) {
            "/__winplay/runtime/ruffle.js"
        } else {
            "https://unpkg.com/@ruffle-rs/ruffle"
        }
        return """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="utf-8" />
              <meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no" />
              <script src="/__winplay/shim.js"></script>
              <style>
                html, body { margin:0; padding:0; width:100%; height:100%; background:#000000; color:#F4F4F6; overflow:hidden; font-family:sans-serif; }
                #stage { width:100vw; height:100vh; display:flex; align-items:center; justify-content:center; }
                #fallback { display:none; max-width:440px; text-align:center; padding:22px; background:#0A0A0D; border-radius:14px; border:1px solid #22222B; }
              </style>
            </head>
            <body>
              <div id="stage">
                <div id="fallback">
                  <h3>Offline Ruffle Flash Pack Recommended</h3>
                  <p>Install the 10 MB <b>Ruffle Offline Flash WASM Pack</b> from WinPlay's Engines tab to play Flash games 100% offline.</p>
                </div>
              </div>
              <script src="$ruffleScriptSrc"></script>
              <script>
                window.RufflePlayer = window.RufflePlayer || {};
                window.RufflePlayer.config = { autoplay: 'on', unmuteOverlay: 'hidden', letterbox: 'on' };
                window.addEventListener('DOMContentLoaded', () => {
                  if (!window.RufflePlayer) {
                    document.getElementById('fallback').style.display = 'block';
                    return;
                  }
                  const ruffle = window.RufflePlayer.newest();
                  const player = ruffle.createPlayer();
                  player.style.width = '100vw';
                  player.style.height = '100vh';
                  document.getElementById('stage').appendChild(player);
                  player.load('/$encodedSwfPath');
                  if (window.WinPlayNativeFs && window.WinPlayNativeFs.reportEngineReady) {
                    window.WinPlayNativeFs.reportEngineReady();
                  }
                });
              </script>
            </body>
            </html>
        """.trimIndent()
    }

    companion object {
        fun deterministicPortForGame(gameId: String): Int =
            46000 + ((gameId.hashCode() and 0x7FFFFFFF) % 9000)

        internal fun detectMimeAndEncoding(fileName: String): Pair<ContentType, String?> {
            val lower = fileName.lowercase()
            val encoding = when {
                lower.endsWith(".br") -> "br"
                lower.endsWith(".gz") -> "gzip"
                else -> null
            }
            val stripped = when (encoding) {
                "br" -> lower.removeSuffix(".br")
                "gzip" -> lower.removeSuffix(".gz")
                else -> lower
            }
            val mime = when {
                stripped.endsWith(".html") || stripped.endsWith(".htm") -> ContentType.Text.Html
                stripped.endsWith(".js") || stripped.endsWith(".mjs") -> ContentType.Application.JavaScript
                stripped.endsWith(".css") -> ContentType.Text.CSS
                stripped.endsWith(".json") -> ContentType.Application.Json
                stripped.endsWith(".wasm") -> ContentType.parse("application/wasm")
                stripped.endsWith(".data") -> ContentType.Application.OctetStream
                stripped.endsWith(".zip") -> ContentType.Application.Zip
                stripped.endsWith(".png") -> ContentType.Image.PNG
                stripped.endsWith(".jpg") || stripped.endsWith(".jpeg") -> ContentType.Image.JPEG
                stripped.endsWith(".webp") -> ContentType.parse("image/webp")
                stripped.endsWith(".gif") -> ContentType.Image.GIF
                stripped.endsWith(".svg") -> ContentType.Image.SVG
                stripped.endsWith(".ogg") || stripped.endsWith(".oga") -> ContentType.parse("audio/ogg")
                stripped.endsWith(".opus") -> ContentType.parse("audio/opus")
                stripped.endsWith(".m4a") -> ContentType.parse("audio/mp4")
                stripped.endsWith(".mp3") -> ContentType.Audio.MPEG
                stripped.endsWith(".wav") -> ContentType.parse("audio/wav")
                stripped.endsWith(".mp4") -> ContentType.Video.MP4
                stripped.endsWith(".webm") -> ContentType.parse("video/webm")
                stripped.endsWith(".ogv") -> ContentType.parse("video/ogg")
                stripped.endsWith(".woff2") -> ContentType.parse("font/woff2")
                stripped.endsWith(".woff") -> ContentType.parse("font/woff")
                stripped.endsWith(".ttf") -> ContentType.parse("font/ttf")
                stripped.endsWith(".otf") -> ContentType.parse("font/otf")
                stripped.endsWith(".swf") -> ContentType.parse("application/x-shockwave-flash")
                stripped.endsWith(".xml") -> ContentType.Application.Xml
                stripped.endsWith(".txt") -> ContentType.Text.Plain
                else -> ContentType.Application.OctetStream
            }
            return mime to encoding
        }
    }
}
