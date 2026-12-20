package com.winplay.core.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Custom Hand-Sculpted Geometric Vector Icon Suite for WinPlay v3.0.
 *
 * Designed with a unified 24x24 grid, precision 1.85dp rounded strokes, and hardware-inspired
 * silhouettes so every navigation tab, Library action, Cheat module, AI Self-Healer control,
 * and Settings row has its own bespoke, cohesive visual identity.
 */
object WinPlayIcons {

    private fun strokeIcon(name: String, block: PathBuilder.() -> Unit): ImageVector =
        ImageVector.Builder(
            name = "WinPlay_$name",
            defaultWidth = 24.dp,
            defaultHeight = 24.dp,
            viewportWidth = 24f,
            viewportHeight = 24f
        ).apply {
            path(
                fill = null,
                stroke = SolidColor(Color.White),
                strokeLineWidth = 1.85f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
                pathBuilder = block
            )
        }.build()

    // ---- Navigation Dock Icons ----

    /** Console Deck / Library Tab */
    val ConsoleHome: ImageVector by lazy {
        strokeIcon("ConsoleHome") {
            // Sleek handheld console frame
            moveTo(5f, 7f); lineTo(19f, 7f)
            quadTo(21.5f, 7f, 21.5f, 9.5f); lineTo(21.5f, 14.5f)
            quadTo(21.5f, 17f, 19f, 17f); lineTo(5f, 17f)
            quadTo(2.5f, 17f, 2.5f, 14.5f); lineTo(2.5f, 9.5f)
            quadTo(2.5f, 7f, 5f, 7f); close()
            // D-pad cross on left
            moveTo(6.5f, 12f); lineTo(9.5f, 12f)
            moveTo(8f, 10.5f); lineTo(8f, 13.5f)
            // Center screen divider
            moveTo(12f, 9.5f); lineTo(12f, 14.5f)
            // Twin action gems on right
            moveTo(15.5f, 11f); lineTo(15.55f, 11f)
            moveTo(18f, 13f); lineTo(18.05f, 13f)
        }
    }

    /** Modular Engine Core / Engines Tab */
    val EngineHub: ImageVector by lazy {
        strokeIcon("EngineHub") {
            // Hexagonal core chassis
            moveTo(12f, 2.5f); lineTo(20f, 7f); lineTo(20f, 17f)
            lineTo(12f, 21.5f); lineTo(4f, 17f); lineTo(4f, 7f); close()
            // Inner turbine diamond
            moveTo(12f, 7.5f); lineTo(16f, 12f); lineTo(12f, 16.5f); lineTo(8f, 12f); close()
            // Core pulse dot
            moveTo(12f, 11.9f); lineTo(12.05f, 12f)
        }
    }

    /** Tactical Trainer Bolt / Cheats Tab */
    val TrainerBolt: ImageVector by lazy {
        strokeIcon("TrainerBolt") {
            moveTo(13.5f, 2.5f); lineTo(5.5f, 13f); lineTo(11.5f, 13f)
            lineTo(10.5f, 21.5f); lineTo(18.5f, 11f); lineTo(12.5f, 11f); close()
        }
    }

    /** Encrypted Save & Mod Vault / Vault Tab */
    val SaveVault: ImageVector by lazy {
        strokeIcon("SaveVault") {
            moveTo(4f, 5f); lineTo(20f, 5f); quadTo(21f, 5f, 21f, 6.5f)
            lineTo(21f, 18.5f); quadTo(21f, 20f, 19.5f, 20f)
            lineTo(4.5f, 20f); quadTo(3f, 20f, 3f, 18.5f)
            lineTo(3f, 6.5f); quadTo(3f, 5f, 4f, 5f); close()
            moveTo(3f, 10f); lineTo(21f, 10f)
            moveTo(9.5f, 14f); lineTo(14.5f, 14f)
            moveTo(12f, 14f); lineTo(12f, 16.5f)
        }
    }

