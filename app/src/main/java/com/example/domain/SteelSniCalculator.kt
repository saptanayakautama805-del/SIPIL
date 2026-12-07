package com.example.domain

import com.example.core.Formatters
import com.example.data.model.IndonesianEngineeringStandards
import com.example.data.model.SteelGrade
import com.example.data.model.SteelProfile
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sqrt

enum class SteelMode(val label: String) {
    BEAM("Balok Lentur & Geser"),
    COLUMN("Kolom Aksial Tekan")
}

data class SteelInput(
    val mode: SteelMode = SteelMode.BEAM,
    val title: String = "Balok Baja WF Utama",
    val profile: SteelProfile = IndonesianEngineeringStandards.steelProfiles[2], // WF 250x125
    val grade: SteelGrade = IndonesianEngineeringStandards.steelGrades[1], // BJ 37
    val spanM: Double = 6.0,
    val unbracedLengthM: Double = 2.0,
    val kFactor: Double = 1.0,
    val deadLoadKn: Double = 10.0,
    val liveLoadKn: Double = 8.0
)

data class SteelResult(
    val title: String,
    val mode: SteelMode,
    val profileName: String,
    val gradeName: String,
    val sniReference: String,
    val status: String,
    val safetyRatio: Double,
    val compactnessStatus: String,
    val demandLabel: String,
    val capacityLabel: String,
    val deflectionMm: Double,
    val deflectionLimitMm: Double,
    val totalWeightKg: Double,
    val boltRecommendation: String,
    val estimatedCostIdr: Double,
    val steps: List<Pair<String, String>>
)

object SteelSniCalculator {
    private const val E_MPA = 200_000.0

    fun calculate(
        input: SteelInput,
        steelPricePerKg: Double = 19_800.0
    ): SteelResult {
        return when (input.mode) {
            SteelMode.BEAM -> calcSteelBeam(input, steelPricePerKg)
            SteelMode.COLUMN -> calcSteelColumn(input, steelPricePerKg)
        }
    }

    private fun calcSteelBeam(input: SteelInput, steelPricePerKg: Double): SteelResult {
        val p = input.profile
        val g = input.grade
        val fy = g.fyMpa
        val l = input.spanM.coerceAtLeast(1.0)
        val lbMm = input.unbracedLengthM.coerceIn(0.5, l) * 1000.0

        // Self-weight in kN/m
        val selfWeightKnM = (p.weightKgPerM * 9.81) / 1000.0
        val qu = 1.2 * (input.deadLoadKn + selfWeightKnM) + 1.6 * input.liveLoadKn
        val qService = input.deadLoadKn + selfWeightKnM + input.liveLoadKn

        val mu = (qu * l * l) / 8.0 // kNm
        val vu = (qu * l) / 2.0 // kN

        // Local buckling compactness (SNI 1729:2020 Table B4.1b)
        val lambdaF = (p.bfMm / 2.0) / p.tfMm
        val lambdaPf = 0.38 * sqrt(E_MPA / fy)
        val hWeb = p.dMm - 2.0 * p.tfMm
        val lambdaW = hWeb / p.twMm
        val lambdaPw = 3.76 * sqrt(E_MPA / fy)
        val isCompact = lambdaF <= lambdaPf && lambdaW <= lambdaPw
        val compactness = if (isCompact) "Penampang Kompak" else "Non-Kompak (Reduksi Lokal)"

        // Flexural capacity (Chapter F)
        val mpKnm = (fy * p.zxCm3) / 1000.0
        val lpMm = 1.76 * (p.ryCm * 10.0) * sqrt(E_MPA / fy)
        val lrMm = 4.5 * (p.ryCm * 10.0) * sqrt(E_MPA / fy)
        val mrKnm = 0.7 * fy * (p.zxCm3 * 0.88) / 1000.0
        val mnKnm = when {
            lbMm <= lpMm -> mpKnm
            lbMm <= lrMm -> min(mpKnm, mpKnm - (mpKnm - mrKnm) * ((lbMm - lpMm) / (lrMm - lpMm)))
            else -> min(mpKnm, mrKnm * (lrMm / lbMm).pow(1.4))
        }
        val compactFactor = if (isCompact) 1.0 else 0.88
        val phiMn = 0.90 * mnKnm * compactFactor

        // Shear capacity (Chapter G)
        val awMm2 = p.dMm * p.twMm
        val phiV = if (hWeb / p.twMm <= 2.24 * sqrt(E_MPA / fy)) 1.00 else 0.90
        val phiVn = phiV * (0.6 * fy * awMm2) / 1000.0

        // Serviceability deflection L/360
        val lMm = l * 1000.0
        val ixMm4 = p.ixCm4 * 10_000.0
        val wNPerMm = qService // 1 kN/m == 1 N/mm
        val deflectionMm = (5.0 * wNPerMm * lMm.pow(4)) / (384.0 * E_MPA * ixMm4)
        val deflectionLimit = lMm / 360.0

        val flexRatio = mu / phiMn.coerceAtLeast(0.1)
        val shearRatio = vu / phiVn.coerceAtLeast(0.1)
        val deflRatio = deflectionMm / deflectionLimit.coerceAtLeast(0.1)
        val maxRatio = max(flexRatio, max(shearRatio, deflRatio))

        val status = when {
            maxRatio <= 0.95 -> "AMAN"
            maxRatio <= 1.0 -> "PERHATIAN"
            else -> "TIDAK_AMAN"
        }

        val weightKg = p.weightKgPerM * l
        val costIdr = weightKg * steelPricePerKg * 1.12 // +12% sambungan & cat zinchromate
        val boltPairs = max(2, (vu / 45.0).toInt() + 1)

        val steps = listOf(
            "1. Klasifikasi Penampang (Bab B)" to "$compactness (λf=${Formatters.formatDecimal(lambdaF)} ≤ ${Formatters.formatDecimal(lambdaPf)})",
            "2. Beban Terfaktor (LRFD)" to "qu = ${Formatters.formatDecimal(qu)} kN/m | Mu = ${Formatters.formatDecimal(mu)} kNm | Vu = ${Formatters.formatDecimal(vu)} kN",
            "3. Kontrol Torsi Lateral (Bab F)" to "Lb = ${(lbMm / 1000.0)}m | Lp = ${Formatters.formatDecimal(lpMm / 1000.0)}m -> φMn = ${Formatters.formatDecimal(phiMn)} kNm",
            "4. Kontrol Geser (Bab G)" to "φVn = ${Formatters.formatDecimal(phiVn)} kN (φv = ${Formatters.formatDecimal(phiV)})",
            "5. Kontrol Lendutan (L/360)" to "Δ = ${Formatters.formatDecimal(deflectionMm)} mm (Izin = ${Formatters.formatDecimal(deflectionLimit)} mm)",
            "6. Berat & Sambungan" to "Berat = ${Formatters.formatDecimal(weightKg)} kg | Sambungan geser: ${boltPairs * 2} baut M16 A325"
        )

        return SteelResult(
            title = input.title,
            mode = input.mode,
            profileName = p.name,
            gradeName = "${g.code} (Fy=${g.fyMpa.toInt()} MPa)",
            sniReference = "SNI 1729:2020 (Metode DFBT/LRFD)",
            status = status,
            safetyRatio = maxRatio,
            compactnessStatus = compactness,
            demandLabel = "Mu = ${Formatters.formatDecimal(mu)} kNm | Δ = ${Formatters.formatDecimal(deflectionMm)} mm",
            capacityLabel = "φMn = ${Formatters.formatDecimal(phiMn)} kNm | φVn = ${Formatters.formatDecimal(phiVn)} kN",
            deflectionMm = deflectionMm,
            deflectionLimitMm = deflectionLimit,
            totalWeightKg = weightKg,
            boltRecommendation = "${boltPairs * 2}× Baut M16 ASTM A325 + Pelat Simpul 10mm",
            estimatedCostIdr = costIdr,
            steps = steps
        )
    }

