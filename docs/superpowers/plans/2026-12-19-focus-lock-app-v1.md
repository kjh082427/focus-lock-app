# 집중 잠금 앱 V1 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 잠금 중 전화·문자만 쓸 수 있고, 집중 시간·6구간 메시지·캘린더·별·캐시 쌓기가 있는 안드로이드 앱 V1을 만든다.

**Architecture:** 순수 Kotlin 도메인 로직(메시지 구간, 캐시, 집중 시간 누적, 종료 정산)을 JVM 단위 테스트로 먼저 만들고, Room 저장소 위에 `LockEngine`을 얹는다. 차단·알림은 `LockEnforcer`·`NotificationPolicy` 인터페이스 뒤에 두고 접근성 서비스·DND 구현을 붙인다. 화면은 Compose.

**Tech Stack:** Kotlin, Jetpack Compose, Room(스키마 내보내기 켬), JUnit4 + Robolectric(Room·JVM 테스트), 접근성 서비스, NotificationManager(DND), AlarmManager, 포그라운드 서비스.

**Spec:** `docs/superpowers/specs/2026-12-19-focus-lock-app-design.md` (의도: `docs/intent/focus-lock-app.md`)

## Global Constraints

- V1에는 캐릭터·전투·상점이 없다. V2 테이블(`CharacterProfile`, `Purchase`, `Equipped`)은 만들지 않는다.
- 메시지 6구간 문구는 한 글자도 바꾸지 않는다(아래 Task 2 테스트에 그대로 넣음).
- 구간: 10분 미만 / 10분 이상 30분 미만 / 30분 이상 1시간 미만 / 1시간 이상 2시간 미만 / 2시간 이상 3시간 미만 / 3시간 이상. 구간 기준은 화면에 표시하지 않는다.
- 하루 인정 시간 최대 15시간(초과분 버림). 목표 설정 최대 15시간. 메시지 구간 판단은 이번 1회 시간 그대로(상한 미적용).
- 세션은 **시작한 날짜**(폰 로컬 자정 기준)에 전부 귀속.
- 캐시: 연속 1~5일차 100, 110, 130, 160, 200, n≥5일차 = 200 + 50×(n−5). 전날 별이 없으면 연속 1일차로 리셋. 하루 한 번만 지급(별·캐시 동시).
- 목표 변경은 하루 한 번. 바꾼 날부터 적용, 지난 `DailyRecord.goalMs`는 바꾸지 않는다.
- 비밀번호: 숫자 4자리, 소금 해시 저장, 오입력 횟수 제한 없음, 잠금이 풀려 있으면 현재 비밀번호 없이 변경 가능, 최초 설정/변경 시 재입력 확인.
- 캐시 잔액은 값이 아니라 `CashLedger.delta` 합계.
- 알림 on/off는 잠글 때만 선택. 잠금 중 변경 UI 없음.
- 집중 시간: 폰이 꺼져 있던 시간은 세지 않는다. 시간 잠금 종료는 시계 기준 종료 시각.
- 패키지 `app.focuslock`, Room 스키마 내보내기(`exportSchema = true`) 켬.

## Review Focus

1. 자정을 넘기는 세션(23시~01시): 시작한 날짜에 전부 귀속되고 다음 날 기록은 생기지 않는다.
2. 같은 날 목표 달성 후 두 번째 잠금: 별·캐시가 두 번 지급되지 않는다.
3. 시간 잠금 종료 시각이 지난 뒤 재부팅·복구: 한 번만 종료 처리되고 기록이 중복되지 않는다.
4. 하루 누적 15시간 초과: 누적은 15시간에서 멈추지만 그 세션의 메시지는 원래 시간으로 정해진다.
5. 목표를 같은 날 두 번 변경 시도·15시간 초과 입력: 거부되고 값이 바뀌지 않는다. 목표를 바꿔도 지난 날 `goalMs`는 그대로.

---

## File Structure

