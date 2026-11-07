package com.rafaelpaula.beamdocs.documents.data.local

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Version 34 -> 35 (maintainability plan, BK0a): adds `documents.typeSource`, and nothing else.
 *
 * Every existing row becomes `AUTO` through the column default: schema 34 cannot tell a manual
 * type from an analysis result, so its provenance is unknown, and unknown is `AUTO` (DQ10).
 * `analysisType` and `category` keep their values. `ADD COLUMN` rebuilds no table.
 */
internal object Migration34To35 : Migration(34, 35) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `documents` ADD COLUMN `typeSource` TEXT NOT NULL DEFAULT 'AUTO'")
    }
}