    private fun calcSteelColumn(input: SteelInput, steelPricePerKg: Double): SteelResult {
        val p = input.profile
        val g = input.grade
        val fy = g.fyMpa
        val lMm = input.spanM.coerceAtLeast(2.0) * 1000.0
        val k = input.kFactor.coerceIn(0.5, 2.5)

        val selfWeightKn = (p.weightKgPerM * input.spanM * 9.81) / 1000.0
        val pu = 1.2 * (input.deadLoadKn + selfWeightKn) + 1.6 * input.liveLoadKn // kN

        val rMinMm = min(p.rxCm, p.ryCm) * 10.0
        val klr = (k * lMm) / rMinMm
        val fe = (PI * PI * E_MPA) / (klr * klr)
        val limitKlr = 4.71 * sqrt(E_MPA / fy)
        val fcr = if (klr <= limitKlr) {
            (0.658.pow(fy / fe)) * fy
        } else {
            0.877 * fe
        }
        val agMm2 = p.areaCm2 * 100.0
        val phiPn = (0.90 * fcr * agMm2) / 1000.0 // kN

        val ratio = pu / phiPn.coerceAtLeast(1.0)
        val slendernessOk = klr <= 200.0
        val status = when {
            ratio <= 0.85 && slendernessOk -> "AMAN"
            ratio <= 1.0 && slendernessOk -> "PERHATIAN"
            else -> "TIDAK_AMAN"
        }

        val weightKg = p.weightKgPerM * input.spanM
        val costIdr = weightKg * steelPricePerKg * 1.15

        val steps = listOf(
            "1. Beban Aksial Terfaktor" to "Pu = 1,2D + 1,6L = ${Formatters.formatDecimal(pu)} kN",
            "2. Kelangsingan Kolom (KL/r)" to "KL/r = ${Formatters.formatDecimal(klr)} (Batas SNI ≤ 200)",
            "3. Tegangan Kritis Tekuk (Bab E)" to "Fe = ${Formatters.formatDecimal(fe)} MPa -> Fcr = ${Formatters.formatDecimal(fcr)} MPa",
            "4. Kapasitas Tekan Desain" to "φPn = 0,90 × Fcr × Ag = ${Formatters.formatDecimal(phiPn)} kN",
            "5. Berat Profil & Baseplate" to "Berat = ${Formatters.formatDecimal(weightKg)} kg + 4× Angkur M20"
        )

        return SteelResult(
            title = input.title,
            mode = input.mode,
            profileName = p.name,
            gradeName = "${g.code} (Fy=${g.fyMpa.toInt()} MPa)",
            sniReference = "SNI 1729:2020 Bab E (Tekan)",
            status = status,
            safetyRatio = ratio,
            compactnessStatus = if (slendernessOk) "Kelangsingan Memenuhi (≤ 200)" else "Terlalu Langsing (> 200)",
            demandLabel = "Pu = ${Formatters.formatDecimal(pu)} kN",
            capacityLabel = "φPn = ${Formatters.formatDecimal(phiPn)} kN",
            deflectionMm = klr,
            deflectionLimitMm = 200.0,
            totalWeightKg = weightKg,
            boltRecommendation = "Baseplate 20mm + 4× Angkur Baut M20 A307",
            estimatedCostIdr = costIdr,
            steps = steps
        )
    }
}
