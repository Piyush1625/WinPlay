package com.winplay.core.plugin

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.winplay.sdk.WinPlayContract
import com.winplay.sdk.WinPlayJson
import com.winplay.sdk.WinPlayPluginCatalogEntry
import com.winplay.sdk.WinPlayPluginHubManifest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

enum class PluginInstallStatus {
    NOT_INSTALLED,
    INSTALLED,
    UPDATE_AVAILABLE
}

data class PluginHubItem(
    val entry: WinPlayPluginCatalogEntry,
    val installed: InstalledPluginInfo?,
    val status: PluginInstallStatus
)

sealed interface PluginDownloadState {
    data object Idle : PluginDownloadState
    data class Downloading(val pluginId: String, val progress: Float) : PluginDownloadState
    data class Verifying(val pluginId: String) : PluginDownloadState
    data class ReadyToInstall(val pluginId: String, val apkFile: File) : PluginDownloadState
    data class OpenReleasePage(val pluginId: String, val url: String, val reason: String) : PluginDownloadState
    data class Failed(val pluginId: String, val message: String) : PluginDownloadState
}

/**
 * Pure-JVM testable cryptographic SHA-256 verification utility for downloaded plugin APKs.
 */
object Sha256Verifier {
    fun computeSha256Hex(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { fis ->
            val buf = ByteArray(64 * 1024)
            var n = fis.read(buf)
            while (n > 0) {
                digest.update(buf, 0, n)
                n = fis.read(buf)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun isValidSha256Hex(hex: String): Boolean {
        return hex.length == 64 && hex.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
    }

    fun matches(file: File, expectedHex: String): Boolean {
        if (!isValidSha256Hex(expectedHex)) return false
        return computeSha256Hex(file).equals(expectedHex.trim(), ignoreCase = true)
    }
}

/**
 * Manages fetching the GitHub-hosted Plugin Hub catalog (`hub/plugins.json`), diffing against
 * installed engine APKs, downloading plugin APKs with progress reporting, verifying SHA-256
 * hashes, and handing off verified APKs to Android's package installer via [FileProvider].
 */
class PluginHubRepository(
    private val context: Context,
    private val discoveryService: PluginDiscoveryService
) {

    suspend fun fetchCatalog(manifestUrl: String): Pair<List<PluginHubItem>, Boolean> = withContext(Dispatchers.IO) {
        val installed = discoveryService.discoverInstalledPlugins()
        val (manifest, fetchedOnline) = fetchManifestOrFallback(manifestUrl)
        val items = manifest.plugins.map { entry ->
            val match = installed.firstOrNull { it.packageName == entry.packageName }
                ?: installed.firstOrNull {
                    it.engineId == entry.engineId &&
                        PluginVersionMatcher.scoreMatch(entry.engineId, entry.runtimeTag, it.engineId, it.supportedVersions) >= 75
                }
            val status = when {
                match == null -> PluginInstallStatus.NOT_INSTALLED
                entry.versionCode > match.versionCode -> PluginInstallStatus.UPDATE_AVAILABLE
                else -> PluginInstallStatus.INSTALLED
            }
            PluginHubItem(entry = entry, installed = match, status = status)
        }
        items to fetchedOnline
    }

    fun downloadAndVerifyPlugin(entry: WinPlayPluginCatalogEntry): Flow<PluginDownloadState> = flow {
        if (entry.apkUrl.isBlank() || !Sha256Verifier.isValidSha256Hex(entry.sha256)) {
            emit(
                PluginDownloadState.OpenReleasePage(
                    pluginId = entry.id,
                    url = entry.repositoryUrl.ifBlank { "https://github.com/Piyush1625/WinPlay" },
                    reason = "Open-source plugin repository release — build or download signed APK from GitHub Releases."
                )
            )
            return@flow
        }

        emit(PluginDownloadState.Downloading(entry.id, 0.02f))
        val cacheDir = File(context.cacheDir, "plugin_apks").apply { mkdirs() }
        val targetApk = File(cacheDir, "${entry.id}_v${entry.versionCode}.apk")

        val conn = (URL(entry.apkUrl).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "WinPlay-Core/1.0")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                emit(PluginDownloadState.Failed(entry.id, "Download failed (HTTP $code)"))
                return@flow
            }
            val total = conn.contentLengthLong.takeIf { it > 0 } ?: entry.sizeBytes.coerceAtLeast(1L)
            var downloaded = 0L
            conn.inputStream.use { input ->
                FileOutputStream(targetApk).use { output ->
                    val buf = ByteArray(32 * 1024)
                    var read = input.read(buf)
                    while (read > 0) {
                        output.write(buf, 0, read)
                        downloaded += read
                        emit(PluginDownloadState.Downloading(entry.id, (downloaded.toFloat() / total).coerceIn(0.02f, 0.98f)))
                        read = input.read(buf)
                    }
                }
            }
        } catch (e: Exception) {
            targetApk.delete()
            emit(PluginDownloadState.Failed(entry.id, e.message ?: "Network error while downloading plugin"))
            return@flow
        } finally {
            conn.disconnect()
        }

        emit(PluginDownloadState.Verifying(entry.id))
        if (!Sha256Verifier.matches(targetApk, entry.sha256)) {
            targetApk.delete()
            emit(PluginDownloadState.Failed(entry.id, "SHA-256 integrity mismatch! APK deleted for safety."))
            return@flow
        }
        emit(PluginDownloadState.ReadyToInstall(entry.id, targetApk))
    }.flowOn(Dispatchers.IO)

    fun buildInstallApkIntent(apkFile: File): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    private fun fetchManifestOrFallback(manifestUrl: String): Pair<WinPlayPluginHubManifest, Boolean> {
        val fetched = runCatching {
            val conn = (URL(manifestUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 10_000
                setRequestProperty("Accept", "application/json")
                setRequestProperty("User-Agent", "WinPlay-Core/1.0")
            }
            try {
                if (conn.responseCode in 200..299) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    WinPlayJson.decodeFromString(WinPlayPluginHubManifest.serializer(), body)
                } else {
                    null
                }
            } finally {
                conn.disconnect()
            }
        }.getOrNull()

        return if (fetched != null && fetched.plugins.isNotEmpty()) {
            fetched to true
        } else {
            EMBEDDED_FALLBACK_MANIFEST to false
        }
    }

    companion object {
        val EMBEDDED_FALLBACK_MANIFEST = WinPlayPluginHubManifest(
            schemaVersion = 1,
            updatedAt = "2026-12-20",
            plugins = listOf(
                WinPlayPluginCatalogEntry(
                    id = "winplay-plugin-renpy8",
                    engineId = WinPlayContract.ENGINE_RENPY_8,
                    displayName = "Ren'Py 8.x Runtime Plugin",
                    description = "Python 3.9+ / SDL2 / OpenGL ES native ARM64 engine plugin for modern Ren'Py 8.0–8.3 visual novels.",
                    packageName = "com.winplay.plugin.renpy8",
                    versionName = "8.3.4",
                    versionCode = 834,
                    apiVersion = 1,
                    supportedEngineVersions = listOf("8.3", "8.2", "8.1", "8.0"),
                    apkUrl = "",
                    sha256 = "PENDING_RELEASE_BUILD",
                    sizeBytes = 38_500_000L,
                    runtimeTag = "renpy-8.3",
                    repositoryUrl = "https://github.com/Piyush1625/WinPlay/blob/main/docs/PLUGIN_SDK.md"
                ),
                WinPlayPluginCatalogEntry(
                    id = "winplay-plugin-renpy7",
                    engineId = WinPlayContract.ENGINE_RENPY_7,
                    displayName = "Ren'Py 7.x Legacy Plugin",
                    description = "Python 2.7 compatibility runtime for classic Ren'Py 7.4–7.7 titles.",
                    packageName = "com.winplay.plugin.renpy7",
                    versionName = "7.7.1",
                    versionCode = 771,
                    apiVersion = 1,
                    supportedEngineVersions = listOf("7.7", "7.6", "7.5", "7.4"),
                    apkUrl = "",
                    sha256 = "PENDING_RELEASE_BUILD",
                    sizeBytes = 34_200_000L,
                    runtimeTag = "renpy-7.7",
                    repositoryUrl = "https://github.com/Piyush1625/WinPlay/blob/main/docs/PLUGIN_SDK.md"
                ),
                WinPlayPluginCatalogEntry(
                    id = "winplay-plugin-mkxpz",
                    engineId = WinPlayContract.ENGINE_MKXP_Z,
                    displayName = "mkxp-z (RPG Maker XP / VX / Ace)",
                    description = "Native Ruby / RGSS1–3 open-source C++ runtime supporting hardware shaders and encrypted RGSSAD archives.",
                    packageName = "com.winplay.plugin.mkxpz",
                    versionName = "2.4.2",
                    versionCode = 242,
                    apiVersion = 1,
                    supportedEngineVersions = listOf("rmxp", "rmvx", "rmvxace", "*"),
                    apkUrl = "",
                    sha256 = "PENDING_RELEASE_BUILD",
                    sizeBytes = 21_400_000L,
                    runtimeTag = "rmvxace",
                    repositoryUrl = "https://github.com/Piyush1625/WinPlay/blob/main/docs/PLUGIN_SDK.md"
                ),
                WinPlayPluginCatalogEntry(
                    id = "winplay-plugin-easyrpg",
                    engineId = WinPlayContract.ENGINE_EASYRPG,
                    displayName = "EasyRPG Player (RM 2000 / 2003)",
                    description = "Clean-room open-source C++ player for RPG Maker 2000 and 2003 games with zero RTP setup headaches.",
                    packageName = "com.winplay.plugin.easyrpg",
                    versionName = "0.8.1",
                    versionCode = 81,
                    apiVersion = 1,
                    supportedEngineVersions = listOf("rm2k", "rm2k3", "*"),
                    apkUrl = "",
                    sha256 = "PENDING_RELEASE_BUILD",
                    sizeBytes = 14_800_000L,
                    runtimeTag = "rm2k3",
                    repositoryUrl = "https://github.com/Piyush1625/WinPlay/blob/main/docs/PLUGIN_SDK.md"
                ),
                WinPlayPluginCatalogEntry(
                    id = "winplay-plugin-godot4",
                    engineId = WinPlayContract.ENGINE_GODOT_4,
                    displayName = "Godot 4.x Native Runtime",
                    description = "Loads exported Godot 4.x `.pck` game packs directly via native Android Vulkan/GLES3 runtime.",
                    packageName = "com.winplay.plugin.godot4",
                    versionName = "4.3.0",
                    versionCode = 430,
                    apiVersion = 1,
                    supportedEngineVersions = listOf("4.3", "4.2", "4.1", "4.0"),
                    apkUrl = "",
                    sha256 = "PENDING_RELEASE_BUILD",
                    sizeBytes = 42_000_000L,
                    runtimeTag = "godot-4.3",
                    repositoryUrl = "https://github.com/Piyush1625/WinPlay/blob/main/docs/PLUGIN_SDK.md"
                ),
                WinPlayPluginCatalogEntry(
                    id = "winplay-plugin-godot3",
                    engineId = WinPlayContract.ENGINE_GODOT_3,
                    displayName = "Godot 3.x Native Runtime",
                    description = "Loads exported Godot 3.5+ `.pck` game archives using GLES2/GLES3.",
                    packageName = "com.winplay.plugin.godot3",
                    versionName = "3.5.3",
                    versionCode = 353,
                    apiVersion = 1,
                    supportedEngineVersions = listOf("3.5", "3.4", "3.3"),
                    apkUrl = "",
                    sha256 = "PENDING_RELEASE_BUILD",
                    sizeBytes = 29_500_000L,
                    runtimeTag = "godot-3.5",
                    repositoryUrl = "https://github.com/Piyush1625/WinPlay/blob/main/docs/PLUGIN_SDK.md"
                ),
                WinPlayPluginCatalogEntry(
                    id = "winplay-plugin-ruffle",
                    engineId = WinPlayContract.ENGINE_FLASH,
                    displayName = "Ruffle Native Flash Plugin",
                    description = "Offline Rust / WebGPU Adobe Flash `.swf` runtime plugin (optional upgrade over WinPlay's built-in Flash Web runner).",
                    packageName = "com.winplay.plugin.ruffle",
                    versionName = "0.2.0",
                    versionCode = 20,
                    apiVersion = 1,
                    supportedEngineVersions = listOf("*"),
                    apkUrl = "",
                    sha256 = "PENDING_RELEASE_BUILD",
                    sizeBytes = 19_200_000L,
                    runtimeTag = "swf",
                    repositoryUrl = "https://github.com/Piyush1625/WinPlay/blob/main/docs/PLUGIN_SDK.md"
                ),
                WinPlayPluginCatalogEntry(
                    id = "winplay-sample-plugin-stub",
                    engineId = WinPlayContract.ENGINE_RENPY_8,
                    displayName = "WinPlay Reference SDK Plugin Stub",
                    description = "Buildable diagnostic reference plugin included in this repo (`:sample-plugin-stub`) proving full Intent IPC, AIDL health check, and crash traceback return.",
                    packageName = "com.winplay.plugin.sample",
                    versionName = "1.0.0",
                    versionCode = 100,
                    apiVersion = 1,
                    supportedEngineVersions = listOf("8.3", "8.2", "*"),
                    apkUrl = "",
                    sha256 = "PENDING_RELEASE_BUILD",
                    sizeBytes = 3_100_000L,
                    runtimeTag = "renpy-8.3",
                    repositoryUrl = "https://github.com/Piyush1625/WinPlay/actions"
                )
            )
        )
    }
}
