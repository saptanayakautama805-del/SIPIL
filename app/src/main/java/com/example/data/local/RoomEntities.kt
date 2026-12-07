package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val name: String,
    val location: String,
    val buildingType: String,
    val seismicZone: String,
    val floors: Long,
    val areaSqm: Double,
    val budgetPlanIdr: Double,
    val progressPercent: Long,
    val deadlineEpochMs: Long,
    val reminderEnabled: Boolean,
    val activeDesignOption: String?,
    val syncStatus: String, // "SYNCED" or "PENDING"
    val updatedAtMs: Long
)

@Entity(tableName = "calculations")
data class CalculationEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val projectId: String,
    val calcType: String,
    val title: String,
    val sniCode: String,
    val inputSummary: String,
    val resultSummary: String,
    val safetyRatio: Double,
    val status: String,
    val estimatedCostIdr: Double,
    val syncStatus: String,
    val updatedAtMs: Long
)

@Entity(tableName = "materials")
data class MaterialEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val code: String,
    val name: String,
    val category: String,
    val unit: String,
    val unitPriceIdr: Double,
    val region: String,
    val sniSpec: String,
    val carbonKgPerUnit: Double,
    val syncStatus: String,
    val updatedAtMs: Long
)

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val projectId: String,
    val title: String,
    val txType: String,
    val category: String,
    val amountIdr: Double,
    val dateEpochMs: Long,
    val notes: String?,
    val syncStatus: String,
    val updatedAtMs: Long
)

@Entity(tableName = "floor_designs")
data class FloorDesignEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val projectId: String,
    val designName: String,
    val structuralSystem: String,
    val columnGrid: String,
    val beamDimension: String,
    val estimatedCostIdr: Double,
    val durationWeeks: Long,
    val greenScore: Long,
    val selected: Boolean,
    val summary: String,
    val syncStatus: String,
    val updatedAtMs: Long
)
