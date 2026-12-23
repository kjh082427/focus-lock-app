# V2 캐릭터·전투·상점 Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** V1 앱에 직업 선택, 캐릭터·상점 탭(구매·장착), 잠금 화면의 자동 전투 연출을 더하고, LPC 기반 진짜 그림 187장을 넣는다.

**Architecture:** 새 Room 테이블 3개(추가만 하는 마이그레이션 1→2)와 `app.focuslock.character` 패키지(직업·슬롯·카탈로그·서비스·전투 타임라인·그림 층 계산)를 더한다. LockEngine은 건드리지 않는다. 그림은 `tools/`의 파이썬 스크립트가 LPC 원본을 합쳐 `res/drawable-nodpi`에 64×64 투명 PNG로 내보내고, 앱은 아이템 ID로 그림 이름을 찾아 4배 확대(보간 없음)로 겹쳐 그린다.

**Tech Stack:** Kotlin, Jetpack Compose(Material3), Room 2.6.1(+room-testing), Robolectric, Python 3 + Pillow(그림 도구).

**Spec:** `docs/superpowers/specs/2026-12-20-character-design.md`(승인됨), `docs/superpowers/specs/2026-12-19-focus-lock-app-design.md` §6.5, §8.2~8.3, §9.1, `docs/intent/focus-lock-app.md`

**작업 폴더:** `/home/kjh/wsl-home/work/focus-lock-app-v2` (`character` 브랜치, V1 합침 완료). 모든 명령은 이 폴더에서 실행한다.

## Global Constraints

- 직업 값은 소문자 `warrior` / `rogue` / `mage`. DB 값, 아이템 ID, 그림 파일 이름 모두 같은 표기.
- 슬롯 값은 `head` / `body` / `weapon` / `feet`. 비울 수 있는 슬롯은 `head`, `weapon`뿐.
- 아이템 ID는 `{직업}_{슬롯}_{이름}`(영문 소문자·숫자·밑줄). 기본 복장은 `{직업}_body_basic`, `{직업}_feet_basic`.
- 직업 하나당 슬롯마다 구매 아이템 3개(총 36개). 기본 복장은 구매 대상이 아니고 팔 수 없다.
- 300캐시는 **직업을 처음 고를 때 한 번**. 직업을 바꿀 때는 지급하지 않는다. 장부 행 `reason = "V2_BONUS"`.
- 구매는 장부 출금(`reason = "PURCHASE"`, 음수 `delta`)과 `Purchase` 행을 한 트랜잭션으로. 잔액 < 가격이면 거부.
- 직업 변경·장착·구매는 잠금이 풀려 있을 때만.
- V1 테이블(`LockState`, `FocusSession`, `DailyRecord`, `Settings`, `CashLedger`)의 구조는 바꾸지 않는다. Room 버전 1→2는 테이블 추가만.
- 전투 한 바퀴 = 7틱, 한 틱 400ms. 틱 1~2 대기/몬스터 대기, 3~5 공격1~3/몬스터 대기, 6~7 대기/몬스터 쓰러짐. 몬스터 3종이 순서대로 돌아간다.
- 전투 장면은 화면이 그려지는 동안에만 진행한다. 장면 상태는 DB에 저장하지 않는다. 터치를 받지 않는다.
- 그림: 64×64 원본, 투명 PNG(RGBA), `res/drawable-nodpi/`, 앱에서 정수배 확대(4배) + `FilterQuality.None`.
- 그림 파일 이름: `{직업}_base_{동작}`, `{아이템ID}_{동작}`, `monster_{이름}_{동작}`, `bg_{이름}`. 동작은 `idle`, `atk1`, `atk2`, `atk3`, 몬스터는 `idle`, `down`.
- 그림 라이선스: CC0, CC-BY, CC-BY-SA, GPL만. NC·ND·출처 불명·AI 생성 표기는 쓰지 않는다. 쓴 그림마다 `art/CREDITS.md`에 작가·제목·URL·라이선스·확인 날짜를 적는다.
- 외부 파일을 내려받기 전에는 파일 이름, 출처, 크기를 사용자에게 알리고 확인을 받는다(🧑 표시).
- 새 라이브러리는 추가하지 않는다(room-testing은 이미 있음). 파이썬 Pillow가 없으면 설치 전에 사용자에게 확인한다.
- 버전: `versionCode = 2`, `versionName = "2.0"`.
- 커밋 전 확인: `./gradlew testDebugUnitTest assembleDebug` 통과. 커밋 메시지 끝에 `Co-Authored-By: Claude Opus 5.5 <noreply@anthropic.com>`.

