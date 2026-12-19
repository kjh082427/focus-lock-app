package app.focuslock.platform

interface PackageSources {
    fun dialer(): String?
    fun sms(): String?
    fun inCallUi(): List<String>
    fun keyboard(): String?
    fun systemPackages(): List<String>
    fun self(): String
}

/** Re-resolves sources on every call; null sources match nothing. */
class AllowedPackages(private val sources: PackageSources) {
    fun isAllowed(pkg: String): Boolean =
        pkg in sources.systemPackages() || pkg == sources.self() ||
            pkg == sources.dialer() || pkg == sources.sms() ||
            pkg == sources.keyboard() || pkg in sources.inCallUi()
}
