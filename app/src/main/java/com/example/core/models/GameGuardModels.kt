package com.example.core.models

import android.content.pm.ApplicationInfo
import android.os.Build
import java.util.Locale

enum class GameLockReason {
    NONE,
    SESSION_COOLDOWN,
    DAILY_CAP,
    CURFEW
}

data class GameGuardDecision(
    val isTrackedGame: Boolean = false,
    val shouldBlock: Boolean = false,
    val lockReason: GameLockReason = GameLockReason.NONE,
    val shouldShowSoftWarning: Boolean = false,
    val remainingUnlockMs: Long = 0L,
    val remainingSessionSeconds: Int = 0,
    val dailyGameSecondsUsed: Int = 0,
    val dailyCapSeconds: Int = 0
)

object GameAppDetector {
    private val KNOWN_GAME_PREFIXES = listOf(
        "com.supercell.",
        "com.dts.freefire",
        "com.tencent.ig",
        "com.pubg.",
        "com.activision.",
        "com.ea.",
        "com.gameloft.",
        "com.king.",
        "com.mojang.",
        "com.roblox.",
        "com.riotgames.",
        "com.mihoyo.",
        "com.hoyoverse.",
        "com.epicgames.",
        "com.nianticlabs.",
        "com.innersloth.",
        "com.outfit7.",
        "com.kiloo.",
        "com.sybo.",
        "com.miniclip.",
        "com.zynga.",
        "com.playrix.",
        "com.rovio.",
        "com.kabam.",
        "com.netease.",
        "com.garena.",
        "com.mobile.legends"
    )

    private val KNOWN_GAME_PACKAGES = setOf(
        "com.dts.freefireth",
        "com.dts.freefiremax",
        "com.supercell.brawlstars",
        "com.supercell.clashroyale",
        "com.supercell.clashofclans",
        "com.roblox.client",
        "com.mojang.minecraftpe",
        "com.innersloth.spacemafia",
        "com.kiloo.subwaysurf",
        "com.imangi.templerun2",
        "com.ludo.king"
    )

    fun isKnownGamePackageHeuristic(packageName: String?): Boolean {
        val clean = packageName?.trim()?.lowercase(Locale.ROOT).orEmpty()
        if (clean.isBlank()) return false
        if (clean in KNOWN_GAME_PACKAGES) return true
        return KNOWN_GAME_PREFIXES.any { clean.startsWith(it) }
    }

    @Suppress("DEPRECATION")
    fun isApplicationInfoGame(info: ApplicationInfo?): Boolean {
        if (info == null) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && info.category == ApplicationInfo.CATEGORY_GAME) {
            return true
        }
        if ((info.flags and ApplicationInfo.FLAG_IS_GAME) != 0) {
            return true
        }
        return isKnownGamePackageHeuristic(info.packageName)
    }
}
