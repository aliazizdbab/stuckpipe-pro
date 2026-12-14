package com.stuckpipe.pro.data.repository

import com.stuckpipe.pro.data.local.ApiCatalogSeed
import com.stuckpipe.pro.data.local.BhaTemplateDao
import com.stuckpipe.pro.data.local.BhaTemplateEntity
import com.stuckpipe.pro.data.local.TubularCatalogDao
import com.stuckpipe.pro.data.local.TubularCatalogEntity
import com.stuckpipe.pro.data.local.WellCaseDao
import com.stuckpipe.pro.data.local.WellCaseEntity
import com.stuckpipe.pro.domain.model.BhaTemplate
import com.stuckpipe.pro.domain.model.TubularSpec
import com.stuckpipe.pro.domain.model.WellCaseState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class FullBackupBundle(
    val schemaVersion: Int = 1,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val wellCases: List<WellCaseState>,
    val tubularCatalog: List<TubularSpec>,
    val bhaTemplates: List<BhaTemplate>
)

@Singleton
class StuckPipeRepository @Inject constructor(
    private val wellCaseDao: WellCaseDao,
    private val tubularDao: TubularCatalogDao,
    private val bhaTemplateDao: BhaTemplateDao
) {
    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = true
        encodeDefaults = true
    }

    suspend fun ensureSeeded() {
        // Non-destructive catalog upgrade: insert any newly added API seed items while preserving custom user items
        val existingTubularIds = tubularDao.getAllOnce().map { it.id }.toSet()
        val missingTubulars = ApiCatalogSeed.defaultTubularCatalog()
            .filter { it.id !in existingTubularIds }
        if (missingTubulars.isNotEmpty()) {
            tubularDao.upsertAll(missingTubulars.map { it.toEntity() })
        }

        val existingTplIds = bhaTemplateDao.getAllOnce().map { it.id }.toSet()
        val missingTemplates = ApiCatalogSeed.defaultBhaTemplates()
            .filter { it.id !in existingTplIds }
        if (missingTemplates.isNotEmpty()) {
            bhaTemplateDao.upsertAll(missingTemplates.map { it.toEntity() })
        }

        if (wellCaseDao.count() == 0) {
            val cases = ApiCatalogSeed.defaultWellCases()
            wellCaseDao.upsertAll(cases.map { it.toEntity() })
        }
    }

    fun observeWellCases(): Flow<List<WellCaseState>> =
        wellCaseDao.observeAll().map { list ->
            list.mapNotNull { runCatching { json.decodeFromString<WellCaseState>(it.payloadJson) }.getOrNull() }
        }

    fun observeTubularCatalog(): Flow<List<TubularSpec>> =
        tubularDao.observeAll().map { list ->
            list.mapNotNull { runCatching { json.decodeFromString<TubularSpec>(it.payloadJson) }.getOrNull() }
        }

    fun observeBhaTemplates(): Flow<List<BhaTemplate>> =
        bhaTemplateDao.observeAll().map { list ->
            list.mapNotNull { runCatching { json.decodeFromString<BhaTemplate>(it.payloadJson) }.getOrNull() }
        }

    suspend fun saveWellCase(wellCase: WellCaseState) {
        val updated = wellCase.copy(lastModifiedMillis = System.currentTimeMillis())
        wellCaseDao.upsert(updated.toEntity())
    }

    suspend fun deleteWellCase(id: String) {
        wellCaseDao.deleteById(id)
    }

    suspend fun saveTubular(spec: TubularSpec) {
        tubularDao.upsert(spec.toEntity())
    }

    suspend fun deleteTubular(id: String) {
        tubularDao.deleteById(id)
    }

    suspend fun saveBhaTemplate(template: BhaTemplate) {
        bhaTemplateDao.upsert(template.toEntity())
    }

    suspend fun deleteBhaTemplate(id: String) {
        bhaTemplateDao.deleteById(id)
    }

    suspend fun exportBackupJson(): String {
        val cases = wellCaseDao.getAllOnce().mapNotNull {
            runCatching { json.decodeFromString<WellCaseState>(it.payloadJson) }.getOrNull()
        }
        val tubulars = tubularDao.getAllOnce().mapNotNull {
            runCatching { json.decodeFromString<TubularSpec>(it.payloadJson) }.getOrNull()
        }
        val templates = bhaTemplateDao.getAllOnce().mapNotNull {
            runCatching { json.decodeFromString<BhaTemplate>(it.payloadJson) }.getOrNull()
        }
        val bundle = FullBackupBundle(
            wellCases = cases,
            tubularCatalog = tubulars,
            bhaTemplates = templates
        )
        return json.encodeToString(bundle)
    }

    suspend fun importBackupJson(rawJson: String): Result<Int> = runCatching {
        val bundle = json.decodeFromString<FullBackupBundle>(rawJson)
        if (bundle.tubularCatalog.isNotEmpty()) {
            tubularDao.upsertAll(bundle.tubularCatalog.map { it.toEntity() })
        }
        if (bundle.bhaTemplates.isNotEmpty()) {
            bhaTemplateDao.upsertAll(bundle.bhaTemplates.map { it.toEntity() })
        }
        if (bundle.wellCases.isNotEmpty()) {
            wellCaseDao.upsertAll(bundle.wellCases.map { it.toEntity() })
        }
        bundle.wellCases.size + bundle.tubularCatalog.size + bundle.bhaTemplates.size
    }

    private fun WellCaseState.toEntity() = WellCaseEntity(
        id = id,
        name = name,
        description = description,
        payloadJson = json.encodeToString(this),
        lastModifiedMillis = lastModifiedMillis
    )

    private fun TubularSpec.toEntity() = TubularCatalogEntity(
        id = id,
        category = category.name,
        name = name,
        sizeLabel = sizeLabel,
        grade = grade,
        isCustom = isCustom,
        payloadJson = json.encodeToString(this)
    )

    private fun BhaTemplate.toEntity() = BhaTemplateEntity(
        id = id,
        name = name,
        description = description,
        payloadJson = json.encodeToString(this)
    )
}
