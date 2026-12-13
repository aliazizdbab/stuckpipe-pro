package com.stuckpipe.pro.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface WellCaseDao {
    @Query("SELECT * FROM well_cases ORDER BY lastModifiedMillis DESC")
    fun observeAll(): Flow<List<WellCaseEntity>>

    @Query("SELECT * FROM well_cases ORDER BY lastModifiedMillis DESC")
    suspend fun getAllOnce(): List<WellCaseEntity>

    @Query("SELECT COUNT(*) FROM well_cases")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: WellCaseEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<WellCaseEntity>)

    @Query("DELETE FROM well_cases WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface TubularCatalogDao {
    @Query("SELECT * FROM tubular_catalog ORDER BY category ASC, name ASC")
    fun observeAll(): Flow<List<TubularCatalogEntity>>

    @Query("SELECT * FROM tubular_catalog ORDER BY category ASC, name ASC")
    suspend fun getAllOnce(): List<TubularCatalogEntity>

    @Query("SELECT COUNT(*) FROM tubular_catalog")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: TubularCatalogEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<TubularCatalogEntity>)

    @Query("DELETE FROM tubular_catalog WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface BhaTemplateDao {
    @Query("SELECT * FROM bha_templates ORDER BY name ASC")
    fun observeAll(): Flow<List<BhaTemplateEntity>>

    @Query("SELECT * FROM bha_templates ORDER BY name ASC")
    suspend fun getAllOnce(): List<BhaTemplateEntity>

    @Query("SELECT COUNT(*) FROM bha_templates")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: BhaTemplateEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<BhaTemplateEntity>)

    @Query("DELETE FROM bha_templates WHERE id = :id")
    suspend fun deleteById(id: String)
}