## Review Focus

1. 구매 버튼 연타: 같은 아이템을 빠르게 두 번 사면 한 번만 출금되고 보유 행은 하나여야 한다 → Task 3 `buyTwiceChargesOnce`.
2. 300캐시 중복: 직업 선택을 두 번 하거나(화면 재진입), 직업을 바꿨다가 다시 처음 직업을 골라도 300캐시는 한 번만 → Task 3 `bonusGrantedOnlyOnce`.
3. V1에서 올라온 DB: 기존 캐시 잔액과 기록이 그대로이고 `selectedClass`가 없어 직업 선택 화면이 떠야 한다 → Task 1 `migrate1To2KeepsV1Data`.
4. 잠금 중 상점 조작: 상점 화면을 연 채로 잠금이 시작된 뒤 누른 구매·장착·직업 변경은 거부돼야 한다 → Task 3 `actionsRejectedWhileLocked`.
5. 그림 누락: 아이템 ID에 맞는 프레임 파일이 없어도 앱이 죽지 않고 그 층만 빠져야 한다 → Task 5 `missingLayerIsSkipped`, 그리고 Task 7의 `check_sprites.py`가 누락을 0으로 막는다.

---

### Task 1: Room 2 — 새 테이블 3개와 마이그레이션

**Files:**
- Modify: `app/src/main/java/app/focuslock/data/Entities.kt`, `Daos.kt`, `AppDatabase.kt`, `Repository.kt`
- Create: `app/src/main/java/app/focuslock/data/Migrations.kt`
- Modify: `app/src/main/java/app/focuslock/platform/AppGraph.kt` (`.addMigrations(MIGRATION_1_2)`)
- Modify: `app/build.gradle.kts` (테스트 assets에 `schemas` 추가: `sourceSets { getByName("test").assets.srcDir("$projectDir/schemas") }`)
- Create: `app/schemas/app.focuslock.data.AppDatabase/2.json` (빌드가 생성, 커밋)
- Test: `app/src/test/java/app/focuslock/data/MigrationTest.kt`, `RepositoryTest.kt`에 추가

**Interfaces:**
- Produces:
  - `@Entity data class CharacterProfile(@PrimaryKey val id: Int = 1, val selectedClass: String? = null)`
  - `@Entity data class Purchase(@PrimaryKey val itemId: String, val cls: String, val purchasedAt: Long)` (컬럼 이름 `class`는 코틀린 예약어라 `cls`)
  - `@Entity(primaryKeys = ["cls", "slot"]) data class Equipped(val cls: String, val slot: String, val itemId: String)`
  - `val MIGRATION_1_2: Migration` — `CREATE TABLE`만 3개(Room이 만든 2.json의 SQL과 동일해야 한다)
  - DAO: `CharacterDao { get(): CharacterProfile?; flow(): Flow<CharacterProfile?>; put(p) }`, `PurchaseDao { add(p) /*ABORT*/; owned(cls): List<String>; ownedFlow(cls): Flow<List<String>>; has(itemId): Boolean }`, `EquippedDao { forClass(cls): List<Equipped>; forClassFlow(cls): Flow<List<Equipped>>; put(e) /*REPLACE*/; remove(cls, slot) }`, `LedgerDao`에 `countReason(reason: String): Int`
  - `Repository`에 위 DAO를 그대로 감싸는 함수: `characterProfile()`, `characterProfileFlow()`, `saveCharacterProfile(p)`, `ownedItems(cls)`, `ownedItemsFlow(cls)`, `hasItem(id)`, `addPurchase(p)`, `equipped(cls)`, `equippedFlow(cls)`, `putEquipped(e)`, `removeEquipped(cls, slot)`, `ledgerCount(reason)`

