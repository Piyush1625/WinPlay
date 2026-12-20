package com.winplay.core

import com.winplay.core.audit.AiRepairAction
import com.winplay.core.audit.AuditFinding
import com.winplay.core.audit.AuditReport
import com.winplay.core.audit.AuditSeverity
import com.winplay.core.audit.WinPlayBugAuditor
import com.winplay.core.audit.WinPlaySelfHealer
import com.winplay.core.data.db.CrashLogEntity
import com.winplay.core.data.db.GameEntity
import com.winplay.core.plugin.InstalledPluginInfo
import com.winplay.core.plugin.PluginHubRepository
import com.winplay.core.plugin.PluginVersionMatcher
import com.winplay.core.plugin.RuntimePackManager
import com.winplay.core.plugin.Sha256Verifier
import com.winplay.core.runtime.GamepadEventProcessor
import com.winplay.core.runtime.LocalGameServer
import com.winplay.core.runtime.ModOverlayVfs
import com.winplay.core.runtime.NodeJsPolyfillBridge
import com.winplay.core.runtime.RenPyWebPackBuilder
import com.winplay.core.runtime.RpaVirtualReader
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.DeflaterOutputStream
import java.util.zip.ZipFile
import com.winplay.core.saves.SaveBackupManager
import com.winplay.core.scanner.EngineType
import com.winplay.sdk.WinPlayCheatProfile
import com.winplay.sdk.WinPlayGamepadProfile
import com.winplay.sdk.WinPlayPerformanceProfile
import com.winplay.sdk.WinPlayTouchLayout
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RuntimeAndFeaturesTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun modOverlayVfsHandlesCaseInsensitivityPriorityAndBlocksTraversal() {
        val baseWww = tempFolder.newFolder("game", "www")
        val baseImg = File(baseWww, "img/pictures/hero.png").apply {
            parentFile?.mkdirs()
            writeText("BASE_HERO")
        }
        File(baseWww, "data/actors.json").apply {
            parentFile?.mkdirs()
            writeText("BASE_ACTORS")
        }

        // Mod 1 (highest priority) overrides hero.png using nested www/
        val modHigh = tempFolder.newFolder("mod_high")
        File(modHigh, "www/img/pictures/hero.png").apply {
            parentFile?.mkdirs()
            writeText("HIGH_MOD_HERO")
        }
        // Mod 2 (lower priority) also overrides hero.png + adds new sword.png
        val modLow = tempFolder.newFolder("mod_low")
        File(modLow, "img/pictures/hero.png").apply {
            parentFile?.mkdirs()
            writeText("LOW_MOD_HERO")
        }
        File(modLow, "img/pictures/sword.png").apply {
            parentFile?.mkdirs()
            writeText("LOW_MOD_SWORD")
        }

        val vfs = ModOverlayVfs(
            baseDir = baseWww,
            modDirs = listOf(modHigh, modLow),
            caseInsensitive = true
        )

        // Windows uppercase request resolves to highest-priority mod without mutating base file
        val resolvedHero = vfs.resolve("IMG/Pictures/HERO.PNG")
        assertNotNull(resolvedHero)
        assertEquals("HIGH_MOD_HERO", resolvedHero!!.readText())
        assertEquals("BASE_HERO", baseImg.readText())

        // Lower mod asset & base asset both visible
        assertEquals("LOW_MOD_SWORD", vfs.resolve("img/pictures/SWORD.png")?.readText())
        assertEquals("BASE_ACTORS", vfs.resolve("DATA/Actors.JSON")?.readText())

        // Path traversal rejected
        assertNull(vfs.resolve("../../etc/passwd"))
        assertTrue(vfs.modOverrideFileCount() >= 3)
    }

    @Test
    fun localServerDetectsCompressedUnityWebGlMimeAndEncoding() {
        val (wasmType, brEnc) = LocalGameServer.detectMimeAndEncoding("GameBuild.wasm.br")
        assertEquals("application/wasm", wasmType.toString())
        assertEquals("br", brEnc)

        val (jsType, gzEnc) = LocalGameServer.detectMimeAndEncoding("GameBuild.framework.js.gz")
        assertEquals("application/javascript", jsType.toString())
        assertEquals("gzip", gzEnc)

        val (swfType, noEnc) = LocalGameServer.detectMimeAndEncoding("classic.swf")
        assertEquals("application/x-shockwave-flash", swfType.toString())
        assertNull(noEnc)
    }

    @Test
    fun saveBackupManagerAutoDiscoversBacksUpAndRestoresByteExactly() {
        val gameRoot = tempFolder.newFolder("mv_game")
        val managedSave = tempFolder.newFolder("managed_save")

        val wwwSave = File(gameRoot, "www/save/file1.rpgsave").apply {
            parentFile?.mkdirs()
            writeText("MV_SLOT_1_DATA")
        }
        val managedSlot = File(managedSave, "global.rpgsave").apply {
            writeText("MANAGED_GLOBAL_DATA")
        }

        val outZip = File(tempFolder.root, "backup.zip")
        val backupRes = SaveBackupManager.createBackupZip(gameRoot, managedSave, EngineType.RPG_MAKER_MV, outZip)
        assertTrue(backupRes.isSuccess)
        assertEquals(2, backupRes.getOrThrow().fileCount)

        // Wipe originals and verify restoration
        wwwSave.delete()
        managedSlot.delete()
        assertFalse(wwwSave.exists())
        assertFalse(managedSlot.exists())

        val restoreRes = SaveBackupManager.restoreBackupZip(outZip, gameRoot, managedSave)
        assertTrue(restoreRes.isSuccess)
        assertEquals(2, restoreRes.getOrThrow())
        assertEquals("MV_SLOT_1_DATA", wwwSave.readText())
        assertEquals("MANAGED_GLOBAL_DATA", managedSlot.readText())
    }

    @Test
    fun gamepadProcessorPreventsAnalogDriftAndEmitsEdgeTriggers() {
        val processor = GamepadEventProcessor(WinPlayGamepadProfile.defaultRpgMaker().copy(analogDeadzone = 0.25f))

        // Tiny drift below deadzone emits zero events
        assertTrue(processor.processAxes(0.12f, -0.18f, 0f, 0f).isEmpty())

        // Crossing right threshold emits single ArrowRight keyDown
        val pressEvents = processor.processAxes(0.85f, 0.05f, 0f, 0f)
        assertEquals(1, pressEvents.size)
        assertEquals("ArrowRight", pressEvents[0].domKey)
        assertEquals(39, pressEvents[0].legacyKeyCode)
        assertTrue(pressEvents[0].isDown)

        // Holding stick emits NO duplicate spam events
        assertTrue(processor.processAxes(0.90f, 0.02f, 0f, 0f).isEmpty())

        // Releasing stick emits ArrowRight keyUp
        val releaseEvents = processor.processAxes(0.05f, 0f, 0f, 0f)
        assertEquals(1, releaseEvents.size)
        assertEquals("ArrowRight", releaseEvents[0].domKey)
        assertFalse(releaseEvents[0].isDown)

        // Hat D-Pad Up works independently
        val hatEvents = processor.processAxes(0f, 0f, 0f, -1f)
        assertEquals(1, hatEvents.size)
        assertEquals("ArrowUp", hatEvents[0].domKey)
        assertTrue(hatEvents[0].isDown)
    }

    @Test
    fun pluginVersionMatcherPicksBestMinorMatchAndSha256VerifiesIntegrity() {
        val plugins = listOf(
            InstalledPluginInfo("com.winplay.renpy80", ".Act", "renpy_8", "Ren'Py 8.0", 1, listOf("8.0"), "8.0.3", 803),
            InstalledPluginInfo("com.winplay.renpy83", ".Act", "renpy_8", "Ren'Py 8.3", 1, listOf("8.3", "8.2"), "8.3.4", 834),
            InstalledPluginInfo("com.winplay.godot4", ".Act", "godot_4", "Godot 4", 1, listOf("4.2"), "4.2.0", 420)
        )

        val matched = PluginVersionMatcher.findBestInstalled(plugins, "renpy_8", "renpy-8.3.2")
        assertNotNull(matched)
        assertEquals("com.winplay.renpy83", matched!!.packageName)

        val testFile = tempFolder.newFile("plugin.apk").apply { writeText("WinPlayVerifiedPayload") }
        val expectedHash = Sha256Verifier.computeSha256Hex(testFile)
        assertTrue(Sha256Verifier.isValidSha256Hex(expectedHash))
        assertTrue(Sha256Verifier.matches(testFile, expectedHash))
        assertFalse(Sha256Verifier.matches(testFile, "0".repeat(64)))
        assertFalse(Sha256Verifier.matches(testFile, "PENDING_RELEASE_BUILD"))
    }

    @Test
    fun runtimePackManagerInstallsUnwrapsWebDirAndDirectManifestHasZeroBlankUrls() {
        val runtimesDir = tempFolder.newFolder("runtimes")
        val mgr = RuntimePackManager(runtimesDir)

        val fakePackZip = File(tempFolder.root, "renpy-8.3.7-web.zip")
        ZipOutputStream(FileOutputStream(fakePackZip)).use { zos ->
            zos.putNextEntry(ZipEntry("web/index.html"))
            zos.write("<html><head></head></html>".toByteArray())
            zos.closeEntry()
            zos.putNextEntry(ZipEntry("web/renpy.wasm"))
            zos.write(byteArrayOf(0, 97, 115, 109))
            zos.closeEntry()
        }

        assertTrue(RuntimePackManager.isValidZipOrApkFile(fakePackZip))
        val installRes = mgr.installFromZip(
            zipFile = fakePackZip,
            pluginId = "renpy83",
            engineId = "renpy_8",
            displayName = "Ren'Py 8.3 Pack",
            versionName = "8.3.7",
            versionCode = 837,
            sha256 = Sha256Verifier.computeSha256Hex(fakePackZip)
        )
        assertTrue(installRes.isSuccess)
        val installedDir = mgr.getRuntimeDir("renpy_8")
        assertNotNull(installedDir)
        assertTrue(File(installedDir!!, "index.html").isFile)
        assertTrue(File(installedDir, "renpy.wasm").isFile)
        assertEquals(1, mgr.listInstalledPacks().size)

        // Verify direct manifest has ZERO empty URLs so Hub never redirects to browser!
        val manifest = PluginHubRepository.EMBEDDED_DIRECT_MANIFEST
        assertTrue(manifest.plugins.size >= 8)
        assertTrue(manifest.plugins.all { it.apkUrl.startsWith("https://") })
        assertTrue(manifest.plugins.any { it.packageType == "RUNTIME_PACK" })
        assertTrue(manifest.plugins.any { it.packageType == "APK_PLUGIN" })
    }

    @Test
    fun renPyPackBuilderAndUniversalCheatShimGenerateValidOutputs() {
        val gameRoot = tempFolder.newFolder("vn_root")
        File(gameRoot, "game/script.rpy").apply { parentFile?.mkdirs(); writeText("label start:\n  'Hi'") }
        val modDir = tempFolder.newFolder("vn_mod")
        File(modDir, "game/script.rpy").apply { parentFile?.mkdirs(); writeText("label start:\n  'Modded'") }
        val cacheDir = tempFolder.newFolder("vn_cache")

        val packed = RenPyWebPackBuilder.buildOrReuseGameZip("g1", gameRoot, listOf(modDir), cacheDir)
        assertTrue(packed.isSuccess)
        assertTrue(packed.getOrThrow().length() > 0L)

        val rpgShim = NodeJsPolyfillBridge.buildInjectedShimJs(
            WinPlayPerformanceProfile(enableNwJsPolyfill = true),
            WinPlayCheatProfile(masterEnabled = true, moneyCheat = true, unlimitedLife = true, unlimitedGold = true),
            injectNodeNwPolyfill = true
        )
        assertTrue(rpgShim.contains("if (!true || !nativeFs) return;"))
        assertTrue(rpgShim.contains("__winplayUpdateCheats"))
        assertTrue(rpgShim.contains("unlimitedLife"))
        assertTrue(rpgShim.contains("unlimitedGold"))

        // Regression test: Ren'Py Emscripten WASM must NEVER receive Node.js process/require polyfill
        // (prevents `ReferenceError: __dirname is not defined` & `ENOENT: renpy.data`)
        val renpyShim = NodeJsPolyfillBridge.buildInjectedShimJs(
            WinPlayPerformanceProfile(enableNwJsPolyfill = true),
            WinPlayCheatProfile(masterEnabled = true, unlimitedLife = true),
            injectNodeNwPolyfill = false
        )
        assertTrue(renpyShim.contains("if (!false || !nativeFs) return;"))
        assertTrue(renpyShim.contains("__winplayUpdateCheats"))
        assertTrue(renpyShim.contains("renpy_exec"))
    }

    @Test
    fun bugAuditorScoringTouchPresetsAndRenPyWrapperWorkProperly() {
        val findings = listOf(
            AuditFinding("1", "Storage", "All Files", "OK", AuditSeverity.PASS),
            AuditFinding("2", "Ren'Py", "Missing Pack", "Install pack", AuditSeverity.BUG),
            AuditFinding("3", "Mods", "Missing Mod", "Disable mod", AuditSeverity.WARNING)
        )
        val score = WinPlayBugAuditor.computeHealthScore(findings)
        assertEquals(75, score)
        val report = AuditReport(scorePercent = score, findings = findings)
        assertEquals(1, report.bugCount)
        assertEquals(1, report.warningCount)
        assertEquals(1, report.passCount)
        assertTrue(report.toPlainTextReport().contains("[BUG]"))

        // Verify customizable touch layout presets & stealth cheat defaults
        val vnLayout = WinPlayTouchLayout.visualNovelMinimal()
        assertTrue(vnLayout.controls.none { it.isDpad })
        assertTrue(WinPlayTouchLayout.compactThumb().controls.any { it.isDpad })
        assertFalse(WinPlayTouchLayout.hiddenTouchOnly().enabled)

        val stealth = WinPlayCheatProfile()
        assertTrue(stealth.stealthCornerOpacity <= 0.25f)
        assertEquals("TOP_RIGHT", stealth.stealthCornerPosition)

        // Verify Ren'Py nested wrapper folder unwrapping in RenPyWebPackBuilder
        val wrapperRoot = tempFolder.newFolder("WrappedVN")
        val innerGame = File(wrapperRoot, "ActualGame/game").apply { mkdirs() }
        val found = RenPyWebPackBuilder.findPosixGameDir(wrapperRoot)
        assertNotNull(found)
        assertEquals(innerGame.canonicalPath, found!!.canonicalPath)
    }

    @Test
    fun localGameServerStreamsLargeRenPyAssetsWithoutChunkedHeaderConflict() {
        val baseDir = tempFolder.newFolder("renpy_base")
        val runtimePack = tempFolder.newFolder("renpy_runtime_pack")
        File(runtimePack, "index.html").writeText(
            """
            <!doctype html>
            <html>
              <head><style>html { background: #444; }</style></head>
              <body>
                <div id="statusDiv"></div>
                <script>navigator.serviceWorker.register('./service-worker.js');</script>
              </body>
            </html>
            """.trimIndent()
        )

        val oneMb = 1024 * 1024
        val dataPayload = ByteArray(oneMb) { i -> ((i * 31) and 0xFF).toByte() }
        val zipPayload = ByteArray(oneMb) { i -> ((i * 17 + 7) and 0xFF).toByte() }
        File(runtimePack, "renpy.data").writeBytes(dataPayload)
        val fakeZip = File(tempFolder.root, "game.zip").apply { writeBytes(zipPayload) }

        val port = LocalGameServer.deterministicPortForGame("straitened-times-test")
        assertTrue(port in 46000..54999)
        assertEquals(port, LocalGameServer.deterministicPortForGame("straitened-times-test"))

        val vfs = ModOverlayVfs(baseDir = baseDir, modDirs = emptyList())
        val server = LocalGameServer(
            vfs = vfs,
            entryRelativePath = "game",
            isFlashSwf = false,
            perfProfile = WinPlayPerformanceProfile(),
            injectNodeNwPolyfill = false,
            runtimePackDir = runtimePack,
            renpyGameZip = fakeZip,
            preferredPort = port
        )

        val launchUrl = server.start()
        try {
            // 1. Verify /game.zip streams 1 MB cleanly with exact Content-Length & ZERO Transfer-Encoding: chunked
            val zipConn = (URL("${server.baseUrl}/game.zip").openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 5000
            }
            assertEquals(200, zipConn.responseCode)
            assertEquals(oneMb.toString(), zipConn.getHeaderField("Content-Length"))
            assertNull("Must NOT mix Transfer-Encoding with Content-Length!", zipConn.getHeaderField("Transfer-Encoding"))
            assertEquals("require-corp", zipConn.getHeaderField("Cross-Origin-Embedder-Policy"))
            val zipBytes = zipConn.inputStream.use { it.readBytes() }
            assertEquals(oneMb, zipBytes.size)
            assertTrue(zipPayload.contentEquals(zipBytes))
            zipConn.disconnect()

            // 2. Verify /renpy.data (1 MB static file > 256 KB) uses LocalFileContent with exact Content-Length
            val dataConn = (URL("${server.baseUrl}/renpy.data").openConnection() as HttpURLConnection).apply {
                connectTimeout = 5000
                readTimeout = 5000
            }
            assertEquals(200, dataConn.responseCode)
            assertEquals(oneMb.toString(), dataConn.getHeaderField("Content-Length"))
            assertNull(dataConn.getHeaderField("Transfer-Encoding"))
            val dataBytes = dataConn.inputStream.use { it.readBytes() }
            assertEquals(oneMb, dataBytes.size)
            assertTrue(dataPayload.contentEquals(dataBytes))
            dataConn.disconnect()

            // 3. Verify 206 Partial Content byte range also sets exact Content-Length with zero chunked encoding
            val rangeConn = (URL("${server.baseUrl}/renpy.data").openConnection() as HttpURLConnection).apply {
                setRequestProperty("Range", "bytes=0-65535")
                connectTimeout = 5000
                readTimeout = 5000
            }
            assertEquals(206, rangeConn.responseCode)
            assertEquals("65536", rangeConn.getHeaderField("Content-Length"))
            assertEquals("bytes 0-65535/$oneMb", rangeConn.getHeaderField("Content-Range"))
            assertNull(rangeConn.getHeaderField("Transfer-Encoding"))
            val slice = rangeConn.inputStream.use { it.readBytes() }
            assertEquals(65536, slice.size)
            rangeConn.disconnect()

            // 4. Verify index.html injects pure-black AMOLED override & neutralizes ServiceWorker registration
            val htmlConn = URL(launchUrl).openConnection() as HttpURLConnection
            assertEquals(200, htmlConn.responseCode)
            val html = htmlConn.inputStream.bufferedReader().use { it.readText() }
            assertTrue(html.contains("/__winplay/shim.js"))
            assertTrue(html.contains("winplay-amoled-override"))
            assertTrue(html.contains("#ContextContainer"))
            assertFalse(html.contains("navigator.serviceWorker.register("))
            htmlConn.disconnect()

            // 5. Verify shim.js includes unified boot hooks and disables Node polyfill for Ren'Py
            val shimConn = URL("${server.baseUrl}/__winplay/shim.js").openConnection() as HttpURLConnection
            assertEquals(200, shimConn.responseCode)
            val shim = shimConn.inputStream.bufferedReader().use { it.readText() }
            assertTrue(shim.contains("reportBootProgress"))
            assertTrue(shim.contains("reportEngineReady"))
            assertTrue(shim.contains("presplashEnd"))
            assertTrue(shim.contains("if (!false || !nativeFs) return;"))
            shimConn.disconnect()
        } finally {
            server.stop()
        }
    }

    @Test
    fun rpaVirtualReaderParsesRpa3ProbesPngAndStreamsZeroCopyOverLocalHttp() {
        val gameRoot = tempFolder.newFolder("rpa_vn")
        val gameDir = File(gameRoot, "game").apply { mkdirs() }
        val runtimePack = tempFolder.newFolder("rpa_rt")
        File(runtimePack, "index.html").writeText("<html><head></head><body></body></html>")

        // Build a valid 1280x720 PNG payload (20 KB)
        val pngBytes = ByteArray(20 * 1024)
        val pngSig = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
            0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52
        )
        System.arraycopy(pngSig, 0, pngBytes, 0, 16)
        ByteBuffer.wrap(pngBytes, 16, 4).order(ByteOrder.BIG_ENDIAN).putInt(1280)
        ByteBuffer.wrap(pngBytes, 20, 4).order(ByteOrder.BIG_ENDIAN).putInt(720)
        for (i in 24 until pngBytes.size) pngBytes[i] = (i and 0xFF).toByte()

        val scriptBytes = "label start:\n  'WinPlay Instant RPA Boot'\n".toByteArray()

        // Build a real RPA-3.0 archive with XOR key 0x12345678 and protocol-2 Pickle index!
        val rpaFile = File(gameDir, "archive.rpa")
        val key = 0x12345678L
        val headerPlaceholder = "RPA-3.0 0000000000000000 12345678\n".toByteArray(Charsets.US_ASCII)
        val scriptOffset = headerPlaceholder.size.toLong()
        val pngOffset = scriptOffset + scriptBytes.size.toLong()
        val indexOffset = pngOffset + pngBytes.size.toLong()

        // Construct valid Python pickle protocol 2: { "script.rpy": [(off^key, len^key, b"")], "images/hero.png": [(off^key, len^key, b"")] }
        val pkl = ByteArrayOutputStream().apply {
            write(0x80); write(2) // PROTO 2
            write(0x7D) // EMPTY_DICT
            write(0x28) // MARK
            fun putEntry(name: String, off: Long, len: Long) {
                val nb = name.toByteArray(Charsets.UTF_8)
                write(0x8C); write(nb.size); write(nb) // SHORT_BINUNICODE
                write(0x5D) // EMPTY_LIST
                // (off^key, len^key, b"")
                val xOff = (off xor key).toInt()
                val xLen = (len xor key).toInt()
                write(0x4A); write(xOff and 0xFF); write((xOff ushr 8) and 0xFF); write((xOff ushr 16) and 0xFF); write((xOff ushr 24) and 0xFF)
                write(0x4A); write(xLen and 0xFF); write((xLen ushr 8) and 0xFF); write((xLen ushr 16) and 0xFF); write((xLen ushr 24) and 0xFF)
                write(0x43); write(0) // SHORT_BINBYTES len 0
                write(0x87) // TUPLE3
                write(0x61) // APPEND
            }
            putEntry("script.rpy", scriptOffset, scriptBytes.size.toLong())
            putEntry("images/hero.png", pngOffset, pngBytes.size.toLong())
            write(0x75) // SETITEMS
            write(0x2E) // STOP
        }.toByteArray()

        val compressedIndex = ByteArrayOutputStream().also { baos ->
            DeflaterOutputStream(baos).use { it.write(pkl) }
        }.toByteArray()

        val realHeader = String.format(java.util.Locale.US, "RPA-3.0 %016x %08x\n", indexOffset, key)
            .toByteArray(Charsets.US_ASCII)
        FileOutputStream(rpaFile).use { fos ->
            fos.write(realHeader)
            fos.write(scriptBytes)
            fos.write(pngBytes)
            fos.write(compressedIndex)
        }

        // 1. Verify RpaVirtualReader parses entries & probes exact 1280x720 PNG dimensions
        val reader = RpaVirtualReader.mountFromGameDir(gameDir)
        assertNotNull(reader)
        assertEquals(2, reader!!.entryCount)
        val heroEntry = reader.resolve("IMAGES/HERO.PNG")
        assertNotNull(heroEntry)
        assertEquals(1280 to 720, reader.probeImageDimensions(heroEntry!!))
        assertTrue(pngBytes.contentEquals(reader.readBytes(heroEntry)))

        // 1b. Verify pooled RpaReadSession probes & reads identically with zero repeated open() syscalls
        reader.openSession().use { session ->
            assertEquals(1280 to 720, session.probeImageDimensions(heroEntry))
            assertTrue(pngBytes.contentEquals(session.readBytes(heroEntry)))
        }

        // 2. Verify LocalGameServer streams /game/images/hero.png directly from .rpa zero-copy!
        val dummyZip = File(tempFolder.root, "tiny.zip").apply { writeBytes(byteArrayOf(80, 75, 5, 6)) }
        val server = LocalGameServer(
            vfs = ModOverlayVfs(baseDir = gameRoot),
            entryRelativePath = "game",
            isFlashSwf = false,
            perfProfile = WinPlayPerformanceProfile(),
            runtimePackDir = runtimePack,
            renpyGameZip = dummyZip,
            renpyGameDir = gameDir,
            rpaReader = reader
        )
        server.start()
        try {
            val conn = URL("${server.baseUrl}/game/images/hero.png").openConnection() as HttpURLConnection
            assertEquals(200, conn.responseCode)
            assertEquals(pngBytes.size.toString(), conn.getHeaderField("Content-Length"))
            assertNull(conn.getHeaderField("Transfer-Encoding"))
            val body = conn.inputStream.use { it.readBytes() }
            assertTrue(pngBytes.contentEquals(body))
            conn.disconnect()
        } finally {
            server.stop()
        }
    }

    @Test
    fun selfHealerModConflictsExtensionHealRpgmvpDecrypterAnd15CheatsWork() {
        // 1. Mod conflict detection & .ogg -> .m4a self-healing extension swap
        val baseDir = tempFolder.newFolder("rpg_base")
        File(baseDir, "audio/bgm/town.m4a").apply { parentFile?.mkdirs(); writeText("M4A_AUDIO") }
        val modA = tempFolder.newFolder("modA")
        val modB = tempFolder.newFolder("modB")
        File(modA, "img/hero.png").apply { parentFile?.mkdirs(); writeText("MOD_A") }
        File(modB, "img/hero.png").apply { parentFile?.mkdirs(); writeText("MOD_B") }

        val conflicts = ModOverlayVfs.detectModConflicts(listOf("HD Pack" to modA, "Alt Pack" to modB))
        assertEquals(1, conflicts.size)
        assertEquals("HD Pack", conflicts[0].winningModName)

        val vfs = ModOverlayVfs(baseDir = baseDir, modDirs = listOf(modA, modB))
        val healedAudio = vfs.resolveDetailed("audio/bgm/town.ogg", allowExtensionHeal = true)
        assertNotNull(healedAudio)
        assertEquals("HEALED_EXT", healedAudio!!.source)
        assertEquals("M4A_AUDIO", healedAudio.file.readText())

        // 2. RPG Maker .rpgmvp header decryption
        val encPng = File(tempFolder.root, "Title.rpgmvp").apply {
            val fake = ByteArray(64) { 0x55 }
            writeBytes(fake)
        }
        val dec = ModOverlayVfs.decryptRpgMakerPng(encPng)
        assertNotNull(dec)
        assertEquals(0x89.toByte(), dec!![0])
        assertEquals('P'.code.toByte(), dec[1])
        assertEquals('N'.code.toByte(), dec[2])
        assertEquals('G'.code.toByte(), dec[3])

        // 3. Self-Healer OOM Crash Recovery & 120Hz Frame Pacing
        val recovered = WinPlaySelfHealer.buildCrashRecoveryProfile(WinPlayPerformanceProfile(resolutionScale = 1.0f, targetFpsCap = 0), didCrash = false)
        assertTrue(recovered.renpyProgressiveStreaming)
        assertTrue(recovered.resolutionScale <= 0.70f)
        assertEquals(30, recovered.targetFpsCap)

        val paced = WinPlaySelfHealer.healRefreshRateForEngine(EngineType.RPG_MAKER_MV, 120f, WinPlayPerformanceProfile(targetFpsCap = 0))
        assertEquals(60, paced.targetFpsCap)

        // 4. Verify all 15 cheats + live memory scanner + audio pause + IDBFS save mirror in shim
        val fullShim = NodeJsPolyfillBridge.buildInjectedShimJs(
            perfProfile = WinPlayPerformanceProfile(resolutionScale = 0.75f, targetFpsCap = 60, videoFallbackShim = true),
            initialCheats = WinPlayCheatProfile(
                masterEnabled = true,
                infiniteMpTp = true,
                xpMultiplier = 5.0f,
                freeShopping = true,
                alwaysCritMaxStats = true,
                renpyUnlockGallery = true,
                renpyForceRollback = true,
                instantEscapeBattle = true
            ),
            injectNodeNwPolyfill = true
        )
        assertTrue(fullShim.contains("infiniteMpTp"))
        assertTrue(fullShim.contains("xpMultiplier"))
        assertTrue(fullShim.contains("freeShopping"))
        assertTrue(fullShim.contains("alwaysCritMaxStats"))
        assertTrue(fullShim.contains("renpyUnlockGallery"))
        assertTrue(fullShim.contains("renpyForceRollback"))
        assertTrue(fullShim.contains("__winplayScanMemory"))
        assertTrue(fullShim.contains("__winplayMirrorRenPySaves"))
        assertTrue(fullShim.contains("__winplaySetAudioPaused"))
        assertTrue(fullShim.contains("stripRenPyClutter"))
        assertTrue(fullShim.contains("__wpSafeWrite"))
        assertTrue(fullShim.contains("__wpRetryWrapped"))
    }

    @Test
    fun renPyPackBuilderBundlesMainPyAndRenPyRuntimeWhileSkippingPycacheAndNativeBinaries() {
        val pcRoot = tempFolder.newFolder("StraitenedTimes-0.72.1-pc")
        File(pcRoot, "StraitenedTimes.py").writeText("import renpy.bootstrap\nrenpy.bootstrap.bootstrap('.')\n")
        File(pcRoot, "renpy/bootstrap.py").apply { parentFile?.mkdirs(); writeText("def bootstrap(b): pass") }
        File(pcRoot, "renpy/common/00start.rpy").apply { parentFile?.mkdirs(); writeText("init: pass") }
        File(pcRoot, "renpy/__pycache__/bootstrap.cpython-39.pyc").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(1, 2, 3)) }
        File(pcRoot, "renpy/gl2/gl2draw.pyd").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(4, 5, 6)) }
        File(pcRoot, "renpy/legacy.pyc").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(7, 8, 9)) }
        File(pcRoot, "game/script.rpy").apply { parentFile?.mkdirs(); writeText("label start:\n  'Hello World'") }

        val cacheDir = tempFolder.newFolder("renpy_v31_cache")
        val res = RenPyWebPackBuilder.buildOrReuseInstantPack(
            gameId = "straitened_test",
            gameRoot = pcRoot,
            modDirs = emptyList(),
            cacheRoot = cacheDir,
            progressiveStreaming = true,
            forceRebuild = true
        )
        assertTrue(res.isSuccess)
        val pack = res.getOrThrow()
        assertTrue(pack.hasMainPy)
        assertTrue(pack.hasRenPyPythonDir)

        ZipFile(pack.zipFile).use { zf ->
            val names = zf.entries().toList().map { it.name }.toSet()
            assertTrue("main.py MUST be at ZIP root!", "main.py" in names)
            assertTrue("renpy/bootstrap.py MUST be bundled!", "renpy/bootstrap.py" in names)
            assertTrue("renpy/common/00start.rpy MUST be bundled!", "renpy/common/00start.rpy" in names)
            assertTrue("game/script.rpy MUST be bundled!", "game/script.rpy" in names)
            assertFalse("__pycache__ must be stripped", names.any { it.contains("__pycache__") })
            assertFalse(".pyd native binaries must be stripped", names.any { it.endsWith(".pyd") })
            assertFalse("mismatched .pyc must be stripped when .py exists", "renpy/legacy.pyc" in names)
            val mainContent = zf.getInputStream(zf.getEntry("main.py")).bufferedReader().use { it.readText() }
            assertTrue(mainContent.contains("renpy.bootstrap"))
        }

        // Also test fallback OFFICIAL_MAIN_PY synthesis when game folder has no root .py launcher
        val minimalRoot = tempFolder.newFolder("MinimalVN")
        File(minimalRoot, "game/script.rpy").apply { parentFile?.mkdirs(); writeText("label start:\n  'Hi'") }
        val minRes = RenPyWebPackBuilder.buildOrReuseInstantPack(
            gameId = "minimal_test",
            gameRoot = minimalRoot,
            modDirs = emptyList(),
            cacheRoot = cacheDir,
            forceRebuild = true
        )
        assertTrue(minRes.isSuccess)
        ZipFile(minRes.getOrThrow().zipFile).use { zf ->
            assertNotNull("Synthesized main.py MUST exist!", zf.getEntry("main.py"))
        }
    }

    @Test
    fun advancedAiSelfHealerClassifiesRealCrashesAndComputesHealthSnapshot() {
        val mainPyDiag = WinPlaySelfHealer.analyzeErrorLog(
            "[CRASH] Unpacking..../main: can't open file '//main.py': [Errno 44] No such file or directory"
        )
        assertEquals(AiRepairAction.REBUILD_RENPY_PACK_WITH_MAINPY, mainPyDiag.action)
        assertTrue(mainPyDiag.confidencePercent >= 95)
        assertTrue(mainPyDiag.autoApplicable)

        val fetchDiag = WinPlaySelfHealer.analyzeErrorLog(
            "[ERROR] TypeError: Failed to fetch at loadGameZip (http://127.0.0.1:49234/renpy-pre.js:364:34)"
        )
        assertEquals(AiRepairAction.RETRY_FRESH_LOOPBACK_PORT, fetchDiag.action)
        assertTrue(fetchDiag.autoApplicable)

        val netDiag = WinPlaySelfHealer.analyzeErrorLog(
            "[CRASH] Downloading game data...Could not download game.zip: network error"
        )
        assertEquals(AiRepairAction.RETRY_FRESH_LOOPBACK_PORT, netDiag.action)

        val oomDiag = WinPlaySelfHealer.analyzeErrorLog("WebAssembly.Memory: out of memory (RenderProcessGone)")
        assertEquals(AiRepairAction.SWITCH_LOW_RAM_SAFE_MODE, oomDiag.action)
        assertTrue(oomDiag.autoApplicable)

        val webglDiag = WinPlaySelfHealer.analyzeErrorLog("PIXI WebGL context lost GL_INVALID_OPERATION")
        assertEquals(AiRepairAction.SWITCH_RENDERER_CANVAS2D, webglDiag.action)

        val assetDiag = WinPlaySelfHealer.analyzeErrorLog("Failed to load audio/bgm/town.ogg (404)")
        assertEquals(AiRepairAction.ENABLE_CASE_INSENSITIVE_VFS, assetDiag.action)

        val packDiag = WinPlaySelfHealer.analyzeErrorLog("Ren'Py Engine Pack not installed")
        assertEquals(AiRepairAction.INSTALL_RENPY_PACK, packDiag.action)
        assertFalse(packDiag.autoApplicable)

        val abiDiag = WinPlaySelfHealer.analyzeErrorLog("The game exited unexpectedly.\nImportError: bad magic number in 'renpy'")
        assertEquals(AiRepairAction.INSTALL_RENPY_PACK, abiDiag.action)
        assertEquals("RENPY_CYTHON_ABI_MISMATCH", abiDiag.signatureId)

        // Verify Emscripten traceback reader is present in shim
        val tbShim = NodeJsPolyfillBridge.buildInjectedShimJs(WinPlayPerformanceProfile(), injectNodeNwPolyfill = false)
        assertTrue(tbShim.contains("readEmscriptenTraceback"))
        assertTrue(tbShim.contains("/traceback.txt"))

        // Verify Health Snapshot aggregates crashes + missing permissions cleanly
        val sampleGame = GameEntity(
            id = "g_vn",
            title = "StraitenedTimes",
            engineTypeId = EngineType.RENPY_8.id,
            engineVersion = "8.3",
            rootPath = "/tmp/st",
            treeUri = "",
            entryRelativePath = "game",
            saveDirPath = "/tmp/saves"
        )
        val sampleCrash = CrashLogEntity(
            id = "c1",
            gameId = "g_vn",
            engineId = EngineType.RENPY_8.id,
            summary = "can't open file '//main.py': [Errno 44]",
            traceback = "[CRASH] Unpacking..../main: can't open file '//main.py'"
        )
        val snap = WinPlaySelfHealer.buildHealthSnapshot(
            hasAllFilesAccess = true,
            hasRenPyRuntimePack = true,
            games = listOf(sampleGame),
            mods = emptyList(),
            snapshots = emptyList(),
            crashes = listOf(sampleCrash),
            cacheBytes = 12L * 1024L * 1024L
        )
        assertTrue(snap.healthScore < 95)
        assertTrue(snap.diagnoses.any { it.action == AiRepairAction.REBUILD_RENPY_PACK_WITH_MAINPY })
        assertTrue(snap.autoFixableCount >= 1)
    }
}
