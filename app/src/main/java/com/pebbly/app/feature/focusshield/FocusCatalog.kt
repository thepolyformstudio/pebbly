package com.pebbly.app.feature.focusshield

import android.content.Context
import android.content.pm.PackageManager

data class CuratedShieldApp(
    val packageName: String,
    val defaultLabel: String,
    val categoryLabel: String,
    val installed: Boolean = false
)

object FocusCatalog {

    val curatedApps: List<CuratedShieldApp> = listOf(
        CuratedShieldApp("com.instagram.android", "Instagram", "Social"),
        CuratedShieldApp("com.google.android.youtube", "YouTube", "Entertainment"),
        CuratedShieldApp("com.zhiliaoapp.musically", "TikTok", "Social"),
        CuratedShieldApp("com.ss.android.ugc.trill", "TikTok", "Social"),
        CuratedShieldApp("com.twitter.android", "X / Twitter", "Social"),
        CuratedShieldApp("com.facebook.katana", "Facebook", "Social"),
        CuratedShieldApp("com.snapchat.android", "Snapchat", "Social"),
        CuratedShieldApp("com.reddit.frontpage", "Reddit", "Social"),
        CuratedShieldApp("com.instagram.barcelona", "Threads", "Social"),
        CuratedShieldApp("com.pinterest", "Pinterest", "Social"),
        CuratedShieldApp("com.netflix.mediaclient", "Netflix", "Entertainment"),
        CuratedShieldApp("com.amazon.avod.thirdpartyclient", "Prime Video", "Entertainment"),
        CuratedShieldApp("in.startv.hotstar", "JioHotstar", "Entertainment"),
        CuratedShieldApp("com.disney.disneyplus", "Disney+", "Entertainment"),
        CuratedShieldApp("tv.twitch.android.app", "Twitch", "Entertainment"),
        CuratedShieldApp("com.roblox.client", "Roblox", "Entertainment")
    )

    // Essential communication / utility apps that are never shielded
    val protectedEssentialPackages: Set<String> = setOf(
        "com.whatsapp",
        "com.google.android.dialer",
        "com.android.dialer",
        "com.google.android.apps.messaging",
        "com.android.messaging",
        "com.google.android.apps.maps",
        "com.android.camera",
        "com.android.settings"
    )

    fun getInstalledCuratedApps(context: Context): List<CuratedShieldApp> {
        val pm = context.packageManager
        return curatedApps.mapNotNull { app ->
            runCatching {
                val info = pm.getApplicationInfo(app.packageName, 0)
                val label = pm.getApplicationLabel(info).toString().ifBlank { app.defaultLabel }
                app.copy(defaultLabel = label, installed = true)
            }.getOrNull()
        }.distinctBy { it.packageName }
    }

    fun activeBlockedSet(disabledCsv: String): Set<String> {
        val disabled = disabledCsv.split(",")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()
        return curatedApps.map { it.packageName }
            .filterNot { it in disabled || it in protectedEssentialPackages }
            .toSet()
    }
}

class FocusShieldEvaluator {
    fun shouldShieldPackage(
        foregroundPackage: String?,
        ownPackageName: String,
        shieldEnabled: Boolean,
        sessionEndsAtMillis: Long?,
        breakUntilMillis: Long?,
        nowMillis: Long,
        blockedPackages: Set<String>
    ): Boolean {
        if (!shieldEnabled) return false
        if (sessionEndsAtMillis == null || nowMillis >= sessionEndsAtMillis) return false
        if (breakUntilMillis != null && nowMillis < breakUntilMillis) return false
        val pkg = foregroundPackage ?: return false
        if (pkg == ownPackageName || pkg in FocusCatalog.protectedEssentialPackages) return false
        return pkg in blockedPackages
    }
}
