package com.winplay.core.runtime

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
import java.net.ServerSocket
import java.net.URLEncoder

/**
 * Embedded Ktor 3.0 CIO Local HTTP Game Server for WinPlay.
 *
 * CRITICAL HTTP/1.1 FIX:
 * Always serves large files (`renpy.data`, `renpy.wasm`, `game.zip`, media) via [LocalFileContent]
 * or `OutgoingContent.WriteChannelContent` with explicit `contentLength` — NEVER manually setting
 * `Content-Length` alongside `respondOutputStream` (which emits `Transfer-Encoding: chunked` too
 * and triggers Chromium WebView `TypeError: network error` / `ERR_INVALID_CHUNKED_ENCODING`!).
 */
class LocalGameServer(
    private val vfs: ModOverlayVfs,
    private val entryRelativePath: String,
    private val isFlashSwf: Boolean,
    private val perfProfile: WinPlayPerformanceProfile,
    private val initialCheatProfile: WinPlayCheatProfile = WinPlayCheatProfile(),
    private val injectNodeNwPolyfill: Boolean = false,
    private val runtimePackDir: File? = null,
    private val renpyGameZip: File? = null,
    private val preferredPort: Int = 0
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
        // Never inject Node.js `process`/`require` into Emscripten WASM runtimes (Ren'Py, Ruffle, WebGL)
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

                // Neutralize Ren'Py PWA Service Worker on local loopback so it never hijacks fetch streams or bloats CacheStorage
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
                        serveStaticFile(call, targetFile)
                    }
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
                    val dir = runtimePackDir
                    val rel = call.parameters.getAll("path").orEmpty().joinToString("/")
                    val target = dir?.let { resolveSafeFile(it, rel) }
                    if (target == null || !target.isFile) {
                        call.respond(HttpStatusCode.NotFound, "Runtime asset not found: $rel")
                        return@get
                    }
                    applySecurityHeaders(call, enableCoep = hasOfflineRuffle)
                    serveStaticFile(call, target)
                }

                // Stream Ren'Py game.zip with exact Content-Length via LocalFileContent (ZERO chunked conflict!)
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
                    val zip = renpyGameZip
                    if (zip == null || !zip.isFile) {
                        call.respond(HttpStatusCode.NotFound, "Ren'Py game.zip not mounted")
                        return@get
                    }
                    applySecurityHeaders(call, enableCoep = true)
                    call.response.header(HttpHeaders.CacheControl, "no-store")
                    call.respond(LocalFileContent(zip, ContentType.Application.Zip))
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
                    val segments = call.parameters.getAll("path").orEmpty()
                    val relPath = segments.joinToString("/")

                    if (isRenPyWasmMode) {
                        val runtimeFile = resolveSafeFile(runtimePackDir!!, relPath)
                        if (runtimeFile != null && runtimeFile.isFile) {
                            applySecurityHeaders(call, enableCoep = true)
                            if (runtimeFile.extension.equals("html", true)) {
                                serveHtmlWithShim(call, runtimeFile, enableCoep = true, isRenPyEntry = true)
                            } else {
                                serveStaticFile(call, runtimeFile)
                            }
                            return@get
                        }
                    }

                    val targetFile = vfs.resolve(relPath)
                    if (targetFile == null || !targetFile.isFile) {
                        call.respond(HttpStatusCode.NotFound, "Not found: $relPath")
                        return@get
                    }

                    applySecurityHeaders(call)

                    if (relPath.lowercase() == normalizedEntry || targetFile.extension.equals("html", true)) {
                        serveHtmlWithShim(call, targetFile)
                        return@get
                    }

                    serveStaticFile(call, targetFile)
                }
            }
        }
        engine.start(wait = false)
        server = engine
        return launchUrl
    }

    fun stop() {
        runCatching { server?.stop(gracePeriodMillis = 200, timeoutMillis = 1000) }
        server = null
    }

    private suspend fun serveStaticFile(
        call: io.ktor.server.application.ApplicationCall,
        targetFile: File
    ) {
        val (contentType, contentEncoding) = detectMimeAndEncoding(targetFile.name)
        if (contentEncoding != null) {
            call.response.header(HttpHeaders.ContentEncoding, contentEncoding)
        }
        call.response.header(HttpHeaders.AcceptRanges, "bytes")
        call.response.header(HttpHeaders.CacheControl, "no-store")

        val rangeHeader = call.request.headers[HttpHeaders.Range]
        if (rangeHeader != null && rangeHeader.startsWith("bytes=") && contentEncoding == null) {
            serveByteRange(call, targetFile, rangeHeader, contentType)
        } else if (targetFile.length() <= 256 * 1024L) {
            call.respondBytes(targetFile.readBytes(), contentType, HttpStatusCode.OK)
        } else {
            // LocalFileContent natively provides exact Content-Length with zero chunked-encoding header conflict!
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
            // Prevent Ren'Py PWA ServiceWorker registration on local loopback so fetch() streams directly from Ktor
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
              #ContextContainer, #presplash, #statusDiv { display: none !important; visibility: hidden !important; opacity: 0 !important; pointer-events: none !important; }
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

        // Use OutgoingContent.WriteChannelContent with explicit contentLength so Ktor never mixes chunked + Content-Length!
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
        /**
         * Stable per-game loopback port in safe range 46000..54999 (avoids reserved ports).
         * Keeps the WebView origin identical across launches so Ren'Py IDBFS saves,
         * RPG Maker localStorage, and WebGL IndexedDB persist permanently per game!
         */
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
                stripped.endsWith(".m4a") -> ContentType.parse("audio/mp4")
                stripped.endsWith(".mp3") -> ContentType.Audio.MPEG
                stripped.endsWith(".wav") -> ContentType.parse("audio/wav")
                stripped.endsWith(".mp4") -> ContentType.Video.MP4
                stripped.endsWith(".webm") -> ContentType.parse("video/webm")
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
