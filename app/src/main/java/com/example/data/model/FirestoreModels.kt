package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class CivilProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val location: String = "",
    val buildingType: String = "RESIDENTIAL",
    val seismicZone: String = "KDS_D",
    val floors: Long = 1L,
    val areaSqm: Double = 100.0,
    val budgetPlanIdr: Double = 0.0,
    val progressPercent: Long = 0L,
    val deadlineEpochMs: Long = System.currentTimeMillis(),
    val reminderEnabled: Boolean = true,
    val activeDesignOption: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to uid,
            "name" to name.take(120),
            "location" to location.take(120),
            "buildingType" to buildingType,
            "seismicZone" to seismicZone,
            "floors" to floors,
            "areaSqm" to areaSqm,
            "budgetPlanIdr" to budgetPlanIdr,
            "progressPercent" to progressPercent.coerceIn(0L, 100L),
            "deadlineEpochMs" to deadlineEpochMs,
            "reminderEnabled" to reminderEnabled,
            "activeDesignOption" to activeDesignOption?.take(120),
            "createdAt" to (createdAt ?: FieldValue.serverTimestamp()),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class StructuralCalculation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val calcType: String = "CONCRETE_BEAM",
    val title: String = "",
    val sniCode: String = "SNI 2847:2019",
    val inputSummary: String = "",
    val resultSummary: String = "",
    val safetyRatio: Double = 0.0,
    val status: String = "AMAN",
    val estimatedCostIdr: Double = 0.0,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "projectId" to projectId.ifBlank { "general" },
        "calcType" to calcType,
        "title" to title.take(120),
        "sniCode" to sniCode.take(60),
        "inputSummary" to inputSummary.take(600),
        "resultSummary" to resultSummary.take(600),
        "safetyRatio" to safetyRatio.coerceIn(0.0, 100.0),
        "status" to status,
        "estimatedCostIdr" to estimatedCostIdr.coerceAtLeast(0.0),
        "createdAt" to (createdAt ?: FieldValue.serverTimestamp()),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class MaterialItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val code: String = "",
    val name: String = "",
    val category: String = "BETON",
    val unit: String = "m3",
    val unitPriceIdr: Double = 0.0,
    val region: String = "Nasional",
    val sniSpec: String = "SNI 2847:2019",
    val carbonKgPerUnit: Double = 0.0,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "code" to code.take(40),
        "name" to name.take(120),
        "category" to category,
        "unit" to unit.take(20),
        "unitPriceIdr" to unitPriceIdr.coerceAtLeast(0.0),
        "region" to region.take(60),
        "sniSpec" to sniSpec.take(80),
        "carbonKgPerUnit" to carbonKgPerUnit.coerceAtLeast(0.0),
        "createdAt" to (createdAt ?: FieldValue.serverTimestamp()),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class FinancialTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val title: String = "",
    val txType: String = "EXPENSE",
    val category: String = "MATERIAL",
    val amountIdr: Double = 0.0,
    val dateEpochMs: Long = System.currentTimeMillis(),
    val notes: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to uid,
            "projectId" to projectId.ifBlank { "general" },
            "title" to title.take(120),
            "txType" to txType,
            "category" to category,
            "amountIdr" to amountIdr.coerceAtLeast(0.0),
            "dateEpochMs" to dateEpochMs,
            "notes" to notes?.take(300),
            "createdAt" to (createdAt ?: FieldValue.serverTimestamp()),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class FloorDesignOption(
    @DocumentId val id: String = "",
    val userId: String = "",
    val projectId: String = "",
    val designName: String = "",
    val structuralSystem: String = "",
    val columnGrid: String = "",
    val beamDimension: String = "",
    val estimatedCostIdr: Double = 0.0,
    val durationWeeks: Long = 12L,
    val greenScore: Long = 75L,
    val selected: Boolean = false,
    val summary: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "projectId" to projectId.ifBlank { "general" },
        "designName" to designName.take(120),
        "structuralSystem" to structuralSystem.take(120),
        "columnGrid" to columnGrid.take(120),
        "beamDimension" to beamDimension.take(80),
        "estimatedCostIdr" to estimatedCostIdr.coerceAtLeast(0.0),
        "durationWeeks" to durationWeeks.coerceIn(1L, 520L),
        "greenScore" to greenScore.coerceIn(0L, 100L),
        "selected" to selected,
        "summary" to summary.take(600),
        "createdAt" to (createdAt ?: FieldValue.serverTimestamp()),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}
