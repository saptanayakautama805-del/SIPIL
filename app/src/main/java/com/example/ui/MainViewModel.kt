package com.example.ui

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.CalculationEntity
import com.example.data.local.FloorDesignEntity
import com.example.data.local.MaterialEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.TransactionEntity
import com.example.data.remote.AiArchitectRepository
import com.example.data.remote.Bim7DAiInsight
import com.example.data.remote.BlueprintStorageRepository
import com.example.data.remote.FloorPlanAnalysisResult
import com.example.data.repository.SipilRepository
import com.example.domain.AtmospherePreset
import com.example.domain.Bim7DSimulationPlan
import com.example.domain.Bim7DSimulator
import com.example.domain.BuildingGeometrySpec
import com.example.domain.CameraPathMode
import com.example.domain.ComparisonScenario
import com.example.domain.ConcreteInput
import com.example.domain.ConcreteResult
import com.example.domain.ConcreteSniCalculator
import com.example.domain.DesignStructuralSystem
import com.example.domain.FullBuildingDesignResult
import com.example.domain.FullDesignInput
import com.example.domain.MaterialComparator
import com.example.domain.MaterialOptionComparison
import com.example.domain.RenderEngineMode
import com.example.domain.RoofDesignChoice
import com.example.domain.SniFullBuildingDesigner
import com.example.domain.SteelInput
import com.example.domain.SteelResult
import com.example.domain.SteelSniCalculator
import com.example.domain.WallMaterialChoice
import com.example.export.RealVideoExporter
import com.example.notifications.DeadlineReminderScheduler
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

sealed interface AiUiState<out T> {
    data object Idle : AiUiState<Nothing>
    data object Loading : AiUiState<Nothing>
    data class Success<T>(val data: T) : AiUiState<T>
    data class Error(val message: String) : AiUiState<Nothing>
}

sealed interface VideoExportUiState {
    data object Idle : VideoExportUiState
    data class Encoding(val progress: Float) : VideoExportUiState
    data class Success(val videoUri: Uri) : VideoExportUiState
    data class Error(val message: String) : VideoExportUiState
}

sealed interface BlueprintCameraUiState {
    data object Idle : BlueprintCameraUiState
    data class Uploading(val progress: Float) : BlueprintCameraUiState
    data class ProcessingAi(val storagePath: String?, val downloadUrl: String?) : BlueprintCameraUiState
    data class Success(
        val storagePath: String?,
        val downloadUrl: String?,
        val analysis: FloorPlanAnalysisResult
    ) : BlueprintCameraUiState
    data class Error(val message: String, val isStorageError: Boolean) : BlueprintCameraUiState
}