```
app/src/main/java/app/focuslock/
  domain/   MessageBand.kt  CashRules.kt  Accrual.kt  DayCalc.kt
  data/     Entities.kt  Daos.kt  AppDatabase.kt  Repository.kt
  lock/     LockEnforcer.kt  NotificationPolicy.kt  LockEngine.kt  SessionFinisher.kt
  settings/ PinHasher.kt  SettingsService.kt
  platform/ AllowedPackages.kt  FocusAccessibilityService.kt  DndNotificationPolicy.kt
            LockService.kt  BootReceiver.kt  EndAlarmReceiver.kt  DndChangeReceiver.kt
  ui/       MainActivity.kt  LockActivity.kt  Onboarding.kt  HomeScreen.kt
            CalendarScreen.kt  SettingsScreen.kt  PinPad.kt  ResultScreen.kt
app/src/test/java/app/focuslock/...        (JVM 단위 테스트, 파일 이름은 대상 + Test)
docs/superpowers/notes/phone-check.md       (실제 폰 확인 결과)
```

---

### Task 1: 프로젝트 골격

**Files:**
- Create: Gradle 프로젝트 전체(`settings.gradle.kts`, `app/build.gradle.kts`, `AndroidManifest.xml`), `app/src/main/java/app/focuslock/ui/MainActivity.kt`(빈 Compose 화면), `.gitignore`
- Test: `app/src/test/java/app/focuslock/SmokeTest.kt`

**Interfaces:**
- Produces: 빌드되는 프로젝트, 패키지 `app.focuslock`, Room·Robolectric·Compose 의존성.

- [ ] **Step 1:** 사용자에게 폰의 안드로이드 버전을 물어 `minSdk`를 정한다(모르면 폰의 `설정 > 휴대전화 정보 > 소프트웨어 정보`에서 확인 요청). 값을 `docs/superpowers/notes/phone-check.md`에 기록한다.
- [ ] **Step 2:** `git init`, Gradle(Kotlin DSL)·Compose·Room(KSP, 스키마 내보내기 경로 `app/schemas`)·JUnit4·Robolectric 의존성으로 프로젝트 생성. 최소 `SmokeTest`(`assertEquals(2, 1 + 1)`).
- [ ] **Step 3:** Run: `./gradlew testDebugUnitTest assembleDebug` — Expected: BUILD SUCCESSFUL.
- [ ] **Step 4: Commit** — `git add -A && git commit -m "프로젝트 골격"`

---

### Task 2: 실제 폰 알림 억제 확인 (스파이크)

설계 §12: 구현 첫 단계에서 먼저 확인한다. 결과에 따라 Task 9의 정책 값이 바뀐다.

**Files:**
- Create: `app/src/main/java/app/focuslock/platform/DndSpikeActivity.kt`(버튼 두 개: 정책 적용 on/off 모드, 해제 — 확인 후 Task 9에서 삭제), `docs/superpowers/notes/phone-check.md`

**Interfaces:**
- Produces: `phone-check.md`에 "채택할 `Policy` 억제 효과 조합"과 폰 모델·버전 기록. Task 9가 이 값을 쓴다.

- [ ] **Step 1:** 스파이크 화면에서 방해금지 접근 권한 이동, `setNotificationPolicy`(전화·문자 허용, 억제 효과 `SCREEN_ON` + 소리·진동, off 모드는 알림 목록 억제 추가), `setInterruptionFilter(INTERRUPTION_FILTER_PRIORITY)` 적용/복원 버튼을 만든다.
- [ ] **Step 2:** 설계 §12의 확인 절차 1~6을 실제 삼성 폰에서 수행하고 결과를 `phone-check.md`에 표로 적는다(항목: 화면 켜짐, 소리·진동, 알림창 쌓임, 전화·문자 정상, 엣지 라이트닝, AOD).
- [ ] **Step 3:** 안 되는 항목이 있으면 설계 §12의 대안 순서대로 시도하고, 최종 조합과 "대안 3(켜질 수 있음 명시) 필요 여부"를 적는다. 대안 4(알림 on 비활성화)가 필요해 보이면 **사용자에게 결정을 묻는다**.
- [ ] **Step 4: Commit** — `git add -A && git commit -m "알림 억제 스파이크와 폰 확인 결과"`

