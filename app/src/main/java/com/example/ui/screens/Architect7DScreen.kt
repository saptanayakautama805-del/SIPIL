package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.core.Formatters
import com.example.data.local.FloorDesignEntity
import com.example.data.local.ProjectEntity
import com.example.data.remote.Bim7DAiInsight
import com.example.domain.Bim7DSimulationPlan
import com.example.ui.AiUiState
import com.example.ui.MainViewModel
import com.example.ui.components.blueprintGridBackground
import com.example.ui.theme.SafeGreen
import com.example.ui.theme.SteelCyan
import com.example.ui.theme.WarningAmber
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun Architect7DScreen(
    viewModel: MainViewModel,
    activeProject: ProjectEntity?,
    floorDesigns: List<FloorDesignEntity>,
    selectedTab: Int,
    onSelectTab: (Int) -> Unit
) {
    val tabs = listOf("Desain → RAB", "Video Real 3D", "Denah AI", "BIM 7D", "Scan Kamera")

    Column(modifier = Modifier.fillMaxSize()) {
        ScrollableTabRow(
            selectedTabIndex = selectedTab.coerceIn(0, tabs.lastIndex),
            edgePadding = 12.dp
        ) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { onSelectTab(idx) },
                    text = { Text(title) },
                    modifier = Modifier.testTag("arch_subtab_$idx")
                )
            }
        }

        when (selectedTab) {
            0 -> DesignToRabScreen(
                viewModel = viewModel,
                onOpenVideoStudio = { onSelectTab(1) }
            )
            1 -> RealVideoStudioScreen(viewModel = viewModel)
            2 -> FloorPlanDesignTab(
                viewModel = viewModel,
                activeProject = activeProject,
                floorDesigns = floorDesigns,
                onOpenCameraScanner = { onSelectTab(4) },
                onOpenLive3D = { onSelectTab(1) }
            )
            3 -> Bim7DSimulationTab(viewModel, activeProject)
            else -> BlueprintCameraScreen(
                viewModel = viewModel,
                activeProject = activeProject,
                floorDesigns = floorDesigns,
                onOpenLive3D = { onSelectTab(1) }
            )
        }
    }
}

private fun decodeSampledGalleryBitmap(
    context: android.content.Context,
    uri: Uri,
    maxDim: Int = 1600
): Bitmap? {
    return runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val src = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
                decoder.isMutableRequired = true
                val w = info.size.width
                val h = info.size.height
                if (w > maxDim || h > maxDim) {
                    val ratio = minOf(maxDim.toFloat() / w, maxDim.toFloat() / h)
                    decoder.setTargetSize(
                        (w * ratio).toInt().coerceAtLeast(1),
                        (h * ratio).toInt().coerceAtLeast(1)
                    )
                }
            }
        } else {
            @Suppress("DEPRECATION")
            val raw = MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
            val w = raw.width
            val h = raw.height
            if (w > maxDim || h > maxDim) {
                val ratio = minOf(maxDim.toFloat() / w, maxDim.toFloat() / h)
                Bitmap.createScaledBitmap(raw, (w * ratio).toInt().coerceAtLeast(1), (h * ratio).toInt().coerceAtLeast(1), true)
            } else {
                raw
            }
        }
    }.getOrNull()
}

