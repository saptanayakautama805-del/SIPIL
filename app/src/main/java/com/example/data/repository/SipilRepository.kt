package com.example.data.repository

import android.content.Context
import com.example.core.ConnectivityMonitor
import com.example.data.local.AppDao
import com.example.data.local.CalculationEntity
import com.example.data.local.FloorDesignEntity
import com.example.data.local.MaterialEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.TransactionEntity
import com.example.data.model.CivilProject
import com.example.data.model.FinancialTransaction
import com.example.data.model.FloorDesignOption
import com.example.data.model.IndonesianEngineeringStandards
import com.example.data.model.MaterialItem
import com.example.data.model.StructuralCalculation
import com.example.data.remote.CloudSyncRepository
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class SipilRepository(
    private val dao: AppDao,
    private val cloud: CloudSyncRepository,
    val connectivity: ConnectivityMonitor
) {
    constructor(context: Context, dao: AppDao, connectivity: ConnectivityMonitor) : this(
        dao = dao,
        cloud = CloudSyncRepository(context),
        connectivity = connectivity
    )

    fun observeProjects(userId: String): Flow<List<ProjectEntity>> = dao.observeProjects(userId)
    fun observeCalculations(userId: String): Flow<List<CalculationEntity>> = dao.observeCalculations(userId)
    fun observeMaterials(userId: String): Flow<List<MaterialEntity>> = dao.observeMaterials(userId)
    fun observeTransactions(userId: String): Flow<List<TransactionEntity>> = dao.observeTransactions(userId)
    fun observeFloorDesigns(userId: String): Flow<List<FloorDesignEntity>> = dao.observeFloorDesigns(userId)

    private fun canCloudSync(): Boolean = cloud.isConfigured && connectivity.isSyncAllowed()

    fun observeCloudProjects(userId: String) = cloud.observeProjects(userId)
    fun observeCloudCalculations(userId: String) = cloud.observeCalculations(userId)
    fun observeCloudMaterials(userId: String) = cloud.observeMaterials(userId)
    fun observeCloudTransactions(userId: String) = cloud.observeTransactions(userId)
    fun observeCloudFloorDesigns(userId: String) = cloud.observeFloorDesigns(userId)

    suspend fun ensureDefaultMaterialsSeeded(userId: String) {
        if (dao.countMaterials(userId) > 0) return
        val now = System.currentTimeMillis()
        val seeded = IndonesianEngineeringStandards.defaultMaterialsCatalog.mapIndexed { idx, entry ->
            val code = entry.first
            val name = entry.second
            val category = entry.third.first
            val unit = entry.third.second
            val price = entry.third.third.first
            val carbon = entry.third.third.second
            MaterialEntity(
                id = "mat_seed_$idx",
                userId = userId,
                code = code,
                name = name,
                category = category,
                unit = unit,
                unitPriceIdr = price,
                region = "DKI Jakarta / Nasional",
                sniSpec = when (category) {
                    "BETON" -> "SNI 2847:2019"
                    "BAJA" -> "SNI 1729:2020"
                    "TULANGAN" -> "SNI 2052:2017"
                    else -> "Permen PUPR 8/2023"
                },
                carbonKgPerUnit = carbon,
                syncStatus = "PENDING",
                updatedAtMs = now
            )
        }
        dao.upsertMaterials(seeded)
        if (canCloudSync()) {
            seeded.forEach { entity ->
                val res = cloud.upsertMaterial(entity.toRemote())
                if (res.isSuccess) {
                    dao.upsertMaterial(entity.copy(syncStatus = "SYNCED"))
                }
            }
        }
    }

    suspend fun saveProject(entity: ProjectEntity): Result<Unit> {
        val pending = entity.copy(
            id = entity.id.ifBlank { "proj_${UUID.randomUUID().toString().take(12)}" },
            syncStatus = "PENDING",
            updatedAtMs = System.currentTimeMillis()
        )
        dao.upsertProject(pending)
        if (!canCloudSync()) return Result.success(Unit)
        val cloudRes = cloud.upsertProject(pending.toRemote())
        if (cloudRes.isSuccess) {
            dao.upsertProject(pending.copy(syncStatus = "SYNCED"))
        }
        return cloudRes
    }

    suspend fun deleteProject(userId: String, projectId: String): Result<Unit> {
        dao.deleteProject(projectId, userId)
        if (!canCloudSync()) return Result.success(Unit)
        return cloud.deleteDocument("projects", projectId)
    }

    suspend fun saveCalculation(entity: CalculationEntity): Result<Unit> {
        val pending = entity.copy(
            id = entity.id.ifBlank { "calc_${UUID.randomUUID().toString().take(12)}" },
            syncStatus = "PENDING",
            updatedAtMs = System.currentTimeMillis()
        )
        dao.upsertCalculation(pending)
        if (!canCloudSync()) return Result.success(Unit)
        val cloudRes = cloud.upsertCalculation(pending.toRemote())
        if (cloudRes.isSuccess) {
            dao.upsertCalculation(pending.copy(syncStatus = "SYNCED"))
        }
        return cloudRes
    }

    suspend fun deleteCalculation(userId: String, calcId: String): Result<Unit> {
        dao.deleteCalculation(calcId, userId)
        if (!canCloudSync()) return Result.success(Unit)
        return cloud.deleteDocument("calculations", calcId)
    }

    suspend fun saveMaterial(entity: MaterialEntity): Result<Unit> {
        val pending = entity.copy(
            id = entity.id.ifBlank { "mat_${UUID.randomUUID().toString().take(12)}" },
            syncStatus = "PENDING",
            updatedAtMs = System.currentTimeMillis()
        )
        dao.upsertMaterial(pending)
        if (!canCloudSync()) return Result.success(Unit)
        val cloudRes = cloud.upsertMaterial(pending.toRemote())
        if (cloudRes.isSuccess) {
            dao.upsertMaterial(pending.copy(syncStatus = "SYNCED"))
        }
        return cloudRes
    }

    suspend fun applyRegionalPriceIndexUpdate(userId: String, regionLabel: String, multiplier: Double): Result<Int> {
        var updatedCount = 0
        val current = dao.getPendingMaterials(userId) // Also fetch all via snapshot in ViewModel; helper updates passed list
        return Result.success(updatedCount)
    }

    suspend fun updateMaterialsBatch(materials: List<MaterialEntity>): Result<Unit> {
        val now = System.currentTimeMillis()
        val updated = materials.map { it.copy(syncStatus = "PENDING", updatedAtMs = now) }
        dao.upsertMaterials(updated)
        if (!canCloudSync()) return Result.success(Unit)
        var lastError: Throwable? = null
        updated.forEach { entity ->
            val res = cloud.upsertMaterial(entity.toRemote())
            if (res.isSuccess) {
                dao.upsertMaterial(entity.copy(syncStatus = "SYNCED"))
            } else {
                lastError = res.exceptionOrNull()
            }
        }
        val err = lastError
        return if (err == null) Result.success(Unit) else Result.failure(err)
    }

    suspend fun saveTransaction(entity: TransactionEntity): Result<Unit> {
        val pending = entity.copy(
            id = entity.id.ifBlank { "tx_${UUID.randomUUID().toString().take(12)}" },
            syncStatus = "PENDING",
            updatedAtMs = System.currentTimeMillis()
        )
        dao.upsertTransaction(pending)
        if (!canCloudSync()) return Result.success(Unit)
        val cloudRes = cloud.upsertTransaction(pending.toRemote())
        if (cloudRes.isSuccess) {
            dao.upsertTransaction(pending.copy(syncStatus = "SYNCED"))
        }
        return cloudRes
    }

    suspend fun deleteTransaction(userId: String, txId: String): Result<Unit> {
        dao.deleteTransaction(txId, userId)
        if (!canCloudSync()) return Result.success(Unit)
        return cloud.deleteDocument("transactions", txId)
    }

    suspend fun saveFloorDesigns(designs: List<FloorDesignEntity>): Result<Unit> {
        val now = System.currentTimeMillis()
        val pending = designs.map {
            it.copy(
                id = it.id.ifBlank { "des_${UUID.randomUUID().toString().take(12)}" },
                syncStatus = "PENDING",
                updatedAtMs = now
            )
        }
        dao.upsertFloorDesigns(pending)
        if (!canCloudSync()) return Result.success(Unit)
        var lastError: Throwable? = null
        pending.forEach { d ->
            val res = cloud.upsertFloorDesign(d.toRemote())
            if (res.isSuccess) dao.upsertFloorDesign(d.copy(syncStatus = "SYNCED"))
            else lastError = res.exceptionOrNull()
        }
        val err = lastError
        return if (err == null) Result.success(Unit) else Result.failure(err)
    }

    suspend fun mergeCloudSnapshotProjects(userId: String, remote: List<CivilProject>) {
        if (remote.isEmpty()) return
        val entities = remote.map {
            ProjectEntity(
                id = it.id,
                userId = userId,
                name = it.name,
                location = it.location,
                buildingType = it.buildingType,
                seismicZone = it.seismicZone,
                floors = it.floors,
                areaSqm = it.areaSqm,
                budgetPlanIdr = it.budgetPlanIdr,
                progressPercent = it.progressPercent,
                deadlineEpochMs = it.deadlineEpochMs,
                reminderEnabled = it.reminderEnabled,
                activeDesignOption = it.activeDesignOption,
                syncStatus = "SYNCED",
                updatedAtMs = it.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
            )
        }
        dao.upsertProjects(entities)
    }

    suspend fun mergeCloudSnapshotCalculations(userId: String, remote: List<StructuralCalculation>) {
        if (remote.isEmpty()) return
        dao.upsertCalculations(remote.map {
            CalculationEntity(
                id = it.id,
                userId = userId,
                projectId = it.projectId,
                calcType = it.calcType,
                title = it.title,
                sniCode = it.sniCode,
                inputSummary = it.inputSummary,
                resultSummary = it.resultSummary,
                safetyRatio = it.safetyRatio,
                status = it.status,
                estimatedCostIdr = it.estimatedCostIdr,
                syncStatus = "SYNCED",
                updatedAtMs = it.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
            )
        })
    }

    suspend fun mergeCloudSnapshotMaterials(userId: String, remote: List<MaterialItem>) {
        if (remote.isEmpty()) return
        dao.upsertMaterials(remote.map {
            MaterialEntity(
                id = it.id,
                userId = userId,
                code = it.code,
                name = it.name,
                category = it.category,
                unit = it.unit,
                unitPriceIdr = it.unitPriceIdr,
                region = it.region,
                sniSpec = it.sniSpec,
                carbonKgPerUnit = it.carbonKgPerUnit,
                syncStatus = "SYNCED",
                updatedAtMs = it.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
            )
        })
    }

    suspend fun mergeCloudSnapshotTransactions(userId: String, remote: List<FinancialTransaction>) {
        if (remote.isEmpty()) return
        dao.upsertTransactions(remote.map {
            TransactionEntity(
                id = it.id,
                userId = userId,
                projectId = it.projectId,
                title = it.title,
                txType = it.txType,
                category = it.category,
                amountIdr = it.amountIdr,
                dateEpochMs = it.dateEpochMs,
                notes = it.notes,
                syncStatus = "SYNCED",
                updatedAtMs = it.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
            )
        })
    }

    suspend fun mergeCloudSnapshotFloorDesigns(userId: String, remote: List<FloorDesignOption>) {
        if (remote.isEmpty()) return
        dao.upsertFloorDesigns(remote.map {
            FloorDesignEntity(
                id = it.id,
                userId = userId,
                projectId = it.projectId,
                designName = it.designName,
                structuralSystem = it.structuralSystem,
                columnGrid = it.columnGrid,
                beamDimension = it.beamDimension,
                estimatedCostIdr = it.estimatedCostIdr,
                durationWeeks = it.durationWeeks,
                greenScore = it.greenScore,
                selected = it.selected,
                summary = it.summary,
                syncStatus = "SYNCED",
                updatedAtMs = it.updatedAt?.toDate()?.time ?: System.currentTimeMillis()
            )
        })
    }

    suspend fun pushAllPendingToCloud(userId: String): Result<Int> {
        if (!cloud.isConfigured) {
            return Result.success(0)
        }
        if (!connectivity.isSyncAllowed()) {
            return Result.failure(IllegalStateException("Mode Offline aktif atau tidak ada koneksi internet."))
        }
        var pushed = 0
        dao.getPendingProjects(userId).forEach {
            if (cloud.upsertProject(it.toRemote()).isSuccess) {
                dao.upsertProject(it.copy(syncStatus = "SYNCED"))
                pushed++
            }
        }
        dao.getPendingCalculations(userId).forEach {
            if (cloud.upsertCalculation(it.toRemote()).isSuccess) {
                dao.upsertCalculation(it.copy(syncStatus = "SYNCED"))
                pushed++
            }
        }
        dao.getPendingMaterials(userId).forEach {
            if (cloud.upsertMaterial(it.toRemote()).isSuccess) {
                dao.upsertMaterial(it.copy(syncStatus = "SYNCED"))
                pushed++
            }
        }
        dao.getPendingTransactions(userId).forEach {
            if (cloud.upsertTransaction(it.toRemote()).isSuccess) {
                dao.upsertTransaction(it.copy(syncStatus = "SYNCED"))
                pushed++
            }
        }
        dao.getPendingFloorDesigns(userId).forEach {
            if (cloud.upsertFloorDesign(it.toRemote()).isSuccess) {
                dao.upsertFloorDesign(it.copy(syncStatus = "SYNCED"))
                pushed++
            }
        }
        return Result.success(pushed)
    }

    private fun ProjectEntity.toRemote() = CivilProject(
        id = id, userId = userId, name = name, location = location, buildingType = buildingType,
        seismicZone = seismicZone, floors = floors, areaSqm = areaSqm, budgetPlanIdr = budgetPlanIdr,
        progressPercent = progressPercent, deadlineEpochMs = deadlineEpochMs,
        reminderEnabled = reminderEnabled, activeDesignOption = activeDesignOption
    )

    private fun CalculationEntity.toRemote() = StructuralCalculation(
        id = id, userId = userId, projectId = projectId, calcType = calcType, title = title,
        sniCode = sniCode, inputSummary = inputSummary, resultSummary = resultSummary,
        safetyRatio = safetyRatio, status = status, estimatedCostIdr = estimatedCostIdr
    )

    private fun MaterialEntity.toRemote() = MaterialItem(
        id = id, userId = userId, code = code, name = name, category = category, unit = unit,
        unitPriceIdr = unitPriceIdr, region = region, sniSpec = sniSpec, carbonKgPerUnit = carbonKgPerUnit
    )

    private fun TransactionEntity.toRemote() = FinancialTransaction(
        id = id, userId = userId, projectId = projectId, title = title, txType = txType,
        category = category, amountIdr = amountIdr, dateEpochMs = dateEpochMs, notes = notes
    )

    private fun FloorDesignEntity.toRemote() = FloorDesignOption(
        id = id, userId = userId, projectId = projectId, designName = designName,
        structuralSystem = structuralSystem, columnGrid = columnGrid, beamDimension = beamDimension,
        estimatedCostIdr = estimatedCostIdr, durationWeeks = durationWeeks, greenScore = greenScore,
        selected = selected, summary = summary
    )
}