- [ ] **Step 1: 실패하는 테스트** — `MigrationTest.migrate1To2KeepsV1Data`: `MigrationTestHelper`로 v1 DB를 만들고 `CashLedger(GOAL, 100)`, `CashLedger(GOAL, 110)`, `DailyRecord("2026-12-01", …)` 행을 넣은 뒤 `runMigrationsAndValidate(…, 2, true, MIGRATION_1_2)`. 검증: `SELECT SUM(delta) FROM CashLedger` = 210, `DailyRecord` 1행, `CharacterProfile` 0행. `RepositoryTest.characterTablesRoundTrip`: 프로필 저장·읽기, 장착 REPLACE(같은 cls+slot이면 1행), `Purchase` 같은 itemId 두 번 `add`는 예외.
- [ ] **Step 2: 실행해서 실패 확인** — `./gradlew testDebugUnitTest --tests '*MigrationTest' --tests '*RepositoryTest'` → 컴파일 실패(엔티티 없음).
- [ ] **Step 3: 구현** — 위 Interfaces대로. `@Database(version = 2, entities = [… 기존 5개, CharacterProfile, Purchase, Equipped])`.
- [ ] **Step 4: 통과 확인** — 같은 명령 PASS, 전체 `./gradlew testDebugUnitTest` PASS, `app/schemas/.../2.json` 생성 확인.
- [ ] **Step 5: 커밋** — `git add app/ && git commit -m "V2 데이터: 캐릭터·보유·장착 테이블과 1→2 마이그레이션"`

### Task 2: 직업·슬롯·아이템 카탈로그

**Files:**
- Create: `app/src/main/java/app/focuslock/character/GameClass.kt`, `ItemCatalog.kt`
- Test: `app/src/test/java/app/focuslock/character/ItemCatalogTest.kt`

**Interfaces:**
- Produces:
  - `enum class GameClass(val id: String, val label: String) { WARRIOR("warrior", "전사"), ROGUE("rogue", "도적"), MAGE("mage", "법사"); companion object { fun of(id: String?): GameClass? } }`
  - `enum class Slot(val id: String, val label: String, val clearable: Boolean) { HEAD("head","머리",true), BODY("body","몸",false), WEAPON("weapon","무기",true), FEET("feet","신발",false) }`
  - `data class Item(val id: String, val cls: GameClass, val slot: Slot, val name: String, val price: Long, val basic: Boolean = false)`
  - `object ItemCatalog { val all: List<Item>; fun byId(id: String): Item?; fun forClass(cls: GameClass, slot: Slot): List<Item> /*구매 3개만, 가격순*/; fun basic(cls: GameClass, slot: Slot): Item? }`

- [ ] **Step 1: 🧑 사용자 확인 — 아이템 표** — 직업 3 × 슬롯 4 × 3개의 이름·가격 표를 사용자에게 보여 주고 확정받는다. 이름은 Task 7에서 고른 LPC 부품과 같아야 하므로, Task 7 Step 3(부품 후보 확인)과 같은 자리에서 함께 정한다. 조건: 직업별 가장 싼 무기 ≤ 300. 확정되기 전에는 이 Task를 시작하지 않는다.
- [ ] **Step 2: 실패하는 테스트** — `ItemCatalogTest`: `allIdsFollowPattern`(모든 id가 `^(warrior|rogue|mage)_(head|body|weapon|feet)_[a-z0-9]+$`이고 앞부분이 cls·slot과 일치), `threePurchasablePerClassAndSlot`(12조합 모두 `forClass().size == 3`), `basicOnlyBodyAndFeet`(`basic(cls, BODY/FEET)`는 있고 `HEAD/WEAPON`은 null, basic 가격 0), `cheapestWeaponAtMost300`, `idsUnique`, `GameClass.of("warrior") == WARRIOR`, `GameClass.of("x") == null`.
- [ ] **Step 3: 실패 확인** — `./gradlew testDebugUnitTest --tests '*ItemCatalogTest'` → FAIL(컴파일).
- [ ] **Step 4: 구현** — Step 1에서 확정한 표 그대로 `ItemCatalog.all`에 적는다.
- [ ] **Step 5: 통과 확인 후 커밋** — `git commit -m "V2 직업·슬롯·아이템 카탈로그"`

### Task 3: CharacterService — 직업 선택, 300캐시, 구매, 장착

**Files:**
- Create: `app/src/main/java/app/focuslock/character/CharacterService.kt`
- Modify: `app/src/main/java/app/focuslock/platform/AppGraph.kt` (`lateinit var character: CharacterService`, `init`에서 생성)
- Test: `app/src/test/java/app/focuslock/character/CharacterServiceTest.kt`

