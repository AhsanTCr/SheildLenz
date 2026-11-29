package com.example.ui.browser

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.webkit.CookieManager
import android.webkit.WebResourceResponse
import android.webkit.WebStorage
import android.webkit.WebView
import com.example.data.preferences.AegisPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.net.URI
import java.security.MessageDigest
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

data class PreloadedSiteEntry(
    val url: String,
    val host: String,
    val title: String,
    val status: String = STATUS_READY,
    val cachedFilesCount: Int = 0,
    val totalBytes: Long = 0L,
    val lastSyncedMillis: Long = 0L,
    val isHomeSite: Boolean = false
) {
    companion object {
        const val STATUS_QUEUED = "QUEUED"
        const val STATUS_DOWNLOADING = "DOWNLOADING"
        const val STATUS_READY = "READY"
        const val STATUS_BLOCKED = "BLOCKED"
        const val STATUS_ERROR = "ERROR"
    }
}

internal data class CachedResourceIndexEntry(
    val urlKey: String,
    val filePath: String,
    val mimeType: String,
    val charset: String?,
    val cachedAtMillis: Long,
    val siteKey: String,
    val isMainHtml: Boolean = false,
    val offlineOnlyHtml: Boolean = false
)

/**
 * Backend Website Pre-Downloader & Cache-First Interceptor for SakeAura.
 * Downloads user-selected websites (HTML + static CSS/JS/font/icon assets) in app-private storage
 * in the background and serves static assets instantaneously via WebView shouldInterceptRequest.
 *
 * Cross-host redirects, auth/sign-in pages, and per-request CSP nonce / dynamic SPAs (e.g.
 * notebook.google.com, notebooklm.google.com, docs.google.com) never serve stale/mismatched HTML
 * over live connections so origins, cookies, and redirects behave identically to Chrome while
 * cached static JS/CSS/fonts load instantly.
 */
object SakeAuraSitePreloader {

    private const val CACHE_DIR_NAME = "sakeaura_offline_cache"
    private const val LEGACY_INDEX_FILE_NAME = "cache_index.json"
    private const val INDEX_FILE_NAME = "cache_index_v2.json"
    private const val MAX_ASSETS_PER_SITE = 32
    private const val MAX_BYTES_PER_SITE = 16L * 1024L * 1024L
    private const val MAX_ASSET_BYTES = 3L * 1024L * 1024L
    private const val STALE_AFTER_MS = 6L * 60L * 60L * 1000L
    private const val REVALIDATE_COOLDOWN_MS = 15L * 60L * 1000L

