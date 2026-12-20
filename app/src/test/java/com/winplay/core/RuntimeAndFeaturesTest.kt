package com.winplay.core

import com.winplay.core.plugin.InstalledPluginInfo
import com.winplay.core.plugin.PluginVersionMatcher
import com.winplay.core.plugin.Sha256Verifier
import com.winplay.core.runtime.GamepadEventProcessor
import com.winplay.core.runtime.LocalGameServer
import com.winplay.core.runtime.ModOverlayVfs
import com.winplay.core.saves.SaveBackupManager
import com.winplay.core.scanner.EngineType
import com.winplay.sdk.WinPlayGamepadProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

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
}
