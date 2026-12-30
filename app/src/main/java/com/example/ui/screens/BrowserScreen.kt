package com.example.ui.screens

import android.annotation.SuppressLint
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.BrowserCleanResult
import com.example.data.BrowserCleaner
import com.example.data.BrowserStorageStats
import com.example.data.DashPreferences
import com.example.data.OPENDASH_GITHUB_URL
import com.example.data.VehicleTelemetry
import com.example.data.formatSpeed
import com.example.ui.theme.ArchivoFamily
import com.example.ui.theme.BarlowCondensedFamily
import com.example.ui.theme.ChakraPetchFamily
import com.example.ui.theme.DashPalette
import java.net.URLEncoder

private data class QuickWebApp(
    val title: String,
    val subtitle: String,
    val url: String,
    val icon: ImageVector,
    val tintHex: Long,
    val tag: String,
)

private val QuickApps = listOf(
    QuickWebApp("YouTube", "Music & video player", "https://m.youtube.com", Icons.Default.PlayArrow, 0xFFFF3B4E, "app_youtube"),
    QuickWebApp("Google", "Web search & browser", "https://www.google.com", Icons.Default.Public, 0xFF78AEFF, "app_google"),
    QuickWebApp("Maps", "Navigation & traffic", "https://maps.google.com", Icons.Default.Map, 0xFF35D39E, "app_maps"),
    QuickWebApp("Spotify Web", "Playlists & podcasts", "https://open.spotify.com", Icons.Default.MusicNote, 0xFF2ED573, "app_spotify"),
    QuickWebApp("Weather", "Live local forecast", "https://www.accuweather.com", Icons.Default.WbSunny, 0xFFFFC53D, "app_weather"),
    QuickWebApp("OpenDash", "GitHub source repo", OPENDASH_GITHUB_URL, Icons.Default.Code, 0xFFD65CFF, "app_github"),
)

/**
 * Validates and normalizes user-entered URLs strictly to HTTPS/HTTP.
 * Rejects dangerous schemes like file://, javascript:, content:, and data:.
 */
private fun resolveSafeWebUrl(input: String): String? {
    val trimmed = input.trim()
    if (trimmed.isEmpty()) return null
    val lower = trimmed.lowercase()
    if (lower.startsWith("javascript:") ||
        lower.startsWith("file:") ||
        lower.startsWith("content:") ||
        lower.startsWith("data:") ||
        lower.startsWith("about:")
    ) {
        return null
    }
    return when {
        lower.startsWith("https://") -> trimmed
        lower.startsWith("http://") -> "https://" + trimmed.removePrefix("http://").removePrefix("HTTP://")
        trimmed.contains(".") && !trimmed.contains(" ") -> "https://$trimmed"
        else -> "https://www.google.com/search?q=" + URLEncoder.encode(trimmed, "UTF-8")
    }
}

