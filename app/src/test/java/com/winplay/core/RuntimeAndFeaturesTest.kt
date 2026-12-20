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
import com.winplay.core.runtime.RpaVirtualReader
import com.winplay.core.saves.RpgSaveEditor
import com.winplay.core.saves.SaveBackupManager
import com.winplay.core.scanner.EngineType
import com.winplay.core.scanner.ExecutionTrack
import com.winplay.sdk.WinPlayCheatProfile
import com.winplay.sdk.WinPlayGamepadProfile
import com.winplay.sdk.WinPlayPerformanceProfile
import com.winplay.sdk.WinPlayTouchLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.zip.DeflaterOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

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

        val modHigh = tempFolder.newFolder("mod_high")
        File(modHigh, "www/img/pictures/hero.png").apply {
            parentFile?.mkdirs()
            writeText("HIGH_MOD_HERO")
        }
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

        val resolvedHero = vfs.resolve("IMG/Pictures/HERO.PNG")
        assertNotNull(resolvedHero)
        assertEquals("HIGH_MOD_HERO", resolvedHero!!.readText())
        assertEquals("BASE_HERO", baseImg.readText())
        assertEquals("LOW_MOD_SWORD", vfs.resolve("img/pictures/SWORD.png")?.readText())
        assertEquals("BASE_ACTORS", vfs.resolve("DATA/Actors.JSON")?.readText())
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

        assertTrue(processor.processAxes(0.12f, -0.18f, 0f, 0f).isEmpty())

        val pressEvents = processor.processAxes(0.85f, 0.05f, 0f, 0f)
        assertEquals(1, pressEvents.size)
        assertEquals("ArrowRight", pressEvents[0].domKey)
        assertEquals(39, pressEvents[0].legacyKeyCode)
        assertTrue(pressEvents[0].isDown)

        assertTrue(processor.processAxes(0.90f, 0.02f, 0f, 0f).isEmpty())

        val releaseEvents = processor.processAxes(0.05f, 0f, 0f, 0f)
        assertEquals(1, releaseEvents.size)
        assertEquals("ArrowRight", releaseEvents[0].domKey)
        assertFalse(releaseEvents[0].isDown)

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

        val manifest = PluginHubRepository.EMBEDDED_DIRECT_MANIFEST
        assertTrue(manifest.plugins.size >= 8)
        assertTrue(manifest.plugins.all { it.apkUrl.startsWith("https://") })
        assertTrue(manifest.plugins.any { it.packageType == "RUNTIME_PACK" })
        assertTrue(manifest.plugins.any { it.packageType == "APK_PLUGIN" })
    }

    @Test
    fun renPyPackBuilderIsConcurrencySafeAndPreventsTmpZipDisappearance() {
        val gameRoot = tempFolder.newFolder("concurrent_vn")
        File(gameRoot, "game/script.rpy").apply { parentFile?.mkdirs(); writeText("label start:\n  'Hi'") }
        File(gameRoot, "renpy/bootstrap.py").apply { parentFile?.mkdirs(); writeText("def bootstrap(b): pass") }
        val cacheDir = tempFolder.newFolder("concurrent_packs")

        val pool = Executors.newFixedThreadPool(4)
        try {
            val tasks = (1..4).map {
                Callable {
                    RenPyWebPackBuilder.buildOrReuseInstantPack(
                        gameId = "same-uuid-race-test",
                        gameRoot = gameRoot,
                        modDirs = emptyList(),
                        cacheRoot = cacheDir,
                        forceRebuild = true
                    )
                }
            }
            val results = pool.invokeAll(tasks).map { it.get() }
            results.forEach { res ->
                assertTrue("Concurrent pack must never fail: ${res.exceptionOrNull()}", res.isSuccess)
                assertTrue(res.getOrThrow().zipFile.isFile)
            }
        } finally {
            pool.shutdownNow()
        }
    }

    @Test
    fun renPyPackBuilderProtectsWasmRuntimeByDefaultAndAllowsOptInBundling() {
        val pcRoot = tempFolder.newFolder("StraitenedTimes-pc")
        File(pcRoot, "StraitenedTimes.py").writeText("import renpy.bootstrap\nrenpy.bootstrap.bootstrap('.')\n")
        File(pcRoot, "renpy/bootstrap.py").apply { parentFile?.mkdirs(); writeText("def bootstrap(b): pass") }
        File(pcRoot, "renpy/gl2/gl2draw.pyd").apply { parentFile?.mkdirs(); writeBytes(byteArrayOf(4, 5, 6)) }
        File(pcRoot, "game/script.rpy").apply { parentFile?.mkdirs(); writeText("label start:\n  'Hello'") }

        val cacheDir = tempFolder.newFolder("renpy_v40_cache")

        val safeRes = RenPyWebPackBuilder.buildOrReuseInstantPack(
            gameId = "safe_wasm_test",
            gameRoot = pcRoot,
            modDirs = emptyList(),
            cacheRoot = cacheDir,
            forceRebuild = true
        )
        assertTrue(safeRes.isSuccess)
        assertFalse(safeRes.getOrThrow().hasRenPyPythonDir)
        ZipFile(safeRes.getOrThrow().zipFile).use { zf ->
            val names = zf.entries().toList().map { it.name }.toSet()
            assertTrue("main.py" in names)
            assertTrue("game/script.rpy" in names)
            assertFalse("PC renpy/ must not shadow WASM runtime by default", "renpy/bootstrap.py" in names)
        }

        val legacyRes = RenPyWebPackBuilder.buildOrReuseInstantPack(
            gameId = "legacy_optin_test",
            gameRoot = pcRoot,
            modDirs = emptyList(),
            cacheRoot = cacheDir,
            forceRebuild = true,
            bundleGameRenPyDir = true
        )
        assertTrue(legacyRes.isSuccess)
        assertTrue(legacyRes.getOrThrow().hasRenPyPythonDir)
        ZipFile(legacyRes.getOrThrow().zipFile).use { zf ->
            val names = zf.entries().toList().map { it.name }.toSet()
            assertTrue("renpy/bootstrap.py" in names)
            assertFalse(names.any { it.endsWith(".pyd") })
        }
    }

    @Test
    fun localGameServerStreamsLargeAssetsAndSupportsRpa206ByteRangesAndSafeSwStub() {
        val gameRoot = tempFolder.newFolder("rpa_range_vn")
        val gameDir = File(gameRoot, "game").apply { mkdirs() }
        val runtimePack = tempFolder.newFolder("rpa_range_rt")
        File(runtimePack, "index.html").writeText(
            """
            <!doctype html>
            <html>
              <head></head>
              <body>
                <div id="statusDiv"></div>
                <script>navigator.serviceWorker.register('./service-worker.js').then(() => console.log('ok'));</script>
              </body>
            </html>
            """.trimIndent()
        )

        val pngBytes = ByteArray(20 * 1024)
        val pngSig = byteArrayOf(
            0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A,
            0x00, 0x00, 0x00, 0x0D, 0x49, 0x48, 0x44, 0x52
        )
        System.arraycopy(pngSig, 0, pngBytes, 0, 16)
        ByteBuffer.wrap(pngBytes, 16, 4).order(ByteOrder.BIG_ENDIAN).putInt(1280)
        ByteBuffer.wrap(pngBytes, 20, 4).order(ByteOrder.BIG_ENDIAN).putInt(720)
        for (i in 24 until pngBytes.size) pngBytes[i] = (i and 0xFF).toByte()

        val rpaFile = File(gameDir, "archive.rpa")
        val key = 0x12345678L
        val headerPlaceholder = "RPA-3.0 0000000000000000 12345678\n".toByteArray(Charsets.US_ASCII)
        val pngOffset = headerPlaceholder.size.toLong()
        val indexOffset = pngOffset + pngBytes.size.toLong()

        val pkl = ByteArrayOutputStream().apply {
            write(0x80); write(2); write(0x7D); write(0x28)
            val nb = "images/hero.png".toByteArray(Charsets.UTF_8)
            write(0x8C); write(nb.size); write(nb)
            write(0x5D)
            val xOff = (pngOffset xor key).toInt()
            val xLen = (pngBytes.size.toLong() xor key).toInt()
            write(0x4A); write(xOff and 0xFF); write((xOff ushr 8) and 0xFF); write((xOff ushr 16) and 0xFF); write((xOff ushr 24) and 0xFF)
            write(0x4A); write(xLen and 0xFF); write((xLen ushr 8) and 0xFF); write((xLen ushr 16) and 0xFF); write((xLen ushr 24) and 0xFF)
            write(0x43); write(0)
            write(0x87); write(0x61); write(0x75); write(0x2E)
        }.toByteArray()

        val compressedIndex = ByteArrayOutputStream().also { baos ->
            DeflaterOutputStream(baos).use { it.write(pkl) }
        }.toByteArray()

        val realHeader = String.format(java.util.Locale.US, "RPA-3.0 %016x %08x\n", indexOffset, key).toByteArray(Charsets.US_ASCII)
        FileOutputStream(rpaFile).use { fos ->
            fos.write(realHeader)
            fos.write(pngBytes)
            fos.write(compressedIndex)
        }

        val reader = RpaVirtualReader.mountFromGameDir(gameDir)
        assertNotNull(reader)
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
        val launchUrl = server.start()
        try {
            val htmlConn = URL(launchUrl).openConnection() as HttpURLConnection
            assertEquals(200, htmlConn.responseCode)
            val html = htmlConn.inputStream.bufferedReader().use { it.readText() }
            assertTrue(html.contains("Promise.resolve({unregister:"))
            assertFalse(html.contains("#statusDiv { display: none"))
            assertFalse(html.contains("navigator.serviceWorker.register("))
            htmlConn.disconnect()

            val rangeConn = (URL("${server.baseUrl}/game/images/hero.png").openConnection() as HttpURLConnection).apply {
                setRequestProperty("Range", "bytes=100-1123")
            }
            assertEquals(206, rangeConn.responseCode)
            assertEquals("1024", rangeConn.getHeaderField("Content-Length"))
            assertEquals("bytes 100-1123/${pngBytes.size}", rangeConn.getHeaderField("Content-Range"))
            val slice = rangeConn.inputStream.use { it.readBytes() }
            assertEquals(1024, slice.size)
            assertTrue(pngBytes.copyOfRange(100, 1124).contentEquals(slice))
            rangeConn.disconnect()
        } finally {
            server.stop()
        }
    }

    @Test
    fun rpgSaveEditorDecodesAndPatchesMvAndMzSavesWithBackup() {
        val sampleJson = """{"party":{"_gold":250},"player":{"_mapId":7}}"""

        val mvFile = File(tempFolder.root, "file1.rpgsave")
        mvFile.writeText(RpgSaveEditor.compressToBase64(sampleJson), Charsets.UTF_8)
        val mvInfo = RpgSaveEditor.inspectSaveFile(mvFile).getOrThrow()
        assertEquals("MV_LZSTRING", mvInfo.format)
        assertEquals(250L, mvInfo.gold)
        assertEquals(7, mvInfo.mapId)

        val mvPatched = RpgSaveEditor.patchGoldSafely(mvFile, 777_777L).getOrThrow()
        assertEquals(777_777L, mvPatched.gold)
        assertTrue(File(tempFolder.root, "file1.rpgsave.bak").isFile)

        val mzFile = File(tempFolder.root, "file1.rmmzsave")
        mzFile.writeBytes(RpgSaveEditor.compressZlib(sampleJson))
        val mzInfo = RpgSaveEditor.inspectSaveFile(mzFile).getOrThrow()
        assertEquals("MZ_ZLIB", mzInfo.format)
        assertEquals(250L, mzInfo.gold)

        val mzPatched = RpgSaveEditor.patchGoldSafely(mzFile, 500_000L).getOrThrow()
        assertEquals(500_000L, mzPatched.gold)
        assertTrue(File(tempFolder.root, "file1.rmmzsave.bak").isFile)
    }

    @Test
    fun bugAuditorScoringTouchPresetsAndShimVerificationWork() {
        val findings = listOf(
            AuditFinding("1", "Storage", "All Files", "OK", AuditSeverity.PASS),
            AuditFinding("2", "Ren'Py", "Missing Pack", "Install pack", AuditSeverity.BUG),
            AuditFinding("3", "Mods", "Missing Mod", "Disable mod", AuditSeverity.WARNING)
        )
        val score = WinPlayBugAuditor.computeHealthScore(findings)
        assertEquals(75, score)
        val report = AuditReport(scorePercent = score, findings = findings)
        assertEquals(1, report.bugCount)
        assertTrue(report.toPlainTextReport().contains("[BUG]"))

        val shim = NodeJsPolyfillBridge.buildInjectedShimJs(
            perfProfile = WinPlayPerformanceProfile(resolutionScale = 0.75f, targetFpsCap = 60, videoFallbackShim = true),
            initialCheats = WinPlayCheatProfile(masterEnabled = true, infiniteMpTp = true, xpMultiplier = 5.0f),
            injectNodeNwPolyfill = true
        )
        assertTrue(shim.contains("__winplayMirrorWebSaves"))
        assertTrue(shim.contains("__winplayMirrorRenPySaves"))
        assertTrue(shim.contains("__winplayScanMemory"))
        assertFalse("Self-heal hook must be removed", shim.contains("reportSelfHeal"))

        val vnLayout = WinPlayTouchLayout.visualNovelMinimal()
        assertTrue(vnLayout.controls.none { it.isDpad })
    }

    @Test
    fun dualTrackEngineMetadataAndSerialCodesMatchV5Blueprint() {
        assertEquals(11, EngineType.entries.size)
        EngineType.entries.forEach { engine ->
            assertTrue("Serial code must not be blank for ${engine.name}", engine.serialCode.isNotBlank())
            assertTrue("Short badge must not be blank for ${engine.name}", engine.shortBadge.isNotBlank())
        }
        assertEquals(ExecutionTrack.TRACK_A_WEB, EngineType.RPG_MAKER_MZ.track)
        assertEquals(ExecutionTrack.TRACK_A_WEB, EngineType.RPG_MAKER_MV.track)
        assertEquals(ExecutionTrack.TRACK_A_WEB, EngineType.HTML5_WEB.track)
        assertEquals(ExecutionTrack.TRACK_A_WEB, EngineType.FLASH_SWF.track)

        assertEquals(ExecutionTrack.TRACK_B_NATIVE, EngineType.RENPY_8.track)
        assertEquals(ExecutionTrack.TRACK_B_NATIVE, EngineType.RENPY_7.track)
        assertEquals(ExecutionTrack.TRACK_B_NATIVE, EngineType.RPG_MAKER_RGSS.track)
        assertEquals(ExecutionTrack.TRACK_B_NATIVE, EngineType.RPG_MAKER_2K3.track)
        assertEquals(ExecutionTrack.TRACK_B_NATIVE, EngineType.GODOT_4.track)
        assertEquals(ExecutionTrack.TRACK_B_NATIVE, EngineType.GODOT_3.track)

        assertEquals(ExecutionTrack.WINDOWS_CONTAINER, EngineType.WINDOWS_EXE.track)
        assertEquals("RPY8", EngineType.RENPY_8.serialCode)
        assertEquals("RMMZ", EngineType.RPG_MAKER_MZ.serialCode)
        assertEquals("RGSS", EngineType.RPG_MAKER_RGSS.serialCode)
        assertEquals("GDT4", EngineType.GODOT_4.serialCode)
        assertEquals("WIN", EngineType.WINDOWS_EXE.serialCode)
    }

    @Test
    fun nativePluginModelPrioritizesNativeApkOverWebAssemblyFallback() {
        val webPack = InstalledPluginInfo(
            packageName = "winplay.runtime.renpy_8",
            activityClassName = "",
            engineId = "renpy_8",
            displayName = "Ren'Py 8.3 Web Pack",
            apiVersion = 1,
            supportedVersions = listOf("8.3", "*"),
            versionName = "8.3.7",
            versionCode = 837,
            isInAppRuntimePack = true,
            isCompanionStandaloneApp = false
        )
        val companionNative = InstalledPluginInfo(
            packageName = "org.renpy.android",
            activityClassName = "",
            engineId = "renpy_8",
            displayName = "Ren'Py 8.6 Native ARM64",
            apiVersion = 1,
            supportedVersions = listOf("8.6", "8.3", "*"),
            versionName = "8.6.1",
            versionCode = 861,
            isInAppRuntimePack = false,
            isCompanionStandaloneApp = true
        )
        val sdkNative = InstalledPluginInfo(
            packageName = "com.winplay.plugin.renpy8",
            activityClassName = ".RenPyNativeActivity",
            engineId = "renpy_8",
            displayName = "WinPlay SDK Ren'Py Native",
            apiVersion = 1,
            supportedVersions = listOf("8.3", "*"),
            versionName = "8.3.7",
            versionCode = 837,
            isInAppRuntimePack = false,
            isCompanionStandaloneApp = false
        )

        val pickedWithCompanion = PluginVersionMatcher.findBestInstalled(
            installed = listOf(webPack, companionNative),
            requiredEngineId = "renpy_8",
            detectedVersion = "renpy-8.3"
        )
        assertEquals("org.renpy.android", pickedWithCompanion?.packageName)

        val pickedWithSdk = PluginVersionMatcher.findBestInstalled(
            installed = listOf(webPack, companionNative, sdkNative),
            requiredEngineId = "renpy_8",
            detectedVersion = "renpy-8.3"
        )
        assertEquals("com.winplay.plugin.renpy8", pickedWithSdk?.packageName)

        val catalog = PluginHubRepository.EMBEDDED_DIRECT_MANIFEST.plugins
        val recommended = PluginVersionMatcher.findBestCatalogEntry(catalog, "renpy_8", "renpy-8.3")
        assertNotNull(recommended)
        assertEquals("APK_PLUGIN", recommended!!.packageType)
        assertEquals("winplay-apk-renpy-native", recommended.id)
    }
}
