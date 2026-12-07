package com.example.domain

import com.example.data.local.MaterialEntity

enum class ComparisonScenario(val label: String, val unitLabel: String) {
    STRUCTURE_FRAME("Rangka Struktur Utama (per m² lantai)", "m²"),
    WALL_PARTITION("Dinding Penutup & Plesteran (per m² dinding)", "m²"),
    ROOF_TRUSS("Rangka Atap Bangunan (per m² atap)", "m²")
}

data class MaterialOptionComparison(
    val optionName: String,
    val materialSummary: String,
    val sniCode: String,
    val costPerUnitIdr: Double,
    val totalCostIdr: Double,
    val relativeDurationDays: Int,
    val carbonKgTotal: Double,
    val durabilityScore: Int,
    val pros: String
)

object MaterialComparator {

    fun compare(
        scenario: ComparisonScenario,
        volumeArea: Double,
        materials: List<MaterialEntity>
    ): List<MaterialOptionComparison> {
        val qty = volumeArea.coerceAtLeast(1.0)
        fun price(code: String, fallback: Double): Double =
            materials.firstOrNull { it.code == code }?.unitPriceIdr ?: fallback
        fun carbon(code: String, fallback: Double): Double =
            materials.firstOrNull { it.code == code }?.carbonKgPerUnit ?: fallback

        return when (scenario) {
            ComparisonScenario.STRUCTURE_FRAME -> {
                // Option 1: Beton Bertulang K-300 + BJTS 420
                val pBeton = price("MAT-BTN-K300", 1_050_000.0)
                val pBesi = price("MAT-TLG-BJTS", 15_400.0)
                val pBks = price("MAT-FIN-BKS", 185_000.0)
                val pUpah = price("MAT-UPH-STR", 175_000.0)
                // Typical per m2 floor: 0.24 m3 concrete, 32 kg rebar, 1.35 m2 formwork, 1.8 HOK
                val costConcretePerSqm = 0.24 * pBeton + 32.0 * pBesi + 1.35 * pBks + 1.8 * pUpah
                val carbonConcrete = qty * (0.24 * carbon("MAT-BTN-K300", 315.0) + 32.0 * carbon("MAT-TLG-BJTS", 1.92))

                // Option 2: Baja Profil WF BJ 37 + Bondec Slab
                val pWf37 = price("MAT-BJ-WF37", 19_800.0)
                val costSteelPerSqm = 46.0 * pWf37 + 0.12 * pBeton + 12.0 * pBesi + 0.9 * pUpah
                val carbonSteel = qty * (46.0 * carbon("MAT-BJ-WF37", 2.15) + 0.12 * carbon("MAT-BTN-K300", 315.0))

                // Option 3: Komposit Baja Ringan / Beton Pracetak K-350
                val pK350 = price("MAT-BTN-K350", 1_160_000.0)
                val costPrecastPerSqm = 0.20 * pK350 + 26.0 * pBesi + 0.65 * pBks + 1.1 * pUpah
                val carbonPrecast = qty * (0.20 * carbon("MAT-BTN-K350", 345.0) + 26.0 * 1.92)

                listOf(
                    MaterialOptionComparison(
                        optionName = "Beton Bertulang Konvensional (K-300)",
                        materialSummary = "Beton K-300 + Tulangan BJTS 420B + Bekisting",
                        sniCode = "SNI 2847:2019",
                        costPerUnitIdr = costConcretePerSqm,
                        totalCostIdr = costConcretePerSqm * qty,
                        relativeDurationDays = (qty * 0.45).toInt().coerceAtLeast(14),
                        carbonKgTotal = carbonConcrete,
                        durabilityScore = 92,
                        pros = "Tahan api tinggi, material mudah didapat di seluruh Indonesia"
                    ),
                    MaterialOptionComparison(
                        optionName = "Struktur Baja Profil WF (BJ 37)",
                        materialSummary = "Baja WF BJ37 (46 kg/m²) + Pelat Komposit",
                        sniCode = "SNI 1729:2020",
                        costPerUnitIdr = costSteelPerSqm,
                        totalCostIdr = costSteelPerSqm * qty,
                        relativeDurationDays = (qty * 0.24).toInt().coerceAtLeast(7),
                        carbonKgTotal = carbonSteel,
                        durabilityScore = 88,
                        pros = "Pemasangan 45% lebih cepat, bentang lebar tanpa kolom tengah"
                    ),
                    MaterialOptionComparison(
                        optionName = "Beton Mutu Tinggi Semi-Precast (K-350)",
                        materialSummary = "Precast K-350 + Tulangan D16 + Minim Bekisting",
                        sniCode = "SNI 2847:2019",
                        costPerUnitIdr = costPrecastPerSqm,
                        totalCostIdr = costPrecastPerSqm * qty,
                        relativeDurationDays = (qty * 0.30).toInt().coerceAtLeast(10),
                        carbonKgTotal = carbonPrecast,
                        durabilityScore = 95,
                        pros = "Kualitas pabrikasi konsisten, limbah bekisting jauh lebih rendah"
                    )
                )
            }

            ComparisonScenario.WALL_PARTITION -> {
                val pBata = price("MAT-DND-BMR", 235_000.0)
                val pHebel = price("MAT-DND-HBL", 198_000.0)
                val pBatako = price("MAT-DND-BTK", 168_000.0)
                listOf(
                    MaterialOptionComparison(
                        optionName = "Bata Merah Press + Plester Aci",
                        materialSummary = "Bata merah tanah liat bakar + spesi 1:4",
                        sniCode = "SNI 15-2094-2000",
                        costPerUnitIdr = pBata,
                        totalCostIdr = pBata * qty,
                        relativeDurationDays = (qty * 0.14).toInt().coerceAtLeast(5),
                        carbonKgTotal = qty * carbon("MAT-DND-BMR", 42.0),
                        durabilityScore = 90,
                        pros = "Kuat tekan lokal baik, tahan benturan & paku beban berat"
                    ),
                    MaterialOptionComparison(
                        optionName = "Bata Ringan Hebel AAC 10cm",
                        materialSummary = "Blok AAC presisi + mortar instan tipis",
                        sniCode = "SNI 8640:2018",
                        costPerUnitIdr = pHebel,
                        totalCostIdr = pHebel * qty,
                        relativeDurationDays = (qty * 0.07).toInt().coerceAtLeast(3),
                        carbonKgTotal = qty * carbon("MAT-DND-HBL", 24.5),
                        durabilityScore = 88,
                        pros = "Beban mati dinding 55% lebih ringan (bagus untuk gempa), pasang 2x lebih cepat"
                    ),
                    MaterialOptionComparison(
                        optionName = "Batako Semen Press",
                        materialSummary = "Batako semen berongga + plester aci",
                        sniCode = "SNI 03-0349-1989",
                        costPerUnitIdr = pBatako,
                        totalCostIdr = pBatako * qty,
                        relativeDurationDays = (qty * 0.09).toInt().coerceAtLeast(4),
                        carbonKgTotal = qty * carbon("MAT-DND-BTK", 31.0),
                        durabilityScore = 76,
                        pros = "Biaya awal paling ekonomis untuk pagar & gudang"
                    )
                )
            }

            ComparisonScenario.ROOF_TRUSS -> {
                val pBajaRingan = price("MAT-BJ-RG75", 24_500.0)
                val pWf = price("MAT-BJ-WF37", 19_800.0)
                val costLightSteel = 4.5 * pBajaRingan + 95_000.0
                val costWfRoof = 16.0 * pWf + 115_000.0
                listOf(
                    MaterialOptionComparison(
                        optionName = "Rangka Atap Baja Ringan C75.75",
                        materialSummary = "Profil Kanal C75 Galvalum AZ100 + Sekrup SDS",
                        sniCode = "SNI 8399:2017",
                        costPerUnitIdr = costLightSteel,
                        totalCostIdr = costLightSteel * qty,
                        relativeDurationDays = (qty * 0.06).toInt().coerceAtLeast(3),
                        carbonKgTotal = qty * 11.5,
                        durabilityScore = 86,
                        pros = "Anti rayap, ringan, ideal untuk rumah tinggal & bentang ≤ 10m"
                    ),
                    MaterialOptionComparison(
                        optionName = "Kuda-Kuda Baja WF + Gording CNP",
                        materialSummary = "Rangka baja WF 150/200 + Gording CNP 150",
                        sniCode = "SNI 1729:2020",
                        costPerUnitIdr = costWfRoof,
                        totalCostIdr = costWfRoof * qty,
                        relativeDurationDays = (qty * 0.11).toInt().coerceAtLeast(6),
                        carbonKgTotal = qty * 34.4,
                        durabilityScore = 95,
                        pros = "Mampu menahan bentang > 15m, atap berat, atau beban panel surya besar"
                    )
                )
            }
        }
    }
}