private fun isAllowedNavigationScheme(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    val lower = url.lowercase()
    return lower.startsWith("https://") || lower.startsWith("http://")
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun BrowserScreen(
    telemetry: VehicleTelemetry,
    prefs: DashPreferences,
    palette: DashPalette,
    accent: Color,
    browserStorage: BrowserStorageStats,
    isCleaning: Boolean,
    lastCleanResult: BrowserCleanResult?,
    onRefreshStorage: () -> Unit,
    onWipeAllData: (WebView?) -> Unit,
    onToggleAutoClean: (Boolean) -> Unit,
    onBackToRide: () -> Unit,
    onToast: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    var activeUrl by remember { mutableStateOf<String?>(null) }
    var urlBarText by remember { mutableStateOf("") }
    var pageTitle by remember { mutableStateOf("Apps & Browser") }
    var loadProgress by remember { mutableIntStateOf(0) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var fullscreenView by remember { mutableStateOf<View?>(null) }
    var fullscreenCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    var showWipeConfirmDialog by remember { mutableStateOf(false) }

    val latestAutoClean by rememberUpdatedState(prefs.autoCleanBrowser)
    val speedText = "${formatSpeed(telemetry.speedKmh, prefs.useMiles)} ${if (prefs.useMiles) "MPH" else "KM/H"}"

    LaunchedEffect(activeUrl) {
        onRefreshStorage()
    }

    fun closeWebViewAndFreeRam(forceWipe: Boolean = false) {
        fullscreenCallback?.onCustomViewHidden()
        fullscreenView = null
        fullscreenCallback = null
        val wv = webViewRef
        webViewRef = null
        activeUrl = null
        loadProgress = 0
        urlBarText = ""
        pageTitle = "Apps & Browser"

        if (forceWipe || latestAutoClean) {
            onWipeAllData(wv)
        } else {
            wv?.let { view ->
                runCatching {
                    view.stopLoading()
                    view.onPause()
                    view.clearHistory()
                    view.loadUrl("about:blank")
                    view.removeAllViews()
                    view.destroy()
                }
            }
            onRefreshStorage()
            onToast("WebView closed — RAM freed (auto-wipe OFF)")
        }
    }

    // Back button exits fullscreen -> navigates web history -> returns to app launcher
    BackHandler(enabled = fullscreenView != null || activeUrl != null) {
        when {
            fullscreenView != null -> {
                fullscreenCallback?.onCustomViewHidden()
                fullscreenView = null
                fullscreenCallback = null
            }
            webViewRef?.canGoBack() == true -> webViewRef?.goBack()
            else -> closeWebViewAndFreeRam()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            val wv = webViewRef
            webViewRef = null
            if (wv != null) {
                if (latestAutoClean) {
                    onWipeAllData(wv)
                } else {
                    runCatching {
                        wv.stopLoading()
                        wv.onPause()
                        wv.destroy()
                    }
                }
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Persistent OpenDash "Dash Island" keeping speed & battery visible during YT/Web
            Surface(
                color = palette.inkLift,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { onBackToRide() },
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(accent),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = speedText,
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = palette.bone,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "${telemetry.socPct.toInt()}% BAT",
                            fontFamily = BarlowCondensedFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 12.sp,
                            color = palette.ash,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Memory,
                            contentDescription = "RAM usage",
                            tint = palette.ash,
                            modifier = Modifier.size(14.dp),
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = "${telemetry.appRamUsedMb}MB",
                            fontFamily = ChakraPetchFamily,
                            fontSize = 11.sp,
                            color = palette.ash,
                        )
                        if (activeUrl != null) {
                            Spacer(Modifier.width(6.dp))
                            Surface(
                                color = palette.critical.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, palette.critical.copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("wipe_browser_storage_button")
                                    .clickable(enabled = !isCleaning) { closeWebViewAndFreeRam(forceWipe = true) },
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteSweep,
                                        contentDescription = "Close and wipe all browser data",
                                        tint = palette.critical,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Spacer(Modifier.width(3.dp))
                                    Text(
                                        text = "WIPE",
                                        fontFamily = BarlowCondensedFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp,
                                        color = palette.critical,
                                    )
                                }
                            }
                            Spacer(Modifier.width(4.dp))
                            Surface(
                                color = palette.slate.copy(alpha = 0.55f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("free_ram_close_web_button")
                                    .clickable(enabled = !isCleaning) { closeWebViewAndFreeRam(forceWipe = false) },
                            ) {
                                Text(
                                    text = "CLOSE",
                                    fontFamily = BarlowCondensedFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = palette.bone,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }
                }
            }

            // Address / Search bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                OutlinedTextField(
                    value = urlBarText,
                    onValueChange = { urlBarText = it },
                    placeholder = { Text("Enter URL or search YouTube/Web...", color = palette.ash, fontSize = 12.sp) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(
                        onGo = {
                            val safe = resolveSafeWebUrl(urlBarText)
                            if (safe != null) {
                                activeUrl = safe
                                webViewRef?.loadUrl(safe)
                            } else {
                                onToast("Only HTTPS/HTTP websites are allowed")
                            }
                        },
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accent,
                        unfocusedBorderColor = palette.slate,
                        focusedTextColor = palette.bone,
                        unfocusedTextColor = palette.bone,
                        focusedContainerColor = palette.inkLift,
                        unfocusedContainerColor = palette.inkLift,
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("browser_url_input"),
                )
                IconButton(
                    onClick = {
                        val safe = resolveSafeWebUrl(urlBarText)
                        if (safe != null) {
                            activeUrl = safe
                            webViewRef?.loadUrl(safe)
                        } else {
                            onToast("Enter a valid HTTPS URL or search")
                        }
                    },
                    modifier = Modifier.testTag("browser_go_button"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Go", tint = accent)
                }
            }

            if (activeUrl == null) {
                // Lightweight zero-RAM Launcher screen until user actually opens YT or a site
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        color = palette.warning.copy(alpha = 0.14f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, palette.warning.copy(alpha = 0.45f)),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = palette.warning, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Use YouTube & Browser only when parked or by a passenger. WebView stays unloaded until tapped to save Ola S1 RAM.",
                                fontFamily = ArchivoFamily,
                                fontSize = 11.sp,
                                color = palette.bone,
                                lineHeight = 15.sp,
                            )
                        }
                    }

                    Text(
                        text = "QUICK LAUNCH (YOUTUBE & WEB)",
                        fontFamily = BarlowCondensedFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        letterSpacing = 1.4.sp,
                        color = palette.ash,
                    )

                    QuickApps.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            pair.forEach { app ->
                                val tint = Color(app.tintHex)
                                Surface(
                                    color = palette.inkLift,
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.dp, palette.slate),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag(app.tag)
                                        .clickable {
                                            urlBarText = app.url
                                            activeUrl = app.url
                                        },
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(tint.copy(alpha = 0.18f)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(app.icon, contentDescription = app.title, tint = tint, modifier = Modifier.size(22.dp))
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        Column {
                                            Text(
                                                text = app.title,
                                                fontFamily = ArchivoFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 14.sp,
                                                color = palette.bone,
                                                maxLines = 1,
                                            )
                                            Text(
                                                text = app.subtitle,
                                                fontFamily = ArchivoFamily,
                                                fontSize = 11.sp,
                                                color = palette.ash,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Real storage & full browser wipe card
                    BrowserStorageResetCard(
                        stats = browserStorage,
                        isCleaning = isCleaning,
                        lastResult = lastCleanResult,
                        autoCleanEnabled = prefs.autoCleanBrowser,
                        palette = palette,
                        accent = accent,
                        onToggleAutoClean = onToggleAutoClean,
                        onRefresh = onRefreshStorage,
                        onRequestWipe = { showWipeConfirmDialog = true },
                    )

                    // Helpful note about YouTube playback optimization
                    Surface(
                        color = palette.inkLift,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, palette.slate),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Lightweight Web Engine",
                                fontFamily = ArchivoFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = accent,
                            )
                            Text(
                                text = "• HTTPS-only navigation with blocked file/script schemes\n• Zero background RAM usage when on Ride tab\n• Tap WIPE anytime to delete cookies, cache, history & IndexedDB",
                                fontFamily = ArchivoFamily,
                                fontSize = 12.sp,
                                color = palette.ash,
                                lineHeight = 17.sp,
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            } else {
                // Active Browser Toolbar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { if (webViewRef?.canGoBack() == true) webViewRef?.goBack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = palette.bone, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = { if (webViewRef?.canGoForward() == true) webViewRef?.goForward() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Forward", tint = palette.bone, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = { webViewRef?.reload() }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Reload", tint = palette.bone, modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = { closeWebViewAndFreeRam() }) {
                        Icon(Icons.Default.Home, contentDescription = "Launcher home", tint = accent, modifier = Modifier.size(20.dp))
                    }
                    Text(
                        text = pageTitle,
                        fontFamily = ArchivoFamily,
                        fontSize = 12.sp,
                        color = palette.ash,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(horizontal = 4.dp),
                    )
                }

                if (loadProgress in 1..99) {
                    LinearProgressIndicator(
                        progress = { loadProgress / 100f },
                        color = accent,
                        trackColor = palette.slate,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp),
                    )
                }

                // Embedded hardened WebView supporting YouTube HTML5 fullscreen
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT,
                            )
                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                mediaPlaybackRequiresUserGesture = false
                                loadWithOverviewMode = true
                                useWideViewPort = true
                                builtInZoomControls = false
                                displayZoomControls = false
                                // Hardened security settings
                                allowFileAccess = false
                                allowContentAccess = false
                                setSupportMultipleWindows(false)
                                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                cacheMode = WebSettings.LOAD_DEFAULT
                            }
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?,
                                ): Boolean {
                                    val uriStr = request?.url?.toString()
                                    return if (isAllowedNavigationScheme(uriStr)) {
                                        false
                                    } else {
                                        onToast("Blocked unsafe link scheme")
                                        true
                                    }
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    if (url != null && url != "about:blank") {
                                        urlBarText = url
                                    }
                                }
                            }
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    loadProgress = newProgress
                                }

                                override fun onReceivedTitle(view: WebView?, title: String?) {
                                    if (!title.isNullOrBlank()) pageTitle = title
                                }

                                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                                    if (fullscreenView != null) {
                                        callback?.onCustomViewHidden()
                                        return
                                    }
                                    fullscreenView = view
                                    fullscreenCallback = callback
                                }

                                override fun onHideCustomView() {
                                    fullscreenView = null
                                    fullscreenCallback?.onCustomViewHidden()
                                    fullscreenCallback = null
                                }
                            }
                            activeUrl?.let { loadUrl(it) }
                            webViewRef = this
                        }
                    },
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                )
            }
        }

        // Fullscreen YouTube video container overlay
        val fsView = fullscreenView
        if (fsView != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
            ) {
                AndroidView(
                    factory = { ctx ->
                        FrameLayout(ctx).apply {
                            (fsView.parent as? ViewGroup)?.removeView(fsView)
                            addView(
                                fsView,
                                FrameLayout.LayoutParams(
                                    FrameLayout.LayoutParams.MATCH_PARENT,
                                    FrameLayout.LayoutParams.MATCH_PARENT,
                                ),
                            )
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
                IconButton(
                    onClick = {
                        fullscreenCallback?.onCustomViewHidden()
                        fullscreenView = null
                        fullscreenCallback = null
                    },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .background(Color.Black.copy(alpha = 0.6f), CircleShape),
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Exit fullscreen", tint = Color.White)
                }
            }
        }

        if (showWipeConfirmDialog) {
            AlertDialog(
                onDismissRequest = { showWipeConfirmDialog = false },
                containerColor = palette.inkLift,
                titleContentColor = palette.bone,
                textContentColor = palette.ash,
                icon = {
                    Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = palette.critical)
                },
                title = {
                    Text(
                        text = "Wipe All YT / Browser Data?",
                        fontFamily = ArchivoFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                    )
                },
                text = {
                    Text(
                        text = "This permanently deletes real browser files on disk (${BrowserCleaner.formatBytes(browserStorage.totalBytes)} across ${browserStorage.fileCount} files):\n\n" +
                            "• Cookies & YouTube login sessions\n" +
                            "• Cache, GPUCache & code cache\n" +
                            "• History, form data & SSL prefs\n" +
                            "• LocalStorage, IndexedDB & Service Workers\n\n" +
                            "Your OpenDash themes, presets, Read-Only Safety Lock, and saved scooter address stay completely untouched.",
                        fontFamily = ArchivoFamily,
                        fontSize = 13.sp,
                        lineHeight = 18.sp,
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showWipeConfirmDialog = false
                            closeWebViewAndFreeRam(forceWipe = true)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.critical,
                            contentColor = Color.White,
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.testTag("confirm_wipe_browser_button"),
                    ) {
                        Text("WIPE NOW", fontFamily = BarlowCondensedFamily, fontWeight = FontWeight.Bold, letterSpacing = 0.9.sp)
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = { showWipeConfirmDialog = false },
                        modifier = Modifier.testTag("cancel_wipe_browser_button"),
                    ) {
                        Text("Cancel", color = palette.bone, fontFamily = ArchivoFamily)
                    }
                },
            )
        }
    }
}

