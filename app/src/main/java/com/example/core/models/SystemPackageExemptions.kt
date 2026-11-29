package com.example.core.models

import java.util.Locale

/**
 * Authoritative package exemptions so PiqoraX, System/OEM Settings, package installers,
 * permission controllers, dialers, keyboards, Play Services, and home launchers are never
 * blocked by PiqoraX Coin Lock, Time Blocker, Study Lock, App Locker, or Vision Guard.
 */
object SystemPackageExemptions {

    const val PIQORAX_PACKAGE_NAME = "com.ahsantcr.piqorax"

    val CORE_SETTINGS_AND_INSTALLER_PACKAGES: Set<String> = setOf(
        "com.android.settings",
        "com.android.settings.intelligence",
        "com.samsung.android.settings",
        "com.miui.securitycenter",
        "com.miui.settings",
        "com.coloros.safecenter",
        "com.oplus.safecenter",
        "com.oppo.settings",
        "com.vivo.permissionmanager",
        "com.iqoo.secure",
        "com.oneplus.security",
        "com.huawei.systemmanager",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.miui.packageinstaller",
        "com.samsung.android.packageinstaller",
        "com.oplus.appdetail",
        "com.coloros.appdetail",
        "com.android.permissioncontroller",
        "com.google.android.permissioncontroller",
        "com.google.android.gms",
        "com.google.android.gsf"
    )

    val ESSENTIAL_TELEPHONY_AND_SYSTEM_PACKAGES: Set<String> = setOf(
        "android",
        "com.android.systemui",
        "com.android.dialer",
        "com.google.android.dialer",
        "com.samsung.android.dialer",
        "com.android.phone",
        "com.android.incallui",
        "com.samsung.android.incallui",
        "com.android.emergency",
        "com.android.launcher",
        "com.android.launcher3",
        "com.google.android.apps.nexuslauncher",
        "com.sec.android.app.launcher",
        "com.miui.home",
        "com.mi.android.globallauncher",
        "com.oppo.launcher",
        "com.oneplus.launcher"
    )

    fun isSettingsOrInstallerPackage(pkgName: String?): Boolean {
        if (pkgName.isNullOrBlank()) return false
        val lower = pkgName.trim().lowercase(Locale.US)
        if (lower in CORE_SETTINGS_AND_INSTALLER_PACKAGES) return true
        if (lower.contains("packageinstaller") || lower.contains("permissioncontroller")) return true
        return lower == "com.android.settings" ||
            lower.endsWith(".settings") ||
            lower.contains(".android.settings")
    }

    fun isAlwaysAllowedForPiqoraxOrSystem(
        pkgName: String?,
        ownPackageName: String? = null
    ): Boolean {
        if (pkgName.isNullOrBlank()) return false
        val lower = pkgName.trim().lowercase(Locale.US)
        val ownLower = ownPackageName?.trim()?.lowercase(Locale.US)
        if (!ownLower.isNullOrBlank() && lower == ownLower) return true
        if (lower == PIQORAX_PACKAGE_NAME || lower.startsWith("$PIQORAX_PACKAGE_NAME.")) return true
        if (lower in ESSENTIAL_TELEPHONY_AND_SYSTEM_PACKAGES) return true
        if (isSettingsOrInstallerPackage(lower)) return true
        return lower.contains("launcher") ||
            lower.contains("inputmethod") ||
            lower.endsWith(".ime") ||
            lower.contains("keyboard")
    }
}
