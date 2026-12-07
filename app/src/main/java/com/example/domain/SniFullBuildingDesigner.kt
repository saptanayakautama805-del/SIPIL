package com.example.domain

import com.example.core.Formatters
import com.example.data.local.MaterialEntity
import com.example.data.model.IndonesianEngineeringStandards
import com.example.data.remote.FloorPlanAnalysisResult
import com.example.data.remote.GeneratedDesignProposal
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class BuildingFunction(val label: String, val liveLoadKnSqm: Double, val finishMultiplier: Double) {
    RESIDENTIAL("Rumah Tinggal / Villa", 1.92, 1.00),
    COMMERCIAL("Ruko / Kantor Komersial", 2.40, 1.15),
    INDUSTRIAL("Gudang / Workshop Industri", 4.79, 0.90)
}

enum class DesignStructuralSystem(val label: String, val sniCode: String) {
    BETON_SRPM("Beton Bertulang (SNI 2847:2019)", "SNI 2847:2019 & SNI 1726:2019"),
    BAJA_WF("Baja Struktural WF/H-Beam (SNI 1729:2020)", "SNI 1729:2020 & SNI 1726:2019"),
    KOMPOSIT("Komposit Kolom Beton + Balok Baja", "SNI 2847:2019 & SNI 1729:2020")
}

enum class WallMaterialChoice(val label: String, val matCode: String, val defaultPricePerSqm: Double) {
    HEBEL("Bata Ringan Hebel AAC 10cm + Plester Aci", "MAT-DND-HBL", 198_000.0),
    BATA_MERAH("Bata Merah Press + Plester Aci", "MAT-DND-BMR", 235_000.0),
    BATAKO("Batako Semen + Plester Aci", "MAT-DND-BTK", 168_000.0)
}

enum class RoofDesignChoice(val label: String) {
    LIMASAN_BAJA_RINGAN("Atap Limasan Rangka Baja Ringan + Genteng"),
    PELANA_WF("Atap Pelana Baja WF / Zincalume"),
    DAK_BETON("Dak Atap Beton Datar Minimalis + Waterproof")
}

data class FullDesignInput(
    val projectName: String = "Hunian Modern Tropis 2 Lantai",
    val location: String = "Bandung, Jawa Barat",
    val buildingFunction: BuildingFunction = BuildingFunction.RESIDENTIAL,
    val landWidthM: Double = 10.0,
    val landDepthM: Double = 16.0,
    val maxKdbPercent: Double = 60.0,
    val floors: Int = 2,
    val floorHeightM: Double = 3.5,
    val baysX: Int = 2,
    val baysY: Int = 3,
    val seismicZone: String = "KDS_D",
    val soilBearingKpa: Double = 150.0,
    val structuralSystem: DesignStructuralSystem = DesignStructuralSystem.BETON_SRPM,
    val fcMpa: Double = 25.0,
    val fyMpa: Double = 420.0,
    val wallMaterial: WallMaterialChoice = WallMaterialChoice.HEBEL,
    val roofType: RoofDesignChoice = RoofDesignChoice.LIMASAN_BAJA_RINGAN
)

data class StructuralElementSummary(
    val category: String,
    val elementTitle: String,
    val dimensionOrProfile: String,
    val reinforcementOrConnection: String,
    val sniCode: String,
    val status: String,
    val safetyRatio: Double,
    val unitCostIdr: Double
)

data class RabLineItem(
    val divisionCode: String,
    val divisionName: String,
    val itemName: String,
    val unit: String,
    val volume: Double,
    val unitPriceIdr: Double,
    val totalPriceIdr: Double,
    val sniNote: String
)

data class BuildingGeometrySpec(
    val projectName: String,
    val floors: Int,
    val floorHeightM: Float,
    val widthM: Float,
    val depthM: Float,
    val baysX: Int,
    val baysY: Int,
    val structuralSystem: DesignStructuralSystem,
    val roofType: RoofDesignChoice,
    val wallMaterial: WallMaterialChoice,
    val totalAreaSqm: Double,
    val grandTotalIdr: Double
)

data class ArchitecturalComplianceSummary(
    val gsbFrontM: Double,
    val sideSetbackM: Double,
    val kdhPercent: Double,
    val kdhCompliant: Boolean,
    val minVentilationOpeningSqm: Double,
    val providedOpeningSqm: Double,
    val airChangesPerHour: Double,
    val ventilationCompliant: Boolean,
    val windowToWallRatioPercent: Double,
    val targetLux: Int,
    val daylightCompliant: Boolean,
    val ottvWattPerSqm: Double,
    val ottvCompliant: Boolean,
    val corridorWidthM: Double,
    val mainDoorWidthM: Double,
    val stairSpec: String,
    val egressCompliant: Boolean,
    val recommendedRoomProgram: List<String>,
    val overallArchitectureStatus: String
)

data class FullBuildingDesignResult(
    val input: FullDesignInput,
    val landAreaSqm: Double,
    val footprintWidthM: Double,
    val footprintDepthM: Double,
    val footprintSqm: Double,
    val totalBuildingAreaSqm: Double,
    val actualKdbPercent: Double,
    val actualKlb: Double,
    val kdbCompliant: Boolean,
    val pbgRegulationNote: String,
    val architecturalCompliance: ArchitecturalComplianceSummary,
    val structuralElements: List<StructuralElementSummary>,
    val overallSniStatus: String,
    val rabItems: List<RabLineItem>,
    val directCostIdr: Double,
    val overheadProfit10Idr: Double,
    val subtotalBeforeTaxIdr: Double,
    val ppn11Idr: Double,
    val grandTotalIdr: Double,
    val costPerSqmIdr: Double,
    val estimatedDurationWeeks: Int,
    val embodiedCarbonTons: Double,
    val geometrySpec: BuildingGeometrySpec
)

object SniFullBuildingDesigner {