    /** Precision System Dial / Settings Tab */
    val SystemDial: ImageVector by lazy {
        strokeIcon("SystemDial") {
            // Three precision horizontal fader rails with staggered knobs
            moveTo(3.5f, 6.5f); lineTo(9f, 6.5f)
            moveTo(13f, 6.5f); lineTo(20.5f, 6.5f)
            moveTo(9f, 4.5f); lineTo(13f, 4.5f); lineTo(13f, 8.5f); lineTo(9f, 8.5f); close()

            moveTo(3.5f, 12f); lineTo(14f, 12f)
            moveTo(18f, 12f); lineTo(20.5f, 12f)
            moveTo(14f, 10f); lineTo(18f, 10f); lineTo(18f, 14f); lineTo(14f, 14f); close()

            moveTo(3.5f, 17.5f); lineTo(6.5f, 17.5f)
            moveTo(10.5f, 17.5f); lineTo(20.5f, 17.5f)
            moveTo(6.5f, 15.5f); lineTo(10.5f, 15.5f); lineTo(10.5f, 19.5f); lineTo(6.5f, 19.5f); close()
        }
    }

    // ---- Library, Search & Self-Healer Icons ----

    /** Custom Sculpted Search Capsule Glass */
    val SearchGlass: ImageVector by lazy {
        strokeIcon("SearchGlass") {
            moveTo(11f, 4f); quadTo(17.5f, 4f, 17.5f, 10.5f); quadTo(17.5f, 17f, 11f, 17f)
            quadTo(4.5f, 17f, 4.5f, 10.5f); quadTo(4.5f, 4f, 11f, 4f); close()
            moveTo(16f, 15.5f); lineTo(20.5f, 20f)
        }
    }

    /** Autonomous AI Self-Healer Shield */
    val AiShield: ImageVector by lazy {
        strokeIcon("AiShield") {
            moveTo(12f, 2.5f); lineTo(19.5f, 5.5f); lineTo(19.5f, 11.5f)
            quadTo(19.5f, 17.5f, 12f, 21.5f); quadTo(4.5f, 17.5f, 4.5f, 11.5f)
            lineTo(4.5f, 5.5f); close()
            // Healing spark cross inside shield
            moveTo(12f, 8.5f); lineTo(12f, 15.5f)
            moveTo(8.5f, 12f); lineTo(15.5f, 12f)
        }
    }

    /** Add Game Folder */
    val FolderPlus: ImageVector by lazy {
        strokeIcon("FolderPlus") {
            moveTo(3f, 6.5f); lineTo(9.5f, 6.5f); lineTo(11.5f, 8.8f); lineTo(20.5f, 8.8f)
            lineTo(20.5f, 18.5f); lineTo(3f, 18.5f); close()
            moveTo(12f, 11.5f); lineTo(12f, 16f)
            moveTo(9.8f, 13.75f); lineTo(14.2f, 13.75f)
        }
    }

    /** Import Archive Cube (.ZIP) */
    val ZipCube: ImageVector by lazy {
        strokeIcon("ZipCube") {
            moveTo(12f, 3f); lineTo(20f, 7.5f); lineTo(20f, 16.5f); lineTo(12f, 21f)
            lineTo(4f, 16.5f); lineTo(4f, 7.5f); close()
            moveTo(4f, 7.5f); lineTo(12f, 12f); lineTo(20f, 7.5f)
            moveTo(12f, 12f); lineTo(12f, 21f)
        }
    }

    /** Auto-Scan Radar */
    val RadarScan: ImageVector by lazy {
        strokeIcon("RadarScan") {
            moveTo(4f, 8f); lineTo(4f, 4f); lineTo(8f, 4f)
            moveTo(16f, 4f); lineTo(20f, 4f); lineTo(20f, 8f)
            moveTo(20f, 16f); lineTo(20f, 20f); lineTo(16f, 20f)
            moveTo(8f, 20f); lineTo(4f, 20f); lineTo(4f, 16f)
            moveTo(7.5f, 12f); lineTo(16.5f, 12f)
            moveTo(12f, 9f); lineTo(12f, 15f)
        }
    }

    /** Grid View Tiles */
    val GridTiles: ImageVector by lazy {
        strokeIcon("GridTiles") {
            moveTo(4f, 4f); lineTo(10.5f, 4f); lineTo(10.5f, 10.5f); lineTo(4f, 10.5f); close()
            moveTo(13.5f, 4f); lineTo(20f, 4f); lineTo(20f, 10.5f); lineTo(13.5f, 10.5f); close()
            moveTo(4f, 13.5f); lineTo(10.5f, 13.5f); lineTo(10.5f, 20f); lineTo(4f, 20f); close()
            moveTo(13.5f, 13.5f); lineTo(20f, 13.5f); lineTo(20f, 20f); lineTo(13.5f, 20f); close()
        }
    }

