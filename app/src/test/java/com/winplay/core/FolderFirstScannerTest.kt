package com.winplay.core

import com.winplay.core.scanner.EngineType
import com.winplay.core.scanner.FolderFirstScanner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class FolderFirstScannerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun detectsRpgMakerMzWithoutExe() {
        val dir = tempFolder.newFolder("AstralBladeMZ")
        File(dir, "index.html").writeText("<html><head></head><body></body></html>")
        File(dir, "js").apply { mkdirs(); File(this, "rmmz_core.js").writeText("// mz") }
        File(dir, "data").apply { mkdirs(); File(this, "System.json").writeText("""{"gameTitle":"Astral Blade MZ"}""") }

        val sig = FolderFirstScanner.scanDirectory(dir)
        assertNotNull(sig)
        assertEquals(EngineType.RPG_MAKER_MZ, sig!!.engineType)
        assertEquals("Astral Blade MZ", sig.title)
        assertEquals("index.html", sig.entryRelativePath)
    }

    @Test
    fun detectsRpgMakerMvInsideWwwLayout() {
        val dir = tempFolder.newFolder("DungeonMV")
        val www = File(dir, "www").apply { mkdirs() }
        File(www, "index.html").writeText("<html></html>")
        File(www, "js").apply { mkdirs(); File(this, "rpg_core.js").writeText("// mv") }
        File(www, "data").apply { mkdirs(); File(this, "System.json").writeText("""{"gameTitle":"Dungeon Quest MV"}""") }

        val sig = FolderFirstScanner.scanDirectory(dir)
        assertNotNull(sig)
        assertEquals(EngineType.RPG_MAKER_MV, sig!!.engineType)
        assertEquals("Dungeon Quest MV", sig.title)
        assertEquals("www/index.html", sig.entryRelativePath)
    }

    @Test
    fun detectsRenPy8AndParsesExactVersionTuple() {
        val dir = tempFolder.newFolder("StarlightVN")
        File(dir, "game").apply {
            mkdirs()
            File(this, "script.rpy").writeText("label start:\n  'Hello'")
            File(this, "options.rpy").writeText("""define config.name = _("Starlight Memories")""")
        }
        File(dir, "renpy").apply {
            mkdirs()
            File(this, "__init__.py").writeText("version_tuple = VersionTuple(8, 3, 2, 24082101)")
        }

        val sig = FolderFirstScanner.scanDirectory(dir)
        assertNotNull(sig)
        assertEquals(EngineType.RENPY_8, sig!!.engineType)
        assertEquals("renpy-8.3.2", sig.engineVersion)
        assertEquals("Starlight Memories", sig.title)
    }

    @Test
    fun detectsRenPy7LegacyVersion() {
        val dir = tempFolder.newFolder("ClassicVN7")
        File(dir, "game").apply { mkdirs(); File(this, "archive.rpa").writeBytes(ByteArray(32)) }
        File(dir, "renpy").apply {
            mkdirs()
            File(this, "vc_version.py").writeText("""version = "7.7.1"""")
        }

        val sig = FolderFirstScanner.scanDirectory(dir)
        assertNotNull(sig)
        assertEquals(EngineType.RENPY_7, sig!!.engineType)
        assertEquals("renpy-7.7.1", sig.engineVersion)
    }

    @Test
    fun detectsRpgMakerVxAceRgss() {
        val dir = tempFolder.newFolder("AceProject")
        File(dir, "Game.ini").writeText("[Game]\nLibrary=System\\RGSS301.dll\nTitle=Crimson Knight Ace\n")
        File(dir, "Data").apply { mkdirs(); File(this, "Scripts.rvdata2").writeBytes(byteArrayOf(1, 2, 3)) }

        val sig = FolderFirstScanner.scanDirectory(dir)
        assertNotNull(sig)
        assertEquals(EngineType.RPG_MAKER_RGSS, sig!!.engineType)
        assertEquals("rmvxace", sig.engineVersion)
        assertEquals("Crimson Knight Ace", sig.title)
    }

    @Test
    fun detectsRpgMaker2003EasyRpg() {
        val dir = tempFolder.newFolder("Retro2k3")
        File(dir, "RPG_RT.ldb").writeBytes(ByteArray(16))
        File(dir, "RPG_RT.lmt").writeBytes(ByteArray(16))
        File(dir, "RPG_RT.ini").writeText("[RPG_RT]\nGameTitle=Pixel Odyssey 2003\n")

        val sig = FolderFirstScanner.scanDirectory(dir)
        assertNotNull(sig)
        assertEquals(EngineType.RPG_MAKER_2K3, sig!!.engineType)
        assertEquals("Pixel Odyssey 2003", sig.title)
    }

    @Test
    fun detectsGodot4BinaryPckHeaderAndGodot3Project() {
        val dir4 = tempFolder.newFolder("Godot4Pack")
        val pck = File(dir4, "game.pck")
        val buf = ByteBuffer.allocate(24).order(ByteOrder.LITTLE_ENDIAN)
        buf.put("GDPC".toByteArray(Charsets.US_ASCII))
        buf.putInt(2) // pack format
        buf.putInt(4) // major
        buf.putInt(2) // minor
        buf.putInt(1) // patch
        pck.writeBytes(buf.array())

        val sig4 = FolderFirstScanner.scanDirectory(dir4)
        assertNotNull(sig4)
        assertEquals(EngineType.GODOT_4, sig4!!.engineType)
        assertEquals("godot-4.2.1", sig4.engineVersion)

        val dir3 = tempFolder.newFolder("Godot3Proj")
        File(dir3, "project.godot").writeText("config_version=4\n[application]\nconfig/name=\"Retro Platformer\"")
        val sig3 = FolderFirstScanner.scanDirectory(dir3)
        assertNotNull(sig3)
        assertEquals(EngineType.GODOT_3, sig3!!.engineType)
        assertEquals("Retro Platformer", sig3.title)
    }

    @Test
    fun detectsFlashSwfAndHtml5WebGlAndWindowsPe() {
        // Flash SWF (CWS v14)
        val flashDir = tempFolder.newFolder("FlashArena")
        File(flashDir, "ArenaBattle.swf").writeBytes(byteArrayOf('C'.code.toByte(), 'W'.code.toByte(), 'S'.code.toByte(), 14, 0, 0, 0, 0))
        val flashSig = FolderFirstScanner.scanDirectory(flashDir)
        assertNotNull(flashSig)
        assertEquals(EngineType.FLASH_SWF, flashSig!!.engineType)
        assertEquals("swf-14", flashSig.engineVersion)

        // Unity WebGL
        val webglDir = tempFolder.newFolder("UnityWebGL")
        File(webglDir, "index.html").writeText("<html><head><title>Orbital Drift</title></head></html>")
        File(webglDir, "Build").apply { mkdirs(); File(this, "game.wasm.br").writeBytes(ByteArray(8)) }
        val webglSig = FolderFirstScanner.scanDirectory(webglDir)
        assertNotNull(webglSig)
        assertEquals(EngineType.HTML5_WEB, webglSig!!.engineType)
        assertEquals("Unity WebGL", webglSig.subRuntimeHint)
        assertEquals("Orbital Drift", webglSig.title)

        // Windows PE .exe (Unity)
        val winDir = tempFolder.newFolder("HollowUnity")
        val exeBytes = ByteArray(128).apply { this[0] = 'M'.code.toByte(); this[1] = 'Z'.code.toByte() }
        File(winDir, "HollowKnight.exe").writeBytes(exeBytes)
        File(winDir, "UnityPlayer.dll").writeBytes(ByteArray(16))
        val winSig = FolderFirstScanner.scanDirectory(winDir)
        assertNotNull(winSig)
        assertEquals(EngineType.WINDOWS_EXE, winSig!!.engineType)
        assertEquals("Unity (Windows)", winSig.subRuntimeHint)
    }

    @Test
    fun extractsZipGameAndBlocksZipSlipTraversal() {
        val targetRoot = tempFolder.newFolder("ExtractedGames")

        // Valid nested Twine HTML5 ZIP
        val validZip = File(tempFolder.root, "twine_game.zip")
        ZipOutputStream(FileOutputStream(validZip)).use { zos ->
            zos.putNextEntry(ZipEntry("MyStory/index.html"))
            zos.write("<html><head><title>Neon Twine</title></head><body><tw-storydata></tw-storydata></body></html>".toByteArray())
            zos.closeEntry()
        }
        val extracted = FolderFirstScanner.extractZipAndScan(validZip, targetRoot)
        assertNotNull(extracted)
        assertEquals(EngineType.HTML5_WEB, extracted!!.engineType)
        assertEquals("Twine", extracted.subRuntimeHint)
        assertEquals("Neon Twine", extracted.title)

        // Malicious Zip-Slip ZIP
        val evilZip = File(tempFolder.root, "evil.zip")
        ZipOutputStream(FileOutputStream(evilZip)).use { zos ->
            zos.putNextEntry(ZipEntry("../../escaped.txt"))
            zos.write("pwned".toByteArray())
            zos.closeEntry()
        }
        try {
            FolderFirstScanner.extractZipAndScan(evilZip, targetRoot)
            fail("Expected SecurityException for Zip-Slip entry")
        } catch (se: SecurityException) {
            assertTrue(se.message!!.contains("Zip-Slip"))
        }
    }
}
