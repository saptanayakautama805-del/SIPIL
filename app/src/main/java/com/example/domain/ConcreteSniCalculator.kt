package com.example.domain

import com.example.core.Formatters
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

enum class ConcreteElementType(val label: String, val code: String) {
    BEAM("Balok Beton", "CONCRETE_BEAM"),
    COLUMN("Kolom Beton", "CONCRETE_COLUMN"),
    SLAB("Pelat Lantai", "CONCRETE_SLAB"),
    FOOTING("Pondasi Footplate", "FOOTING")
}

data class ConcreteInput(
    val elementType: ConcreteElementType = ConcreteElementType.BEAM,
    val title: String = "Balok Induk B1",
    val spanM: Double = 6.0,
    val widthMm: Double = 300.0,
    val heightMm: Double = 600.0,
    val coverMm: Double = 40.0,
    val fcMpa: Double = 25.0,
    val fyMpa: Double = 420.0,
    val deadLoadKn: Double = 18.0,   // kN/m (beam), kN (column/footing), kN/m2 (slab)
    val liveLoadKn: Double = 10.0,
    val soilBearingKpa: Double = 150.0,
    val seismicZone: String = "KDS_D"
)

data class ConcreteResult(
    val title: String,
    val elementType: ConcreteElementType,
    val sniReference: String,
    val seismicSystem: String,
    val status: String, // "AMAN", "PERHATIAN", "TIDAK_AMAN"
    val safetyRatio: Double,
    val factoredLoadDesc: String,
    val momentDemandKnm: Double,
    val momentCapacityKnm: Double,
    val shearDemandKn: Double,
    val shearCapacityKn: Double,
    val reinforcementRecommendation: String,
    val stirrupRecommendation: String,
    val concreteVolumeM3: Double,
    val rebarWeightKg: Double,
    val formworkAreaM2: Double,
    val estimatedCostIdr: Double,
    val steps: List<Pair<String, String>>,
    val barCountTop: Int = 3,
    val barCountBottom: Int = 5,
    val barDiameterMm: Int = 16
)

object ConcreteSniCalculator {

    fun calculate(
        input: ConcreteInput,
        concretePricePerM3: Double = 1_050_000.0,
        rebarPricePerKg: Double = 15_400.0,
        formworkPricePerM2: Double = 185_000.0
    ): ConcreteResult {
        return when (input.elementType) {
            ConcreteElementType.BEAM -> calcBeam(input, concretePricePerM3, rebarPricePerKg, formworkPricePerM2)
            ConcreteElementType.COLUMN -> calcColumn(input, concretePricePerM3, rebarPricePerKg, formworkPricePerM2)
            ConcreteElementType.SLAB -> calcSlab(input, concretePricePerM3, rebarPricePerKg, formworkPricePerM2)
            ConcreteElementType.FOOTING -> calcFooting(input, concretePricePerM3, rebarPricePerKg, formworkPricePerM2)
        }
    }

    private fun seismicDetailNote(zone: String): Pair<String, Boolean> = when (zone) {
        "KDS_D", "KDS_E" -> "SRPMK (SNI 1726:2019 & SNI 2847 Ps.18)" to true
        "KDS_C" -> "SRPMM (SNI 1726:2019 & SNI 2847 Ps.18)" to true
        else -> "SRPMB (Sistem Rangka Biasa)" to false
    }

    private fun beta1(fc: Double): Double = when {
        fc <= 28.0 -> 0.85
        fc >= 55.0 -> 0.65
        else -> 0.85 - 0.05 * ((fc - 28.0) / 7.0)
    }

