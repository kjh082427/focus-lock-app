package app.focuslock.data

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class MigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        AppDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory(),
    )

    @Test fun migrate1To2KeepsV1Data() {
        helper.createDatabase("mig.db", 1).apply {
            execSQL("INSERT INTO CashLedger (date, delta, reason) VALUES ('2026-12-01', 100, 'GOAL')")
            execSQL("INSERT INTO CashLedger (date, delta, reason) VALUES ('2026-12-02', 110, 'GOAL')")
            execSQL("INSERT INTO DailyRecord (date, totalMs, goalMs, starAwarded, cashAwarded, streakDay) VALUES ('2026-12-01', 1, 1, 0, 100, 1)")
            close()
        }
        val db = helper.runMigrationsAndValidate("mig.db", 2, true, MIGRATION_1_2)
        fun one(sql: String) = db.query(sql).use { it.moveToFirst(); it.getLong(0) }
        assertEquals(210L, one("SELECT SUM(delta) FROM CashLedger"))
        assertEquals(1L, one("SELECT COUNT(*) FROM DailyRecord"))
        assertEquals(0L, one("SELECT COUNT(*) FROM CharacterProfile"))
    }

    @Test fun migrate2To3KeepsPurchasesAndLock() {
        helper.createDatabase("mig3.db", 2).apply {
            execSQL("INSERT INTO CashLedger (date, delta, reason) VALUES ('2026-12-20', 300, 'V2_BONUS')")
            execSQL("INSERT INTO Purchase (itemId, cls, purchasedAt) VALUES ('warrior_weapon_ironsword', 'warrior', 1)")
            execSQL("INSERT INTO Equipped (cls, slot, itemId) VALUES ('warrior', 'weapon', 'warrior_weapon_ironsword')")
            execSQL("INSERT INTO LockState (id, active, mode, startedAt, notifOn, focusedMs, lastElapsed, lastBootCount) VALUES (1, 1, 'UNLIMITED', 5, 1, 777, 0, 0)")
            close()
        }
        val db = helper.runMigrationsAndValidate("mig3.db", 3, true, MIGRATION_2_3)
        fun one(sql: String) = db.query(sql).use { it.moveToFirst(); it.getLong(0) }
        assertEquals(300L, one("SELECT SUM(delta) FROM CashLedger")); assertEquals(1L, one("SELECT COUNT(*) FROM Purchase")); assertEquals(1L, one("SELECT COUNT(*) FROM Equipped"))
        assertEquals(777L, one("SELECT focusedMs FROM LockState")); assertEquals(0L, one("SELECT allowedMs FROM LockState")); assertEquals(0L, one("SELECT COUNT(*) FROM ModeState"))
    }
}