@Composable
private fun FloorPlanDesignTab(
    viewModel: MainViewModel,
    activeProject: ProjectEntity?,
    floorDesigns: List<FloorDesignEntity>,
    onOpenCameraScanner: () -> Unit,
    onOpenLive3D: () -> Unit
) {
    val context = LocalContext.current
    val aiState by viewModel.floorPlanAiState.collectAsStateWithLifecycle()

    var selectedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var floorsInput by remember(activeProject?.id) {
        mutableStateOf((activeProject?.floors ?: 2L).toString())
    }
    var areaInput by remember(activeProject?.id) {
        mutableStateOf((activeProject?.areaSqm ?: 160.0).toInt().toString())
    }
    var seismicZone by remember(activeProject?.id) {
        mutableStateOf(activeProject?.seismicZone ?: "KDS_D")
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            selectedBitmap = decodeSampledGalleryBitmap(context, uri)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Generator Desain Otomatis dari Denah", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "Unggah gambar denah bangunan Anda (atau gunakan denah sampel). AI Teknik Sipil akan merancang 3 alternatif sistem struktur SNI, dimensi balok/kolom, dan estimasi biaya untuk Anda pilih.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier.weight(1f).testTag("upload_floorplan_button")
                        ) {
                            Icon(Icons.Default.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Upload Denah")
                        }
                        OutlinedButton(
                            onClick = {
                                selectedBitmap = BitmapFactory.decodeResource(
                                    context.resources,
                                    R.drawable.img_sample_denah
                                )
                            },
                            modifier = Modifier.weight(1f).testTag("use_sample_denah_button")
                        ) {
                            Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Denah Sampel")
                        }
                    }

                    OutlinedButton(
                        onClick = onOpenCameraScanner,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("open_camera_scanner_from_floorplan")
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Foto Denah Fisik Pakai Kamera (Firebase Storage)")
                    }

                    if (selectedBitmap != null) {
                        Image(
                            bitmap = selectedBitmap!!.asImageBitmap(),
                            contentDescription = "Pratinjau Denah Terpilih",
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(190.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Crop
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = floorsInput,
                            onValueChange = { floorsInput = it.filter { c -> c.isDigit() } },
                            label = { Text("Jumlah Lantai") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = areaInput,
                            onValueChange = { areaInput = it.filter { c -> c.isDigit() } },
                            label = { Text("Luas (m²)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("KDS_B", "KDS_C", "KDS_D", "KDS_E")) { z ->
                            FilterChip(
                                selected = seismicZone == z,
                                onClick = { seismicZone = z },
                                label = { Text(z) }
                            )
                        }
                    }

                    Button(
                        onClick = {
                            val bmp = selectedBitmap ?: BitmapFactory.decodeResource(
                                context.resources,
                                R.drawable.img_sample_denah
                            ).also { selectedBitmap = it }
                            viewModel.analyzeFloorPlan(
                                bitmap = bmp,
                                floors = floorsInput.toIntOrNull() ?: 2,
                                seismicZone = seismicZone,
                                targetAreaSqm = areaInput.toDoubleOrNull() ?: 160.0,
                                location = activeProject?.location ?: "Indonesia"
                            )
                        },
                        enabled = aiState !is AiUiState.Loading,
                        modifier = Modifier.fillMaxWidth().testTag("analyze_denah_ai_button")
                    ) {
                        if (aiState is AiUiState.Loading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Menganalisis Denah & Merancang 3 Opsi...")
                        } else {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Analisis Denah & Buat 3 Pilihan Desain")
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            viewModel.generateLocalSniFloorDesigns(
                                floors = floorsInput.toIntOrNull() ?: 2,
                                seismicZone = seismicZone,
                                targetAreaSqm = areaInput.toDoubleOrNull() ?: 160.0,
                                location = activeProject?.location ?: "Indonesia"
                            )
                        },
                        enabled = aiState !is AiUiState.Loading,
                        modifier = Modifier.fillMaxWidth().testTag("local_sni_floorplan_designs_button")
                    ) {
                        Text("Rancang 3 Pilihan Rumah SNI (Mode Lokal / Offline)")
                    }

                    if (aiState is AiUiState.Error) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.small
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = (aiState as AiUiState.Error).message,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodySmall
                                )
                                OutlinedButton(
                                    onClick = {
                                        viewModel.generateLocalSniFloorDesigns(
                                            floors = floorsInput.toIntOrNull() ?: 2,
                                            seismicZone = seismicZone,
                                            targetAreaSqm = areaInput.toDoubleOrNull() ?: 160.0,
                                            location = activeProject?.location ?: "Indonesia"
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Tetap Buat 3 Opsi Rumah SNI (Mode Lokal)")
                                }
                            }
                        }
                    }

                    if (aiState is AiUiState.Success) {
                        val analysis = (aiState as AiUiState.Success).data
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                text = "Terdeteksi ±${analysis.detectedAreaSqm.toInt()} m² • Ruangan: ${analysis.detectedRooms}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
        }

        if (floorDesigns.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Pilihan Desain dari Denah → 3D Live",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(
                        onClick = onOpenLive3D,
                        modifier = Modifier.testTag("open_live3d_from_floorplan_header")
                    ) {
                        Text("Buka 3D Live →")
                    }
                }
            }
            items(floorDesigns, key = { it.id }) { option ->
                FloorDesignOptionCard(
                    option = option,
                    onSelect = { viewModel.selectFloorDesignOption(option) },
                    onSelectAndOpen3D = {
                        viewModel.selectFloorDesignOption(option)
                        onOpenLive3D()
                    }
                )
            }
        }
    }
}

