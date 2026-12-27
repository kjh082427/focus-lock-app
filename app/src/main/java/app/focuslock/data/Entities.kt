package app.focuslock.data

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

enum class LockMode { TIMED, UNLIMITED }
enum class EndReason { TIMEOUT, PIN }

/** 단일 행(id = 1). 날짜는 ISO 문자열(yyyy-MM-dd). */
@Entity
data class LockState(
    @PrimaryKey val id: Int = 1,
    val active: Boolean = false,
    val mode: LockMode = LockMode.UNLIMITED,
    val startedAt: Long = 0,
    val endAt: Long? = null,
    val notifOn: Boolean = true,
    val focusedMs: Long = 0,
    val lastElapsed: Long = 0,
    val lastBootCount: Int = 0,
    val prevDnd: String? = null,
    /** 허용 앱이 화면에 떠 있던 시간. focusedMs에 이미 포함돼 있고, 결과 화면에 따로 보여 주기만 한다. */
    @ColumnInfo(defaultValue = "0") val allowedMs: Long = 0,
)

@Entity
data class FocusSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startDate: String,
    val startedAt: Long,
    val endedAt: Long,
    val focusedMs: Long,
    val endReason: EndReason,
)

@Entity
data class DailyRecord(
    @PrimaryKey val date: String,
    val totalMs: Long,
    val goalMs: Long,
    val starAwarded: Boolean = false,
    val cashAwarded: Long = 0,
    val streakDay: Int = 0,
)

/** 단일 행(id = 1). */
@Entity
data class Settings(
    @PrimaryKey val id: Int = 1,
    val pinHash: String? = null,
    val pinSalt: String? = null,
    // 기본 목표 2시간은 임시값 — 사용자 확인 필요(Task 12 설정 화면 승인 때 묻는다).
    val dailyGoalMs: Long = 2 * 60 * 60 * 1000L,
    val goalChangedDate: String? = null,
)

/** 캐시 잔액 = delta 합계. 목표 보상 reason은 "GOAL". */
@Entity
data class CashLedger(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val delta: Long,
    val reason: String,
)

/** 단일 행(id = 1). selectedClass: warrior / rogue / mage, gender: male / female, 아직 안 골랐으면 null. */
@Entity
data class CharacterProfile(
    @PrimaryKey val id: Int = 1,
    val selectedClass: String? = null,
    val gender: String? = null,
)

/** 산 아이템. cls = 직업(class는 예약어) 또는 화면 모드(cat / snow). */
@Entity
data class Purchase(
    @PrimaryKey val itemId: String,
    val cls: String,
    val purchasedAt: Long,
)

/** 직업·모드별 슬롯에 고른 아이템. 비운 슬롯은 행이 없다. */
@Entity(primaryKeys = ["cls", "slot"])
data class Equipped(
    val cls: String,
    val slot: String,
    val itemId: String,
)

/** 고양이 방에 놓은 가구. 좌표는 장면 좌표(412×300)의 바닥 닿는 점. 행이 없으면 보관함에 있다. */
@Entity
data class Placement(
    @PrimaryKey val itemId: String,
    val x: Float,
    val y: Float,
)

/** 단일 행(id = 1). mode: rpg / cat / snow. villageMs: 눈사람 마을 모드로 집중한 누적 시간. */
@Entity
data class ModeState(
    @PrimaryKey val id: Int = 1,
    val mode: String = "rpg",
    val villageMs: Long = 0,
)
