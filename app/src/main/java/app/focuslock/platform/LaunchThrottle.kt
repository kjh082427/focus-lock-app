package app.focuslock.platform

/** Throttles per foreign package; an own-app event means the lock screen is up, so reset. */
class LaunchThrottle {
    private var lastPkg: String? = null
    private var lastMs = 0L

    fun shouldLaunch(pkg: String, ownPackage: String, nowMs: Long): Boolean {
        if (pkg == ownPackage) { lastPkg = null; return false }
        if (pkg == lastPkg && nowMs - lastMs < 300) return false
        lastPkg = pkg; lastMs = nowMs
        return true
    }
}