    private fun calcBeam(
        input: ConcreteInput,
        concretePrice: Double,
        rebarPrice: Double,
        formworkPrice: Double
    ): ConcreteResult {
        val (seismicSystem, isSpecialSeismic) = seismicDetailNote(input.seismicZone)
        val b = input.widthMm.coerceAtLeast(150.0)
        val h = input.heightMm.coerceAtLeast(250.0)
        val l = input.spanM.coerceAtLeast(1.0)
        val fc = input.fcMpa.coerceIn(17.0, 60.0)
        val fy = input.fyMpa.coerceIn(240.0, 550.0)

        // Self weight of concrete beam (24 kN/m3)
        val selfWeightKnPerM = (b / 1000.0) * (h / 1000.0) * 24.0
        val totalDead = input.deadLoadKn + selfWeightKnPerM
        val qu = 1.2 * totalDead + 1.6 * input.liveLoadKn // SNI 1727:2020
        val mu = (qu * l * l) / 8.0 // kNm
        val vu = (qu * l) / 2.0 // kN

        val d = (h - input.coverMm - 10.0 - 8.0).coerceAtLeast(150.0)
        val phiFlex = 0.90
        val phiShear = 0.75

        val b1 = beta1(fc)
        val rhoMin = max(0.25 * sqrt(fc) / fy, 1.4 / fy)
        val rhoBal = (0.85 * fc * b1 / fy) * (600.0 / (600.0 + fy))
        val rhoMax = if (isSpecialSeismic) min(0.025, 0.75 * rhoBal) else 0.75 * rhoBal

        // Required steel ratio
        val rn = (mu * 1e6) / (phiFlex * b * d * d)
        val mTerm = (2.0 * rn) / (0.85 * fc)
        val rhoReq = if (mTerm < 1.0) {
            (0.85 * fc / fy) * (1.0 - sqrt(1.0 - mTerm))
        } else {
            rhoMax * 1.35 // over-reinforced section warning
        }

        val rhoDesign = max(rhoReq, rhoMin)
        val asReq = rhoDesign * b * d

        // Pick rebar diameter (D13, D16, D19, D22)
        val barDia = when {
            asReq > 2200 -> 22
            asReq > 1300 -> 19
            asReq > 600 -> 16
            else -> 13
        }
        val singleBarArea = PI * barDia * barDia / 4.0
        val nBottom = max(2, ceil(asReq / singleBarArea).toInt())
        val nTop = max(2, ceil(nBottom * 0.6).toInt())
        val asProvided = nBottom * singleBarArea

        val a = (asProvided * fy) / (0.85 * fc * b)
        val phiMn = (phiFlex * asProvided * fy * (d - a / 2.0)) / 1e6 // kNm

        // Shear SNI 2847:2019
        val vc = (0.17 * sqrt(fc) * b * d) / 1000.0 // kN
        val vsReq = max(0.0, (vu / phiShear) - vc)
        val av2Leg = 2.0 * (PI * 10.0 * 10.0 / 4.0) // D10-2 kaki
        val maxStirrupSpace = if (isSpecialSeismic) {
            min(150.0, min(d / 4.0, 6.0 * barDia))
        } else {
            min(250.0, d / 2.0)
        }
        val reqSpace = if (vsReq > 1.0) (av2Leg * fy * d) / (vsReq * 1000.0) else maxStirrupSpace
        val chosenSpace = min(maxStirrupSpace, max(75.0, reqSpace)).toInt() / 25 * 25
        val finalSpace = chosenSpace.coerceIn(75, 250)
        val vsProvided = (av2Leg * fy * d) / (finalSpace * 1000.0)
        val phiVn = phiShear * (vc + vsProvided)

        val flexRatio = mu / phiMn.coerceAtLeast(0.1)
        val shearRatio = vu / phiVn.coerceAtLeast(0.1)
        val maxRatio = max(flexRatio, shearRatio)
        val compressionZoneOk = rhoReq <= rhoMax

        val status = when {
            maxRatio <= 0.98 && compressionZoneOk -> "AMAN"
            maxRatio <= 1.0 && compressionZoneOk -> "PERHATIAN"
            else -> "TIDAK_AMAN"
        }

        // Material quantities & AHSP Cost
        val volM3 = (b / 1000.0) * (h / 1000.0) * l
        val mainRebarKg = (nBottom + nTop) * l * 1.08 * (barDia * barDia * 0.006165)
        val stirrupPerimeterM = 2.0 * ((b - 2 * input.coverMm) + (h - 2 * input.coverMm)) / 1000.0 + 0.15
        val stirrupCount = ceil((l * 1000.0) / finalSpace).toInt() + 1
        val stirrupKg = stirrupCount * stirrupPerimeterM * (10.0 * 10.0 * 0.006165)
        val totalRebarKg = mainRebarKg + stirrupKg
        val formworkM2 = ((2 * h + b) / 1000.0) * l
        val costIdr = volM3 * concretePrice + totalRebarKg * rebarPrice + formworkM2 * formworkPrice

        val steps = listOf(
            "1. Beban Terfaktor (SNI 1727)" to "q_bs = ${Formatters.formatDecimal(selfWeightKnPerM)} kN/m | q_u = 1,2D + 1,6L = ${Formatters.formatDecimal(qu)} kN/m",
            "2. Gaya Dalam Rencana" to "M_u = ${Formatters.formatDecimal(mu)} kNm | V_u = ${Formatters.formatDecimal(vu)} kN",
            "3. Kebutuhan Tulangan (SNI 2847)" to "d = ${d.toInt()} mm | ρ_perlu = ${Formatters.formatDecimal(rhoDesign * 100)}% (ρ_min=${Formatters.formatDecimal(rhoMin * 100)}%, ρ_max=${Formatters.formatDecimal(rhoMax * 100)}%)",
            "4. Kapasitas Lentur" to "A_s perlu = ${asReq.toInt()} mm² -> $nBottom D$barDia (${asProvided.toInt()} mm²) | φMn = ${Formatters.formatDecimal(phiMn)} kNm",
            "5. Kapasitas Geser & Gempa" to "φVc = ${Formatters.formatDecimal(phiShear * vc)} kN | φVn = ${Formatters.formatDecimal(phiVn)} kN | Sengkang Ø10-$finalSpace",
            "6. Estimasi Volume & Biaya" to "Beton ${Formatters.formatDecimal(volM3)} m³ | Besi ${totalRebarKg.toInt()} kg | Bekisting ${Formatters.formatDecimal(formworkM2)} m²"
        )

        return ConcreteResult(
            title = input.title,
            elementType = input.elementType,
            sniReference = "SNI 2847:2019 & SNI 1726:2019",
            seismicSystem = seismicSystem,
            status = status,
            safetyRatio = maxRatio,
            factoredLoadDesc = "qu = ${Formatters.formatDecimal(qu)} kN/m",
            momentDemandKnm = mu,
            momentCapacityKnm = phiMn,
            shearDemandKn = vu,
            shearCapacityKn = phiVn,
            reinforcementRecommendation = "Tarik: $nBottom D$barDia | Tekan/Pinggang: $nTop D$barDia",
            stirrupRecommendation = "Sengkang 2K-Ø10-$finalSpace mm ($seismicSystem)",
            concreteVolumeM3 = volM3,
            rebarWeightKg = totalRebarKg,
            formworkAreaM2 = formworkM2,
            estimatedCostIdr = costIdr,
            steps = steps,
            barCountTop = nTop,
            barCountBottom = nBottom,
            barDiameterMm = barDia
        )
    }

