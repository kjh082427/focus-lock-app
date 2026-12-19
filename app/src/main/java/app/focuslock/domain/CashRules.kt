package app.focuslock.domain

/** 연속 1~5일차 100,110,130,160,200, 이후 200 + 50*(n-5). */
fun cashForStreakDay(day: Int): Int = when {
    day <= 1 -> 100
    day == 2 -> 110
    day == 3 -> 130
    day == 4 -> 160
    else -> 200 + 50 * (day - 5)
}
