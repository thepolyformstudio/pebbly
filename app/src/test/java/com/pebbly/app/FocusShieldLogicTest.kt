package com.pebbly.app

import com.pebbly.app.feature.focusshield.FocusCatalog
import com.pebbly.app.feature.focusshield.FocusShieldEvaluator
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusShieldLogicTest {

    private val evaluator = FocusShieldEvaluator()

    @Test
    fun shieldsCuratedSocialAppsDuringActiveSessionAndProtectsMessaging() {
        val blocked = FocusCatalog.activeBlockedSet(disabledCsv = "")
        val now = 100_000L
        val endsAt = 200_000L

        assertTrue(
            evaluator.shouldShieldPackage(
                foregroundPackage = "com.instagram.android",
                ownPackageName = "com.pebbly.app",
                shieldEnabled = true,
                sessionEndsAtMillis = endsAt,
                breakUntilMillis = null,
                nowMillis = now,
                blockedPackages = blocked
            )
        )

        // Essential communication apps are never blocked
        assertFalse(
            evaluator.shouldShieldPackage(
                foregroundPackage = "com.whatsapp",
                ownPackageName = "com.pebbly.app",
                shieldEnabled = true,
                sessionEndsAtMillis = endsAt,
                breakUntilMillis = null,
                nowMillis = now,
                blockedPackages = blocked
            )
        )
    }

    @Test
    fun respectsFiveMinuteBreakAndSessionExpiry() {
        val blocked = FocusCatalog.activeBlockedSet(disabledCsv = "")
        val endsAt = 500_000L

        // During break -> not shielded
        assertFalse(
            evaluator.shouldShieldPackage(
                foregroundPackage = "com.google.android.youtube",
                ownPackageName = "com.pebbly.app",
                shieldEnabled = true,
                sessionEndsAtMillis = endsAt,
                breakUntilMillis = 200_000L,
                nowMillis = 150_000L,
                blockedPackages = blocked
            )
        )

        // After break -> shielded again
        assertTrue(
            evaluator.shouldShieldPackage(
                foregroundPackage = "com.google.android.youtube",
                ownPackageName = "com.pebbly.app",
                shieldEnabled = true,
                sessionEndsAtMillis = endsAt,
                breakUntilMillis = 200_000L,
                nowMillis = 250_000L,
                blockedPackages = blocked
            )
        )

        // After session expiry -> not shielded
        assertFalse(
            evaluator.shouldShieldPackage(
                foregroundPackage = "com.google.android.youtube",
                ownPackageName = "com.pebbly.app",
                shieldEnabled = true,
                sessionEndsAtMillis = endsAt,
                breakUntilMillis = null,
                nowMillis = 500_000L,
                blockedPackages = blocked
            )
        )
    }
}
