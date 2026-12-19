package app.focuslock.lock

import app.focuslock.data.EndReason
import app.focuslock.data.LockMode
import app.focuslock.data.LockState
import app.focuslock.data.Repository
import app.focuslock.domain.Accrual
import app.focuslock.domain.accrue
import app.focuslock.settings.SettingsService
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class LockEngine(
    private val repo: Repository,
    private val settings: SettingsService,
    private val finisher: SessionFinisher,
    private val enforcer: LockEnforcer,
    private val policy: NotificationPolicy,
    private val scheduler: Scheduler,
    private val now: () -> Long,
    private val elapsed: () -> Long,
    private val bootCount: () -> Int,
) {
    // 변경 작업은 전부 이 뮤텍스 안에서 상태를 다시 읽는다(tick·unlock·알람 동시 종료 방지).
    // ponytail: 인스턴스 단위 잠금 — 앱 전체에서 LockEngine 하나만 써야 한다.
    private val mutex = Mutex()
    private var last: FinishResult? = null

    suspend fun start(mode: LockMode, durationMs: Long?, notifOn: Boolean): Result<Unit> = mutex.withLock {
        if (!settings.hasPin()) return fail("비밀번호가 설정되지 않았습니다")
        if (repo.lockState().active) return fail("이미 잠금 중입니다")
        if (mode == LockMode.TIMED && (durationMs == null || durationMs <= 0)) return fail("잠금 시간이 올바르지 않습니다")
        val t = now()
        val endAt = if (mode == LockMode.TIMED) t + durationMs!! else null
        repo.saveLockState(LockState(
            active = true, mode = mode, startedAt = t, endAt = endAt, notifOn = notifOn,
            focusedMs = 0, lastElapsed = elapsed(), lastBootCount = bootCount(),
            prevDnd = policy.apply(notifOn),
        ))
        enforcer.onLockStarted()
        endAt?.let { scheduler.scheduleEnd(it) }
        Result.success(Unit)
    }

    suspend fun tick() = mutex.withLock {
        val s = repo.lockState()
        if (!s.active) return@withLock
        if (expired(s)) finish(s, EndReason.TIMEOUT) else repo.saveLockState(accrued(s))
    }

    suspend fun unlock(pin: String): Result<FinishResult> = mutex.withLock {
        val s = repo.lockState()
        if (!s.active) return fail("잠금 중이 아닙니다")
        if (!settings.checkPin(pin)) return fail("비밀번호가 틀렸습니다")
        Result.success(finish(s, EndReason.PIN))
    }

    suspend fun recover(): FinishResult? = mutex.withLock {
        val s = repo.lockState()
        if (!s.active) return null
        if (expired(s)) return finish(s, EndReason.TIMEOUT)
        policy.apply(s.notifOn) // 반환값은 이미 바뀐 상태라 버린다 — 원래 prevDnd 유지
        enforcer.onLockStarted()
        repo.saveLockState(accrued(s))
        s.endAt?.let { scheduler.scheduleEnd(it) }
        null
    }

    suspend fun lastResult(): FinishResult? = last

    private fun expired(s: LockState) = s.mode == LockMode.TIMED && s.endAt != null && now() >= s.endAt

    private fun accrued(s: LockState): LockState {
        val a = accrue(Accrual(s.focusedMs, s.lastElapsed, s.lastBootCount), elapsed(), bootCount())
        return s.copy(focusedMs = a.focusedMs, lastElapsed = a.lastElapsed, lastBootCount = a.bootCount)
    }

    /** 뮤텍스 안에서만 호출. 정산과 비활성화를 한 트랜잭션으로 묶어 중복 기록을 막는다. */
    private suspend fun finish(s: LockState, reason: EndReason): FinishResult {
        val r = repo.inTransaction {
            finisher.finish(accrued(s), now(), reason).also { repo.saveLockState(LockState()) }
        }
        policy.restore(s.prevDnd)
        enforcer.onLockEnded()
        scheduler.cancelEnd()
        last = r
        return r
    }

    private fun <T> fail(msg: String): Result<T> = Result.failure(IllegalStateException(msg))
}
