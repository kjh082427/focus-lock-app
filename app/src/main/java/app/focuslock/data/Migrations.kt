package app.focuslock.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/** V1 → V2: 테이블 추가만. SQL은 schemas/…/2.json 의 createSql과 같다. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `CharacterProfile` (`id` INTEGER NOT NULL, `selectedClass` TEXT, `gender` TEXT, PRIMARY KEY(`id`))")
        db.execSQL("CREATE TABLE IF NOT EXISTS `Purchase` (`itemId` TEXT NOT NULL, `cls` TEXT NOT NULL, `purchasedAt` INTEGER NOT NULL, PRIMARY KEY(`itemId`))")
        db.execSQL("CREATE TABLE IF NOT EXISTS `Equipped` (`cls` TEXT NOT NULL, `slot` TEXT NOT NULL, `itemId` TEXT NOT NULL, PRIMARY KEY(`cls`, `slot`))")
    }
}
