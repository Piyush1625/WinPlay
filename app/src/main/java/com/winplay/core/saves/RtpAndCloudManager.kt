package com.winplay.core.saves

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.winplay.core.data.db.SaveSnapshotEntity
import java.io.File
import java.io.FileInputStream

data class RtpSlotStatus(
    val id: String,
    val label: String,
    val folderName: String,
    val installed: Boolean,
    val fileCount: Int,
    val path: String
)

/**
 * Shared RPG Maker RTP Vault Manager (XP / VX / VX Ace / 2000 / 2003)
 * AND Folder-Based Cloud / Syncthing Save Vault Synchronizer (Features #13 & #56).
 */
object RtpAndCloudManager {

    private val RTP_SLOTS = listOf(
        Triple("rmxp", "RPG Maker XP RTP", "RPGXP"),
        Triple("rmvx", "RPG Maker VX RTP", "RPGVX"),
        Triple("rmvxace", "RPG Maker VX Ace RTP", "RPGVXAce"),
        Triple("rm2000", "RPG Maker 2000 RTP", "RPG2000"),
        Triple("rm2003", "RPG Maker 2003 RTP", "RPG2003")
    )

    fun defaultRtpRoot(context: Context): File =
        File(context.getExternalFilesDir(null) ?: context.filesDir, "winplay_rtp").apply { mkdirs() }

    fun inspectRtpSlots(context: Context, customBasePath: String = ""): List<RtpSlotStatus> {
        val base = if (customBasePath.isNotBlank() && File(customBasePath).isDirectory) {
            File(customBasePath)
        } else {
            defaultRtpRoot(context)
        }
        return RTP_SLOTS.map { (id, label, folder) ->
            val dir = File(base, folder)
            val count = if (dir.isDirectory) {
                dir.walkTopDown().filter { it.isFile }.take(500).count()
            } else 0
            RtpSlotStatus(
                id = id,
                label = label,
                folderName = folder,
                installed = count >= 5,
                fileCount = count,
                path = dir.absolutePath
            )
        }
    }

    /**
     * Syncs all WinPlay Save Vault `.zip` snapshots to any user-chosen SAF directory
     * (e.g. Google Drive / Syncthing / Nextcloud / SD Card folder) without duplicating existing files!
     */
    fun syncSnapshotsToCloudFolder(
        context: Context,
        folderUriString: String,
        snapshots: List<SaveSnapshotEntity>
    ): Result<Int> = runCatching {
        if (folderUriString.isBlank()) error("Select a Cloud / Syncthing folder first.")
        val uri = Uri.parse(folderUriString)
        val rootDoc = DocumentFile.fromTreeUri(context, uri)
            ?: error("Cloud sync folder permission expired — re-select folder.")
        val existingNames = rootDoc.listFiles().mapNotNull { it.name }.toSet()
        var synced = 0
        for (snap in snapshots) {
            val src = File(snap.zipPath)
            if (!src.isFile) continue
            val targetName = "winplay_${snap.gameId.take(8)}_${src.name}"
            if (targetName in existingNames) continue
            val created = rootDoc.createFile("application/zip", targetName) ?: continue
            context.contentResolver.openOutputStream(created.uri)?.use { out ->
                FileInputStream(src).use { input -> input.copyTo(out, 64 * 1024) }
            }
            synced++
        }
        synced
    }
}
