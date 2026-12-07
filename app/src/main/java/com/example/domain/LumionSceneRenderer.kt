package com.example.domain

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

enum class AtmospherePreset(val label: String, val isNight: Boolean, val hasRain: Boolean) {
    CERAH_PAGI("Pagi Cerah", false, false),
    GOLDEN_HOUR("Golden Hour", false, false),
    MALAM_ARSITEKTURAL("Malam Arsitektural", true, false),
    HUJAN_TROPIS("Hujan Tropis", false, true)
}

enum class CameraPathMode(val label: String) {
    ORBIT_HERO("Orbit 360°"),
    DOLLY_APPROACH("Dolly Fly-In"),
    AERIAL_DRONE("Drone Aerial")
}

private data class Vec3(val x: Float, val y: Float, val z: Float)

private data class ProjectedPt(val x: Float, val y: Float, val depth: Float)

private data class Face3D(
    val corners: List<Vec3>,
    val fillColor: Int,
    val strokeColor: Int?,
    val strokeWidth: Float = 1.5f,
    val isGlass: Boolean = false
)

object LumionSceneRenderer {

    fun drawRealArchitecturalFrame(
        canvas: Canvas,
        width: Float,
        height: Float,
        spec: BuildingGeometrySpec,
        cameraProgress: Float, // 0f..1f
        manualOrbitDeg: Float,
        sunAzimuthDeg: Float,
        atmosphere: AtmospherePreset,
        cameraMode: CameraPathMode,
        showWatermark: Boolean = true
    ) {
        if (width <= 2f || height <= 2f) return

        val p = Paint(Paint.ANTI_ALIAS_FLAG)

        // 1. Sky Dome
        val skyColors = when (atmosphere) {
            AtmospherePreset.CERAH_PAGI -> intArrayOf(
                Color.rgb(32, 108, 194),
                Color.rgb(112, 178, 236),
                Color.rgb(214, 236, 252)
            )
            AtmospherePreset.GOLDEN_HOUR -> intArrayOf(
                Color.rgb(42, 34, 82),
                Color.rgb(206, 98, 66),
                Color.rgb(252, 198, 118)
            )
            AtmospherePreset.MALAM_ARSITEKTURAL -> intArrayOf(
                Color.rgb(7, 13, 28),
                Color.rgb(16, 30, 60),
                Color.rgb(30, 50, 82)
            )
            AtmospherePreset.HUJAN_TROPIS -> intArrayOf(
                Color.rgb(52, 68, 84),
                Color.rgb(92, 112, 128),
                Color.rgb(154, 172, 184)
            )
        }
        p.shader = LinearGradient(
            0f, 0f, 0f, height * 0.65f,
            skyColors, floatArrayOf(0f, 0.55f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width, height, p)
        p.shader = null

        // Stars at night or sun glow
        val sunRad = Math.toRadians(sunAzimuthDeg.toDouble())
        if (atmosphere == AtmospherePreset.MALAM_ARSITEKTURAL) {
            p.color = Color.argb(190, 230, 240, 255)
            for (i in 0 until 45) {
                val sx = ((i * 197 + 43) % 1000) / 1000f * width
                val sy = ((i * 131 + 19) % 1000) / 1000f * (height * 0.42f)
                val r = if (i % 5 == 0) 2.2f else 1.2f
                canvas.drawCircle(sx, sy, r, p)
            }
        } else if (!atmosphere.hasRain) {
            val sunScreenX = width * (0.5f + 0.38f * cos(sunRad).toFloat())
            val sunScreenY = height * (if (atmosphere == AtmospherePreset.GOLDEN_HOUR) 0.34f else 0.20f)
            val sunColor = if (atmosphere == AtmospherePreset.GOLDEN_HOUR) {
                Color.argb(195, 255, 196, 102)
            } else {
                Color.argb(175, 255, 248, 220)
            }
            p.shader = RadialGradient(
                sunScreenX, sunScreenY, width * 0.22f,
                intArrayOf(sunColor, Color.argb(55, 255, 220, 150), Color.TRANSPARENT),
                floatArrayOf(0f, 0.35f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(sunScreenX, sunScreenY, width * 0.22f, p)
            p.shader = null
        }

        // 2. Camera Rig Setup
        val buildingW = spec.widthM.coerceIn(6f, 36f)
        val buildingD = spec.depthM.coerceIn(6f, 36f)
        val totalH = (spec.floors * spec.floorHeightM).coerceIn(3f, 35f)
        val radiusBase = max(buildingW, buildingD) * 1.48f + totalH * 0.45f

        val baseAngleDeg = manualOrbitDeg + when (cameraMode) {
            CameraPathMode.ORBIT_HERO -> cameraProgress * 360f
            CameraPathMode.DOLLY_APPROACH -> -32f + cameraProgress * 64f
            CameraPathMode.AERIAL_DRONE -> 20f + cameraProgress * 120f
        }
        val camAngle = Math.toRadians(baseAngleDeg.toDouble())
        val camDist = when (cameraMode) {
            CameraPathMode.ORBIT_HERO -> radiusBase
            CameraPathMode.DOLLY_APPROACH -> radiusBase * (1.35f - 0.55f * cameraProgress)
            CameraPathMode.AERIAL_DRONE -> radiusBase * 1.18f
        }
        val camHeight = when (cameraMode) {
            CameraPathMode.ORBIT_HERO -> totalH * 0.52f + 2.6f + sin(cameraProgress * 2.0 * PI).toFloat() * 1.4f
            CameraPathMode.DOLLY_APPROACH -> 2.1f + (1f - cameraProgress) * (totalH * 0.35f)
            CameraPathMode.AERIAL_DRONE -> totalH * 1.35f + 5.5f
        }

        val camPos = Vec3(
            x = (camDist * cos(camAngle)).toFloat(),
            y = camHeight,
            z = (camDist * sin(camAngle)).toFloat()
        )
        val target = Vec3(0f, totalH * 0.42f, 0f)

        // Camera basis
        val fwd = normalize(Vec3(target.x - camPos.x, target.y - camPos.y, target.z - camPos.z))
        val worldUp = Vec3(0f, 1f, 0f)
        val right = normalize(cross(fwd, worldUp))
        val up = cross(right, fwd)
        val focal = min(width, height) * 1.22f

        fun project(v: Vec3): ProjectedPt? {
            val rel = Vec3(v.x - camPos.x, v.y - camPos.y, v.z - camPos.z)
            val zCam = dot(rel, fwd)
            if (zCam <= 0.4f) return null
            val xCam = dot(rel, right)
            val yCam = dot(rel, up)
            val sx = width * 0.5f + (xCam / zCam) * focal
            val sy = height * 0.54f - (yCam / zCam) * focal
            return ProjectedPt(sx, sy, zCam)
        }

        // Horizon / Distant Ground Plane
        val horizonY = (height * 0.54f + (fwd.y / max(0.25f, sqrt(fwd.x * fwd.x + fwd.z * fwd.z))) * focal * 0.18f)
            .coerceIn(height * 0.35f, height * 0.68f)

        val groundColors = when (atmosphere) {
            AtmospherePreset.CERAH_PAGI -> intArrayOf(Color.rgb(92, 134, 88), Color.rgb(58, 96, 56))
            AtmospherePreset.GOLDEN_HOUR -> intArrayOf(Color.rgb(110, 102, 66), Color.rgb(66, 68, 44))
            AtmospherePreset.MALAM_ARSITEKTURAL -> intArrayOf(Color.rgb(22, 34, 38), Color.rgb(12, 20, 26))
            AtmospherePreset.HUJAN_TROPIS -> intArrayOf(Color.rgb(62, 82, 74), Color.rgb(42, 58, 56))
        }
        p.shader = LinearGradient(
            0f, horizonY, 0f, height,
            groundColors[0], groundColors[1], Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, horizonY, width, height, p)
        p.shader = null

        // Helper to draw filled + stroked 3D quad
        fun drawQuad3D(pts: List<Vec3>, fillColor: Int, strokeColor: Int? = null, strokeW: Float = 1.2f) {
            val proj = pts.mapNotNull { project(it) }
            if (proj.size < 3) return
            val path = Path().apply {
                moveTo(proj[0].x, proj[0].y)
                for (i in 1 until proj.size) lineTo(proj[i].x, proj[i].y)
                close()
            }
            p.style = Paint.Style.FILL
            p.color = fillColor
            canvas.drawPath(path, p)
            if (strokeColor != null) {
                p.style = Paint.Style.STROKE
                p.strokeWidth = strokeW
                p.color = strokeColor
                canvas.drawPath(path, p)
                p.style = Paint.Style.FILL
            }
        }

        // 3. Site Hardscape, Driveway, Reflecting Pool & Cast Shadow
        val hw = buildingW * 0.5f
        val hd = buildingD * 0.5f
        val lotPad = 3.2f
        val concretePadColor = when (atmosphere) {
            AtmospherePreset.MALAM_ARSITEKTURAL -> Color.rgb(46, 54, 68)
            AtmospherePreset.HUJAN_TROPIS -> Color.rgb(96, 108, 118)
            else -> Color.rgb(198, 202, 206)
        }
        drawQuad3D(
            listOf(
                Vec3(-hw - lotPad, 0.02f, -hd - lotPad),
                Vec3(hw + lotPad, 0.02f, -hd - lotPad),
                Vec3(hw + lotPad, 0.02f, hd + lotPad + 2.5f),
                Vec3(-hw - lotPad, 0.02f, hd + lotPad + 2.5f)
            ),
            fillColor = concretePadColor,
            strokeColor = Color.argb(65, 30, 41, 59)
        )

        // Reflecting Pool in front-right terrace
        val poolColor = when (atmosphere) {
            AtmospherePreset.CERAH_PAGI -> Color.rgb(42, 158, 212)
            AtmospherePreset.GOLDEN_HOUR -> Color.rgb(208, 134, 96)
            AtmospherePreset.MALAM_ARSITEKTURAL -> Color.rgb(24, 92, 138)
            AtmospherePreset.HUJAN_TROPIS -> Color.rgb(72, 112, 132)
        }
        drawQuad3D(
            listOf(
                Vec3(0.4f, 0.04f, hd + 0.6f),
                Vec3(hw + 1.8f, 0.04f, hd + 0.6f),
                Vec3(hw + 1.8f, 0.04f, hd + 3.4f),
                Vec3(0.4f, 0.04f, hd + 3.4f)
            ),
            fillColor = poolColor,
            strokeColor = Color.argb(120, 255, 255, 255),
            strokeW = 1.6f
        )

        // Cast ground shadow from building based on sun azimuth
        if (!atmosphere.isNight && !atmosphere.hasRain) {
            val shScale = if (atmosphere == AtmospherePreset.GOLDEN_HOUR) 0.85f else 0.48f
            val shDx = -cos(sunRad).toFloat() * totalH * shScale
            val shDz = -sin(sunRad).toFloat() * totalH * shScale
            drawQuad3D(
                listOf(
                    Vec3(-hw, 0.03f, hd),
                    Vec3(hw, 0.03f, hd),
                    Vec3(hw + shDx, 0.03f, hd + shDz),
                    Vec3(-hw + shDx, 0.03f, hd + shDz)
                ),
                fillColor = Color.argb(72, 10, 18, 32)
            )
            drawQuad3D(
                listOf(
                    Vec3(hw, 0.03f, -hd),
                    Vec3(hw, 0.03f, hd),
                    Vec3(hw + shDx, 0.03f, hd + shDz),
                    Vec3(hw + shDx, 0.03f, -hd + shDz)
                ),
                fillColor = Color.argb(65, 10, 18, 32)
            )
        }

        // 4. Build 3D Building Faces (Walls, Glass Bays, Slabs, Roof)
        val faces = mutableListOf<Face3D>()

        val sunDir = Vec3(cos(sunRad).toFloat(), 0.6f, sin(sunRad).toFloat())
        fun shade(baseR: Int, baseG: Int, baseB: Int, nx: Float, ny: Float, nz: Float): Int {
            val sunDot = max(0f, nx * sunDir.x + ny * sunDir.y + nz * sunDir.z)
            val ambient = when (atmosphere) {
                AtmospherePreset.MALAM_ARSITEKTURAL -> 0.28f
                AtmospherePreset.HUJAN_TROPIS -> 0.56f
                else -> 0.62f
            }
            val lit = (ambient + sunDot * if (atmosphere.isNight) 0.15f else 0.42f).coerceIn(0.22f, 1.05f)
            val tintR = if (atmosphere == AtmospherePreset.GOLDEN_HOUR) 1.08f else 1.0f
            val tintB = if (atmosphere == AtmospherePreset.MALAM_ARSITEKTURAL) 1.15f else 1.0f
            return Color.rgb(
                (baseR * lit * tintR).toInt().coerceIn(0, 255),
                (baseG * lit).toInt().coerceIn(0, 255),
                (baseB * lit * tintB).toInt().coerceIn(0, 255)
            )
        }

        val wallBase = when (spec.wallMaterial) {
            WallMaterialChoice.HEBEL -> Triple(236, 234, 228)
            WallMaterialChoice.BATA_MERAH -> Triple(214, 158, 128)
            WallMaterialChoice.BATAKO -> Triple(192, 198, 204)
        }
        val slabBase = Triple(168, 178, 192)
        val frameBase = if (spec.structuralSystem == DesignStructuralSystem.BAJA_WF) {
            Triple(56, 74, 94)
        } else {
            Triple(218, 224, 230)
        }

        val glassColor = when (atmosphere) {
            AtmospherePreset.CERAH_PAGI -> Color.argb(215, 78, 152, 208)
            AtmospherePreset.GOLDEN_HOUR -> Color.argb(220, 232, 156, 98)
            AtmospherePreset.MALAM_ARSITEKTURAL -> Color.argb(235, 255, 206, 118) // glowing warm interior!
            AtmospherePreset.HUJAN_TROPIS -> Color.argb(215, 196, 174, 124)
        }

        val fh = spec.floorHeightM
        for (lv in 0 until spec.floors) {
            val y0 = lv * fh
            val y1 = (lv + 1) * fh
            val slabTop = y0 + 0.18f
            val inset = 0.16f

            // 4 Main Wall Planes per Floor
            // Front (+Z)
            faces += Face3D(
                listOf(Vec3(-hw + inset, y0, hd - inset), Vec3(hw - inset, y0, hd - inset), Vec3(hw - inset, y1, hd - inset), Vec3(-hw + inset, y1, hd - inset)),
                fillColor = shade(wallBase.first, wallBase.second, wallBase.third, 0f, 0f, 1f),
                strokeColor = Color.argb(70, 15, 23, 42)
            )
            // Back (-Z)
            faces += Face3D(
                listOf(Vec3(hw - inset, y0, -hd + inset), Vec3(-hw + inset, y0, -hd + inset), Vec3(-hw + inset, y1, -hd + inset), Vec3(hw - inset, y1, -hd + inset)),
                fillColor = shade(wallBase.first, wallBase.second, wallBase.third, 0f, 0f, -1f),
                strokeColor = Color.argb(70, 15, 23, 42)
            )
            // Right (+X)
            faces += Face3D(
                listOf(Vec3(hw - inset, y0, hd - inset), Vec3(hw - inset, y0, -hd + inset), Vec3(hw - inset, y1, -hd + inset), Vec3(hw - inset, y1, hd - inset)),
                fillColor = shade(wallBase.first, wallBase.second, wallBase.third, 1f, 0f, 0f),
                strokeColor = Color.argb(70, 15, 23, 42)
            )
            // Left (-X)
            faces += Face3D(
                listOf(Vec3(-hw + inset, y0, -hd + inset), Vec3(-hw + inset, y0, hd - inset), Vec3(-hw + inset, y1, hd - inset), Vec3(-hw + inset, y1, -hd + inset)),
                fillColor = shade(wallBase.first, wallBase.second, wallBase.third, -1f, 0f, 0f),
                strokeColor = Color.argb(70, 15, 23, 42)
            )

            // Architectural Curtain Windows per bay on Front & Back & Sides
            val winY0 = y0 + 0.65f
            val winY1 = y1 - 0.35f
            val bayStepX = (buildingW - 0.6f) / spec.baysX
            for (bx in 0 until spec.baysX) {
                val wx0 = -hw + 0.3f + bx * bayStepX + 0.25f
                val wx1 = -hw + 0.3f + (bx + 1) * bayStepX - 0.25f
                if (wx1 > wx0) {
                    // Front window
                    faces += Face3D(
                        listOf(Vec3(wx0, winY0, hd - 0.08f), Vec3(wx1, winY0, hd - 0.08f), Vec3(wx1, winY1, hd - 0.08f), Vec3(wx0, winY1, hd - 0.08f)),
                        fillColor = glassColor,
                        strokeColor = Color.rgb(30, 41, 59),
                        strokeWidth = 2.0f,
                        isGlass = true
                    )
                    // Back window
                    faces += Face3D(
                        listOf(Vec3(wx1, winY0, -hd + 0.08f), Vec3(wx0, winY0, -hd + 0.08f), Vec3(wx0, winY1, -hd + 0.08f), Vec3(wx1, winY1, -hd + 0.08f)),
                        fillColor = glassColor,
                        strokeColor = Color.rgb(30, 41, 59),
                        strokeWidth = 2.0f,
                        isGlass = true
                    )
                }
            }

            val bayStepZ = (buildingD - 0.6f) / spec.baysY
            for (bz in 0 until spec.baysY) {
                val wz0 = -hd + 0.3f + bz * bayStepZ + 0.28f
                val wz1 = -hd + 0.3f + (bz + 1) * bayStepZ - 0.28f
                if (wz1 > wz0) {
                    faces += Face3D(
                        listOf(Vec3(hw - 0.08f, winY0, wz1), Vec3(hw - 0.08f, winY0, wz0), Vec3(hw - 0.08f, winY1, wz0), Vec3(hw - 0.08f, winY1, wz1)),
                        fillColor = glassColor,
                        strokeColor = Color.rgb(30, 41, 59),
                        strokeWidth = 1.8f,
                        isGlass = true
                    )
                    faces += Face3D(
                        listOf(Vec3(-hw + 0.08f, winY0, wz0), Vec3(-hw + 0.08f, winY0, wz1), Vec3(-hw + 0.08f, winY1, wz1), Vec3(-hw + 0.08f, winY1, wz0)),
                        fillColor = glassColor,
                        strokeColor = Color.rgb(30, 41, 59),
                        strokeWidth = 1.8f,
                        isGlass = true
                    )
                }
            }

            // Cantilevered Floor Slab Band / Balcony Apron
            val overhang = if (lv > 0) 0.42f else 0.2f
            val sw = hw + overhang
            val sd = hd + overhang
            val sbColorFront = shade(slabBase.first, slabBase.second, slabBase.third, 0f, 0.2f, 1f)
            val sbColorSide = shade(slabBase.first, slabBase.second, slabBase.third, 1f, 0.2f, 0f)
            faces += Face3D(listOf(Vec3(-sw, y0, sd), Vec3(sw, y0, sd), Vec3(sw, slabTop, sd), Vec3(-sw, slabTop, sd)), sbColorFront, Color.argb(90, 15, 23, 42))
            faces += Face3D(listOf(Vec3(sw, y0, -sd), Vec3(-sw, y0, -sd), Vec3(-sw, slabTop, -sd), Vec3(sw, slabTop, -sd)), sbColorFront, Color.argb(90, 15, 23, 42))
            faces += Face3D(listOf(Vec3(sw, y0, sd), Vec3(sw, y0, -sd), Vec3(sw, slabTop, -sd), Vec3(sw, slabTop, sd)), sbColorSide, Color.argb(90, 15, 23, 42))
            faces += Face3D(listOf(Vec3(-sw, y0, -sd), Vec3(-sw, y0, sd), Vec3(-sw, slabTop, sd), Vec3(-sw, slabTop, -sd)), sbColorSide, Color.argb(90, 15, 23, 42))
        }

        // Top Ring Beam / Roof Fascia
        val roofBaseY = spec.floors * fh
        val roofOverhang = 0.75f
        val rw = hw + roofOverhang
        val rd = hd + roofOverhang
        when (spec.roofType) {
            RoofDesignChoice.LIMASAN_BAJA_RINGAN -> {
                val ridgeH = roofBaseY + min(buildingW, buildingD) * 0.26f + 1.1f
                val ridgeLen = max(0.8f, (buildingD - buildingW) * 0.45f)
                val roofBaseColor = Triple(138, 68, 52) // terracotta / bitumen shingle
                val pFL = Vec3(-rw, roofBaseY, rd)
                val pFR = Vec3(rw, roofBaseY, rd)
                val pBR = Vec3(rw, roofBaseY, -rd)
                val pBL = Vec3(-rw, roofBaseY, -rd)
                val rF = Vec3(0f, ridgeH, ridgeLen)
                val rB = Vec3(0f, ridgeH, -ridgeLen)
                faces += Face3D(listOf(pFL, pFR, rF), shade(roofBaseColor.first, roofBaseColor.second, roofBaseColor.third, 0f, 0.6f, 0.8f), Color.argb(120, 40, 20, 15))
                faces += Face3D(listOf(pBR, pBL, rB), shade(roofBaseColor.first, roofBaseColor.second, roofBaseColor.third, 0f, 0.6f, -0.8f), Color.argb(120, 40, 20, 15))
                faces += Face3D(listOf(pFR, pBR, rB, rF), shade(roofBaseColor.first, roofBaseColor.second, roofBaseColor.third, 0.8f, 0.6f, 0f), Color.argb(120, 40, 20, 15))
                faces += Face3D(listOf(pBL, pFL, rF, rB), shade(roofBaseColor.first, roofBaseColor.second, roofBaseColor.third, -0.8f, 0.6f, 0f), Color.argb(120, 40, 20, 15))
            }
            RoofDesignChoice.PELANA_WF -> {
                val ridgeH = roofBaseY + buildingW * 0.24f + 1.0f
                val roofBaseColor = Triple(64, 92, 122) // architectural zincalume slate blue
                val pFL = Vec3(-rw, roofBaseY, rd)
                val pFR = Vec3(rw, roofBaseY, rd)
                val pBR = Vec3(rw, roofBaseY, -rd)
                val pBL = Vec3(-rw, roofBaseY, -rd)
                val rF = Vec3(0f, ridgeH, rd)
                val rB = Vec3(0f, ridgeH, -rd)
                faces += Face3D(listOf(pFR, pBR, rB, rF), shade(roofBaseColor.first, roofBaseColor.second, roofBaseColor.third, 0.7f, 0.7f, 0f), Color.argb(120, 20, 30, 45))
                faces += Face3D(listOf(pBL, pFL, rF, rB), shade(roofBaseColor.first, roofBaseColor.second, roofBaseColor.third, -0.7f, 0.7f, 0f), Color.argb(120, 20, 30, 45))
                faces += Face3D(listOf(pFL, pFR, rF), shade(wallBase.first, wallBase.second, wallBase.third, 0f, 0.2f, 1f), Color.argb(100, 20, 30, 45))
                faces += Face3D(listOf(pBR, pBL, rB), shade(wallBase.first, wallBase.second, wallBase.third, 0f, 0.2f, -1f), Color.argb(100, 20, 30, 45))
            }
            RoofDesignChoice.DAK_BETON -> {
                val parapetTop = roofBaseY + 0.65f
                val pColor = shade(frameBase.first, frameBase.second, frameBase.third, 0.3f, 0.8f, 0.3f)
                faces += Face3D(listOf(Vec3(-hw, roofBaseY, hd), Vec3(hw, roofBaseY, hd), Vec3(hw, parapetTop, hd), Vec3(-hw, parapetTop, hd)), pColor, Color.argb(90, 15, 23, 42))
                faces += Face3D(listOf(Vec3(hw, roofBaseY, -hd), Vec3(-hw, roofBaseY, -hd), Vec3(-hw, parapetTop, -hd), Vec3(hw, parapetTop, -hd)), pColor, Color.argb(90, 15, 23, 42))
                faces += Face3D(listOf(Vec3(hw, roofBaseY, hd), Vec3(hw, roofBaseY, -hd), Vec3(hw, parapetTop, -hd), Vec3(hw, parapetTop, hd)), pColor, Color.argb(90, 15, 23, 42))
                faces += Face3D(listOf(Vec3(-hw, roofBaseY, -hd), Vec3(-hw, roofBaseY, hd), Vec3(-hw, parapetTop, hd), Vec3(-hw, parapetTop, -hd)), pColor, Color.argb(90, 15, 23, 42))
                faces += Face3D(listOf(Vec3(-hw, parapetTop, -hd), Vec3(hw, parapetTop, -hd), Vec3(hw, parapetTop, hd), Vec3(-hw, parapetTop, hd)), shade(120, 134, 148, 0f, 1f, 0f), Color.argb(90, 15, 23, 42))
            }
        }

        // Depth-sort faces (Painter's Algorithm back-to-front)
        val sortedFaces = faces.mapNotNull { face ->
            val cx = face.corners.map { it.x }.average().toFloat()
            val cy = face.corners.map { it.y }.average().toFloat()
            val cz = face.corners.map { it.z }.average().toFloat()
            val dx = cx - camPos.x
            val dy = cy - camPos.y
            val dz = cz - camPos.z
            val distSq = dx * dx + dy * dy + dz * dz
            distSq to face
        }.sortedByDescending { it.first }

        for ((_, face) in sortedFaces) {
            drawQuad3D(face.corners, face.fillColor, face.strokeColor, face.strokeWidth)
        }

        // Exterior Structural Columns Silhouette lines
        p.style = Paint.Style.STROKE
        p.color = shade(frameBase.first, frameBase.second, frameBase.third, 0.2f, 0.4f, 0.8f)
        p.strokeWidth = 3.2f
        for (ix in 0..spec.baysX) {
            val x = -hw + ix * (buildingW / spec.baysX)
            for (iz in listOf(0, spec.baysY)) {
                val z = -hd + iz * (buildingD / spec.baysY)
                val bPt = project(Vec3(x, 0f, z))
                val tPt = project(Vec3(x, roofBaseY, z))
                if (bPt != null && tPt != null) {
                    canvas.drawLine(bPt.x, bPt.y, tPt.x, tPt.y, p)
                }
            }
        }
        p.style = Paint.Style.FILL

        // 5. Tropical Architectural Trees around perimeter
        val treeCoords = listOf(
            Vec3(-hw - 2.3f, 0f, hd + 1.6f),
            Vec3(hw + 2.4f, 0f, -hd + 0.5f),
            Vec3(-hw - 2.4f, 0f, -hd - 1.2f)
        )
        val foliageColor = when (atmosphere) {
            AtmospherePreset.MALAM_ARSITEKTURAL -> Color.rgb(22, 56, 40)
            AtmospherePreset.GOLDEN_HOUR -> Color.rgb(74, 114, 52)
            else -> Color.rgb(48, 122, 62)
        }
        treeCoords.sortedByDescending { t ->
            val dx = t.x - camPos.x; val dz = t.z - camPos.z; dx * dx + dz * dz
        }.forEach { tree ->
            val base = project(tree)
            val top = project(Vec3(tree.x, 3.6f, tree.z))
            if (base != null && top != null) {
                val treeHeightPx = max(12f, base.y - top.y)
                p.color = Color.rgb(92, 66, 46)
                p.strokeWidth = (treeHeightPx * 0.09f).coerceIn(2f, 7f)
                p.style = Paint.Style.STROKE
                canvas.drawLine(base.x, base.y, top.x, top.y + treeHeightPx * 0.35f, p)
                p.style = Paint.Style.FILL
                p.color = foliageColor
                canvas.drawCircle(top.x, top.y + treeHeightPx * 0.18f, treeHeightPx * 0.38f, p)
                p.color = Color.argb(75, 160, 220, 130)
                canvas.drawCircle(top.x - treeHeightPx * 0.08f, top.y + treeHeightPx * 0.10f, treeHeightPx * 0.22f, p)
            }
        }

        // 6. Rain effect for HUJAN_TROPIS
        if (atmosphere.hasRain) {
            p.style = Paint.Style.STROKE
            p.color = Color.argb(105, 220, 236, 250)
            p.strokeWidth = 1.6f
            val seedOffset = (cameraProgress * 300f)
            for (i in 0 until 75) {
                val rx = ((i * 89 + seedOffset * 1.3f) % width)
                val ry = ((i * 143 + seedOffset * 4.2f) % height)
                canvas.drawLine(rx, ry, rx - 10f, ry + 24f, p)
            }
            p.style = Paint.Style.FILL
        }

        // 7. Architectural Cinema Watermark HUD
        if (showWatermark) {
            val badgeH = max(38f, height * 0.11f)
            p.color = Color.argb(165, 9, 17, 30)
            canvas.drawRect(0f, height - badgeH, width, height, p)

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = max(14f, height * 0.036f)
                isFakeBoldText = true
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(147, 197, 253)
                textSize = max(11f, height * 0.026f)
            }
            canvas.drawText(
                "${spec.projectName} • ${spec.floors} Lt (${spec.totalAreaSqm.toInt()} m²)",
                18f,
                height - badgeH * 0.50f,
                titlePaint
            )
            canvas.drawText(
                "${spec.structuralSystem.label} • ${atmosphere.label} • SipilNusa 3D Real",
                18f,
                height - badgeH * 0.18f,
                subPaint
            )
        }
    }

    private fun dot(a: Vec3, b: Vec3): Float = a.x * b.x + a.y * b.y + a.z * b.z

    private fun cross(a: Vec3, b: Vec3): Vec3 = Vec3(
        a.y * b.z - a.z * b.y,
        a.z * b.x - a.x * b.z,
        a.x * b.y - a.y * b.x
    )

    private fun normalize(v: Vec3): Vec3 {
        val len = sqrt(v.x * v.x + v.y * v.y + v.z * v.z).coerceAtLeast(1e-5f)
        return Vec3(v.x / len, v.y / len, v.z / len)
    }
}