---

### Task 3: 메시지 구간·캐시·날짜 계산 (순수 로직)

**Files:**
- Create: `domain/MessageBand.kt`, `domain/CashRules.kt`, `domain/DayCalc.kt`
- Test: `app/src/test/java/app/focuslock/domain/MessageBandTest.kt`, `CashRulesTest.kt`, `DayCalcTest.kt`

**Interfaces:**
- Produces:
  - `fun messageFor(focusedMs: Long): String` (문구는 의도 문서 표 그대로)
  - `fun cashForStreakDay(day: Int): Int`
  - `const val MAX_DAY_MS = 15 * 60 * 60 * 1000L`
  - `fun addCapped(totalMs: Long, addMs: Long): Long` (상한 적용)
  - `fun dateOf(epochMs: Long, zone: ZoneId): LocalDate`

- [ ] **Step 1: 실패하는 테스트** — `MessageBandTest`: 경계값마다 단언. 9분59초→"뭐해? 폰 부셔줘?", 10분 정각→"이럴거면 걍 앱 삭제해라", 30분→"진짜 안되겠다. 니 복지관 육교로 올라오셈 걍", 1시간→"애매하다 걍", 2시간→"특별히 오늘 브롤 허락해줄게", 3시간 및 20시간→"집중력 거의 노찬우 급이네". `CashRulesTest`: 1~7일차 = 100,110,130,160,200,250,300. `DayCalcTest`: 12/1 23:00 시작은 12/1(Asia/Seoul), `addCapped(14h, 3h) == 15h`, `addCapped(15h, 1) == 15h`.
- [ ] **Step 2:** Run: `./gradlew testDebugUnitTest --tests "app.focuslock.domain.*"` — Expected: FAIL(컴파일 오류).
- [ ] **Step 3:** 위 시그니처 구현(구간은 하한 포함).
- [ ] **Step 4:** 같은 명령 — Expected: PASS.
- [ ] **Step 5: Commit** — `git add -A && git commit -m "메시지 구간, 캐시, 날짜 계산"`

---

### Task 4: 집중 시간 누적 (꺼진 시간 제외)

**Files:**
- Create: `domain/Accrual.kt`
- Test: `app/src/test/java/app/focuslock/domain/AccrualTest.kt`

**Interfaces:**
- Produces:
  - `data class Accrual(val focusedMs: Long, val lastElapsed: Long, val bootCount: Int)`
  - `fun accrue(prev: Accrual, nowElapsed: Long, nowBootCount: Int): Accrual`

- [ ] **Step 1: 실패하는 테스트** — 같은 부팅에서 30초 경과 → `focusedMs += 30_000`(절전 중 긴 간격도 그대로 더함: 10분 간격 → +10분). 부팅 횟수가 다르면 이전 구간은 더하지 않고 `nowElapsed`(부팅 이후 경과)만 더함. `nowElapsed < lastElapsed`인데 부팅 횟수가 같으면 재부팅으로 보고 같은 방식. 반환값의 `lastElapsed`·`bootCount`는 항상 현재 값.
- [ ] **Step 2:** Run: `./gradlew testDebugUnitTest --tests "*AccrualTest"` — Expected: FAIL.
- [ ] **Step 3:** `accrue` 구현.
- [ ] **Step 4:** 같은 명령 — Expected: PASS.
- [ ] **Step 5: Commit** — `git add -A && git commit -m "집중 시간 누적 계산"`

---

### Task 5: Room 데이터와 저장소

**Files:**
- Create: `data/Entities.kt`, `data/Daos.kt`, `data/AppDatabase.kt`, `data/Repository.kt`
- Test: `app/src/test/java/app/focuslock/data/RepositoryTest.kt` (Robolectric, in-memory DB)