**Interfaces:**
- Consumes: Task 1 `Repository` 함수, Task 2 `GameClass`/`Slot`/`ItemCatalog`
- Produces:
  - `class CharacterService(repo: Repository, today: () -> String, now: () -> Long)`
  - `data class CharacterState(val cls: GameClass?, val equipped: Map<Slot, String>, val owned: Set<String>, val balance: Long)`
  - `fun state(): Flow<CharacterState>` — 선택 직업의 장착·보유(기본 복장 포함)·잔액
  - `suspend fun chooseClass(cls: GameClass): Result<Unit>` — 처음 고를 때와 바꿀 때 모두 이 함수. 그 직업의 장착 행이 없으면 기본 복장(`body`, `feet`)을 장착. `ledgerCount("V2_BONUS") == 0`이면 `CashLedger(today, 300, "V2_BONUS")` 추가. 전부 한 트랜잭션.
  - `suspend fun buy(itemId: String): Result<Unit>` — 선택 직업의 구매 아이템이고 미보유이며 잔액 ≥ 가격일 때만. 출금 + `Purchase` 한 트랜잭션. 자동 장착 없음.
  - `suspend fun equip(itemId: String): Result<Unit>` — 선택 직업 아이템이고 보유(또는 basic)일 때만, 같은 슬롯 교체.
  - `suspend fun unequip(slot: Slot): Result<Unit>` — `HEAD`/`WEAPON`은 행 삭제, `BODY`/`FEET`는 기본 복장으로 되돌림.
  - 모든 변경 함수는 `repo.lockState().active`이면 `Result.failure(IllegalStateException("잠금 중에는 바꿀 수 없어"))`.
  - 실패 메시지(반말, UI 문구 규칙): 잔액 부족 `"캐시가 모자라"`, 이미 보유 `"이미 갖고 있어"`, 다른 직업 아이템 `"지금 직업 아이템이 아니야"`, 미보유 장착 `"아직 안 산 아이템이야"`.

- [ ] **Step 1: 실패하는 테스트** (Robolectric + in-memory DB, `RepositoryTest`와 같은 준비) — `firstChoiceEquipsBasicAndGrants300`, `bonusGrantedOnlyOnce`(warrior 선택 → rogue 선택 → warrior 재선택 후 `V2_BONUS` 1행, 잔액 300), `switchKeepsEachClassEquipment`(warrior에 무기 장착 → rogue → warrior로 돌아오면 무기 그대로), `buyChargesAndRecords`(잔액 300, 가격 P 아이템 구매 → 잔액 300−P, 보유), `buyTwiceChargesOnce`(두 번째는 실패, `PURCHASE` 출금 1행), `buyFailsWhenInsufficient`, `buyRejectsOtherClassItem`, `equipRequiresOwnership`, `unequipHeadEmptiesButBodyRevertsToBasic`, `actionsRejectedWhileLocked`(`LockState(active = true)` 저장 후 `chooseClass`/`buy`/`equip`/`unequip` 모두 실패, 장부·테이블 변화 없음).
- [ ] **Step 2: 실패 확인** — `./gradlew testDebugUnitTest --tests '*CharacterServiceTest'`
- [ ] **Step 3: 구현** — 검사와 쓰기를 같은 `repo.inTransaction { }` 안에서 해서 연타·동시 호출에도 한 번만 반영되게 한다.
- [ ] **Step 4: 통과 확인 후 커밋** — `git commit -m "V2 캐릭터 서비스: 직업 선택, 300캐시, 구매, 장착"`

### Task 4: 전투 타임라인

**Files:**
- Create: `app/src/main/java/app/focuslock/character/BattleTimeline.kt`
- Test: `app/src/test/java/app/focuslock/character/BattleTimelineTest.kt`

**Interfaces:**
- Produces:
  - `enum class Pose(val suffix: String) { IDLE("idle"), ATK1("atk1"), ATK2("atk2"), ATK3("atk3") }`
  - `enum class MonsterPose(val suffix: String) { IDLE("idle"), DOWN("down") }`
  - `data class BattleFrame(val pose: Pose, val monster: Int, val monsterPose: MonsterPose)`
  - `object BattleTimeline { const val TICK_MS = 400L; const val TICKS_PER_ROUND = 7; const val MONSTERS = 3; fun frame(tick: Long): BattleFrame }` — `tick`은 0부터. 라운드 = `tick / 7`, 몬스터 = 라운드 % 3.

