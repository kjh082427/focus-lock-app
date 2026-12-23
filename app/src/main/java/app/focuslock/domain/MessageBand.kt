package app.focuslock.domain

private const val MIN = 60_000L
private const val HOUR = 60 * MIN

/** 결과 메시지 구간 1~6. 구간은 하한 포함. */
fun bandOf(focusedMs: Long): Int = when {
    focusedMs < 10 * MIN -> 1
    focusedMs < 30 * MIN -> 2
    focusedMs < HOUR -> 3
    focusedMs < 2 * HOUR -> 4
    focusedMs < 3 * HOUR -> 5
    else -> 6
}

/** 문구는 사용자가 직접 쓴 것이므로 수정 금지. */
fun messageFor(focusedMs: Long): String = when (bandOf(focusedMs)) {
    1 -> "뭐해? 폰 부셔줘?"
    2 -> "이럴거면 걍 앱 삭제해라"
    3 -> "진짜 안되겠다. 니 복지관 육교로 올라오셈 걍"
    4 -> "애매하다 걍"
    5 -> "특별히 오늘 브롤 허락해줄게"
    else -> "집중력 거의 노찬우 급이네"
}
