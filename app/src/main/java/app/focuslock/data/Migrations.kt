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

/** 2.1 → 2.2: 열 하나와 테이블 두 개 추가. SQL은 schemas/…/3.json 과 같다. */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `LockState` ADD COLUMN `allowedMs` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("CREATE TABLE IF NOT EXISTS `Placement` (`itemId` TEXT NOT NULL, `x` REAL NOT NULL, `y` REAL NOT NULL, PRIMARY KEY(`itemId`))")
        db.execSQL("CREATE TABLE IF NOT EXISTS `ModeState` (`id` INTEGER NOT NULL, `mode` TEXT NOT NULL, `villageMs` INTEGER NOT NULL, PRIMARY KEY(`id`))")
    }
}