@Composable
internal fun FloorDesignOptionCard(
    option: FloorDesignEntity,
    onSelect: () -> Unit,
    onSelectAndOpen3D: (() -> Unit)? = null
) {
    val borderColor = if (option.selected) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outline
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = if (option.selected) 2.dp else 1.dp,
                color = borderColor,
                shape = MaterialTheme.shapes.large
            )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(option.designName, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                if (option.selected) {
                    Surface(color = Color(0xFFCCFBF1), shape = RoundedCornerShape(8.dp)) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF0F766E), modifier = Modifier.size(14.dp))
                            Text("TERPILIH", style = MaterialTheme.typography.labelSmall, color = Color(0xFF0F766E), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Text(option.structuralSystem, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            Text("Grid Kolom: ${option.columnGrid}", style = MaterialTheme.typography.bodySmall)
            Text("Dimensi Balok: ${option.beamDimension}", style = MaterialTheme.typography.bodySmall)
            Text(option.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("Estimasi Biaya", style = MaterialTheme.typography.labelSmall)
                    Text(Formatters.formatCompactIdr(option.estimatedCostIdr), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.tertiary)
                }
                Column {
                    Text("Durasi", style = MaterialTheme.typography.labelSmall)
                    Text("${option.durationWeeks} Minggu", style = MaterialTheme.typography.titleSmall)
                }
                Column {
                    Text("Skor 6D Hijau", style = MaterialTheme.typography.labelSmall)
                    Text("${option.greenScore}/100", style = MaterialTheme.typography.titleSmall, color = SafeGreen)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onSelect,
                    enabled = !option.selected,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (option.selected) "Terpilih" else "Pilih Desain")
                }
                if (onSelectAndOpen3D != null) {
                    Button(
                        onClick = onSelectAndOpen3D,
                        modifier = Modifier.weight(1f).testTag("open_3d_live_${option.id}")
                    ) {
                        Text("Lihat Rumah 3D Live")
                    }
                }
            }
        }
    }
}

@Composable
private fun Bim7DSimulationTab(
    viewModel: MainViewModel,
    activeProject: ProjectEntity?
) {
    val plan by viewModel.bim7DSimulation.collectAsStateWithLifecycle()
    val ai7DState by viewModel.bim7dAiState.collectAsStateWithLifecycle()

    var currentWeek by remember(plan.totalWeeks) { mutableFloatStateOf((plan.totalWeeks * 0.65f)) }
    var isPlaying by remember { mutableStateOf(false) }
    var azimuthDeg by remember { mutableFloatStateOf(38f) }
    var floorsToRender = (activeProject?.floors ?: 2L).toInt().coerceIn(1, 6)

    LaunchedEffect(isPlaying, plan.totalWeeks) {
        while (isPlaying) {
            delay(140L)
            currentWeek = if (currentWeek >= plan.totalWeeks.toFloat()) 0f else currentWeek + 0.5f
        }
    }

    val progressFraction = (currentWeek / plan.totalWeeks.coerceAtLeast(1)).coerceIn(0f, 1f)
    val activePhase = plan.phases.firstOrNull { currentWeek >= it.startWeek && currentWeek <= it.endWeek }
        ?: plan.phases.last()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 3D Isometric Interactive Viewport + 4D Scrubber
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Simulator Arsitek BIM 7D", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "${activeProject?.name ?: "Model Gedung Standar"} • ${floorsToRender} Lantai",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "Minggu ${currentWeek.toInt()}/${plan.totalWeeks}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }

                    Isometric3DBuildingViewport(
                        floors = floorsToRender,
                        constructionProgress = progressFraction,
                        azimuthDeg = azimuthDeg
                    )

                    // 4D Timeline Controls
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { isPlaying = !isPlaying },
                            modifier = Modifier.testTag("play_4d_simulation_button")
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                contentDescription = if (isPlaying) "Jeda 4D" else "Putar 4D"
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Linimasa 4D: ${activePhase.name}", style = MaterialTheme.typography.labelLarge)
                            Slider(
                                value = currentWeek,
                                onValueChange = { currentWeek = it },
                                valueRange = 0f..plan.totalWeeks.toFloat()
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Rotasi Sudut 3D: ${azimuthDeg.toInt()}°", style = MaterialTheme.typography.bodySmall, modifier = Modifier.width(135.dp))
                        Slider(
                            value = azimuthDeg,
                            onValueChange = { azimuthDeg = it },
                            valueRange = 15f..75f,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // 5D Cost S-Curve
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val estSpent = plan.totalBudgetIdr * progressFraction
                    Text("5D Alur Biaya & Kurva-S Konstruksi", style = MaterialTheme.typography.titleMedium)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Akumulasi Biaya (Minggu ${currentWeek.toInt()}):", style = MaterialTheme.typography.bodySmall)
                        Text(
                            Formatters.formatCompactIdr(estSpent),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    SCurveChartCanvas(
                        plan = plan,
                        progressFraction = progressFraction
                    )
                }
            }
        }

        // 6D Sustainability & Energy
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("6D Keberlanjutan, Karbon & Energi", style = MaterialTheme.typography.titleMedium)
                    Text(plan.energyEfficiencyRating, style = MaterialTheme.typography.labelMedium, color = SafeGreen)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Emisi Karbon Terkandung", style = MaterialTheme.typography.labelSmall)
                            Text("${(plan.embodiedCarbonTotalKg / 1000.0).toInt()} Ton CO₂e", style = MaterialTheme.typography.titleSmall)
                        }
                        Column {
                            Text("Intensitas Karbon", style = MaterialTheme.typography.labelSmall)
                            Text("${plan.carbonIntensityKgPerSqm.toInt()} kg/m²", style = MaterialTheme.typography.titleSmall)
                        }
                        Column {
                            Text("Skor Bangunan Hijau", style = MaterialTheme.typography.labelSmall)
                            Text("${plan.greenComplianceScore}/100", style = MaterialTheme.typography.titleSmall, color = SafeGreen)
                        }
                    }
                    LinearProgressIndicator(
                        progress = { plan.greenComplianceScore / 100f },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50))
                    )
                }
            }
        }

        // 7D Facility Management & AI Insights
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("7D Manajemen Fasilitas & Siklus Hidup", style = MaterialTheme.typography.titleMedium)
                    plan.lifecycleAssets.forEach { asset ->
                        Column {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(asset.component, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                Text(asset.interval, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                            Text(
                                "${asset.inspectionTask} • Est. OPEX ${Formatters.formatCompactIdr(asset.estimatedAnnualOpexIdr)}/thn",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            HorizontalDivider(modifier = Modifier.padding(top = 6.dp))
                        }
                    }

                    Button(
                        onClick = { viewModel.request7DBimAiInsights() },
                        enabled = ai7DState !is AiUiState.Loading,
                        modifier = Modifier.fillMaxWidth().testTag("ai_7d_insight_button")
                    ) {
                        if (ai7DState is AiUiState.Loading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                            Spacer(Modifier.width(8.dp))
                            Text("Menyusun Optimasi 7D...")
                        } else {
                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Analisis Optimasi Mendalam AI 7D")
                        }
                    }

                    when (val st = ai7DState) {
                        is AiUiState.Success -> Bim7DInsightBlock(st.data)
                        is AiUiState.Error -> Text(st.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        else -> Unit
                    }
                }
            }
        }
    }
}

