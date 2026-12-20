package com.winplay.core.plugin

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.winplay.sdk.WinPlayContract
import com.winplay.sdk.WinPlayPluginCatalogEntry

data class InstalledPluginInfo(
    val packageName: String,
    val activityClassName: String,
    val engineId: String,
    val displayName: String,
    val apiVersion: Int,
    val supportedVersions: List<String>,
    val versionName: String,
    val versionCode: Long
)

/**
 * Pure-JVM testable engine version matcher shared between [PluginDiscoveryService]
 * (matching installed plugins) and [PluginHubRepository] (matching downloadable catalog entries).
 */
object PluginVersionMatcher {

    /**
     * Scores how well a plugin supporting [supportedVersions] matches [detectedVersion]
     * (e.g. `detectedVersion = "renpy-8.3.2"` vs `supportedVersions = ["8.3", "8.2"]`).
     * Returns `0` when the engineId does not match, or higher integer score for closer version matches.
     */
    fun scoreMatch(
        requiredEngineId: String,
        detectedVersion: String,
        candidateEngineId: String,
        supportedVersions: List<String>
    ): Int {
        if (!requiredEngineId.equals(candidateEngineId, ignoreCase = true)) return 0
        val cleanDetected = extractNumericVersion(detectedVersion)
        if (supportedVersions.isEmpty()) return 10

        var best = 5 // Engine ID matches even if version hint is unknown
        for (raw in supportedVersions) {
            val token = raw.trim().lowercase()
            if (token == "*" || token == "any") {
                best = maxOf(best, 20)
                continue
            }
            val cleanToken = extractNumericVersion(token)
            if (cleanDetected.isEmpty() || cleanToken.isEmpty()) continue
            when {
                cleanDetected == cleanToken -> best = maxOf(best, 100)
                cleanDetected.startsWith("$cleanToken.") -> best = maxOf(best, 85)
                majorMinor(cleanDetected) == majorMinor(cleanToken) && majorMinor(cleanToken).isNotEmpty() ->
                    best = maxOf(best, 75)
                cleanDetected.substringBefore('.') == cleanToken.substringBefore('.') ->
                    best = maxOf(best, 40)
            }
        }
        return best
    }

    fun findBestInstalled(
        installed: List<InstalledPluginInfo>,
        requiredEngineId: String,
        detectedVersion: String
    ): InstalledPluginInfo? {
        return installed
            .map { plugin ->
                plugin to scoreMatch(requiredEngineId, detectedVersion, plugin.engineId, plugin.supportedVersions)
            }
            .filter { it.second > 0 }
            .maxWithOrNull(compareBy<Pair<InstalledPluginInfo, Int>> { it.second }.thenBy { it.first.versionCode })
            ?.first
    }

    fun findBestCatalogEntry(
        catalog: List<WinPlayPluginCatalogEntry>,
        requiredEngineId: String,
        detectedVersion: String
    ): WinPlayPluginCatalogEntry? {
        return catalog
            .map { entry ->
                entry to scoreMatch(requiredEngineId, detectedVersion, entry.engineId, entry.supportedEngineVersions)
            }
            .filter { it.second > 0 }
            .maxWithOrNull(compareBy<Pair<WinPlayPluginCatalogEntry, Int>> { it.second }.thenBy { it.first.versionCode })
            ?.first
    }

    private fun extractNumericVersion(raw: String): String {
        return Regex("""(\d+(?:\.\d+){0,2})""").find(raw)?.groupValues?.get(1) ?: ""
    }

    private fun majorMinor(ver: String): String {
        val parts = ver.split('.')
        return if (parts.size >= 2) "${parts[0]}.${parts[1]}" else ""
    }
}

/**
 * Discovers installed WinPlay Engine Plugin APKs dynamically via Android's [PackageManager]
 * using the standardized [WinPlayContract.ACTION_LAUNCH_ENGINE] Intent filter and manifest metadata.
 */
class PluginDiscoveryService(private val context: Context) {

    @Suppress("DEPRECATION")
    fun discoverInstalledPlugins(): List<InstalledPluginInfo> {
        val pm = context.packageManager
        val intent = Intent(WinPlayContract.ACTION_LAUNCH_ENGINE)
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(
                intent,
                PackageManager.ResolveInfoFlags.of(PackageManager.GET_META_DATA.toLong())
            )
        } else {
            pm.queryIntentActivities(intent, PackageManager.GET_META_DATA)
        }

        return resolveInfos.mapNotNull { ri ->
            val actInfo = ri.activityInfo ?: return@mapNotNull null
            val meta = actInfo.metaData ?: return@mapNotNull null
            val engineId = meta.getString(WinPlayContract.META_ENGINE_ID)?.trim()
                ?.takeIf { it.isNotEmpty() } ?: return@mapNotNull null
            val apiVersion = meta.getInt(WinPlayContract.META_API_VERSION, 1)
            val supportedRaw = meta.getString(WinPlayContract.META_SUPPORTED_VERSIONS) ?: "*"
            val supported = supportedRaw.split(',').map { it.trim() }.filter { it.isNotEmpty() }
            val displayName = meta.getString(WinPlayContract.META_DISPLAY_NAME)
                ?: ri.loadLabel(pm)?.toString()
                ?: engineId

            val pkgInfo = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(actInfo.packageName, PackageManager.PackageInfoFlags.of(0))
                } else {
                    pm.getPackageInfo(actInfo.packageName, 0)
                }
            }.getOrNull()

            val verCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pkgInfo?.longVersionCode ?: 1L
            } else {
                pkgInfo?.versionCode?.toLong() ?: 1L
            }

            InstalledPluginInfo(
                packageName = actInfo.packageName,
                activityClassName = actInfo.name,
                engineId = engineId,
                displayName = displayName,
                apiVersion = apiVersion,
                supportedVersions = supported,
                versionName = pkgInfo?.versionName ?: "1.0.0",
                versionCode = verCode
            )
        }.sortedBy { it.displayName.lowercase() }
    }

    fun findBestInstalledFor(engineId: String, detectedVersion: String): InstalledPluginInfo? {
        return PluginVersionMatcher.findBestInstalled(
            installed = discoverInstalledPlugins(),
            requiredEngineId = engineId,
            detectedVersion = detectedVersion
        )
    }
}