**Interfaces:**
- Consumes: Task 3 `dateOf`.
- Produces:
  - Entities(설계 §8.1): `LockState(id=1, active, mode: LockMode, startedAt, endAt: Long?, notifOn, focusedMs, lastElapsed, lastBootCount, prevDnd: String?)`, `FocusSession(id, startDate: String, startedAt, endedAt, focusedMs, endReason: EndReason)`, `DailyRecord(date PK, totalMs, goalMs, starAwarded, cashAwarded, streakDay)`, `Settings(id=1, pinHash: String?, pinSalt: String?, dailyGoalMs, goalChangedDate: String?)`, `CashLedger(id, date, delta, reason)`. `enum LockMode { TIMED, UNLIMITED }`, `enum EndReason { TIMEOUT, PIN }`. 날짜는 ISO 문자열.
  - `class Repository(db: AppDatabase)`:
    `suspend fun lockState(): LockState`, `suspend fun saveLockState(s: LockState)`, `suspend fun dailyRecord(date: String): DailyRecord?`, `suspend fun saveDaily(r: DailyRecord)`, `suspend fun addSession(s: FocusSession)`, `suspend fun cashBalance(): Long`(ledger 합계), `suspend fun addLedger(e: CashLedger)`, `suspend fun settings(): Settings`, `suspend fun saveSettings(s: Settings)`, `fun dailyRecordsInMonth(ym: YearMonth): Flow<List<DailyRecord>>`, `fun cashBalanceFlow(): Flow<Long>`
  - 처음 읽을 때 `Settings` 기본값: `dailyGoalMs = 2h`(**기본 목표는 임시값 — 사용자 확인 필요, Task 12 설정 화면 승인 때 묻는다**), `LockState` 기본 `active=false`.

- [ ] **Step 1: 실패하는 테스트** — `cashBalance`가 입금 100·110·출금(−50) 후 160. `dailyRecordsInMonth`가 해당 월만 반환. `lockState()`는 처음 읽을 때 `active=false`.
- [ ] **Step 2:** Run: `./gradlew testDebugUnitTest --tests "*RepositoryTest"` — Expected: FAIL.
- [ ] **Step 3:** 엔티티·DAO·`AppDatabase(version = 1, exportSchema = true)`·`Repository` 구현. 쓰기 묶음용 `suspend fun <T> inTransaction(block: suspend () -> T): T`도 제공.
- [ ] **Step 4:** 같은 명령 — Expected: PASS. `app/schemas/.../1.json` 생성 확인.
- [ ] **Step 5: Commit** — `git add -A && git commit -m "Room 데이터와 저장소"`

---

### Task 6: 비밀번호·설정 서비스

**Files:**
- Create: `settings/PinHasher.kt`, `settings/SettingsService.kt`
- Test: `app/src/test/java/app/focuslock/settings/PinHasherTest.kt`, `SettingsServiceTest.kt`

**Interfaces:**
- Consumes: Task 5 `Repository`, Task 3 `MAX_DAY_MS`.
- Produces:
  - `object PinHasher { fun hash(pin: String, salt: String): String; fun newSalt(): String }`
  - `class SettingsService(repo: Repository, today: () -> LocalDate)`:
    `suspend fun setPin(pin: String, confirm: String): Result<Unit>`(4자리 숫자 아님·불일치 시 실패),
    `suspend fun checkPin(pin: String): Boolean`(PIN이 없으면 false),
    `suspend fun hasPin(): Boolean`,
    `suspend fun setDailyGoal(ms: Long): Result<Unit>`(0 이하·`MAX_DAY_MS` 초과·오늘 이미 변경한 경우 실패; 성공 시 `goalChangedDate=오늘`, 오늘의 `DailyRecord`가 있으면 그 `goalMs`도 갱신, 지난 날은 건드리지 않음)

