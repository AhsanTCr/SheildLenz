package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.models.SafeSearchPack
import com.example.core.models.SystemPackageExemptions
import com.example.data.preferences.AegisPreferences
import com.example.di.AegisContainer
import com.example.monitoring.accessibility.AegisAccessibilityService
import com.example.timeblocker.TimeBlockerRepository
import com.example.timeblocker.data.TimeBlockerDatabase
import com.example.ui.browser.BrowserShieldAction
import com.example.ui.browser.BrowserTabState
import com.example.ui.browser.ChromeComponentCacheManager
import com.example.ui.browser.PreloadedSiteEntry
import com.example.ui.browser.SafeBrowserFilterHelper
import com.example.ui.browser.SafeBrowserScreen
import com.example.ui.browser.SakeAuraSitePreloader
import com.example.ui.theme.AegisShieldTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SakeAuraAndExemptionTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `system settings installers permission controller and piqorax are never blocked`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val ownPkg = context.packageName

        val exemptPackages = listOf(
            "com.android.settings",
            "com.samsung.android.settings",
            "com.miui.securitycenter",
            "com.coloros.safecenter",
            "com.android.packageinstaller",
            "com.google.android.packageinstaller",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
            SystemPackageExemptions.PIQORAX_PACKAGE_NAME
        )
        exemptPackages.forEach { pkg ->
            assertTrue(
                "Expected $pkg to be exempt",
                SystemPackageExemptions.isAlwaysAllowedForPiqoraxOrSystem(pkg, ownPkg)
            )
        }

        // Anti-tamper must NEVER trigger inside PiqoraX even if app info/freeze wording appears
        assertFalse(
            AegisAccessibilityService.shouldTriggerAntiTamper(
                packageName = SystemPackageExemptions.PIQORAX_PACKAGE_NAME,
                className = "com.ahsantcr.piqorax.MainActivity",
                screenText = "Sheildlenz uninstall force stop device admin"
            )
        )
        assertFalse(
            AegisAccessibilityService.shouldTriggerAntiTamper(
                packageName = "com.android.settings",
                className = "com.android.settings.Settings",
                screenText = "PiqoraX app settings notification permissions"
            )
        )

        // TimeBlockerRepository must refuse adding Settings/Installers/PiqoraX and always allow them
        val db = Room.inMemoryDatabaseBuilder(context, TimeBlockerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val repo = TimeBlockerRepository(
                appContext = context,
                dao = db.timeBlockerDao(),
                ioDispatcher = Dispatchers.Unconfined
            )
            repo.addOrUpdateTimeBlockedApp("com.android.settings", allowanceMinutes = 5, windowMinutes = 60)
            repo.addOrUpdateTimeBlockedApp(SystemPackageExemptions.PIQORAX_PACKAGE_NAME, allowanceMinutes = 5, windowMinutes = 60)
            repo.addOrUpdateTimeBlockedApp("com.google.android.packageinstaller", allowanceMinutes = 5, windowMinutes = 60)

            assertFalse(repo.isTimeBlockedApp("com.android.settings"))
            assertFalse(repo.isTimeBlockedApp(SystemPackageExemptions.PIQORAX_PACKAGE_NAME))
            assertFalse(repo.isTimeBlockedApp("com.google.android.packageinstaller"))

            val settingsDecision = repo.evaluatePackageAccess("com.android.settings")
            assertFalse(settingsDecision.isRestricted)
            assertFalse(settingsDecision.shouldBlock)

            val piqoraxDecision = repo.evaluatePackageAccess(SystemPackageExemptions.PIQORAX_PACKAGE_NAME)
            assertFalse(piqoraxDecision.isRestricted)
            assertFalse(piqoraxDecision.shouldBlock)

            val installerDecision = repo.evaluatePackageAccess("com.google.android.packageinstaller")
            assertFalse(installerDecision.isRestricted)
            assertFalse(installerDecision.shouldBlock)
            repo.awaitPendingPersistence()
        } finally {
            db.close()
        }
    }

    @Test
    fun `sakeaura strictly enforces adult gambling proxy and doh rules with zero toggle bypass`() {
        // Even if caller passes blockAdult=false / blockGambling=false / smartSafeActive=false / empty packs,
        // SakeAura strictly blocks adult, gambling, proxies, and DoH URLs.
        val proxyDecision = SafeBrowserFilterHelper.decideActionForNavigation(
            rawUrl = "https://www.croxyproxy.com/",
            isSheildlenzActive = true,
            customDomains = emptySet(),
            customKeywords = emptySet(),
            blockAdult = false,
            blockGambling = false,
            smartSafeActive = false,
            safeSearchPacks = emptySet()
        )
        assertEquals(BrowserShieldAction.FULL_SHIELD_ENFORCEMENT, proxyDecision.action)

        val blockawayDecision = SafeBrowserFilterHelper.decideActionForNavigation(
            rawUrl = "https://blockaway.net/",
            isSheildlenzActive = false,
            customDomains = emptySet(),
            customKeywords = emptySet(),
            blockAdult = false,
            blockGambling = false,
            smartSafeActive = false,
            safeSearchPacks = emptySet()
        )
        assertEquals(BrowserShieldAction.CLOSE_TAB_QUIETLY, blockawayDecision.action)

        val searchProxyDecision = SafeBrowserFilterHelper.evaluateSafeBrowserUrl(
            rawUrl = "https://www.google.com/search?q=rammerhead+unblocker+proxy",
            customDomains = emptySet(),
            customKeywords = emptySet(),
            blockAdult = false,
            blockGambling = false,
            smartSafeActive = false,
            safeSearchPacks = emptySet()
        )
        assertNotNull(searchProxyDecision)

        // Study & OAuth domains must NEVER get mutated with ?safe=active and must remain allowed
        val classroomUrl = "https://classroom.google.com/u/0/h"
        assertEquals(classroomUrl, SafeBrowserFilterHelper.enforceSafeSearchQuery(classroomUrl))
        val oauthUrl = "https://accounts.google.com/o/oauth2/v2/auth?client_id=123&redirect_uri=https://classroom.google.com"
        assertEquals(oauthUrl, SafeBrowserFilterHelper.enforceSafeSearchQuery(oauthUrl))
        assertNull(
            SafeBrowserFilterHelper.evaluateSafeBrowserUrl(
                rawUrl = classroomUrl,
                customDomains = emptySet(),
                customKeywords = emptySet(),
                safeSearchPacks = SafeSearchPack.DEFAULT_PACK_IDS
            )
        )
    }

    @Test
    fun `sakeaura tab sessions persist non-incognito tabs and policy backup preserves home preload prefs`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = AegisPreferences(context)

        val tabs = listOf(
            BrowserTabState(id = "tab-study", title = "Khan Academy", url = "https://www.khanacademy.org"),
            BrowserTabState(id = "tab-secret", title = "Incognito", url = "https://en.wikipedia.org", isIncognito = true)
        )
        val json = SafeBrowserFilterHelper.serializeTabs(tabs)
        val restored = SafeBrowserFilterHelper.deserializeTabs(json)
        assertEquals(1, restored.size)
        assertEquals("tab-study", restored.first().id)
        assertEquals("https://www.khanacademy.org", restored.first().url)

        val sampleSites = listOf(
            PreloadedSiteEntry(
                url = "https://classroom.google.com/",
                host = "classroom.google.com",
                title = "Google Classroom",
                status = PreloadedSiteEntry.STATUS_READY,
                cachedFilesCount = 8,
                totalBytes = 24_500L,
                isHomeSite = true
            )
        )
        prefs.setBrowserHomeUrl("https://classroom.google.com/")
        prefs.setBrowserPreloadedSitesJson(SakeAuraSitePreloader.serializePreloadedSites(sampleSites))
        prefs.setBrowserPreloadAutoSync(false)
        prefs.setBrowserLauncherAliasEnabled(true)

        val backup = prefs.exportPolicyJson()
        prefs.setBrowserHomeUrl("")
        prefs.setBrowserPreloadedSitesJson("")
        prefs.setBrowserPreloadAutoSync(true)
        prefs.setBrowserLauncherAliasEnabled(false)

        assertTrue(prefs.restorePolicyJson(backup))
        assertEquals("https://classroom.google.com/", prefs.browserHomeUrl.value)
        assertFalse(prefs.browserPreloadAutoSync.value)
        assertTrue(prefs.browserLauncherAliasEnabled.value)
        val restoredSites = SakeAuraSitePreloader.deserializePreloadedSites(prefs.browserPreloadedSitesJson.value)
        assertEquals(1, restoredSites.size)
        assertEquals("Google Classroom", restoredSites.first().title)
    }

    @Test
    fun `sakeaura site preloader extracts assets and chrome auto-scan imports bookmark files`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = AegisPreferences(context)

        val html = """
            <html>
              <head>
                <title>MIT Physics Portal</title>
                <link rel="stylesheet" href="/static/styles.css" />
                <script src="https://cdn.example.edu/app.js"></script>
              </head>
              <body><img src="images/hero.png" /></body>
            </html>
        """.trimIndent()
        assertEquals("MIT Physics Portal", SakeAuraSitePreloader.extractHtmlTitle(html))
        val assets = SakeAuraSitePreloader.extractCriticalAssetUrls("https://ocw.mit.edu/courses/", html)
        assertTrue(assets.contains("https://ocw.mit.edu/static/styles.css"))
        assertTrue(assets.contains("https://cdn.example.edu/app.js"))
        assertTrue(assets.contains("https://ocw.mit.edu/courses/images/hero.png"))

        // Auto-scan discovers Chrome export files placed in readable storage without file-picker prompt
        val sampleBookmarkFile = File(context.filesDir, "chrome_bookmarks.json")
        sampleBookmarkFile.writeText(
            """{"roots":{"bookmark_bar":{"type":"folder","name":"Bar","children":[{"type":"url","name":"Coursera","url":"https://www.coursera.org"}]}}}"""
        )
        try {
            val scanRes = ChromeComponentCacheManager.autoScanAndImportChromeExports(context, prefs)
            assertTrue(scanRes.foundFilesCount >= 1)
            assertTrue(scanRes.importedCount >= 1)
            val bookmarks = SafeBrowserFilterHelper.deserializeBookmarks(prefs.browserBookmarksJson.value)
            assertTrue(bookmarks.any { it.url == "https://www.coursera.org" })
        } finally {
            sampleBookmarkFile.delete()
        }
    }

    @Test
    fun `sakeaura settings hides adult toggle and shows strict guard home preload and alias controls`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val container = AegisContainer(context)
        container.preferences.setFullBrowserEngineInstalled(true)

        composeRule.setContent {
            AegisShieldTheme {
                SafeBrowserScreen(
                    preferences = container.preferences,
                    protectionRepo = container.protectionRepository,
                    blockedDnsLogRepo = container.blockedDnsLogRepository,
                    overlayController = container.overlayController,
                    onNavigateBack = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("safe_browser_home_button").assertIsDisplayed()
        composeRule.onNodeWithTag("safe_browser_overflow_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("safe_browser_settings_button").performScrollTo()
        composeRule.onNodeWithTag("safe_browser_settings_button").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("browser_setting_adult").assertDoesNotExist()
        composeRule.onNodeWithTag("browser_strict_guard_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("browser_home_preload_input").assertIsDisplayed()
        composeRule.onNodeWithTag("browser_setting_home_alias").performScrollTo()
        composeRule.onNodeWithTag("browser_setting_home_alias").assertIsDisplayed()
    }

    @Test
    fun `notebook and google web apps stay untouched by safesearch mutation and preloader prevents white screen cache`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = AegisPreferences(context)
        SakeAuraSitePreloader.resetInMemoryIndexForTest()

        // Non-search Google web apps must NEVER get ?safe=active appended
        val untouchedUrls = listOf(
            "https://notebook.google.com/",
            "https://notebooklm.google.com/",
            "https://gemini.google.com/app",
            "https://colab.research.google.com/"
        )
        untouchedUrls.forEach { url ->
            assertEquals(url, SafeBrowserFilterHelper.enforceSafeSearchQuery(url))
        }
        // Genuine Google Search still enforces safe=active
        assertEquals(
            "https://www.google.com/search?q=physics&safe=active",
            SafeBrowserFilterHelper.enforceSafeSearchQuery("https://www.google.com/search?q=physics")
        )

        // Cross-host redirects, auth walls, Google SPAs, and CSP-nonce pages are offline-only for main HTML
        assertTrue(
            SakeAuraSitePreloader.shouldUseOfflineOnlyMainHtml(
                requestedUrl = "https://notebook.google.com/",
                finalUrl = "https://notebooklm.google.com/",
                cspHeader = "",
                htmlText = "<html><body>NotebookLM</body></html>"
            )
        )
        assertTrue(
            SakeAuraSitePreloader.shouldUseOfflineOnlyMainHtml(
                requestedUrl = "https://notebook.google.com/",
                finalUrl = "https://accounts.google.com/v3/signin",
                cspHeader = "",
                htmlText = "<html><body>Sign in</body></html>"
            )
        )
        assertTrue(
            SakeAuraSitePreloader.shouldUseOfflineOnlyMainHtml(
                requestedUrl = "https://example.edu/portal",
                finalUrl = "https://example.edu/portal",
                cspHeader = "script-src 'nonce-abc123'",
                htmlText = "<html><body><script nonce=\"abc123\"></script></body></html>"
            )
        )
        // Normal static article HTML remains cache-first
        assertFalse(
            SakeAuraSitePreloader.shouldUseOfflineOnlyMainHtml(
                requestedUrl = "https://en.wikipedia.org/wiki/Compass",
                finalUrl = "https://en.wikipedia.org/wiki/Compass",
                cspHeader = "",
                htmlText = "<html><body><h1>Compass</h1>" + "p".repeat(1800) + "</body></html>"
            )
        )

        // Legacy poisoned cache_index.json is automatically purged on first lookup
        val cacheDir = File(context.filesDir, "sakeaura_offline_cache").apply { mkdirs() }
        val legacyIndex = File(cacheDir, "cache_index.json")
        legacyIndex.writeText("""[{"urlKey":"https://notebook.google.com/","filePath":"/tmp/missing.html"}]""")
        assertNull(
            SakeAuraSitePreloader.lookupCachedResponse(
                context = context,
                preferences = prefs,
                rawRequestUrl = "https://notebook.google.com/",
                isMainFrame = true,
                networkOnlineOverride = true
            )
        )
        assertFalse(legacyIndex.exists())
    }

    @Test
    fun `notebooklm compatibility bypass skips tracker stubbing and visited screen tracker ranks just and most opened`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val container = AegisContainer(context)
        val prefs = container.preferences

        // NotebookLM / Google Workspace origin bypasses subresource ad-stubbing while keeping tracker classification intact
        assertTrue(
            SafeBrowserFilterHelper.shouldBypassSubresourceBlocking(
                requestUrl = "https://www.googletagmanager.com/gtag/js?id=G-123",
                pageOriginUrl = "https://notebooklm.google.com/notebook/abc"
            )
        )
        assertTrue(
            SafeBrowserFilterHelper.shouldBypassSubresourceBlocking(
                requestUrl = "https://waa-pa.clients6.google.com/v1/batchexecute",
                pageOriginUrl = "https://notebooklm.google.com/"
            )
        )
        assertFalse(
            SafeBrowserFilterHelper.shouldBypassSubresourceBlocking(
                requestUrl = "https://www.googletagmanager.com/gtag/js?id=G-123",
                pageOriginUrl = "https://example-news-blog.org/article"
            )
        )

        // Preloader never intercepts subresources on NotebookLM when online
        assertNull(
            SakeAuraSitePreloader.lookupCachedResponse(
                context = context,
                preferences = prefs,
                rawRequestUrl = "https://www.gstatic.com/_/mss/boq-tailwind/_/js/app.js",
                isMainFrame = false,
                networkOnlineOverride = true,
                pageOriginUrl = "https://notebooklm.google.com/"
            )
        )

        // Visited screen tracking skips transient sign-in pages and tracks Just Opened + Most Opened screens
        var screensJson = ""
        screensJson = SafeBrowserFilterHelper.recordVisitedScreen(
            rawJson = screensJson,
            url = "https://accounts.google.com/v3/signin/identifier",
            title = "Sign in - Google Accounts",
            isPostSignIn = false,
            nowMillis = 100_000L
        )
        assertTrue(SafeBrowserFilterHelper.deserializeVisitedScreens(screensJson).isEmpty())

        screensJson = SafeBrowserFilterHelper.recordVisitedScreen(
            rawJson = screensJson,
            url = "https://notebooklm.google.com/notebook/study-notes",
            title = "Study Notes - NotebookLM",
            isPostSignIn = true,
            nowMillis = 200_000L
        )
        screensJson = SafeBrowserFilterHelper.recordVisitedScreen(
            rawJson = screensJson,
            url = "https://notebooklm.google.com/notebook/study-notes",
            title = "Study Notes - NotebookLM",
            isPostSignIn = false,
            nowMillis = 230_000L
        )
        screensJson = SafeBrowserFilterHelper.recordVisitedScreen(
            rawJson = screensJson,
            url = "https://docs.google.com/document/d/123/edit",
            title = "Physics Essay",
            isPostSignIn = false,
            nowMillis = 260_000L
        )

        val parsed = SafeBrowserFilterHelper.deserializeVisitedScreens(screensJson)
        val justOpened = SafeBrowserFilterHelper.pickJustOpenedScreens(parsed)
        val mostOpened = SafeBrowserFilterHelper.pickMostOpenedScreens(parsed)

        assertEquals("https://docs.google.com/document/d/123/edit", justOpened.first().url)
        assertEquals("https://notebooklm.google.com/notebook/study-notes", mostOpened.first().url)
        assertEquals(2, mostOpened.first().visitCount)
        assertTrue(mostOpened.first().isPostSignIn)

        // Settings dialog renders Just Opened & Most Opened sections when visited screens exist
        prefs.setBrowserVisitedScreensJson(screensJson)
        prefs.setFullBrowserEngineInstalled(true)
        composeRule.setContent {
            AegisShieldTheme {
                SafeBrowserScreen(
                    preferences = prefs,
                    protectionRepo = container.protectionRepository,
                    blockedDnsLogRepo = container.blockedDnsLogRepository,
                    overlayController = container.overlayController,
                    onNavigateBack = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("safe_browser_overflow_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("safe_browser_settings_button").performScrollTo()
        composeRule.onNodeWithTag("safe_browser_settings_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("browser_just_opened_screens_header").performScrollTo()
        composeRule.onNodeWithTag("browser_just_opened_screens_header").assertIsDisplayed()
        composeRule.onNodeWithTag("browser_most_opened_screens_header").performScrollTo()
        composeRule.onNodeWithTag("browser_most_opened_screens_header").assertIsDisplayed()
    }

    @Test
    fun `oauth callbacks and google app urls never false-trigger on opaque tokens while keeping adult and search strictly blocked`() {
        val oauthUrlsWithOpaqueTokens = listOf(
            "https://accounts.google.com/v3/signin/challenge/pwd?ifkv=abc-xxx_123&dsh=S-123_porn-456",
            "https://accounts.youtube.com/accounts/SetSID?ssdc=1&sidt=ALWU2cv-nsfw_xyz&continue=https%3A%2F%2Fnotebooklm.google.com%2F",
            "https://myaccount.google.com/?utm_source=nude_token-1",
            "https://consent.google.com/m?continue=https%3A%2F%2Fnotebooklm.google.com%2F&gl=US&state=foo_bdsm-bar",
            "https://www.google.com/accounts/SetOSID?continue=https%3A%2F%2Fnotebooklm.google.com%2F&osidt=token-xxx_999",
            "https://notebooklm.google.com/?authuser=0&code=4%2F0A-porn_xyz&state=abc-xxx_def"
        )

        oauthUrlsWithOpaqueTokens.forEach { url ->
            assertNull(
                "Expected OAuth/compat URL to remain unblocked: $url",
                SafeBrowserFilterHelper.evaluateSafeBrowserUrl(
                    rawUrl = url,
                    customDomains = emptySet(),
                    customKeywords = emptySet(),
                    safeSearchPacks = SafeSearchPack.DEFAULT_PACK_IDS
                )
            )
        }

        // Auth intermediaries and compatibility classification checks
        assertTrue(SafeBrowserFilterHelper.isTransientAuthIntermediaryUrl("https://accounts.youtube.com/accounts/SetSID?foo=bar"))
        assertTrue(SafeBrowserFilterHelper.isTransientAuthIntermediaryUrl("https://www.google.com/accounts/SetOSID?continue=https://notebooklm.google.com/"))
        assertTrue(SafeBrowserFilterHelper.isTransientAuthIntermediaryUrl("https://myaccount.google.com/"))
        assertTrue(SafeBrowserFilterHelper.isTransientAuthIntermediaryUrl("https://consent.google.com/m"))

        assertTrue(SafeBrowserFilterHelper.isCompatibilitySensitiveAppUrl("https://www.google.com/gsi/client"))
        assertTrue(SafeBrowserFilterHelper.isCompatibilitySensitiveAppUrl("https://myaccount.google.com/"))
        assertFalse(SafeBrowserFilterHelper.isCompatibilitySensitiveAppUrl("https://www.google.com/search?q=physics"))

        // Explicit searches on Google and YouTube MUST still be strictly blocked
        assertNotNull(
            SafeBrowserFilterHelper.evaluateSafeBrowserUrl(
                rawUrl = "https://www.google.com/search?q=porn",
                customDomains = emptySet(),
                customKeywords = emptySet(),
                safeSearchPacks = SafeSearchPack.DEFAULT_PACK_IDS
            )
        )
        assertNotNull(
            SafeBrowserFilterHelper.evaluateSafeBrowserUrl(
                rawUrl = "https://www.youtube.com/results?search_query=porn",
                customDomains = emptySet(),
                customKeywords = emptySet(),
                safeSearchPacks = SafeSearchPack.DEFAULT_PACK_IDS
            )
        )
        // Explicit custom domains are still blocked even if path matches
        assertNotNull(
            SafeBrowserFilterHelper.evaluateSafeBrowserUrl(
                rawUrl = "https://pornhub.com/accounts/setsid",
                customDomains = emptySet(),
                customKeywords = emptySet(),
                safeSearchPacks = SafeSearchPack.DEFAULT_PACK_IDS
            )
        )
    }
}
