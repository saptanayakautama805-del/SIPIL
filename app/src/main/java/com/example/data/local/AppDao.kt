package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AppDao {
    // Projects
    @Query("SELECT * FROM projects WHERE userId = :userId ORDER BY updatedAtMs DESC")
    fun observeProjects(userId: String): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE userId = :userId AND syncStatus = 'PENDING'")
    suspend fun getPendingProjects(userId: String): List<ProjectEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProject(project: ProjectEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProjects(projects: List<ProjectEntity>)

    @Query("DELETE FROM projects WHERE id = :id AND userId = :userId")
    suspend fun deleteProject(id: String, userId: String)

    // Calculations
    @Query("SELECT * FROM calculations WHERE userId = :userId ORDER BY updatedAtMs DESC")
    fun observeCalculations(userId: String): Flow<List<CalculationEntity>>

    @Query("SELECT * FROM calculations WHERE userId = :userId AND syncStatus = 'PENDING'")
    suspend fun getPendingCalculations(userId: String): List<CalculationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCalculation(calc: CalculationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCalculations(calcs: List<CalculationEntity>)

    @Query("DELETE FROM calculations WHERE id = :id AND userId = :userId")
    suspend fun deleteCalculation(id: String, userId: String)

    // Materials
    @Query("SELECT * FROM materials WHERE userId = :userId ORDER BY category ASC, name ASC")
    fun observeMaterials(userId: String): Flow<List<MaterialEntity>>

    @Query("SELECT COUNT(*) FROM materials WHERE userId = :userId")
    suspend fun countMaterials(userId: String): Int

    @Query("SELECT * FROM materials WHERE userId = :userId AND syncStatus = 'PENDING'")
    suspend fun getPendingMaterials(userId: String): List<MaterialEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMaterial(material: MaterialEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMaterials(materials: List<MaterialEntity>)

    @Query("DELETE FROM materials WHERE id = :id AND userId = :userId")
    suspend fun deleteMaterial(id: String, userId: String)

    // Transactions
    @Query("SELECT * FROM transactions WHERE userId = :userId ORDER BY dateEpochMs DESC")
    fun observeTransactions(userId: String): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE userId = :userId AND syncStatus = 'PENDING'")
    suspend fun getPendingTransactions(userId: String): List<TransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransaction(tx: TransactionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransactions(txs: List<TransactionEntity>)

    @Query("DELETE FROM transactions WHERE id = :id AND userId = :userId")
    suspend fun deleteTransaction(id: String, userId: String)

    // Floor Designs
    @Query("SELECT * FROM floor_designs WHERE userId = :userId ORDER BY updatedAtMs DESC")
    fun observeFloorDesigns(userId: String): Flow<List<FloorDesignEntity>>

    @Query("SELECT * FROM floor_designs WHERE userId = :userId AND syncStatus = 'PENDING'")
    suspend fun getPendingFloorDesigns(userId: String): List<FloorDesignEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFloorDesign(design: FloorDesignEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFloorDesigns(designs: List<FloorDesignEntity>)
}
