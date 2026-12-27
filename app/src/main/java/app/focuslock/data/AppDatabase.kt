package app.focuslock.data

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [LockState::class, FocusSession::class, DailyRecord::class, Settings::class, CashLedger::class,
        CharacterProfile::class, Purchase::class, Equipped::class,
        Placement::class, ModeState::class],
    version = 3,
    exportSchema = true,
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun lockState(): LockStateDao
    abstract fun settings(): SettingsDao
    abstract fun sessions(): SessionDao
    abstract fun daily(): DailyDao
    abstract fun ledger(): LedgerDao
    abstract fun character(): CharacterDao
    abstract fun purchases(): PurchaseDao
    abstract fun equipped(): EquippedDao
    abstract fun scene(): SceneDao
}
