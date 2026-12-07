package com.example.domain

import com.example.data.local.ProjectEntity
import kotlin.math.roundToInt

data class ConstructionPhase7D(
    val phaseIndex: Int,
    val name: String,
    val discipline: String, // "Geoteknik", "Struktur Bawah", "Struktur Atas", "Arsitektur & MEP", "Serah Terima"
    val startWeek: Int,
    val endWeek: Int,
    val costWeightPercent: Double,
    val cumulativeCostPercent: Double,
    val carbonShareKg: Double,
    val maintenanceChecklist: String
)

data class LifecycleAsset7D(
    val component: String,
    val interval: String,
    val estimatedAnnualOpexIdr: Double,
    val inspectionTask: String
)

data class Bim7DSimulationPlan(
    val totalWeeks: Int,
    val totalBudgetIdr: Double,
    val embodiedCarbonTotalKg: Double,
    val carbonIntensityKgPerSqm: Double,
    val energyEfficiencyRating: String,
    val greenComplianceScore: Int,
    val phases: List<ConstructionPhase7D>,
    val lifecycleAssets: List<LifecycleAsset7D>
)

object Bim7DSimulator {

    fun buildSimulation(project: ProjectEntity?): Bim7DSimulationPlan {
        val area = project?.areaSqm ?: 160.0
        val floors = (project?.floors ?: 2L).toInt().coerceIn(1, 20)
        val budget = (project?.budgetPlanIdr ?: (area * 5_500_000.0)).coerceAtLeast(150_000_000.0)
        val totalWeeks = (14 + floors * 6 + (area / 120.0).toInt()).coerceIn(16, 104)

        val carbonPerSqm = when (project?.buildingType) {
            "INDUSTRIAL" -> 340.0
            "COMMERCIAL" -> 310.0
            "INFRASTRUCTURE" -> 380.0
            else -> 245.0
        }
        val totalCarbon = area * carbonPerSqm
        val greenScore = when {
            project?.activeDesignOption?.contains("Hijau", ignoreCase = true) == true -> 88
            project?.activeDesignOption?.contains("Baja", ignoreCase = true) == true -> 79
            else -> 74
        }
        val energyRating = if (greenScore >= 85) "Bangunan Hijau Utama (SNI 03-6389)" else "Standar Efisiensi Energi"

        fun w(frac: Double): Int = (totalWeeks * frac).roundToInt().coerceIn(1, totalWeeks)

        val phases = listOf(
            ConstructionPhase7D(
                phaseIndex = 1,
                name = "Pekerjaan Tanah & Pondasi",
                discipline = "Geoteknik (SNI 8460)",
                startWeek = 1,
                endWeek = w(0.18),
                costWeightPercent = 16.0,
                cumulativeCostPercent = 16.0,
                carbonShareKg = totalCarbon * 0.22,
                maintenanceChecklist = "Pantau drainase keliling pondasi & uji penurunan awal"
            ),
            ConstructionPhase7D(
                phaseIndex = 2,
                name = "Sloof & Kolom Lantai Dasar",
                discipline = "Struktur Utama (SNI 2847)",
                startWeek = w(0.18),
                endWeek = w(0.38),
                costWeightPercent = 22.0,
                cumulativeCostPercent = 38.0,
                carbonShareKg = totalCarbon * 0.28,
                maintenanceChecklist = "Uji kuat tekan silinder beton umur 7 & 28 hari"
            ),
            ConstructionPhase7D(
                phaseIndex = 3,
                name = "Balok, Pelat & Struktur Atas",
                discipline = "Struktur & Baja (SNI 1729)",
                startWeek = w(0.38),
                endWeek = w(0.62),
                costWeightPercent = 28.0,
                cumulativeCostPercent = 66.0,
                carbonShareKg = totalCarbon * 0.30,
                maintenanceChecklist = "Cek torsi baut sambungan baja & curing pelat 14 hari"
            ),
            ConstructionPhase7D(
                phaseIndex = 4,
                name = "Dinding, Rangka Atap & MEP",
                discipline = "Arsitektur & Utilitas",
                startWeek = w(0.62),
                endWeek = w(0.84),
                costWeightPercent = 21.0,
                cumulativeCostPercent = 87.0,
                carbonShareKg = totalCarbon * 0.14,
                maintenanceChecklist = "Tes tekanan pipa air bersih (hydrotest) & tahanan pentanahan listrik"
            ),
            ConstructionPhase7D(
                phaseIndex = 5,
                name = "Finishing, Komisioning & SLF",
                discipline = "7D Serah Terima & SLF",
                startWeek = w(0.84),
                endWeek = totalWeeks,
                costWeightPercent = 13.0,
                cumulativeCostPercent = 100.0,
                carbonShareKg = totalCarbon * 0.06,
                maintenanceChecklist = "Penerbitan dokumen As-Built Drawing & jadwal pemeliharaan berkala"
            )
        )

        val assets = listOf(
            LifecycleAsset7D("Struktur Beton & Kolom Utama", "Setiap 12 Bulan", budget * 0.002, "Inspeksi visual retak rambut, spalling, & kelembaban sloof"),
            LifecycleAsset7D("Sambungan Baja & Lapisan Anti Karat", "Setiap 24 Bulan", budget * 0.003, "Pengecekan kekencangan baut A325 & cat ulang zinchromate"),
            LifecycleAsset7D("Sistem Atap & Waterproofing Pelat", "Setiap 12 Bulan", budget * 0.004, "Pembersihan talang hujan & pemeriksaan membran kedap air"),
            LifecycleAsset7D("Panel Listrik, Pompa & Plumbing MEP", "Setiap 6 Bulan", budget * 0.005, "Thermal scan MCB, servis pompa booster & cek kebocoran pipa")
        )

        return Bim7DSimulationPlan(
            totalWeeks = totalWeeks,
            totalBudgetIdr = budget,
            embodiedCarbonTotalKg = totalCarbon,
            carbonIntensityKgPerSqm = carbonPerSqm,
            energyEfficiencyRating = energyRating,
            greenComplianceScore = greenScore,
            phases = phases,
            lifecycleAssets = assets
        )
    }
}
