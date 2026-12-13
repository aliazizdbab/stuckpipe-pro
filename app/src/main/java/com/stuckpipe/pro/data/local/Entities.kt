package com.stuckpipe.pro.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "well_cases")
data class WellCaseEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val payloadJson: String,
    val lastModifiedMillis: Long
)

@Entity(tableName = "tubular_catalog")
data class TubularCatalogEntity(
    @PrimaryKey val id: String,
    val category: String,
    val name: String,
    val sizeLabel: String,
    val grade: String,
    val isCustom: Boolean,
    val payloadJson: String
)

@Entity(tableName = "bha_templates")
data class BhaTemplateEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val payloadJson: String
)