    private fun calcColumn(
        input: ConcreteInput,
        concretePrice: Double,
        rebarPrice: Double,
        formworkPrice: Double
    ): ConcreteResult {
        val (seismicSystem, isSpecial) = seismicDetailNote(input.seismicZone)
        val b = input.widthMm.coerceAtLeast(250.0)
        val h = input.heightMm.coerceAtLeast(250.0)
        val heightM = input.spanM.coerceAtLeast(2.5)
        val fc = input.fcMpa.coerceIn(21.0, 60.0)
        val fy = input.fyMpa.coerceIn(240.0, 550.0)

        val ag = b * h
        val selfWeight = (ag / 1e6) * heightM * 24.0
        val pu = 1.2 * (input.deadLoadKn + selfWeight) + 1.6 * input.liveLoadKn // kN
        val mu = max(pu * (0.015 + 0.03 * (h / 1000.0)), 12.0) // minimum eccentricity moment

        val rhoMaxCol = if (isSpecial) 0.06 else 0.08
        val rhoMinCol = 0.01
        val phi = 0.65

        // Try minimum 1% -> scale up until phiPn >= pu
        var barDia = 16
        var nBars = 8
        var ast = nBars * (PI * barDia * barDia / 4.0)
        while (ast / ag < rhoMinCol) {
            nBars += 2
            ast = nBars * (PI * barDia * barDia / 4.0)
        }
        var phiPn = 0.80 * phi * (0.85 * fc * (ag - ast) + fy * ast) / 1000.0
        while (phiPn < pu && (ast / ag) < rhoMaxCol) {
            if (barDia < 22 && nBars >= 12) {
                barDia += 3
            } else {
                nBars += 2
            }
            ast = nBars * (PI * barDia * barDia / 4.0)
            phiPn = 0.80 * phi * (0.85 * fc * (ag - ast) + fy * ast) / 1000.0
        }

        val ratio = pu / phiPn.coerceAtLeast(1.0)
        val rhoActual = ast / ag
        val status = when {
            ratio <= 0.85 && rhoActual <= rhoMaxCol -> "AMAN"
            ratio <= 1.0 && rhoActual <= rhoMaxCol -> "PERHATIAN"
            else -> "TIDAK_AMAN"
        }

        val tieSpacing = if (isSpecial) min(100, (min(b, h) / 4.0).toInt()) else min(200, (16 * barDia))
        val volM3 = (ag / 1e6) * heightM
        val mainRebarKg = nBars * heightM * 1.1 * (barDia * barDia * 0.006165)
        val tiePerimeter = 2.0 * ((b - 2 * input.coverMm) + (h - 2 * input.coverMm)) / 1000.0 + 0.16
        val tieCount = ceil((heightM * 1000.0) / tieSpacing).toInt() + 1
        val totalRebarKg = mainRebarKg + tieCount * tiePerimeter * (10.0 * 10.0 * 0.006165)
        val formworkM2 = 2.0 * ((b + h) / 1000.0) * heightM
        val costIdr = volM3 * concretePrice + totalRebarKg * rebarPrice + formworkM2 * formworkPrice

        val steps = listOf(
            "1. Beban Aksial Terfaktor" to "Pu = 1,2D + 1,6L = ${Formatters.formatDecimal(pu)} kN | M_min = ${Formatters.formatDecimal(mu)} kNm",
            "2. Rasio Tulangan Kolom" to "Ag = ${ag.toInt()} mm² | $nBars D$barDia -> Ast = ${ast.toInt()} mm² (ρ = ${Formatters.formatDecimal(rhoActual * 100)}%)",
            "3. Kapasitas Aksial (SNI 2847)" to "φPn,max = ${Formatters.formatDecimal(phiPn)} kN (φ = 0,65)",
            "4. Sengkang Pengekang" to "Ø10-$tieSpacing mm (daerah lo sesuai $seismicSystem)",
            "5. Estimasi Volume & Biaya" to "Beton ${Formatters.formatDecimal(volM3)} m³ | Besi ${totalRebarKg.toInt()} kg | Bekisting ${Formatters.formatDecimal(formworkM2)} m²"
        )

        return ConcreteResult(
            title = input.title,
            elementType = input.elementType,
            sniReference = "SNI 2847:2019 Ps.10 & Ps.18",
            seismicSystem = seismicSystem,
            status = status,
            safetyRatio = ratio,
            factoredLoadDesc = "Pu = ${Formatters.formatDecimal(pu)} kN",
            momentDemandKnm = mu,
            momentCapacityKnm = phiPn * 0.1 * (h / 1000.0),
            shearDemandKn = pu,
            shearCapacityKn = phiPn,
            reinforcementRecommendation = "Tulangan Utama: $nBars D$barDia (ρ=${Formatters.formatDecimal(rhoActual * 100)}%)",
            stirrupRecommendation = "Sengkang Pengekang Ø10-$tieSpacing mm",
            concreteVolumeM3 = volM3,
            rebarWeightKg = totalRebarKg,
            formworkAreaM2 = formworkM2,
            estimatedCostIdr = costIdr,
            steps = steps,
            barCountTop = nBars / 2,
            barCountBottom = nBars / 2,
            barDiameterMm = barDia
        )
    }

