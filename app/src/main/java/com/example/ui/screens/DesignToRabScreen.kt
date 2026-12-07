package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.Formatters
import com.example.domain.BuildingFunction
import com.example.domain.DesignStructuralSystem
import com.example.domain.FullBuildingDesignResult
import com.example.domain.FullDesignInput
import com.example.domain.RoofDesignChoice
import com.example.domain.WallMaterialChoice
import com.example.export.ReportExporter
import com.example.ui.MainViewModel
import com.example.ui.components.SniStatusChip
import com.example.ui.theme.SafeGreen
import com.example.ui.theme.WarningAmber

@Composable
fun DesignToRabScreen(
    viewModel: MainViewModel,
    onOpenVideoStudio: () -> Unit
) {
    val context = LocalContext.current
    val input by viewModel.fullDesignInput.collectAsStateWithLifecycle()
    val result by viewModel.fullDesignResult.collectAsStateWithLifecycle()

    var currentStep by remember { mutableIntStateOf(0) }
    val stepTitles = listOf("1. Lahan", "2. Sistem SNI", "3. Struktur", "4. RAB Lengkap")

    Column(modifier = Modifier.fillMaxSize()) {
        // Live Summary Header
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${result.totalBuildingAreaSqm.toInt()} m² • ${input.floors} Lantai • ${result.estimatedDurationWeeks} Minggu",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "Est. RAB: ${Formatters.formatCompactIdr(result.grandTotalIdr)} (${Formatters.formatCompactIdr(result.costPerSqmIdr)}/m²)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
                val worstRatio = result.structuralElements.maxOfOrNull { it.safetyRatio } ?: 0.7
                SniStatusChip(result.overallSniStatus, worstRatio)
            }
        }

        // Step Selector Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(stepTitles) { idx, title ->
                FilterChip(
                    selected = currentStep == idx,
                    onClick = { currentStep = idx },
                    label = { Text(title) },
                    modifier = Modifier.testTag("design_step_$idx")
                )
            }
        }

        when (currentStep) {
            0 -> Step1LandAndRegulation(
                input = input,
                result = result,
                onUpdate = { viewModel.updateFullDesignInput(it) },
                onNext = { currentStep = 1 }
            )
            1 -> Step2StructureAndArchitecture(
                input = input,
                onUpdate = { viewModel.updateFullDesignInput(it) },
                onPrev = { currentStep = 0 },
                onNext = { currentStep = 2 }
            )
            2 -> Step3SniStructuralOutput(
                result = result,
                onPrev = { currentStep = 1 },
                onNext = { currentStep = 3 }
            )
            else -> Step4FullRabAndExport(
                result = result,
                onSaveToProject = { viewModel.applyFullDesignAndRabToProject(context) },
                onExportPdf = {
                    val uri = ReportExporter.exportFullDesignRabPdf(context, result)
                    ReportExporter.shareFile(context, uri, "application/pdf", "Bagikan Desain SNI & RAB (PDF)")
                },
                onExportExcel = {
                    val uri = ReportExporter.exportFullDesignRabExcelXlsx(context, result)
                    ReportExporter.shareFile(
                        context,
                        uri,
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                        "Bagikan RAB Lengkap (Excel .xlsx)"
                    )
                },
                onOpenVideoStudio = onOpenVideoStudio
            )
        }
    }
}

