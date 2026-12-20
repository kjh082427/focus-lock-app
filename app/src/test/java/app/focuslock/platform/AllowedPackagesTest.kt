package app.focuslock.platform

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
}
