package com.example.data.remote

import android.graphics.Bitmap
import android.util.Log
import com.example.domain.AtmospherePreset
import com.example.domain.BuildingGeometrySpec
import com.example.domain.RenderEngineMode
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

data class GeneratedDesignProposal(
    val designName: String,
    val structuralSystem: String,
    val columnGrid: String,
    val beamDimension: String,
    val estimatedCostIdr: Double,
    val durationWeeks: Int,
    val greenScore: Int,
    val summary: String
)

data class FloorPlanAnalysisResult(
    val detectedAreaSqm: Double,
    val detectedRooms: String,
    val options: List<GeneratedDesignProposal>
)

data class Bim7DAiInsight(
    val carbonStrategy: String,
    val energyEfficiencyTip: String,
    val scheduleOptimization: String,
    val lifecycleMaintenanceNote: String
)

class AiArchitectRepository {

    companion object {
        private const val TAG = "AiArchitectRepo"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L
        private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_PHRASES = listOf(
            "unavailable", "overloaded", "high demand", "resource exhausted",
            "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
        )
    }

    fun isFirebaseConfigured(): Boolean = runCatching { FirebaseApp.getInstance() }.isSuccess

    private fun ensureFirebaseConfigured() {
        check(isFirebaseConfigured()) {
            "Layanan AI Cloud memerlukan google-services.json. Gunakan tombol Mode Lokal SNI di bawah untuk menghasilkan 3 opsi desain otomatis secara offline."
        }
    }

    private val floorPlanSchema = Schema.obj(
        properties = mapOf(
            "detectedAreaSqm" to Schema.double(description = "Perkiraan luas total bangunan dalam m2"),
            "detectedRooms" to Schema.string(description = "Ringkasan ruangan yang terdeteksi dari denah"),
            "options" to Schema.array(
                description = "3 alternatif desain struktur dan arsitektur yang siap dipilih pengguna",
                items = Schema.obj(
                    properties = mapOf(
                        "designName" to Schema.string(description = "Nama opsi desain misal Opsi A: Beton Konvensional SNI"),
                        "structuralSystem" to Schema.string(description = "Sistem struktur SNI misal SRPMK SNI 2847:2019 atau Baja WF SNI 1729:2020"),
                        "columnGrid" to Schema.string(description = "Rekomendasi jarak grid dan ukuran kolom misal 4.5m x 5.0m (K1 350x350)"),
                        "beamDimension" to Schema.string(description = "Rekomendasi dimensi balok induk dan anak"),
                        "estimatedCostIdr" to Schema.double(description = "Estimasi total biaya struktur & arsitektur dalam Rupiah"),
                        "durationWeeks" to Schema.integer(description = "Estimasi durasi konstruksi dalam minggu"),
                        "greenScore" to Schema.integer(description = "Skor efisiensi energi & 6D keberlanjutan 0-100"),
                        "summary" to Schema.string(description = "Penjelasan ringkas kelebihan desain dan kesesuaian SNI")
                    )
                )
            )
        )
    )

    private val bim7dSchema = Schema.obj(
        properties = mapOf(
            "carbonStrategy" to Schema.string(description = "Strategi reduksi emisi karbon 6D material bangunan"),
            "energyEfficiencyTip" to Schema.string(description = "Optimasi energi termal & pencahayaan alami bangunan"),
            "scheduleOptimization" to Schema.string(description = "Rekomendasi percepatan alur konstruksi 4D"),
            "lifecycleMaintenanceNote" to Schema.string(description = "Rekomendasi pemeliharaan fasilitas 7D jangka panjang")
        )
    )