@Composable
private fun Isometric3DBuildingViewport(
    floors: Int,
    constructionProgress: Float,
    azimuthDeg: Float
) {
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
    val concreteColor = Color(0xFF64748B)
    val slabColor = Color(0xFF1E40AF)
    val activeColumnColor = SteelCyan
    val roofColor = WarningAmber

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(230.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF0B1320))
            .blueprintGridBackground(gridColor)
            .padding(10.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val rad = Math.toRadians(azimuthDeg.toDouble())
            val cosA = cos(rad).toFloat()
            val sinA = sin(rad).toFloat()
            val scale = (size.minDimension / (3.4f + floors * 0.55f)).coerceIn(22f, 52f)
            val originX = size.width * 0.5f
            val originY = size.height * 0.80f

            fun iso(x: Float, y: Float, z: Float): Offset {
                val rx = x * cosA - y * sinA
                val ry = x * sinA + y * cosA
                val sx = originX + (rx - ry) * 0.86f * scale
                val sy = originY + (rx + ry) * 0.42f * scale - z * scale * 0.85f
                return Offset(sx, sy)
            }

            // 1. Footing grid (progress >= 0.05)
            val gridCoords = listOf(-1f, 0f, 1f)
            if (constructionProgress >= 0.05f) {
                for (gx in gridCoords) {
                    for (gy in gridCoords) {
                        val c = iso(gx, gy, 0f)
                        drawCircle(color = Color(0xFF94A3B8), radius = 6f, center = c)
                    }
                }
            }

            // 2. Floors 1..floors progressive build
            val structProgress = ((constructionProgress - 0.12f) / 0.65f).coerceIn(0f, 1f)
            val activeLevels = (structProgress * floors)
            for (lv in 0 until floors) {
                val lvProg = (activeLevels - lv).coerceIn(0f, 1f)
                if (lvProg <= 0f) continue
                val zBot = lv.toFloat() * 0.85f
                val zTop = zBot + 0.85f * lvProg

                // Columns
                for (gx in gridCoords) {
                    for (gy in gridCoords) {
                        drawLine(
                            color = activeColumnColor,
                            start = iso(gx, gy, zBot),
                            end = iso(gx, gy, zTop),
                            strokeWidth = 4.5f
                        )
                    }
                }

                // Slab & Beams when level >= 70%
                if (lvProg >= 0.7f) {
                    val slabPath = Path().apply {
                        val p1 = iso(-1f, -1f, zTop)
                        val p2 = iso(1f, -1f, zTop)
                        val p3 = iso(1f, 1f, zTop)
                        val p4 = iso(-1f, 1f, zTop)
                        moveTo(p1.x, p1.y)
                        lineTo(p2.x, p2.y)
                        lineTo(p3.x, p3.y)
                        lineTo(p4.x, p4.y)
                        close()
                    }
                    drawPath(slabPath, color = slabColor.copy(alpha = 0.38f))
                    drawPath(slabPath, color = Color(0xFF93C5FD), style = Stroke(width = 2.5f))
                }
            }

            // 3. Walls / Envelope (progress >= 0.65)
            if (constructionProgress >= 0.65f) {
                val wallAlpha = ((constructionProgress - 0.65f) / 0.25f).coerceIn(0f, 0.35f)
                val zMax = floors * 0.85f
                val frontWall = Path().apply {
                    val a = iso(-1f, 1f, 0f)
                    val b = iso(1f, 1f, 0f)
                    val c = iso(1f, 1f, zMax)
                    val d = iso(-1f, 1f, zMax)
                    moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); lineTo(d.x, d.y); close()
                }
                drawPath(frontWall, color = concreteColor.copy(alpha = wallAlpha))
            }

            // 4. Roof Truss (progress >= 0.80)
            if (constructionProgress >= 0.80f) {
                val zTop = floors * 0.85f
                val peak = iso(0f, 0f, zTop + 0.75f)
                val corners = listOf(
                    iso(-1f, -1f, zTop),
                    iso(1f, -1f, zTop),
                    iso(1f, 1f, zTop),
                    iso(-1f, 1f, zTop)
                )
                corners.forEach { corner ->
                    drawLine(color = roofColor, start = corner, end = peak, strokeWidth = 3f)
                }
            }
        }
        Text(
            text = "3D/4D BIM • ${(constructionProgress * 100).toInt()}% Terbangun",
            style = MaterialTheme.typography.labelSmall,
            color = Color(0xFF93C5FD),
            modifier = Modifier.align(Alignment.TopStart)
        )
    }
}

