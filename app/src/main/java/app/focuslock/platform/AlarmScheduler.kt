package app.focuslock.platform

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import app.focuslock.lock.Scheduler

class AlarmScheduler(private val context: Context) : Scheduler {
    private val am = context.getSystemService(AlarmManager::class.java)

    private fun pending() = PendingIntent.getBroadcast(
        context, 0, Intent(context, EndAlarmReceiver::class.java),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )

    override fun scheduleEnd(atEpochMs: Long) {
        // 정확한 알람 권한이 없으면 부정확 알람으로 — 서비스의 30초 tick이 안전망.
        if (am.canScheduleExactAlarms()) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atEpochMs, pending())
        else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, atEpochMs, pending())
    }

    override fun cancelEnd() = am.cancel(pending())
}
