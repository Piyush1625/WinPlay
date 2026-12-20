package com.winplay.core

import com.winplay.core.audit.AuditFinding
import com.winplay.core.audit.AuditReport
import com.winplay.core.audit.AuditSeverity
import com.winplay.core.audit.WinPlayBugAuditor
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
}