class MainViewModel(
    private val repository: SipilRepository,
    private val aiRepository: AiArchitectRepository,
    private val currentUserId: String,
    private val storageRepository: BlueprintStorageRepository = BlueprintStorageRepository()
) : ViewModel() {

    companion object {
        private const val TAG = "MainViewModel"
    }

    val isOnline: StateFlow<Boolean> = repository.connectivity.isOnline
    val manualOfflineMode: StateFlow<Boolean> = repository.connectivity.manualOfflineMode

    val projects: StateFlow<List<ProjectEntity>> = repository.observeProjects(currentUserId)
        .catch { e -> Log.w(TAG, "Recovered projects stream after update", e); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val calculations: StateFlow<List<CalculationEntity>> = repository.observeCalculations(currentUserId)
        .catch { e -> Log.w(TAG, "Recovered calculations stream after update", e); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val materials: StateFlow<List<MaterialEntity>> = repository.observeMaterials(currentUserId)
        .catch { e -> Log.w(TAG, "Recovered materials stream after update", e); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val transactions: StateFlow<List<TransactionEntity>> = repository.observeTransactions(currentUserId)
        .catch { e -> Log.w(TAG, "Recovered transactions stream after update", e); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val floorDesigns: StateFlow<List<FloorDesignEntity>> = repository.observeFloorDesigns(currentUserId)
        .catch { e -> Log.w(TAG, "Recovered floor designs stream after update", e); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private val _selectedProjectId = MutableStateFlow<String?>(null)
    val activeProject: StateFlow<ProjectEntity?> = combine(projects, _selectedProjectId) { list, id ->
        list.firstOrNull { it.id == id } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    private val _syncMessage = MutableStateFlow<String?>(null)
    val syncMessage: StateFlow<String?> = _syncMessage.asStateFlow()

    // Structural Calculators Live State
    private val _concreteInput = MutableStateFlow(ConcreteInput())
    val concreteInput: StateFlow<ConcreteInput> = _concreteInput.asStateFlow()

    val concreteResult: StateFlow<ConcreteResult> = combine(_concreteInput, materials) { input, mats ->
        val concretePrice = mats.firstOrNull { it.code == "MAT-BTN-K300" }?.unitPriceIdr ?: 1_050_000.0
        val rebarPrice = mats.firstOrNull { it.code == "MAT-TLG-BJTS" }?.unitPriceIdr ?: 15_400.0
        val formworkPrice = mats.firstOrNull { it.code == "MAT-FIN-BKS" }?.unitPriceIdr ?: 185_000.0
        ConcreteSniCalculator.calculate(input, concretePrice, rebarPrice, formworkPrice)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        ConcreteSniCalculator.calculate(ConcreteInput())
    )

    private val _steelInput = MutableStateFlow(SteelInput())
    val steelInput: StateFlow<SteelInput> = _steelInput.asStateFlow()

    val steelResult: StateFlow<SteelResult> = combine(_steelInput, materials) { input, mats ->
        val steelPrice = mats.firstOrNull { it.code == "MAT-BJ-WF37" }?.unitPriceIdr ?: 19_800.0
        SteelSniCalculator.calculate(input, steelPrice)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        SteelSniCalculator.calculate(SteelInput())
    )

    // Material Comparison Live State
    private val _comparisonScenario = MutableStateFlow(ComparisonScenario.STRUCTURE_FRAME)
    val comparisonScenario: StateFlow<ComparisonScenario> = _comparisonScenario.asStateFlow()

    private val _comparisonArea = MutableStateFlow(160.0)
    val comparisonArea: StateFlow<Double> = _comparisonArea.asStateFlow()

    val comparisonResults: StateFlow<List<MaterialOptionComparison>> =
        combine(_comparisonScenario, _comparisonArea, materials) { scenario, area, mats ->
            MaterialComparator.compare(scenario, area, mats)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // 7D BIM Simulation Plan
    val bim7DSimulation: StateFlow<Bim7DSimulationPlan> = combine(activeProject, floorDesigns) { proj, _ ->
        Bim7DSimulator.buildSimulation(proj)
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000L),
        Bim7DSimulator.buildSimulation(null)
    )

    // AI States
    private val _floorPlanAiState = MutableStateFlow<AiUiState<FloorPlanAnalysisResult>>(AiUiState.Idle)
    val floorPlanAiState: StateFlow<AiUiState<FloorPlanAnalysisResult>> = _floorPlanAiState.asStateFlow()

    private val _blueprintCameraState = MutableStateFlow<BlueprintCameraUiState>(BlueprintCameraUiState.Idle)
    val blueprintCameraState: StateFlow<BlueprintCameraUiState> = _blueprintCameraState.asStateFlow()

    private val _bim7dAiState = MutableStateFlow<AiUiState<Bim7DAiInsight>>(AiUiState.Idle)
    val bim7dAiState: StateFlow<AiUiState<Bim7DAiInsight>> = _bim7dAiState.asStateFlow()

    // End-to-End SNI Design -> RAB Live State
    private val _fullDesignInput = MutableStateFlow(FullDesignInput())
    val fullDesignInput: StateFlow<FullDesignInput> = _fullDesignInput.asStateFlow()

    val fullDesignResult: StateFlow<FullBuildingDesignResult> =
        combine(_fullDesignInput, materials) { input, mats ->
            SniFullBuildingDesigner.design(input, mats)
        }.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000L),
            SniFullBuildingDesigner.design(FullDesignInput())
        )

    // Lumion-style Video Real & AI Photorealistic Render States
    private val _photorealisticRenderState = MutableStateFlow<AiUiState<Bitmap>>(AiUiState.Idle)
    val photorealisticRenderState: StateFlow<AiUiState<Bitmap>> = _photorealisticRenderState.asStateFlow()

    private val _videoExportState = MutableStateFlow<VideoExportUiState>(VideoExportUiState.Idle)
    val videoExportState: StateFlow<VideoExportUiState> = _videoExportState.asStateFlow()

    val isCloudAiAvailable: Boolean
        get() = aiRepository.isFirebaseConfigured()

    init {
        viewModelScope.launch {
            try {
                repository.ensureDefaultMaterialsSeeded(currentUserId)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Default material seeding warning", e)
            }
        }
        startCloudListeners()
        viewModelScope.launch {
            try {
                combine(isOnline, manualOfflineMode) { online, manual -> online && !manual }
                    .distinctUntilChanged()
                    .filter { it }
                    .collect {
                        try {
                            repository.pushAllPendingToCloud(currentUserId).onSuccess { count ->
                                if (count > 0) {
                                    _syncMessage.value = "Koneksi pulih — $count data offline otomatis disinkronkan ke Cloud."
                                }
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Log.w(TAG, "Auto-sync warning", e)
                        }
                    }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Connectivity observer stopped", e)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        repository.connectivity.unregister()
    }

    private fun startCloudListeners() {
        viewModelScope.launch {
            repository.observeCloudProjects(currentUserId)
                .catch { e -> handleCloudFlowError("projects", e) }
                .collect { remote -> repository.mergeCloudSnapshotProjects(currentUserId, remote) }
        }
        viewModelScope.launch {
            repository.observeCloudCalculations(currentUserId)
                .catch { e -> handleCloudFlowError("calculations", e) }
                .collect { remote -> repository.mergeCloudSnapshotCalculations(currentUserId, remote) }
        }
        viewModelScope.launch {
            repository.observeCloudMaterials(currentUserId)
                .catch { e -> handleCloudFlowError("materials", e) }
                .collect { remote -> repository.mergeCloudSnapshotMaterials(currentUserId, remote) }
        }
        viewModelScope.launch {
            repository.observeCloudTransactions(currentUserId)
                .catch { e -> handleCloudFlowError("transactions", e) }
                .collect { remote -> repository.mergeCloudSnapshotTransactions(currentUserId, remote) }
        }
        viewModelScope.launch {
            repository.observeCloudFloorDesigns(currentUserId)
                .catch { e -> handleCloudFlowError("floor_designs", e) }
                .collect { remote -> repository.mergeCloudSnapshotFloorDesigns(currentUserId, remote) }
        }
    }

    private fun handleCloudFlowError(collection: String, error: Throwable) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        Log.w(TAG, "Cloud observer error on $collection", root)
        _syncMessage.value = "Mode Offline Lokal aktif (${root.localizedMessage ?: "sinkronisasi tertunda"})"
    }

    fun selectProject(projectId: String) {
        _selectedProjectId.value = projectId
    }

    fun setManualOfflineMode(enabled: Boolean) {
        repository.connectivity.setManualOfflineMode(enabled)
        _syncMessage.value = if (enabled) {
            "Mode Offline diaktifkan. Semua perhitungan tersimpan aman di perangkat."
        } else {
            "Mode Online aktif. Mengaktifkan sinkronisasi cloud..."
        }
        if (!enabled) {
            syncNow()
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            val res = repository.pushAllPendingToCloud(currentUserId)
            res.onSuccess { count ->
                _syncMessage.value = if (count > 0) {
                    "Sinkronisasi cloud berhasil ($count pembaruan diunggah)."
                } else {
                    "Semua data sudah tersinkronisasi aman dengan cloud."
                }
            }.onFailure { err ->
                _syncMessage.value = err.localizedMessage ?: "Sinkronisasi tertunda (mode offline)."
            }
        }
    }

    fun clearSyncMessage() {
        _syncMessage.value = null
    }

    fun updateConcreteInput(updater: (ConcreteInput) -> ConcreteInput) {
        _concreteInput.value = updater(_concreteInput.value)
    }

    fun updateSteelInput(updater: (SteelInput) -> SteelInput) {
        _steelInput.value = updater(_steelInput.value)
    }

    fun updateComparison(scenario: ComparisonScenario, area: Double) {
        _comparisonScenario.value = scenario
        _comparisonArea.value = area.coerceAtLeast(1.0)
    }

    fun saveProject(
        context: Context,
        existingId: String?,
        name: String,
        location: String,
        buildingType: String,
        seismicZone: String,
        floors: Long,
        areaSqm: Double,
        budgetPlanIdr: Double,
        progressPercent: Long,
        deadlineEpochMs: Long,
        reminderEnabled: Boolean
    ) {
        viewModelScope.launch {
            val existing = projects.value.firstOrNull { it.id == existingId }
            val id = existing?.id ?: "proj_${UUID.randomUUID().toString().take(10)}"
            val entity = ProjectEntity(
                id = id,
                userId = currentUserId,
                name = name.trim().ifBlank { "Proyek Baru" }.take(120),
                location = location.trim().ifBlank { "Jakarta" }.take(120),
                buildingType = buildingType,
                seismicZone = seismicZone,
                floors = floors.coerceIn(1L, 100L),
                areaSqm = areaSqm.coerceIn(1.0, 1_000_000.0),
                budgetPlanIdr = budgetPlanIdr.coerceAtLeast(0.0),
                progressPercent = progressPercent.coerceIn(0L, 100L),
                deadlineEpochMs = deadlineEpochMs.coerceAtLeast(System.currentTimeMillis()),
                reminderEnabled = reminderEnabled,
                activeDesignOption = existing?.activeDesignOption,
                syncStatus = "PENDING",
                updatedAtMs = System.currentTimeMillis()
            )
            val res = repository.saveProject(entity)
            _selectedProjectId.value = entity.id
            DeadlineReminderScheduler.scheduleProjectReminders(
                context = context,
                projectId = entity.id,
                projectName = entity.name,
                deadlineEpochMs = entity.deadlineEpochMs,
                progressPercent = entity.progressPercent,
                enabled = entity.reminderEnabled
            )
            _syncMessage.value = if (res.isSuccess) {
                "Proyek '${entity.name}' tersimpan & pengingat tenggat dijadwalkan."
            } else {
                "Tersimpan lokal (mode offline); akan disinkronkan otomatis."
            }
        }
    }

    fun updateProjectProgress(context: Context, project: ProjectEntity, newProgress: Long, reminderEnabled: Boolean) {
        viewModelScope.launch {
            val updated = project.copy(
                progressPercent = newProgress.coerceIn(0L, 100L),
                reminderEnabled = reminderEnabled
            )
            repository.saveProject(updated)
            DeadlineReminderScheduler.scheduleProjectReminders(
                context = context,
                projectId = updated.id,
                projectName = updated.name,
                deadlineEpochMs = updated.deadlineEpochMs,
                progressPercent = updated.progressPercent,
                enabled = updated.reminderEnabled
            )
        }
    }

    fun saveConcreteCalculationToProject(addToRab: Boolean) {
        val result = concreteResult.value
        val input = concreteInput.value
        val projectId = activeProject.value?.id ?: "general"
        viewModelScope.launch {
            val calc = CalculationEntity(
                id = "calc_${UUID.randomUUID().toString().take(10)}",
                userId = currentUserId,
                projectId = projectId,
                calcType = input.elementType.code,
                title = result.title.ifBlank { input.elementType.label },
                sniCode = result.sniReference,
                inputSummary = "${input.widthMm.toInt()}x${input.heightMm.toInt()}mm, L=${input.spanM}m, fc'=${input.fcMpa}MPa, fy=${input.fyMpa}MPa",
                resultSummary = "${result.reinforcementRecommendation} | ${result.stirrupRecommendation}",
                safetyRatio = result.safetyRatio,
                status = result.status,
                estimatedCostIdr = result.estimatedCostIdr,
                syncStatus = "PENDING",
                updatedAtMs = System.currentTimeMillis()
            )
            repository.saveCalculation(calc)
            if (addToRab) {
                repository.saveTransaction(
                    TransactionEntity(
                        id = "tx_${UUID.randomUUID().toString().take(10)}",
                        userId = currentUserId,
                        projectId = projectId,
                        title = "RAB Struktur: ${calc.title}",
                        txType = "RAB_ESTIMATE",
                        category = "MATERIAL",
                        amountIdr = result.estimatedCostIdr,
                        dateEpochMs = System.currentTimeMillis(),
                        notes = "${calc.sniCode} (${calc.status})",
                        syncStatus = "PENDING",
                        updatedAtMs = System.currentTimeMillis()
                    )
                )
            }
            _syncMessage.value = "Kalkulasi beton SNI tersimpan${if (addToRab) " & ditambahkan ke RAB" else ""}."
        }
    }

    fun saveSteelCalculationToProject(addToRab: Boolean) {
        val result = steelResult.value
        val input = steelInput.value
        val projectId = activeProject.value?.id ?: "general"
        viewModelScope.launch {
            val calc = CalculationEntity(
                id = "calc_${UUID.randomUUID().toString().take(10)}",
                userId = currentUserId,
                projectId = projectId,
                calcType = if (input.mode.name == "BEAM") "STEEL_BEAM" else "STEEL_COLUMN",
                title = "${result.title} (${result.profileName})",
                sniCode = result.sniReference,
                inputSummary = "${result.profileName}, ${result.gradeName}, L=${input.spanM}m",
                resultSummary = "${result.capacityLabel} | ${result.boltRecommendation}",
                safetyRatio = result.safetyRatio,
                status = result.status,
                estimatedCostIdr = result.estimatedCostIdr,
                syncStatus = "PENDING",
                updatedAtMs = System.currentTimeMillis()
            )
            repository.saveCalculation(calc)
            if (addToRab) {
                repository.saveTransaction(
                    TransactionEntity(
                        id = "tx_${UUID.randomUUID().toString().take(10)}",
                        userId = currentUserId,
                        projectId = projectId,
                        title = "RAB Baja: ${calc.title}",
                        txType = "RAB_ESTIMATE",
                        category = "MATERIAL",
                        amountIdr = result.estimatedCostIdr,
                        dateEpochMs = System.currentTimeMillis(),
                        notes = "${calc.sniCode} (${calc.status})",
                        syncStatus = "PENDING",
                        updatedAtMs = System.currentTimeMillis()
                    )
                )
            }
            _syncMessage.value = "Kalkulasi baja SNI 1729 tersimpan${if (addToRab) " & ditambahkan ke RAB" else ""}."
        }
    }

    fun deleteCalculation(calcId: String) {
        viewModelScope.launch {
            repository.deleteCalculation(currentUserId, calcId)
        }
    }

    fun saveMaterial(
        existingId: String?,
        code: String,
        name: String,
        category: String,
        unit: String,
        unitPriceIdr: Double,
        region: String,
        sniSpec: String,
        carbonKgPerUnit: Double
    ) {
        viewModelScope.launch {
            val entity = MaterialEntity(
                id = existingId ?: "mat_${UUID.randomUUID().toString().take(10)}",
                userId = currentUserId,
                code = code.trim().ifBlank { "MAT-CUSTOM" }.take(40),
                name = name.trim().take(120),
                category = category,
                unit = unit.trim().ifBlank { "unit" }.take(20),
                unitPriceIdr = unitPriceIdr.coerceAtLeast(0.0),
                region = region.trim().ifBlank { "Nasional" }.take(60),
                sniSpec = sniSpec.trim().ifBlank { "SNI" }.take(80),
                carbonKgPerUnit = carbonKgPerUnit.coerceAtLeast(0.0),
                syncStatus = "PENDING",
                updatedAtMs = System.currentTimeMillis()
            )
            repository.saveMaterial(entity)
            _syncMessage.value = "Database material '${entity.name}' diperbarui."
        }
    }

    fun refreshPeriodicMaterialPrices(regionName: String, indexMultiplier: Double) {
        viewModelScope.launch {
            val current = materials.value
            val updated = current.map { m ->
                m.copy(
                    unitPriceIdr = (m.unitPriceIdr * indexMultiplier).toLong().toDouble(),
                    region = regionName
                )
            }
            repository.updateMaterialsBatch(updated)
            _syncMessage.value = "Database harga material diperbarui untuk wilayah $regionName (Indeks ${indexMultiplier}x)."
        }
    }

    fun saveTransaction(
        title: String,
        txType: String,
        category: String,
        amountIdr: Double,
        notes: String?
    ) {
        val projectId = activeProject.value?.id ?: "general"
        viewModelScope.launch {
            val entity = TransactionEntity(
                id = "tx_${UUID.randomUUID().toString().take(10)}",
                userId = currentUserId,
                projectId = projectId,
                title = title.trim().take(120),
                txType = txType,
                category = category,
                amountIdr = amountIdr.coerceAtLeast(0.0),
                dateEpochMs = System.currentTimeMillis(),
                notes = notes?.take(300),
                syncStatus = "PENDING",
                updatedAtMs = System.currentTimeMillis()
            )
            repository.saveTransaction(entity)
            _syncMessage.value = "Transaksi keuangan tercatat."
        }
    }

    fun deleteTransaction(txId: String) {
        viewModelScope.launch {
            repository.deleteTransaction(currentUserId, txId)
        }
    }

    private suspend fun persistFloorPlanProposals(result: FloorPlanAnalysisResult) {
        val projId = activeProject.value?.id ?: "general"
        val estArea = result.detectedAreaSqm.coerceIn(30.0, 20_000.0)
        val firstOpt = result.options.firstOrNull()
        if (firstOpt != null) {
            applyProposalToFullDesignInput(firstOpt, estArea)
        }
        val entities = result.options.mapIndexed { idx, opt ->
            FloorDesignEntity(
                id = "des_${projId}_$idx",
                userId = currentUserId,
                projectId = projId,
                designName = opt.designName,
                structuralSystem = opt.structuralSystem,
                columnGrid = opt.columnGrid,
                beamDimension = opt.beamDimension,
                estimatedCostIdr = opt.estimatedCostIdr,
                durationWeeks = opt.durationWeeks.toLong(),
                greenScore = opt.greenScore.toLong(),
                selected = idx == 0,
                summary = opt.summary,
                syncStatus = "PENDING",
                updatedAtMs = System.currentTimeMillis()
            )
        }
        repository.saveFloorDesigns(entities)
    }

    private fun applyProposalToFullDesignInput(
        designName: String,
        structuralSystemText: String,
        summaryText: String,
        areaSqmHint: Double? = null
    ) {
        val combined = "$designName $structuralSystemText $summaryText".lowercase()
        val inferredSystem = inferStructuralSystem(structuralSystemText + " " + designName)
        val inferredRoof = when {
            "pelana" in combined || "zincalume" in combined || "spandek" in combined -> RoofDesignChoice.PELANA_WF
            "dak" in combined || "datar" in combined || "minimalis" in combined || "roof-garden" in combined -> RoofDesignChoice.DAK_BETON
            else -> RoofDesignChoice.LIMASAN_BAJA_RINGAN
        }
        val inferredWall = when {
            "bata merah" in combined || "bata ekspos" in combined -> WallMaterialChoice.BATA_MERAH
            "batako" in combined -> WallMaterialChoice.BATAKO
            else -> WallMaterialChoice.HEBEL
        }
        val current = _fullDesignInput.value
        val nextWidth = areaSqmHint?.let { est ->
            val footprint = (est / current.floors.coerceAtLeast(1)).coerceIn(30.0, 2_000.0)
            kotlin.math.sqrt(footprint / 0.6).coerceIn(6.0, 60.0)
        } ?: current.landWidthM
        val nextDepth = areaSqmHint?.let { (nextWidth * 1.45).coerceIn(8.0, 80.0) } ?: current.landDepthM
        val nextBaysX = if (inferredSystem == DesignStructuralSystem.BAJA_WF) 2 else current.baysX
        val nextBaysY = if (inferredSystem == DesignStructuralSystem.BAJA_WF) 2 else current.baysY

        _fullDesignInput.value = current.copy(
            projectName = designName.substringBefore(":").ifBlank { designName }.take(80),
            landWidthM = nextWidth,
            landDepthM = nextDepth,
            baysX = nextBaysX,
            baysY = nextBaysY,
            structuralSystem = inferredSystem,
            roofType = inferredRoof,
            wallMaterial = inferredWall
        )
    }

    private fun applyProposalToFullDesignInput(
        proposal: com.example.data.remote.GeneratedDesignProposal,
        areaSqmHint: Double? = null
    ) {
        applyProposalToFullDesignInput(
            designName = proposal.designName,
            structuralSystemText = proposal.structuralSystem,
            summaryText = proposal.summary,
            areaSqmHint = areaSqmHint
        )
    }

    private fun inferStructuralSystem(label: String): DesignStructuralSystem {
        val lower = label.lowercase()
        return when {
            "komposit" in lower -> DesignStructuralSystem.KOMPOSIT
            "baja" in lower || "wf" in lower || "1729" in lower -> DesignStructuralSystem.BAJA_WF
            else -> DesignStructuralSystem.BETON_SRPM
        }
    }

    fun generateLocalSniFloorDesigns(
        floors: Int,
        seismicZone: String,
        targetAreaSqm: Double,
        location: String
    ) {
        viewModelScope.launch {
            try {
                _fullDesignInput.value = _fullDesignInput.value.copy(
                    floors = floors.coerceIn(1, 8),
                    seismicZone = seismicZone,
                    location = location
                )
                val result = SniFullBuildingDesigner.proposeLocalArchitecturalDesigns(
                    floors = floors,
                    seismicZone = seismicZone,
                    targetAreaSqm = targetAreaSqm,
                    location = location,
                    materials = materials.value
                )
                persistFloorPlanProposals(result)
                _floorPlanAiState.value = AiUiState.Success(result)
                _syncMessage.value = "3 opsi desain SNI Sipil & Arsitektur siap dilihat di 3D Live!"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Local SNI design generation failed", e)
                _floorPlanAiState.value = AiUiState.Error(e.localizedMessage ?: "Gagal menyusun opsi desain lokal.")
            }
        }
    }

    fun analyzeFloorPlan(
        bitmap: Bitmap,
        floors: Int,
        seismicZone: String,
        targetAreaSqm: Double,
        location: String
    ) {
        if (!isCloudAiAvailable) {
            generateLocalSniFloorDesigns(floors, seismicZone, targetAreaSqm, location)
            return
        }
        viewModelScope.launch {
            _floorPlanAiState.value = AiUiState.Loading
            try {
                _fullDesignInput.value = _fullDesignInput.value.copy(
                    floors = floors.coerceIn(1, 8),
                    seismicZone = seismicZone,
                    location = location
                )
                val result = aiRepository.analyzeFloorPlanAndProposeDesigns(
                    bitmap = bitmap,
                    floors = floors,
                    seismicZone = seismicZone,
                    targetAreaSqm = targetAreaSqm,
                    location = location
                )
                persistFloorPlanProposals(result)
                _floorPlanAiState.value = AiUiState.Success(result)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Floor plan AI analysis timed out", e)
                _floorPlanAiState.value = AiUiState.Error("Analisis denah melebihi batas waktu. Coba lagi atau gunakan tombol Mode Lokal SNI.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Floor plan AI analysis failed", e)
                _floorPlanAiState.value = AiUiState.Error(e.localizedMessage ?: "Gagal menganalisis denah.")
            }
        }
    }

    fun resetBlueprintCameraState() {
        _blueprintCameraState.value = BlueprintCameraUiState.Idle
    }

    fun uploadBlueprintToStorageAndAnalyze(
        bitmap: Bitmap,
        floors: Int,
        seismicZone: String,
        targetAreaSqm: Double,
        location: String
    ) {
        if (currentUserId == "local_offline_engineer" || !isOnline.value || manualOfflineMode.value) {
            analyzeBlueprintBitmapDirectly(bitmap, floors, seismicZone, targetAreaSqm, location)
            return
        }
        val projId = activeProject.value?.id ?: "general"
        viewModelScope.launch {
            _blueprintCameraState.value = BlueprintCameraUiState.Uploading(0f)
            val uploadResult = try {
                storageRepository.uploadBlueprintImage(
                    userId = currentUserId,
                    projectId = projId,
                    bitmap = bitmap,
                    onProgress = { progress ->
                        _blueprintCameraState.value = BlueprintCameraUiState.Uploading(progress)
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Firebase Storage blueprint upload failed", e)
                _blueprintCameraState.value = BlueprintCameraUiState.Error(
                    message = "Unggah Firebase Storage terkendala (${e.localizedMessage ?: "rules Storage"}). Anda tetap bisa langsung memproses AI atau Mode Lokal SNI di bawah.",
                    isStorageError = true
                )
                return@launch
            }

            _blueprintCameraState.value = BlueprintCameraUiState.ProcessingAi(
                storagePath = uploadResult.storagePath,
                downloadUrl = uploadResult.downloadUrl
            )
            try {
                val analysis = aiRepository.analyzeFloorPlanAndProposeDesigns(
                    bitmap = bitmap,
                    floors = floors,
                    seismicZone = seismicZone,
                    targetAreaSqm = targetAreaSqm,
                    location = location
                )
                persistFloorPlanProposals(analysis)
                _blueprintCameraState.value = BlueprintCameraUiState.Success(
                    storagePath = uploadResult.storagePath,
                    downloadUrl = uploadResult.downloadUrl,
                    analysis = analysis
                )
                _syncMessage.value = "Denah terunggah ke Firebase Storage & 3 opsi desain AI berhasil dibuat!"
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI processing after Storage upload timed out", e)
                _blueprintCameraState.value = BlueprintCameraUiState.Error(
                    message = "Denah tersimpan di Firebase Storage (${uploadResult.storagePath}), namun analisis AI melebihi batas waktu. Coba proses ulang.",
                    isStorageError = false
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI processing after Storage upload failed", e)
                _blueprintCameraState.value = BlueprintCameraUiState.Error(
                    message = "Denah tersimpan di Firebase Storage (${uploadResult.storagePath}), namun AI gagal memproses: ${e.localizedMessage ?: "kesalahan tidak diketahui"}",
                    isStorageError = false
                )
            }
        }
    }

    fun analyzeBlueprintBitmapDirectly(
        bitmap: Bitmap,
        floors: Int,
        seismicZone: String,
        targetAreaSqm: Double,
        location: String
    ) {
        viewModelScope.launch {
            _blueprintCameraState.value = BlueprintCameraUiState.ProcessingAi(
                storagePath = null,
                downloadUrl = null
            )
            try {
                val analysis = aiRepository.analyzeFloorPlanAndProposeDesigns(
                    bitmap = bitmap,
                    floors = floors,
                    seismicZone = seismicZone,
                    targetAreaSqm = targetAreaSqm,
                    location = location
                )
                persistFloorPlanProposals(analysis)
                _blueprintCameraState.value = BlueprintCameraUiState.Success(
                    storagePath = null,
                    downloadUrl = null,
                    analysis = analysis
                )
                _syncMessage.value = "3 opsi desain struktur AI berhasil dibuat dari tangkapan kamera!"
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Direct AI analysis of captured blueprint timed out", e)
                _blueprintCameraState.value = BlueprintCameraUiState.Error(
                    message = "Analisis AI melebihi batas waktu. Coba lagi saat koneksi stabil.",
                    isStorageError = false
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Direct AI analysis of captured blueprint failed", e)
                _blueprintCameraState.value = BlueprintCameraUiState.Error(
                    message = e.localizedMessage ?: "Gagal menganalisis denah tangkapan kamera.",
                    isStorageError = false
                )
            }
        }
    }

    fun selectFloorDesignOption(option: FloorDesignEntity) {
        viewModelScope.launch {
            try {
                val all = floorDesigns.value.map {
                    it.copy(selected = it.id == option.id)
                }
                if (all.isNotEmpty()) {
                    repository.saveFloorDesigns(all)
                }
                applyProposalToFullDesignInput(
                    designName = option.designName,
                    structuralSystemText = option.structuralSystem,
                    summaryText = option.summary
                )
                val proj = activeProject.value
                if (proj != null) {
                    repository.saveProject(
                        proj.copy(
                            activeDesignOption = option.designName,
                            budgetPlanIdr = option.estimatedCostIdr
                        )
                    )
                } else {
                    val newId = "proj_${UUID.randomUUID().toString().take(10)}"
                    val autoProj = ProjectEntity(
                        id = newId,
                        userId = currentUserId,
                        name = "Proyek ${option.designName.take(36)}".trim(),
                        location = _fullDesignInput.value.location,
                        buildingType = _fullDesignInput.value.buildingFunction.name,
                        seismicZone = _fullDesignInput.value.seismicZone,
                        floors = _fullDesignInput.value.floors.toLong(),
                        areaSqm = fullDesignResult.value.totalBuildingAreaSqm.coerceAtLeast(36.0),
                        budgetPlanIdr = option.estimatedCostIdr,
                        progressPercent = 10L,
                        deadlineEpochMs = System.currentTimeMillis() + option.durationWeeks.coerceAtLeast(4L) * 7L * 86_400_000L,
                        reminderEnabled = true,
                        activeDesignOption = option.designName,
                        syncStatus = "PENDING",
                        updatedAtMs = System.currentTimeMillis()
                    )
                    repository.saveProject(autoProj)
                    _selectedProjectId.value = newId
                }
                _syncMessage.value = "Desain '${option.designName}' otomatis diterapkan ke Proyek, RAB, 7D & 3D Live!"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Failed selecting floor design option", e)
            }
        }
    }

    fun generateLocal7DBimAudit() {
        val plan = bim7DSimulation.value
        val design = fullDesignResult.value
        val arch = design.architecturalCompliance
        val proj = activeProject.value
        val area = (proj?.areaSqm ?: design.totalBuildingAreaSqm).coerceAtLeast(36.0)
        val systemLabel = proj?.activeDesignOption ?: design.input.structuralSystem.label

        val insight = Bim7DAiInsight(
            carbonStrategy = "Emisi terkandung ±${(plan.embodiedCarbonTotalKg / 1000.0).toInt()} Ton CO₂e (${plan.carbonIntensityKgPerSqm.toInt()} kg/m²). Penggantian dinding ke Hebel AAC & beton fly-ash/slag menurunkan jejak karbon 14–18% sesuai target BGH Permen PUPR 21/2021.",
            energyEfficiencyTip = "OTTV terhitung ${String.format("%.1f", arch.ottvWattPerSqm)} W/m² (batas SNI 6389 ≤ 35 W/m²), WWR ${arch.windowToWallRatioPercent.toInt()}%, ventilasi silang ${String.format("%.1f", arch.airChangesPerHour)} ACH (${arch.overallArchitectureStatus}) untuk efisiensi beban pendingin AC.",
            scheduleOptimization = "Total durasi ${plan.totalWeeks} minggu untuk ${area.toInt()} m² ($systemLabel). Pekerjaan bekisting lantai atas dapat diparalelkan dengan instalasi jalur MEP kasar mulai Minggu ${(plan.totalWeeks * 0.45).toInt()} guna menghemat ±12% waktu kritis.",
            lifecycleMaintenanceNote = "Jadwal 7D SNI: pengecekan kebocoran dak/atap & waterproofing setiap 1 tahun, inspeksi sambungan struktur & beton per 5 tahun, serta audit kelistrikan & pompa setiap 6 bulan."
        )
        _bim7dAiState.value = AiUiState.Success(insight)
        _syncMessage.value = "Audit BIM 4D–7D & BGH (Mode Lokal SNI) berhasil disusun."
    }

    fun request7DBimAiInsights() {
        if (!isCloudAiAvailable) {
            generateLocal7DBimAudit()
            return
        }
        val proj = activeProject.value
        viewModelScope.launch {
            _bim7dAiState.value = AiUiState.Loading
            try {
                val insight = aiRepository.generate7DBimInsights(
                    projectName = proj?.name ?: "Gedung Standar SNI",
                    location = proj?.location ?: "Jakarta",
                    buildingType = proj?.buildingType ?: "RESIDENTIAL",
                    floors = (proj?.floors ?: 2L).toInt(),
                    areaSqm = proj?.areaSqm ?: 160.0,
                    seismicZone = proj?.seismicZone ?: "KDS_D",
                    activeSystem = proj?.activeDesignOption ?: "Beton Bertulang SNI 2847:2019"
                )
                _bim7dAiState.value = AiUiState.Success(insight)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "7D BIM AI insight timed out", e)
                _bim7dAiState.value = AiUiState.Error("Permintaan optimasi AI 7D habis waktu. Gunakan tombol Audit Lokal SNI di bawah.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "7D BIM AI insight failed", e)
                _bim7dAiState.value = AiUiState.Error(e.localizedMessage ?: "Gagal memuat analisis AI 7D.")
            }
        }
    }

    fun updateFullDesignInput(updater: (FullDesignInput) -> FullDesignInput) {
        _fullDesignInput.value = updater(_fullDesignInput.value)
    }

    fun applyFullDesignAndRabToProject(context: Context) {
        val design = fullDesignResult.value
        val inp = design.input
        viewModelScope.launch {
            val existingProj = activeProject.value
            val projectId = existingProj?.id ?: "proj_${UUID.randomUUID().toString().take(10)}"
            val deadlineMs = existingProj?.deadlineEpochMs
                ?: (System.currentTimeMillis() + design.estimatedDurationWeeks * 7L * 86_400_000L)

            val projectEntity = ProjectEntity(
                id = projectId,
                userId = currentUserId,
                name = inp.projectName.trim().ifBlank { "Desain Bangunan SNI" }.take(120),
                location = inp.location.trim().ifBlank { "Indonesia" }.take(120),
                buildingType = inp.buildingFunction.name,
                seismicZone = inp.seismicZone,
                floors = inp.floors.toLong().coerceIn(1L, 100L),
                areaSqm = design.totalBuildingAreaSqm.coerceIn(1.0, 1_000_000.0),
                budgetPlanIdr = design.grandTotalIdr,
                progressPercent = existingProj?.progressPercent ?: 15L,
                deadlineEpochMs = deadlineMs,
                reminderEnabled = existingProj?.reminderEnabled ?: true,
                activeDesignOption = "${inp.structuralSystem.label} (${inp.roofType.label})".take(120),
                syncStatus = "PENDING",
                updatedAtMs = System.currentTimeMillis()
            )
            repository.saveProject(projectEntity)
            _selectedProjectId.value = projectId

            DeadlineReminderScheduler.scheduleProjectReminders(
                context = context,
                projectId = projectId,
                projectName = projectEntity.name,
                deadlineEpochMs = projectEntity.deadlineEpochMs,
                progressPercent = projectEntity.progressPercent,
                enabled = projectEntity.reminderEnabled
            )

            // Persist all 4 SNI structural elements
            design.structuralElements.forEachIndexed { idx, el ->
                val calcType = when {
                    el.category.contains("Pondasi", ignoreCase = true) -> "FOOTING"
                    el.category.contains("Pelat", ignoreCase = true) -> "CONCRETE_SLAB"
                    el.category.contains("Kolom", ignoreCase = true) && inp.structuralSystem == DesignStructuralSystem.BAJA_WF -> "STEEL_COLUMN"
                    el.category.contains("Balok", ignoreCase = true) && inp.structuralSystem != DesignStructuralSystem.BETON_SRPM -> "STEEL_BEAM"
                    el.category.contains("Kolom", ignoreCase = true) -> "CONCRETE_COLUMN"
                    else -> "CONCRETE_BEAM"
                }
                repository.saveCalculation(
                    CalculationEntity(
                        id = "calc_${projectId}_des_$idx",
                        userId = currentUserId,
                        projectId = projectId,
                        calcType = calcType,
                        title = el.elementTitle.take(120),
                        sniCode = el.sniCode.take(60),
                        inputSummary = "${inp.floors} Lt, Tapak ${design.footprintSqm.toInt()}m², ${el.dimensionOrProfile}".take(600),
                        resultSummary = el.reinforcementOrConnection.take(600),
                        safetyRatio = el.safetyRatio.coerceIn(0.0, 100.0),
                        status = el.status,
                        estimatedCostIdr = el.unitCostIdr.coerceAtLeast(0.0),
                        syncStatus = "PENDING",
                        updatedAtMs = System.currentTimeMillis()
                    )
                )
            }

            // Persist division-grouped RAB estimates to Financial Ledger (conforming to firestore.rules)
            val grouped = design.rabItems.groupBy { it.divisionCode to it.divisionName }
            grouped.entries.forEachIndexed { idx, (divKey, items) ->
                val divTotal = items.sumOf { it.totalPriceIdr }
                repository.saveTransaction(
                    TransactionEntity(
                        id = "tx_rab_${projectId}_${divKey.first}_$idx",
                        userId = currentUserId,
                        projectId = projectId,
                        title = "RAB Div.${divKey.first}: ${divKey.second}".take(120),
                        txType = "RAB_ESTIMATE",
                        category = "MATERIAL",
                        amountIdr = divTotal,
                        dateEpochMs = System.currentTimeMillis(),
                        notes = "${items.size} item AHSP Permen PUPR 8/2023 (${inp.projectName})".take(300),
                        syncStatus = "PENDING",
                        updatedAtMs = System.currentTimeMillis()
                    )
                )
            }

            // Also save Overhead + PPN 11% entry so ledger matches Grand Total RAB
            repository.saveTransaction(
                TransactionEntity(
                    id = "tx_rab_${projectId}_TAX",
                    userId = currentUserId,
                    projectId = projectId,
                    title = "RAB Jasa Kontraktor (10%) & PPN (11%)".take(120),
                    txType = "RAB_ESTIMATE",
                    category = "PERIZINAN",
                    amountIdr = design.overheadProfit10Idr + design.ppn11Idr,
                    dateEpochMs = System.currentTimeMillis(),
                    notes = "Overhead & Profit + PPN 11% dari desain SNI".take(300),
                    syncStatus = "PENDING",
                    updatedAtMs = System.currentTimeMillis()
                )
            )

            _syncMessage.value = "Desain SNI & RAB lengkap (${design.rabItems.size} item) tersimpan ke proyek '${projectEntity.name}'!"
        }
    }

    fun activeGeometrySpec(): BuildingGeometrySpec {
        val design = fullDesignResult.value
        val proj = activeProject.value
        val activeDesignOpt = floorDesigns.value.firstOrNull { it.selected }
        val baseSpec = design.geometrySpec
        return when {
            activeDesignOpt != null -> baseSpec.copy(
                projectName = activeDesignOpt.designName.substringBefore(":").ifBlank { baseSpec.projectName }
            )
            proj != null && proj.name != design.input.projectName -> baseSpec.copy(
                projectName = proj.name,
                floors = proj.floors.toInt().coerceIn(1, 8),
                totalAreaSqm = proj.areaSqm
            )
            else -> baseSpec
        }
    }

    fun requestPhotorealisticRender(
        atmosphere: AtmospherePreset,
        cameraMode: CameraPathMode,
        renderEngine: RenderEngineMode = RenderEngineMode.D5_RAYTRACE
    ) {
        val spec = activeGeometrySpec()
        viewModelScope.launch {
            _photorealisticRenderState.value = AiUiState.Loading
            try {
                val bmp = aiRepository.generatePhotorealisticRender(
                    spec = spec,
                    atmosphere = atmosphere,
                    cameraAngleLabel = cameraMode.label,
                    renderEngine = renderEngine
                )
                _photorealisticRenderState.value = AiUiState.Success(bmp)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI photorealistic render timed out", e)
                _photorealisticRenderState.value = AiUiState.Error("Render fotorealistis AI melebihi batas waktu (60 detik). Coba lagi.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI photorealistic render failed", e)
                _photorealisticRenderState.value = AiUiState.Error(
                    e.localizedMessage ?: "Render fotorealistis AI gagal. Pastikan billing & App Check aktif."
                )
            }
        }
    }

    fun exportWalkthroughVideo(
        context: Context,
        atmosphere: AtmospherePreset,
        cameraMode: CameraPathMode,
        sunAzimuthDeg: Float,
        renderEngine: RenderEngineMode = RenderEngineMode.D5_RAYTRACE
    ) {
        val spec = activeGeometrySpec()
        val aiBitmap = (photorealisticRenderState.value as? AiUiState.Success)?.data
        viewModelScope.launch {
            _videoExportState.value = VideoExportUiState.Encoding(0.02f)
            try {
                val uri = RealVideoExporter.exportWalkthroughMp4(
                    context = context,
                    spec = spec,
                    atmosphere = atmosphere,
                    cameraMode = cameraMode,
                    sunAzimuthDeg = sunAzimuthDeg,
                    aiRenderBitmap = aiBitmap,
                    renderEngine = renderEngine,
                    onProgress = { prog ->
                        _videoExportState.value = VideoExportUiState.Encoding(prog)
                    }
                )
                _videoExportState.value = VideoExportUiState.Success(uri)
                _syncMessage.value = "Video walkthrough HD MP4 berhasil dirender & siap dibagikan!"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Video walkthrough export failed", e)
                _videoExportState.value = VideoExportUiState.Error(
                    e.localizedMessage ?: "Gagal merender video MP4 pada perangkat ini."
                )
            }
        }
    }
}