@Composable
private fun Step1LandAndRegulation(
    input: FullDesignInput,
    result: FullBuildingDesignResult,
    onUpdate: ((FullDesignInput) -> FullDesignInput) -> Unit,
    onNext: () -> Unit
) {
    var landWidthText by remember { mutableStateOf(input.landWidthM.toInt().toString()) }
    var landDepthText by remember { mutableStateOf(input.landDepthM.toInt().toString()) }
    var floorsText by remember { mutableStateOf(input.floors.toString()) }
    var kdbText by remember { mutableStateOf(input.maxKdbPercent.toInt().toString()) }
    var soilText by remember { mutableStateOf(input.soilBearingKpa.toInt().toString()) }
    var floorHeightText by remember { mutableStateOf(input.floorHeightM.toString()) }

    androidx.compose.runtime.LaunchedEffect(input.landWidthM, input.landDepthM, input.floors, input.floorHeightM) {
        if (landWidthText.toDoubleOrNull() != input.landWidthM) {
            landWidthText = Formatters.formatDecimal(input.landWidthM, 1)
        }
        if (landDepthText.toDoubleOrNull() != input.landDepthM) {
            landDepthText = Formatters.formatDecimal(input.landDepthM, 1)
        }
        if (floorsText.toIntOrNull() != input.floors) {
            floorsText = input.floors.toString()
        }
        if (floorHeightText.toDoubleOrNull() != input.floorHeightM) {
            floorHeightText = input.floorHeightM.toString()
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Tahap 1: Lahan, Fungsi & Regulasi PBG (PP 16/2021)", style = MaterialTheme.typography.titleMedium)

                    OutlinedTextField(
                        value = input.projectName,
                        onValueChange = { v -> onUpdate { it.copy(projectName = v) } },
                        label = { Text("Nama Proyek Desain") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("design_project_name_input")
                    )

                    OutlinedTextField(
                        value = input.location,
                        onValueChange = { v -> onUpdate { it.copy(location = v) } },
                        label = { Text("Kota / Kabupaten (Acuan IKK & Gempa)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("Fungsi Bangunan (SNI 1727:2020):", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(BuildingFunction.entries) { fn ->
                            FilterChip(
                                selected = input.buildingFunction == fn,
                                onClick = { onUpdate { it.copy(buildingFunction = fn) } },
                                label = { Text(fn.label) }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = landWidthText,
                            onValueChange = { v ->
                                landWidthText = v.filter { it.isDigit() || it == '.' }
                                landWidthText.toDoubleOrNull()?.let { w -> onUpdate { it.copy(landWidthM = w.coerceIn(4.0, 200.0)) } }
                            },
                            label = { Text("Lebar Lahan (m)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = landDepthText,
                            onValueChange = { v ->
                                landDepthText = v.filter { it.isDigit() || it == '.' }
                                landDepthText.toDoubleOrNull()?.let { d -> onUpdate { it.copy(landDepthM = d.coerceIn(4.0, 200.0)) } }
                            },
                            label = { Text("Panjang Lahan (m)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = floorsText,
                            onValueChange = { v ->
                                floorsText = v.filter { it.isDigit() }
                                floorsText.toIntOrNull()?.let { f -> onUpdate { it.copy(floors = f.coerceIn(1, 8)) } }
                            },
                            label = { Text("Jumlah Lantai (1–8)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = kdbText,
                            onValueChange = { v ->
                                kdbText = v.filter { it.isDigit() }
                                kdbText.toDoubleOrNull()?.let { k -> onUpdate { it.copy(maxKdbPercent = k.coerceIn(25.0, 85.0)) } }
                            },
                            label = { Text("Batas KDB (%)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = soilText,
                            onValueChange = { v ->
                                soilText = v.filter { it.isDigit() }
                                soilText.toDoubleOrNull()?.let { s -> onUpdate { it.copy(soilBearingKpa = s.coerceIn(50.0, 400.0)) } }
                            },
                            label = { Text("Daya Dukung Tanah (kPa)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = floorHeightText,
                            onValueChange = { v ->
                                floorHeightText = v.filter { it.isDigit() || it == '.' }
                                floorHeightText.toDoubleOrNull()?.let { h -> onUpdate { it.copy(floorHeightM = h.coerceIn(2.8, 5.5)) } }
                            },
                            label = { Text("Tinggi Per Lantai (m)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text("Zona Gempa (SNI 1726:2019):", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf("KDS_B", "KDS_C", "KDS_D", "KDS_E")) { z ->
                            FilterChip(
                                selected = input.seismicZone == z,
                                onClick = { onUpdate { it.copy(seismicZone = z) } },
                                label = { Text(z) }
                            )
                        }
                    }

                    Surface(
                        color = if (result.kdbCompliant) SafeGreen.copy(alpha = 0.14f) else WarningAmber.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (result.kdbCompliant) Icons.Default.CheckCircle else Icons.Default.Warning,
                                contentDescription = null,
                                tint = if (result.kdbCompliant) SafeGreen else WarningAmber
                            )
                            Column {
                                Text(
                                    text = "Tapak Bangunan: ${Formatters.formatDecimal(result.footprintWidthM, 1)}m × ${Formatters.formatDecimal(result.footprintDepthM, 1)}m (${result.footprintSqm.toInt()} m²)",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                Text(result.pbgRegulationNote, style = MaterialTheme.typography.bodySmall)
                                Text(
                                    text = "GSB Depan ±${Formatters.formatDecimal(result.architecturalCompliance.gsbFrontM, 1)}m • KDH ${Formatters.formatDecimal(result.architecturalCompliance.kdhPercent, 1)}% (${if (result.architecturalCompliance.kdhCompliant) "Memenuhi ≥15%" else "Perlu tambah resapan"})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    Button(
                        onClick = onNext,
                        modifier = Modifier.fillMaxWidth().testTag("design_next_step_1")
                    ) {
                        Text("Lanjut: Pilih Sistem Struktur & Material →")
                    }
                }
            }
        }
    }
}

@Composable
private fun Step2StructureAndArchitecture(
    input: FullDesignInput,
    onUpdate: ((FullDesignInput) -> FullDesignInput) -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Tahap 2: Sistem Struktur SNI & Arsitektur", style = MaterialTheme.typography.titleMedium)

                    Text("Sistem Struktur Utama:", style = MaterialTheme.typography.labelLarge)
                    DesignStructuralSystem.entries.forEach { sys ->
                        FilterChip(
                            selected = input.structuralSystem == sys,
                            onClick = { onUpdate { it.copy(structuralSystem = sys) } },
                            label = { Text(sys.label) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = input.baysX.toString(),
                            onValueChange = { v ->
                                v.toIntOrNull()?.let { b -> onUpdate { it.copy(baysX = b.coerceIn(1, 6)) } }
                            },
                            label = { Text("Jumlah Bentang X") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = input.baysY.toString(),
                            onValueChange = { v ->
                                v.toIntOrNull()?.let { b -> onUpdate { it.copy(baysY = b.coerceIn(1, 6)) } }
                            },
                            label = { Text("Jumlah Bentang Y") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text("Mutu Beton Rencana (fc'):", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf(21.0, 25.0, 30.0, 35.0)) { fc ->
                            FilterChip(
                                selected = input.fcMpa == fc,
                                onClick = { onUpdate { it.copy(fcMpa = fc) } },
                                label = { Text("${fc.toInt()} MPa") }
                            )
                        }
                    }

                    Text("Material Dinding:", style = MaterialTheme.typography.labelLarge)
                    WallMaterialChoice.entries.forEach { wall ->
                        FilterChip(
                            selected = input.wallMaterial == wall,
                            onClick = { onUpdate { it.copy(wallMaterial = wall) } },
                            label = { Text(wall.label) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Text("Model & Rangka Atap:", style = MaterialTheme.typography.labelLarge)
                    RoofDesignChoice.entries.forEach { roof ->
                        FilterChip(
                            selected = input.roofType == roof,
                            onClick = { onUpdate { it.copy(roofType = roof) } },
                            label = { Text(roof.label) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onPrev, modifier = Modifier.weight(1f)) {
                            Text("← Kembali")
                        }
                        Button(
                            onClick = onNext,
                            modifier = Modifier.weight(1f).testTag("design_next_step_2")
                        ) {
                            Text("Lihat Hasil SNI →")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Step3SniStructuralOutput(
    result: FullBuildingDesignResult,
    onPrev: () -> Unit,
    onNext: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Apartment, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Tahap 3: Dimensi Struktur Otomatis SNI", style = MaterialTheme.typography.titleMedium)
                    }
                    Text(
                        "Setiap elemen dari Pondasi (SNI 8460) hingga Pelat, Kolom, Balok (SNI 2847 / SNI 1729) telah di-sizing otomatis agar rasio kapasitas memenuhi syarat aman.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "Emisi Karbon Terkandung (6D): ${Formatters.formatDecimal(result.embodiedCarbonTons, 1)} Ton CO₂e",
                        style = MaterialTheme.typography.labelMedium,
                        color = SafeGreen
                    )
                }
            }
        }

        items(result.structuralElements) { el ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(el.elementTitle, style = MaterialTheme.typography.titleSmall)
                            Text(el.sniCode, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        SniStatusChip(el.status, el.safetyRatio)
                    }
                    Text("Dimensi / Profil: ${el.dimensionOrProfile}", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                    Text("Detail: ${el.reinforcementOrConnection}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Rasio Beban/Kapasitas: ${(el.safetyRatio * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                        Text(Formatters.formatCompactIdr(el.unitCostIdr), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.tertiary)
                    }
                }
            }
        }

        item {
            val arch = result.architecturalCompliance
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Audit Otomatis SNI Arsitektur & BGH", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "SNI 03-1733, SNI 03-6572, SNI 03-6575, SNI 03-1746 & SNI 6389",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        SniStatusChip(arch.overallArchitectureStatus, (arch.ottvWattPerSqm / 35.0))
                    }
                    HorizontalDivider()
                    Text(
                        "• Ventilasi Alami (SNI 03-6572): Bukaan ${Formatters.formatDecimal(arch.providedOpeningSqm, 1)} m² (min. ${Formatters.formatDecimal(arch.minVentilationOpeningSqm, 1)} m²) • ${Formatters.formatDecimal(arch.airChangesPerHour, 1)} ACH",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "• Pencahayaan & Selubung (SNI 03-6575 & 6389): WWR ${arch.windowToWallRatioPercent.toInt()}% • Target ${arch.targetLux} lux • OTTV ${Formatters.formatDecimal(arch.ottvWattPerSqm, 1)} W/m² (≤ 35 W/m²)",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "• Jalur Evakuasi & Tangga (SNI 03-1746): Pintu ${Formatters.formatDecimal(arch.mainDoorWidthM, 2)}m, Koridor ${Formatters.formatDecimal(arch.corridorWidthM, 2)}m • ${arch.stairSpec}",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(
                        "• Program Ruang Arsitektur Otomatis (SNI 03-1733):",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.secondary
                    )
                    arch.recommendedRoomProgram.forEach { room ->
                        Text("  - $room", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onPrev, modifier = Modifier.weight(1f)) {
                    Text("← Ubah Sistem")
                }
                Button(
                    onClick = onNext,
                    modifier = Modifier.weight(1f).testTag("design_next_step_3")
                ) {
                    Text("Munculkan RAB →")
                }
            }
        }
    }
}

@Composable
private fun Step4FullRabAndExport(
    result: FullBuildingDesignResult,
    onSaveToProject: () -> Unit,
    onExportPdf: () -> Unit,
    onExportExcel: () -> Unit,
    onOpenVideoStudio: () -> Unit
) {
    val grouped = remember(result.rabItems) {
        result.rabItems.groupBy { it.divisionCode to it.divisionName }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Grand Total Summary Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF101D33)),
                border = androidx.compose.foundation.BorderStroke(1.dp, com.example.ui.theme.ChampagneGold.copy(alpha = 0.55f)),
                shape = MaterialTheme.shapes.large
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        "REKAPITULASI RAB LENGKAP (PERMEN PUPR 8/2023)",
                        style = MaterialTheme.typography.labelMedium,
                        color = com.example.ui.theme.ChampagneGold
                    )
                    Text(
                        Formatters.formatIdr(result.grandTotalIdr),
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Harga per m²: ${Formatters.formatIdr(result.costPerSqmIdr)}/m² • Total ${result.totalBuildingAreaSqm.toInt()} m²",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFE5DFD0)
                    )
                    HorizontalDivider(color = com.example.ui.theme.ChampagneGold.copy(alpha = 0.25f), modifier = Modifier.padding(vertical = 4.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Biaya Langsung (Div. I–VII)", style = MaterialTheme.typography.bodySmall, color = Color.White)
                        Text(Formatters.formatCompactIdr(result.directCostIdr), style = MaterialTheme.typography.labelMedium, color = Color.White)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Overhead & Profit (10%)", style = MaterialTheme.typography.bodySmall, color = Color.White)
                        Text(Formatters.formatCompactIdr(result.overheadProfit10Idr), style = MaterialTheme.typography.labelMedium, color = Color.White)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("PPN 11%", style = MaterialTheme.typography.bodySmall, color = Color.White)
                        Text(Formatters.formatCompactIdr(result.ppn11Idr), style = MaterialTheme.typography.labelMedium, color = Color.White)
                    }
                }
            }
        }

        // Actions: Save, PDF, Excel, Video Real 3D
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onSaveToProject,
                    modifier = Modifier.fillMaxWidth().testTag("save_full_design_rab_button")
                ) {
                    Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Simpan Desain SNI & RAB ke Proyek & Keuangan")
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onExportPdf,
                        modifier = Modifier.weight(1f).testTag("export_design_rab_pdf_button")
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Ekspor PDF")
                    }
                    OutlinedButton(
                        onClick = onExportExcel,
                        modifier = Modifier.weight(1f).testTag("export_design_rab_excel_button")
                    ) {
                        Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Ekspor Excel")
                    }
                }

                Button(
                    onClick = onOpenVideoStudio,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                    modifier = Modifier.fillMaxWidth().testTag("open_video_from_design_button")
                ) {
                    Icon(Icons.Default.Videocam, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Visualisasi Video Real 3D Bangunan Ini")
                }
            }
        }

        // Division-by-division breakdown
        items(grouped.entries.toList()) { (divKey, items) ->
            val divTotal = items.sumOf { it.totalPriceIdr }
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Divisi ${divKey.first}: ${divKey.second}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            Formatters.formatCompactIdr(divTotal),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    HorizontalDivider()
                    items.forEach { item ->
                        Column(modifier = Modifier.padding(vertical = 2.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(item.itemName, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                Spacer(Modifier.width(8.dp))
                                Text(Formatters.formatIdr(item.totalPriceIdr), style = MaterialTheme.typography.labelMedium)
                            }
                            Text(
                                "${Formatters.formatDecimal(item.volume, 1)} ${item.unit} × ${Formatters.formatIdr(item.unitPriceIdr)} • ${item.sniNote}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
