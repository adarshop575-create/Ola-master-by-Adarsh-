package com.example.data

import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewDatabase
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.Locale
import kotlin.coroutines.resume

@Immutable
data class BrowserStorageStats(
    val totalBytes: Long = 0L,
    val cacheBytes: Long = 0L,
    val webViewDataBytes: Long = 0L,
    val fileCount: Int = 0,
    val measured: Boolean = false,
)

@Immutable
data class BrowserCleanResult(
    val beforeBytes: Long,
    val afterBytes: Long,
    val freedBytes: Long,
    val deletedItems: Int,
    val remainingFiles: Int,
)

/**
 * Real Android filesystem & WebView cleaner for OpenDash's YouTube / Web browser.
 *
 * Strictly removes only browser cache, cookies, WebStorage (IndexedDB, LocalStorage,
 * Service Workers), GPUCache, history, form data, and WebView temp databases inside
 * the app sandbox.
 *
 * Never touches user preferences (`filesDir/datastore/`) or custom wallpapers
 * (`filesDir/custom_wallpaper_*`), and never fabricates cleaned byte counts.
 */
object BrowserCleaner {

    private fun cacheRoots(context: Context): List<File> {
        return listOfNotNull(
            context.cacheDir,
            context.codeCacheDir,
            context.externalCacheDir,
        ).distinctBy { it.absolutePath }
    }

    private fun webViewRoots(context: Context): List<File> {
        val dataDir = File(context.applicationInfo.dataDir)
        return listOf(
            File(dataDir, "app_webview"),
            File(context.noBackupFilesDir, "WebView"),
        ).distinctBy { it.absolutePath }
    }

    private fun webViewDatabaseFiles(context: Context): List<File> {
        val dbDir = File(context.applicationInfo.dataDir, "databases")
        if (!dbDir.isDirectory) return emptyList()
        return dbDir.listFiles()?.filter { file ->
            file.isFile && file.name.lowercase(Locale.US).startsWith("webview")
        }.orEmpty()
    }

    /**
     * Reads exact byte size and file count on disk without initializing WebView.
     */
    suspend fun measureStorage(context: Context): BrowserStorageStats = withContext(Dispatchers.IO) {
        var cacheBytes = 0L
        var webViewBytes = 0L
        var files = 0

        cacheRoots(context).forEach { dir ->
            val (b, c) = measureTree(dir)
            cacheBytes += b
            files += c
        }
        webViewRoots(context).forEach { dir ->
            val (b, c) = measureTree(dir)
            webViewBytes += b
            files += c
        }
        webViewDatabaseFiles(context).forEach { file ->
            if (file.exists()) {
                webViewBytes += file.length().coerceAtLeast(0L)
                files += 1
            }
        }

        BrowserStorageStats(
            totalBytes = cacheBytes + webViewBytes,
            cacheBytes = cacheBytes,
            webViewDataBytes = webViewBytes,
            fileCount = files,
            measured = true,
        )
    }

    /**
     * Destroys the active WebView (if provided), clears cookies/WebStorage/history/cache
     * via Android WebKit APIs, deletes all WebView & cache directories on disk, and
     * re-measures exact remaining bytes.
     */
    suspend fun wipeAllBrowserData(
        context: Context,
        webView: WebView?,
    ): BrowserCleanResult {
        val appContext = context.applicationContext
        val before = measureStorage(appContext)

        // 1. Clear live WebView, Cookies, WebStorage, and WebViewDatabase on the Main thread.
        withContext(Dispatchers.Main) {
            webView?.let { wv ->
                runCatching {
                    wv.stopLoading()
                    wv.onPause()
                    wv.clearCache(true)
                    wv.clearHistory()
                    wv.clearFormData()
                    wv.clearSslPreferences()
                    wv.loadUrl("about:blank")
                    wv.removeAllViews()
                    wv.destroy()
                }
            }

            // Only invoke WebStorage/CookieManager/WebViewDatabase if WebView exists on disk
            // or was active in this session, avoiding creating empty profile files unnecessarily.
            if (webView != null || before.webViewDataBytes > 0L) {
                runCatching {
                    WebStorage.getInstance().deleteAllData()
                }
                clearCookiesAwait()
                runCatching {
                    val db = WebViewDatabase.getInstance(appContext)
                    db.clearFormData()
                    @Suppress("DEPRECATION")
                    db.clearHttpAuthUsernamePassword()
                }
            }
        }

        // 2. Delete actual cache & WebView profile files on disk (IO thread).
        val deletedItems = withContext(Dispatchers.IO) {
            var deleted = 0
            cacheRoots(appContext).forEach { dir ->
                deleted += clearDirectoryContents(dir)
            }
            webViewRoots(appContext).forEach { dir ->
                deleted += clearDirectoryContents(dir)
            }
            webViewDatabaseFiles(appContext).forEach { file ->
                if (file.exists() && runCatching { file.delete() }.getOrDefault(false)) {
                    deleted += 1
                }
            }
            deleted
        }

        // 3. Re-measure real remaining bytes on disk.
        val after = measureStorage(appContext)
        val freed = (before.totalBytes - after.totalBytes).coerceAtLeast(0L)

        // Gentle non-blocking hint to reclaim freed Java heap objects.
        if (webView != null || deletedItems > 0) {
            runCatching { Runtime.getRuntime().gc() }
        }

        return BrowserCleanResult(
            beforeBytes = before.totalBytes,
            afterBytes = after.totalBytes,
            freedBytes = freed,
            deletedItems = deletedItems,
            remainingFiles = after.fileCount,
        )
    }

