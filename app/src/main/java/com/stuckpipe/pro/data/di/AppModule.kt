package com.stuckpipe.pro.data.di

import android.content.Context
import androidx.room.Room
import com.stuckpipe.pro.data.local.BhaTemplateDao
import com.stuckpipe.pro.data.local.StuckPipeDatabase
import com.stuckpipe.pro.data.local.TubularCatalogDao
import com.stuckpipe.pro.data.local.WellCaseDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): StuckPipeDatabase =
        Room.databaseBuilder(
            context,
            StuckPipeDatabase::class.java,
            "stuckpipe_pro_v1.db"
        ).fallbackToDestructiveMigration(true).build()

    @Provides
    fun provideWellCaseDao(db: StuckPipeDatabase): WellCaseDao = db.wellCaseDao()

    @Provides
    fun provideTubularCatalogDao(db: StuckPipeDatabase): TubularCatalogDao = db.tubularCatalogDao()

    @Provides
    fun provideBhaTemplateDao(db: StuckPipeDatabase): BhaTemplateDao = db.bhaTemplateDao()
}