- [ ] **Step 1: 실패하는 테스트** — 같은 PIN·다른 소금 → 다른 해시. `setPin("1234","1234")` 후 `checkPin("1234")` 참·`"0000"` 거짓. `setPin("12a4","12a4")`·`("1234","1235")`·`("123","123")` 실패. 잠금 여부와 무관하게 현재 PIN 없이 재설정 가능. 같은 날 `setDailyGoal` 두 번째 호출 실패(값 불변). 16시간 입력 실패. 오늘 목표 변경 시 어제 `DailyRecord.goalMs` 불변.
- [ ] **Step 2:** Run: `./gradlew testDebugUnitTest --tests "app.focuslock.settings.*"` — Expected: FAIL.
- [ ] **Step 3:** 구현(해시는 SHA-256(소금+PIN), 소금은 `SecureRandom` 16바이트 hex).
- [ ] **Step 4:** 같은 명령 — Expected: PASS.
- [ ] **Step 5: Commit** — `git add -A && git commit -m "비밀번호와 목표 설정"`

---

### Task 7: 종료 정산 (SessionFinisher)

**Files:**
- Create: `lock/SessionFinisher.kt`
- Test: `app/src/test/java/app/focuslock/lock/SessionFinisherTest.kt` (Robolectric)

**Interfaces:**
- Consumes: Task 3·5 전부.
- Produces:
  - `data class FinishResult(val focusedMs: Long, val todayTotalMs: Long, val message: String, val starAwarded: Boolean, val cashAwarded: Int)`
  - `class SessionFinisher(repo: Repository, zone: ZoneId)` — `suspend fun finish(state: LockState, endedAt: Long, reason: EndReason): FinishResult`. 하나의 트랜잭션으로: ①`FocusSession` 저장 ②`startedAt`의 날짜 `DailyRecord`(없으면 현재 `Settings.dailyGoalMs`로 생성, `goalMs` 보존)에 `addCapped` ③누적 ≥ `goalMs`이고 미지급이면 `starAwarded=true`, `streakDay`=(전날 `starAwarded`면 전날 `streakDay`+1, 아니면 1), `cashAwarded=cashForStreakDay(streakDay)`, `CashLedger(reason="GOAL")` 입금.

- [ ] **Step 1: 실패하는 테스트** — (a) 목표 1h, 세션 1h → 별·100 지급, 잔액 100. (b) 같은 날 두 번째 세션 → 지급 없음, 잔액 100. (c) 어제 달성 + 오늘 달성 → 오늘 110. (d) 이틀 전 달성·어제 미달성 → 오늘 100. (e) 12/1 23:00~12/2 01:00 세션 → 12/1 `totalMs`=2h, 12/2 기록 없음. (f) 누적 14h + 3h 세션 → `totalMs`=15h, 메시지는 3h 기준 6구간. (g) 목표 미달 → 지급 없음, 기록은 저장.
- [ ] **Step 2:** Run: `./gradlew testDebugUnitTest --tests "*SessionFinisherTest"` — Expected: FAIL.
- [ ] **Step 3:** 구현.
- [ ] **Step 4:** 같은 명령 — Expected: PASS.
- [ ] **Step 5: Commit** — `git add -A && git commit -m "종료 정산과 보상 지급"`

---

### Task 8: LockEngine (상태 기계)

**Files:**
- Create: `lock/LockEnforcer.kt`, `lock/NotificationPolicy.kt`, `lock/LockEngine.kt`
- Test: `app/src/test/java/app/focuslock/lock/LockEngineTest.kt` (가짜 구현 사용)