- [ ] **Step 1: 실패하는 테스트** — `roundShape`: tick 0..6 → `(IDLE,0,IDLE),(IDLE,0,IDLE),(ATK1,0,IDLE),(ATK2,0,IDLE),(ATK3,0,IDLE),(IDLE,0,DOWN),(IDLE,0,DOWN)`. `monstersCycle`: tick 7 → monster 1, 14 → 2, 21 → 0. `largeTickNoOverflow`: `frame(Long.MAX_VALUE)`가 예외 없음.
- [ ] **Step 2~4: 실패 확인 → 구현 → 통과**
- [ ] **Step 5: 커밋** — `git commit -m "V2 전투 타임라인"`

### Task 5: 그림 층 계산과 스프라이트 그리기

**Files:**
- Create: `app/src/main/java/app/focuslock/character/SpriteLayers.kt`
- Create: `app/src/main/java/app/focuslock/ui/Sprite.kt`
- Test: `app/src/test/java/app/focuslock/character/SpriteLayersTest.kt`

**Interfaces:**
- Consumes: Task 2 `GameClass`, `Slot`; Task 4 `Pose`, `MonsterPose`
- Produces:
  - `object SpriteLayers { val ORDER = listOf(Slot.FEET, Slot.BODY, Slot.HEAD, Slot.WEAPON); fun character(cls: GameClass, equipped: Map<Slot, String>, pose: Pose): List<String>; fun monster(index: Int, pose: MonsterPose): String; const val BACKGROUND = "bg_field" }` — `character`는 `"${cls.id}_base_${pose.suffix}"` 다음에 ORDER 순서로 장착된 슬롯만 `"${itemId}_${pose.suffix}"`. 몬스터 이름 목록 `MONSTER_NAMES: List<String>`(Task 7에서 확정, 3개).
  - `@Composable fun Sprite(names: List<String>, scale: Int = 4, modifier: Modifier = Modifier)` — 이름마다 `resources.getIdentifier(name, "drawable", packageName)`, 0이면 그 층을 건너뛰고 `Log.w` 1회. 64×`scale` dp 상자에 `Image(painterResource, filterQuality = FilterQuality.None, contentScale = ContentScale.FillBounds)`를 겹쳐 그린다.
  - `fun resolveIds(names: List<String>, lookup: (String) -> Int): List<Int>` (Sprite가 쓰는 순수 함수, 테스트 대상)

- [ ] **Step 1: 실패하는 테스트** — `baseThenSlotsInOrder`(warrior, `{WEAPON: warrior_weapon_x, FEET: warrior_feet_basic}`, ATK2 → `["warrior_base_atk2","warrior_feet_basic_atk2","warrior_weapon_x_atk2"]`), `monsterName`(index 1, DOWN → `"monster_${MONSTER_NAMES[1]}_down"`), `missingLayerIsSkipped`(`resolveIds(["a","b","c"]) { if (it=="b") 0 else 1 }` → 크기 2).
- [ ] **Step 2~4: 실패 확인 → 구현 → 통과**
- [ ] **Step 5: 커밋** — `git commit -m "V2 그림 층 계산과 스프라이트 컴포저블"`

### Task 6: 화면 — 직업 선택, 캐릭터·상점 탭, 잠금 화면 전투 장면, 그림 출처

**Files:**
- Create: `app/src/main/java/app/focuslock/ui/ClassPickScreen.kt`, `CharacterShopScreen.kt`, `BattleScene.kt`, `CreditsScreen.kt`
- Modify: `ui/MainActivity.kt` (탭 4개 `["홈","캘린더","캐릭터·상점","설정"]`, 온보딩이 끝났고 `selectedClass == null`이면 `ClassPickScreen`), `ui/LockActivity.kt` (스톱워치와 [전화][문자] 사이에 `BattleScene()`), `ui/SettingsScreen.kt` (맨 아래 "그림 출처 보기" → `CreditsScreen`), `app/build.gradle.kts` (`versionCode = 2`, `versionName = "2.0"`)
- Create: `app/src/main/res/raw/credits.txt` (Task 7이 `art/CREDITS.md`에서 만든 평문)

**Interfaces:**
- Consumes: Task 3 `AppGraph.character.state()/chooseClass/buy/equip/unequip`, Task 4 `BattleTimeline`, Task 5 `Sprite`, `SpriteLayers`