    private fun calcSlab(
        input: ConcreteInput,
        concretePrice: Double,
        rebarPrice: Double,
        formworkPrice: Double
    ): ConcreteResult {
        val lx = input.spanM.coerceAtLeast(1.5)
        val ly = (input.widthMm / 100.0).coerceAtLeast(lx) // repurpose widthMm/100 or default ratio
        val thickness = input.heightMm.coerceIn(100.0, 350.0)
        val fc = input.fcMpa.coerceIn(17.0, 50.0)
        val fy = input.fyMpa.coerceIn(240.0, 520.0)

        val selfWeight = (thickness / 1000.0) * 24.0
        val qu = 1.2 * (input.deadLoadKn + selfWeight) + 1.6 * input.liveLoadKn // kN/m2
        val mu = (qu * lx * lx) / 10.0 // kNm/m strip (continuous slab approx)
        val d = (thickness - 20.0 - 5.0).coerceAtLeast(70.0)

        val rhoMin = 0.0018 * (420.0 / fy).coerceAtLeast(1.0)
        val rn = (mu * 1e6) / (0.90 * 1000.0 * d * d)
        val mTerm = (2.0 * rn) / (0.85 * fc)
        val rhoReq = if (mTerm < 1.0) (0.85 * fc / fy) * (1.0 - sqrt(1.0 - mTerm)) else 0.02
        val rhoDesign = max(rhoReq, rhoMin)
        val asReqPerM = rhoDesign * 1000.0 * d

        val barArea10 = PI * 10.0 * 10.0 / 4.0
        val spacing = min(200, max(100, ((barArea10 * 1000.0) / asReqPerM).toInt() / 25 * 25))
        val asProv = (barArea10 * 1000.0) / spacing
        val a = (asProv * fy) / (0.85 * fc * 1000.0)
        val phiMn = (0.90 * asProv * fy * (d - a / 2.0)) / 1e6

        val ratio = mu / phiMn.coerceAtLeast(0.1)
        val minThickRec = (lx * 1000.0) / 28.0
        val status = when {
            ratio <= 0.90 && thickness >= minThickRec * 0.9 -> "AMAN"
            ratio <= 1.0 -> "PERHATIAN"
            else -> "TIDAK_AMAN"
        }

        val areaM2 = lx * ly.coerceAtLeast(lx)
        val volM3 = areaM2 * (thickness / 1000.0)
        val rebarKg = areaM2 * 2.0 * (1000.0 / spacing) * (10.0 * 10.0 * 0.006165) * 1.15
        val costIdr = volM3 * concretePrice + rebarKg * rebarPrice + areaM2 * formworkPrice

        val steps = listOf(
            "1. Tebal Minimum (SNI 2847)" to "h_rencana = ${thickness.toInt()} mm (h_min ≈ ${minThickRec.toInt()} mm)",
            "2. Beban Pelat Terfaktor" to "q_u = ${Formatters.formatDecimal(qu)} kN/m² | M_u = ${Formatters.formatDecimal(mu)} kNm/m",
            "3. Tulangan Pelat (2 Lapis/Arah)" to "As perlu = ${asReqPerM.toInt()} mm²/m -> Ø10-$spacing mm",
            "4. Kapasitas Lentur" to "φMn = ${Formatters.formatDecimal(phiMn)} kNm/m (Rasio ${Formatters.formatDecimal(ratio)})"
        )

        return ConcreteResult(
            title = input.title,
            elementType = input.elementType,
            sniReference = "SNI 2847:2019 Ps.7 & Ps.8",
            seismicSystem = "Pelat Lantai Diafragma Kaku",
            status = status,
            safetyRatio = ratio,
            factoredLoadDesc = "qu = ${Formatters.formatDecimal(qu)} kN/m²",
            momentDemandKnm = mu,
            momentCapacityKnm = phiMn,
            shearDemandKn = qu * lx * 0.5,
            shearCapacityKn = (0.75 * 0.17 * sqrt(fc) * 1000.0 * d) / 1000.0,
            reinforcementRecommendation = "Tulangan Arah X & Y: Ø10-$spacing mm",
            stirrupRecommendation = "Kaki Ayam / Kursi Tulangan Ø8-500 mm",
            concreteVolumeM3 = volM3,
            rebarWeightKg = rebarKg,
            formworkAreaM2 = areaM2,
            estimatedCostIdr = costIdr,
            steps = steps,
            barCountTop = 5,
            barCountBottom = 5,
            barDiameterMm = 10
        )
    }

