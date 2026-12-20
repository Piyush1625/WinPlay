package com.winplay.core.runtime

import com.winplay.sdk.WinPlayPerformanceProfile
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.server.cio.CIO
import io.ktor.server.cio.CIOApplicationEngine
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondOutputStream
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import java.io.File
import java.io.RandomAccessFile
import java.net.ServerSocket
import java.net.URLEncoder

/**
 * Embedded Ktor 3.0 CIO Local HTTP Game Server for WinPlay's Built-In Universal Web Engine.
 *
 * Capabilities:
 * - Serves RPG Maker MV/MZ, HTML5, Twine, TyranoBuilder, Unity WebGL, and Flash `.swf` assets
 *   over `http://127.0.0.1:<ephemeralPort>/`, completely bypassing Android WebView `file://` CORS blocks.
 * - Routes every request through [ModOverlayVfs] for case-insensitive lookup & non-destructive Mods.
 * - Injects `<script src="/__winplay/shim.js"></script>` into entry HTML so synchronous `nw.js`/`fs`
 *   polyfills and the Live RPG Inspector load before engine boot scripts.
 * - Emits `COOP` / `COEP` headers for `SharedArrayBuffer` / WebAssembly threads (Unity WebGL / Godot Web).
 * - Automatically sends `Content-Encoding: br` or `gzip` for pre-compressed Unity WebGL assets.
 * - Supports HTTP `Range` streaming (`206 Partial Content`) for smooth audio & video playback.
 */
class LocalGameServer(
    private val vfs: ModOverlayVfs,
    private val entryRelativePath: String,
    private val isFlashSwf: Boolean,
    private val perfProfile: WinPlayPerformanceProfile
) {
    private var server: EmbeddedServer<CIOApplicationEngine, CIOApplicationEngine.Configuration>? = null
    private var boundPort: Int = 0

    val baseUrl: String
        get() = "http://127.0.0.1:$boundPort"

    val launchUrl: String
        get() = if (isFlashSwf) {
            "$baseUrl/__winplay/flash.html"
        } else {
            val cleanEntry = entryRelativePath.trimStart('/')
            "$baseUrl/$cleanEntry"
        }

    fun start(): String {
        if (server != null) return launchUrl
        boundPort = ServerSocket(0).use { it.localPort }
        val shimJs = NodeJsPolyfillBridge.buildInjectedShimJs(perfProfile)
        val normalizedEntry = entryRelativePath.trimStart('/').lowercase()

        val engine = embeddedServer(CIO, port = boundPort, host = "127.0.0.1") {
            routing {
                get("/__winplay/shim.js") {
                    applySecurityHeaders(call)
                    call.respondText(shimJs, ContentType.Application.JavaScript)
                }

                get("/__winplay/flash.html") {
                    applySecurityHeaders(call, enableCoep = false)
                    val encodedSwf = URLEncoder.encode(entryRelativePath.trimStart('/'), "UTF-8")
                        .replace("+", "%20")
                    call.respondText(buildFlashWrapperHtml(encodedSwf), ContentType.Text.Html)
                }

                get("/") {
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

                    val (contentType, contentEncoding) = detectMimeAndEncoding(targetFile.name)
                    if (contentEncoding != null) {
                        call.response.header(HttpHeaders.ContentEncoding, contentEncoding)
                    }
                    call.response.header(HttpHeaders.AcceptRanges, "bytes")
                    call.response.header(HttpHeaders.CacheControl, "no-store")

                    val rangeHeader = call.request.headers[HttpHeaders.Range]
                    if (rangeHeader != null && rangeHeader.startsWith("bytes=") && contentEncoding == null) {
                        serveByteRange(call, targetFile, rangeHeader, contentType)
                    } else if (targetFile.length() <= 512 * 1024L) {
                        call.respondBytes(targetFile.readBytes(), contentType, HttpStatusCode.OK)
                    } else {
                        call.response.header(HttpHeaders.ContentLength, targetFile.length().toString())
                        call.respondOutputStream(contentType, HttpStatusCode.OK) {
                            targetFile.inputStream().buffered(64 * 1024).use { input ->
                                input.copyTo(this)
                            }
                        }
                    }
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
        htmlFile: File
    ) {
        applySecurityHeaders(call)
        call.response.header(HttpHeaders.CacheControl, "no-store")
        val rawHtml = htmlFile.readText(Charsets.UTF_8)
        val shimTag = """<script src="/__winplay/shim.js"></script>"""
        val headRegex = Regex("<head[^>]*>", RegexOption.IGNORE_CASE)
        val headMatch = headRegex.find(rawHtml)
        val patched = when {
            rawHtml.contains("/__winplay/shim.js") -> rawHtml
            headMatch != null -> rawHtml.replaceRange(headMatch.range, "${headMatch.value}\n$shimTag")
            else -> "$shimTag\n$rawHtml"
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
        call.response.header(HttpHeaders.ContentLength, length.toString())
        call.respondOutputStream(contentType, HttpStatusCode.PartialContent) {
            RandomAccessFile(file, "r").use { raf ->
                raf.seek(start)
                val buf = ByteArray(64 * 1024)
                var remaining = length
                while (remaining > 0) {
                    val read = raf.read(buf, 0, minOf(buf.size.toLong(), remaining).toInt())
                    if (read <= 0) break
                    write(buf, 0, read)
                    remaining -= read
                }
            }
        }
    }

    private fun buildFlashWrapperHtml(encodedSwfPath: String): String = """
        <!DOCTYPE html>
        <html lang="en">
        <head>
          <meta charset="utf-8" />
          <meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no" />
          <script src="/__winplay/shim.js"></script>
          <style>
            html, body { margin:0; padding:0; width:100%; height:100%; background:#07090F; color:#E2E8F0; overflow:hidden; font-family:sans-serif; }
            #stage { width:100vw; height:100vh; display:flex; align-items:center; justify-content:center; }
            #fallback { display:none; max-width:460px; text-align:center; padding:24px; background:#101422; border-radius:16px; border:1px solid #22D3EE44; }
          </style>
        </head>
        <body>
          <div id="stage">
            <div id="fallback">
              <h3>Ruffle Flash Runtime</h3>
              <p>Connect online to load Ruffle WebAssembly or install the offline <b>WinPlay Ruffle Plugin</b> from the Plugin Hub for native Rust/WebGPU Flash playback.</p>
            </div>
          </div>
          <script src="https://unpkg.com/@ruffle-rs/ruffle"></script>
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
            });
          </script>
        </body>
        </html>
    """.trimIndent()

    companion object {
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