@Composable
private fun BrowserStorageResetCard(
    stats: BrowserStorageStats,
    isCleaning: Boolean,
    lastResult: BrowserCleanResult?,
    autoCleanEnabled: Boolean,
    palette: DashPalette,
    accent: Color,
    onToggleAutoClean: (Boolean) -> Unit,
    onRefresh: () -> Unit,
    onRequestWipe: () -> Unit,
) {
    val hasData = stats.totalBytes > 0L || stats.fileCount > 0
    val sizeColor = when {
        stats.totalBytes >= 50L * 1024L * 1024L -> palette.critical
        stats.totalBytes >= 15L * 1024L * 1024L -> palette.warning
        hasData -> accent
        else -> palette.eco
    }

    Surface(
        color = palette.inkLift,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, if (hasData) palette.critical.copy(alpha = 0.4f) else palette.eco.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.DeleteSweep,
                        contentDescription = null,
                        tint = sizeColor,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "SCOOTER STORAGE CLEANER",
                            fontFamily = BarlowCondensedFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            letterSpacing = 1.1.sp,
                            color = palette.bone,
                        )
                        Text(
                            text = if (!stats.measured) {
                                "Measuring real disk usage..."
                            } else {
                                "Cache ${BrowserCleaner.formatBytes(stats.cacheBytes)} · Web ${BrowserCleaner.formatBytes(stats.webViewDataBytes)}"
                            },
                            fontFamily = ArchivoFamily,
                            fontSize = 11.sp,
                            color = palette.ash,
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = BrowserCleaner.formatBytes(stats.totalBytes),
                            fontFamily = ChakraPetchFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = sizeColor,
                        )
                        Text(
                            text = "${stats.fileCount} files",
                            fontFamily = ArchivoFamily,
                            fontSize = 10.sp,
                            color = palette.ash,
                        )
                    }
                    IconButton(onClick = onRefresh, enabled = !isCleaning) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh browser storage size",
                            tint = palette.ash,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }

            if (lastResult != null) {
                Surface(
                    color = palette.eco.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, palette.eco.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Last wipe: freed ${BrowserCleaner.formatBytes(lastResult.freedBytes)} " +
                            "(${lastResult.deletedItems} items) · ${BrowserCleaner.formatBytes(lastResult.afterBytes)} left on disk",
                        fontFamily = ArchivoFamily,
                        fontSize = 11.sp,
                        color = palette.eco,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = "Auto-wipe after closing YT / Web",
                        fontFamily = ArchivoFamily,
                        fontWeight = FontWeight.Medium,
                        fontSize = 12.sp,
                        color = palette.bone,
                    )
                    Text(
                        text = if (autoCleanEnabled) "Deletes all cache, cookies & logins on close" else "Keeps login & cache until you tap Wipe",
                        fontFamily = ArchivoFamily,
                        fontSize = 11.sp,
                        color = palette.ash,
                    )
                }
                Switch(
                    checked = autoCleanEnabled,
                    onCheckedChange = onToggleAutoClean,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.Black,
                        checkedTrackColor = palette.eco,
                        uncheckedThumbColor = palette.ash,
                        uncheckedTrackColor = palette.slate,
                    ),
                    modifier = Modifier.testTag("toggle_auto_clean_browser"),
                )
            }

            Button(
                onClick = onRequestWipe,
                enabled = !isCleaning,
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.critical,
                    contentColor = Color.White,
                    disabledContainerColor = palette.slate,
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("wipe_browser_launcher_button"),
            ) {
                if (isCleaning) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "WIPING REAL STORAGE...",
                        fontFamily = BarlowCondensedFamily,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.0.sp,
                    )
                } else {
                    Icon(Icons.Default.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (hasData) "WIPE ALL & RESET (${BrowserCleaner.formatBytes(stats.totalBytes)})" else "WIPE ALL & RESET (CHECKED CLEAN)",
                        fontFamily = BarlowCondensedFamily,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.0.sp,
                    )
                }
            }
        }
    }
}

