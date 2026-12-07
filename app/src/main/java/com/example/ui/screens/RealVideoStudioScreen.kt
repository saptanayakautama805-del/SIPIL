package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.AtmospherePreset
import com.example.domain.CameraPathMode
import com.example.domain.LumionSceneRenderer
import com.example.export.ReportExporter
import com.example.ui.AiUiState
import com.example.ui.MainViewModel
import com.example.ui.VideoExportUiState
import kotlinx.coroutines.delay

@Composable
fun RealVideoStudioScreen(
    viewModel: MainViewModel
) {
    val context = LocalContext.current
    val designResult by viewModel.fullDesignResult.collectAsStateWithLifecycle()
    val activeProject by viewModel.activeProject.collectAsStateWithLifecycle()
    val photoRenderState by viewModel.photorealisticRenderState.collectAsStateWithLifecycle()
    val videoExportState by viewModel.videoExportState.collectAsStateWithLifecycle()

    val spec = remember(designResult, activeProject) {
        viewModel.activeGeometrySpec()
    }

    var atmosphere by remember { mutableStateOf(AtmospherePreset.CERAH_PAGI) }
    var cameraMode by remember { mutableStateOf(CameraPathMode.ORBIT_HERO) }
    var isPlayingWalkthrough by remember { mutableStateOf(true) }
    var cameraProgress by remember { mutableFloatStateOf(0.12f) }
    var manualOrbitDeg by remember { mutableFloatStateOf(28f) }
    var sunAzimuthDeg by remember { mutableFloatStateOf(42f) }

    LaunchedEffect(isPlayingWalkthrough) {
        while (isPlayingWalkthrough) {
            delay(33L) // ~30fps real-time walkthrough viewport
            cameraProgress = (cameraProgress + 0.0045f) % 1f
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Live Real-Time Lumion-Style 3D Viewport
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Studio Video Real 3D (Lumion Engine)", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "${spec.projectName} • ${spec.floors} Lt • ${spec.structuralSystem.label}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "REAL-TIME 3D",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(14.dp))
                            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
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
                                    showWatermark = true
                                )
                            }
                        }
                    }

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
                    Text("Atmosfer & Pencahayaan Real-Time:", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(AtmospherePreset.entries) { preset ->
                            FilterChip(
                                selected = atmosphere == preset,
                                onClick = { atmosphere = preset },
                                label = { Text(preset.label) }
                            )
                        }
                    }

                    // Sun & Manual Orbit Sliders
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.WbSunny, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(6.dp))
                        Text("Sudut Matahari: ${sunAzimuthDeg.toInt()}°", style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(140.dp))
                        Slider(
                            value = sunAzimuthDeg,
                            onValueChange = { sunAzimuthDeg = it },
                            valueRange = 0f..360f,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Offset Sudut Kamera: ${manualOrbitDeg.toInt()}°", style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(162.dp))
                        Slider(
                            value = manualOrbitDeg,
                            onValueChange = { manualOrbitDeg = it },
                            valueRange = -180f..180f,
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
                        "Merender video animasi kamera H.264/MP4 berkualitas HD (640×360, 24 fps) lengkap dengan bayangan matahari, refleksi kolam, dan efek atmosfer pilihan Anda.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Button(
                        onClick = {
                            viewModel.exportWalkthroughVideo(
                                context = context,
                                atmosphere = atmosphere,
                                cameraMode = cameraMode,
                                sunAzimuthDeg = sunAzimuthDeg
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
                                                context.startActivity(Intent.createChooser(viewIntent, "Putar Video Walkthrough"))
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

        // 3. AI Photorealistic Render Keyframe (Lumion / Enscape Still + MP4 Finale)
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Text("Render Fotorealistis AI (Kualitas Arsitektur Nyata)", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        "Menghasilkan gambar render fotorealistis 16:9 dari model bangunan & atmosfer pilihan Anda. Jika aktif, frame fotorealistis otomatis digabungkan sebagai adegan penutup video MP4.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Button(
                        onClick = { viewModel.requestPhotorealisticRender(atmosphere, cameraMode) },
                        enabled = photoRenderState !is AiUiState.Loading,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                        modifier = Modifier.fillMaxWidth().testTag("generate_ai_photoreal_button")
                    ) {
                        if (photoRenderState is AiUiState.Loading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color.White, strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Merender Visual Fotorealistis AI...")
                        } else {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Render Foto Realistis AI (${atmosphere.label})")
                        }
                    }

                    when (val pst = photoRenderState) {
                        is AiUiState.Success -> {
                            Image(
                                bitmap = pst.data.asImageBitmap(),
                                contentDescription = "Hasil Render Fotorealistis AI",
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                                    .clip(RoundedCornerShape(12.dp)),
                                contentScale = ContentScale.Crop
                            )
                            Text(
                                "Render AI berhasil! Kini tekan tombol Ekspor Video (.MP4) di atas untuk menyisipkan visual fotorealistis ini ke video walkthrough.",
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
    }
}