**Interfaces:**
- Consumes: Task 4·5·6·7.
- Produces:
  - `interface LockEnforcer { fun onLockStarted(); fun onLockEnded() }`
  - `interface NotificationPolicy { fun apply(notifOn: Boolean): String /*이전 상태 직렬화*/; fun restore(prev: String?) }`
  - `interface Scheduler { fun scheduleEnd(atEpochMs: Long); fun cancelEnd() }`
  - `class LockEngine(repo, settings: SettingsService, finisher: SessionFinisher, enforcer: LockEnforcer, policy: NotificationPolicy, scheduler: Scheduler, now: () -> Long, elapsed: () -> Long, bootCount: () -> Int)`:
    `suspend fun start(mode: LockMode, durationMs: Long?, notifOn: Boolean): Result<Unit>`(PIN 없음·이미 활성·TIMED인데 `durationMs` 없음/0 이하면 실패),
    `suspend fun tick()`(`accrue` 적용 후 저장; 시간 잠금이고 `now() >= endAt`이면 `finish(TIMEOUT)`),
    `suspend fun unlock(pin: String): Result<FinishResult>`(PIN 불일치 시 실패, 횟수 제한 없음),
    `suspend fun recover(): FinishResult?`(활성이면 정책 재적용·집중 시간 누적·`endAt` 지났으면 `finish(TIMEOUT)`; 비활성이면 null),
    `suspend fun lastResult(): FinishResult?`(결과 화면용 — 직전 종료 결과, 메모리 보관).

- [ ] **Step 1: 실패하는 테스트** — 시작 시 `enforcer.onLockStarted`·`policy.apply`·TIMED면 `scheduleEnd(endAt)` 호출, `LockState` 저장. PIN 틀리면 활성 유지·`unlock` 무한 반복 가능. 맞으면 종료·`policy.restore`·`cancelEnd`. `recover()`가 종료 시각 경과 후 호출되면 종료 정산 한 번, 다시 호출하면 null(Review Focus 3). 재부팅 후 `recover()`는 꺼진 구간을 `focusedMs`에 더하지 않음. UNLIMITED는 `tick()`으로 끝나지 않음.
- [ ] **Step 2:** Run: `./gradlew testDebugUnitTest --tests "*LockEngineTest"` — Expected: FAIL.
- [ ] **Step 3:** 구현. 시작 시 `LockState.prevDnd`에 `policy.apply` 반환값 저장, 종료 시 그 값으로 `restore`.
- [ ] **Step 4:** 같은 명령 — Expected: PASS.
- [ ] **Step 5: Commit** — `git add -A && git commit -m "LockEngine 상태 기계"`

---

### Task 9: 알림 정책 구현 (DND)

**Files:**
- Create: `platform/DndNotificationPolicy.kt`, `platform/DndChangeReceiver.kt`
- Modify: `AndroidManifest.xml`(수신기, `ACCESS_NOTIFICATION_POLICY` 권한), 삭제: `DndSpikeActivity.kt`

**Interfaces:**
- Consumes: Task 8 `NotificationPolicy`, Task 2 `phone-check.md`의 확정 조합.
- Produces: `class DndNotificationPolicy(context): NotificationPolicy`. `apply`는 현재 `interruptionFilter`·`notificationPolicy`를 "filter,categories,callSenders,messageSenders,effects" 문자열로 반환 후 Task 2 조합 적용. `restore`는 그 문자열로 복원(null이면 `INTERRUPTION_FILTER_ALL`은 건드리지 않음 — 이전 상태가 없으면 아무것도 안 함). `DndChangeReceiver`: 잠금 활성 중 `ACTION_INTERRUPTION_FILTER_CHANGED`가 오면 정책 재적용.

- [ ] **Step 1:** 위 클래스 구현, 스파이크 코드 삭제.
- [ ] **Step 2:** Run: `./gradlew assembleDebug` — Expected: BUILD SUCCESSFUL.
- [ ] **Step 3 (폰 확인):** 설치 후 `phone-check.md`의 절차를 알림 on/off로 반복(Task 11·12 이후 통합 확인에서 다시 수행해도 됨). 잠금 중 DND를 끄면 되돌려지는지 확인.
- [ ] **Step 4: Commit** — `git add -A && git commit -m "DND 알림 정책"`

---

### Task 10: 차단 — 허용 패키지 조회와 접근성 서비스

**Files:**
- Create: `platform/AllowedPackages.kt`, `platform/FocusAccessibilityService.kt`, `res/xml/accessibility_config.xml`
- Modify: `AndroidManifest.xml`
- Test: `app/src/test/java/app/focuslock/platform/AllowedPackagesTest.kt`