    /** List View Rows */
    val ListRows: ImageVector by lazy {
        strokeIcon("ListRows") {
            moveTo(4f, 6f); lineTo(20f, 6f)
            moveTo(4f, 12f); lineTo(20f, 12f)
            moveTo(4f, 18f); lineTo(15f, 18f)
        }
    }

    /** Sculpted Play Triangle */
    val PlayTriangle: ImageVector by lazy {
        strokeIcon("PlayTriangle") {
            moveTo(7f, 4.5f); lineTo(19.5f, 12f); lineTo(7f, 19.5f); close()
        }
    }

    /** Dedicated In-Game Menu Handle (Clean 3-bar deck icon) */
    val MenuDeck: ImageVector by lazy {
        strokeIcon("MenuDeck") {
            moveTo(4.5f, 7f); lineTo(19.5f, 7f)
            moveTo(4.5f, 12f); lineTo(15.5f, 12f)
            moveTo(4.5f, 17f); lineTo(19.5f, 17f)
        }
    }

    // ---- Bespoke Cheat Engine Icons (All 15+ Modules) ----

    val MoneyVault: ImageVector by lazy {
        strokeIcon("MoneyVault") {
            moveTo(12f, 3.5f); lineTo(12f, 20.5f)
            moveTo(16.5f, 7.5f); quadTo(16.5f, 5.5f, 12f, 5.5f); quadTo(7.5f, 5.5f, 7.5f, 8.2f)
            quadTo(7.5f, 11.5f, 12f, 12f); quadTo(16.5f, 12.5f, 16.5f, 15.8f)
            quadTo(16.5f, 18.5f, 12f, 18.5f); quadTo(7.5f, 18.5f, 7.5f, 16.5f)
        }
    }

    val HeartShield: ImageVector by lazy {
        strokeIcon("HeartShield") {
            moveTo(12f, 20f); lineTo(4.8f, 13f)
            quadTo(2.5f, 10.5f, 4.5f, 7.2f); quadTo(6.8f, 4.5f, 10.2f, 6.5f)
            lineTo(12f, 8.2f); lineTo(13.8f, 6.5f)
            quadTo(17.2f, 4.5f, 19.5f, 7.2f); quadTo(21.5f, 10.5f, 19.2f, 13f); close()
        }
    }

    val GoldCrown: ImageVector by lazy {
        strokeIcon("GoldCrown") {
            moveTo(3.5f, 17.5f); lineTo(5f, 7.5f); lineTo(9.5f, 11.5f)
            lineTo(12f, 5.5f); lineTo(14.5f, 11.5f); lineTo(19f, 7.5f)
            lineTo(20.5f, 17.5f); close()
            moveTo(4.5f, 20f); lineTo(19.5f, 20f)
        }
    }

    val TurboGauge: ImageVector by lazy {
        strokeIcon("TurboGauge") {
            moveTo(4f, 17f); quadTo(4f, 6.5f, 12f, 6.5f); quadTo(20f, 6.5f, 20f, 17f)
            moveTo(12f, 15.5f); lineTo(16.5f, 10.5f)
            moveTo(10.8f, 16.5f); lineTo(13.2f, 16.5f)
        }
    }

    val ManaCrystal: ImageVector by lazy {
        strokeIcon("ManaCrystal") {
            moveTo(12f, 2.5f); lineTo(18.5f, 10f); lineTo(12f, 21.5f); lineTo(5.5f, 10f); close()
            moveTo(5.5f, 10f); lineTo(18.5f, 10f)
            moveTo(12f, 2.5f); lineTo(10f, 10f); lineTo(12f, 21.5f)
        }
    }

    val XpSpark: ImageVector by lazy {
        strokeIcon("XpSpark") {
            moveTo(12f, 3f); lineTo(14.2f, 9.8f); lineTo(21f, 12f); lineTo(14.2f, 14.2f)
            lineTo(12f, 21f); lineTo(9.8f, 14.2f); lineTo(3f, 12f); lineTo(9.8f, 9.8f); close()
        }
    }

    val FreeTag: ImageVector by lazy {
        strokeIcon("FreeTag") {
            moveTo(4f, 11.5f); lineTo(12.5f, 3f); lineTo(20f, 3f); lineTo(20f, 10.5f)
            lineTo(11.5f, 19f); close()
            moveTo(16f, 7f); lineTo(16.1f, 7f)
        }
    }