    private const val CHROME_MOBILE_UA =
        "Mozilla/5.0 (Linux; Android 14; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    private val AUTH_HOST_MARKERS = listOf(
        "accounts.google.",
        "login.microsoftonline.",
        "login.live.",
        "appleid.apple.",
        "auth0.com",
        "okta.com"
    )

    private val AUTH_PATH_MARKERS = listOf(
        "/servicelogin",
        "/v3/signin",
        "/signin",
        "/oauth",
        "/authorize"
    )

    private val DYNAMIC_GOOGLE_SPA_HOSTS = listOf(
        "notebook.google.",
        "notebooklm.google.",
        "gemini.google.",
        "aistudio.google.",
        "colab.research.google.",
        "docs.google.",
        "drive.google.",
        "classroom.google.",
        "sheets.google.",
        "slides.google.",
        "mail.google.",
        "meet.google.",
        "ogs.google.",
        "clients6.google.",
        "apis.google."
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val indexLoaded = AtomicBoolean(false)
    private val prewarmed = AtomicBoolean(false)
    private val activeDownloads = ConcurrentHashMap.newKeySet<String>()
    private val lastRevalidateAttempt = ConcurrentHashMap<String, Long>()
    private val resourceIndex = ConcurrentHashMap<String, CachedResourceIndexEntry>()
    private val indexLock = Any()

    private val webViewCookieJar = object : CookieJar {
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            runCatching {
                val cm = CookieManager.getInstance()
                val targetUrl = url.toString()
                cookies.forEach { cookie ->
                    cm.setCookie(targetUrl, cookie.toString())
                }
            }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val rawCookieHeader = runCatching {
                CookieManager.getInstance().getCookie(url.toString())
            }.getOrNull().orEmpty()
            if (rawCookieHeader.isBlank()) return emptyList()
            return rawCookieHeader.split(';')
                .mapNotNull { pair ->
                    val trimmed = pair.trim()
                    if (trimmed.isEmpty()) return@mapNotNull null
                    runCatching { Cookie.parse(url, trimmed) }.getOrNull()
                }
        }
    }

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .cookieJar(webViewCookieJar)
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    fun prewarmEngine(context: Context, preferences: AegisPreferences) {
        val appCtx = context.applicationContext
        runCatching {
            CookieManager.getInstance().apply {
                setAcceptCookie(true)
            }
            WebStorage.getInstance()
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                WebView.startSafeBrowsing(appCtx) {}
            }
        }
        if (prewarmed.compareAndSet(false, true)) {
            scope.launch {
                ensureIndexLoaded(appCtx)
                purgeStaleDynamicSpaEntries(appCtx)
                syncStaleSitesIfNeeded(appCtx, preferences)
            }
        }
    }

    private const val CURRENT_SPA_CACHE_REPAIR_VERSION = 2

    fun repairLegacyDynamicSpaWebStorageIfNeeded(
        webView: WebView?,
        preferences: AegisPreferences
    ) {
        if (preferences.browserSpaCacheRepairVersion.value >= CURRENT_SPA_CACHE_REPAIR_VERSION) {
            return
        }
        runCatching {
            webView?.clearCache(true)
            val storage = WebStorage.getInstance()
            listOf(
                "https://notebooklm.google.com",
                "https://notebook.google.com",
                "https://gemini.google.com",
                "https://aistudio.google.com",
                "https://colab.research.google.com"
            ).forEach { origin ->
                storage.deleteOrigin(origin)
            }
            CookieManager.getInstance().flush()
            preferences.setBrowserSpaCacheRepairVersion(CURRENT_SPA_CACHE_REPAIR_VERSION)
        }
    }

    fun clearSiteRuntimeCachesForUrl(webView: WebView?, rawUrl: String) {
        runCatching {
            webView?.clearCache(true)
            val storage = WebStorage.getInstance()
            val origin = BrowserPermissionsStore.extractOrigin(rawUrl)
            if (origin.isNotBlank()) {
                storage.deleteOrigin(origin)
                if (origin.contains("notebook", ignoreCase = true)) {
                    storage.deleteOrigin("https://notebooklm.google.com")
                    storage.deleteOrigin("https://notebook.google.com")
                }
            }
            CookieManager.getInstance().flush()
        }
    }

    private fun purgeStaleDynamicSpaEntries(appCtx: Context) {
        synchronized(indexLock) {
            val staleKeys = resourceIndex.entries
                .filter { (urlKey, entry) ->
                    SafeBrowserFilterHelper.isCompatibilitySensitiveAppUrl(urlKey) &&
                        !entry.offlineOnlyHtml
                }
                .map { it.key }
            if (staleKeys.isNotEmpty()) {
                staleKeys.forEach { resourceIndex.remove(it) }
                saveIndexToDisk(appCtx)
            }
        }
    }

    fun normalizeWebsiteUrl(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return null
        val withScheme = when {
            trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true) -> trimmed
            trimmed.contains('.') && !trimmed.contains(' ') -> "https://$trimmed"
            else -> return null
        }
        return runCatching {
            val uri = Uri.parse(withScheme)
            val host = uri.host?.takeIf { it.isNotBlank() } ?: return null
            val path = uri.encodedPath?.takeIf { it.isNotBlank() } ?: "/"
            val query = uri.encodedQuery?.let { "?$it" }.orEmpty()
            val scheme = uri.scheme?.lowercase(Locale.US) ?: "https"
            "$scheme://$host$path$query"
        }.getOrNull()
    }

    fun preloadSiteInBackground(
        context: Context,
        preferences: AegisPreferences,
        rawUrl: String,
        setAsHomeSite: Boolean = false,
        preferredTitle: String? = null,
        onComplete: ((PreloadedSiteEntry) -> Unit)? = null
    ) {
        val appCtx = context.applicationContext
        val normalized = normalizeWebsiteUrl(rawUrl) ?: return
        if (setAsHomeSite) {
            preferences.setBrowserHomeUrl(normalized)
        }
        runCatching { CookieManager.getInstance().flush() }
        val host = runCatching { Uri.parse(normalized).host.orEmpty() }.getOrDefault("")
        val fallbackLabel = preferredTitle?.trim()?.takeIf { it.isNotBlank() }
            ?: host.removePrefix("www.").ifBlank { "Picked Site" }
        upsertSiteEntry(
            preferences = preferences,
            entry = PreloadedSiteEntry(
                url = normalized,
                host = host,
                title = fallbackLabel.take(42),
                status = PreloadedSiteEntry.STATUS_QUEUED,
                isHomeSite = setAsHomeSite || preferences.browserHomeUrl.value == normalized
            )
        )

        scope.launch {
            val result = downloadSitePackageBlocking(
                appCtx = appCtx,
                preferences = preferences,
                targetUrl = normalized,
                isHomeSite = setAsHomeSite,
                preferredTitle = preferredTitle
            )
            onComplete?.let { cb ->
                kotlinx.coroutines.withContext(Dispatchers.Main) {
                    cb(result)
                }
            }
        }
    }

    fun syncAllPickedSitesInBackground(context: Context, preferences: AegisPreferences) {
        val appCtx = context.applicationContext
        scope.launch {
            val sites = deserializePreloadedSites(preferences.browserPreloadedSitesJson.value)
            sites.forEach { site ->
                downloadSitePackageBlocking(appCtx, preferences, site.url, site.isHomeSite)
            }
        }
    }

    fun removePreloadedSite(context: Context, preferences: AegisPreferences, targetUrl: String) {
        val appCtx = context.applicationContext
        val normalized = normalizeWebsiteUrl(targetUrl) ?: targetUrl.trim()
        val siteKey = hashKey(canonicalSiteKey(normalized))
        val updated = deserializePreloadedSites(preferences.browserPreloadedSitesJson.value)
            .filterNot { it.url == normalized || canonicalSiteKey(it.url) == canonicalSiteKey(normalized) }
        preferences.setBrowserPreloadedSitesJson(serializePreloadedSites(updated))
        if (preferences.browserHomeUrl.value == normalized) {
            preferences.setBrowserHomeUrl("")
        }
        scope.launch {
            ensureIndexLoaded(appCtx)
            synchronized(indexLock) {
                val toRemove = resourceIndex.entries.filter { it.value.siteKey == siteKey }.map { it.key }
                toRemove.forEach { resourceIndex.remove(it) }
                File(cacheRootDir(appCtx), siteKey).deleteRecursively()
                saveIndexToDisk(appCtx)
            }
        }
    }

    fun lookupCachedResponse(
        context: Context,
        preferences: AegisPreferences,
        rawRequestUrl: String,
        isMainFrame: Boolean,
        networkOnlineOverride: Boolean? = null,
        pageOriginUrl: String = ""
    ): WebResourceResponse? {
        if (!rawRequestUrl.startsWith("http://", true) && !rawRequestUrl.startsWith("https://", true)) {
            return null
        }
        val appCtx = context.applicationContext
        ensureIndexLoaded(appCtx)

        val online = networkOnlineOverride ?: isNetworkAvailable(appCtx)
        // Prioritize full live compatibility when online for Google Workspace, AI SPAs & auth flows:
        // let Chromium handle live Service Workers, CORS, module scripts, and cookies directly.
        if (online && SafeBrowserFilterHelper.shouldBypassSubresourceBlocking(rawRequestUrl, pageOriginUrl)) {
            return null
        }

        val exactKey = canonicalUrlKey(rawRequestUrl)
        val noTrailingSlashKey = exactKey.trimEnd('/')
        val hit = resourceIndex[exactKey]
            ?: resourceIndex[noTrailingSlashKey]
            ?: resourceIndex["$noTrailingSlashKey/"]
            ?: return null

        // Never intercept live main-frame navigation with offline-only / SPA / CSP-nonce HTML when online;
        // let Chromium handle live redirects, auth cookies, and fresh CSP nonces while cached static assets
        // load at 0ms latency.
        if (isMainFrame && hit.isMainHtml && hit.offlineOnlyHtml && online) {
            return null
        }
        if (!isMainFrame && hit.isMainHtml) {
            return null
        }

        val file = File(hit.filePath)
        if (!file.exists() || !file.isFile || file.length() <= 0L) {
            return null
        }

        if (isMainFrame && preferences.browserPreloadAutoSync.value) {
            val now = System.currentTimeMillis()
            val lastAttempt = lastRevalidateAttempt[hit.siteKey] ?: 0L
            if (now - hit.cachedAtMillis > REVALIDATE_COOLDOWN_MS &&
                now - lastAttempt > REVALIDATE_COOLDOWN_MS &&
                online
            ) {
                lastRevalidateAttempt[hit.siteKey] = now
                scope.launch {
                    val existing = deserializePreloadedSites(preferences.browserPreloadedSitesJson.value)
                        .firstOrNull { hashKey(canonicalSiteKey(it.url)) == hit.siteKey }
                    if (existing != null) {
                        downloadSitePackageBlocking(appCtx, preferences, existing.url, existing.isHomeSite)
                    }
                }
            }
        }

        val headers = buildMap {
            put("X-SakeAura-Cache", "HIT")
            put("Cache-Control", "public, max-age=3600")
            if (!hit.isMainHtml) {
                put("Access-Control-Allow-Origin", "*")
                put("Access-Control-Allow-Methods", "GET, HEAD, OPTIONS")
                put("Access-Control-Allow-Headers", "*")
            }
        }

        return runCatching {
            WebResourceResponse(
                hit.mimeType,
                hit.charset,
                200,
                "OK",
                headers,
                FileInputStream(file)
            )
        }.getOrNull()
    }

    internal fun shouldUseOfflineOnlyMainHtml(
        requestedUrl: String,
        finalUrl: String,
        cspHeader: String,
        htmlText: String
    ): Boolean {
        val reqHost = runCatching { URI(requestedUrl).host.orEmpty().lowercase(Locale.US) }.getOrDefault("")
        val finalHost = runCatching { URI(finalUrl).host.orEmpty().lowercase(Locale.US) }.getOrDefault("")
        if (reqHost.isNotBlank() && finalHost.isNotBlank() && reqHost != finalHost) {
            return true
        }
        if (isAuthOrSignInUrl(finalUrl) || isAuthOrSignInUrl(requestedUrl)) {
            return true
        }
        if (DYNAMIC_GOOGLE_SPA_HOSTS.any { finalHost.startsWith(it) || reqHost.startsWith(it) }) {
            return true
        }
        val lowerCsp = cspHeader.lowercase(Locale.US)
        if (lowerCsp.contains("nonce-")) {
            return true
        }
        val lowerHtml = htmlText.take(24_000).lowercase(Locale.US)
        if (lowerHtml.contains("nonce=\"") ||
            lowerHtml.contains("nonce='") ||
            lowerHtml.contains("http-equiv=\"refresh\"") ||
            lowerHtml.contains("http-equiv='refresh'")
        ) {
            return true
        }
        // Very small script-only SPA bootstrap shells should run live when online
        if (htmlText.length < 1_500 && lowerHtml.contains("<script")) {
            return true
        }
        return false
    }

    internal fun isAuthOrSignInUrl(rawUrl: String): Boolean {
        val lower = rawUrl.lowercase(Locale.US)
        return AUTH_HOST_MARKERS.any { lower.contains(it) } ||
            AUTH_PATH_MARKERS.any { lower.contains(it) }
    }

    internal fun downloadSitePackageBlocking(
        appCtx: Context,
        preferences: AegisPreferences,
        targetUrl: String,
        isHomeSite: Boolean,
        preferredTitle: String? = null
    ): PreloadedSiteEntry {
        ensureIndexLoaded(appCtx)
        val normalized = normalizeWebsiteUrl(targetUrl) ?: targetUrl.trim()
        val host = runCatching { Uri.parse(normalized).host.orEmpty() }.getOrDefault("")
        val canonicalKey = canonicalSiteKey(normalized)
        val siteHash = hashKey(canonicalKey)

        // Strict SakeAura Check before downloading anything
        val safetyViolation = SafeBrowserFilterHelper.evaluateSafeBrowserUrl(
            rawUrl = normalized,
            customDomains = preferences.customBlockedDomains.value,
            customKeywords = preferences.customBlockedKeywords.value,
            blockAdult = true,
            blockGambling = true,
            smartSafeActive = true,
            safeSearchPacks = preferences.safeSearchPacks.value
        )
        if (safetyViolation != null) {
            val blockedEntry = PreloadedSiteEntry(
                url = normalized,
                host = host,
                title = host.ifBlank { "Blocked" },
                status = PreloadedSiteEntry.STATUS_BLOCKED,
                isHomeSite = isHomeSite
            )
            upsertSiteEntry(preferences, blockedEntry)
            return blockedEntry
        }

        if (!activeDownloads.add(siteHash)) {
            return deserializePreloadedSites(preferences.browserPreloadedSitesJson.value)
                .firstOrNull { it.url == normalized }
                ?: PreloadedSiteEntry(normalized, host, host, PreloadedSiteEntry.STATUS_DOWNLOADING, isHomeSite = isHomeSite)
        }

        try {
            runCatching { CookieManager.getInstance().flush() }
            upsertSiteEntry(
                preferences,
                PreloadedSiteEntry(
                    url = normalized,
                    host = host,
                    title = preferredTitle?.trim()?.takeIf { it.isNotBlank() }?.take(42)
                        ?: host.removePrefix("www.").ifBlank { "Loading..." },
                    status = PreloadedSiteEntry.STATUS_DOWNLOADING,
                    isHomeSite = isHomeSite
                )
            )

            val mainReq = Request.Builder()
                .url(normalized)
                .header("User-Agent", CHROME_MOBILE_UA)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .build()

            val mainResponse = httpClient.newCall(mainReq).execute()
            if (!mainResponse.isSuccessful) {
                mainResponse.close()
                val errEntry = PreloadedSiteEntry(
                    url = normalized,
                    host = host,
                    title = preferredTitle?.trim()?.takeIf { it.isNotBlank() }?.take(42) ?: host.removePrefix("www."),
                    status = PreloadedSiteEntry.STATUS_ERROR,
                    isHomeSite = isHomeSite
                )
                upsertSiteEntry(preferences, errEntry)
                return errEntry
            }

            val finalUrl = mainResponse.request.url.toString()
            val htmlBytes = mainResponse.body?.bytes() ?: ByteArray(0)
            val contentType = mainResponse.header("Content-Type").orEmpty()
            val cspHeader = mainResponse.header("Content-Security-Policy").orEmpty()
            mainResponse.close()

            if (htmlBytes.isEmpty()) {
                val errEntry = PreloadedSiteEntry(
                    url = normalized,
                    host = host,
                    title = preferredTitle?.trim()?.takeIf { it.isNotBlank() }?.take(42) ?: host.removePrefix("www."),
                    status = PreloadedSiteEntry.STATUS_ERROR,
                    isHomeSite = isHomeSite
                )
                upsertSiteEntry(preferences, errEntry)
                return errEntry
            }

            val reqHost = runCatching { URI(normalized).host.orEmpty().lowercase(Locale.US) }.getOrDefault("")
            val finalHost = runCatching { URI(finalUrl).host.orEmpty().lowercase(Locale.US) }.getOrDefault("")
            val crossHostRedirect = reqHost.isNotBlank() && finalHost.isNotBlank() && reqHost != finalHost
            val authLanding = isAuthOrSignInUrl(finalUrl)

            val siteDir = File(cacheRootDir(appCtx), siteHash).apply { mkdirs() }
            val htmlText = String(htmlBytes, Charsets.UTF_8)
            val fallbackLabel = preferredTitle?.trim()?.takeIf { it.isNotBlank() }
                ?: host.removePrefix("www.").ifBlank { "Saved Website" }
            val pageTitle = if (authLanding) {
                fallbackLabel.take(42)
            } else {
                extractHtmlTitle(htmlText).ifBlank { fallbackLabel }.take(42)
            }

            val newEntries = mutableListOf<CachedResourceIndexEntry>()
            val now = System.currentTimeMillis()
            var totalBytes = 0L
            var cachedFilesCount = 0

            val offlineOnlyMainHtml = shouldUseOfflineOnlyMainHtml(
                requestedUrl = normalized,
                finalUrl = finalUrl,
                cspHeader = cspHeader,
                htmlText = htmlText
            )

            // Never store cross-host or auth-redirect HTML under normalized URL (prevents wrong-origin white screens).
            if (!authLanding) {
                val mainFile = File(siteDir, "main_page.html")
                mainFile.writeBytes(htmlBytes)
                totalBytes += htmlBytes.size.toLong()
                cachedFilesCount++

                val mime = contentType.substringBefore(';').trim().ifBlank { "text/html" }
                val charset = parseCharset(contentType)
                val mainUrlKeys = if (crossHostRedirect) {
                    listOf(canonicalUrlKey(finalUrl))
                } else {
                    listOf(canonicalUrlKey(normalized), canonicalUrlKey(finalUrl)).distinct()
                }
                mainUrlKeys.forEach { key ->
                    newEntries += CachedResourceIndexEntry(
                        urlKey = key,
                        filePath = mainFile.absolutePath,
                        mimeType = mime,
                        charset = charset,
                        cachedAtMillis = now,
                        siteKey = siteHash,
                        isMainHtml = true,
                        offlineOnlyHtml = offlineOnlyMainHtml
                    )
                }
            }

            val assetUrls = extractCriticalAssetUrls(finalUrl, htmlText)
                .filterNot { SafeBrowserFilterHelper.isTrackerOrAdDomain(it) }
                .take(MAX_ASSETS_PER_SITE)

            for (assetUrl in assetUrls) {
                if (totalBytes >= MAX_BYTES_PER_SITE) break
                val assetViolation = SafeBrowserFilterHelper.evaluateSafeBrowserUrl(
                    rawUrl = assetUrl,
                    customDomains = preferences.customBlockedDomains.value,
                    customKeywords = preferences.customBlockedKeywords.value
                )
                if (assetViolation != null) continue

                runCatching {
                    val req = Request.Builder()
                        .url(assetUrl)
                        .header("User-Agent", CHROME_MOBILE_UA)
                        .build()
                    httpClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) return@use
                        val ct = resp.header("Content-Type").orEmpty()
                        val ctLower = ct.lowercase(Locale.US)
                        // Skip preconnect HTML pages / JSON dynamic API responses
                        if (ctLower.contains("text/html") || ctLower.contains("application/json")) return@use

                        val bytes = resp.body?.bytes() ?: return@use
                        if (bytes.isEmpty() || bytes.size > MAX_ASSET_BYTES) return@use
                        if (totalBytes + bytes.size > MAX_BYTES_PER_SITE) return@use

                        val assetHash = hashKey(assetUrl)
                        val ext = guessExtension(assetUrl, ct)
                        val assetFile = File(siteDir, "$assetHash$ext")
                        assetFile.writeBytes(bytes)
                        totalBytes += bytes.size
                        cachedFilesCount++

                        val assetMime = ct.substringBefore(';').trim().ifBlank { guessMimeFromUrl(assetUrl) }
                        val assetCharset = if (isTextualMime(assetMime)) parseCharset(ct) else null
                        newEntries += CachedResourceIndexEntry(
                            urlKey = canonicalUrlKey(assetUrl),
                            filePath = assetFile.absolutePath,
                            mimeType = assetMime,
                            charset = assetCharset,
                            cachedAtMillis = now,
                            siteKey = siteHash,
                            isMainHtml = false,
                            offlineOnlyHtml = false
                        )
                    }
                }
            }

            synchronized(indexLock) {
                val staleKeys = resourceIndex.entries.filter { it.value.siteKey == siteHash }.map { it.key }
                staleKeys.forEach { resourceIndex.remove(it) }
                newEntries.forEach { entry ->
                    resourceIndex[entry.urlKey] = entry
                }
                saveIndexToDisk(appCtx)
            }

            val readyEntry = PreloadedSiteEntry(
                url = normalized,
                host = host,
                title = pageTitle,
                status = PreloadedSiteEntry.STATUS_READY,
                cachedFilesCount = cachedFilesCount,
                totalBytes = totalBytes,
                lastSyncedMillis = now,
                isHomeSite = isHomeSite || preferences.browserHomeUrl.value == normalized
            )
            upsertSiteEntry(preferences, readyEntry)
            return readyEntry
        } catch (_: Exception) {
            val errEntry = PreloadedSiteEntry(
                url = normalized,
                host = host,
                title = host.removePrefix("www.").ifBlank { "Picked Site" },
                status = PreloadedSiteEntry.STATUS_ERROR,
                isHomeSite = isHomeSite
            )
            upsertSiteEntry(preferences, errEntry)
            return errEntry
        } finally {
            activeDownloads.remove(siteHash)
        }
    }

    private fun syncStaleSitesIfNeeded(appCtx: Context, preferences: AegisPreferences) {
        if (!preferences.browserPreloadAutoSync.value || !isNetworkAvailable(appCtx)) return
        val now = System.currentTimeMillis()
        val sites = deserializePreloadedSites(preferences.browserPreloadedSitesJson.value)
        sites.filter { site ->
            val siteKey = hashKey(canonicalSiteKey(site.url))
            val missingFromV2Index = resourceIndex.values.none { it.siteKey == siteKey }
            missingFromV2Index ||
                (now - site.lastSyncedMillis > STALE_AFTER_MS) ||
                site.status == PreloadedSiteEntry.STATUS_QUEUED
        }.forEach { site ->
            downloadSitePackageBlocking(appCtx, preferences, site.url, site.isHomeSite)
        }
    }

    private fun upsertSiteEntry(preferences: AegisPreferences, entry: PreloadedSiteEntry) {
        val current = deserializePreloadedSites(preferences.browserPreloadedSitesJson.value).toMutableList()
        val targetKey = canonicalSiteKey(entry.url)
        val idx = current.indexOfFirst { canonicalSiteKey(it.url) == targetKey }
        if (idx >= 0) {
            current[idx] = entry
        } else {
            current.add(0, entry)
        }
        val finalList = if (entry.isHomeSite) {
            current.map { item ->
                if (canonicalSiteKey(item.url) == targetKey) item.copy(isHomeSite = true)
                else item.copy(isHomeSite = false)
            }
        } else {
            current
        }
        preferences.setBrowserPreloadedSitesJson(serializePreloadedSites(finalList.take(10)))
    }

    internal fun resetInMemoryIndexForTest() {
        synchronized(indexLock) {
            resourceIndex.clear()
            lastRevalidateAttempt.clear()
            indexLoaded.set(false)
        }
    }

    private fun ensureIndexLoaded(context: Context) {
        if (indexLoaded.get()) return
        synchronized(indexLock) {
            if (indexLoaded.get()) return
            val dir = cacheRootDir(context)
            // Purge poisoned legacy v1 index if present
            val legacyFile = File(dir, LEGACY_INDEX_FILE_NAME)
            if (legacyFile.exists()) {
                runCatching { legacyFile.delete() }
            }
            val indexFile = File(dir, INDEX_FILE_NAME)
            if (indexFile.exists() && indexFile.isFile) {
                runCatching {
                    val arr = JSONArray(indexFile.readText())
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val urlKey = obj.optString("urlKey", "")
                        val path = obj.optString("filePath", "")
                        if (urlKey.isNotBlank() && path.isNotBlank() && File(path).exists()) {
                            val rawCharset = obj.optString("charset", "")
                            resourceIndex[urlKey] = CachedResourceIndexEntry(
                                urlKey = urlKey,
                                filePath = path,
                                mimeType = obj.optString("mimeType", "text/html"),
                                charset = rawCharset.takeIf { it.isNotBlank() },
                                cachedAtMillis = obj.optLong("ts", 0L),
                                siteKey = obj.optString("siteKey", ""),
                                isMainHtml = obj.optBoolean("main", false),
                                offlineOnlyHtml = obj.optBoolean("offlineOnly", false)
                            )
                        }
                    }
                }
            }
            indexLoaded.set(true)
        }
    }

    private fun saveIndexToDisk(context: Context) {
        val dir = cacheRootDir(context).apply { mkdirs() }
        val indexFile = File(dir, INDEX_FILE_NAME)
        val arr = JSONArray()
        resourceIndex.values.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("urlKey", item.urlKey)
                    put("filePath", item.filePath)
                    put("mimeType", item.mimeType)
                    put("charset", item.charset ?: "")
                    put("ts", item.cachedAtMillis)
                    put("siteKey", item.siteKey)
                    put("main", item.isMainHtml)
                    put("offlineOnly", item.offlineOnlyHtml)
                }
            )
        }
        runCatching { indexFile.writeText(arr.toString()) }
    }

    private fun cacheRootDir(context: Context): File = File(context.filesDir, CACHE_DIR_NAME)

    internal fun extractHtmlTitle(html: String): String {
        val match = Regex("""<title[^>]*>(.*?)</title>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
            .find(html) ?: return ""
        return match.groupValues[1]
            .replace(Regex("""\s+"""), " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .trim()
    }

    internal fun extractCriticalAssetUrls(baseUrl: String, html: String): List<String> {
        val baseUri = runCatching { URI(baseUrl) }.getOrNull() ?: return emptyList()
        val collected = LinkedHashSet<String>()
        val attrRegex = Regex(
            """<(?:link|script|img)\b[^>]*(?:href|src)\s*=\s*["']([^"'#]+)["']""",
            setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
        )
        attrRegex.findAll(html).forEach { m ->
            val rawRef = m.groupValues[1].trim()
            if (rawRef.isBlank() ||
                rawRef.startsWith("data:", true) ||
                rawRef.startsWith("javascript:", true) ||
                rawRef.startsWith("mailto:", true)
            ) {
                return@forEach
            }
            val resolved = runCatching { baseUri.resolve(rawRef).toString() }.getOrNull() ?: return@forEach
            if (resolved.startsWith("http://", true) || resolved.startsWith("https://", true)) {
                collected.add(resolved)
            }
        }
        return collected.toList()
    }

    internal fun canonicalUrlKey(rawUrl: String): String {
        return rawUrl.trim().substringBefore('#')
    }

    private fun canonicalSiteKey(rawUrl: String): String {
        return canonicalUrlKey(rawUrl).lowercase(Locale.US).trimEnd('/')
    }

    private fun hashKey(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }

    private fun isTextualMime(mime: String): Boolean {
        val lower = mime.lowercase(Locale.US)
        return lower.startsWith("text/") ||
            lower.contains("javascript") ||
            lower.contains("xml") ||
            lower.contains("svg") ||
            lower.contains("json")
    }

    private fun parseCharset(contentType: String): String {
        val match = Regex("""charset=([A-Za-z0-9_-]+)""", RegexOption.IGNORE_CASE).find(contentType)
        return match?.groupValues?.getOrNull(1)?.uppercase(Locale.US) ?: "UTF-8"
    }

    private fun guessMimeFromUrl(url: String): String {
        val path = url.substringBefore('?').lowercase(Locale.US)
        return when {
            path.endsWith(".css") -> "text/css"
            path.endsWith(".js") || path.endsWith(".mjs") -> "application/javascript"
            path.endsWith(".json") -> "application/json"
            path.endsWith(".svg") -> "image/svg+xml"
            path.endsWith(".png") -> "image/png"
            path.endsWith(".jpg") || path.endsWith(".jpeg") -> "image/jpeg"
            path.endsWith(".webp") -> "image/webp"
            path.endsWith(".woff2") -> "font/woff2"
            path.endsWith(".woff") -> "font/woff"
            path.endsWith(".ttf") -> "font/ttf"
            path.endsWith(".ico") -> "image/x-icon"
            else -> "application/octet-stream"
        }
    }

    private fun guessExtension(url: String, contentType: String): String {
        val mime = contentType.substringBefore(';').trim().lowercase(Locale.US)
        val path = url.substringBefore('?')
        return when {
            mime.contains("css") || path.endsWith(".css", true) -> ".css"
            mime.contains("javascript") || path.endsWith(".js", true) || path.endsWith(".mjs", true) -> ".js"
            mime.contains("svg") || path.endsWith(".svg", true) -> ".svg"
            mime.contains("png") || path.endsWith(".png", true) -> ".png"
            mime.contains("jpeg") || mime.contains("jpg") || path.endsWith(".jpg", true) -> ".jpg"
            mime.contains("webp") || path.endsWith(".webp", true) -> ".webp"
            mime.contains("woff2") || path.endsWith(".woff2", true) -> ".woff2"
            mime.contains("woff") || path.endsWith(".woff", true) -> ".woff"
            mime.contains("html") -> ".html"
            else -> ".bin"
        }
    }

    private fun isNetworkAvailable(context: Context): Boolean {
        return runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager ?: return false
            val net = cm.activeNetwork ?: return false
            val caps = cm.getNetworkCapabilities(net) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }.getOrDefault(false)
    }

    fun formatBytes(bytes: Long): String {
        return when {
            bytes < 1024L -> "$bytes B"
            bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
            else -> String.format(Locale.US, "%.1f MB", bytes / (1024f * 1024f))
        }
    }

    fun serializePreloadedSites(sites: List<PreloadedSiteEntry>): String {
        val arr = JSONArray()
        sites.take(12).forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("url", s.url)
                    put("host", s.host)
                    put("title", s.title)
                    put("status", s.status)
                    put("files", s.cachedFilesCount)
                    put("bytes", s.totalBytes)
                    put("ts", s.lastSyncedMillis)
                    put("home", s.isHomeSite)
                }
            )
        }
        return arr.toString()
    }

    fun deserializePreloadedSites(rawJson: String): List<PreloadedSiteEntry> {
        if (rawJson.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(rawJson)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val u = o.optString("url", "")
                    if (u.isNotBlank()) {
                        add(
                            PreloadedSiteEntry(
                                url = u,
                                host = o.optString("host", ""),
                                title = o.optString("title", u),
                                status = o.optString("status", PreloadedSiteEntry.STATUS_READY),
                                cachedFilesCount = o.optInt("files", 0),
                                totalBytes = o.optLong("bytes", 0L),
                                lastSyncedMillis = o.optLong("ts", 0L),
                                isHomeSite = o.optBoolean("home", false)
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }
}
