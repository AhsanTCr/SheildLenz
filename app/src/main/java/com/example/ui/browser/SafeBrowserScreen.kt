package com.example.ui.browser

import android.Manifest
import android.app.DownloadManager
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.ServiceWorkerClient
import android.webkit.ServiceWorkerController
import android.webkit.SslErrorHandler
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddHome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DesktopWindows
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FileOpen
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Upgrade
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.blocking.overlay.SystemOverlayController
import com.example.core.alerts.DiscreetAlertFormatter
import com.example.core.audio.AegisSoundEffects
import com.example.data.preferences.AegisPreferences
import com.example.data.repository.BlockedDnsLogRepository
import com.example.data.repository.ProtectionRepository
import com.example.services.protection.AegisLockdownService
import com.example.ui.components.SafeBrowserBrandIcon
import com.example.ui.components.SheildlenzBackdrop
import com.example.ui.components.vipAnimatedCorners
import com.example.ui.theme.AegisCardBorder
import com.example.ui.theme.AegisChampagneGold
import com.example.ui.theme.AegisChampagneSoft
import com.example.ui.theme.AegisElectricBlue
import com.example.ui.theme.AegisEmeraldTeal
import com.example.ui.theme.AegisGoldBorder
import com.example.ui.theme.AegisLavenderBorder
import com.example.ui.theme.AegisLavenderSoft
import com.example.ui.theme.AegisOnPrimaryWhite
import com.example.ui.theme.AegisPrimaryCyan
import com.example.ui.theme.AegisPurple
import com.example.ui.theme.AegisTextPrimary
import com.example.ui.theme.AegisTextSecondary
import com.example.ui.theme.AegisWarningAmber
import com.example.ui.theme.ClassicalBodyFont
import com.example.ui.theme.ClassicalDisplayFont
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference

private data class PendingSitePermissionPrompt(
    val origin: String,
    val type: SitePermissionType,
    val webRequest: PermissionRequest? = null,
    val geoCallback: GeolocationPermissions.Callback? = null
)

