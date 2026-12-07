package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CenterFocusStrong
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.Formatters
import com.example.domain.AtmospherePreset
import com.example.domain.BuildingGeometrySpec
import com.example.domain.CameraPathMode
import com.example.domain.LumionSceneRenderer
import com.example.domain.RenderEngineMode
import com.example.export.ReportExporter
import com.example.ui.AiUiState
import com.example.ui.MainViewModel
import com.example.ui.VideoExportUiState
import com.example.ui.theme.ChampagneGold

@Composable
fun InteractiveLive3DHouseViewport(
    spec: BuildingGeometrySpec,
    atmosphere: AtmospherePreset,
    cameraMode: CameraPathMode,
    cameraProgress: Float,
    manualOrbitDeg: Float,
    manualPitchDeg: Float,
    zoomScale: Float,
    sunAzimuthDeg: Float,
    renderEngine: RenderEngineMode = RenderEngineMode.D5_RAYTRACE,
    onDragOrbitAndPitch: (deltaOrbitDeg: Float, deltaPitchDeg: Float) -> Unit,
    onZoomChange: (Float) -> Unit,
    onResetCamera: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(14.dp))
            .border(1.5.dp, ChampagneGold.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    onDragOrbitAndPitch(dragAmount.x * 0.35f, dragAmount.y * 0.16f)
                }
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawIntoCanvas { canvas ->
                LumionSceneRenderer.drawRealArchitecturalFrame(
                    canvas = canvas.nativeCanvas,
                    width = size.width,
                    height = size.height,
                    spec = spec,
                    cameraProgress = cameraProgress,
                    manualOrbitDeg = manualOrbitDeg,
                    sunAzimuthDeg = sunAzimuthDeg,
                    atmosphere = atmosphere,
                    cameraMode = cameraMode,
                    showWatermark = true,
                    manualPitchDeg = manualPitchDeg,
                    zoomScale = zoomScale,
                    renderEngine = renderEngine
                )
            }
        }

        // Gesture Hint Pill
        Surface(
            color = Color(0xA8090E17),
            shape = RoundedCornerShape(50),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(8.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(Icons.Default.TouchApp, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(13.dp))
                Text(
                    text = "Geser untuk Orbit 360° & Tilt",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White
                )
            }
        }

        // Quick Zoom & Reset Overlay Controls
        Row(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            IconButton(
                onClick = { onZoomChange((zoomScale + 0.18f).coerceAtMost(1.85f)) },
                modifier = Modifier
                    .size(34.dp)
                    .background(Color(0xA8090E17), CircleShape)
                    .testTag("zoom_in_3d_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Perbesar 3D", tint = Color.White, modifier = Modifier.size(18.dp))
            }
            IconButton(
                onClick = { onZoomChange((zoomScale - 0.18f).coerceAtLeast(0.65f)) },
                modifier = Modifier
                    .size(34.dp)
                    .background(Color(0xA8090E17), CircleShape)
                    .testTag("zoom_out_3d_button")
            ) {
                Icon(Icons.Default.Remove, contentDescription = "Perkecil 3D", tint = Color.White, modifier = Modifier.size(18.dp))
            }
            IconButton(
                onClick = onResetCamera,
                modifier = Modifier
                    .size(34.dp)
                    .background(Color(0xA8090E17), CircleShape)
                    .testTag("reset_camera_3d_button")
            ) {
                Icon(Icons.Default.CenterFocusStrong, contentDescription = "Reset Kamera 3D", tint = ChampagneGold, modifier = Modifier.size(18.dp))
            }
        }
    }
}

private fun scaleForDisplay(bmp: Bitmap, maxDim: Int = 2048): Bitmap {
    val w = bmp.width
    val h = bmp.height
    if (w <= maxDim && h <= maxDim) return bmp
    val ratio = minOf(maxDim.toFloat() / w, maxDim.toFloat() / h)
    return Bitmap.createScaledBitmap(
        bmp,
        (w * ratio).toInt().coerceAtLeast(1),
        (h * ratio).toInt().coerceAtLeast(1),
        true
    )
}

