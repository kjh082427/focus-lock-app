package app.focuslock.lock

interface NotificationPolicy {
    /** 정책을 걸고, 걸기 전 상태를 직렬화해 돌려준다. */
    fun apply(notifOn: Boolean): String
    fun restore(prev: String?)
}

interface Scheduler {
    fun scheduleEnd(atEpochMs: Long)
    fun cancelEnd()
}