@Composable
fun SafeBrowserScreen(
    preferences: AegisPreferences,
    protectionRepo: ProtectionRepository,
    blockedDnsLogRepo: BlockedDnsLogRepository,
    overlayController: SystemOverlayController,
    pendingExternalUrl: String? = null,
    onConsumePendingUrl: () -> Unit = {},
    isStandaloneWindow: Boolean = false,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    val telemetry by protectionRepo.telemetry.collectAsState()
    val customDomains by preferences.customBlockedDomains.collectAsState()
    val customKeywords by preferences.customBlockedKeywords.collectAsState()
    val blockAdult by preferences.blockExplicitAdult.collectAsState()
    val blockGambling by preferences.blockGamblingKeywords.collectAsState()
    val smartSafeActive by preferences.smartSafeSearchEnabled.collectAsState()
    val safeSearchPacks by preferences.safeSearchPacks.collectAsState()
    val discreetMode by preferences.discreetBlockingScreenMode.collectAsState()
    val fullBrowserInstalled by preferences.fullBrowserEngineInstalled.collectAsState()
    val desktopDefault by preferences.browserDesktopModeDefault.collectAsState()
    val bookmarksJson by preferences.browserBookmarksJson.collectAsState()
    val historyJson by preferences.browserHistoryJson.collectAsState()
    val downloadsJson by preferences.browserDownloadsJson.collectAsState()
    val chromeImportedCount by preferences.chromeImportedFileCount.collectAsState()
    val chromeComponentsCached by preferences.chromeComponentsAutoCached.collectAsState()
    val chromeCachedCount by preferences.chromeCachedComponentCount.collectAsState()
    val searchEngine by preferences.browserSearchEngine.collectAsState()
    val adBlockEnabled by preferences.browserAdBlockEnabled.collectAsState()
    val popupsBlocked by preferences.browserPopupsBlocked.collectAsState()
    val javaScriptEnabled by preferences.browserJavaScriptEnabled.collectAsState()
    val sitePermissionsJson by preferences.browserSitePermissionsJson.collectAsState()
    val homeUrl by preferences.browserHomeUrl.collectAsState()
    val preloadedSitesJson by preferences.browserPreloadedSitesJson.collectAsState()
    val preloadAutoSync by preferences.browserPreloadAutoSync.collectAsState()
    val visitedScreensJson by preferences.browserVisitedScreensJson.collectAsState()
    val homeAliasEnabledPref by preferences.browserLauncherAliasEnabled.collectAsState()
    val chromeImportTreeUri by preferences.chromeImportTreeUri.collectAsState()
    val masterPowerEnabled by preferences.masterPowerEnabled.collectAsState()
    val shieldDesiredActive by preferences.isShieldDesiredActive.collectAsState()
    val studyModeActive by preferences.studyModeEnabled.collectAsState()

    val isSheildlenzActive = masterPowerEnabled &&
        (telemetry.isProtectionEnabled || shieldDesiredActive || (studyModeActive && preferences.isStudySessionActive()))

    val latestShieldActive by rememberUpdatedState(isSheildlenzActive)
    val latestDiscreetMode by rememberUpdatedState(discreetMode)
    val latestCustomDomains by rememberUpdatedState(customDomains)
    val latestCustomKeywords by rememberUpdatedState(customKeywords)
    val latestPacks by rememberUpdatedState(safeSearchPacks)
    val latestSitePermissionsJson by rememberUpdatedState(sitePermissionsJson)

    val bookmarks = remember(bookmarksJson) { SafeBrowserFilterHelper.deserializeBookmarks(bookmarksJson) }
    val historyEntries = remember(historyJson) { SafeBrowserFilterHelper.deserializeHistory(historyJson) }
    val downloadItems = remember(downloadsJson) { SafeBrowserFilterHelper.deserializeDownloads(downloadsJson) }
    val preloadedSites = remember(preloadedSitesJson) {
        SakeAuraSitePreloader.deserializePreloadedSites(preloadedSitesJson)
    }
    val visitedScreens = remember(visitedScreensJson) {
        SafeBrowserFilterHelper.deserializeVisitedScreens(visitedScreensJson)
    }

    var isDefaultBrowserHeld by remember { mutableStateOf(HomeShortcutHelper.isDefaultBrowserRoleHeld(context)) }
    var homeAliasActive by remember {
        mutableStateOf(homeAliasEnabledPref || HomeShortcutHelper.isLauncherAliasEnabled(context))
    }

    LaunchedEffect(Unit) {
        SakeAuraSitePreloader.prewarmEngine(context, preferences)
        HomeShortcutHelper.pushDynamicBrowserShortcut(context)
    }

    val webViewHolder = remember { arrayOfNulls<WebView>(1) }
    val webViewPool = remember { LinkedHashMap<String, WebView>() }
    val incognitoWebViewPool = remember { LinkedHashMap<String, WebView>() }
    val tabUrlsRef = remember { ConcurrentHashMap<String, String>() }
    val tabSawAuthHostMap = remember { ConcurrentHashMap<String, Boolean>() }

    DisposableEffect(lifecycleOwner, context) {
        val obs = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    isDefaultBrowserHeld = HomeShortcutHelper.isDefaultBrowserRoleHeld(context)
                    homeAliasActive = preferences.browserLauncherAliasEnabled.value ||
                        HomeShortcutHelper.isLauncherAliasEnabled(context)
                    runCatching {
                        webViewHolder[0]?.onResume()
                        webViewHolder[0]?.resumeTimers()
                    }
                }
                Lifecycle.Event.ON_PAUSE -> {
                    runCatching { webViewHolder[0]?.onPause() }
                    runCatching { CookieManager.getInstance().flush() }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }

    val initialSession = remember {
        val restored = SafeBrowserFilterHelper.deserializeTabs(preferences.browserOpenTabsJson.value)
        val configuredHome = preferences.browserHomeUrl.value.trim()
        if (restored.isNotEmpty()) {
            val savedActive = preferences.browserActiveTabId.value
            val targetId = restored.firstOrNull { it.id == savedActive }?.id ?: restored.first().id
            restored to targetId
        } else if (configuredHome.isNotBlank() &&
            (configuredHome.startsWith("http://", true) || configuredHome.startsWith("https://", true))
        ) {
            val host = runCatching { Uri.parse(configuredHome).host?.removePrefix("www.") }.getOrNull() ?: "Home"
            val t = BrowserTabState(
                title = host,
                url = configuredHome,
                desktopMode = desktopDefault,
                isNewTabPage = false
            )
            listOf(t) to t.id
        } else {
            val t = BrowserTabState(
                title = "SakeAura",
                url = searchEngine.homeUrl,
                desktopMode = desktopDefault
            )
            listOf(t) to t.id
        }
    }
    var tabs by remember { mutableStateOf(initialSession.first) }
    var activeTabId by remember { mutableStateOf(initialSession.second) }
    val activeTab = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()

    LaunchedEffect(tabs, activeTabId) {
        val serialized = SafeBrowserFilterHelper.serializeTabs(tabs)
        val persistActiveId = tabs.firstOrNull { it.id == activeTabId && !it.isIncognito }?.id
            ?: tabs.firstOrNull { !it.isIncognito }?.id.orEmpty()
        preferences.setBrowserOpenTabsSession(serialized, persistActiveId)
    }

    val filterSnapshotRef = remember { AtomicReference(BrowserFilterSnapshot()) }
    SideEffect {
        filterSnapshotRef.set(
            BrowserFilterSnapshot(
                isSheildlenzActive = isSheildlenzActive,
                discreetMode = discreetMode,
                customDomains = customDomains,
                customKeywords = customKeywords,
                safeSearchPacks = safeSearchPacks,
                adBlockEnabled = adBlockEnabled,
                sitePermissionsJson = sitePermissionsJson,
                activeTabId = activeTab.id,
                isIncognito = activeTab.isIncognito,
                activeTabUrl = activeTab.url
            )
        )
    }

    var urlInput by remember(activeTab.id) {
        mutableStateOf(if (activeTab.isNewTabPage) "" else activeTab.url)
    }
    val tabProgressMap = remember { mutableStateMapOf<String, Int>() }
    val blockedStateByTab = remember { mutableStateMapOf<String, BlockedState>() }
    val pageLoadErrorByTab = remember { mutableStateMapOf<String, Pair<String, String>>() }
    var quietNoticeBanner by remember { mutableStateOf<String?>(null) }
    var preloadPromptBanner by remember { mutableStateOf<ScreenPreloadSuggestion?>(null) }
    val dismissedPreloadPromptUrls = remember { mutableSetOf<String>() }
    var activeSheet by remember { mutableStateOf(BrowserDrawerSheet.NONE) }
    var showFindBar by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var defaultUserAgent by remember { mutableStateOf<String?>(null) }
    var webViewRecoveryEpoch by remember { mutableIntStateOf(0) }
    var lastRendererCrashElapsedMs by remember { mutableLongStateOf(0L) }

    var showUpgradeConfirmDialog by remember { mutableStateOf(false) }
    var isUpgradingEngine by remember { mutableStateOf(false) }
    var upgradeProgress by remember { mutableFloatStateOf(0f) }
    var isFullScreen by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showTabGridDialog by remember { mutableStateOf(false) }
    var showSitePermissionsDialog by remember { mutableStateOf(false) }
    var showBrowserSettingsDialog by remember { mutableStateOf(false) }
    var showChromeImportGuidedDialog by remember { mutableStateOf(false) }

    var pendingFileChooserCallback by remember { mutableStateOf<ValueCallback<Array<Uri>>?>(null) }
    var pendingSitePrompt by remember { mutableStateOf<PendingSitePermissionPrompt?>(null) }
    var pendingRuntimePermissionCallback by remember { mutableStateOf<((Boolean) -> Unit)?>(null) }
    var customFullscreenView by remember { mutableStateOf<View?>(null) }
    var customFullscreenCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    var popupWebView by remember { mutableStateOf<WebView?>(null) }
    var popupTitle by remember { mutableStateOf("Sign In") }
    var popupUrl by remember { mutableStateOf("") }

    val latestActiveTabId by rememberUpdatedState(activeTab.id)
    val latestActiveTabIncognito by rememberUpdatedState(activeTab.isIncognito)
    val latestTabs by rememberUpdatedState(tabs)

    val recordHistory: (String, String) -> Unit = remember {
        { url, title ->
            if (!latestActiveTabIncognito &&
                (url.startsWith("http://", true) || url.startsWith("https://", true))
            ) {
                val cleanTitle = title.ifBlank { Uri.parse(url).host ?: "Web Page" }
                val existing = SafeBrowserFilterHelper.deserializeHistory(preferences.browserHistoryJson.value)
                val updated = listOf(BrowserHistoryEntry(url = url, title = cleanTitle)) +
                    existing.filterNot { it.url == url && System.currentTimeMillis() - it.visitedAtMillis < 10_000L }
                preferences.setBrowserHistoryJson(SafeBrowserFilterHelper.serializeHistory(updated))
            }
        }
    }

    val recordDownload: (BrowserDownloadItem) -> Unit = remember {
        { item ->
            val existing = SafeBrowserFilterHelper.deserializeDownloads(preferences.browserDownloadsJson.value)
            preferences.setBrowserDownloadsJson(
                SafeBrowserFilterHelper.serializeDownloads(listOf(item) + existing)
            )
        }
    }

    fun getPooledWebView(tabId: String): WebView? =
        webViewPool[tabId] ?: incognitoWebViewPool[tabId]

    fun closePopupWebView() {
        val pw = popupWebView ?: return
        popupWebView = null
        popupTitle = "Sign In"
        popupUrl = ""
        runCatching {
            pw.stopLoading()
            pw.webChromeClient = null
            (pw.parent as? ViewGroup)?.removeView(pw)
            pw.removeAllViews()
            pw.destroy()
        }
        runCatching { CookieManager.getInstance().flush() }
    }

    fun destroyPooledWebView(tabId: String) {
        tabUrlsRef.remove(tabId)
        tabSawAuthHostMap.remove(tabId)
        tabProgressMap.remove(tabId)
        blockedStateByTab.remove(tabId)
        pageLoadErrorByTab.remove(tabId)
        val removed = webViewPool.remove(tabId) ?: incognitoWebViewPool.remove(tabId) ?: return
        if (webViewHolder[0] === removed) {
            webViewHolder[0] = null
        }
        runCatching {
            removed.stopLoading()
            removed.webChromeClient = null
            (removed.parent as? ViewGroup)?.removeView(removed)
            removed.removeAllViews()
            removed.destroy()
        }
    }

    fun runChromeAutoImport(showPromptIfEmpty: Boolean) {
        scope.launch {
            val scanRes = withContext(Dispatchers.IO) {
                ChromeComponentCacheManager.autoScanAndImportChromeExports(context, preferences)
            }
            when {
                scanRes.importedCount > 0 -> {
                    showChromeImportGuidedDialog = false
                    Toast.makeText(
                        context,
                        "Auto-imported ${scanRes.importedCount} Chrome bookmarks (${scanRes.foundFilesCount} files scanned)",
                        Toast.LENGTH_SHORT
                    ).show()
                }
                scanRes.foundFilesCount > 0 -> {
                    showChromeImportGuidedDialog = false
                    Toast.makeText(context, "Chrome bookmarks are already up to date", Toast.LENGTH_SHORT).show()
                }
                showPromptIfEmpty -> {
                    showChromeImportGuidedDialog = true
                }
                else -> {
                    Toast.makeText(context, "No Chrome export files found yet in accessible folders", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val chromeFileImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.onSuccess { raw ->
                if (!raw.isNullOrBlank()) {
                    val parsed = SafeBrowserFilterHelper.parseChromeBookmarksFile(raw)
                    if (parsed.isNotEmpty()) {
                        val existing = SafeBrowserFilterHelper.deserializeBookmarks(preferences.browserBookmarksJson.value)
                        val existingUrls = existing.map { it.url }.toSet()
                        val merged = parsed.filterNot { existingUrls.contains(it.url) } + existing
                        preferences.setBrowserBookmarksJson(SafeBrowserFilterHelper.serializeBookmarks(merged))
                        preferences.setChromeImportedFileCount(preferences.chromeImportedFileCount.value + parsed.size)
                        showChromeImportGuidedDialog = false
                        Toast.makeText(context, "Imported ${parsed.size} Chrome bookmarks to SakeAura", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(context, "No valid Chrome bookmarks found in selected file", Toast.LENGTH_SHORT).show()
                    }
                }
            }.onFailure {
                Toast.makeText(context, "Unable to read selected Chrome file", Toast.LENGTH_SHORT).show()
            }
        }
    }

    val chromeFolderTreeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { treeUri: Uri? ->
        if (treeUri != null) {
            runCatching {
                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION
                context.contentResolver.takePersistableUriPermission(treeUri, flags)
            }
            preferences.setChromeImportTreeUri(treeUri.toString())
            runChromeAutoImport(showPromptIfEmpty = false)
        }
    }

    val webFileChooserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        val cb = pendingFileChooserCallback
        pendingFileChooserCallback = null
        cb?.onReceiveValue(uris.toTypedArray())
    }

    val runtimePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        val granted = grants.isNotEmpty() && grants.values.all { it }
        val cb = pendingRuntimePermissionCallback
        pendingRuntimePermissionCallback = null
        cb?.invoke(granted)
    }

    val roleRequestLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        isDefaultBrowserHeld = HomeShortcutHelper.isDefaultBrowserRoleHeld(context)
        Toast.makeText(
            context,
            if (isDefaultBrowserHeld) "SakeAura is now your Default Browser" else "Default browser preference updated",
            Toast.LENGTH_SHORT
        ).show()
    }

    fun requestDefaultBrowserRole() {
        AegisSoundEffects.playTap(context)
        preferences.beginAuthorizedExternalFlow()
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val rm = context.getSystemService(RoleManager::class.java)
                if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_BROWSER) && !rm.isRoleHeld(RoleManager.ROLE_BROWSER)) {
                    roleRequestLauncher.launch(rm.createRequestRoleIntent(RoleManager.ROLE_BROWSER))
                } else {
                    context.startActivity(
                        Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                    )
                }
            } else {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                )
            }
        }.onFailure {
            Toast.makeText(context, "Open system Default Apps settings to pick SakeAura", Toast.LENGTH_SHORT).show()
        }
    }

    fun triggerPinStandaloneBrowser() {
        val res = HomeShortcutHelper.pinStandaloneBrowserToHomeWithDetails(context)
        preferences.setBrowserLauncherAliasEnabled(res.launcherAliasEnabled)
        homeAliasActive = res.launcherAliasEnabled
        val msg = when {
            res.shortcutPromptRequested -> "Adding SakeAura icon to Home Screen & App Drawer"
            res.launcherAliasEnabled -> "SakeAura added to your App Drawer (drag to Home Screen)"
            else -> "Pinned SakeAura shortcut updated"
        }
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
    }

    fun requestAndroidPermissionsForSite(
        type: SitePermissionType,
        onResult: (Boolean) -> Unit
    ) {
        val needed = when (type) {
            SitePermissionType.CAMERA -> arrayOf(Manifest.permission.CAMERA)
            SitePermissionType.MICROPHONE -> arrayOf(Manifest.permission.RECORD_AUDIO)
            SitePermissionType.LOCATION -> arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        }
        val alreadyGranted = needed.any {
            ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
        } && (type != SitePermissionType.CAMERA && type != SitePermissionType.MICROPHONE ||
            ContextCompat.checkSelfPermission(context, needed.first()) == PackageManager.PERMISSION_GRANTED)

        if (alreadyGranted) {
            onResult(true)
        } else {
            pendingRuntimePermissionCallback = onResult
            runtimePermissionLauncher.launch(needed)
        }
    }

    fun applyUserAgent(wv: WebView, desktop: Boolean) {
        if ((wv.tag as? Boolean) == desktop && !defaultUserAgent.isNullOrBlank()) {
            return
        }
        val rawBase = defaultUserAgent ?: wv.settings.userAgentString.also { defaultUserAgent = it }
        val cleanMobileUa = rawBase
            .replace(Regex(""";\s*wv\b"""), "")
            .replace(Regex("""\(\s*wv\s*;?"""), "(")
            .replace(Regex("""Version/\d+(?:\.\d+)*\s*"""), "")
            .replace(Regex("""\s{2,}"""), " ")
            .trim()
        val targetUa = if (desktop) {
            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        } else {
            cleanMobileUa
        }
        if (wv.settings.userAgentString != targetUa) {
            wv.settings.userAgentString = targetUa
        }
        if (!wv.settings.useWideViewPort) {
            wv.settings.useWideViewPort = true
        }
        if (!wv.settings.loadWithOverviewMode) {
            wv.settings.loadWithOverviewMode = true
        }
        wv.tag = desktop
    }

    fun selectTab(tab: BrowserTabState) {
        activeTabId = tab.id
        urlInput = if (tab.isNewTabPage) "" else tab.url
        preloadPromptBanner = null
    }

    fun openNewTab(incognito: Boolean) {
        val created = BrowserTabState(
            title = if (incognito) "Incognito Tab" else "New Tab ${tabs.size + 1}",
            url = NEW_TAB_INTERNAL_URL,
            desktopMode = desktopDefault,
            isIncognito = incognito,
            isNewTabPage = true
        )
        tabs = tabs + created
        activeTabId = created.id
        urlInput = ""
        preloadPromptBanner = null
    }

    fun closeTab(tab: BrowserTabState) {
        destroyPooledWebView(tab.id)
        val hadIncognitoBefore = tabs.any { it.isIncognito }
        val preferredParentId = tab.parentTabId?.takeIf { pid ->
            tabs.any { it.id == pid && it.id != tab.id }
        }
        val (nextTabs, fallbackId) = SafeBrowserFilterHelper.closeTabAndEnsureFallback(tabs, tab.id)
        val nextId = preferredParentId ?: fallbackId
        tabs = nextTabs
        activeTabId = nextId
        val nextActive = nextTabs.first { it.id == nextId }
        urlInput = if (nextActive.isNewTabPage) "" else nextActive.url
        preloadPromptBanner = null
        if (hadIncognitoBefore && nextTabs.none { it.isIncognito }) {
            runCatching { CookieManager.getInstance().flush() }
        }
    }

    fun navigateToUrl(rawInput: String, targetTabId: String = activeTab.id) {
        val resolved = SafeBrowserFilterHelper.resolveSafeNavigationUrl(rawInput, searchEngine)
        if (resolved == NEW_TAB_INTERNAL_URL) {
            blockedStateByTab.remove(targetTabId)
            pageLoadErrorByTab.remove(targetTabId)
            tabProgressMap.remove(targetTabId)
            tabUrlsRef.remove(targetTabId)
            getPooledWebView(targetTabId)?.stopLoading()
            if (targetTabId == activeTab.id) {
                urlInput = ""
                preloadPromptBanner = null
            }
            tabs = tabs.map { t ->
                if (t.id == targetTabId) t.copy(title = if (t.isIncognito) "Incognito" else "Speed Dial", url = NEW_TAB_INTERNAL_URL, isNewTabPage = true, isLoading = false, progress = 0) else t
            }
            return
        }

        val decision = SafeBrowserFilterHelper.decideActionForNavigation(
            rawUrl = resolved,
            isSheildlenzActive = latestShieldActive,
            customDomains = latestCustomDomains,
            customKeywords = latestCustomKeywords,
            blockAdult = true,
            blockGambling = true,
            smartSafeActive = true,
            safeSearchPacks = latestPacks
        )
        when (decision.action) {
            BrowserShieldAction.CLOSE_TAB_QUIETLY -> {
                destroyPooledWebView(targetTabId)
                val (nextTabs, nextActiveId) = SafeBrowserFilterHelper.closeTabAndEnsureFallback(tabs, targetTabId)
                tabs = nextTabs
                activeTabId = nextActiveId
                val nextActive = nextTabs.firstOrNull { it.id == nextActiveId }
                val fallbackUrl = nextActive?.url ?: searchEngine.homeUrl
                urlInput = if (nextActive?.isNewTabPage == true) "" else fallbackUrl
                quietNoticeBanner = DiscreetAlertFormatter.tabAutoClosedNotice(latestDiscreetMode)
                if (nextActive?.isNewTabPage != true) {
                    getPooledWebView(nextActiveId)?.loadUrl(fallbackUrl)
                }
            }
            BrowserShieldAction.FULL_SHIELD_ENFORCEMENT -> {
                val reason = decision.matchedReason ?: "Blocked by SakeAura Strict Guard"
                blockedStateByTab[targetTabId] = BlockedState(url = resolved, reason = reason)
                pageLoadErrorByTab.remove(targetTabId)
                runCatching {
                    val category = when {
                        reason.contains("Gambling", ignoreCase = true) -> BlockedDnsLogRepository.CATEGORY_GAMBLING
                        reason.contains("Keyword", ignoreCase = true) -> BlockedDnsLogRepository.CATEGORY_CUSTOM_KEYWORD
                        else -> BlockedDnsLogRepository.CATEGORY_ADULT
                    }
                    blockedDnsLogRepo.recordBlockedQuery(
                        domain = Uri.parse(resolved).host ?: resolved,
                        reasonCategory = category,
                        matchedRule = reason
                    )
                    preferences.incrementSafeSearchBlockedCount()
                    val esc = preferences.recordThreatAndCheckLockdown()
                    if (esc.shouldLockdown) {
                        val incident = preferences.engageFullDeviceLockdown(
                            appName = "SakeAura",
                            packageName = context.packageName,
                            categoryName = category,
                            details = reason
                        )
                        AegisLockdownService.start(context)
                        overlayController.showLockdownOverlay(
                            preferences.lockdownIncidentInfo.value.copy(detectedAtMillis = incident)
                        )
                    } else {
                        overlayController.showWarningOverlay(
                            appName = "SakeAura",
                            packageName = context.packageName,
                            categoryName = reason,
                            warningNumber = esc.warningNumber,
                            maxWarnings = esc.maxWarnings,
                            warningOnly = esc.isWarningOnly
                        )
                    }
                }
            }
            BrowserShieldAction.NONE -> {
                quietNoticeBanner = null
                preloadPromptBanner = null
                blockedStateByTab.remove(targetTabId)
                pageLoadErrorByTab.remove(targetTabId)
                tabUrlsRef[targetTabId] = resolved
                if (SafeBrowserFilterHelper.isTransientAuthIntermediaryUrl(resolved)) {
                    tabSawAuthHostMap[targetTabId] = true
                }
                if (targetTabId == activeTab.id) {
                    urlInput = resolved
                }
                val wasNtp = tabs.firstOrNull { it.id == targetTabId }?.isNewTabPage == true
                tabs = tabs.map { t ->
                    if (t.id == targetTabId) t.copy(url = resolved, isNewTabPage = false) else t
                }
                val existingWv = getPooledWebView(targetTabId)
                if (existingWv != null && (wasNtp || existingWv.url != resolved)) {
                    existingWv.loadUrl(resolved)
                }
            }
        }
    }

    LaunchedEffect(pendingExternalUrl) {
        val extUrl = pendingExternalUrl?.trim()
        if (!extUrl.isNullOrBlank()) {
            if (extUrl.equals(NEW_TAB_INTERNAL_URL, ignoreCase = true)) {
                openNewTab(incognito = false)
            } else {
                val targetId = if ((fullBrowserInstalled || isStandaloneWindow) && tabs.size < 16) {
                    val newTab = BrowserTabState(
                        title = "Opened Link",
                        url = extUrl,
                        desktopMode = desktopDefault,
                        parentTabId = activeTab.id
                    )
                    tabs = tabs + newTab
                    activeTabId = newTab.id
                    newTab.id
                } else {
                    activeTab.id
                }
                navigateToUrl(extUrl, targetId)
            }
            onConsumePendingUrl()
        }
    }

    LaunchedEffect(quietNoticeBanner) {
        if (quietNoticeBanner != null) {
            delay(3600L)
            quietNoticeBanner = null
        }
    }

    BackHandler {
        if (customFullscreenView != null) {
            customFullscreenCallback?.onCustomViewHidden()
            customFullscreenView = null
            customFullscreenCallback = null
            return@BackHandler
        }
        val activePopup = popupWebView
        if (activePopup != null) {
            if (activePopup.canGoBack()) {
                activePopup.goBack()
            } else {
                closePopupWebView()
            }
            return@BackHandler
        }
        if (showOverflowMenu) {
            showOverflowMenu = false
            return@BackHandler
        }
        if (showFindBar) {
            showFindBar = false
            findQuery = ""
            (getPooledWebView(activeTab.id) ?: webViewHolder[0])?.clearMatches()
            return@BackHandler
        }
        if (isFullScreen) {
            isFullScreen = false
            return@BackHandler
        }
        if (showChromeImportGuidedDialog) {
            showChromeImportGuidedDialog = false
            return@BackHandler
        }
        if (showBrowserSettingsDialog) {
            showBrowserSettingsDialog = false
            return@BackHandler
        }
        if (showSitePermissionsDialog) {
            showSitePermissionsDialog = false
            return@BackHandler
        }
        if (showTabGridDialog) {
            showTabGridDialog = false
            return@BackHandler
        }
        if (showUpgradeConfirmDialog) {
            showUpgradeConfirmDialog = false
            return@BackHandler
        }
        if (activeSheet != BrowserDrawerSheet.NONE) {
            activeSheet = BrowserDrawerSheet.NONE
            return@BackHandler
        }
        val wv = getPooledWebView(activeTab.id) ?: webViewHolder[0]
        if (!activeTab.isNewTabPage && wv != null && wv.canGoBack()) {
            wv.goBack()
        } else if (activeTab.parentTabId != null && tabs.any { it.id == activeTab.parentTabId && it.id != activeTab.id }) {
            closeTab(activeTab)
        } else if (!activeTab.isNewTabPage && fullBrowserInstalled) {
            wv?.stopLoading()
            tabProgressMap.remove(activeTab.id)
            blockedStateByTab.remove(activeTab.id)
            pageLoadErrorByTab.remove(activeTab.id)
            tabs = tabs.map {
                if (it.id == activeTab.id) it.copy(title = "Speed Dial", url = NEW_TAB_INTERNAL_URL, isNewTabPage = true, isLoading = false, progress = 0) else it
            }
            urlInput = ""
            preloadPromptBanner = null
        } else {
            onNavigateBack()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            mainHandler.removeCallbacksAndMessages(null)
            runCatching { CookieManager.getInstance().flush() }
            closePopupWebView()
            (webViewPool.keys.toList() + incognitoWebViewPool.keys.toList()).distinct().forEach { tabKey ->
                destroyPooledWebView(tabKey)
            }
            runCatching {
                webViewHolder[0]?.apply {
                    stopLoading()
                    webChromeClient = null
                    (parent as? ViewGroup)?.removeView(this)
                    removeAllViews()
                    destroy()
                }
                webViewHolder[0] = null
            }
        }
    }

    val isCurrentIncognito = activeTab.isIncognito

    SheildlenzBackdrop(modifier = Modifier.testTag("safe_browser_root")) {
        Scaffold(
            contentWindowInsets = WindowInsets.statusBars
                .union(WindowInsets.navigationBars)
                .union(WindowInsets.ime),
            containerColor = Color.Transparent
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            horizontal = if (isFullScreen) 0.dp else 6.dp,
                            vertical = if (isFullScreen) 0.dp else 4.dp
                        ),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {

                    // Quiet Auto-Closed Notice Banner
                    AnimatedVisibility(
                        visible = quietNoticeBanner != null,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = AegisChampagneSoft,
                            border = BorderStroke(1.dp, AegisGoldBorder),
                            modifier = Modifier
                                .fillMaxWidth()
                                .vipAnimatedCorners(
                                    cornerRadius = 14.dp,
                                    accentStart = AegisChampagneGold,
                                    accentEnd = AegisPurple,
                                    strokeWidth = 1.6.dp
                                )
                                .testTag("safe_browser_quiet_tab_closed_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Shield, contentDescription = null, tint = AegisChampagneGold, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = quietNoticeBanner.orEmpty(),
                                        color = AegisTextPrimary,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        fontFamily = ClassicalBodyFont
                                    )
                                }
                                IconButton(onClick = { quietNoticeBanner = null }, modifier = Modifier.size(28.dp)) {
                                    Icon(Icons.Default.Close, contentDescription = "Dismiss", tint = AegisTextSecondary, modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                    }

                    if (!isFullScreen) {
                        // Chrome-Style Edge-to-Edge Omnibox
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .shadow(4.dp, RoundedCornerShape(18.dp))
                                .vipAnimatedCorners(
                                    cornerRadius = 18.dp,
                                    accentStart = if (isCurrentIncognito) IncognitoAccent else AegisElectricBlue,
                                    accentEnd = AegisPurple,
                                    strokeWidth = 1.8.dp
                                )
                                .testTag("safe_browser_toolbar"),
                            shape = RoundedCornerShape(18.dp),
                            color = if (isCurrentIncognito) Color(0xFFE0E7FF) else AegisLavenderSoft,
                            border = BorderStroke(1.dp, if (isCurrentIncognito) IncognitoAccent else AegisLavenderBorder)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    // Site Lock / Brand Icon / Permissions Inspector
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.White,
                                        border = BorderStroke(1.dp, AegisCardBorder),
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clickable {
                                                AegisSoundEffects.playTap(context)
                                                showSitePermissionsDialog = true
                                            }
                                            .testTag("safe_browser_site_lock_button")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            when {
                                                isCurrentIncognito -> Icon(
                                                    imageVector = Icons.Default.VisibilityOff,
                                                    contentDescription = "Incognito Site Info",
                                                    tint = IncognitoIndigo,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                activeTab.isNewTabPage -> SafeBrowserBrandIcon(
                                                    size = 26.dp,
                                                    isProUnlocked = fullBrowserInstalled
                                                )
                                                else -> Icon(
                                                    imageVector = Icons.Default.Lock,
                                                    contentDescription = "Site Permissions & HTTPS",
                                                    tint = if (activeTab.url.startsWith("https://", true)) AegisEmeraldTeal else AegisChampagneGold,
                                                    modifier = Modifier.size(17.dp)
                                                )
                                            }
                                        }
                                    }

                                    // Quick Home Button (Preloaded Home Site or SakeAura Speed Dial)
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.White,
                                        border = BorderStroke(1.dp, AegisCardBorder),
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clickable {
                                                AegisSoundEffects.playTap(context)
                                                navigateToUrl(homeUrl.ifBlank { NEW_TAB_INTERNAL_URL })
                                            }
                                            .testTag("safe_browser_home_button")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.Home,
                                                contentDescription = "SakeAura Home",
                                                tint = if (homeUrl.isNotBlank()) AegisPrimaryCyan else AegisPurple,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                    }

                                    // Edge-to-Edge Search & Address Pill
                                    OutlinedTextField(
                                        value = urlInput,
                                        onValueChange = { urlInput = it },
                                        placeholder = {
                                            Text(
                                                text = if (isCurrentIncognito) {
                                                    "Incognito • ${searchEngine.displayName}..."
                                                } else {
                                                    "Search ${searchEngine.displayName} or type URL"
                                                },
                                                fontSize = 11.5.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 44.dp)
                                            .testTag("safe_browser_url_input"),
                                        shape = RoundedCornerShape(14.dp),
                                        singleLine = true,
                                        trailingIcon = {
                                            IconButton(
                                                onClick = {
                                                    val query = urlInput.trim()
                                                    if (query.isNotEmpty() && query != activeTab.url) {
                                                        navigateToUrl(query)
                                                    } else if (!activeTab.isNewTabPage) {
                                                        (getPooledWebView(activeTab.id) ?: webViewHolder[0])?.reload()
                                                    } else {
                                                        navigateToUrl(searchEngine.homeUrl)
                                                    }
                                                },
                                                modifier = Modifier.testTag("safe_browser_go_button")
                                            ) {
                                                Icon(
                                                    imageVector = if (urlInput.trim() == activeTab.url && !activeTab.isNewTabPage) {
                                                        Icons.Default.Refresh
                                                    } else {
                                                        Icons.Default.Search
                                                    },
                                                    contentDescription = "Search or Reload",
                                                    tint = if (isCurrentIncognito) IncognitoAccent else AegisPrimaryCyan,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        },
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                                        keyboardActions = KeyboardActions(
                                            onSearch = {
                                                val query = urlInput.trim()
                                                if (query.isNotEmpty()) {
                                                    navigateToUrl(query)
                                                }
                                            }
                                        ),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = if (isCurrentIncognito) IncognitoAccent else AegisPrimaryCyan,
                                            unfocusedBorderColor = AegisCardBorder,
                                            focusedContainerColor = Color.White,
                                            unfocusedContainerColor = Color.White.copy(alpha = 0.90f)
                                        ),
                                        textStyle = TextStyle(
                                            fontSize = 12.sp,
                                            fontFamily = ClassicalBodyFont,
                                            color = AegisTextPrimary
                                        )
                                    )

                                    // Chrome-Style [N] Tabs Switcher Counter
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (isCurrentIncognito) IncognitoIndigo else Color.White,
                                        border = BorderStroke(1.6.dp, if (isCurrentIncognito) IncognitoAccent else AegisPurple),
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clickable {
                                                AegisSoundEffects.playTap(context)
                                                showTabGridDialog = true
                                            }
                                            .testTag("safe_browser_tabs_counter_button")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(
                                                text = "${tabs.size}",
                                                color = if (isCurrentIncognito) Color.White else AegisPurple,
                                                fontSize = 12.sp,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                        }
                                    }

                                    // Overflow Menu (⋮)
                                    Box {
                                        IconButton(
                                            onClick = { showOverflowMenu = true },
                                            modifier = Modifier
                                                .size(36.dp)
                                                .testTag("safe_browser_overflow_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.MoreVert,
                                                contentDescription = "SakeAura Menu",
                                                tint = if (isCurrentIncognito) IncognitoIndigo else AegisPurple
                                            )
                                        }

                                        DropdownMenu(
                                            expanded = showOverflowMenu,
                                            onDismissRequest = { showOverflowMenu = false }
                                        ) {
                                            // Top Quick Nav Strip inside Chrome Menu
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                                horizontalArrangement = Arrangement.SpaceEvenly
                                            ) {
                                                IconButton(
                                                    onClick = {
                                                        showOverflowMenu = false
                                                        (getPooledWebView(activeTab.id) ?: webViewHolder[0])?.goBack()
                                                    },
                                                    enabled = activeTab.canGoBack,
                                                    modifier = Modifier.size(36.dp)
                                                ) {
                                                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = AegisPurple)
                                                }
                                                IconButton(
                                                    onClick = {
                                                        showOverflowMenu = false
                                                        (getPooledWebView(activeTab.id) ?: webViewHolder[0])?.goForward()
                                                    },
                                                    enabled = activeTab.canGoForward,
                                                    modifier = Modifier.size(36.dp)
                                                ) {
                                                    Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Forward", tint = AegisPurple)
                                                }
                                                IconButton(
                                                    onClick = {
                                                        showOverflowMenu = false
                                                        (getPooledWebView(activeTab.id) ?: webViewHolder[0])?.reload()
                                                    },
                                                    modifier = Modifier.size(36.dp)
                                                ) {
                                                    Icon(Icons.Default.Refresh, contentDescription = "Reload", tint = AegisPrimaryCyan)
                                                }
                                                val isSaved = bookmarks.any { it.url == activeTab.url }
                                                IconButton(
                                                    onClick = {
                                                        showOverflowMenu = false
                                                        val next = if (isSaved) {
                                                            bookmarks.filterNot { it.url == activeTab.url }
                                                        } else {
                                                            listOf(SafeBookmark(title = activeTab.title.take(36), url = activeTab.url)) + bookmarks
                                                        }
                                                        preferences.setBrowserBookmarksJson(SafeBrowserFilterHelper.serializeBookmarks(next))
                                                        Toast.makeText(context, if (isSaved) "Removed bookmark" else "Saved bookmark", Toast.LENGTH_SHORT).show()
                                                    },
                                                    modifier = Modifier.size(36.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = if (isSaved) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                                        contentDescription = "Bookmark Page",
                                                        tint = AegisPurple
                                                    )
                                                }
                                            }
                                            HorizontalDivider(color = AegisCardBorder)
                                            if (!fullBrowserInstalled) {
                                                DropdownMenuItem(
                                                    text = { Text(if (isUpgradingEngine) "Installing SakeAura Pro..." else "Upgrade to SakeAura Pro") },
                                                    leadingIcon = { Icon(Icons.Default.Upgrade, contentDescription = null, tint = AegisChampagneGold) },
                                                    modifier = Modifier.testTag("safe_browser_upgrade_button"),
                                                    onClick = {
                                                        showOverflowMenu = false
                                                        if (!isUpgradingEngine) {
                                                            AegisSoundEffects.playTap(context)
                                                            showUpgradeConfirmDialog = true
                                                        }
                                                    }
                                                )
                                                HorizontalDivider(color = AegisCardBorder)
                                            }
                                            DropdownMenuItem(
                                                text = { Text("New Tab") },
                                                leadingIcon = { Icon(Icons.Default.Add, contentDescription = null) },
                                                modifier = Modifier.testTag("safe_browser_new_tab_button"),
                                                onClick = { showOverflowMenu = false; openNewTab(incognito = false) }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("New Incognito Tab") },
                                                leadingIcon = { Icon(Icons.Default.VisibilityOff, contentDescription = null) },
                                                modifier = Modifier.testTag("safe_browser_new_incognito_button"),
                                                onClick = { showOverflowMenu = false; openNewTab(incognito = true) }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Bookmarks (${bookmarks.size})") },
                                                leadingIcon = { Icon(Icons.Default.Bookmark, contentDescription = null) },
                                                modifier = Modifier.testTag("safe_browser_bookmarks_button"),
                                                onClick = { showOverflowMenu = false; activeSheet = BrowserDrawerSheet.BOOKMARKS }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("History") },
                                                leadingIcon = { Icon(Icons.Default.History, contentDescription = null) },
                                                modifier = Modifier.testTag("safe_browser_history_button"),
                                                onClick = { showOverflowMenu = false; activeSheet = BrowserDrawerSheet.HISTORY }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Downloads") },
                                                leadingIcon = { Icon(Icons.Default.Download, contentDescription = null) },
                                                modifier = Modifier.testTag("safe_browser_downloads_button"),
                                                onClick = { showOverflowMenu = false; activeSheet = BrowserDrawerSheet.DOWNLOADS }
                                            )
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        if (chromeComponentsCached) {
                                                            "Auto-Cache Chrome (${chromeCachedCount.coerceAtLeast(ChromeComponentCacheManager.CORE_CHROME_MODULES.size)})"
                                                        } else {
                                                            "Auto-Cache Chrome"
                                                        }
                                                    )
                                                },
                                                leadingIcon = { Icon(Icons.Default.Shield, contentDescription = null) },
                                                modifier = Modifier.testTag("safe_browser_chrome_cache_badge"),
                                                onClick = {
                                                    showOverflowMenu = false
                                                    val res = ChromeComponentCacheManager.autoCacheChromeComponents(
                                                        context = context,
                                                        preferences = preferences,
                                                        webView = webViewPool[activeTab.id] ?: webViewHolder[0]
                                                    )
                                                    Toast.makeText(
                                                        context,
                                                        "Auto-cached ${res.cachedModulesCount} Chrome components",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = {
                                                    Text(
                                                        if (chromeImportedCount > 0) "Import Chrome ($chromeImportedCount)" else "Import Chrome Bookmarks"
                                                    )
                                                },
                                                leadingIcon = { Icon(Icons.Default.FileOpen, contentDescription = null) },
                                                modifier = Modifier.testTag("safe_browser_import_chrome_button"),
                                                onClick = {
                                                    showOverflowMenu = false
                                                    runChromeAutoImport(showPromptIfEmpty = true)
                                                }
                                            )
                                            HorizontalDivider(color = AegisCardBorder)
                                            DropdownMenuItem(
                                                text = { Text(if (activeTab.desktopMode) "Mobile Site" else "Desktop Site") },
                                                leadingIcon = { Icon(Icons.Default.DesktopWindows, contentDescription = null) },
                                                onClick = {
                                                    showOverflowMenu = false
                                                    val nextDesktop = !activeTab.desktopMode
                                                    preferences.setBrowserDesktopModeDefault(nextDesktop)
                                                    tabs = tabs.map { if (it.id == activeTab.id) it.copy(desktopMode = nextDesktop) else it }
                                                    (getPooledWebView(activeTab.id) ?: webViewHolder[0])?.let { wv ->
                                                        applyUserAgent(wv, nextDesktop)
                                                        wv.reload()
                                                    }
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Fullscreen View") },
                                                leadingIcon = { Icon(Icons.Default.Fullscreen, contentDescription = null) },
                                                onClick = { showOverflowMenu = false; isFullScreen = true }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Find in Page") },
                                                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                                                onClick = { showOverflowMenu = false; showFindBar = !showFindBar }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Site Permissions (Cam / Mic / Loc)") },
                                                leadingIcon = { Icon(Icons.Default.Security, contentDescription = null) },
                                                onClick = { showOverflowMenu = false; showSitePermissionsDialog = true }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Save Webpage as PDF") },
                                                leadingIcon = { Icon(Icons.Default.Download, contentDescription = null) },
                                                onClick = {
                                                    showOverflowMenu = false
                                                    val saved = BrowserPdfExportHelper.saveWebPageAsPdf(
                                                        context,
                                                        webViewPool[activeTab.id] ?: webViewHolder[0],
                                                        activeTab.title,
                                                        activeTab.url
                                                    )
                                                    if (saved != null) {
                                                        recordDownload(saved)
                                                        Toast.makeText(context, "Saved ${saved.fileName} in Downloads", Toast.LENGTH_SHORT).show()
                                                    } else {
                                                        Toast.makeText(context, "Unable to export PDF from this page", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Print Webpage") },
                                                leadingIcon = { Icon(Icons.Default.Print, contentDescription = null) },
                                                onClick = {
                                                    showOverflowMenu = false
                                                    if (!BrowserPdfExportHelper.printWebPage(
                                                            context,
                                                            webViewPool[activeTab.id] ?: webViewHolder[0],
                                                            activeTab.title
                                                        )
                                                    ) {
                                                        Toast.makeText(context, "Open a webpage first to print", Toast.LENGTH_SHORT).show()
                                                    }
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Add Site to Home Screen") },
                                                leadingIcon = { Icon(Icons.Default.AddHome, contentDescription = null) },
                                                onClick = {
                                                    showOverflowMenu = false
                                                    val pinned = HomeShortcutHelper.pinWebsiteToHome(context, activeTab.title, activeTab.url)
                                                    val bm = SafeBookmark(title = activeTab.title.take(36), url = activeTab.url, folder = "Home Screen Shortcuts")
                                                    val existing = SafeBrowserFilterHelper.deserializeBookmarks(preferences.browserBookmarksJson.value)
                                                    if (existing.none { it.url == bm.url }) {
                                                        preferences.setBrowserBookmarksJson(SafeBrowserFilterHelper.serializeBookmarks(listOf(bm) + existing))
                                                    }
                                                    Toast.makeText(
                                                        context,
                                                        if (pinned) "Adding '${activeTab.title}' shortcut to Home" else "Saved '${activeTab.title}' shortcut",
                                                        Toast.LENGTH_SHORT
                                                    ).show()
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Pin SakeAura to Home") },
                                                leadingIcon = { Icon(Icons.Default.AddHome, contentDescription = null) },
                                                onClick = { showOverflowMenu = false; triggerPinStandaloneBrowser() }
                                            )
                                            DropdownMenuItem(
                                                text = { Text(if (isDefaultBrowserHeld) "Default Browser (Active)" else "Set as Default Browser") },
                                                leadingIcon = { Icon(Icons.Default.Public, contentDescription = null) },
                                                modifier = Modifier.testTag("safe_browser_set_default_button"),
                                                onClick = { showOverflowMenu = false; requestDefaultBrowserRole() }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("SakeAura Settings") },
                                                leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) },
                                                modifier = Modifier.testTag("safe_browser_settings_button"),
                                                onClick = { showOverflowMenu = false; showBrowserSettingsDialog = true }
                                            )
                                            if (!isStandaloneWindow) {
                                                HorizontalDivider(color = AegisCardBorder)
                                                DropdownMenuItem(
                                                    text = { Text("Back to Sheildlenz App") },
                                                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null) },
                                                    onClick = { showOverflowMenu = false; onNavigateBack() }
                                                )
                                            }
                                        }
                                    }
                                }

                                // Quick Find in Page Bar
                                if (showFindBar) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        OutlinedTextField(
                                            value = findQuery,
                                            onValueChange = { q ->
                                                findQuery = q
                                                webViewHolder[0]?.findAllAsync(q)
                                            },
                                            placeholder = { Text("Find in page...", fontSize = 11.5.sp) },
                                            singleLine = true,
                                            modifier = Modifier.weight(1f),
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        IconButton(onClick = { webViewHolder[0]?.findNext(true) }) {
                                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Next Match", tint = AegisPurple)
                                        }
                                        IconButton(onClick = {
                                            showFindBar = false
                                            findQuery = ""
                                            webViewHolder[0]?.clearMatches()
                                        }) {
                                            Icon(Icons.Default.Close, contentDescription = "Close Find", tint = AegisTextSecondary)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    val activeProgress = tabProgressMap[activeTab.id] ?: activeTab.progress
                    if (isUpgradingEngine) {
                        LinearProgressIndicator(
                            progress = { upgradeProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = AegisPurple,
                            trackColor = AegisPurple.copy(alpha = 0.2f)
                        )
                    } else if (activeProgress in 1..99 && !activeTab.isNewTabPage) {
                        LinearProgressIndicator(
                            progress = { activeProgress / 100f },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp)),
                            color = if (isCurrentIncognito) IncognitoAccent else AegisPrimaryCyan,
                            trackColor = AegisPrimaryCyan.copy(alpha = 0.2f)
                        )
                    }

                    // Post-Sign-In / Just-Opened Screen Preload Prompt Banner
                    val savePrompt = preloadPromptBanner
                    AnimatedVisibility(
                        visible = !isFullScreen && savePrompt != null && !activeTab.isNewTabPage && !isCurrentIncognito,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        if (savePrompt != null) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White,
                                border = BorderStroke(1.dp, AegisPrimaryCyan.copy(alpha = 0.6f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("save_screen_preload_banner")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CloudDownload,
                                        contentDescription = null,
                                        tint = AegisPrimaryCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = if (savePrompt.isPostSignIn) {
                                                "Signed in • Save '${savePrompt.title}' for next time?"
                                            } else {
                                                "Save '${savePrompt.title}' for next time?"
                                            },
                                            color = AegisTextPrimary,
                                            fontSize = 11.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = savePrompt.host,
                                            color = AegisTextSecondary,
                                            fontSize = 10.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            val target = savePrompt
                                            preloadPromptBanner = null
                                            dismissedPreloadPromptUrls.add(target.url)
                                            SakeAuraSitePreloader.preloadSiteInBackground(
                                                context = context,
                                                preferences = preferences,
                                                rawUrl = target.url,
                                                setAsHomeSite = false,
                                                preferredTitle = target.title
                                            ) { entry ->
                                                Toast.makeText(
                                                    context,
                                                    if (entry.status == PreloadedSiteEntry.STATUS_READY) {
                                                        "Saved ${entry.title} for next time"
                                                    } else {
                                                        "Queued ${entry.title} for download"
                                                    },
                                                    Toast.LENGTH_SHORT
                                                ).show()
                                            }
                                            Toast.makeText(context, "Downloading ${target.title} for next time...", Toast.LENGTH_SHORT).show()
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = AegisPrimaryCyan,
                                            contentColor = AegisOnPrimaryWhite
                                        ),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                        modifier = Modifier
                                            .heightIn(min = 38.dp)
                                            .testTag("save_screen_preload_banner_button")
                                    ) {
                                        Text("Download", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                    }
                                    IconButton(
                                        onClick = {
                                            dismissedPreloadPromptUrls.add(savePrompt.url)
                                            preloadPromptBanner = null
                                        },
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        Icon(Icons.Default.Close, contentDescription = "Dismiss save prompt", tint = AegisTextSecondary, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }

                    // 2. Main Browser Viewport: Blocked Guard / Chrome Speed Dial NTP / WebView
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .then(
                                if (isFullScreen) {
                                    Modifier.clipToBounds()
                                } else {
                                    Modifier
                                        .clip(RoundedCornerShape(18.dp))
                                        .border(
                                            width = 1.dp,
                                            color = if (isCurrentIncognito) IncognitoAccent else AegisCardBorder,
                                            shape = RoundedCornerShape(18.dp)
                                        )
                                }
                            )
                            .background(Color.White)
                    ) {
                        val currentBlock = blockedStateByTab[activeTab.id]
                        val currentLoadError = pageLoadErrorByTab[activeTab.id]
                        if (currentBlock != null) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(64.dp)
                                        .clip(CircleShape)
                                        .background(AegisWarningAmber.copy(alpha = 0.15f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Shield,
                                        contentDescription = null,
                                        tint = AegisWarningAmber,
                                        modifier = Modifier.size(32.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.height(14.dp))

                                Text(
                                    text = DiscreetAlertFormatter.browserBlockBadge(discreetMode),
                                    color = AegisPurple,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.0.sp
                                )

                                Spacer(modifier = Modifier.height(6.dp))

                                Text(
                                    text = DiscreetAlertFormatter.browserBlockHeadline(discreetMode),
                                    color = AegisTextPrimary,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = ClassicalDisplayFont,
                                    textAlign = TextAlign.Center
                                )

                                Spacer(modifier = Modifier.height(6.dp))

                                Text(
                                    text = DiscreetAlertFormatter.browserBlockSubtitle(discreetMode, currentBlock.reason),
                                    color = AegisTextSecondary,
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp,
                                    fontFamily = ClassicalBodyFont,
                                    textAlign = TextAlign.Center
                                )

                                if (!discreetMode) {
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Target: ${currentBlock.url}",
                                        color = AegisPurple,
                                        fontSize = 11.5.sp,
                                        fontFamily = ClassicalBodyFont,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Spacer(modifier = Modifier.height(20.dp))

                                Button(
                                    onClick = {
                                        val home = homeUrl.ifBlank { searchEngine.homeUrl }
                                        blockedStateByTab.remove(activeTab.id)
                                        pageLoadErrorByTab.remove(activeTab.id)
                                        urlInput = home
                                        tabs = tabs.map {
                                            if (it.id == activeTab.id) it.copy(url = home, isNewTabPage = false) else it
                                        }
                                        (getPooledWebView(activeTab.id) ?: webViewHolder[0])?.loadUrl(home)
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = AegisPrimaryCyan,
                                        contentColor = AegisOnPrimaryWhite
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("Return to SakeAura Home", fontWeight = FontWeight.Bold)
                                }
                            }
                        } else if (currentLoadError != null) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Public,
                                    contentDescription = null,
                                    tint = AegisPurple,
                                    modifier = Modifier.size(44.dp)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "Page Failed to Load",
                                    color = AegisTextPrimary,
                                    fontSize = 18.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = ClassicalDisplayFont
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = currentLoadError.second.ifBlank { "Check your internet connection or retry." },
                                    color = AegisTextSecondary,
                                    fontSize = 13.sp,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(18.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = {
                                            val retryUrl = currentLoadError.first
                                            pageLoadErrorByTab.remove(activeTab.id)
                                            (getPooledWebView(activeTab.id) ?: webViewHolder[0])?.loadUrl(retryUrl)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = AegisPrimaryCyan, contentColor = AegisOnPrimaryWhite),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text("Retry", fontWeight = FontWeight.Bold)
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            pageLoadErrorByTab.remove(activeTab.id)
                                            navigateToUrl(NEW_TAB_INTERNAL_URL)
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text("Speed Dial", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        } else if (activeTab.isNewTabPage) {
                            SpeedDialNewTabCanvas(
                                isIncognito = isCurrentIncognito,
                                isProUnlocked = fullBrowserInstalled,
                                searchEngine = searchEngine,
                                bookmarks = bookmarks,
                                homeUrl = homeUrl,
                                preloadedSites = preloadedSites,
                                isShieldActive = isSheildlenzActive,
                                onSearchOrUrlSubmit = { input -> navigateToUrl(input) },
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            key(activeTab.id, webViewRecoveryEpoch) {
                                AndroidView(
                                    factory = { ctx ->
                                        val tabSnapshot = activeTab
                                        val targetPool = if (tabSnapshot.isIncognito) incognitoWebViewPool else webViewPool
                                        val existingPooled = targetPool[tabSnapshot.id]?.also { wv ->
                                            (wv.parent as? ViewGroup)?.removeView(wv)
                                            runCatching {
                                                wv.onResume()
                                                wv.resumeTimers()
                                            }
                                        }
                                        val wv = existingPooled ?: WebView(ctx).apply {
                                            layoutParams = ViewGroup.LayoutParams(
                                                ViewGroup.LayoutParams.MATCH_PARENT,
                                                ViewGroup.LayoutParams.MATCH_PARENT
                                            )
                                            isFocusable = true
                                            isFocusableInTouchMode = true
                                            isNestedScrollingEnabled = true
                                            overScrollMode = View.OVER_SCROLL_IF_CONTENT_SCROLLS
                                            isVerticalScrollBarEnabled = true
                                            isHorizontalScrollBarEnabled = true
                                            setLayerType(View.LAYER_TYPE_NONE, null)
                                            setBackgroundColor(android.graphics.Color.WHITE)
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                                setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, true)
                                            }
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                                                runCatching {
                                                    val swController = ServiceWorkerController.getInstance()
                                                    swController.serviceWorkerWebSettings.apply {
                                                        allowContentAccess = true
                                                        allowFileAccess = true
                                                        blockNetworkLoads = false
                                                        cacheMode = WebSettings.LOAD_DEFAULT
                                                    }
                                                    swController.setServiceWorkerClient(object : ServiceWorkerClient() {
                                                        override fun shouldInterceptRequest(request: WebResourceRequest?): WebResourceResponse? = null
                                                    })
                                                }
                                            }
                                            SakeAuraSitePreloader.repairLegacyDynamicSpaWebStorageIfNeeded(this, preferences)
                                            settings.javaScriptEnabled = javaScriptEnabled
                                            settings.domStorageEnabled = true
                                            settings.databaseEnabled = true
                                            settings.allowFileAccess = true
                                            settings.allowContentAccess = true
                                            settings.cacheMode = WebSettings.LOAD_DEFAULT
                                            settings.loadsImagesAutomatically = true
                                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                            settings.mediaPlaybackRequiresUserGesture = false
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                                settings.safeBrowsingEnabled = true
                                            }
                                            settings.setSupportZoom(true)
                                            settings.builtInZoomControls = true
                                            settings.displayZoomControls = false
                                            settings.javaScriptCanOpenWindowsAutomatically = true
                                            settings.setSupportMultipleWindows(true)

                                            runCatching {
                                                val cm = CookieManager.getInstance()
                                                cm.setAcceptCookie(true)
                                                cm.setAcceptThirdPartyCookies(this, !tabSnapshot.isIncognito)
                                            }

                                            defaultUserAgent = settings.userAgentString
                                            applyUserAgent(this, tabSnapshot.desktopMode)

                                            setDownloadListener { downloadUrl, userAgent, contentDisposition, mimetype, _ ->
                                                runCatching {
                                                    val fileName = URLUtil.guessFileName(downloadUrl, contentDisposition, mimetype)
                                                    val req = DownloadManager.Request(Uri.parse(downloadUrl)).apply {
                                                        setMimeType(mimetype)
                                                        addRequestHeader("User-Agent", userAgent)
                                                        setTitle(fileName)
                                                        setDescription("SakeAura Download")
                                                        setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                                        setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                                                    }
                                                    val dm = ctx.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
                                                    dm?.enqueue(req)
                                                    recordDownload(
                                                        BrowserDownloadItem(
                                                            fileName = fileName,
                                                            url = downloadUrl,
                                                            mimeType = mimetype ?: "application/octet-stream",
                                                            statusLabel = "Queued in Downloads"
                                                        )
                                                    )
                                                    Toast.makeText(ctx, "Downloading $fileName...", Toast.LENGTH_SHORT).show()
                                                }.onFailure {
                                                    Toast.makeText(ctx, "Download could not be started", Toast.LENGTH_SHORT).show()
                                                }
                                            }

                                            webChromeClient = object : WebChromeClient() {
                                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                                    val tabId = tabSnapshot.id
                                                    tabProgressMap[tabId] = newProgress
                                                }

                                                override fun onReceivedTitle(view: WebView?, title: String?) {
                                                    val clean = title?.trim()?.take(36).orEmpty()
                                                    if (clean.isNotBlank()) {
                                                        val tabId = tabSnapshot.id
                                                        val currentTitle = latestTabs.firstOrNull { it.id == tabId }?.title
                                                        if (currentTitle != clean) {
                                                            tabs = tabs.map {
                                                                if (it.id == tabId) it.copy(title = clean) else it
                                                            }
                                                        }
                                                    }
                                                }

                                                override fun onCreateWindow(
                                                    view: WebView?,
                                                    isDialog: Boolean,
                                                    isUserGesture: Boolean,
                                                    resultMsg: android.os.Message?
                                                ): Boolean {
                                                    if (resultMsg == null) return false
                                                    val pageOrigin = tabUrlsRef[tabSnapshot.id] ?: tabSnapshot.url
                                                    val isCompatContext = SafeBrowserFilterHelper.isCompatibilitySensitiveAppUrl(pageOrigin)
                                                    if (popupsBlocked && !isUserGesture && !isCompatContext) {
                                                        return false
                                                    }
                                                    val hitResult = view?.hitTestResult
                                                    val hitType = hitResult?.type ?: WebView.HitTestResult.UNKNOWN_TYPE
                                                    val hitUrl = hitResult?.extra?.takeIf {
                                                        it.startsWith("http://", true) || it.startsWith("https://", true)
                                                    }
                                                    val isDirectAnchorTap = hitUrl != null &&
                                                        !isDialog &&
                                                        !SafeBrowserFilterHelper.isTransientAuthIntermediaryUrl(hitUrl) &&
                                                        (hitType == WebView.HitTestResult.SRC_ANCHOR_TYPE ||
                                                            hitType == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE)
                                                    if (isDirectAnchorTap && hitUrl != null) {
                                                        mainHandler.post {
                                                            if (tabs.size < 16) {
                                                                val newTab = BrowserTabState(
                                                                    title = Uri.parse(hitUrl).host ?: "New Tab",
                                                                    url = hitUrl,
                                                                    desktopMode = tabSnapshot.desktopMode,
                                                                    isIncognito = tabSnapshot.isIncognito,
                                                                    parentTabId = tabSnapshot.id
                                                                )
                                                                tabs = tabs + newTab
                                                                activeTabId = newTab.id
                                                                navigateToUrl(hitUrl, newTab.id)
                                                            } else {
                                                                navigateToUrl(hitUrl, tabSnapshot.id)
                                                            }
                                                        }
                                                        return false
                                                    }
                                                    // Keep transport WebView alive in an in-context modal so Google Auth /
                                                    // Workspace window.opener, postMessage, and redirect handoffs complete cleanly.
                                                    var popupSawAuth = SafeBrowserFilterHelper.isTransientAuthIntermediaryUrl(pageOrigin)
                                                    var popupTransferredToParent = false
                                                    val parentUrlAtPopupOpen = tabUrlsRef[tabSnapshot.id] ?: tabSnapshot.url
                                                    val modalPopupWv = WebView(ctx).apply {
                                                        layoutParams = ViewGroup.LayoutParams(
                                                            ViewGroup.LayoutParams.MATCH_PARENT,
                                                            ViewGroup.LayoutParams.MATCH_PARENT
                                                        )
                                                        isFocusable = true
                                                        isFocusableInTouchMode = true
                                                        isNestedScrollingEnabled = true
                                                        setLayerType(View.LAYER_TYPE_NONE, null)
                                                        setBackgroundColor(android.graphics.Color.WHITE)
                                                        settings.javaScriptEnabled = javaScriptEnabled
                                                        settings.domStorageEnabled = true
                                                        settings.databaseEnabled = true
                                                        settings.allowFileAccess = true
                                                        settings.allowContentAccess = true
                                                        settings.cacheMode = WebSettings.LOAD_DEFAULT
                                                        settings.useWideViewPort = true
                                                        settings.loadWithOverviewMode = true
                                                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                                        settings.javaScriptCanOpenWindowsAutomatically = true
                                                        settings.setSupportMultipleWindows(true)
                                                        runCatching {
                                                            val cm = CookieManager.getInstance()
                                                            cm.setAcceptCookie(true)
                                                            cm.setAcceptThirdPartyCookies(this, !tabSnapshot.isIncognito)
                                                        }
                                                        applyUserAgent(this, tabSnapshot.desktopMode)
                                                        webChromeClient = object : WebChromeClient() {
                                                            override fun onReceivedTitle(v: WebView?, t: String?) {
                                                                val clean = t?.trim().orEmpty()
                                                                if (clean.isNotBlank()) {
                                                                    mainHandler.post { popupTitle = clean.take(36) }
                                                                }
                                                            }

                                                            override fun onCreateWindow(
                                                                v: WebView?,
                                                                nestedIsDialog: Boolean,
                                                                nestedGesture: Boolean,
                                                                nestedMsg: android.os.Message?
                                                            ): Boolean {
                                                                if (nestedMsg == null || v == null) return false
                                                                val nestedHit = v.hitTestResult?.extra?.takeIf {
                                                                    it.startsWith("http://", true) || it.startsWith("https://", true)
                                                                }
                                                                if (nestedHit != null) {
                                                                    v.loadUrl(nestedHit)
                                                                    return false
                                                                }
                                                                val bridgeWv = WebView(ctx).apply {
                                                                    webViewClient = object : WebViewClient() {
                                                                        override fun shouldOverrideUrlLoading(
                                                                            bw: WebView?,
                                                                            breq: WebResourceRequest?
                                                                        ): Boolean {
                                                                            val dest = breq?.url?.toString()
                                                                            if (!dest.isNullOrBlank() &&
                                                                                (dest.startsWith("http://", true) || dest.startsWith("https://", true))
                                                                            ) {
                                                                                v.loadUrl(dest)
                                                                            }
                                                                            runCatching { bw?.destroy() }
                                                                            return true
                                                                        }
                                                                    }
                                                                }
                                                                val nestedTransport = nestedMsg.obj as? WebView.WebViewTransport
                                                                nestedTransport?.webView = bridgeWv
                                                                nestedMsg.sendToTarget()
                                                                return true
                                                            }

                                                            override fun onCloseWindow(window: WebView?) {
                                                                mainHandler.post {
                                                                    runCatching { CookieManager.getInstance().flush() }
                                                                    closePopupWebView()
                                                                    if (popupSawAuth && !popupTransferredToParent) {
                                                                        tabSawAuthHostMap[tabSnapshot.id] = true
                                                                        mainHandler.postDelayed({
                                                                            val parentWv = getPooledWebView(tabSnapshot.id)
                                                                            val currentParentUrl = tabUrlsRef[tabSnapshot.id] ?: parentWv?.url.orEmpty()
                                                                            if (parentWv != null &&
                                                                                (SafeBrowserFilterHelper.isTransientAuthIntermediaryUrl(currentParentUrl) ||
                                                                                    currentParentUrl == parentUrlAtPopupOpen)
                                                                            ) {
                                                                                runCatching { parentWv.reload() }
                                                                            }
                                                                        }, 450L)
                                                                    }
                                                                }
                                                            }
                                                        }
                                                        webViewClient = object : WebViewClient() {
                                                            override fun shouldOverrideUrlLoading(
                                                                v: WebView?,
                                                                req: WebResourceRequest?
                                                            ): Boolean {
                                                                val nextUrl = req?.url?.toString() ?: return false
                                                                if (SafeBrowserFilterHelper.isExternalAppScheme(nextUrl)) {
                                                                    if (nextUrl.startsWith("intent:", ignoreCase = true)) {
                                                                        runCatching {
                                                                            val parsed = Intent.parseUri(nextUrl, Intent.URI_INTENT_SCHEME)
                                                                            val fallback = parsed.getStringExtra("browser_fallback_url")
                                                                            if (!fallback.isNullOrBlank()) {
                                                                                v?.loadUrl(fallback)
                                                                            }
                                                                        }
                                                                    }
                                                                    return true
                                                                }
                                                                if (req.isForMainFrame) {
                                                                    val snap = filterSnapshotRef.get()
                                                                    val decision = SafeBrowserFilterHelper.decideActionForNavigation(
                                                                        rawUrl = nextUrl,
                                                                        isSheildlenzActive = snap.isSheildlenzActive,
                                                                        customDomains = snap.customDomains,
                                                                        customKeywords = snap.customKeywords,
                                                                        blockAdult = true,
                                                                        blockGambling = true,
                                                                        smartSafeActive = true,
                                                                        safeSearchPacks = snap.safeSearchPacks
                                                                    )
                                                                    if (decision.action != BrowserShieldAction.NONE) {
                                                                        mainHandler.post { closePopupWebView() }
                                                                        return true
                                                                    }
                                                                    if (SafeBrowserFilterHelper.isTransientAuthIntermediaryUrl(nextUrl)) {
                                                                        popupSawAuth = true
                                                                        tabSawAuthHostMap[tabSnapshot.id] = true
                                                                    }
                                                                    mainHandler.post { popupUrl = nextUrl }
                                                                }
                                                                return false
                                                            }

                                                            override fun onPageStarted(v: WebView?, u: String?, f: Bitmap?) {
                                                                super.onPageStarted(v, u, f)
                                                                if (!u.isNullOrBlank()) {
                                                                    if (SafeBrowserFilterHelper.isTransientAuthIntermediaryUrl(u)) {
                                                                        popupSawAuth = true
                                                                        tabSawAuthHostMap[tabSnapshot.id] = true
                                                                    }
                                                                    mainHandler.post { popupUrl = u }
                                                                }
                                                            }

                                                            override fun shouldInterceptRequest(
                                                                v: WebView?,
                                                                req: WebResourceRequest?
                                                            ): WebResourceResponse? {
                                                                val reqUrl = req?.url?.toString() ?: return null
                                                                val snap = filterSnapshotRef.get()
                                                                if (req.isForMainFrame &&
                                                                    (reqUrl.startsWith("http://", true) || reqUrl.startsWith("https://", true))
                                                                ) {
                                                                    val decision = SafeBrowserFilterHelper.decideActionForNavigation(
                                                                        rawUrl = reqUrl,
                                                                        isSheildlenzActive = snap.isSheildlenzActive,
                                                                        customDomains = snap.customDomains,
                                                                        customKeywords = snap.customKeywords,
                                                                        blockAdult = true,
                                                                        blockGambling = true,
                                                                        smartSafeActive = true,
                                                                        safeSearchPacks = snap.safeSearchPacks
                                                                    )
                                                                    if (decision.action != BrowserShieldAction.NONE) {
                                                                        mainHandler.post { closePopupWebView() }
                                                                        return WebResourceResponse(
                                                                            "text/plain",
                                                                            "UTF-8",
                                                                            ByteArrayInputStream(ByteArray(0))
                                                                        )
                                                                    }
                                                                }
                                                                return super.shouldInterceptRequest(v, req)
                                                            }

                                                            override fun onPageFinished(v: WebView?, u: String?) {
                                                                super.onPageFinished(v, u)
                                                                runCatching { CookieManager.getInstance().flush() }
                                                                if (!u.isNullOrBlank()) {
                                                                    mainHandler.post { popupUrl = u }
                                                                    // If an auth popup redirects directly into the signed-in app
                                                                    // instead of calling window.close(), transfer the session cleanly
                                                                    // to the main tab and dismiss the modal.
                                                                    if (popupSawAuth &&
                                                                        !popupTransferredToParent &&
                                                                        (u.startsWith("http://", true) || u.startsWith("https://", true)) &&
                                                                        !SafeBrowserFilterHelper.isTransientAuthIntermediaryUrl(u) &&
                                                                        SafeBrowserFilterHelper.isCompatibilitySensitiveAppUrl(u)
                                                                    ) {
                                                                        mainHandler.postDelayed({
                                                                            if (popupWebView === v && !popupTransferredToParent) {
                                                                                popupTransferredToParent = true
                                                                                runCatching { CookieManager.getInstance().flush() }
                                                                                tabSawAuthHostMap[tabSnapshot.id] = true
                                                                                closePopupWebView()
                                                                                navigateToUrl(u, tabSnapshot.id)
                                                                            }
                                                                        }, 650L)
                                                                    }
                                                                }
                                                            }
                                                        }
                                                    }
                                                    mainHandler.post {
                                                        closePopupWebView()
                                                        popupTitle = "Sign In"
                                                        popupUrl = ""
                                                        popupWebView = modalPopupWv
                                                    }
                                                    val transport = resultMsg.obj as? WebView.WebViewTransport
                                                    transport?.webView = modalPopupWv
                                                    resultMsg.sendToTarget()
                                                    return true
                                                }

                                                override fun onShowFileChooser(
                                                    webView: WebView?,
                                                    filePathCallback: ValueCallback<Array<Uri>>?,
                                                    fileChooserParams: FileChooserParams?
                                                ): Boolean {
                                                    pendingFileChooserCallback?.onReceiveValue(emptyArray())
                                                    pendingFileChooserCallback = filePathCallback
                                                    preferences.beginAuthorizedExternalFlow()
                                                    val acceptTypes = fileChooserParams?.acceptTypes
                                                        ?.filter { !it.isNullOrBlank() }
                                                        ?.toTypedArray()
                                                        ?.takeIf { it.isNotEmpty() }
                                                        ?: arrayOf("*/*")
                                                    webFileChooserLauncher.launch(acceptTypes)
                                                    return true
                                                }

                                                override fun onPermissionRequest(request: PermissionRequest?) {
                                                    if (request == null) return
                                                    val resources = request.resources ?: emptyArray()
                                                    val reqType = when {
                                                        resources.contains(PermissionRequest.RESOURCE_VIDEO_CAPTURE) -> SitePermissionType.CAMERA
                                                        resources.contains(PermissionRequest.RESOURCE_AUDIO_CAPTURE) -> SitePermissionType.MICROPHONE
                                                        else -> {
                                                            request.deny()
                                                            return
                                                        }
                                                    }
                                                    val originUrl = request.origin?.toString().orEmpty()
                                                    mainHandler.post {
                                                        when (BrowserPermissionsStore.getPolicy(latestSitePermissionsJson, originUrl, reqType)) {
                                                            SitePermissionState.BLOCK -> request.deny()
                                                            SitePermissionState.ALLOW -> {
                                                                requestAndroidPermissionsForSite(reqType) { granted ->
                                                                    if (granted) request.grant(resources) else request.deny()
                                                                }
                                                            }
                                                            SitePermissionState.ASK -> {
                                                                pendingSitePrompt = PendingSitePermissionPrompt(
                                                                    origin = originUrl,
                                                                    type = reqType,
                                                                    webRequest = request
                                                                )
                                                            }
                                                        }
                                                    }
                                                }

                                                override fun onGeolocationPermissionsShowPrompt(
                                                    origin: String?,
                                                    callback: GeolocationPermissions.Callback?
                                                ) {
                                                    if (callback == null || origin.isNullOrBlank()) return
                                                    mainHandler.post {
                                                        when (BrowserPermissionsStore.getPolicy(latestSitePermissionsJson, origin, SitePermissionType.LOCATION)) {
                                                            SitePermissionState.BLOCK -> callback.invoke(origin, false, false)
                                                            SitePermissionState.ALLOW -> {
                                                                requestAndroidPermissionsForSite(SitePermissionType.LOCATION) { granted ->
                                                                    callback.invoke(origin, granted, false)
                                                                }
                                                            }
                                                            SitePermissionState.ASK -> {
                                                                pendingSitePrompt = PendingSitePermissionPrompt(
                                                                    origin = origin,
                                                                    type = SitePermissionType.LOCATION,
                                                                    geoCallback = callback
                                                                )
                                                            }
                                                        }
                                                    }
                                                }

                                                override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                                                    if (view == null) {
                                                        callback?.onCustomViewHidden()
                                                        return
                                                    }
                                                    customFullscreenView = view
                                                    customFullscreenCallback = callback
                                                }

                                                override fun onHideCustomView() {
                                                    customFullscreenCallback?.onCustomViewHidden()
                                                    customFullscreenView = null
                                                    customFullscreenCallback = null
                                                }
                                            }

                                            webViewClient = object : WebViewClient() {
                                                private fun evaluateAndEnforce(
                                                    targetUrl: String,
                                                    isMainFrame: Boolean,
                                                    snap: BrowserFilterSnapshot
                                                ): Boolean {
                                                    if (SafeBrowserFilterHelper.isExternalAppScheme(targetUrl)) {
                                                        mainHandler.post {
                                                            preferences.beginAuthorizedExternalFlow()
                                                            runCatching {
                                                                val extIntent = if (targetUrl.startsWith("intent:", ignoreCase = true)) {
                                                                    Intent.parseUri(targetUrl, Intent.URI_INTENT_SCHEME)
                                                                } else {
                                                                    Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl))
                                                                }.apply {
                                                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                                }
                                                                ctx.startActivity(extIntent)
                                                            }.onFailure {
                                                                runCatching {
                                                                    val parsed = Intent.parseUri(targetUrl, Intent.URI_INTENT_SCHEME)
                                                                    val fallback = parsed.getStringExtra("browser_fallback_url")
                                                                    if (!fallback.isNullOrBlank()) {
                                                                        loadUrl(fallback)
                                                                    }
                                                                }
                                                            }
                                                        }
                                                        return true
                                                    }

                                                    if (!isMainFrame) return false

                                                    val decision = SafeBrowserFilterHelper.decideActionForNavigation(
                                                        rawUrl = targetUrl,
                                                        isSheildlenzActive = snap.isSheildlenzActive,
                                                        customDomains = snap.customDomains,
                                                        customKeywords = snap.customKeywords,
                                                        blockAdult = true,
                                                        blockGambling = true,
                                                        smartSafeActive = true,
                                                        safeSearchPacks = snap.safeSearchPacks
                                                    )

                                                    when (decision.action) {
                                                        BrowserShieldAction.NONE -> return false
                                                        BrowserShieldAction.CLOSE_TAB_QUIETLY -> {
                                                            mainHandler.post {
                                                                val currentList = latestTabs
                                                                val closingId = tabSnapshot.id
                                                                destroyPooledWebView(closingId)
                                                                val (nextTabs, nextId) = SafeBrowserFilterHelper.closeTabAndEnsureFallback(
                                                                    currentList,
                                                                    closingId
                                                                )
                                                                tabs = nextTabs
                                                                activeTabId = nextId
                                                                val nextActive = nextTabs.firstOrNull { it.id == nextId }
                                                                val safeFallbackUrl = nextActive?.url ?: searchEngine.homeUrl
                                                                urlInput = if (nextActive?.isNewTabPage == true) "" else safeFallbackUrl
                                                                quietNoticeBanner = DiscreetAlertFormatter.tabAutoClosedNotice(snap.discreetMode)
                                                                if (nextActive?.isNewTabPage != true) {
                                                                    getPooledWebView(nextId)?.loadUrl(safeFallbackUrl)
                                                                }
                                                            }
                                                            return true
                                                        }
                                                        BrowserShieldAction.FULL_SHIELD_ENFORCEMENT -> {
                                                            val reason = decision.matchedReason ?: "Blocked by SakeAura Strict Guard"
                                                            mainHandler.post {
                                                                blockedStateByTab[tabSnapshot.id] = BlockedState(url = targetUrl, reason = reason)
                                                                pageLoadErrorByTab.remove(tabSnapshot.id)
                                                                runCatching {
                                                                    val category = when {
                                                                        reason.contains("Gambling", ignoreCase = true) -> BlockedDnsLogRepository.CATEGORY_GAMBLING
                                                                        reason.contains("Keyword", ignoreCase = true) -> BlockedDnsLogRepository.CATEGORY_CUSTOM_KEYWORD
                                                                        else -> BlockedDnsLogRepository.CATEGORY_ADULT
                                                                    }
                                                                    blockedDnsLogRepo.recordBlockedQuery(
                                                                        domain = Uri.parse(targetUrl).host ?: targetUrl,
                                                                        reasonCategory = category,
                                                                        matchedRule = reason
                                                                    )
                                                                    preferences.incrementSafeSearchBlockedCount()
                                                                    val esc = preferences.recordThreatAndCheckLockdown()
                                                                    if (esc.shouldLockdown) {
                                                                        val incident = preferences.engageFullDeviceLockdown(
                                                                            appName = "SakeAura",
                                                                            packageName = ctx.packageName,
                                                                            categoryName = category,
                                                                            details = reason
                                                                        )
                                                                        AegisLockdownService.start(ctx)
                                                                        overlayController.showLockdownOverlay(
                                                                            preferences.lockdownIncidentInfo.value.copy(detectedAtMillis = incident)
                                                                        )
                                                                    } else {
                                                                        overlayController.showWarningOverlay(
                                                                            appName = "SakeAura",
                                                                            packageName = ctx.packageName,
                                                                            categoryName = reason,
                                                                            warningNumber = esc.warningNumber,
                                                                            maxWarnings = esc.maxWarnings,
                                                                            warningOnly = esc.isWarningOnly
                                                                        )
                                                                    }
                                                                }
                                                            }
                                                            return true
                                                        }
                                                    }
                                                }

                                                override fun shouldOverrideUrlLoading(
                                                    view: WebView?,
                                                    request: WebResourceRequest?
                                                ): Boolean {
                                                    val targetUrl = request?.url?.toString() ?: return false
                                                    val snap = filterSnapshotRef.get()
                                                    val blocked = evaluateAndEnforce(targetUrl, request.isForMainFrame, snap)
                                                    if (blocked) return true
                                                    if (request.isForMainFrame) {
                                                        pageLoadErrorByTab.remove(tabSnapshot.id)
                                                        tabUrlsRef[tabSnapshot.id] = targetUrl
                                                        if (SafeBrowserFilterHelper.isTransientAuthIntermediaryUrl(targetUrl)) {
                                                            tabSawAuthHostMap[tabSnapshot.id] = true
                                                        }
                                                        if (tabSnapshot.id == latestActiveTabId) {
                                                            urlInput = targetUrl
                                                        }
                                                        tabs = tabs.map {
                                                            if (it.id == tabSnapshot.id) it.copy(url = targetUrl, isNewTabPage = false) else it
                                                        }
                                                    }
                                                    return false
                                                }

                                                override fun onPageStarted(
                                                    view: WebView?,
                                                    url: String?,
                                                    favicon: Bitmap?
                                                ) {
                                                    super.onPageStarted(view, url, favicon)
                                                    val startedUrl = url?.trim().orEmpty()
                                                    if (startedUrl.startsWith("http://", true) || startedUrl.startsWith("https://", true)) {
                                                        tabUrlsRef[tabSnapshot.id] = startedUrl
                                                        if (SafeBrowserFilterHelper.isTransientAuthIntermediaryUrl(startedUrl)) {
                                                            tabSawAuthHostMap[tabSnapshot.id] = true
                                                        }
                                                        mainHandler.post {
                                                            pageLoadErrorByTab.remove(tabSnapshot.id)
                                                            if (tabSnapshot.id == latestActiveTabId) {
                                                                urlInput = startedUrl
                                                            }
                                                            tabProgressMap[tabSnapshot.id] = 12
                                                            tabs = tabs.map {
                                                                if (it.id == tabSnapshot.id) {
                                                                    it.copy(
                                                                        url = startedUrl,
                                                                        isLoading = true,
                                                                        isNewTabPage = false
                                                                    )
                                                                } else it
                                                            }
                                                        }
                                                    }
                                                }

                                                override fun shouldInterceptRequest(
                                                    view: WebView?,
                                                    request: WebResourceRequest?
                                                ): WebResourceResponse? {
                                                    val url = request?.url?.toString() ?: return null
                                                    val snap = filterSnapshotRef.get()
                                                    if (request.isForMainFrame &&
                                                        (url.startsWith("http://", true) || url.startsWith("https://", true))
                                                    ) {
                                                        val decision = SafeBrowserFilterHelper.decideActionForNavigation(
                                                            rawUrl = url,
                                                            isSheildlenzActive = snap.isSheildlenzActive,
                                                            customDomains = snap.customDomains,
                                                            customKeywords = snap.customKeywords,
                                                            blockAdult = true,
                                                            blockGambling = true,
                                                            smartSafeActive = true,
                                                            safeSearchPacks = snap.safeSearchPacks
                                                        )
                                                        if (decision.action != BrowserShieldAction.NONE) {
                                                            evaluateAndEnforce(url, isMainFrame = true, snap = snap)
                                                            return WebResourceResponse(
                                                                "text/plain",
                                                                "UTF-8",
                                                                ByteArrayInputStream(ByteArray(0))
                                                            )
                                                        }
                                                        tabUrlsRef[tabSnapshot.id] = url
                                                    }
                                                    val pageOriginUrl = tabUrlsRef[tabSnapshot.id] ?: snap.activeTabUrl
                                                    val compatibilityBypass = SafeBrowserFilterHelper.shouldBypassSubresourceBlocking(url, pageOriginUrl)

                                                    if (!request.isForMainFrame &&
                                                        snap.adBlockEnabled &&
                                                        !compatibilityBypass &&
                                                        SafeBrowserFilterHelper.isTrackerOrAdDomain(url)
                                                    ) {
                                                        val lowerPath = url.substringBefore('?').lowercase()
                                                        val accept = request.requestHeaders["Accept"]?.lowercase().orEmpty()
                                                        val (mime, body) = when {
                                                            lowerPath.endsWith(".json") || accept.contains("application/json") ->
                                                                "application/json" to "{}"
                                                            lowerPath.endsWith(".css") || accept.contains("text/css") ->
                                                                "text/css" to ""
                                                            lowerPath.endsWith(".js") || lowerPath.endsWith(".mjs") ->
                                                                "application/javascript" to "/* SakeAura */"
                                                            else -> "text/plain" to ""
                                                        }
                                                        val corsHeaders = mapOf(
                                                            "Access-Control-Allow-Origin" to "*",
                                                            "Access-Control-Allow-Methods" to "GET, HEAD, OPTIONS",
                                                            "Access-Control-Allow-Headers" to "*"
                                                        )
                                                        return WebResourceResponse(
                                                            mime,
                                                            "UTF-8",
                                                            200,
                                                            "OK",
                                                            corsHeaders,
                                                            ByteArrayInputStream(body.toByteArray())
                                                        )
                                                    }
                                                    if (request.method.equals("GET", ignoreCase = true) &&
                                                        !snap.isIncognito &&
                                                        !compatibilityBypass
                                                    ) {
                                                        SakeAuraSitePreloader.lookupCachedResponse(
                                                            context = ctx,
                                                            preferences = preferences,
                                                            rawRequestUrl = url,
                                                            isMainFrame = request.isForMainFrame,
                                                            pageOriginUrl = pageOriginUrl
                                                        )?.let { cached ->
                                                            return cached
                                                        }
                                                    }
                                                    return super.shouldInterceptRequest(view, request)
                                                }

                                                override fun onReceivedError(
                                                    view: WebView?,
                                                    request: WebResourceRequest?,
                                                    error: WebResourceError?
                                                ) {
                                                    super.onReceivedError(view, request, error)
                                                    if (request?.isForMainFrame == true) {
                                                        val errCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                                            error?.errorCode ?: 0
                                                        } else {
                                                            0
                                                        }
                                                        // Ignore benign canceled/abort callbacks triggered by rapid redirects (e.g. OAuth)
                                                        if (errCode == ERROR_UNKNOWN || errCode == -3) return
                                                        val desc = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                                                            error?.description?.toString().orEmpty()
                                                        } else {
                                                            "Unable to load page"
                                                        }
                                                        val errUrl = request.url?.toString().orEmpty()
                                                        mainHandler.postDelayed({
                                                            val activeUrl = view?.url.orEmpty()
                                                            val stillOnErroredUrl = errUrl.isNotBlank() &&
                                                                activeUrl.substringBefore('#') == errUrl.substringBefore('#')
                                                            if (stillOnErroredUrl && blockedStateByTab[tabSnapshot.id] == null) {
                                                                pageLoadErrorByTab[tabSnapshot.id] = errUrl to desc
                                                            }
                                                        }, 250L)
                                                    }
                                                }

                                                override fun onReceivedSslError(
                                                    view: WebView?,
                                                    handler: SslErrorHandler?,
                                                    error: SslError?
                                                ) {
                                                    handler?.cancel()
                                                    val failedUrl = error?.url ?: view?.url ?: tabSnapshot.url
                                                    mainHandler.post {
                                                        if (blockedStateByTab[tabSnapshot.id] == null) {
                                                            pageLoadErrorByTab[tabSnapshot.id] = failedUrl to "Secure connection check failed. Verify device date/time and tap Retry."
                                                        }
                                                    }
                                                }

                                                override fun onPageFinished(view: WebView?, url: String?) {
                                                    super.onPageFinished(view, url)
                                                    if (url != null) {
                                                        val title = view?.title?.takeIf { it.isNotBlank() } ?: "SakeAura"
                                                        tabUrlsRef[tabSnapshot.id] = url
                                                        tabProgressMap[tabSnapshot.id] = 100
                                                        if (blockedStateByTab[tabSnapshot.id] == null) {
                                                            pageLoadErrorByTab.remove(tabSnapshot.id)
                                                        }
                                                        if (!tabSnapshot.isIncognito) {
                                                            runCatching { CookieManager.getInstance().flush() }
                                                        }
                                                        if (tabSnapshot.id == latestActiveTabId) {
                                                            urlInput = url
                                                        }
                                                        tabs = tabs.map {
                                                            if (it.id == tabSnapshot.id) {
                                                                it.copy(
                                                                    title = title.take(36),
                                                                    url = url,
                                                                    canGoBack = view?.canGoBack() == true,
                                                                    canGoForward = view?.canGoForward() == true,
                                                                    progress = 100,
                                                                    isLoading = false,
                                                                    isNewTabPage = false
                                                                )
                                                            } else it
                                                        }
                                                        recordHistory(url, title)
                                                        if (!tabSnapshot.isIncognito &&
                                                            blockedStateByTab[tabSnapshot.id] == null &&
                                                            (url.startsWith("http://", true) || url.startsWith("https://", true)) &&
                                                            !SafeBrowserFilterHelper.isTransientAuthIntermediaryUrl(url)
                                                        ) {
                                                            val postSignIn = tabSawAuthHostMap.remove(tabSnapshot.id) == true
                                                            val updatedScreens = SafeBrowserFilterHelper.recordVisitedScreen(
                                                                rawJson = preferences.browserVisitedScreensJson.value,
                                                                url = url,
                                                                title = title,
                                                                isPostSignIn = postSignIn
                                                            )
                                                            preferences.setBrowserVisitedScreensJson(updatedScreens)

                                                            val alreadyPreloaded = SakeAuraSitePreloader
                                                                .deserializePreloadedSites(preferences.browserPreloadedSitesJson.value)
                                                                .any { it.url == url }
                                                            val latestEntry = SafeBrowserFilterHelper
                                                                .deserializeVisitedScreens(updatedScreens)
                                                                .firstOrNull { it.url == url }
                                                            if (tabSnapshot.id == latestActiveTabId &&
                                                                !alreadyPreloaded &&
                                                                !dismissedPreloadPromptUrls.contains(url) &&
                                                                latestEntry != null &&
                                                                (postSignIn || latestEntry.visitCount >= 2 || SafeBrowserFilterHelper.isCompatibilitySensitiveAppUrl(url))
                                                            ) {
                                                                preloadPromptBanner = latestEntry
                                                            }
                                                        }
                                                    }
                                                }

                                                override fun onRenderProcessGone(
                                                    view: WebView?,
                                                    detail: RenderProcessGoneDetail?
                                                ): Boolean {
                                                    val didCrash = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                                        detail?.didCrash() ?: true
                                                    } else {
                                                        true
                                                    }
                                                    android.util.Log.w(
                                                        "SakeAuraWebView",
                                                        "Renderer process exited (didCrash=$didCrash); recovering safely"
                                                    )
                                                    mainHandler.post {
                                                        webViewPool.remove(tabSnapshot.id)
                                                        incognitoWebViewPool.remove(tabSnapshot.id)
                                                        if (webViewHolder[0] === view) {
                                                            webViewHolder[0] = null
                                                        }
                                                        runCatching {
                                                            view?.stopLoading()
                                                            view?.webChromeClient = null
                                                            (view?.parent as? ViewGroup)?.removeView(view)
                                                            view?.removeAllViews()
                                                            view?.destroy()
                                                        }
                                                        val nowElapsed = SystemClock.elapsedRealtime()
                                                        val rapidCrash = (nowElapsed - lastRendererCrashElapsedMs) < 4_500L
                                                        lastRendererCrashElapsedMs = nowElapsed
                                                        if (rapidCrash) {
                                                            val tabId = tabSnapshot.id
                                                            tabs = tabs.map { t ->
                                                                if (t.id == tabId) {
                                                                    t.copy(
                                                                        title = if (t.isIncognito) "Incognito" else "Speed Dial",
                                                                        url = NEW_TAB_INTERNAL_URL,
                                                                        isNewTabPage = true,
                                                                        isLoading = false,
                                                                        progress = 0
                                                                    )
                                                                } else t
                                                            }
                                                            urlInput = ""
                                                            quietNoticeBanner = "Tab returned to Speed Dial after repeated page crash."
                                                        } else {
                                                            quietNoticeBanner = "Browser renderer recovered automatically."
                                                        }
                                                        webViewRecoveryEpoch++
                                                    }
                                                    return true
                                                }
                                            }
                                        }

                                        if (existingPooled == null) {
                                            val pool = if (tabSnapshot.isIncognito) incognitoWebViewPool else webViewPool
                                            if (pool.size >= 6) {
                                                val oldestId = pool.keys.firstOrNull { it != tabSnapshot.id }
                                                if (oldestId != null) {
                                                    destroyPooledWebView(oldestId)
                                                }
                                            }
                                            pool[tabSnapshot.id] = wv
                                        }
                                        tabUrlsRef[tabSnapshot.id] = tabSnapshot.url
                                        if (wv.url.isNullOrBlank() || wv.url == "about:blank" || existingPooled == null) {
                                            wv.loadUrl(tabSnapshot.url)
                                        }
                                        webViewHolder[0] = wv
                                        wv
                                    },
                                    update = { wv ->
                                        webViewHolder[0] = wv
                                        if (wv.settings.javaScriptEnabled != javaScriptEnabled) {
                                            wv.settings.javaScriptEnabled = javaScriptEnabled
                                        }
                                        applyUserAgent(wv, activeTab.desktopMode)
                                    },
                                    onRelease = { wv ->
                                        if (webViewHolder[0] === wv) {
                                            webViewHolder[0] = null
                                        }
                                        val isPooled = tabs.any { it.id == tabIdForRelease(wv, webViewPool, incognitoWebViewPool) }
                                        if (isPooled) {
                                            (wv.parent as? ViewGroup)?.removeView(wv)
                                        } else {
                                            runCatching {
                                                wv.stopLoading()
                                                wv.webChromeClient = null
                                                (wv.parent as? ViewGroup)?.removeView(wv)
                                                wv.removeAllViews()
                                                wv.destroy()
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clipToBounds()
                                        .testTag("safe_browser_webview")
                                )
                            }
                        }
                        if (!isFullScreen) {
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .vipAnimatedCorners(
                                        cornerRadius = 18.dp,
                                        accentStart = if (isCurrentIncognito) IncognitoAccent else AegisPrimaryCyan,
                                        accentEnd = AegisEmeraldTeal,
                                        strokeWidth = 1.8.dp
                                    )
                            )
                        }
                    }
                }

                // Floating Exit Fullscreen Pill when in Fullscreen Browser Mode
                if (isFullScreen) {
                    Surface(
                        onClick = { isFullScreen = false },
                        shape = RoundedCornerShape(50),
                        color = AegisPurple.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(16.dp)
                            .heightIn(min = 48.dp)
                            .testTag("safe_browser_exit_fullscreen_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Default.FullscreenExit, contentDescription = "Exit Fullscreen", tint = Color.White, modifier = Modifier.size(18.dp))
                            Text("Exit Fullscreen", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // In-Context Popup / Google OAuth Modal WebView Overlay (outside clipped viewport)
        val livePopupWv = popupWebView
        if (livePopupWv != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 10.dp, vertical = 24.dp)
                    .testTag("safe_browser_popup_overlay")
            ) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = AegisLavenderSoft,
                    border = BorderStroke(1.5.dp, AegisPrimaryCyan),
                    modifier = Modifier.fillMaxSize()
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = popupTitle,
                                    color = AegisTextPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (popupUrl.isNotBlank()) {
                                    Text(
                                        text = popupUrl,
                                        color = AegisTextSecondary,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            IconButton(
                                onClick = { closePopupWebView() },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("safe_browser_popup_close_button")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = "Close Window", tint = AegisTextPrimary)
                            }
                        }
                        AndroidView(
                            factory = { livePopupWv },
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        )
                    }
                }
            }
        }

        // Unclipped Full-Bleed HTML5 Fullscreen Video Overlay
        val fsView = customFullscreenView
        if (fsView != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .testTag("safe_browser_video_fullscreen_overlay")
            ) {
                AndroidView(
                    factory = { ctx ->
                        (fsView.parent as? ViewGroup)?.removeView(fsView)
                        FrameLayout(ctx).apply {
                            addView(
                                fsView,
                                FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            )
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
                Surface(
                    onClick = {
                        customFullscreenCallback?.onCustomViewHidden()
                        customFullscreenView = null
                        customFullscreenCallback = null
                    },
                    shape = RoundedCornerShape(50),
                    color = Color.Black.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(16.dp)
                        .heightIn(min = 48.dp)
                        .testTag("safe_browser_exit_video_fullscreen")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Default.FullscreenExit, contentDescription = "Exit Video Fullscreen", tint = Color.White, modifier = Modifier.size(18.dp))
                        Text("Exit", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    // Bookmarks / History / Downloads Dialog
    BrowserLibraryDrawerDialog(
        activeSheet = activeSheet,
        bookmarks = bookmarks,
        historyEntries = historyEntries,
        downloadItems = downloadItems,
        onNavigateToUrl = { navigateToUrl(it) },
        onClearHistory = { preferences.setBrowserHistoryJson("") },
        onOpenDownload = { item ->
            if (!BrowserPdfExportHelper.openSavedDownload(context, item)) {
                Toast.makeText(context, "Unable to open downloaded file", Toast.LENGTH_SHORT).show()
            }
        },
        onDismiss = { activeSheet = BrowserDrawerSheet.NONE }
    )

    // 2-Column Tab Grid Switcher Dialog
    if (showTabGridDialog) {
        TabGridSwitcherDialog(
            tabs = tabs,
            activeTabId = activeTab.id,
            onSelectTab = { tab ->
                showTabGridDialog = false
                selectTab(tab)
            },
            onCloseTab = { tab -> closeTab(tab) },
            onNewRegularTab = {
                showTabGridDialog = false
                openNewTab(incognito = false)
            },
            onNewIncognitoTab = {
                showTabGridDialog = false
                openNewTab(incognito = true)
            },
            onCloseAllIncognito = {
                val incognitoIds = tabs.filter { it.isIncognito }.map { it.id }
                incognitoIds.forEach { destroyPooledWebView(it) }
                val filtered = tabs.filterNot { it.isIncognito }
                tabs = filtered.ifEmpty {
                    listOf(BrowserTabState(title = "Speed Dial", url = NEW_TAB_INTERNAL_URL, isNewTabPage = true, desktopMode = desktopDefault))
                }
                activeTabId = tabs.first().id
                urlInput = if (tabs.first().isNewTabPage) "" else tabs.first().url
                runCatching { CookieManager.getInstance().flush() }
            },
            onDismiss = { showTabGridDialog = false }
        )
    }

    // Per-Site Permissions Manager Dialog (Camera / Mic / Location / Save Screen / Clean Reload)
    if (showSitePermissionsDialog) {
        val isCurrentPreloaded = preloadedSites.any { it.url == activeTab.url }
        SitePermissionsDialog(
            currentUrl = activeTab.url,
            sitePermissionsJson = sitePermissionsJson,
            isShieldActive = isSheildlenzActive,
            isCurrentScreenPreloaded = isCurrentPreloaded,
            onUpdatePolicy = { type, nextState ->
                val updatedJson = BrowserPermissionsStore.updatePolicy(sitePermissionsJson, activeTab.url, type, nextState)
                preferences.setBrowserSitePermissionsJson(updatedJson)
            },
            onPinSiteToHome = {
                showSitePermissionsDialog = false
                val pinned = HomeShortcutHelper.pinWebsiteToHome(context, activeTab.title, activeTab.url)
                Toast.makeText(
                    context,
                    if (pinned) "Added '${activeTab.title}' shortcut" else "Open a live site first to pin",
                    Toast.LENGTH_SHORT
                ).show()
            },
            onDownloadCurrentScreen = {
                showSitePermissionsDialog = false
                val target = activeTab.url
                if (target.startsWith("http://", true) || target.startsWith("https://", true)) {
                    SakeAuraSitePreloader.preloadSiteInBackground(
                        context = context,
                        preferences = preferences,
                        rawUrl = target,
                        setAsHomeSite = false,
                        preferredTitle = activeTab.title
                    ) { entry ->
                        Toast.makeText(
                            context,
                            if (entry.status == PreloadedSiteEntry.STATUS_READY) {
                                "Saved ${entry.title} for next time"
                            } else {
                                "Queued ${entry.title} for download"
                            },
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    Toast.makeText(context, "Downloading screen for next time...", Toast.LENGTH_SHORT).show()
                }
            },
            onCleanReloadSite = {
                showSitePermissionsDialog = false
                val wv = getPooledWebView(activeTab.id) ?: webViewHolder[0]
                SakeAuraSitePreloader.clearSiteRuntimeCachesForUrl(wv, activeTab.url)
                wv?.reload()
                Toast.makeText(context, "Reloading clean without cached scripts", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showSitePermissionsDialog = false }
        )
    }

    // One-Tap Full Browser Pro Confirmation & Auto-Caching Dialog
    if (showUpgradeConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showUpgradeConfirmDialog = false },
            containerColor = AegisLavenderSoft,
            modifier = Modifier
                .vipAnimatedCorners(
                    cornerRadius = 22.dp,
                    accentStart = AegisPrimaryCyan,
                    accentEnd = AegisPurple,
                    strokeWidth = 2.dp
                )
                .testTag("safe_browser_upgrade_confirm_dialog"),
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SafeBrowserBrandIcon(size = 30.dp, isProUnlocked = true)
                    Text(
                        text = "Confirm SakeAura Pro & Chrome Cache",
                        fontFamily = ClassicalDisplayFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = AegisTextPrimary
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "With one tap, SakeAura upgrades to the Full Browser Engine and automatically caches Chrome-compatible browser components:",
                        color = AegisTextSecondary,
                        fontSize = 12.5.sp,
                        fontFamily = ClassicalBodyFont
                    )
                    ChromeComponentCacheManager.CORE_CHROME_MODULES.forEach { moduleName ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(AegisEmeraldTeal)
                            )
                            Text(
                                text = moduleName,
                                color = AegisTextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = ClassicalBodyFont
                            )
                        }
                    }
                    Text(
                        text = "Includes Chrome-style Speed Dial, Persistent Sessions, Backend Website Preloading, Incognito, Ad Shield, Print/PDF export, Per-Site Permissions, and Home Screen Icon pinning.",
                        color = AegisPurple,
                        fontSize = 11.sp,
                        fontFamily = ClassicalBodyFont
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showUpgradeConfirmDialog = false
                        if (!isUpgradingEngine) {
                            AegisSoundEffects.playModeOn(context)
                            isUpgradingEngine = true
                            upgradeProgress = 0.12f
                            scope.launch {
                                for (step in 1..8) {
                                    delay(55L)
                                    upgradeProgress = step / 8f
                                }
                                val result = ChromeComponentCacheManager.autoCacheChromeComponents(
                                    context = context,
                                    preferences = preferences,
                                    webView = webViewPool[activeTab.id] ?: webViewHolder[0]
                                )
                                HomeShortcutHelper.pushDynamicBrowserShortcut(context)
                                if (!preferences.browserPinPromptShown.value) {
                                    preferences.setBrowserPinPromptShown(true)
                                    val pinRes = HomeShortcutHelper.pinStandaloneBrowserToHomeWithDetails(context)
                                    preferences.setBrowserLauncherAliasEnabled(pinRes.launcherAliasEnabled)
                                    homeAliasActive = pinRes.launcherAliasEnabled
                                }
                                isUpgradingEngine = false
                                Toast.makeText(
                                    context,
                                    "SakeAura Pro Ready • ${result.cachedModulesCount} Chrome components auto-cached",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AegisPurple,
                        contentColor = AegisOnPrimaryWhite
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("safe_browser_confirm_upgrade_button")
                ) {
                    Text("Confirm & Auto-Cache", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = { showUpgradeConfirmDialog = false },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("safe_browser_cancel_upgrade_button")
                ) {
                    Text("Stay Light", color = AegisTextSecondary)
                }
            }
        )
    }

    // SakeAura Full Settings Dialog
    if (showBrowserSettingsDialog) {
        BrowserSettingsFullDialog(
            preferences = preferences,
            searchEngine = searchEngine,
            adBlockEnabled = adBlockEnabled,
            popupsBlocked = popupsBlocked,
            javaScriptEnabled = javaScriptEnabled,
            desktopDefault = desktopDefault,
            homeUrl = homeUrl,
            currentPageUrl = activeTab.url,
            preloadAutoSync = preloadAutoSync,
            preloadedSites = preloadedSites,
            visitedScreens = visitedScreens,
            homeAliasEnabled = homeAliasActive,
            chromeCachedCount = chromeCachedCount,
            sitePermissionsJson = sitePermissionsJson,
            onSearchEngineChanged = { engine ->
                preferences.setBrowserSearchEngine(engine)
                Toast.makeText(context, "Search engine set to ${engine.displayName}", Toast.LENGTH_SHORT).show()
            },
            onSaveHomeAndPreload = { rawSiteUrl, setAsHome ->
                val normalized = SakeAuraSitePreloader.normalizeWebsiteUrl(rawSiteUrl)
                if (normalized == null) {
                    Toast.makeText(context, "Enter a valid website URL (e.g. khanacademy.org)", Toast.LENGTH_SHORT).show()
                } else {
                    val violation = SafeBrowserFilterHelper.evaluateSafeBrowserUrl(
                        rawUrl = normalized,
                        customDomains = customDomains,
                        customKeywords = customKeywords,
                        blockAdult = true,
                        blockGambling = true,
                        smartSafeActive = true,
                        safeSearchPacks = safeSearchPacks
                    )
                    if (violation != null) {
                        Toast.makeText(context, "Blocked by SakeAura Strict Guard", Toast.LENGTH_SHORT).show()
                    } else {
                        SakeAuraSitePreloader.preloadSiteInBackground(
                            context = context,
                            preferences = preferences,
                            rawUrl = normalized,
                            setAsHomeSite = setAsHome
                        ) { entry ->
                            val statusMsg = if (entry.status == PreloadedSiteEntry.STATUS_READY) {
                                "Cached ${entry.title} (${entry.cachedFilesCount} files) for instant open"
                            } else {
                                "Saved ${entry.title}; will auto-sync in background"
                            }
                            Toast.makeText(context, statusMsg, Toast.LENGTH_SHORT).show()
                        }
                        Toast.makeText(
                            context,
                            if (setAsHome) "Home website set & caching in backend..." else "Downloading site in backend for instant open...",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            },
            onDownloadSuggestedScreen = { screen ->
                SakeAuraSitePreloader.preloadSiteInBackground(
                    context = context,
                    preferences = preferences,
                    rawUrl = screen.url,
                    setAsHomeSite = false,
                    preferredTitle = screen.title
                ) { entry ->
                    Toast.makeText(
                        context,
                        if (entry.status == PreloadedSiteEntry.STATUS_READY) {
                            "Saved ${entry.title} for next time"
                        } else {
                            "Queued ${entry.title} for download"
                        },
                        Toast.LENGTH_SHORT
                    ).show()
                }
                Toast.makeText(context, "Downloading ${screen.title} for next time...", Toast.LENGTH_SHORT).show()
            },
            onSyncPreloadedSitesNow = {
                SakeAuraSitePreloader.syncAllPickedSitesInBackground(context, preferences)
                Toast.makeText(context, "Syncing cached websites in background...", Toast.LENGTH_SHORT).show()
            },
            onRemovePreloadedSite = { siteUrl ->
                SakeAuraSitePreloader.removePreloadedSite(context, preferences, siteUrl)
                Toast.makeText(context, "Removed cached site", Toast.LENGTH_SHORT).show()
            },
            onOpenPreloadedSite = { siteUrl ->
                showBrowserSettingsDialog = false
                navigateToUrl(siteUrl)
            },
            onToggleHomeAlias = { enabled ->
                val ok = HomeShortcutHelper.setLauncherAliasEnabled(context, enabled)
                preferences.setBrowserLauncherAliasEnabled(enabled && ok)
                homeAliasActive = enabled && ok
                Toast.makeText(
                    context,
                    if (enabled && ok) "SakeAura icon shown on Home / App Drawer" else "SakeAura launcher icon hidden",
                    Toast.LENGTH_SHORT
                ).show()
            },
            onReCacheChrome = {
                val res = ChromeComponentCacheManager.autoCacheChromeComponents(
                    context,
                    preferences,
                    webViewPool[activeTab.id] ?: webViewHolder[0]
                )
                Toast.makeText(context, "Refreshed ${res.cachedModulesCount} Chrome modules", Toast.LENGTH_SHORT).show()
            },
            onImportChrome = {
                showBrowserSettingsDialog = false
                runChromeAutoImport(showPromptIfEmpty = true)
            },
            onRequestDefaultBrowser = {
                showBrowserSettingsDialog = false
                requestDefaultBrowserRole()
            },
            onPinBrowserIcon = {
                showBrowserSettingsDialog = false
                triggerPinStandaloneBrowser()
            },
            onPrintPage = {
                showBrowserSettingsDialog = false
                if (!BrowserPdfExportHelper.printWebPage(
                        context,
                        webViewPool[activeTab.id] ?: webViewHolder[0],
                        activeTab.title
                    )
                ) {
                    Toast.makeText(context, "Open a webpage first to print", Toast.LENGTH_SHORT).show()
                }
            },
            onSavePdfPage = {
                showBrowserSettingsDialog = false
                val saved = BrowserPdfExportHelper.saveWebPageAsPdf(
                    context,
                    webViewPool[activeTab.id] ?: webViewHolder[0],
                    activeTab.title,
                    activeTab.url
                )
                if (saved != null) {
                    recordDownload(saved)
                    Toast.makeText(context, "Saved ${saved.fileName} in Downloads", Toast.LENGTH_SHORT).show()
                }
            },
            onClearBrowsingData = {
                clearAllBrowserSessionData(preferences, webViewPool[activeTab.id] ?: webViewHolder[0], context)
            },
            onDismiss = { showBrowserSettingsDialog = false }
        )
    }

    if (showChromeImportGuidedDialog) {
        ChromeImportGuidedDialog(
            hasGrantedFolder = chromeImportTreeUri.isNotBlank(),
            onAutoScanNow = {
                runChromeAutoImport(showPromptIfEmpty = false)
            },
            onGrantFolderAccess = {
                preferences.beginAuthorizedExternalFlow()
                chromeFolderTreeLauncher.launch(null)
            },
            onPickExportedFile = {
                showChromeImportGuidedDialog = false
                preferences.beginAuthorizedExternalFlow()
                chromeFileImportLauncher.launch(arrayOf("text/html", "application/json", "*/*"))
            },
            onDismiss = { showChromeImportGuidedDialog = false }
        )
    }

    // In-App Site Runtime Permission Prompt (Camera / Mic / Location)
    val sitePrompt = pendingSitePrompt
    if (sitePrompt != null) {
        AlertDialog(
            onDismissRequest = {
                sitePrompt.webRequest?.deny()
                sitePrompt.geoCallback?.invoke(sitePrompt.origin, false, false)
                pendingSitePrompt = null
            },
            containerColor = AegisLavenderSoft,
            modifier = Modifier.testTag("site_runtime_prompt_dialog"),
            title = {
                Text(
                    text = "Allow ${sitePrompt.type.label}?",
                    fontFamily = ClassicalDisplayFont,
                    fontWeight = FontWeight.Bold,
                    color = AegisTextPrimary
                )
            },
            text = {
                Text(
                    text = "${sitePrompt.origin.ifBlank { "This website" }} wants to access your device ${sitePrompt.type.label.lowercase()}.",
                    color = AegisTextSecondary,
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingSitePrompt = null
                        val updated = BrowserPermissionsStore.updatePolicy(
                            sitePermissionsJson,
                            sitePrompt.origin,
                            sitePrompt.type,
                            SitePermissionState.ALLOW
                        )
                        preferences.setBrowserSitePermissionsJson(updated)
                        requestAndroidPermissionsForSite(sitePrompt.type) { granted ->
                            sitePrompt.webRequest?.let { req ->
                                if (granted) req.grant(req.resources) else req.deny()
                            }
                            sitePrompt.geoCallback?.invoke(sitePrompt.origin, granted, false)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AegisEmeraldTeal, contentColor = AegisOnPrimaryWhite)
                ) {
                    Text("Allow")
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        pendingSitePrompt = null
                        val updated = BrowserPermissionsStore.updatePolicy(
                            sitePermissionsJson,
                            sitePrompt.origin,
                            sitePrompt.type,
                            SitePermissionState.BLOCK
                        )
                        preferences.setBrowserSitePermissionsJson(updated)
                        sitePrompt.webRequest?.deny()
                        sitePrompt.geoCallback?.invoke(sitePrompt.origin, false, false)
                    }
                ) {
                    Text("Block")
                }
            }
        )
    }
}

private fun tabIdForRelease(
    wv: WebView,
    regularPool: Map<String, WebView>,
    incognitoPool: Map<String, WebView>
): String? {
    return regularPool.entries.firstOrNull { it.value === wv }?.key
        ?: incognitoPool.entries.firstOrNull { it.value === wv }?.key
}