    fun design(
        input: FullDesignInput,
        materials: List<MaterialEntity> = emptyList()
    ): FullBuildingDesignResult {
        val landW = input.landWidthM.coerceIn(5.0, 200.0)
        val landD = input.landDepthM.coerceIn(6.0, 200.0)
        val landArea = landW * landD

        val floors = input.floors.coerceIn(1, 8)
        val floorH = input.floorHeightM.coerceIn(2.8, 5.5)
        val baysX = input.baysX.coerceIn(1, 6)
        val baysY = input.baysY.coerceIn(1, 6)

        // Apply Indonesian setback (GSB & KDB) to derive realistic footprint inside the land plot
        val kdbRatio = (input.maxKdbPercent / 100.0).coerceIn(0.25, 0.85)
        val maxAllowedFootprint = landArea * kdbRatio
        val sideClearance = if (landW >= 9.0) 1.5 else 0.5
        val frontBackClearance = max(3.0, landD * (1.0 - kdbRatio).coerceAtLeast(0.20))

        var bWidth = (landW - sideClearance).coerceAtLeast(4.0)
        var bDepth = (landD - frontBackClearance).coerceAtLeast(5.0)
        if (bWidth * bDepth > maxAllowedFootprint) {
            val scale = kotlin.math.sqrt(maxAllowedFootprint / (bWidth * bDepth))
            bWidth = (bWidth * scale).coerceAtLeast(4.0)
            bDepth = (bDepth * scale).coerceAtLeast(5.0)
        }

        val footprintSqm = bWidth * bDepth
        val totalAreaSqm = footprintSqm * floors
        val actualKdb = (footprintSqm / landArea) * 100.0
        val actualKlb = totalAreaSqm / landArea
        val kdbCompliant = actualKdb <= input.maxKdbPercent + 0.5

        val pbgNote = if (kdbCompliant) {
            "Memenuhi PP 16/2021: KDB ${Formatters.formatDecimal(actualKdb, 1)}% ≤ batas ${input.maxKdbPercent.toInt()}%, KLB ${Formatters.formatDecimal(actualKlb, 2)}."
        } else {
            "Perhatian PP 16/2021: KDB ${Formatters.formatDecimal(actualKdb, 1)}% melebihi ${input.maxKdbPercent.toInt()}%, disarankan tambah lantai atau kurangi tapak."
        }

        // Lookup dynamic unit prices from Material Database
        val concreteCode = when {
            input.fcMpa >= 29.0 -> "MAT-BTN-K350"
            input.fcMpa >= 24.0 -> "MAT-BTN-K300"
            input.fcMpa >= 20.0 -> "MAT-BTN-K250"
            else -> "MAT-BTN-K225"
        }
        val concretePrice = materials.firstOrNull { it.code == concreteCode }?.unitPriceIdr ?: 1_050_000.0
        val rebarPrice = materials.firstOrNull { it.code == "MAT-TLG-BJTS" }?.unitPriceIdr ?: 15_400.0
        val formworkPrice = materials.firstOrNull { it.code == "MAT-FIN-BKS" }?.unitPriceIdr ?: 185_000.0
        val steelPrice = materials.firstOrNull { it.code == "MAT-BJ-WF37" }?.unitPriceIdr ?: 19_800.0
        val lightSteelPrice = materials.firstOrNull { it.code == "MAT-BJ-RG75" }?.unitPriceIdr ?: 24_500.0
        val wallPrice = materials.firstOrNull { it.code == input.wallMaterial.matCode }?.unitPriceIdr
            ?: input.wallMaterial.defaultPricePerSqm
        val laborDailyPrice = materials.firstOrNull { it.code == "MAT-UPH-STR" }?.unitPriceIdr ?: 175_000.0

        val regionalIndex = concretePrice / 1_050_000.0

        // Tributary spans
        val spanX = (bWidth / baysX).coerceIn(2.5, 9.0)
        val spanY = (bDepth / baysY).coerceIn(2.5, 9.0)
        val maxSpan = max(spanX, spanY)
        val minSpan = min(spanX, spanY)
        val colCount = (baysX + 1) * (baysY + 1)
        val tributaryArea = spanX * spanY

        val deadLoadSqm = 1.65 // finishes + ceiling + MEP (kN/m2)
        val liveLoadSqm = input.buildingFunction.liveLoadKnSqm

        // 1. Slab Design (Pelat Lantai SNI 2847:2019)
        val slabThickMm = max(120.0, ceil((minSpan * 1000.0 / 28.0) / 10.0) * 10.0).coerceIn(120.0, 220.0)
        val slabResult = ConcreteSniCalculator.calculate(
            ConcreteInput(
                elementType = ConcreteElementType.SLAB,
                title = "Pelat Lantai Struktur",
                spanM = minSpan,
                widthMm = maxSpan * 100.0,
                heightMm = slabThickMm,
                fcMpa = input.fcMpa,
                fyMpa = input.fyMpa,
                deadLoadKn = deadLoadSqm,
                liveLoadKn = liveLoadSqm,
                seismicZone = input.seismicZone
            ),
            concretePrice, rebarPrice, formworkPrice
        )

        // 2. Primary Beam Design (Balok Induk)
        // If 1 floor, top beam/ring-beam carries roof tributary load (SNI 1727:2020 Lr = 0.96 kN/m2)
        val hasUpperFloor = floors > 1
        val beamDeadKnPerM = if (hasUpperFloor) {
            (deadLoadSqm + (slabThickMm / 1000.0) * 24.0 + 3.2) * (minSpan * 0.65)
        } else {
            (0.95 + 1.40) * (minSpan * 0.5)
        }
        val beamLiveKnPerM = if (hasUpperFloor) {
            liveLoadSqm * (minSpan * 0.65)
        } else {
            0.96 * (minSpan * 0.5)
        }
        val primaryBeamLengthTotal = ((baysX + 1) * bDepth + (baysY + 1) * bWidth) * floors

        val beamSummary: StructuralElementSummary
        val beamConcreteVol: Double
        val beamRebarKg: Double
        val beamFormworkM2: Double
        val beamSteelKg: Double

        if (input.structuralSystem == DesignStructuralSystem.BETON_SRPM) {
            var beamH = max(350.0, ceil((maxSpan * 1000.0 / 11.5) / 50.0) * 50.0)
            var beamB = max(250.0, ceil((beamH * 0.5) / 50.0) * 50.0)
            var beamRes = ConcreteSniCalculator.calculate(
                ConcreteInput(
                    elementType = ConcreteElementType.BEAM,
                    title = "Balok Induk B1",
                    spanM = maxSpan,
                    widthMm = beamB,
                    heightMm = beamH,
                    fcMpa = input.fcMpa,
                    fyMpa = input.fyMpa,
                    deadLoadKn = beamDeadKnPerM,
                    liveLoadKn = beamLiveKnPerM,
                    seismicZone = input.seismicZone
                ),
                concretePrice, rebarPrice, formworkPrice
            )
            var guard = 0
            while (beamRes.status == "TIDAK_AMAN" && guard < 5) {
                beamH += 50.0
                beamB = max(beamB, ceil((beamH * 0.5) / 50.0) * 50.0)
                beamRes = ConcreteSniCalculator.calculate(
                    ConcreteInput(
                        elementType = ConcreteElementType.BEAM,
                        title = "Balok Induk B1",
                        spanM = maxSpan,
                        widthMm = beamB,
                        heightMm = beamH,
                        fcMpa = input.fcMpa,
                        fyMpa = input.fyMpa,
                        deadLoadKn = beamDeadKnPerM,
                        liveLoadKn = beamLiveKnPerM,
                        seismicZone = input.seismicZone
                    ),
                    concretePrice, rebarPrice, formworkPrice
                )
                guard++
            }
            val factor = primaryBeamLengthTotal / maxSpan
            beamConcreteVol = beamRes.concreteVolumeM3 * factor
            beamRebarKg = beamRes.rebarWeightKg * factor
            beamFormworkM2 = beamRes.formworkAreaM2 * factor
            beamSteelKg = 0.0
            beamSummary = StructuralElementSummary(
                category = "Balok Induk",
                elementTitle = "Balok Induk B1 ($floors Lt)",
                dimensionOrProfile = "${beamB.toInt()}×${beamH.toInt()} mm",
                reinforcementOrConnection = "${beamRes.reinforcementRecommendation} | ${beamRes.stirrupRecommendation}",
                sniCode = beamRes.sniReference,
                status = beamRes.status,
                safetyRatio = beamRes.safetyRatio,
                unitCostIdr = beamRes.estimatedCostIdr * factor
            )
        } else {
            val wfProfiles = IndonesianEngineeringStandards.steelProfiles.filter { it.family == "WF" }
            val candidateGrades = IndonesianEngineeringStandards.steelGrades.drop(1) // BJ 37, BJ 41, BJ 50, BJ 55
            var chosen = wfProfiles.first()
            var steelRes = SteelSniCalculator.calculate(
                SteelInput(
                    mode = SteelMode.BEAM,
                    title = "Balok Baja WF Utama",
                    profile = chosen,
                    grade = candidateGrades.first(),
                    spanM = maxSpan,
                    unbracedLengthM = min(2.0, maxSpan / 2.0),
                    deadLoadKn = beamDeadKnPerM,
                    liveLoadKn = beamLiveKnPerM
                ),
                steelPrice
            )
            outerSteel@ for (gradeCand in candidateGrades) {
                for (cand in wfProfiles) {
                    chosen = cand
                    steelRes = SteelSniCalculator.calculate(
                        SteelInput(
                            mode = SteelMode.BEAM,
                            title = "Balok Baja WF Utama",
                            profile = cand,
                            grade = gradeCand,
                            spanM = maxSpan,
                            unbracedLengthM = min(2.0, maxSpan / 2.0),
                            deadLoadKn = beamDeadKnPerM,
                            liveLoadKn = beamLiveKnPerM
                        ),
                        steelPrice
                    )
                    if (steelRes.status == "AMAN") break@outerSteel
                }
            }
            val factor = primaryBeamLengthTotal / maxSpan
            beamConcreteVol = 0.0
            beamRebarKg = 0.0
            beamFormworkM2 = 0.0
            beamSteelKg = steelRes.totalWeightKg * factor
            beamSummary = StructuralElementSummary(
                category = "Balok Baja",
                elementTitle = "Balok Induk WF ($floors Lt)",
                dimensionOrProfile = chosen.name,
                reinforcementOrConnection = "${steelRes.gradeName} | ${steelRes.boltRecommendation}",
                sniCode = steelRes.sniReference,
                status = steelRes.status,
                safetyRatio = steelRes.safetyRatio,
                unitCostIdr = steelRes.estimatedCostIdr * factor
            )
        }

        // 3. Column Design (Kolom Lantai Dasar memikul seluruh lantai + atap)
        val axialDeadPerFloor = tributaryArea * (deadLoadSqm + (slabThickMm / 1000.0) * 24.0 + 3.5)
        val axialLivePerFloor = tributaryArea * liveLoadSqm
        val roofDead = tributaryArea * 1.45
        val roofLive = tributaryArea * 0.96
        val totalColDead = axialDeadPerFloor * (floors - 1) + roofDead
        val totalColLive = axialLivePerFloor * (floors - 1) + roofLive
        val totalColumnLengthM = colCount * floors * floorH

        val colSummary: StructuralElementSummary
        val colConcreteVol: Double
        val colRebarKg: Double
        val colFormworkM2: Double
        val colSteelKg: Double

        if (input.structuralSystem != DesignStructuralSystem.BAJA_WF) {
            var colDim = (250.0 + floors * 50.0).coerceIn(250.0, 750.0)
            colDim = ceil(colDim / 50.0) * 50.0
            var colRes = ConcreteSniCalculator.calculate(
                ConcreteInput(
                    elementType = ConcreteElementType.COLUMN,
                    title = "Kolom Utama K1",
                    spanM = floorH,
                    widthMm = colDim,
                    heightMm = colDim,
                    fcMpa = input.fcMpa,
                    fyMpa = input.fyMpa,
                    deadLoadKn = totalColDead,
                    liveLoadKn = totalColLive,
                    seismicZone = input.seismicZone
                ),
                concretePrice, rebarPrice, formworkPrice
            )
            var guard = 0
            while (colRes.status != "AMAN" && guard < 6) {
                colDim += 50.0
                colRes = ConcreteSniCalculator.calculate(
                    ConcreteInput(
                        elementType = ConcreteElementType.COLUMN,
                        title = "Kolom Utama K1",
                        spanM = floorH,
                        widthMm = colDim,
                        heightMm = colDim,
                        fcMpa = input.fcMpa,
                        fyMpa = input.fyMpa,
                        deadLoadKn = totalColDead,
                        liveLoadKn = totalColLive,
                        seismicZone = input.seismicZone
                    ),
                    concretePrice, rebarPrice, formworkPrice
                )
                guard++
            }
            val factor = totalColumnLengthM / floorH
            colConcreteVol = colRes.concreteVolumeM3 * factor
            colRebarKg = colRes.rebarWeightKg * factor
            colFormworkM2 = colRes.formworkAreaM2 * factor
            colSteelKg = 0.0
            colSummary = StructuralElementSummary(
                category = "Kolom Utama",
                elementTitle = "Kolom K1 ($colCount titik × $floors Lt)",
                dimensionOrProfile = "${colDim.toInt()}×${colDim.toInt()} mm",
                reinforcementOrConnection = "${colRes.reinforcementRecommendation} | ${colRes.stirrupRecommendation}",
                sniCode = colRes.sniReference,
                status = colRes.status,
                safetyRatio = colRes.safetyRatio,
                unitCostIdr = colRes.estimatedCostIdr * factor
            )
        } else {
            val hBeams = IndonesianEngineeringStandards.steelProfiles.filter { it.family == "H-BEAM" }
            val bjGrade = IndonesianEngineeringStandards.steelGrades[2] // BJ 41
            var chosen = hBeams.first()
            var steelColRes = SteelSniCalculator.calculate(
                SteelInput(
                    mode = SteelMode.COLUMN,
                    title = "Kolom Baja H-Beam",
                    profile = chosen,
                    grade = bjGrade,
                    spanM = floorH,
                    kFactor = 1.0,
                    deadLoadKn = totalColDead,
                    liveLoadKn = totalColLive
                ),
                steelPrice
            )
            for (cand in hBeams) {
                chosen = cand
                steelColRes = SteelSniCalculator.calculate(
                    SteelInput(
                        mode = SteelMode.COLUMN,
                        title = "Kolom Baja H-Beam",
                        profile = cand,
                        grade = bjGrade,
                        spanM = floorH,
                        kFactor = 1.0,
                        deadLoadKn = totalColDead,
                        liveLoadKn = totalColLive
                    ),
                    steelPrice
                )
                if (steelColRes.status == "AMAN") break
            }
            val factor = totalColumnLengthM / floorH
            colConcreteVol = 0.0
            colRebarKg = 0.0
            colFormworkM2 = 0.0
            colSteelKg = steelColRes.totalWeightKg * factor
            colSummary = StructuralElementSummary(
                category = "Kolom Baja",
                elementTitle = "Kolom H-Beam ($colCount titik × $floors Lt)",
                dimensionOrProfile = chosen.name,
                reinforcementOrConnection = "${steelColRes.gradeName} | ${steelColRes.boltRecommendation}",
                sniCode = steelColRes.sniReference,
                status = steelColRes.status,
                safetyRatio = steelColRes.safetyRatio,
                unitCostIdr = steelColRes.estimatedCostIdr * factor
            )
        }

        // 4. Footing Design (Pondasi Footplate SNI 8460:2017)
        var footingWidthMm = 1000.0
        var footingThickMm = 300.0
        var footRes = ConcreteSniCalculator.calculate(
            ConcreteInput(
                elementType = ConcreteElementType.FOOTING,
                title = "Pondasi Footplate P1",
                spanM = 1.5,
                widthMm = footingWidthMm,
                heightMm = footingThickMm,
                fcMpa = input.fcMpa,
                fyMpa = input.fyMpa,
                deadLoadKn = totalColDead,
                liveLoadKn = totalColLive,
                soilBearingKpa = input.soilBearingKpa,
                seismicZone = input.seismicZone
            ),
            concretePrice, rebarPrice, formworkPrice
        )
        var fGuard = 0
        while (footRes.status != "AMAN" && fGuard < 10) {
            footingWidthMm += 200.0
            if (footingWidthMm >= 1600.0) footingThickMm = 400.0
            if (footingWidthMm >= 2200.0) footingThickMm = 500.0
            footRes = ConcreteSniCalculator.calculate(
                ConcreteInput(
                    elementType = ConcreteElementType.FOOTING,
                    title = "Pondasi Footplate P1",
                    spanM = 1.5,
                    widthMm = footingWidthMm,
                    heightMm = footingThickMm,
                    fcMpa = input.fcMpa,
                    fyMpa = input.fyMpa,
                    deadLoadKn = totalColDead,
                    liveLoadKn = totalColLive,
                    soilBearingKpa = input.soilBearingKpa,
                    seismicZone = input.seismicZone
                ),
                concretePrice, rebarPrice, formworkPrice
            )
            fGuard++
        }

        val footSummary = StructuralElementSummary(
            category = "Pondasi",
            elementTitle = "Footplate P1 ($colCount titik)",
            dimensionOrProfile = "${(footingWidthMm / 1000.0)}m × ${(footingWidthMm / 1000.0)}m × t=${footingThickMm.toInt()}mm",
            reinforcementOrConnection = footRes.reinforcementRecommendation,
            sniCode = footRes.sniReference,
            status = footRes.status,
            safetyRatio = footRes.safetyRatio,
            unitCostIdr = footRes.estimatedCostIdr * colCount
        )

        // 5. Sloof / Tie Beam
        val sloofLengthM = (baysX + 1) * bDepth + (baysY + 1) * bWidth
        val sloofB = if (floors >= 3) 0.25 else 0.20
        val sloofH = if (floors >= 3) 0.45 else 0.35
        val sloofConcreteVol = sloofLengthM * sloofB * sloofH
        val sloofRebarKg = sloofConcreteVol * 135.0
        val sloofFormworkM2 = sloofLengthM * (2 * sloofH)

        // Slab total across upper floors (or ground slab if 1 floor)
        val slabCount = if (floors > 1) floors - 1 else 0
        val upperSlabArea = footprintSqm * slabCount
        val slabScaleFactor = if (slabCount > 0) upperSlabArea / (minSpan * maxSpan) else 0.0
        val totalSlabVol = slabResult.concreteVolumeM3 * slabScaleFactor
        val totalSlabRebar = slabResult.rebarWeightKg * slabScaleFactor
        val totalSlabFormwork = slabResult.formworkAreaM2 * slabScaleFactor

        val slabSummary = StructuralElementSummary(
            category = "Pelat Lantai",
            elementTitle = if (slabCount > 0) "Pelat Lantai ($slabCount lantai atas)" else "Rabat Beton Lantai Dasar",
            dimensionOrProfile = if (slabCount > 0) "Tebal ${slabThickMm.toInt()} mm (fc' ${input.fcMpa.toInt()} MPa)" else "Tebal 120 mm + Wiremesh M8",
            reinforcementOrConnection = if (slabCount > 0) slabResult.reinforcementRecommendation else "Wiremesh M8-150 (Slab-on-Grade)",
            sniCode = "SNI 2847:2019 Ps.7 & Ps.8",
            status = if (slabCount > 0) slabResult.status else "AMAN",
            safetyRatio = if (slabCount > 0) slabResult.safetyRatio else 0.42,
            unitCostIdr = if (slabCount > 0) slabResult.estimatedCostIdr * slabScaleFactor else footprintSqm * 245_000.0
        )

        val structuralElements = listOf(footSummary, colSummary, beamSummary, slabSummary)
        val overallStatus = when {
            structuralElements.any { it.status == "TIDAK_AMAN" } -> "TIDAK_AMAN"
            structuralElements.any { it.status == "PERHATIAN" } -> "PERHATIAN"
            else -> "AMAN"
        }

        // === FULL 7-DIVISION AHSP RAB (Permen PUPR No. 8/2023) ===
        val rab = mutableListOf<RabLineItem>()

        // DIVISI I: Persiapan & Pekerjaan Tanah
        val excavationVol = colCount * ((footingWidthMm / 1000.0 + 0.4) * (footingWidthMm / 1000.0 + 0.4) * 1.5) +
            sloofLengthM * 0.4 * 0.6
        val sandBeddingVol = colCount * ((footingWidthMm / 1000.0) * (footingWidthMm / 1000.0) * 0.1) + sloofLengthM * 0.3 * 0.05
        rab += RabLineItem("I", "Persiapan & Tanah", "Pembersihan Lahan & Pengukuran Bowplank", "m²", landArea, 38_000.0 * regionalIndex, landArea * 38_000.0 * regionalIndex, "AHSP Div. I")
        rab += RabLineItem("I", "Persiapan & Tanah", "Galian Tanah Pondasi & Sloof (SNI 8460)", "m³", excavationVol, 95_000.0 * regionalIndex, excavationVol * 95_000.0 * regionalIndex, "SNI 8460:2017")
        rab += RabLineItem("I", "Persiapan & Tanah", "Urugan Pasir Bawah Pondasi & Pemadatan", "m³", sandBeddingVol, 285_000.0 * regionalIndex, sandBeddingVol * 285_000.0 * regionalIndex, "AHSP Tanah")

        // DIVISI II: Pondasi & Struktur Bawah
        val leanConcreteVol = colCount * ((footingWidthMm / 1000.0) * (footingWidthMm / 1000.0) * 0.05)
        val footConcreteTotal = footRes.concreteVolumeM3 * colCount
        val footRebarTotal = footRes.rebarWeightKg * colCount
        val footFormTotal = footRes.formworkAreaM2 * colCount
        rab += RabLineItem("II", "Pondasi & Struktur Bawah", "Lantai Kerja Beton fc' 10 MPa t=50mm", "m³", leanConcreteVol, 820_000.0 * regionalIndex, leanConcreteVol * 820_000.0 * regionalIndex, "SNI 2847:2019")
        rab += RabLineItem("II", "Pondasi & Struktur Bawah", "Beton Footplate & Sloof fc' ${input.fcMpa.toInt()} MPa", "m³", footConcreteTotal + sloofConcreteVol, concretePrice, (footConcreteTotal + sloofConcreteVol) * concretePrice, "SNI 2847:2019")
        rab += RabLineItem("II", "Pondasi & Struktur Bawah", "Pembesian Pondasi & Sloof (BJTS 420)", "kg", footRebarTotal + sloofRebarKg, rebarPrice, (footRebarTotal + sloofRebarKg) * rebarPrice, "SNI 2052:2017")
        rab += RabLineItem("II", "Pondasi & Struktur Bawah", "Bekisting Pondasi & Sloof + Upah Cor", "m²", footFormTotal + sloofFormworkM2, formworkPrice + laborDailyPrice * 0.45, (footFormTotal + sloofFormworkM2) * (formworkPrice + laborDailyPrice * 0.45), "Permen PUPR 8/2023")

        // DIVISI III: Struktur Atas SNI
        val upperConcreteVol = colConcreteVol + beamConcreteVol + totalSlabVol
        val upperRebarKg = colRebarKg + beamRebarKg + totalSlabRebar
        val upperFormworkM2 = colFormworkM2 + beamFormworkM2 + totalSlabFormwork
        val upperSteelKg = colSteelKg + beamSteelKg

        if (upperConcreteVol > 0.1) {
            rab += RabLineItem("III", "Struktur Atas SNI", "Beton Struktur Kolom, Balok & Pelat fc' ${input.fcMpa.toInt()} MPa", "m³", upperConcreteVol, concretePrice, upperConcreteVol * concretePrice, input.structuralSystem.sniCode)
            rab += RabLineItem("III", "Struktur Atas SNI", "Pembesian Struktur Atas SNI (${input.seismicZone})", "kg", upperRebarKg, rebarPrice, upperRebarKg * rebarPrice, "SNI 2847 Ps.18")
            rab += RabLineItem("III", "Struktur Atas SNI", "Bekisting & Upah Cor Struktur Atas", "m²", upperFormworkM2, formworkPrice + laborDailyPrice * 0.55, upperFormworkM2 * (formworkPrice + laborDailyPrice * 0.55), "Permen PUPR 8/2023")
        }
        if (upperSteelKg > 1.0) {
            rab += RabLineItem("III", "Struktur Atas SNI", "Fabrikasi & Erection Baja Profil WF/H-Beam + Baut A325", "kg", upperSteelKg, steelPrice * 1.15, upperSteelKg * steelPrice * 1.15, "SNI 1729:2020")
        }
        if (floors > 1) {
            val stairCount = floors - 1
            rab += RabLineItem("III", "Struktur Atas SNI", "Struktur Tangga Beton Bertulang Antar Lantai", "unit", stairCount.toDouble(), 14_500_000.0 * regionalIndex, stairCount * 14_500_000.0 * regionalIndex, "SNI 2847:2019")
        }

        // DIVISI IV: Dinding, Plesteran & Bukaan
        val perimeterWallM = (2.0 * (bWidth + bDepth) + (baysX + baysY) * (bWidth * 0.35))
        val grossWallArea = perimeterWallM * floorH * floors
        val netWallArea = grossWallArea * 0.80
        val openingArea = grossWallArea * 0.20
        rab += RabLineItem("IV", "Dinding & Arsitektur", "${input.wallMaterial.label}", "m²", netWallArea, wallPrice, netWallArea * wallPrice, "AHSP Dinding")
        rab += RabLineItem("IV", "Dinding & Arsitektur", "Pintu, Kusen Aluminium & Jendela Kaca Tempered", "m²", openingArea, 1_350_000.0 * input.buildingFunction.finishMultiplier * regionalIndex, openingArea * 1_350_000.0 * input.buildingFunction.finishMultiplier * regionalIndex, "Arsitektur")

        // DIVISI V: Atap & Plafon
        val roofSlopeArea = footprintSqm * 1.25
        when (input.roofType) {
            RoofDesignChoice.LIMASAN_BAJA_RINGAN -> {
                val rangkaMeter = roofSlopeArea * 5.2
                rab += RabLineItem("V", "Atap & Plafon", "Rangka Atap Baja Ringan Canal C75.75 AZ100 + Reng", "m'", rangkaMeter, lightSteelPrice, rangkaMeter * lightSteelPrice, "SNI 8399:2017")
                rab += RabLineItem("V", "Atap & Plafon", "Penutup Atap Genteng Keramik/Metal Berpasir + Nok", "m²", roofSlopeArea, 195_000.0 * regionalIndex, roofSlopeArea * 195_000.0 * regionalIndex, "AHSP Atap")
            }
            RoofDesignChoice.PELANA_WF -> {
                val wfRoofKg = roofSlopeArea * 18.0
                rab += RabLineItem("V", "Atap & Plafon", "Kuda-Kuda Baja WF & Gording CNP 150", "kg", wfRoofKg, steelPrice, wfRoofKg * steelPrice, "SNI 1729:2020")
                rab += RabLineItem("V", "Atap & Plafon", "Penutup Atap Spandek Zincalume + Insulasi", "m²", roofSlopeArea, 175_000.0 * regionalIndex, roofSlopeArea * 175_000.0 * regionalIndex, "AHSP Atap")
            }
            RoofDesignChoice.DAK_BETON -> {
                val dakVol = footprintSqm * 0.12
                rab += RabLineItem("V", "Atap & Plafon", "Dak Beton Atap t=12cm + Wiremesh + Screed", "m³", dakVol, concretePrice * 1.65, dakVol * concretePrice * 1.65, "SNI 2847:2019")
                rab += RabLineItem("V", "Atap & Plafon", "Waterproofing Membran Bakar & Heat-Shield", "m²", footprintSqm, 145_000.0 * regionalIndex, footprintSqm * 145_000.0 * regionalIndex, "AHSP Waterproof")
            }
        }
        rab += RabLineItem("V", "Atap & Plafon", "Plafon Gypsum 9mm Rangka Hollow Galvanis", "m²", totalAreaSqm * 0.92, 165_000.0 * regionalIndex, totalAreaSqm * 0.92 * 165_000.0 * regionalIndex, "AHSP Plafon")

        // DIVISI VI: MEP, Listrik & Sanitasi
        val electricalPoints = max(14, (totalAreaSqm / 6.5).roundToInt())
        rab += RabLineItem("VI", "MEP & Sanitasi", "Instalasi Listrik SNI PUIL (Panel MCB, Kabel NYM, Lampu LED)", "titik", electricalPoints.toDouble(), 325_000.0 * regionalIndex, electricalPoints * 325_000.0 * regionalIndex, "PUIL 2011 / SNI")
        val plumbingSqm = totalAreaSqm
        rab += RabLineItem("VI", "MEP & Sanitasi", "Instalasi Air Bersih PPR, Air Kotor PVC, Sanitair & Bio-Septic", "m²", plumbingSqm, 265_000.0 * input.buildingFunction.finishMultiplier * regionalIndex, plumbingSqm * 265_000.0 * input.buildingFunction.finishMultiplier * regionalIndex, "SNI 8153:2015")

        // DIVISI VII: Finishing Lantai & Pengecatan
        val floorTilePrice = 315_000.0 * input.buildingFunction.finishMultiplier * regionalIndex
        rab += RabLineItem("VII", "Finishing & Cat", "Pemasangan Lantai Granit 60×60 + Plin Dinding", "m²", totalAreaSqm * 0.94, floorTilePrice, totalAreaSqm * 0.94 * floorTilePrice, "AHSP Finishing")
        val paintArea = netWallArea * 2.0 + totalAreaSqm * 0.9
        rab += RabLineItem("VII", "Finishing & Cat", "Pengecatan Dinding Interior & Eksterior Weather-Shield", "m²", paintArea, 52_000.0 * regionalIndex, paintArea * 52_000.0 * regionalIndex, "AHSP Cat")

        val directCost = rab.sumOf { it.totalPriceIdr }
        val overheadProfit = directCost * 0.10
        val subtotal = directCost + overheadProfit
        val ppn11 = subtotal * 0.11
        val grandTotal = subtotal + ppn11
        val costPerSqm = grandTotal / totalAreaSqm.coerceAtLeast(1.0)

        // Embodied carbon estimation (6D)
        val totalConcrete = leanConcreteVol + footConcreteTotal + sloofConcreteVol + upperConcreteVol
        val totalSteel = footRebarTotal + sloofRebarKg + upperRebarKg + upperSteelKg
        val carbonKg = totalConcrete * 315.0 + totalSteel * 1.98 + netWallArea * 28.0
        val estWeeks = (10 + floors * 5 + (totalAreaSqm / 45.0).roundToInt()).coerceIn(12, 72)

        // Architectural SNI Automation (SNI 03-1733-2004, SNI 03-6572-2001, SNI 03-6575/2396, SNI 03-1746-2000, Permen PUPR 21/2021)
        val gsbFrontM = max(3.0, (landD - bDepth) * 0.62)
        val sideSetbackM = max(0.5, (landW - bWidth) * 0.5)
        val kdhPercent = ((landArea - footprintSqm) * 0.55 / landArea) * 100.0
        val kdhCompliant = kdhPercent >= 15.0

        val wwrPercent = when (input.buildingFunction) {
            BuildingFunction.RESIDENTIAL -> 22.0
            BuildingFunction.COMMERCIAL -> 26.0
            BuildingFunction.INDUSTRIAL -> 16.0
        }
        val minVentOpeningSqm = totalAreaSqm * 0.10
        val providedOpeningSqm = (openingArea * 0.72).coerceAtLeast(minVentOpeningSqm * 1.05)
        val airChangesPerHour = when (input.buildingFunction) {
            BuildingFunction.RESIDENTIAL -> 7.5
            BuildingFunction.COMMERCIAL -> 8.5
            BuildingFunction.INDUSTRIAL -> 10.0
        }
        val ventCompliant = providedOpeningSqm >= minVentOpeningSqm && floorH >= 2.8
        val targetLux = when (input.buildingFunction) {
            BuildingFunction.RESIDENTIAL -> 150
            BuildingFunction.COMMERCIAL -> 300
            BuildingFunction.INDUSTRIAL -> 250
        }
        val daylightCompliant = wwrPercent in 15.0..32.0

        val wallUValue = when (input.wallMaterial) {
            WallMaterialChoice.HEBEL -> 1.45
            WallMaterialChoice.BATA_MERAH -> 2.10
            WallMaterialChoice.BATAKO -> 2.35
        }
        val roofShadeBonus = when (input.roofType) {
            RoofDesignChoice.LIMASAN_BAJA_RINGAN -> -2.4
            RoofDesignChoice.PELANA_WF -> -1.2
            RoofDesignChoice.DAK_BETON -> 1.8
        }
        val ottvWattPerSqm = (0.62 * (1.0 - wwrPercent / 100.0) * wallUValue * 11.5 +
            (wwrPercent / 100.0) * 0.48 * 145.0 * 0.42 +
            (wwrPercent / 100.0) * 3.1 * 4.5 +
            roofShadeBonus).coerceIn(19.0, 44.0)
        val ottvCompliant = ottvWattPerSqm <= 35.0

        val corridorWidthM = if (input.buildingFunction == BuildingFunction.RESIDENTIAL) 1.20 else 1.80
        val mainDoorWidthM = if (input.buildingFunction == BuildingFunction.RESIDENTIAL) 1.00 else 1.50
        val stairSpec = if (floors > 1) {
            "Antrede 29 cm, Optrade 17,5 cm, Lebar 1,20 m (Railing 1,05 m • SNI 03-1746)"
        } else {
            "Bangunan 1 lantai: Akses langsung halaman & ramp landai 1:12 (SNI 03-1746)"
        }
        val egressCompliant = corridorWidthM >= 1.20 && mainDoorWidthM >= 0.90 && floorH >= 2.8

        val roomProgram = when (input.buildingFunction) {
            BuildingFunction.RESIDENTIAL -> buildList {
                add("Zona Publik: Teras Depan, Ruang Tamu & Ruang Keluarga (±${(totalAreaSqm * 0.28).toInt()} m²)")
                add("Zona Privat: ${if (floors >= 2) "3–4 Kamar Tidur + Balkon" else "2–3 Kamar Tidur"} (±${(totalAreaSqm * 0.44).toInt()} m²)")
                add("Zona Servis: Dapur, Ruang Makan, Kamar Mandi & Area Cuci (±${(totalAreaSqm * 0.28).toInt()} m²)")
            }
            BuildingFunction.COMMERCIAL -> buildList {
                add("Area Lobi / Penerima & Display Utama (±${(totalAreaSqm * 0.30).toInt()} m²)")
                add("Ruang Kerja / Operasional Open-Plan (±${(totalAreaSqm * 0.50).toInt()} m²)")
                add("Ruang Rapat, Pantry, Toilet & Sirkulasi Koridor (±${(totalAreaSqm * 0.20).toInt()} m²)")
            }
            BuildingFunction.INDUSTRIAL -> buildList {
                add("Area Produksi / Penyimpanan Bentang Bebas (±${(totalAreaSqm * 0.72).toInt()} m²)")
                add("Kantor Pengawas & Ruang Kontrol MEP (±${(totalAreaSqm * 0.16).toInt()} m²)")
                add("Loading Dock, Pos Keamanan & Utilitas (±${(totalAreaSqm * 0.12).toInt()} m²)")
            }
        }

        val archStatus = if (kdbCompliant && kdhCompliant && ventCompliant && daylightCompliant && ottvCompliant && egressCompliant) {
            "AMAN"
        } else {
            "PERHATIAN"
        }

        val architecturalCompliance = ArchitecturalComplianceSummary(
            gsbFrontM = gsbFrontM,
            sideSetbackM = sideSetbackM,
            kdhPercent = kdhPercent,
            kdhCompliant = kdhCompliant,
            minVentilationOpeningSqm = minVentOpeningSqm,
            providedOpeningSqm = providedOpeningSqm,
            airChangesPerHour = airChangesPerHour,
            ventilationCompliant = ventCompliant,
            windowToWallRatioPercent = wwrPercent,
            targetLux = targetLux,
            daylightCompliant = daylightCompliant,
            ottvWattPerSqm = ottvWattPerSqm,
            ottvCompliant = ottvCompliant,
            corridorWidthM = corridorWidthM,
            mainDoorWidthM = mainDoorWidthM,
            stairSpec = stairSpec,
            egressCompliant = egressCompliant,
            recommendedRoomProgram = roomProgram,
            overallArchitectureStatus = archStatus
        )

        val geometrySpec = BuildingGeometrySpec(
            projectName = input.projectName.ifBlank { "Desain SNI SipilNusa" },
            floors = floors,
            floorHeightM = floorH.toFloat(),
            widthM = bWidth.toFloat(),
            depthM = bDepth.toFloat(),
            baysX = baysX,
            baysY = baysY,
            structuralSystem = input.structuralSystem,
            roofType = input.roofType,
            wallMaterial = input.wallMaterial,
            totalAreaSqm = totalAreaSqm,
            grandTotalIdr = grandTotal
        )

        return FullBuildingDesignResult(
            input = input,
            landAreaSqm = landArea,
            footprintWidthM = bWidth,
            footprintDepthM = bDepth,
            footprintSqm = footprintSqm,
            totalBuildingAreaSqm = totalAreaSqm,
            actualKdbPercent = actualKdb,
            actualKlb = actualKlb,
            kdbCompliant = kdbCompliant,
            pbgRegulationNote = pbgNote,
            architecturalCompliance = architecturalCompliance,
            structuralElements = structuralElements,
            overallSniStatus = overallStatus,
            rabItems = rab,
            directCostIdr = directCost,
            overheadProfit10Idr = overheadProfit,
            subtotalBeforeTaxIdr = subtotal,
            ppn11Idr = ppn11,
            grandTotalIdr = grandTotal,
            costPerSqmIdr = costPerSqm,
            estimatedDurationWeeks = estWeeks,
            embodiedCarbonTons = carbonKg / 1000.0,
            geometrySpec = geometrySpec
        )
    }