    val CritStar: ImageVector by lazy {
        strokeIcon("CritStar") {
            moveTo(12f, 3f); lineTo(15f, 9f); lineTo(21f, 10f); lineTo(16.5f, 14.5f)
            lineTo(17.5f, 20.5f); lineTo(12f, 17.5f); lineTo(6.5f, 20.5f); lineTo(7.5f, 14.5f)
            lineTo(3f, 10f); lineTo(9f, 9f); close()
        }
    }

    val OneHitBlade: ImageVector by lazy {
        strokeIcon("OneHitBlade") {
            moveTo(19.5f, 4.5f); lineTo(9f, 15f)
            moveTo(19.5f, 4.5f); lineTo(14f, 5.5f); lineTo(6.5f, 13f)
            moveTo(5.5f, 12f); lineTo(12f, 18.5f)
            moveTo(4.5f, 19.5f); lineTo(8.5f, 15.5f)
        }
    }

    val StealthGhost: ImageVector by lazy {
        strokeIcon("StealthGhost") {
            moveTo(5f, 19.5f); lineTo(5f, 11f); quadTo(5f, 4f, 12f, 4f)
            quadTo(19f, 4f, 19f, 11f); lineTo(19f, 19.5f); lineTo(16f, 17.5f)
            lineTo(12f, 19.5f); lineTo(8f, 17.5f); close()
            moveTo(9.5f, 10.5f); lineTo(9.6f, 10.5f)
            moveTo(14.5f, 10.5f); lineTo(14.6f, 10.5f)
        }
    }

    val WallPhase: ImageVector by lazy {
        strokeIcon("WallPhase") {
            moveTo(4f, 5f); lineTo(20f, 5f)
            moveTo(4f, 19f); lineTo(20f, 19f)
            moveTo(12f, 5f); lineTo(12f, 9f)
            moveTo(12f, 15f); lineTo(12f, 19f)
            moveTo(6f, 12f); lineTo(18f, 12f)
            moveTo(15f, 9.5f); lineTo(18f, 12f); lineTo(15f, 14.5f)
        }
    }

    val TerminalCode: ImageVector by lazy {
        strokeIcon("TerminalCode") {
            moveTo(3.5f, 5f); lineTo(20.5f, 5f); lineTo(20.5f, 19f); lineTo(3.5f, 19f); close()
            moveTo(7.5f, 9.5f); lineTo(10.5f, 12f); lineTo(7.5f, 14.5f)
            moveTo(12.5f, 14.5f); lineTo(16.5f, 14.5f)
        }
    }

    val GalleryUnlock: ImageVector by lazy {
        strokeIcon("GalleryUnlock") {
            moveTo(3.5f, 5.5f); lineTo(20.5f, 5.5f); lineTo(20.5f, 18.5f); lineTo(3.5f, 18.5f); close()
            moveTo(3.5f, 15.5f); lineTo(9f, 10.5f); lineTo(13.5f, 14.5f); lineTo(16.5f, 12f); lineTo(20.5f, 15.5f)
            moveTo(15.5f, 9f); lineTo(15.6f, 9f)
        }
    }

    val RollbackClock: ImageVector by lazy {
        strokeIcon("RollbackClock") {
            moveTo(4.5f, 10.5f); lineTo(4.5f, 5.5f); lineTo(9.5f, 5.5f)
            moveTo(4.8f, 9.8f); quadTo(7.5f, 4.5f, 13.5f, 5f); quadTo(19.5f, 5.8f, 19.5f, 12f)
            quadTo(19.5f, 18.5f, 13f, 19f); quadTo(7.5f, 19.2f, 5.5f, 15f)
            moveTo(12f, 8.5f); lineTo(12f, 12.5f); lineTo(15f, 14f)
        }
    }

    val EscapeDoor: ImageVector by lazy {
        strokeIcon("EscapeDoor") {
            moveTo(5f, 4f); lineTo(13f, 4f); lineTo(13f, 20f); lineTo(5f, 20f); close()
            moveTo(10f, 12f); lineTo(20f, 12f)
            moveTo(17f, 9f); lineTo(20f, 12f); lineTo(17f, 15f)
        }
    }

