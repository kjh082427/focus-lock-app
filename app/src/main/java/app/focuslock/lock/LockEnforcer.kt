package app.focuslock.lock

interface LockEnforcer {
    fun onLockStarted()
    fun onLockEnded()
}
