package com.winplay.sdk

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WinPlayModelsTest {

    @Test
    fun launchRequestJsonRoundTripPreservesAllFields() {
        val original = WinPlayLaunchRequest(
            gameTitle = "Chrono Visual Novel",
            gameDirUri = "content://com.android.externalstorage.documents/tree/primary%3AGames%2FChrono",
            gameDirPath = "/storage/emulated/0/Games/Chrono",
            saveDirUri = "/storage/emulated/0/Android/data/com.winplay.core/files/saves/1",
            saveDirPath = "/storage/emulated/0/Android/data/com.winplay.core/files/saves/1",
            engineVersion = "renpy-8.3.2",
            modPaths = listOf("/storage/emulated/0/Mods/HD_Sprites", "/storage/emulated/0/Mods/Translation"),
            gamepadProfile = WinPlayGamepadProfile.defaultRpgMaker().copy(analogDeadzone = 0.30f),
            touchLayout = WinPlayTouchLayout.defaultLayout().copy(opacity = 0.75f),
            perfProfile = WinPlayPerformanceProfile(orientationMode = "PORTRAIT", enableCoopCoep = false),
            cheatProfile = WinPlayCheatProfile(
                masterEnabled = true,
                moneyCheat = true,
                moneyAmount = 5_000_000L,
                unlimitedLife = true,
                unlimitedGold = true,
                speedMultiplier = 2.0f
            ),
            debugMode = true
        )

        val encoded = WinPlayJson.encodeToString(WinPlayLaunchRequest.serializer(), original)
        val decoded = WinPlayJson.decodeFromString(WinPlayLaunchRequest.serializer(), encoded)

        assertEquals(original, decoded)
        assertEquals(2, decoded.modPaths.size)
        assertTrue(decoded.debugMode)
        assertTrue(decoded.cheatProfile.masterEnabled)
        assertTrue(decoded.cheatProfile.unlimitedLife)
        assertTrue(decoded.cheatProfile.unlimitedGold)
        assertEquals(5_000_000L, decoded.cheatProfile.moneyAmount)
        assertEquals(0.75f, decoded.touchLayout.opacity, 0.0001f)
        assertEquals(0.30f, decoded.gamepadProfile.analogDeadzone, 0.0001f)
        assertEquals("PORTRAIT", decoded.perfProfile.orientationMode)
    }

    @Test
    fun pluginHubManifestDecodesCleanly() {
        val raw = """
            {
              "schemaVersion": 1,
              "updatedAt": "2026-12-20",
              "plugins": [
                {
                  "id": "renpy8",
                  "engineId": "renpy_8",
                  "displayName": "Ren'Py 8.3",
                  "description": "Python 3 runtime",
                  "packageName": "com.winplay.plugin.renpy8",
                  "versionName": "8.3.4",
                  "versionCode": 834,
                  "apiVersion": 1,
                  "supportedEngineVersions": ["8.3", "8.2"],
                  "apkUrl": "https://example.com/renpy8.apk",
                  "sha256": "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
                  "sizeBytes": 35000000
                }
              ]
            }
        """.trimIndent()

        val manifest = WinPlayJson.decodeFromString(WinPlayPluginHubManifest.serializer(), raw)
        assertEquals(1, manifest.schemaVersion)
        assertEquals(1, manifest.plugins.size)
        assertEquals("renpy_8", manifest.plugins.first().engineId)
        assertEquals(listOf("8.3", "8.2"), manifest.plugins.first().supportedEngineVersions)
    }
}