@Composable
fun RealVideoStudioScreen(
    viewModel: MainViewModel,
    extraFooterContent: (@Composable () -> Unit)? = null
) {
    val context = LocalContext.current
    val designResult by viewModel.fullDesignResult.collectAsStateWithLifecycle()
    val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()
    val floorDesigns by viewModel.floorDesigns.collectAsStateWithLifecycle()
    val photoRenderState by viewModel.photorealisticRenderState.collectAsStateWithLifecycle()
    val videoExportState by viewModel.videoExportState.collectAsStateWithLifecycle()

    val spec = remember(designResult, activeProject, floorDesigns) {
        viewModel.activeGeometrySpec()
    }

    var atmosphere by remember { mutableStateOf(AtmospherePreset.CERAH_PAGI) }
    var cameraMode by remember { mutableStateOf(CameraPathMode.ORBIT_HERO) }
    var renderEngine by remember { mutableStateOf(RenderEngineMode.D5_RAYTRACE) }
    var isPlayingWalkthrough by remember { mutableStateOf(true) }
    var cameraProgress by remember { mutableFloatStateOf(0.12f) }
    var manualOrbitDeg by remember { mutableFloatStateOf(28f) }
    var manualPitchDeg by remember { mutableFloatStateOf(4f) }
    var zoomScale by remember { mutableFloatStateOf(1.0f) }
    var sunAzimuthDeg by remember { mutableFloatStateOf(42f) }

    // Vsync-locked native 60-120fps frame loop for ultra-smooth 3D walkthrough
    LaunchedEffect(isPlayingWalkthrough) {
        if (!isPlayingWalkthrough) return@LaunchedEffect
        var lastFrameNanos = 0L
        while (isPlayingWalkthrough) {
            withFrameNanos { frameNanos ->
                if (lastFrameNanos != 0L) {
                    val dtSec = ((frameNanos - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.06f)
                    cameraProgress = (cameraProgress + dtSec * 0.085f) % 1f
                }
                lastFrameNanos = frameNanos
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Live Real-Time Lumion-Style 3D Viewport (Vsync 60-120fps + Touch Orbit/Pitch/Zoom)
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("3D Live Arsitektur Real-Time", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "${spec.projectName} • ${spec.floors} Lt (${spec.widthM.toInt()}×${spec.depthM.toInt()}m) • ${spec.roofType.label.substringBefore(" +")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = "60-120 FPS",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // Quick Switcher when user generated 3 design choices from floor plan
                    if (floorDesigns.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "Ganti Cepat Pilihan Desain dari Denah:",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(floorDesigns, key = { it.id }) { option ->
                                    FilterChip(
                                        selected = option.selected,
                                        onClick = { viewModel.selectFloorDesignOption(option) },
                                        label = {
                                            Text(
                                                "${option.designName.substringBefore(":")} • ${Formatters.formatCompactIdr(option.estimatedCostIdr)}",
                                                maxLines = 1
                                            )
                                        },
                                        modifier = Modifier.testTag("live3d_design_switch_${option.id}")
                                    )
                                }
                            }
                        }
                    }

                    InteractiveLive3DHouseViewport(
                        spec = spec,
                        atmosphere = atmosphere,
                        cameraMode = cameraMode,
                        cameraProgress = cameraProgress,
                        manualOrbitDeg = manualOrbitDeg,
                        manualPitchDeg = manualPitchDeg,
                        zoomScale = zoomScale,
                        sunAzimuthDeg = sunAzimuthDeg,
                        renderEngine = renderEngine,
                        onDragOrbitAndPitch = { dOrbit, dPitch ->
                            manualOrbitDeg = ((manualOrbitDeg + dOrbit + 540f) % 360f) - 180f
                            manualPitchDeg = (manualPitchDeg + dPitch).coerceIn(-16f, 40f)
                        },
                        onZoomChange = { zoomScale = it },
                        onResetCamera = {
                            manualOrbitDeg = 28f
                            manualPitchDeg = 4f
                            zoomScale = 1.0f
                        }
                    )

                    // Playback & Timeline Scrubber
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { isPlayingWalkthrough = !isPlayingWalkthrough },
                            modifier = Modifier.testTag("play_lumion_walkthrough_button")
                        ) {
                            Icon(
                                imageVector = if (isPlayingWalkthrough) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isPlayingWalkthrough) "Jeda Walkthrough" else "Putar Walkthrough"
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "Jalur Kamera: ${cameraMode.label} (${(cameraProgress * 100).toInt()}%)",
                                style = MaterialTheme.typography.labelMedium
                            )
                            Slider(
                                value = cameraProgress,
                                onValueChange = {
                                    isPlayingWalkthrough = false
                                    cameraProgress = it
                                },
                                valueRange = 0f..1f
                            )
                        }
                    }

                    // Render Engine Preset (D5 Raytrace vs Lumion Real Skies vs Architectural Lux)
                    Text("Engine Pencahayaan (Setara Lumion & D5 Render):", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(RenderEngineMode.entries) { engine ->
                            FilterChip(
                                selected = renderEngine == engine,
                                onClick = { renderEngine = engine },
                                label = { Text(engine.label) },
                                modifier = Modifier.testTag("render_engine_${engine.name}")
                            )
                        }
                    }

                    // Camera Path Selector
                    Text("Mode Gerak Kamera Sinematik:", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(CameraPathMode.entries) { mode ->
                            FilterChip(
                                selected = cameraMode == mode,
                                onClick = { cameraMode = mode },
                                label = { Text(mode.label) }
                            )
                        }
                    }

                    // Atmosphere & Lighting Presets
                    Text("Atmosfer & Real Skies:", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AtmospherePreset.entries) { preset ->
                            FilterChip(
                                selected = atmosphere == preset,
                                onClick = { atmosphere = preset },
                                label = { Text(preset.label) }
                            )
                        }
                    }

                    // Sun & Camera Angle Sliders
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.WbSunny, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(6.dp))
                        Text("Matahari: ${sunAzimuthDeg.toInt()}°", style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(120.dp))
                        Slider(
                            value = sunAzimuthDeg,
                            onValueChange = { sunAzimuthDeg = it },
                            valueRange = 0f..360f,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Elevasi Tilt: ${manualPitchDeg.toInt()}°", style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(126.dp))
                        Slider(
                            value = manualPitchDeg,
                            onValueChange = { manualPitchDeg = it },
                            valueRange = -16f..40f,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 2. Real MP4 Walkthrough Video Encoder & Exporter
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Movie, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Ekspor Video Walkthrough Nyata (.MP4)", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        "Merender video walkthrough H.264/MP4 kualitas HD (1280×720, 30 fps) dengan awan Real Skies, refleksi kolam planar, pencahayaan ${renderEngine.label}, dan atmosfer pilihan Anda.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Button(
                        onClick = {
                            viewModel.exportWalkthroughVideo(
                                context = context,
                                atmosphere = atmosphere,
                                cameraMode = cameraMode,
                                sunAzimuthDeg = sunAzimuthDeg,
                                renderEngine = renderEngine
                            )
                        },
                        enabled = videoExportState !is VideoExportUiState.Encoding,
                        modifier = Modifier.fillMaxWidth().testTag("export_real_mp4_button")
                    ) {
                        Icon(Icons.Default.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (videoExportState is VideoExportUiState.Encoding) {
                                val pct = ((videoExportState as VideoExportUiState.Encoding).progress * 100).toInt()
                                "Merender Frame MP4... $pct%"
                            } else {
                                "Render & Ekspor Video Walkthrough (.MP4)"
                            }
                        )
                    }

                    when (val vst = videoExportState) {
                        is VideoExportUiState.Encoding -> {
                            LinearProgressIndicator(
                                progress = { vst.progress.coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50))
                            )
                        }
                        is VideoExportUiState.Success -> {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        "Video MP4 siap diputar & dibagikan!",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = {
                                                val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                                                    setDataAndType(vst.videoUri, "video/mp4")
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                                                }
                                                runCatching {
                                                    context.startActivity(Intent.createChooser(viewIntent, "Putar Video Walkthrough"))
                                                }.onFailure {
                                                    Toast.makeText(context, "Tidak ada pemutar video tersedia.", Toast.LENGTH_SHORT).show()
                                                }
                                            },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Putar Video")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                ReportExporter.shareFile(context, vst.videoUri, "video/mp4", "Bagikan Video Walkthrough MP4")
                                            },
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Bagikan MP4")
                                        }
                                    }
                                }
                            }
                        }
                        is VideoExportUiState.Error -> {
                            Text(vst.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                        VideoExportUiState.Idle -> Unit
                    }
                }
            }
        }

        // 3. AI 4K Raytraced Real-World Render (D5 Render GI & Lumion Real Skies)
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Text("Render 4K Setara Lumion & D5 Render", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        "Menghasilkan render arsitektur 4K UHD dengan Global Illumination (${renderEngine.label}), material PBR alami, pantulan kaca & air, dan figur manusia realistis nyata (bukan animasi). Dapat disimpan ke Galeri atau disisipkan di akhir video MP4.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Button(
                        onClick = { viewModel.requestPhotorealisticRender(atmosphere, cameraMode, renderEngine) },
                        enabled = photoRenderState !is AiUiState.Loading,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                        modifier = Modifier.fillMaxWidth().testTag("generate_ai_photoreal_button")
                    ) {
                        if (photoRenderState is AiUiState.Loading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Merender 4K (${renderEngine.badgeText})...")
                        } else {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Render 4K ${renderEngine.badgeText} (${atmosphere.label})")
                        }
                    }

                    when (val pst = photoRenderState) {
                        is AiUiState.Success -> {
                            val displayBitmap = remember(pst.data) { scaleForDisplay(pst.data).asImageBitmap() }
                            Image(
                                bitmap = displayBitmap,
                                contentDescription = "Hasil Render Arsitektur 4K Setara Lumion & D5 Render",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                                    .clip(RoundedCornerShape(12.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Resolusi Asli: ${pst.data.width} × ${pst.data.height} px",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Surface(
                                    color = MaterialTheme.colorScheme.tertiaryContainer,
                                    shape = RoundedCornerShape(6.dp)
                                ) {
                                    Text(
                                        text = if (pst.data.width >= 3000) "4K UHD" else "HD/2K",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        val savedUri = ReportExporter.saveBitmapToGallery(context, pst.data)
                                        Toast.makeText(
                                            context,
                                            if (savedUri != null) "Render 4K tersimpan di Galeri (Pictures/SipilNusa)." else "Gagal menyimpan ke Galeri.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("save_4k_gallery_button")
                                ) {
                                    Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Simpan Galeri", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = {
                                        val pngUri = ReportExporter.exportBitmapPng(context, pst.data)
                                        ReportExporter.shareFile(
                                            context,
                                            pngUri,
                                            "image/png",
                                            "Bagikan Render 4K (.PNG)"
                                        )
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("export_4k_photo_png_button")
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Bagikan PNG", maxLines = 1)
                                }
                            }
                            Text(
                                "Render 4K siap! Tekan tombol Ekspor Video (.MP4) di atas jika ingin menyisipkan render ini sebagai adegan penutup video HD walkthrough.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                        is AiUiState.Error -> {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text(
                                    text = pst.message,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                        else -> Unit
                    }
                }
            }
        }

        if (extraFooterContent != null) {
            item {
                extraFooterContent()
            }
        }
    }
}