@Composable
private fun SCurveChartCanvas(
    plan: Bim7DSimulationPlan,
    progressFraction: Float
) {
    val lineColor = MaterialTheme.colorScheme.primary
    val markerColor = SafeGreen
    val axisColor = MaterialTheme.colorScheme.outline

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(120.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f), RoundedCornerShape(10.dp))
            .padding(12.dp)
    ) {
        drawLine(axisColor, Offset(0f, size.height), Offset(size.width, size.height), strokeWidth = 2f)
        drawLine(axisColor, Offset(0f, 0f), Offset(0f, size.height), strokeWidth = 2f)

        val points = listOf(0f to 0f) + plan.phases.map { p ->
            (p.endWeek.toFloat() / plan.totalWeeks.coerceAtLeast(1)) to (p.cumulativeCostPercent.toFloat() / 100f)
        }
        val path = Path()
        points.forEachIndexed { idx, (xFrac, yFrac) ->
            val px = xFrac * size.width
            val py = size.height - (yFrac * size.height)
            if (idx == 0) path.moveTo(px, py) else path.lineTo(px, py)
            drawCircle(lineColor, radius = 5f, center = Offset(px, py))
        }
        drawPath(path, color = lineColor, style = Stroke(width = 4f))

        // Current week vertical marker
        val curX = progressFraction * size.width
        drawLine(markerColor, Offset(curX, 0f), Offset(curX, size.height), strokeWidth = 3f)
    }
}

@Composable
private fun Bim7DInsightBlock(insight: Bim7DAiInsight) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Rekomendasi AI Arsitek 7D", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
            Text("• 4D Jadwal: ${insight.scheduleOptimization}", style = MaterialTheme.typography.bodySmall)
            Text("• 6D Karbon: ${insight.carbonStrategy}", style = MaterialTheme.typography.bodySmall)
            Text("• 6D Energi: ${insight.energyEfficiencyTip}", style = MaterialTheme.typography.bodySmall)
            Text("• 7D Pemeliharaan: ${insight.lifecycleMaintenanceNote}", style = MaterialTheme.typography.bodySmall)
        }
    }
}
