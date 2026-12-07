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

enum class RenderEngineMode(val label: String, val badgeText: String) {
    D5_RAYTRACE("D5 Raytrace GI", "D5 GI 4K"),
    LUMION_CINEMA("Lumion Real Skies", "LUMION PRO"),
    TWILIGHT_LUX("Architectural Lux", "LUX STUDIO")
}

private class RenderScratch(maxFaces: Int = 900) {
    val capacity = maxFaces
    val x0 = FloatArray(maxFaces)
    val y0 = FloatArray(maxFaces)
    val z0 = FloatArray(maxFaces)
    val x1 = FloatArray(maxFaces)
    val y1 = FloatArray(maxFaces)
    val z1 = FloatArray(maxFaces)
    val x2 = FloatArray(maxFaces)
    val y2 = FloatArray(maxFaces)
    val z2 = FloatArray(maxFaces)
    val x3 = FloatArray(maxFaces)
    val y3 = FloatArray(maxFaces)
    val z3 = FloatArray(maxFaces)
    val cornerCount = IntArray(maxFaces)
    val fillColors = IntArray(maxFaces)
    val strokeColors = IntArray(maxFaces)
    val strokeWidths = FloatArray(maxFaces)
    val distSq = FloatArray(maxFaces)
    val order = IntArray(maxFaces)
    var count = 0

    val projX = FloatArray(4)
    val projY = FloatArray(4)

    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        isFakeBoldText = true
    }
    val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(147, 197, 253)
    }
    val path = Path()

    fun reset() {
        count = 0
    }

    fun addTri(
        ax: Float, ay: Float, az: Float,
        bx: Float, by: Float, bz: Float,
        cx: Float, cy: Float, cz: Float,
        fillColor: Int,
        strokeColor: Int = 0,
        strokeWidth: Float = 1.2f
    ) {
        val i = count
        if (i >= capacity) return
        x0[i] = ax; y0[i] = ay; z0[i] = az
        x1[i] = bx; y1[i] = by; z1[i] = bz
        x2[i] = cx; y2[i] = cy; z2[i] = cz
        cornerCount[i] = 3
        fillColors[i] = fillColor
        strokeColors[i] = strokeColor
        strokeWidths[i] = strokeWidth
        count = i + 1
    }

    fun addQuad(
        ax: Float, ay: Float, az: Float,
        bx: Float, by: Float, bz: Float,
        cx: Float, cy: Float, cz: Float,
        dx: Float, dy: Float, dz: Float,
        fillColor: Int,
        strokeColor: Int = 0,
        strokeWidth: Float = 1.2f
    ) {
        val i = count
        if (i >= capacity) return
        x0[i] = ax; y0[i] = ay; z0[i] = az
        x1[i] = bx; y1[i] = by; z1[i] = bz
        x2[i] = cx; y2[i] = cy; z2[i] = cz
        x3[i] = dx; y3[i] = dy; z3[i] = dz
        cornerCount[i] = 4
        fillColors[i] = fillColor
        strokeColors[i] = strokeColor
        strokeWidths[i] = strokeWidth
        count = i + 1
    }
}

object LumionSceneRenderer {

    private val threadScratch = object : ThreadLocal<RenderScratch>() {
        override fun initialValue(): RenderScratch = RenderScratch()
    }