    private fun calcFooting(
        input: ConcreteInput,
        concretePrice: Double,
        rebarPrice: Double,
        formworkPrice: Double
    ): ConcreteResult {
        val bM = (input.widthMm / 1000.0).coerceAtLeast(0.8) // lebar pondasi m (input e.g. 1500mm -> 1.5m)
        val hMm = input.heightMm.coerceAtLeast(300.0)
        val fc = input.fcMpa.coerceIn(21.0, 50.0)
        val fy = input.fyMpa.coerceIn(280.0, 520.0)

        val pService = input.deadLoadKn + input.liveLoadKn // kN
        val pu = 1.2 * input.deadLoadKn + 1.6 * input.liveLoadKn // kN
        val area = bM * bM
        val qService = pService / area + (hMm / 1000.0) * 24.0
        val soilRatio = qService / input.soilBearingKpa.coerceAtLeast(50.0)

        // Punching shear at d/2 from 400x400 column
        val colSizeMm = 400.0
        val d = (hMm - 75.0 - 16.0).coerceAtLeast(200.0)
        val b0 = 4.0 * (colSizeMm + d)
        val quSoil = pu / area // kN/m2
        val vuPunch = pu - quSoil * ((colSizeMm + d) / 1000.0) * ((colSizeMm + d) / 1000.0)
        val phiVcPunch = (0.75 * 0.33 * sqrt(fc) * b0 * d) / 1000.0 // kN
        val punchRatio = vuPunch / phiVcPunch.coerceAtLeast(1.0)

        val cantileverM = ((bM * 1000.0 - colSizeMm) / 2.0) / 1000.0
        val muFlex = 0.5 * quSoil * bM * cantileverM * cantileverM
        val maxRatio = max(soilRatio, punchRatio)

        val status = when {
            maxRatio <= 0.85 -> "AMAN"
            maxRatio <= 1.0 -> "PERHATIAN"
            else -> "TIDAK_AMAN"
        }

        val volM3 = area * (hMm / 1000.0)
        val rebarKg = volM3 * 115.0 // approx 115 kg/m3 footplate
        val formworkM2 = 4.0 * bM * (hMm / 1000.0)
        val costIdr = volM3 * concretePrice + rebarKg * rebarPrice + formworkM2 * formworkPrice

        val steps = listOf(
            "1. Kontrol Daya Dukung Tanah (SNI 8460)" to "q_layan = ${Formatters.formatDecimal(qService)} kPa ≤ σ_ijin = ${input.soilBearingKpa.toInt()} kPa",
            "2. Kontrol Geser Pons 2-Arah (SNI 2847)" to "Vu = ${Formatters.formatDecimal(vuPunch)} kN | φVc = ${Formatters.formatDecimal(phiVcPunch)} kN",
            "3. Momen Lentur Pelat Telapak" to "Mu = ${Formatters.formatDecimal(muFlex)} kNm (lengan kantilever ${Formatters.formatDecimal(cantileverM)} m)",
            "4. Rekomendasi Tulangan Bawah" to "D16-150 mm (2 arah) + selimut pondasi 75 mm"
        )

        return ConcreteResult(
            title = input.title,
            elementType = input.elementType,
            sniReference = "SNI 8460:2017 & SNI 2847:2019",
            seismicSystem = "Pondasi Dangkal Setempat",
            status = status,
            safetyRatio = maxRatio,
            factoredLoadDesc = "Pu = ${Formatters.formatDecimal(pu)} kN",
            momentDemandKnm = muFlex,
            momentCapacityKnm = muFlex / max(0.3, punchRatio),
            shearDemandKn = vuPunch,
            shearCapacityKn = phiVcPunch,
            reinforcementRecommendation = "Tulangan Jaring Bawah: D16-150 mm (2 arah)",
            stirrupRecommendation = "Selimut beton pondasi min 75 mm + Lantai Kerja 50 mm",
            concreteVolumeM3 = volM3,
            rebarWeightKg = rebarKg,
            formworkAreaM2 = formworkM2,
            estimatedCostIdr = costIdr,
            steps = steps,
            barCountTop = 4,
            barCountBottom = 7,
            barDiameterMm = 16
        )
    }
}
