package app.focuslock.platform

import app.focuslock.lock.LockEnforcer

object LockFlag {
    @Volatile var active: Boolean = false
}

class FlagEnforcer : LockEnforcer {
    override fun onLockStarted() { LockFlag.active = true }
    override fun onLockEnded() { LockFlag.active = false }
}