    private suspend fun clearCookiesAwait() {
        val manager = runCatching { CookieManager.getInstance() }.getOrNull() ?: return
        withTimeoutOrNull(1500L) {
            suspendCancellableCoroutine { cont ->
                runCatching {
                    manager.removeSessionCookies(null)
                    manager.removeAllCookies {
                        runCatching { manager.flush() }
                        if (cont.isActive) cont.resume(Unit)
                    }
                }.onFailure {
                    if (cont.isActive) cont.resume(Unit)
                }
            }
        }
        runCatching { manager.flush() }
    }

    private fun measureTree(root: File): Pair<Long, Int> {
        if (!root.exists()) return 0L to 0
        if (root.isFile) return root.length().coerceAtLeast(0L) to 1
        var bytes = 0L
        var count = 0
        val stack = ArrayDeque<File>()
        stack.addLast(root)
        while (stack.isNotEmpty()) {
            val current = stack.removeLast()
            val children = runCatching { current.listFiles() }.getOrNull() ?: continue
            for (child in children) {
                if (child.isDirectory) {
                    stack.addLast(child)
                } else {
                    bytes += child.length().coerceAtLeast(0L)
                    count += 1
                }
            }
        }
        return bytes to count
    }

    /**
     * Deletes every file and subfolder inside [root] while keeping [root] itself.
     * Uses canonical-path checks so deletion can never escape the intended directory.
     */
    private fun clearDirectoryContents(root: File): Int {
        if (!root.exists() || !root.isDirectory) return 0
        val rootCanonical = runCatching { root.canonicalPath }.getOrNull() ?: return 0
        val children = runCatching { root.listFiles() }.getOrNull() ?: return 0
        var deleted = 0
        for (child in children) {
            deleted += deleteRecursivelySafe(child, rootCanonical)
        }
        return deleted
    }

    private fun deleteRecursivelySafe(target: File, allowedRootCanonical: String): Int {
        val targetCanonical = runCatching { target.canonicalPath }.getOrNull() ?: return 0
        val prefix = if (allowedRootCanonical.endsWith(File.separator)) {
            allowedRootCanonical
        } else {
            allowedRootCanonical + File.separator
        }
        if (!targetCanonical.startsWith(prefix)) return 0

        var deleted = 0
        if (target.isDirectory) {
            val children = runCatching { target.listFiles() }.getOrNull().orEmpty()
            for (child in children) {
                deleted += deleteRecursivelySafe(child, allowedRootCanonical)
            }
        }
        if (runCatching { target.delete() }.getOrDefault(false)) {
            deleted += 1
        }
        return deleted
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        val kb = bytes / 1024.0
        if (kb < 1.0) return "$bytes B"
        val mb = kb / 1024.0
        if (mb < 1.0) return String.format(Locale.US, "%.0f KB", kb)
        val gb = mb / 1024.0
        if (gb < 1.0) return String.format(Locale.US, "%.1f MB", mb)
        return String.format(Locale.US, "%.2f GB", gb)
    }
}