    private val skyMorning = intArrayOf(Color.rgb(32, 108, 194), Color.rgb(112, 178, 236), Color.rgb(214, 236, 252))
    private val skyGolden = intArrayOf(Color.rgb(42, 34, 82), Color.rgb(206, 98, 66), Color.rgb(252, 198, 118))
    private val skyNight = intArrayOf(Color.rgb(7, 13, 28), Color.rgb(16, 30, 60), Color.rgb(30, 50, 82))
    private val skyRain = intArrayOf(Color.rgb(52, 68, 84), Color.rgb(92, 112, 128), Color.rgb(154, 172, 184))
    private val skyStops = floatArrayOf(0f, 0.55f, 1f)
    private val sunStops = floatArrayOf(0f, 0.35f, 1f)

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
        showWatermark: Boolean = true,
        manualPitchDeg: Float = 0f,
        zoomScale: Float = 1.0f,
        renderEngine: RenderEngineMode = RenderEngineMode.D5_RAYTRACE
    ) {
        if (width <= 2f || height <= 2f) return

        val s = threadScratch.get()!!
        s.reset()
        val p = s.fillPaint
        val sp = s.strokePaint
        p.shader = null

        // 1. Real Skies Sky Dome + Volumetric Cloud Layer
        val skyColors = when (atmosphere) {
            AtmospherePreset.CERAH_PAGI -> skyMorning
            AtmospherePreset.GOLDEN_HOUR -> skyGolden
            AtmospherePreset.MALAM_ARSITEKTURAL -> skyNight
            AtmospherePreset.HUJAN_TROPIS -> skyRain
        }
        p.shader = LinearGradient(
            0f, 0f, 0f, height * 0.68f,
            skyColors, skyStops,
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width, height, p)
        p.shader = null

        // Stars at night or volumetric Real Skies clouds & sun glow
        val sunRad = sunAzimuthDeg * (PI / 180.0)
        if (atmosphere == AtmospherePreset.MALAM_ARSITEKTURAL) {
            p.color = Color.argb(190, 230, 240, 255)
            for (i in 0 until 45) {
                val sx = ((i * 197 + 43) % 1000) / 1000f * width
                val sy = ((i * 131 + 19) % 1000) / 1000f * (height * 0.42f)
                val r = if (i % 5 == 0) 2.2f else 1.2f
                canvas.drawCircle(sx, sy, r, p)
            }
        } else {
            // Soft Real Skies cumulus puffs drifting smoothly with cameraProgress
            val cloudAlpha = when (atmosphere) {
                AtmospherePreset.HUJAN_TROPIS -> 95
                AtmospherePreset.GOLDEN_HOUR -> 72
                else -> 88
            }
            val cloudR = if (atmosphere == AtmospherePreset.GOLDEN_HOUR) 255 else if (atmosphere.hasRain) 185 else 248
            val cloudG = if (atmosphere == AtmospherePreset.GOLDEN_HOUR) 216 else if (atmosphere.hasRain) 196 else 251
            val cloudB = if (atmosphere == AtmospherePreset.GOLDEN_HOUR) 186 else if (atmosphere.hasRain) 208 else 255
            p.color = Color.argb(cloudAlpha, cloudR, cloudG, cloudB)
            val drift = cameraProgress * width * 0.14f
            for (cIdx in 0..4) {
                val cx = ((cIdx * 0.24f + 0.08f) * width + drift) % (width * 1.15f) - width * 0.08f
                val cy = height * (0.11f + (cIdx % 3) * 0.065f)
                val cr = width * (0.075f + (cIdx % 2) * 0.032f)
                canvas.drawCircle(cx, cy, cr, p)
                canvas.drawCircle(cx + cr * 0.72f, cy + cr * 0.14f, cr * 0.74f, p)
                canvas.drawCircle(cx - cr * 0.68f, cy + cr * 0.18f, cr * 0.66f, p)
            }

            if (!atmosphere.hasRain) {
                val sunScreenX = width * (0.5f + 0.38f * cos(sunRad).toFloat())
                val sunScreenY = height * (if (atmosphere == AtmospherePreset.GOLDEN_HOUR) 0.34f else 0.20f)
                val sunColor = if (atmosphere == AtmospherePreset.GOLDEN_HOUR) {
                    Color.argb(210, 255, 196, 102)
                } else {
                    Color.argb(185, 255, 248, 224)
                }
                p.shader = RadialGradient(
                    sunScreenX, sunScreenY, width * 0.26f,
                    intArrayOf(sunColor, Color.argb(65, 255, 220, 150), Color.TRANSPARENT),
                    sunStops,
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(sunScreenX, sunScreenY, width * 0.26f, p)
                p.shader = null
            }
        }

        // 2. Camera Rig Setup (Orbit, Pitch Tilt & Zoom)
        val buildingW = spec.widthM.coerceIn(6f, 36f)
        val buildingD = spec.depthM.coerceIn(6f, 36f)
        val totalH = (spec.floors * spec.floorHeightM).coerceIn(3f, 35f)
        val zoomClamped = zoomScale.coerceIn(0.65f, 1.85f)
        val radiusBase = (max(buildingW, buildingD) * 1.46f + totalH * 0.45f) / zoomClamped

        val baseAngleDeg = manualOrbitDeg + when (cameraMode) {
            CameraPathMode.ORBIT_HERO -> cameraProgress * 360f
            CameraPathMode.DOLLY_APPROACH -> -32f + cameraProgress * 64f
            CameraPathMode.AERIAL_DRONE -> 20f + cameraProgress * 120f
        }
        val camAngle = baseAngleDeg * (PI / 180.0)
        val camDist = when (cameraMode) {
            CameraPathMode.ORBIT_HERO -> radiusBase
            CameraPathMode.DOLLY_APPROACH -> radiusBase * (1.35f - 0.55f * cameraProgress)
            CameraPathMode.AERIAL_DRONE -> radiusBase * 1.18f
        }
        val baseCamHeight = when (cameraMode) {
            CameraPathMode.ORBIT_HERO -> totalH * 0.50f + 2.5f + sin(cameraProgress * 2.0 * PI).toFloat() * 1.1f
            CameraPathMode.DOLLY_APPROACH -> 2.1f + (1f - cameraProgress) * (totalH * 0.35f)
            CameraPathMode.AERIAL_DRONE -> totalH * 1.35f + 5.5f
        }
        val pitchOffsetY = sin(manualPitchDeg.coerceIn(-18f, 45f) * (PI / 180.0)).toFloat() * camDist * 0.58f
        val camHeight = (baseCamHeight + pitchOffsetY).coerceIn(1.35f, totalH * 3.0f + 12f)

        val camX = (camDist * cos(camAngle)).toFloat()
        val camY = camHeight
        val camZ = (camDist * sin(camAngle)).toFloat()

        val tgtX = 0f
        val tgtY = totalH * 0.42f
        val tgtZ = 0f

        var fwdX = tgtX - camX
        var fwdY = tgtY - camY
        var fwdZ = tgtZ - camZ
        val fwdLen = sqrt(fwdX * fwdX + fwdY * fwdY + fwdZ * fwdZ).coerceAtLeast(1e-5f)
        fwdX /= fwdLen; fwdY /= fwdLen; fwdZ /= fwdLen

        // right = normalize(cross(fwd, (0,1,0))) = normalize((-fwdZ, 0, fwdX))
        var rightX = -fwdZ
        var rightZ = fwdX
        val rightLen = sqrt(rightX * rightX + rightZ * rightZ).coerceAtLeast(1e-5f)
        rightX /= rightLen; rightZ /= rightLen
        val rightY = 0f

        // up = cross(right, fwd)
        val upX = rightY * fwdZ - rightZ * fwdY
        val upY = rightZ * fwdX - rightX * fwdZ
        val upZ = rightX * fwdY - rightY * fwdX
        val focal = min(width, height) * 1.22f
        val halfW = width * 0.5f
        val centerH = height * 0.54f

        fun projectX(vx: Float, vy: Float, vz: Float): Float {
            val rx = vx - camX; val ry = vy - camY; val rz = vz - camZ
            val zCam = rx * fwdX + ry * fwdY + rz * fwdZ
            if (zCam <= 0.4f) return Float.NaN
            val xCam = rx * rightX + ry * rightY + rz * rightZ
            return halfW + (xCam / zCam) * focal
        }

        fun projectY(vx: Float, vy: Float, vz: Float): Float {
            val rx = vx - camX; val ry = vy - camY; val rz = vz - camZ
            val zCam = rx * fwdX + ry * fwdY + rz * fwdZ
            if (zCam <= 0.4f) return Float.NaN
            val yCam = rx * upX + ry * upY + rz * upZ
            return centerH - (yCam / zCam) * focal
        }

        // Horizon / Distant Ground Plane
        val horizonY = (centerH + (fwdY / max(0.25f, sqrt(fwdX * fwdX + fwdZ * fwdZ))) * focal * 0.18f)
            .coerceIn(height * 0.32f, height * 0.72f)

        val groundC0: Int
        val groundC1: Int
        when (atmosphere) {
            AtmospherePreset.CERAH_PAGI -> { groundC0 = Color.rgb(92, 134, 88); groundC1 = Color.rgb(58, 96, 56) }
            AtmospherePreset.GOLDEN_HOUR -> { groundC0 = Color.rgb(110, 102, 66); groundC1 = Color.rgb(66, 68, 44) }
            AtmospherePreset.MALAM_ARSITEKTURAL -> { groundC0 = Color.rgb(22, 34, 38); groundC1 = Color.rgb(12, 20, 26) }
            AtmospherePreset.HUJAN_TROPIS -> { groundC0 = Color.rgb(62, 82, 74); groundC1 = Color.rgb(42, 58, 56) }
        }
        p.shader = LinearGradient(0f, horizonY, 0f, height, groundC0, groundC1, Shader.TileMode.CLAMP)
        canvas.drawRect(0f, horizonY, width, height, p)
        p.shader = null

        // Atmospheric Aerial Perspective Horizon Haze (Lumion / D5 Depth Fog)
        val hazeAlpha = if (atmosphere == AtmospherePreset.MALAM_ARSITEKTURAL) 80 else 115
        val hazeColor = when (atmosphere) {
            AtmospherePreset.GOLDEN_HOUR -> Color.argb(hazeAlpha, 252, 206, 156)
            AtmospherePreset.MALAM_ARSITEKTURAL -> Color.argb(hazeAlpha, 26, 44, 72)
            AtmospherePreset.HUJAN_TROPIS -> Color.argb(hazeAlpha, 158, 174, 186)
            AtmospherePreset.CERAH_PAGI -> Color.argb(hazeAlpha, 208, 232, 248)
        }
        p.shader = LinearGradient(
            0f, horizonY - height * 0.08f,
            0f, horizonY + height * 0.09f,
            intArrayOf(Color.TRANSPARENT, hazeColor, Color.TRANSPARENT),
            floatArrayOf(0f, 0.5f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, horizonY - height * 0.08f, width, horizonY + height * 0.09f, p)
        p.shader = null

        fun drawImmediateQuad(
            ax: Float, ay: Float, az: Float,
            bx: Float, by: Float, bz: Float,
            cx: Float, cy: Float, cz: Float,
            dx: Float, dy: Float, dz: Float,
            fillColor: Int,
            strokeColor: Int = 0,
            strokeW: Float = 1.2f
        ) {
            val px0 = projectX(ax, ay, az); val py0 = projectY(ax, ay, az)
            val px1 = projectX(bx, by, bz); val py1 = projectY(bx, by, bz)
            val px2 = projectX(cx, cy, cz); val py2 = projectY(cx, cy, cz)
            val px3 = projectX(dx, dy, dz); val py3 = projectY(dx, dy, dz)
            if (px0.isNaN() || px1.isNaN() || px2.isNaN() || px3.isNaN()) return
            s.path.rewind()
            s.path.moveTo(px0, py0)
            s.path.lineTo(px1, py1)
            s.path.lineTo(px2, py2)
            s.path.lineTo(px3, py3)
            s.path.close()
            p.color = fillColor
            canvas.drawPath(s.path, p)
            if (strokeColor != 0) {
                sp.color = strokeColor
                sp.strokeWidth = strokeW
                canvas.drawPath(s.path, sp)
            }
        }

        // 3. Site Hardscape, Driveway Pavers, Reflecting Pool & Cast Shadow
        val hw = buildingW * 0.5f
        val hd = buildingD * 0.5f
        val lotPad = 3.2f
        val concretePadColor = when (atmosphere) {
            AtmospherePreset.MALAM_ARSITEKTURAL -> Color.rgb(46, 54, 68)
            AtmospherePreset.HUJAN_TROPIS -> Color.rgb(96, 108, 118)
            else -> Color.rgb(198, 202, 206)
        }
        drawImmediateQuad(
            -hw - lotPad, 0.02f, -hd - lotPad,
            hw + lotPad, 0.02f, -hd - lotPad,
            hw + lotPad, 0.02f, hd + lotPad + 2.8f,
            -hw - lotPad, 0.02f, hd + lotPad + 2.8f,
            fillColor = concretePadColor,
            strokeColor = Color.argb(65, 30, 41, 59)
        )

        // Front Driveway / Walkway Slate Paver Band
        val walkwayColor = when (atmosphere) {
            AtmospherePreset.MALAM_ARSITEKTURAL -> Color.rgb(68, 76, 88)
            AtmospherePreset.HUJAN_TROPIS -> Color.rgb(74, 86, 98)
            else -> Color.rgb(156, 163, 175)
        }
        drawImmediateQuad(
            -hw * 0.55f, 0.04f, hd + 0.2f,
            -0.3f, 0.04f, hd + 0.2f,
            -0.3f, 0.04f, hd + lotPad + 2.6f,
            -hw * 0.55f, 0.04f, hd + lotPad + 2.6f,
            fillColor = walkwayColor,
            strokeColor = Color.argb(80, 30, 41, 59)
        )

        // Reflecting Pool in front-right terrace + Planar Reflection + Underwater Caustics
        val poolColor = when (atmosphere) {
            AtmospherePreset.CERAH_PAGI -> Color.rgb(36, 148, 204)
            AtmospherePreset.GOLDEN_HOUR -> Color.rgb(194, 126, 92)
            AtmospherePreset.MALAM_ARSITEKTURAL -> Color.rgb(18, 78, 126)
            AtmospherePreset.HUJAN_TROPIS -> Color.rgb(68, 108, 128)
        }
        drawImmediateQuad(
            0.3f, 0.04f, hd + 0.65f,
            hw + 1.8f, 0.04f, hd + 0.65f,
            hw + 1.8f, 0.04f, hd + 3.4f,
            0.3f, 0.04f, hd + 3.4f,
            fillColor = poolColor,
            strokeColor = Color.argb(145, 226, 232, 240),
            strokeW = 2.0f
        )

        // Subtle planar reflection of facade & warm lights inside water
        val reflColor = if (atmosphere.isNight || renderEngine == RenderEngineMode.TWILIGHT_LUX) {
            Color.argb(85, 255, 204, 120)
        } else {
            Color.argb(58, 235, 246, 255)
        }
        drawImmediateQuad(
            0.7f, 0.045f, hd + 0.9f,
            min(hw + 1.4f, 3.6f), 0.045f, hd + 0.9f,
            min(hw + 1.4f, 3.6f), 0.045f, hd + 2.5f,
            0.7f, 0.045f, hd + 2.5f,
            fillColor = reflColor
        )

        // Animated water shimmer & caustics lines
        sp.color = Color.argb(115, 255, 255, 255)
        sp.strokeWidth = 1.4f
        val waveShift = sin(cameraProgress * 4.0 * PI).toFloat() * 0.38f
        for (r in 0..3) {
            val wz = hd + 1.0f + r * 0.58f
            val wx0 = 0.6f + waveShift + (r % 2) * 0.35f
            val wx1 = min(hw + 1.5f, wx0 + 1.75f)
            val rx0 = projectX(wx0, 0.05f, wz); val ry0 = projectY(wx0, 0.05f, wz)
            val rx1 = projectX(wx1, 0.05f, wz); val ry1 = projectY(wx1, 0.05f, wz)
            if (!rx0.isNaN() && !rx1.isNaN()) {
                canvas.drawLine(rx0, ry0, rx1, ry1, sp)
            }
        }

        // Cast ground shadow from building
        val sunDirX = cos(sunRad).toFloat()
        val sunDirY = 0.6f
        val sunDirZ = sin(sunRad).toFloat()
        if (!atmosphere.isNight && !atmosphere.hasRain) {
            val shScale = if (atmosphere == AtmospherePreset.GOLDEN_HOUR) 0.85f else 0.48f
            val shDx = -sunDirX * totalH * shScale
            val shDz = -sunDirZ * totalH * shScale
            drawImmediateQuad(
                -hw, 0.03f, hd, hw, 0.03f, hd, hw + shDx, 0.03f, hd + shDz, -hw + shDx, 0.03f, hd + shDz,
                fillColor = Color.argb(72, 10, 18, 32)
            )
            drawImmediateQuad(
                hw, 0.03f, -hd, hw, 0.03f, hd, hw + shDx, 0.03f, hd + shDz, hw + shDx, 0.03f, -hd + shDz,
                fillColor = Color.argb(65, 10, 18, 32)
            )
        }

        // Shading helper (no Pair/Triple allocation)
        val ambientBase = when (atmosphere) {
            AtmospherePreset.MALAM_ARSITEKTURAL -> 0.28f
            AtmospherePreset.HUJAN_TROPIS -> 0.56f
            else -> 0.62f
        }
        val sunWeight = if (atmosphere.isNight) 0.15f else 0.42f
        val tintR = if (atmosphere == AtmospherePreset.GOLDEN_HOUR) 1.08f else 1.0f
        val tintB = if (atmosphere == AtmospherePreset.MALAM_ARSITEKTURAL) 1.15f else 1.0f

        fun shade(baseR: Int, baseG: Int, baseB: Int, nx: Float, ny: Float, nz: Float): Int {
            val sunDot = max(0f, nx * sunDirX + ny * sunDirY + nz * sunDirZ)
            val lit = (ambientBase + sunDot * sunWeight).coerceIn(0.22f, 1.05f)
            return Color.rgb(
                (baseR * lit * tintR).toInt().coerceIn(0, 255),
                (baseG * lit).toInt().coerceIn(0, 255),
                (baseB * lit * tintB).toInt().coerceIn(0, 255)
            )
        }

        val wallR: Int; val wallG: Int; val wallB: Int
        when (spec.wallMaterial) {
            WallMaterialChoice.HEBEL -> { wallR = 236; wallG = 234; wallB = 228 }
            WallMaterialChoice.BATA_MERAH -> { wallR = 214; wallG = 158; wallB = 128 }
            WallMaterialChoice.BATAKO -> { wallR = 192; wallG = 198; wallB = 204 }
        }
        val frameR: Int; val frameG: Int; val frameB: Int
        if (spec.structuralSystem == DesignStructuralSystem.BAJA_WF) {
            frameR = 56; frameG = 74; frameB = 94
        } else {
            frameR = 218; frameG = 224; frameB = 230
        }

        val glassColor = when (atmosphere) {
            AtmospherePreset.CERAH_PAGI -> Color.argb(215, 78, 152, 208)
            AtmospherePreset.GOLDEN_HOUR -> Color.argb(225, 232, 156, 98)
            AtmospherePreset.MALAM_ARSITEKTURAL -> Color.argb(240, 255, 206, 118)
            AtmospherePreset.HUJAN_TROPIS -> Color.argb(215, 196, 174, 124)
        }

        // Raised Architectural Plinth
        val plinthColor = shade(115, 124, 136, 0f, 0.3f, 0.8f)
        s.addQuad(-hw - 0.1f, 0f, hd + 0.1f, hw + 0.1f, 0f, hd + 0.1f, hw + 0.1f, 0.24f, hd + 0.1f, -hw - 0.1f, 0.24f, hd + 0.1f, plinthColor)
        s.addQuad(hw + 0.1f, 0f, -hd - 0.1f, -hw - 0.1f, 0f, -hd - 0.1f, -hw - 0.1f, 0.24f, -hd - 0.1f, hw + 0.1f, 0.24f, -hd - 0.1f, plinthColor)
        s.addQuad(hw + 0.1f, 0f, hd + 0.1f, hw + 0.1f, 0f, -hd - 0.1f, hw + 0.1f, 0.24f, -hd - 0.1f, hw + 0.1f, 0.24f, hd + 0.1f, plinthColor)
        s.addQuad(-hw - 0.1f, 0f, -hd - 0.1f, -hw - 0.1f, 0f, hd + 0.1f, -hw - 0.1f, 0.24f, hd + 0.1f, -hw - 0.1f, 0.24f, -hd - 0.1f, plinthColor)

        val fh = spec.floorHeightM
        val wallStroke = Color.argb(70, 15, 23, 42)
        val slabStroke = Color.argb(90, 15, 23, 42)
        val glassStroke = Color.rgb(30, 41, 59)

        for (lv in 0 until spec.floors) {
            val y0 = lv * fh
            val y1 = (lv + 1) * fh
            val slabTop = y0 + 0.20f
            val inset = 0.16f

            val wFront = shade(wallR, wallG, wallB, 0f, 0f, 1f)
            val wBack = shade(wallR, wallG, wallB, 0f, 0f, -1f)
            val wRight = shade(wallR, wallG, wallB, 1f, 0f, 0f)
            val wLeft = shade(wallR, wallG, wallB, -1f, 0f, 0f)

            s.addQuad(-hw + inset, y0, hd - inset, hw - inset, y0, hd - inset, hw - inset, y1, hd - inset, -hw + inset, y1, hd - inset, wFront, wallStroke)
            s.addQuad(hw - inset, y0, -hd + inset, -hw + inset, y0, -hd + inset, -hw + inset, y1, -hd + inset, hw - inset, y1, -hd + inset, wBack, wallStroke)
            s.addQuad(hw - inset, y0, hd - inset, hw - inset, y0, -hd + inset, hw - inset, y1, -hd + inset, hw - inset, y1, hd - inset, wRight, wallStroke)
            s.addQuad(-hw + inset, y0, -hd + inset, -hw + inset, y0, hd - inset, -hw + inset, y1, hd - inset, -hw + inset, y1, -hd + inset, wLeft, wallStroke)

            // Windows + Ground Floor Main Entrance Door & Porch Canopy
            val winY0 = y0 + 0.65f
            val winY1 = y1 - 0.35f
            val bayStepX = (buildingW - 0.6f) / spec.baysX
            for (bx in 0 until spec.baysX) {
                val wx0 = -hw + 0.3f + bx * bayStepX + 0.25f
                val wx1 = -hw + 0.3f + (bx + 1) * bayStepX - 0.25f
                if (wx1 > wx0) {
                    if (lv == 0 && bx == 0) {
                        // Main Teak Entrance Door + Glazed Sidelight + Canopy
                        val doorW = min(1.35f, (wx1 - wx0) * 0.52f)
                        val doorMid = (wx0 + wx1) * 0.5f
                        val dX0 = doorMid - doorW * 0.5f
                        val dX1 = doorMid + doorW * 0.5f
                        val doorColor = shade(128, 76, 44, 0f, 0f, 1f)
                        s.addQuad(dX0, 0.22f, hd - 0.06f, dX1, 0.22f, hd - 0.06f, dX1, y0 + 2.35f, hd - 0.06f, dX0, y0 + 2.35f, hd - 0.06f, doorColor, Color.rgb(48, 28, 16), 2.2f)
                        // Warm recessed soffit glow under canopy + porch lights
                        val canopyY = y0 + 2.65f
                        val canopyColor = shade(frameR, frameG, frameB, 0f, 1f, 0.4f)
                        s.addQuad(wx0 - 0.2f, canopyY, hd - 0.1f, wx1 + 0.2f, canopyY, hd - 0.1f, wx1 + 0.2f, canopyY, hd + 1.15f, wx0 - 0.2f, canopyY, hd + 1.15f, canopyColor, slabStroke, 1.8f)
                        // Architectural teak vertical louver accent next to entry
                        val louverC = shade(138, 88, 52, 0f, 0f, 1f)
                        s.addQuad(wx0 - 0.18f, y0 + 0.24f, hd - 0.09f, dX0 - 0.08f, y0 + 0.24f, hd - 0.09f, dX0 - 0.08f, y1 - 0.2f, hd - 0.09f, wx0 - 0.18f, y1 - 0.2f, hd - 0.09f, louverC, Color.argb(80, 42, 24, 14), 1.0f)
                    } else {
                        s.addQuad(wx0, winY0, hd - 0.08f, wx1, winY0, hd - 0.08f, wx1, winY1, hd - 0.08f, wx0, winY1, hd - 0.08f, glassColor, glassStroke, 2.0f)
                        // Specular Sky Glint diagonal band + center mullion bar for Low-E realism
                        val glintColor = Color.argb(68, 255, 255, 255)
                        val midX = (wx0 + wx1) * 0.5f
                        s.addTri(wx0 + 0.06f, winY0 + 0.08f, hd - 0.07f, midX, winY1 - 0.08f, hd - 0.07f, wx0 + 0.06f, winY1 - 0.08f, hd - 0.07f, glintColor)
                        s.addQuad(midX - 0.03f, winY0, hd - 0.065f, midX + 0.03f, winY0, hd - 0.065f, midX + 0.03f, winY1, hd - 0.065f, midX - 0.03f, winY1, hd - 0.065f, glassStroke)
                    }
                    s.addQuad(wx1, winY0, -hd + 0.08f, wx0, winY0, -hd + 0.08f, wx0, winY1, -hd + 0.08f, wx1, winY1, -hd + 0.08f, glassColor, glassStroke, 2.0f)
                }
            }

            val bayStepZ = (buildingD - 0.6f) / spec.baysY
            for (bz in 0 until spec.baysY) {
                val wz0 = -hd + 0.3f + bz * bayStepZ + 0.28f
                val wz1 = -hd + 0.3f + (bz + 1) * bayStepZ - 0.28f
                if (wz1 > wz0) {
                    s.addQuad(hw - 0.08f, winY0, wz1, hw - 0.08f, winY0, wz0, hw - 0.08f, winY1, wz0, hw - 0.08f, winY1, wz1, glassColor, glassStroke, 1.8f)
                    s.addQuad(-hw + 0.08f, winY0, wz0, -hw + 0.08f, winY0, wz1, -hw + 0.08f, winY1, wz1, -hw + 0.08f, winY1, wz0, glassColor, glassStroke, 1.8f)
                }
            }

            // Cantilevered Floor Slab Band + Balcony Glass Railing on Upper Floors
            val overhang = if (lv > 0) 0.45f else 0.20f
            val sw = hw + overhang
            val sd = hd + overhang
            val sbFront = shade(168, 178, 192, 0f, 0.2f, 1f)
            val sbSide = shade(168, 178, 192, 1f, 0.2f, 0f)
            s.addQuad(-sw, y0, sd, sw, y0, sd, sw, slabTop, sd, -sw, slabTop, sd, sbFront, slabStroke)
            s.addQuad(sw, y0, -sd, -sw, y0, -sd, -sw, slabTop, -sd, sw, slabTop, -sd, sbFront, slabStroke)
            s.addQuad(sw, y0, sd, sw, y0, -sd, sw, slabTop, -sd, sw, slabTop, sd, sbSide, slabStroke)
            s.addQuad(-sw, y0, -sd, -sw, y0, sd, -sw, slabTop, sd, -sw, slabTop, -sd, sbSide, slabStroke)

            if (lv > 0) {
                // Front balcony translucent glass balustrade (SNI 03-1746 height ~1.05m)
                val railColor = Color.argb(110, 148, 210, 240)
                val railStroke = Color.argb(180, 30, 41, 59)
                s.addQuad(-sw + 0.2f, slabTop, sd - 0.02f, sw - 0.2f, slabTop, sd - 0.02f, sw - 0.2f, slabTop + 0.92f, sd - 0.02f, -sw + 0.2f, slabTop + 0.92f, sd - 0.02f, railColor, railStroke, 1.8f)
            }
        }

        // Top Roof System
        val roofBaseY = spec.floors * fh
        val roofOverhang = 0.78f
        val rw = hw + roofOverhang
        val rd = hd + roofOverhang
        val roofStroke = Color.argb(120, 30, 22, 18)
        when (spec.roofType) {
            RoofDesignChoice.LIMASAN_BAJA_RINGAN -> {
                val ridgeH = roofBaseY + min(buildingW, buildingD) * 0.26f + 1.1f
                val ridgeLen = max(0.8f, (buildingD - buildingW) * 0.45f)
                val pFLx = -rw; val pFLz = rd
                val pFRx = rw; val pFRz = rd
                val pBRx = rw; val pBRz = -rd
                val pBLx = -rw; val pBLz = -rd
                // Timber soffit fascia band
                val fasciaC = shade(92, 58, 42, 0f, -0.3f, 0.8f)
                s.addQuad(-rw, roofBaseY - 0.14f, rd, rw, roofBaseY - 0.14f, rd, rw, roofBaseY + 0.02f, rd, -rw, roofBaseY + 0.02f, rd, fasciaC, roofStroke)
                s.addTri(pFLx, roofBaseY, pFLz, pFRx, roofBaseY, pFRz, 0f, ridgeH, ridgeLen, shade(138, 68, 52, 0f, 0.6f, 0.8f), roofStroke)
                s.addTri(pBRx, roofBaseY, pBRz, pBLx, roofBaseY, pBLz, 0f, ridgeH, -ridgeLen, shade(138, 68, 52, 0f, 0.6f, -0.8f), roofStroke)
                s.addQuad(pFRx, roofBaseY, pFRz, pBRx, roofBaseY, pBRz, 0f, ridgeH, -ridgeLen, 0f, ridgeH, ridgeLen, shade(138, 68, 52, 0.8f, 0.6f, 0f), roofStroke)
                s.addQuad(pBLx, roofBaseY, pBLz, pFLx, roofBaseY, pFLz, 0f, ridgeH, ridgeLen, 0f, ridgeH, -ridgeLen, shade(138, 68, 52, -0.8f, 0.6f, 0f), roofStroke)
            }
            RoofDesignChoice.PELANA_WF -> {
                val ridgeH = roofBaseY + buildingW * 0.24f + 1.0f
                val pFLx = -rw; val pFLz = rd
                val pFRx = rw; val pFRz = rd
                val pBRx = rw; val pBRz = -rd
                val pBLx = -rw; val pBLz = -rd
                s.addQuad(pFRx, roofBaseY, pFRz, pBRx, roofBaseY, pBRz, 0f, ridgeH, -rd, 0f, ridgeH, rd, shade(64, 92, 122, 0.7f, 0.7f, 0f), roofStroke)
                s.addQuad(pBLx, roofBaseY, pBLz, pFLx, roofBaseY, pFLz, 0f, ridgeH, rd, 0f, ridgeH, -rd, shade(64, 92, 122, -0.7f, 0.7f, 0f), roofStroke)
                s.addTri(pFLx, roofBaseY, pFLz, pFRx, roofBaseY, pFRz, 0f, ridgeH, rd, shade(wallR, wallG, wallB, 0f, 0.2f, 1f), roofStroke)
                s.addTri(pBRx, roofBaseY, pBRz, pBLx, roofBaseY, pBLz, 0f, ridgeH, -rd, shade(wallR, wallG, wallB, 0f, 0.2f, -1f), roofStroke)
            }
            RoofDesignChoice.DAK_BETON -> {
                val parapetTop = roofBaseY + 0.68f
                val pColor = shade(frameR, frameG, frameB, 0.3f, 0.8f, 0.3f)
                s.addQuad(-hw, roofBaseY, hd, hw, roofBaseY, hd, hw, parapetTop, hd, -hw, parapetTop, hd, pColor, slabStroke)
                s.addQuad(hw, roofBaseY, -hd, -hw, roofBaseY, -hd, -hw, parapetTop, -hd, hw, parapetTop, -hd, pColor, slabStroke)
                s.addQuad(hw, roofBaseY, hd, hw, roofBaseY, -hd, hw, parapetTop, -hd, hw, parapetTop, hd, pColor, slabStroke)
                s.addQuad(-hw, roofBaseY, -hd, -hw, roofBaseY, hd, -hw, parapetTop, hd, -hw, parapetTop, -hd, pColor, slabStroke)
                s.addQuad(-hw, parapetTop, -hd, hw, parapetTop, -hd, hw, parapetTop, hd, -hw, parapetTop, hd, shade(110, 128, 142, 0f, 1f, 0f), slabStroke)
                // BGH Green Roof Deck strip
                s.addQuad(-hw * 0.65f, parapetTop + 0.04f, -hd * 0.55f, hw * 0.65f, parapetTop + 0.04f, -hd * 0.55f, hw * 0.65f, parapetTop + 0.04f, hd * 0.55f, -hw * 0.65f, parapetTop + 0.04f, hd * 0.55f, shade(64, 142, 78, 0f, 1f, 0f))
            }
        }

        // Depth-sort faces (in-place insertion sort, zero heap allocations)
        val nFaces = s.count
        for (i in 0 until nFaces) {
            val n = s.cornerCount[i]
            val cx: Float; val cy: Float; val cz: Float
            if (n == 3) {
                cx = (s.x0[i] + s.x1[i] + s.x2[i]) / 3f
                cy = (s.y0[i] + s.y1[i] + s.y2[i]) / 3f
                cz = (s.z0[i] + s.z1[i] + s.z2[i]) / 3f
            } else {
                cx = (s.x0[i] + s.x1[i] + s.x2[i] + s.x3[i]) * 0.25f
                cy = (s.y0[i] + s.y1[i] + s.y2[i] + s.y3[i]) * 0.25f
                cz = (s.z0[i] + s.z1[i] + s.z2[i] + s.z3[i]) * 0.25f
            }
            val dx = cx - camX
            val dy = cy - camY
            val dz = cz - camZ
            s.distSq[i] = dx * dx + dy * dy + dz * dz
            s.order[i] = i
        }

        // Insertion sort descending by distSq (back-to-front)
        for (i in 1 until nFaces) {
            val keyIdx = s.order[i]
            val keyDist = s.distSq[keyIdx]
            var j = i - 1
            while (j >= 0 && s.distSq[s.order[j]] < keyDist) {
                s.order[j + 1] = s.order[j]
                j--
            }
            s.order[j + 1] = keyIdx
        }

        for (k in 0 until nFaces) {
            val idx = s.order[k]
            val cnt = s.cornerCount[idx]
            val px0 = projectX(s.x0[idx], s.y0[idx], s.z0[idx]); val py0 = projectY(s.x0[idx], s.y0[idx], s.z0[idx])
            val px1 = projectX(s.x1[idx], s.y1[idx], s.z1[idx]); val py1 = projectY(s.x1[idx], s.y1[idx], s.z1[idx])
            val px2 = projectX(s.x2[idx], s.y2[idx], s.z2[idx]); val py2 = projectY(s.x2[idx], s.y2[idx], s.z2[idx])
            if (px0.isNaN() || px1.isNaN() || px2.isNaN()) continue

            s.path.rewind()
            s.path.moveTo(px0, py0)
            s.path.lineTo(px1, py1)
            s.path.lineTo(px2, py2)
            if (cnt == 4) {
                val px3 = projectX(s.x3[idx], s.y3[idx], s.z3[idx]); val py3 = projectY(s.x3[idx], s.y3[idx], s.z3[idx])
                if (px3.isNaN()) continue
                s.path.lineTo(px3, py3)
            }
            s.path.close()
            p.color = s.fillColors[idx]
            canvas.drawPath(s.path, p)
            val sc = s.strokeColors[idx]
            if (sc != 0) {
                sp.color = sc
                sp.strokeWidth = s.strokeWidths[idx]
                canvas.drawPath(s.path, sp)
            }
        }

        // Exterior Structural Columns Silhouette lines
        sp.color = shade(frameR, frameG, frameB, 0.2f, 0.4f, 0.8f)
        sp.strokeWidth = 3.2f
        for (ix in 0..spec.baysX) {
            val x = -hw + ix * (buildingW / spec.baysX)
            for (izStep in 0..1) {
                val z = if (izStep == 0) -hd else hd
                val bx = projectX(x, 0f, z); val by = projectY(x, 0f, z)
                val tx = projectX(x, roofBaseY, z); val ty = projectY(x, roofBaseY, z)
                if (!bx.isNaN() && !tx.isNaN()) {
                    canvas.drawLine(bx, by, tx, ty, sp)
                }
            }
        }

        // 5. Layered Tropical Foliage + Architectural Scale Figures + Contact Shadows
        val foliageColor = when (atmosphere) {
            AtmospherePreset.MALAM_ARSITEKTURAL -> Color.rgb(20, 52, 38)
            AtmospherePreset.GOLDEN_HOUR -> Color.rgb(72, 110, 50)
            else -> Color.rgb(44, 118, 58)
        }
        val foliageHighlight = when (atmosphere) {
            AtmospherePreset.MALAM_ARSITEKTURAL -> Color.argb(65, 58, 118, 92)
            AtmospherePreset.GOLDEN_HOUR -> Color.argb(95, 224, 188, 92)
            else -> Color.argb(90, 152, 218, 118)
        }
        val sway = sin(cameraProgress * 2.0 * PI).toFloat() * 0.14f
        for (tIdx in 0..2) {
            val tx = when (tIdx) {
                0 -> -hw - 2.3f
                1 -> hw + 2.4f
                else -> -hw - 2.4f
            }
            val tz = when (tIdx) {
                0 -> hd + 1.6f
                1 -> -hd + 0.5f
                else -> -hd - 1.2f
            }
            val baseX = projectX(tx, 0f, tz); val baseY = projectY(tx, 0f, tz)
            val topX = projectX(tx + sway, 3.8f, tz); val topY = projectY(tx + sway, 3.8f, tz)
            if (!baseX.isNaN() && !topX.isNaN()) {
                val treeHeightPx = max(14f, baseY - topY)
                // Ground contact AO shadow under tree
                p.color = Color.argb(68, 10, 16, 24)
                canvas.drawOval(baseX - treeHeightPx * 0.38f, baseY - treeHeightPx * 0.08f, baseX + treeHeightPx * 0.38f, baseY + treeHeightPx * 0.08f, p)
                sp.color = Color.rgb(86, 62, 44)
                sp.strokeWidth = (treeHeightPx * 0.085f).coerceIn(2f, 7f)
                canvas.drawLine(baseX, baseY, topX, topY + treeHeightPx * 0.35f, sp)
                p.color = foliageColor
                canvas.drawCircle(topX, topY + treeHeightPx * 0.22f, treeHeightPx * 0.36f, p)
                canvas.drawCircle(topX - treeHeightPx * 0.20f, topY + treeHeightPx * 0.30f, treeHeightPx * 0.26f, p)
                canvas.drawCircle(topX + treeHeightPx * 0.20f, topY + treeHeightPx * 0.28f, treeHeightPx * 0.25f, p)
                p.color = foliageHighlight
                canvas.drawCircle(topX - treeHeightPx * 0.06f, topY + treeHeightPx * 0.10f, treeHeightPx * 0.21f, p)
            }
        }

        // Warm exterior landscape / porch light pools (Golden Hour, Twilight Lux, Night)
        if (atmosphere.isNight || atmosphere == AtmospherePreset.GOLDEN_HOUR || renderEngine == RenderEngineMode.TWILIGHT_LUX) {
            val lightX = projectX(-hw * 0.25f, 0.25f, hd + 1.1f)
            val lightY = projectY(-hw * 0.25f, 0.25f, hd + 1.1f)
            if (!lightX.isNaN()) {
                val r = width * 0.09f
                p.shader = RadialGradient(
                    lightX, lightY, r,
                    intArrayOf(Color.argb(120, 255, 206, 118), Color.TRANSPARENT),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(lightX, lightY, r, p)
                p.shader = null
            }
        }

        // Scaled architectural human figures on front walkway for true real-world scale
        for (hIdx in 0..1) {
            val hx = -hw * 0.35f + hIdx * 0.72f
            val hz = hd + 1.6f + hIdx * 0.35f
            val footX = projectX(hx, 0.05f, hz); val footY = projectY(hx, 0.05f, hz)
            val headX = projectX(hx, 1.72f, hz); val headY = projectY(hx, 1.72f, hz)
            if (!footX.isNaN() && !headX.isNaN()) {
                val hPx = max(10f, footY - headY)
                p.color = Color.argb(65, 10, 18, 28)
                canvas.drawOval(footX - hPx * 0.16f, footY - hPx * 0.04f, footX + hPx * 0.16f, footY + hPx * 0.04f, p)
                p.color = if (hIdx == 0) Color.rgb(34, 48, 68) else Color.rgb(226, 218, 204)
                canvas.drawRoundRect(footX - hPx * 0.10f, headY + hPx * 0.22f, footX + hPx * 0.10f, footY, hPx * 0.06f, hPx * 0.06f, p)
                p.color = Color.rgb(184, 134, 102)
                canvas.drawCircle(headX, headY + hPx * 0.10f, hPx * 0.09f, p)
            }
        }

        // 6. Rain effect for HUJAN_TROPIS
        if (atmosphere.hasRain) {
            sp.color = Color.argb(105, 220, 236, 250)
            sp.strokeWidth = 1.6f
            val seedOffset = (cameraProgress * 300f)
            for (i in 0 until 75) {
                val rx = ((i * 89 + seedOffset * 1.3f) % width)
                val ry = ((i * 143 + seedOffset * 4.2f) % height)
                canvas.drawLine(rx, ry, rx - 10f, ry + 24f, sp)
            }
        }

        // Subtle Filmic Edge Vignette for D5 / Lumion Cinema Look
        p.shader = RadialGradient(
            width * 0.5f, height * 0.48f, max(width, height) * 0.72f,
            intArrayOf(Color.TRANSPARENT, Color.argb(58, 6, 10, 18)),
            floatArrayOf(0.58f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, width, height, p)
        p.shader = null

        // 7. Architectural Cinema Watermark HUD
        if (showWatermark) {
            val badgeH = max(38f, height * 0.115f)
            p.color = Color.argb(176, 9, 17, 30)
            canvas.drawRect(0f, height - badgeH, width, height, p)

            s.titlePaint.textSize = max(13.5f, height * 0.035f)
            s.subPaint.textSize = max(10.5f, height * 0.025f)
            canvas.drawText(
                "${spec.projectName} • ${spec.floors} Lt (${spec.totalAreaSqm.toInt()} m²) [${renderEngine.badgeText}]",
                18f,
                height - badgeH * 0.50f,
                s.titlePaint
            )
            canvas.drawText(
                "${spec.roofType.label.substringBefore(" ")} • ${spec.structuralSystem.label.substringBefore(" (")} • ${atmosphere.label}",
                18f,
                height - badgeH * 0.18f,
                s.subPaint
            )
        }
    }
}
