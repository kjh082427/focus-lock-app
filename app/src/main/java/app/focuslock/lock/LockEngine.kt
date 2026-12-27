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
    /** 종료 정산이 끝날 때마다 호출(UI가 놓친 결과 표시용). */
    private val onFinished: (FinishResult) -> Unit = {},
    /** 지난 호출 뒤 허용 앱이 떠 있던 시간(부르면 0부터 다시 센다). */
    private val takeAllowedMs: () -> Long = { 0 },
) {
    // 변경 작업은 전부 이 뮤텍스 안에서 상태를 다시 읽는다(tick·unlock·알람 동시 종료 방지).
    // ponytail: 인스턴스 단위 잠금 — 앱 전체에서 LockEngine 하나만 써야 한다.
    private val mutex = Mutex()
    private var last: FinishResult? = null

    suspend fun start(mode: LockMode, durationMs: Long?, notifOn: Boolean): Result<Unit> = mutex.withLock {
        if (!settings.hasPin()) return fail("비밀번호가 설정되지 않았습니다")
        if (repo.lockState().active) return fail("이미 잠금 중입니다")
        if (mode == LockMode.TIMED && (durationMs == null || durationMs <= 0)) return fail("잠금 시간이 올바르지 않습니다")
        takeAllowedMs() // 잠금 전에 남은 값은 버린다
        val t = now()
        val endAt = if (mode == LockMode.TIMED) t + durationMs!! else null
        val active = LockState(
            active = true, mode = mode, startedAt = t, endAt = endAt, notifOn = notifOn,
            focusedMs = 0, lastElapsed = elapsed(), lastBootCount = bootCount(),
        )
        // 활성 행을 먼저 저장하고 정책을 건다 — 정책만 걸리고 기록이 없는 상태를 피한다.
        repo.saveLockState(active)
        repo.saveLockState(active.copy(prevDnd = policy.apply(notifOn)))
        enforcer.onLockStarted()
        endAt?.let { scheduler.scheduleEnd(it) }
        Result.success(Unit)
    }

    /** 뮤텍스 안에서 판단한 "아직 잠금 중" 여부를 돌려준다. */
    suspend fun tick(): Boolean = mutex.withLock {
        val s = repo.lockState()
        if (!s.active) return@withLock false
        if (expired(s)) { finish(s, EndReason.TIMEOUT); false } else { repo.saveLockState(accrued(s)); true }
    }

    suspend fun unlock(pin: String): Result<FinishResult> = mutex.withLock {
        val s = repo.lockState()
        if (!s.active) return fail("잠금 중이 아닙니다")
        if (!settings.checkPin(pin)) return fail("비밀번호가 틀렸습니다")
        Result.success(finish(s, EndReason.PIN))
    }

    suspend fun recover(): FinishResult? = mutex.withLock { recoverLocked() }

    /** recover() 후 잠금이 여전히 활성인지 — 같은 뮤텍스 구간 안에서 읽는다. */
    suspend fun recoverActive(): Boolean = mutex.withLock { recoverLocked(); repo.lockState().active }

    private suspend fun recoverLocked(): FinishResult? {
        val s = repo.lockState()
        if (!s.active) {
            // 종료 정산 뒤 DND 복원 전에 죽었으면 여기서 마저 복원한다.
            if (s.prevDnd != null) cleanUp(s.prevDnd)
            return null
        }
        if (expired(s)) return finish(s, EndReason.TIMEOUT)
        policy.apply(s.notifOn) // 반환값은 이미 바뀐 상태라 버린다 — 원래 prevDnd 유지
        enforcer.onLockStarted()
        repo.saveLockState(accrued(s))
        s.endAt?.let { scheduler.scheduleEnd(it) }
        return null
    }

    /**
     * 잠금 중 DND가 바깥에서 바뀌면 정책만 다시 건다. 반환값(이미 바뀐 상태)은 버려서
     * 원래 prevDnd를 지킨다. 뮤텍스 안이라 종료 직후 정책이 다시 걸리는 경쟁이 없다.
     */
    suspend fun reapplyPolicy(allow: (active: Boolean) -> Boolean): Boolean = mutex.withLock {
        val s = repo.lockState()
        if (!allow(s.active) || !s.active) return@withLock false
        policy.apply(s.notifOn)
        true
    }

    suspend fun lastResult(): FinishResult? = last

    private fun expired(s: LockState) = s.mode == LockMode.TIMED && s.endAt != null && now() >= s.endAt

    private fun accrued(s: LockState): LockState {
        val a = accrue(Accrual(s.focusedMs, s.lastElapsed, s.lastBootCount), elapsed(), bootCount())
        return s.copy(
            focusedMs = a.focusedMs, lastElapsed = a.lastElapsed, lastBootCount = a.bootCount,
            allowedMs = s.allowedMs + takeAllowedMs(),
        )
    }

    /** 시간 만료: endAt 이후 흐른 시간은 빼고, 잠금 길이를 넘지 않게 자른다. */
    private fun timedOut(s: LockState): LockState {
        val endAt = s.endAt!!
        val a = accrued(s)
        val add = a.focusedMs - s.focusedMs
        val over = (now() - endAt).coerceAtLeast(0)
        val focused = s.focusedMs + (add - over).coerceAtLeast(0)
        return s.copy(focusedMs = minOf(focused, endAt - s.startedAt), allowedMs = a.allowedMs)
    }

    /**
     * 뮤텍스 안에서만 호출. 정산과 비활성화를 한 트랜잭션으로 묶어 중복 기록을 막고,
     * prevDnd는 복원이 끝날 때까지 남겨 둔다(그 사이 죽으면 recover가 복원).
     */
    private suspend fun finish(s: LockState, reason: EndReason): FinishResult {
        val (final, endedAt) = if (reason == EndReason.TIMEOUT) timedOut(s) to s.endAt!! else accrued(s) to now()
        val r = repo.inTransaction {
            finisher.finish(final, endedAt, reason).also { repo.saveLockState(LockState(prevDnd = s.prevDnd)) }
        }
        last = r
        onFinished(r)
        cleanUp(s.prevDnd)
        return r
    }

    private suspend fun cleanUp(prevDnd: String?) {
        // 차단부터 푼다: restore가 던져도 사용자가 닫힌 잠금 화면에 갇히지 않는다(prevDnd는 행에 남아 recover가 복원).
        enforcer.onLockEnded()
        policy.restore(prevDnd)
        scheduler.cancelEnd()
        repo.saveLockState(LockState())
    }

    private fun <T> fail(msg: String): Result<T> = Result.failure(IllegalStateException(msg))
}