- [ ] **Step 1: `ClassPickScreen(onDone)`** — 세 직업의 `Sprite(character(cls, 기본 복장, IDLE))`를 나란히, 누르면 `chooseClass` 후 `onDone`. 문구: 제목 `"직업 골라"`, 안내 `"나중에 캐릭터 탭에서 바꿀 수 있어. 처음 고르면 300캐시 줄게"`.
- [ ] **Step 2: `CharacterShopScreen()`** — 캐릭터 정지 그림(IDLE), 직업 전환 버튼 3개, 슬롯 탭 4개, 선택 슬롯의 아이템 3개 행(이름·가격 또는 `"보유"`/`"장착 중"`), 캐시 잔액. 미보유를 누르면 `AlertDialog`(`"$name, ${price}캐시에 살래?"`, [사기]/[취소], 잔액 < 가격이면 [사기] 비활성). 보유를 누르면 장착, 장착 중인 `HEAD`/`WEAPON`을 누르면 해제, `BODY`/`FEET` 장착 중 구매품을 누르면 기본으로. 실패 메시지는 서비스 메시지 그대로 `Snackbar`. 잠금 중이면 V1 설정 화면처럼 안내 한 줄과 모든 버튼 비활성.
- [ ] **Step 3: `BattleScene()`** — `AppGraph.character.state()`를 모으고 `cls == null`이면 아무것도 그리지 않는다. 틱은 `LaunchedEffect` 안 `while (true) { withFrameMillis { … } }`로 경과 시간 기반 계산(화면이 안 그려지면 프레임이 오지 않아 멈춘다, 새 의존성 없음). 그리기: `Box`에 배경 `Sprite([BACKGROUND])`, 왼쪽 캐릭터, 오른쪽 몬스터. 터치 처리 없음.
- [ ] **Step 4: `CreditsScreen(onBack)`** — `res/raw/credits.txt`를 스크롤 텍스트로.
- [ ] **Step 5: 빌드 확인** — `./gradlew testDebugUnitTest assembleDebug` PASS. 그림이 아직 없으면 `Sprite`가 층을 건너뛰므로 빌드는 통과해야 한다.
- [ ] **Step 6: 커밋** — `git commit -m "V2 화면: 직업 선택, 캐릭터·상점, 전투 장면, 그림 출처"`

### Task 7: 그림 — LPC·몬스터 내려받기, 187장 내보내기, 검사

**Files:**
- Create: `tools/lpc_recipe.json`(직업별 기본 부품, 아이템 ID → LPC 부품 경로, 동작 → 시트 칸), `tools/compose_lpc.py`, `tools/check_sprites.py`
- Create: `art/source/`(실제로 쓰는 원본 파일만), `art/CREDITS.md`
- Create: `app/src/main/res/drawable-nodpi/*.png`(187장), `app/src/main/res/raw/credits.txt`
- Modify: `app/src/main/java/app/focuslock/character/SpriteLayers.kt`(`MONSTER_NAMES` 확정), `docs/superpowers/specs/2026-12-20-character-design.md` §3, §9.2(확정된 몬스터·배경·크기 반영)

**Interfaces:**
- `compose_lpc.py <recipe> <source_dir> <out_dir>`: 레시피의 각 (직업 기본 | 아이템) × 동작마다, LPC 시트에서 해당 칸(64×64)을 잘라 RGBA PNG로 저장. 오른쪽을 보는 줄을 쓴다(LPC 유니버설 시트: 주문 3행, 찌르기 7행, 걷기 11행, 베기 15행, 0부터. 여는 시트에서 실제로 확인). 기본값: `idle` = 걷기 0칸, 전사 `atk1..3` = 베기 1·3·5칸, 도적 = 찌르기 2·4·6칸, 법사 = 주문 2·4·6칸. 레시피에서 바꿀 수 있게 한다.
- `check_sprites.py <res_dir>`: `ItemCatalog`와 같은 목록(레시피에서 읽음)으로 기대 파일 187개를 만들고 각 파일이 있는지, 64×64인지(배경·몬스터는 레시피에 적은 크기), RGBA이고 투명 픽셀이 있는지, 이름 규칙에 맞는지 검사. 기대 밖 파일도 보고. 문제가 있으면 종료 코드 1.