**Interfaces:**
- Consumes: Task 8 `LockEnforcer`, `LockEngine`.
- Produces:
  - `class AllowedPackages(resolver: PackageSources)` — `fun isAllowed(pkg: String): Boolean`. `interface PackageSources { fun dialer(): String?; fun sms(): String?; fun inCallUi(): List<String>; fun keyboard(): String?; fun systemUi(): String; fun self(): String }`(실제 구현은 `RoleManager`·`TelecomManager`·`Settings.Secure.DEFAULT_INPUT_METHOD` 조회).
  - `class FocusAccessibilityService : AccessibilityService` — 창 전환 이벤트에서 잠금 활성이고 `!isAllowed(pkg)`이면 `LockActivity`를 앞으로 실행. 설정 앱은 허용하지 않는다. 서비스가 (재)시작되면 `LockEngine.recover()` 호출. `LockEnforcer` 구현도 이 서비스가 제공(`onLockStarted/Ended`는 활성 플래그 갱신).

- [ ] **Step 1: 실패하는 테스트** — 가짜 `PackageSources`로: 전화·문자·통화 UI·키보드·시스템 UI·자기 앱 허용, `com.android.settings`와 임의의 다른 앱은 불허. 기본 앱이 없어서 `dialer()`·`sms()`가 `null`이어도 오류 없이 나머지만 허용.
- [ ] **Step 2:** Run: `./gradlew testDebugUnitTest --tests "*AllowedPackagesTest"` — Expected: FAIL.
- [ ] **Step 3:** 구현.
- [ ] **Step 4:** 같은 명령 — Expected: PASS.
- [ ] **Step 5 (폰 확인):** 설계 §14 V1 항목 2·3·4 — 접근성에서 `LockActivity` 실행이 막히면 `SYSTEM_ALERT_WINDOW` 방안을 **사용자에게 제안해 결정받는다**. 실제 전화 걸기·받기·문자 송수신·긴급 통화 화면이 막히지 않는지, 알림창에서 알림 누르면 잠금 화면으로 돌아오는지 확인해 `phone-check.md`에 기록.
- [ ] **Step 6: Commit** — `git add -A && git commit -m "허용 패키지 조회와 접근성 차단"`

---

### Task 11: 서비스·알람·부팅 복구 연결

**Files:**
- Create: `platform/LockService.kt`, `platform/BootReceiver.kt`, `platform/EndAlarmReceiver.kt`, `platform/AppGraph.kt`(수동 의존성 조립: DB·Repository·SettingsService·LockEngine 싱글톤)
- Modify: `AndroidManifest.xml`(포그라운드 서비스, 정확한 알람·알림·부팅 권한과 수신기)

**Interfaces:**
- Consumes: Task 8·9·10.
- Produces: `class LockService : Service` — 활성 잠금 동안 포그라운드로 상시 알림, 30초마다 `LockEngine.tick()`. `class AlarmScheduler(context): Scheduler`(`setExactAndAllowWhileIdle`). `BootReceiver`와 `EndAlarmReceiver`는 `LockEngine.recover()`/`tick()` 호출. 결과가 나오면 `ResultScreen`을 띄울 수 있게 `AppGraph.lockEngine.lastResult()`에 보관.

- [ ] **Step 1:** 구현(자정·종료 처리는 `LockEngine`에 이미 있으므로 얇게).
- [ ] **Step 2:** Run: `./gradlew assembleDebug` — Expected: BUILD SUCCESSFUL.
- [ ] **Step 3 (폰 확인):** 설계 §14 V1 항목 5·7 — 잠금 중 재부팅, 서비스 강제 종료, 시간 잠금 중 종료 시각 경과 후 재부팅에서 복구와 집중 시간(꺼진 시간 제외)이 맞는지, 삼성 절전에서 서비스가 사는지 확인해 기록.
- [ ] **Step 4: Commit** — `git add -A && git commit -m "서비스, 알람, 부팅 복구"`

---

### Task 12: 화면 (Compose)

