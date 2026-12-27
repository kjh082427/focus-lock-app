package app.focuslock.platform

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AllowedPackagesTest {
    private class Fake(
        val d: String? = "com.dialer", val s: String? = "com.sms",
        val inCall: List<String> = listOf("com.incall1", "com.incall2"),
        val k: String? = "com.keyboard",
    ) : PackageSources {
        override fun dialer() = d
        override fun sms() = s
        override fun inCallUi() = inCall
        override fun keyboard() = k
        override fun systemPackages() = listOf("com.android.systemui", "com.android.phone", "com.android.server.telecom")
        override fun self() = "app.focuslock"
    }

    @Test fun allowsPhoneSmsInCallKeyboardSystemSelf() {
        val a = AllowedPackages(Fake())
        listOf("com.dialer", "com.sms", "com.incall1", "com.incall2", "com.keyboard",
            "com.android.systemui", "com.android.phone", "com.android.server.telecom", "app.focuslock").forEach { assertTrue(it, a.isAllowed(it)) }
    }

    @Test fun deniesSettingsAndOthers() {
        val a = AllowedPackages(Fake())
        assertFalse(a.isAllowed("com.android.settings"))
        assertFalse(a.isAllowed("com.some.game"))
    }

    @Test fun nullSourcesDoNotCrashOrMatch() {
        val a = AllowedPackages(Fake(d = null, s = null, inCall = emptyList(), k = null))
        assertTrue(a.isAllowed("com.android.systemui"))
        assertTrue(a.isAllowed("app.focuslock"))
        assertFalse(a.isAllowed("com.dialer"))
        assertFalse(a.isAllowed("null"))
        assertFalse(a.isAllowed(""))
    }

    @Test fun chosenAppsAndPickersOnlyWhenChosen() {
        fun of(c: Set<String>) = AllowedPackages(object : PackageSources by Fake() {
            override fun chosen() = c
            override fun pickers() = listOf("com.files")
        })
        assertFalse(of(emptySet()).isAllowed("com.ai")); assertFalse(of(emptySet()).isAllowed("com.files"))
        val a = of(setOf("com.ai"))
        assertTrue(a.isAllowed("com.ai")); assertTrue(a.isAllowed("com.files")); assertFalse(a.isAllowed("com.some.game")); assertFalse(a.isAllowed("com.android.settings"))
        assertTrue(a.isChosen("com.ai")); assertFalse(a.isChosen("com.dialer"))
        assertTrue(a.isOverlay("com.keyboard")); assertFalse(a.isOverlay("com.ai"))
    }

    @Test fun meterCountsOnlyWhileAppIsOnLitScreen() {
        var t = 0L; val m = AppUseMeter { t }
        t = 10; m.foreground(true); t = 30; assertEquals(20L, m.take()); assertEquals(0L, m.take())
        t = 40; m.screen(false); t = 100; m.screen(true); t = 105; m.foreground(false); t = 200
        assertEquals(15L, m.take())
    }
}
