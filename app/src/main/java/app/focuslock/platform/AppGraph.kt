package app.focuslock.platform

import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import androidx.room.Room
import app.focuslock.character.CharacterService
import app.focuslock.data.AppDatabase
import app.focuslock.data.MIGRATION_1_2
import app.focuslock.data.MIGRATION_2_3
import app.focuslock.data.LockMode
import app.focuslock.data.Repository
import app.focuslock.lock.FinishResult
import app.focuslock.lock.LockEngine
import app.focuslock.lock.SessionFinisher
import app.focuslock.scene.SceneService
import app.focuslock.settings.SettingsService
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.time.ZoneId

/**
 * 수동 의존성 조립. LockEngine의 뮤텍스는 인스턴스 하나만 지키므로
 * 서비스·수신기·접근성 서비스·UI 모두 반드시 [lockEngine] 하나를 쓴다.
 */
object AppGraph {
    private lateinit var app: Context
    lateinit var repository: Repository; private set
    lateinit var settings: SettingsService; private set
    lateinit var character: CharacterService; private set
    lateinit var scenes: SceneService; private set
    lateinit var policy: DndNotificationPolicy; private set
    lateinit var lockEngine: LockEngine; private set

    val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Default +
            CoroutineExceptionHandler { _, e -> Log.e("AppGraph", "uncaught in app scope", e) },
    )
    private val _recovered = CompletableDeferred<Unit>()
    /** 프로세스 시작 직후 첫 recover()가 끝나면 완료. start()는 반드시 이 뒤에(남은 prevDnd 보호). */
    val recovered: Deferred<Unit> get() = _recovered

    fun init(context: Context) {
        app = context.applicationContext
        val db = Room.databaseBuilder(app, AppDatabase::class.java, "focuslock.db")
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3).build()
        repository = Repository(db)
        settings = SettingsService(repository) { LocalDate.now(ZoneId.systemDefault()) }
        character = CharacterService(repository, { LocalDate.now(ZoneId.systemDefault()).toString() }, System::currentTimeMillis)
        scenes = SceneService(repository, { LocalDate.now(ZoneId.systemDefault()).toString() }, System::currentTimeMillis)
        policy = DndNotificationPolicy(app)
        lockEngine = LockEngine(
            repository, settings, SessionFinisher(repository, ZoneId.systemDefault()),
            FlagEnforcer(), policy, AlarmScheduler(app),
            now = System::currentTimeMillis,
            elapsed = SystemClock::elapsedRealtime,
            bootCount = { Settings.Global.getInt(app.contentResolver, Settings.Global.BOOT_COUNT, 0) },
            onFinished = { _pendingResult.value = it; wakeScreen() },
            takeAllowedMs = AllowedApps.meter::take,
        )
    }

    private val _pendingResult = MutableStateFlow<FinishResult?>(null)
    /** 종료됐지만 아직 화면에 보여 주지 않은 결과. 보여 주는 쪽이 [consumeResult]로 비운다. */
    val pendingResult: StateFlow<FinishResult?> get() = _pendingResult
    fun consumeResult() { _pendingResult.value = null }
    /** 개발자용 미리 보기. */
    fun showResult(r: FinishResult) { _pendingResult.value = r }

    /** 화면이 꺼진 채 잠금이 끝나면 소리·진동 없이 화면만 잠깐 켠다(결과 화면은 LockActivity가 보여 준다). */
    @Suppress("DEPRECATION") // 화면을 켜는 플래그는 대체 API가 액티비티 전용이라 이것을 쓴다.
    private fun wakeScreen() {
        val pm = app.getSystemService(PowerManager::class.java)
        if (!pm.isInteractive) runCatching {
            pm.newWakeLock(PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP, "focuslock:end").acquire(5_000)
        }.onFailure { Log.w("AppGraph", "screen wake blocked", it) }
    }

    const val BLOCKER_WAIT_MS = 3_000L

    suspend fun awaitRecovered() = _recovered.await()

    /** 모든 복구 진입점(앱 시작·접근성 연결·부팅·알람)이 부른다. 여러 번 불러도 안전. */
    suspend fun recover() {
        try {
            // LockFlag는 enforcer가 뮤텍스 안에서 켠다 — 여기서 다시 쓰면 동시 해제를 덮어쓴다.
            if (lockEngine.recoverActive()) startService()
        } catch (e: Exception) {
            Log.e("AppGraph", "recover failed", e)
        } finally {
            _recovered.complete(Unit)
        }
    }

    /** UI의 잠금 시작 경로. 복구가 끝나기 전에는 start()를 부르지 않는다. */
    suspend fun startLock(mode: LockMode, durationMs: Long?, notifOn: Boolean): Result<Unit> {
        awaitRecovered()
        // 접근성이 작동하지 않으면 잠가도 아무것도 막지 못한다. 앱이 막 켜졌으면 연결될 때까지 잠깐 기다린다.
        withTimeoutOrNull(BLOCKER_WAIT_MS) { FocusAccessibilityService.connected.first { it } }
            ?: return Result.failure(IllegalStateException("접근성이 작동하지 않아 잠글 수 없습니다. 휴대폰의 접근성 설정에서 '집중 잠금'을 껐다가 다시 켜 주세요"))
        return lockEngine.start(mode, durationMs, notifOn).onSuccess { startService(); FocusAccessibilityService.watchLock() }
    }

    suspend fun unlock(pin: String): Result<FinishResult> =
        lockEngine.unlock(pin).onSuccess { pokeService() }

    /**
     * 잠금이 끝났을 때 서비스를 직접 stopService 하지 않는다(그 사이 새 잠금이 시작됐을 수 있다).
     * 대신 깨워서 서비스가 스스로 tick → stopSelfResult(startId)로 멈추게 한다.
     * 서비스가 안 떠 있으면 백그라운드 startService가 막힐 수 있지만, 그때는 멈출 것도 없다.
     */
    fun pokeService() {
        runCatching { app.startService(Intent(app, LockService::class.java)) }
    }

    private fun startService() {
        // 백그라운드 시작 제한에 걸려도 복구 자체는 이미 끝났다 — 서비스만 못 띄운다.
        runCatching { app.startForegroundService(Intent(app, LockService::class.java)) }
            .onFailure { Log.w("AppGraph", "LockService start blocked", it) }
    }
}
