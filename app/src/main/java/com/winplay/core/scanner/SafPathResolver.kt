package com.winplay.core.scanner

import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import java.io.File

/**
 * Dual-Path Storage Resolver translating Android SAF DocumentTree URIs
 * (e.g. `content://com.android.externalstorage.documents/tree/primary%3AGames%2FMyGame`)
 * into real POSIX paths (`/storage/emulated/0/Games/MyGame` or `/storage/<UUID>/...`)
 * so both WebView Ktor server and native C++/Python/Ruby plugins achieve direct zero-IPC speed.
 */
object SafPathResolver {

    fun resolveTreeUriToPath(treeUri: Uri): String? {
        return try {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            resolveDocumentIdToPath(docId)
        } catch (_: Throwable) {
            resolveDocumentIdToPath(treeUri.lastPathSegment ?: return null)
        }
    }

    fun resolveDocumentIdToPath(docId: String): String? {
        val decoded = Uri.decode(docId)
        val colonIdx = decoded.indexOf(':')
        if (colonIdx < 0) {
            return if (decoded.startsWith("/")) decoded else null
        }
        val volume = decoded.substring(0, colonIdx)
        val relative = decoded.substring(colonIdx + 1).trimStart('/')

        val root = when {
            volume.equals("primary", ignoreCase = true) -> {
                Environment.getExternalStorageDirectory().absolutePath
            }
            volume.equals("home", ignoreCase = true) -> {
                File(Environment.getExternalStorageDirectory(), "Documents").absolutePath
            }
            else -> "/storage/$volume"
        }
        return if (relative.isEmpty()) root else "$root/$relative"
    }
}
