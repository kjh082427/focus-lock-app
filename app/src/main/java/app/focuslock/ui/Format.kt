package app.focuslock.ui

/** "1시간 30분" */
fun formatHm(ms: Long): String = "${ms / 3_600_000}시간 ${ms / 60_000 % 60}분"

/** 스톱워치 "01:23:45" */
fun formatStopwatch(ms: Long): String = "%02d:%02d:%02d".format(ms / 3_600_000, ms / 60_000 % 60, ms / 1000 % 60)

/** 누적 시간 "2:10:35" */
fun formatTotal(ms: Long): String = "%d:%02d:%02d".format(ms / 3_600_000, ms / 60_000 % 60, ms / 1000 % 60)

/** 목표 "3:00" */
fun formatClock(ms: Long): String = "%d:%02d".format(ms / 3_600_000, ms / 60_000 % 60)
