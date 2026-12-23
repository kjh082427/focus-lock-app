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
}
