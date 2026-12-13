package com.stuckpipe.pro.data.local

import androidx.room.Database
import androidx.room.RoomDatabase

@Database(
    entities = [
        WellCaseEntity::class,
        TubularCatalogEntity::class,
        BhaTemplateEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class StuckPipeDatabase : RoomDatabase() {
    abstract fun wellCaseDao(): WellCaseDao
    abstract fun tubularCatalogDao(): TubularCatalogDao
    abstract fun bhaTemplateDao(): BhaTemplateDao
}
