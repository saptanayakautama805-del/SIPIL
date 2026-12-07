package com.example

import com.example.domain.Bim7DSimulator
import com.example.domain.BuildingFunction
import com.example.domain.ComparisonScenario
import com.example.domain.ConcreteElementType
import com.example.domain.ConcreteInput
import com.example.domain.ConcreteSniCalculator
import com.example.domain.DesignStructuralSystem
import com.example.domain.FullDesignInput
import com.example.domain.MaterialComparator
import com.example.domain.RoofDesignChoice
import com.example.domain.SniFullBuildingDesigner
import com.example.domain.SteelInput
import com.example.domain.SteelMode
import com.example.domain.SteelSniCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SniCalculatorsUnitTest {

    @Test
    fun concreteBeam_calculatesValidMomentAndSafetyRatio() {
        val result = ConcreteSniCalculator.calculate(
            ConcreteInput(
                elementType = ConcreteElementType.BEAM,
                spanM = 6.0,
                widthMm = 300.0,
                heightMm = 600.0,
                fcMpa = 25.0,
                fyMpa = 420.0,
                deadLoadKn = 15.0,
                liveLoadKn = 10.0,
                seismicZone = "KDS_D"
            )
        )
        assertEquals("AMAN", result.status)
        assertTrue(result.momentCapacityKnm > result.momentDemandKnm)
        assertTrue(result.seismicSystem.contains("SRPMK"))
        assertTrue(result.estimatedCostIdr > 0.0)
    }

    @Test
    fun steelBeam_lrfdCalculatesDeflectionAndCapacity() {
        val result = SteelSniCalculator.calculate(
            SteelInput(
                mode = SteelMode.BEAM,
                spanM = 6.0,
                unbracedLengthM = 2.0,
                deadLoadKn = 8.0,
                liveLoadKn = 6.0
            )
        )
        assertTrue(result.safetyRatio > 0.0)
        assertTrue(result.totalWeightKg > 100.0)
        assertTrue(result.deflectionLimitMm > 0.0)
    }

    @Test
    fun materialComparator_and_bim7d_produceCompletePlans() {
        val comparison = MaterialComparator.compare(
            ComparisonScenario.STRUCTURE_FRAME,
            160.0,
            emptyList()
        )
        assertEquals(3, comparison.size)
        val sim = Bim7DSimulator.buildSimulation(null)
        assertEquals(5, sim.phases.size)
        assertEquals(4, sim.lifecycleAssets.size)
    }

    @Test
    fun fullBuildingDesigner_generatesSniStructureAndComplete7DivisionRab() {
        val concreteRes = SniFullBuildingDesigner.design(
            FullDesignInput(
                projectName = "Rumah Uji SNI",
                landWidthM = 10.0,
                landDepthM = 16.0,
                maxKdbPercent = 60.0,
                floors = 2,
                seismicZone = "KDS_D",
                structuralSystem = DesignStructuralSystem.BETON_SRPM
            )
        )
        assertTrue(concreteRes.kdbCompliant)
        assertEquals(4, concreteRes.structuralElements.size)
        assertEquals("AMAN", concreteRes.overallSniStatus)
        assertTrue(concreteRes.rabItems.map { it.divisionCode }.toSet().containsAll(listOf("I", "II", "III", "IV", "V", "VI", "VII")))
        val expectedGrandTotal = concreteRes.directCostIdr + concreteRes.overheadProfit10Idr + concreteRes.ppn11Idr
        assertEquals(expectedGrandTotal, concreteRes.grandTotalIdr, 1.0)
        assertEquals(2, concreteRes.geometrySpec.floors)

        val steelRes = SniFullBuildingDesigner.design(
            FullDesignInput(
                projectName = "Gudang Baja WF",
                buildingFunction = BuildingFunction.INDUSTRIAL,
                landWidthM = 18.0,
                landDepthM = 30.0,
                floors = 1,
                structuralSystem = DesignStructuralSystem.BAJA_WF,
                roofType = RoofDesignChoice.PELANA_WF
            )
        )
        assertEquals("AMAN", steelRes.overallSniStatus)
        assertTrue(steelRes.rabItems.any { it.itemName.contains("Baja Profil") })
    }

    @Test
    fun architecturalCompliance_and_localFloorDesignProposals_areAutomated() {
        val res = SniFullBuildingDesigner.design(
            FullDesignInput(
                projectName = "Rumah Tropis BGH",
                landWidthM = 10.0,
                landDepthM = 16.0,
                maxKdbPercent = 60.0,
                floors = 2,
                floorHeightM = 3.5,
                seismicZone = "KDS_D"
            )
        )
        val arch = res.architecturalCompliance
        assertEquals("AMAN", arch.overallArchitectureStatus)
        assertTrue(arch.kdhPercent >= 15.0)
        assertTrue(arch.providedOpeningSqm >= arch.minVentilationOpeningSqm)
        assertTrue(arch.ottvWattPerSqm <= 35.0)
        assertTrue(arch.recommendedRoomProgram.isNotEmpty())

        val proposals = SniFullBuildingDesigner.proposeLocalArchitecturalDesigns(
            floors = 2,
            seismicZone = "KDS_D",
            targetAreaSqm = 140.0,
            location = "Bandung, Jawa Barat"
        )
        assertEquals(3, proposals.options.size)
        assertTrue(proposals.detectedAreaSqm >= 100.0)
        assertTrue(proposals.options.all { it.estimatedCostIdr > 0.0 && it.durationWeeks >= 10 })
    }
}