- [ ] **Step 1: Pillow 확인** — `python3 -c "import PIL; print(PIL.__version__)"`. 없으면 🧑 사용자에게 설치 확인을 받는다.
- [ ] **Step 2: 🧑 LPC 원본 내려받기 확인** — LPC 생성기 저장소(`github.com/LiberatedPixelCup/Universal-LPC-Spritesheet-Character-Generator`)에서 필요한 `spritesheets/` 하위 경로만 가져온다(`git clone --filter=blob:none --sparse` 후 sparse-checkout). 실행 전에 GitHub API로 저장소 크기와 가져올 경로를 확인해 사용자에게 이름·출처·크기를 알리고 확인을 받는다. 작업 폴더 밖(`/home/kjh/wsl-home/work/lpc-source`)에 두고, 실제로 쓰는 파일만 `art/source/`로 복사한다.
- [ ] **Step 3: 🧑 부품·아이템 확정** — 직업 3개 기본 모습(머리색·구분 요소, 설계 §4), 기본 복장, 슬롯별 아이템 3개 후보를 LPC 안에서 골라 미리보기 한 장(직업별 4동작 × 후보를 격자로)을 만들어 사용자에게 보여 준다. 맨손 공격 모습도 이때 함께 확인(설계 §12). 사용자가 고른 것과 Task 2 Step 1의 이름·가격을 `tools/lpc_recipe.json`에 적는다.
- [ ] **Step 4: 🧑 몬스터·배경 소스 확정** — LPC 화풍과 맞는 CC0·CC-BY·CC-BY-SA 몬스터 후보(OpenGameArt의 LPC 호환 몬스터 등)와 배경 후보를 2~3개씩 사용자에게 보여 주고 고르게 한다. 내려받기 전에 파일 이름·출처·크기를 알리고 확인을 받는다. 고른 몬스터 이름 3개를 `MONSTER_NAMES`에 적는다.
- [ ] **Step 5: 라이선스 기록** — 쓴 원본마다 설계 §9.4의 6개 항목을 그림 페이지에서 직접 확인하고 `art/CREDITS.md` 표(파일, 작가, 제목, URL, 라이선스, 확인 날짜)에 적는다. LPC는 생성기의 `CREDITS.csv`에서 해당 부품 행을 옮긴다. 같은 내용을 평문으로 `res/raw/credits.txt`에 만든다.
- [ ] **Step 6: 실패하는 검사 먼저** — `python3 tools/check_sprites.py app/src/main/res/drawable-nodpi` → 187개 누락으로 종료 코드 1.
- [ ] **Step 7: 내보내기** — `python3 tools/compose_lpc.py tools/lpc_recipe.json art/source app/src/main/res/drawable-nodpi`, 몬스터·배경은 레시피에 적은 대로 잘라 저장.
- [ ] **Step 8: 검사 통과** — `check_sprites.py` 종료 코드 0, 문제 0.
- [ ] **Step 9: 🧑 눈으로 확인** — 직업별 기본 복장 4동작과 아이템 몇 개를 겹친 결과를 미리보기 한 장으로 사용자에게 보여 준다(기준점이 어긋나 겹친 그림이 틀어지지 않았는지).
- [ ] **Step 10: 설계 문서 갱신 후 커밋** — §3, §9.2에 확정 소스·크기 반영. `git add tools art app/src/main/res docs && git commit -m "V2 그림 187장과 출처, 내보내기·검사 도구"`

### Task 8: 전체 확인, 커밋, 푸시

**Files:** 없음(확인만)

- [ ] **Step 1: 전체 검사** — `./gradlew testDebugUnitTest assembleDebug` PASS, `python3 tools/check_sprites.py app/src/main/res/drawable-nodpi` 종료 코드 0, 문서 링크 검사(파일 위치 기준) 깨진 것 0.
- [ ] **Step 2: APK에 그림이 들어갔는지** — `unzip -l app/build/outputs/apk/debug/app-debug.apk | grep -c 'res/.*\.png'`이 187 이상.
- [ ] **Step 3: 푸시** — `git push origin character`. main에는 합치지 않는다(저장소 운영 규칙).
- [ ] **Step 4: 보고** — 사용자가 V2 뒤 에뮬레이터로 확인할 목록을 인계 메모(`docs/superpowers/notes/v2-handoff.md`)로 남긴다: 첫 실행 직업 선택과 300캐시, 구매·장착·직업 변경, 잠금 화면 전투 장면(화면 끄면 멈춤), 그림 출처 화면.
