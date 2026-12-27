package app.focuslock.platform

interface PackageSources {
    fun dialer(): String?
    fun sms(): String?
    fun inCallUi(): List<String>
    fun keyboard(): String?
    fun systemPackages(): List<String>
    fun self(): String
    /** 사용자가 설정에서 고른 허용 앱. */
    fun chosen(): Set<String> = emptySet()
    /** 파일·사진 고르기 화면. 허용 앱이 있을 때만 통과시킨다. */
    fun pickers(): List<String> = emptyList()
}

/** Re-resolves sources on every call; null sources match nothing. */
class AllowedPackages(private val sources: PackageSources) {
    fun isAllowed(pkg: String): Boolean =
        pkg in sources.systemPackages() || pkg == sources.self() ||
            pkg == sources.dialer() || pkg == sources.sms() ||
            pkg == sources.keyboard() || pkg in sources.inCallUi() || isChosen(pkg) ||
            (sources.chosen().isNotEmpty() && pkg in sources.pickers())

    fun isChosen(pkg: String): Boolean = pkg in sources.chosen()

    /** 앞에 뜬 앱이 바뀐 것으로 보지 않는 창(키보드, 알림창, 파일 고르기). */
    fun isOverlay(pkg: String): Boolean =
        pkg == "com.android.systemui" || pkg == sources.keyboard() || pkg in sources.pickers()
}