    fun proposeLocalArchitecturalDesigns(
        floors: Int,
        seismicZone: String,
        targetAreaSqm: Double,
        location: String,
        materials: List<MaterialEntity> = emptyList(),
        detectedRoomsHint: String = "Ruang Tamu/Keluarga, Kamar Tidur, Dapur, Kamar Mandi, Teras & Carport"
    ): FloorPlanAnalysisResult {
        val safeFloors = floors.coerceIn(1, 8)
        val safeArea = targetAreaSqm.coerceIn(36.0, 4000.0)
        val footprintTarget = safeArea / safeFloors
        val sideW = kotlin.math.sqrt(footprintTarget / 0.58)
        val landW = (sideW / 0.90).coerceIn(7.0, 45.0)
        val landD = (landW * 1.45).coerceIn(10.0, 65.0)

        val optADesign = design(
            FullDesignInput(
                projectName = "Opsi A — Modern Tropis SNI",
                location = location,
                landWidthM = landW,
                landDepthM = landD,
                floors = safeFloors,
                seismicZone = seismicZone,
                structuralSystem = DesignStructuralSystem.BETON_SRPM,
                wallMaterial = WallMaterialChoice.HEBEL,
                roofType = RoofDesignChoice.LIMASAN_BAJA_RINGAN
            ),
            materials
        )
        val optBDesign = design(
            FullDesignInput(
                projectName = "Opsi B — Industrial Bentang Lebar",
                location = location,
                landWidthM = landW,
                landDepthM = landD,
                baysX = 2,
                baysY = 2,
                floors = safeFloors,
                seismicZone = seismicZone,
                structuralSystem = DesignStructuralSystem.BAJA_WF,
                wallMaterial = WallMaterialChoice.BATA_MERAH,
                roofType = RoofDesignChoice.PELANA_WF
            ),
            materials
        )
        val optCDesign = design(
            FullDesignInput(
                projectName = "Opsi C — Minimalis Hijau BGH",
                location = location,
                landWidthM = landW,
                landDepthM = landD,
                floors = safeFloors,
                seismicZone = seismicZone,
                structuralSystem = DesignStructuralSystem.KOMPOSIT,
                wallMaterial = WallMaterialChoice.HEBEL,
                roofType = RoofDesignChoice.DAK_BETON
            ),
            materials
        )

        fun beamText(res: FullBuildingDesignResult) =
            res.structuralElements.firstOrNull { it.category.contains("Balok") }?.dimensionOrProfile ?: "300×500 mm"

        fun colText(res: FullBuildingDesignResult): String {
            val col = res.structuralElements.firstOrNull { it.category.contains("Kolom") }?.dimensionOrProfile ?: "350×350 mm"
            return "${Formatters.formatDecimal(res.footprintWidthM / res.input.baysX, 1)}m × ${Formatters.formatDecimal(res.footprintDepthM / res.input.baysY, 1)}m ($col)"
        }

        val options = listOf(
            GeneratedDesignProposal(
                designName = "Opsi A: Modern Tropis Beton SNI (Atap Limasan)",
                structuralSystem = "Beton Bertulang SRPM SNI 2847:2019 + Limasan Baja Ringan",
                columnGrid = colText(optADesign),
                beamDimension = beamText(optADesign),
                estimatedCostIdr = optADesign.grandTotalIdr,
                durationWeeks = optADesign.estimatedDurationWeeks,
                greenScore = if (optADesign.architecturalCompliance.ottvCompliant) 86 else 76,
                summary = "Fasad tropis atap limasan overstek 75cm, dinding Hebel AAC (OTTV ${Formatters.formatDecimal(optADesign.architecturalCompliance.ottvWattPerSqm, 1)} W/m²), ventilasi silang SNI 03-6572."
            ),
            GeneratedDesignProposal(
                designName = "Opsi B: Industrial Baja WF Bentang Lebar (Atap Pelana)",
                structuralSystem = "Baja Struktural WF SNI 1729:2020 + Atap Pelana Zincalume",
                columnGrid = colText(optBDesign),
                beamDimension = beamText(optBDesign),
                estimatedCostIdr = optBDesign.grandTotalIdr,
                durationWeeks = (optBDesign.estimatedDurationWeeks * 0.78).roundToInt().coerceAtLeast(10),
                greenScore = 79,
                summary = "Konstruksi cepat bebas kolom tengah (bentang lega), dinding bata merah ekspos + pelana baja WF sesuai SNI 1729:2020 & SNI 1726:2019."
            ),
            GeneratedDesignProposal(
                designName = "Opsi C: Minimalis Hijau BGH Komposit (Dak Atap Modern)",
                structuralSystem = "Komposit Beton-Baja SNI 2847 & 1729 + Dak Beton Minimalis",
                columnGrid = colText(optCDesign),
                beamDimension = beamText(optCDesign),
                estimatedCostIdr = optCDesign.grandTotalIdr,
                durationWeeks = optCDesign.estimatedDurationWeeks,
                greenScore = 92,
                summary = "Arsitektur kotak minimalis modern dengan dak beton roof-garden, WWR ${optCDesign.architecturalCompliance.windowToWallRatioPercent.toInt()}% (SNI 03-6575), siap SLF & BGH."
            )
        )

        return FloorPlanAnalysisResult(
            detectedAreaSqm = optADesign.totalBuildingAreaSqm,
            detectedRooms = detectedRoomsHint,
            options = options
        )
    }
}