    private fun floorPlanConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = floorPlanSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private fun bim7dConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = bim7dSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryFloorPlanModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = floorPlanConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackFloorPlanModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = floorPlanConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val primaryBimModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = bim7dConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackBimModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = bim7dConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val imageRenderModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3-pro-image",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(AspectRatio.LANDSCAPE_16x9)
                    .setImageSize(ImageSize.SIZE_4K)
                    .build()
            }
        )
    }

    private val fallbackImageRenderModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(AspectRatio.LANDSCAPE_16x9)
                    .setImageSize(ImageSize.SIZE_2K)
                    .build()
            }
        )
    }

    private fun isTransientError(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out, falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientError(e)) throw e
            Log.w(TAG, "Primary model hit transient failure, falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private fun scaleBitmapSafely(bitmap: Bitmap, maxDim: Int = 1024): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = minOf(maxDim.toFloat() / w, maxDim.toFloat() / h)
        return Bitmap.createScaledBitmap(
            bitmap,
            (w * ratio).toInt().coerceAtLeast(1),
            (h * ratio).toInt().coerceAtLeast(1),
            true
        )
    }

    suspend fun analyzeFloorPlanAndProposeDesigns(
        bitmap: Bitmap,
        floors: Int,
        seismicZone: String,
        targetAreaSqm: Double,
        location: String
    ): FloorPlanAnalysisResult {
        ensureFirebaseConfigured()
        val scaledBitmap = scaleBitmapSafely(bitmap)
        val prompt = content {
            image(scaledBitmap)
            text(
                """
                Anda adalah Insinyur Struktur & Arsitek Senior Indonesia bersertifikat SKK.
                Analisis gambar denah bangunan ini untuk proyek di $location, jumlah lantai: $floors,
                zona gempa: $seismicZone (SNI 1726:2019), perkiraan luas referensi: $targetAreaSqm m2.
                Pastikan seluruh desain mematuhi SNI Sipil (SNI 2847:2019, SNI 1729:2020, SNI 8460:2017)
                DAN SNI Arsitektur (SNI 03-1733-2004 Tata Ruang/KDH, SNI 03-6572-2001 Ventilasi Alami >=10%, SNI 03-6575-2001 Pencahayaan, SNI 03-1746-2000 Evakuasi/Tangga, Permen PUPR 21/2021 BGH/OTTV <= 35 W/m2).
                Buat TEPAT 3 alternatif desain lengkap (struktur + fasad/atap 3D) yang siap dipilih pengguna:
                1) Opsi A: Modern Tropis Beton Bertulang SNI 2847:2019 + Atap Limasan Baja Ringan & Dinding Hebel AAC
                2) Opsi B: Industrial Bentang Lebar Baja WF SNI 1729:2020 + Atap Pelana Zincalume & Dinding Bata Merah Ekspos
                3) Opsi C: Minimalis Hijau BGH Komposit SNI 2847 & 1729 + Dak Atap Beton Datar Roof-Garden
                Berikan angka biaya dalam Rupiah (IDR) yang realistis sesuai AHSP Permen PUPR 8/2023 dan durasi dalam minggu.
                Semua teks dalam Bahasa Indonesia yang jelas dan teknis.
                """.trimIndent()
            )
        }

        val jsonText = runWithFallback(primaryFloorPlanModel, fallbackFloorPlanModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }

        val json = JSONObject(jsonText)
        val area = json.optDouble("detectedAreaSqm", targetAreaSqm)
        val rooms = json.optString("detectedRooms", "Ruang utama, kamar, servis")
        val arr = json.getJSONArray("options")
        val list = (0 until arr.length()).map { idx ->
            val o = arr.getJSONObject(idx)
            GeneratedDesignProposal(
                designName = o.optString("designName", "Opsi ${idx + 1}"),
                structuralSystem = o.optString("structuralSystem", "SNI 2847:2019"),
                columnGrid = o.optString("columnGrid", "4.0m x 4.0m"),
                beamDimension = o.optString("beamDimension", "250x500 mm"),
                estimatedCostIdr = o.optDouble("estimatedCostIdr", area * 5_500_000.0),
                durationWeeks = o.optInt("durationWeeks", 24).coerceIn(4, 260),
                greenScore = o.optInt("greenScore", 75).coerceIn(10, 100),
                summary = o.optString("summary", "")
            )
        }
        return FloorPlanAnalysisResult(area, rooms, list)
    }

    suspend fun generate7DBimInsights(
        projectName: String,
        location: String,
        buildingType: String,
        floors: Int,
        areaSqm: Double,
        seismicZone: String,
        activeSystem: String
    ): Bim7DAiInsight {
        ensureFirebaseConfigured()
        val prompt = """
            Anda adalah Konsultan Arsitek BIM 7D Indonesia.
            Evaluasi proyek: "$projectName" di $location ($buildingType, $floors lantai, luas $areaSqm m2, zona $seismicZone, sistem struktur: $activeSystem).
            Berikan rekomendasi konkret dan ringkas dalam Bahasa Indonesia untuk optimasi BIM 4D (jadwal), 6D (karbon & energi), dan 7D (pemeliharaan siklus hidup bangunan).
        """.trimIndent()

        val jsonText = runWithFallback(primaryBimModel, fallbackBimModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }

        val json = JSONObject(jsonText)
        return Bim7DAiInsight(
            carbonStrategy = json.optString("carbonStrategy", ""),
            energyEfficiencyTip = json.optString("energyEfficiencyTip", ""),
            scheduleOptimization = json.optString("scheduleOptimization", ""),
            lifecycleMaintenanceNote = json.optString("lifecycleMaintenanceNote", "")
        )
    }

    suspend fun generatePhotorealisticRender(
        spec: BuildingGeometrySpec,
        atmosphere: AtmospherePreset,
        cameraAngleLabel: String,
        renderEngine: RenderEngineMode = RenderEngineMode.D5_RAYTRACE
    ): Bitmap {
        ensureFirebaseConfigured()
        val atmosphereDesc = when (atmosphere) {
            AtmospherePreset.CERAH_PAGI -> "crisp natural tropical morning daylight at 08:30 AM, authentic blue sky with volumetric cumulus clouds, crisp natural sun shadows, planar sky reflections in courtyard pool"
            AtmospherePreset.GOLDEN_HOUR -> "real late-afternoon golden hour photography at 17:15, warm low sunbeams grazing exterior travertine, weathered teak louvers and plaster facade, warm 2700K interior pendant lights glowing through clear Low-E glass"
            AtmospherePreset.MALAM_ARSITEKTURAL -> "authentic blue-hour twilight architectural photography 20 minutes after sunset, deep cobalt sky, warm 3000K architectural recessed soffit lights and interior pendant illumination visible through glass, glowing underwater pool lights and pathway bollards"
            AtmospherePreset.HUJAN_TROPIS -> "authentic post-rain tropical afternoon photography, soft overcast HDRI sky, wet dark andesite/basalt pavers and damp driveway reflecting warm porch lights, glistening wet tropical leaves"
        }
        val engineLook = when (renderEngine) {
            RenderEngineMode.D5_RAYTRACE -> "Engine benchmark: D5 Render 2.9 Path-Traced Global Illumination + ReSTIR real-world light bounce, ultra-accurate caustics in pool water, physically calibrated PBR micro-roughness, subtle depth-of-field bokeh, shot on Canon EOS R5 24mm f/5.6 TS-E tilt-shift lens."
            RenderEngineMode.LUMION_CINEMA -> "Engine benchmark: Lumion Pro Hyperlight 8 + HDRI Real Skies volumetric atmosphere, realistic aerial perspective haze, planar mirror water reflections, wind-kissed organic tropical palms and frangipani trees, editorial ArchDaily photography on full-frame 24mm f/4 tilt-shift lens."
            RenderEngineMode.TWILIGHT_LUX -> "Engine benchmark: Architectural Digest Luxury Dusk Study, balanced ambient sky light + 2700K warm architectural wall-washers, crisp interior/exterior light contrast, subtle natural lens bloom on warm fixtures, Phase One XF IQ4 150MP medium-format architectural clarity."
        }
        val prompt = """
            Ultra-high-resolution 4K UHD architectural photography of a newly built real Indonesian ${spec.floors}-story residence ("${spec.projectName}", ${spec.widthM.toInt()}m × ${spec.depthM.toInt()}m, ${spec.totalAreaSqm.toInt()} m²), featuring ${spec.structuralSystem.label}, ${spec.roofType.label}, and ${spec.wallMaterial.label}.
            $engineLook
            Include 2 candid real Indonesian people in natural everyday clothing (such as an architect in a crisp linen shirt conversing naturally with a homeowner along the stone garden walkway) with completely authentic skin texture, pores, natural facial expressions, realistic hair, natural fabric folds, and grounded contact shadows.
            PBR Material fidelity: genuine grain in brushed concrete, subtle mortar seams, authentic weathered teakwood soffit, Low-E glass showing true sky/foliage reflections and furnished interior depth, realistic tropical garden with organic leaf imperfections and subtle surface weathering.
            Camera viewpoint: $cameraAngleLabel, eye-level perspective with vertical architectural lines strictly straight.
            Lighting & atmosphere: $atmosphereDesc.
            CRITICAL: Indistinguishable from a real-life architectural photograph. NO toy/animation look, NO plastic skin, NO cartoonish saturation, NO text or watermarks.
        """.trimIndent()

        return try {
            withTimeout(45_000L) {
                val response = imageRenderModel.generateContent(prompt)
                response.candidates.firstOrNull()?.content?.parts
                    ?.filterIsInstance<ImagePart>()
                    ?.firstOrNull()?.image
                    ?: throw IllegalStateException("Model gambar 4K tidak mengembalikan frame.")
            }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "4K primary image model timed out, failing over to 2K fallback", e)
            withTimeout(35_000L) {
                val response = fallbackImageRenderModel.generateContent(prompt)
                response.candidates.firstOrNull()?.content?.parts
                    ?.filterIsInstance<ImagePart>()
                    ?.firstOrNull()?.image
                    ?: throw IllegalStateException("Model gambar AI tidak mengembalikan frame render.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientError(e)) throw e
            Log.w(TAG, "4K primary image model hit transient error, failing over", e)
            withTimeout(35_000L) {
                val response = fallbackImageRenderModel.generateContent(prompt)
                response.candidates.firstOrNull()?.content?.parts
                    ?.filterIsInstance<ImagePart>()
                    ?.firstOrNull()?.image
                    ?: throw IllegalStateException("Model gambar AI tidak mengembalikan frame render.")
            }
        }
    }
}