    val StealthEye: ImageVector by lazy {
        strokeIcon("StealthEye") {
            moveTo(2.5f, 12f); quadTo(7f, 6f, 12f, 6f); quadTo(17f, 6f, 21.5f, 12f)
            quadTo(17f, 18f, 12f, 18f); quadTo(7f, 18f, 2.5f, 12f); close()
            moveTo(12f, 9.5f); quadTo(14.5f, 9.5f, 14.5f, 12f); quadTo(14.5f, 14.5f, 12f, 14.5f)
            quadTo(9.5f, 14.5f, 9.5f, 12f); quadTo(9.5f, 9.5f, 12f, 9.5f); close()
        }
    }

    // ---- Settings, Telemetry, Cloud & Utility Icons ----

    val TelemetryPulse: ImageVector by lazy {
        strokeIcon("TelemetryPulse") {
            moveTo(2.5f, 12f); lineTo(6.5f, 12f); lineTo(9f, 6f)
            lineTo(13f, 18f); lineTo(16f, 10f); lineTo(18f, 12f); lineTo(21.5f, 12f)
        }
    }

    val BatteryLeaf: ImageVector by lazy {
        strokeIcon("BatteryLeaf") {
            moveTo(3f, 8f); lineTo(18.5f, 8f); lineTo(18.5f, 16f); lineTo(3f, 16f); close()
            moveTo(20.5f, 10.5f); lineTo(20.5f, 13.5f)
            moveTo(9f, 12f); lineTo(13f, 10f); lineTo(12f, 14f)
        }
    }

    val CloudSync: ImageVector by lazy {
        strokeIcon("CloudSync") {
            moveTo(6.5f, 17f); lineTo(17.5f, 17f)
            quadTo(20.5f, 17f, 20.5f, 14f); quadTo(20.5f, 11.2f, 17.8f, 11f)
            quadTo(17f, 6.5f, 12.2f, 6.5f); quadTo(8f, 6.5f, 7f, 10.5f)
            quadTo(3.5f, 11f, 3.5f, 14f); quadTo(3.5f, 17f, 6.5f, 17f); close()
            moveTo(12f, 10.5f); lineTo(12f, 14.5f)
            moveTo(10f, 12.5f); lineTo(12f, 10.5f); lineTo(14f, 12.5f)
        }
    }

    val ModLayers: ImageVector by lazy {
        strokeIcon("ModLayers") {
            moveTo(12f, 4f); lineTo(20.5f, 8.5f); lineTo(12f, 13f); lineTo(3.5f, 8.5f); close()
            moveTo(3.5f, 13f); lineTo(12f, 17.5f); lineTo(20.5f, 13f)
            moveTo(3.5f, 16.5f); lineTo(12f, 21f); lineTo(20.5f, 16.5f)
        }
    }

    val CacheSweep: ImageVector by lazy {
        strokeIcon("CacheSweep") {
            moveTo(5f, 7f); lineTo(19f, 7f)
            moveTo(9f, 4.5f); lineTo(15f, 4.5f)
            moveTo(6.5f, 7f); lineTo(7.5f, 19.5f); lineTo(16.5f, 19.5f); lineTo(17.5f, 7f)
            moveTo(10f, 11f); lineTo(10f, 16f)
            moveTo(14f, 11f); lineTo(14f, 16f)
        }
    }

    val ExportBundle: ImageVector by lazy {
        strokeIcon("ExportBundle") {
            moveTo(12f, 15f); lineTo(12f, 4.5f)
            moveTo(8f, 8.5f); lineTo(12f, 4.5f); lineTo(16f, 8.5f)
            moveTo(4.5f, 14.5f); lineTo(4.5f, 19.5f); lineTo(19.5f, 19.5f); lineTo(19.5f, 14.5f)
        }
    }

    val MemoryRadar: ImageVector by lazy {
        strokeIcon("MemoryRadar") {
            moveTo(12f, 3.5f); quadTo(20.5f, 3.5f, 20.5f, 12f); quadTo(20.5f, 20.5f, 12f, 20.5f)
            quadTo(3.5f, 20.5f, 3.5f, 12f); quadTo(3.5f, 3.5f, 12f, 3.5f); close()
            moveTo(12f, 12f); lineTo(17.5f, 7.5f)
            moveTo(12f, 8f); quadTo(16f, 8f, 16f, 12f); quadTo(16f, 16f, 12f, 16f)
            quadTo(8f, 16f, 8f, 12f); quadTo(8f, 8f, 12f, 8f); close()
        }
    }
}
