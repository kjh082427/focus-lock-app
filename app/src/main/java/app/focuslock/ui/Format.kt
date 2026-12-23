package app.focuslock.ui

/** "H시간 M분" */
fun formatHm(ms: Long): String = "${ms / 3_600_000}시간 ${ms / 60_000 % 60}분"

/** 캘린더용 "H:MM" */
fun formatClock(ms: Long): String = "${ms / 3_600_000}:${"%02d".format(ms / 60_000 % 60)}"