**Files:**
- Create: `ui/Onboarding.kt`, `ui/HomeScreen.kt`, `ui/CalendarScreen.kt`, `ui/SettingsScreen.kt`, `ui/PinPad.kt`, `ui/LockActivity.kt`, `ui/ResultScreen.kt`
- Modify: `ui/MainActivity.kt`(하단 탭 3개: 홈/캘린더/설정)
- Test: `app/src/test/java/app/focuslock/ui/CalendarModelTest.kt`(캘린더 셀 모델 순수 함수만)

**Interfaces:**
- Consumes: Task 3·5·6·8의 `Repository`·`SettingsService`·`LockEngine`·`messageFor`.
- Produces: `fun calendarCells(ym: YearMonth, records: List<DailyRecord>): List<CalendarCell>`, `data class CalendarCell(val date: LocalDate?, val totalMs: Long, val star: Boolean)`(월 첫 요일 앞은 `date=null` 빈칸).

- [ ] **Step 1: 실패하는 테스트** — `calendarCells`: 2026-12월 셀 수·빈칸 수(요일 오프셋), 별 있는 날 `star=true`, 기록 없는 날 `totalMs=0`.
- [ ] **Step 2:** Run: `./gradlew testDebugUnitTest --tests "*CalendarModelTest"` — Expected: FAIL.
- [ ] **Step 3:** `calendarCells` 구현.
- [ ] **Step 4:** 같은 명령 — Expected: PASS.
- [ ] **Step 5:** 화면 구현(설계 §6.1~6.3, §7).
  - 온보딩: 권한 5종 상태 표시·이동 버튼, 비밀번호 없으면 최초 설정(재입력 확인).
  - 홈: 오늘 누적, 캐시 잔액, 연속 일수, [잠금 시작](모드·시간·알림 on/off 선택). 필수 권한이 빠졌거나 비밀번호가 없으면 시작 불가·안내.
  - 캘린더: 월 이동, 날짜별 시간과 별.
  - 설정: 비밀번호 재설정, 일일 목표(15시간 이하, 하루 한 번 — 거부 시 사유 표시). **기본 목표 2시간이 임시값이므로 첫 화면에서 사용자에게 확인**.
  - `LockActivity`: 위로 올라가는 스톱워치(`LockState.focusedMs` 기준 1초 갱신), [전화][문자] 바로가기(기본 앱 인텐트), [해제] → `PinPad`. 뒤로가기·최근 앱으로 나가도 접근성이 되돌리므로 뒤로가기는 무시.
  - `ResultScreen`: 이번 집중 시간, 오늘 누적, 6구간 메시지, 별·캐시 지급 표시. 구간 기준은 표시하지 않음.
- [ ] **Step 6:** Run: `./gradlew assembleDebug testDebugUnitTest` — Expected: BUILD SUCCESSFUL, 전 테스트 PASS.
- [ ] **Step 7: Commit** — `git add -A && git commit -m "V1 화면"`

---

### Task 13: 통합 확인과 마무리

**Files:**
- Modify: `docs/superpowers/notes/phone-check.md`

- [ ] **Step 1:** 실제 폰에서 처음부터 끝까지 한 번 돌린다: 온보딩 → 비밀번호(제3자 입력 시나리오) → 시간 잠금 → 알림 on/off → 전화·문자 → 알림창 눌러보기 → 중간 해제 → 종료 메시지 → 캘린더 별·캐시 → 무제한 잠금 → 재부팅 복구.
- [ ] **Step 2:** `phone-check.md`에 항목별 합격/불합격을 적고, 불합격은 설계 §11 한계·§12 대안 중 어디에 해당하는지 표시한다. 설계 §14 V1 항목 1~8을 모두 체크한다.
- [ ] **Step 3:** Run: `./gradlew testDebugUnitTest assembleRelease` — Expected: BUILD SUCCESSFUL.
- [ ] **Step 4: Commit** — `git add -A && git commit -m "V1 폰 확인 결과 정리"`
