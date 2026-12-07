package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.Formatters
import com.example.data.local.CalculationEntity
import com.example.data.model.IndonesianEngineeringStandards
import com.example.domain.ConcreteElementType
import com.example.domain.SteelMode
import com.example.export.ReportExporter
import com.example.ui.MainViewModel
import com.example.ui.components.ConcreteSectionCanvas
import com.example.ui.components.SniStatusChip
import com.example.ui.components.SteelProfileCanvas

@Composable
fun StructuralScreen(
    viewModel: MainViewModel,
    calculations: List<CalculationEntity>
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Beton SNI", "Baja SNI", "Riwayat (${calculations.size})", "Referensi SNI")

    Column(modifier = Modifier.fillMaxSize()) {
        ScrollableTabRow(selectedTabIndex = selectedTab, edgePadding = 12.dp) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(label, maxLines = 1) }
                )
            }
        }

        when (selectedTab) {
            0 -> ConcreteCalculatorTab(viewModel)
            1 -> SteelCalculatorTab(viewModel)
            2 -> CalculationHistoryTab(viewModel, calculations)
            else -> StandardsScreen()
        }
    }
}

@Composable
private fun ConcreteCalculatorTab(viewModel: MainViewModel) {
    val context = LocalContext.current
    val input by viewModel.concreteInput.collectAsStateWithLifecycle()
    val result by viewModel.concreteResult.collectAsStateWithLifecycle()

    var titleText by remember(input.elementType) { mutableStateOf(input.title) }
    var spanText by remember(input.elementType) { mutableStateOf(input.spanM.toString()) }
    var widthText by remember(input.elementType) { mutableStateOf(input.widthMm.toInt().toString()) }
    var heightText by remember(input.elementType) { mutableStateOf(input.heightMm.toInt().toString()) }
    var fcText by remember { mutableStateOf(input.fcMpa.toInt().toString()) }
    var fyText by remember { mutableStateOf(input.fyMpa.toInt().toString()) }
    var dlText by remember { mutableStateOf(input.deadLoadKn.toString()) }
    var llText by remember { mutableStateOf(input.liveLoadKn.toString()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Jenis Elemen Struktur Beton", style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ConcreteElementType.entries) { type ->
                    FilterChip(
                        selected = input.elementType == type,
                        onClick = {
                            val defaultW = when (type) {
                                ConcreteElementType.BEAM -> 300.0
                                ConcreteElementType.COLUMN -> 400.0
                                ConcreteElementType.SLAB -> 400.0
                                ConcreteElementType.FOOTING -> 1600.0
                            }
                            val defaultH = when (type) {
                                ConcreteElementType.BEAM -> 600.0
                                ConcreteElementType.COLUMN -> 400.0
                                ConcreteElementType.SLAB -> 130.0
                                ConcreteElementType.FOOTING -> 400.0
                            }
                            viewModel.updateConcreteInput {
                                it.copy(
                                    elementType = type,
                                    title = "${type.label} SNI",
                                    widthMm = defaultW,
                                    heightMm = defaultH
                                )
                            }
                        },
                        label = { Text(type.label) }
                    )
                }
            }
        }

        item {
            Text("Zona Gempa (SNI 1726:2019 — Otomatis Detail SRPM)", style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(IndonesianEngineeringStandards.seismicZones) { zone ->
                    FilterChip(
                        selected = input.seismicZone == zone.code,
                        onClick = {
                            viewModel.updateConcreteInput { it.copy(seismicZone = zone.code) }
                        },
                        label = { Text("${zone.code} (${zone.systemRequired.substringBefore(" ")})") }
                    )
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = titleText,
                        onValueChange = {
                            titleText = it
                            viewModel.updateConcreteInput { cur -> cur.copy(title = it) }
                        },
                        label = { Text("Label Elemen") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumField(
                            value = spanText,
                            label = if (input.elementType == ConcreteElementType.COLUMN) "Tinggi H (m)" else "Bentang L (m)",
                            onValueChange = {
                                spanText = it
                                it.toDoubleOrNull()?.let { v -> viewModel.updateConcreteInput { c -> c.copy(spanM = v) } }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        NumField(
                            value = widthText,
                            label = if (input.elementType == ConcreteElementType.SLAB) "Ly (cm)" else "Lebar b (mm)",
                            onValueChange = {
                                widthText = it
                                it.toDoubleOrNull()?.let { v -> viewModel.updateConcreteInput { c -> c.copy(widthMm = v) } }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        NumField(
                            value = heightText,
                            label = if (input.elementType == ConcreteElementType.SLAB) "Tebal h (mm)" else "Tinggi h (mm)",
                            onValueChange = {
                                heightText = it
                                it.toDoubleOrNull()?.let { v -> viewModel.updateConcreteInput { c -> c.copy(heightMm = v) } }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumField(
                            value = fcText,
                            label = "fc' (MPa)",
                            onValueChange = {
                                fcText = it
                                it.toDoubleOrNull()?.let { v -> viewModel.updateConcreteInput { c -> c.copy(fcMpa = v) } }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        NumField(
                            value = fyText,
                            label = "fy (MPa)",
                            onValueChange = {
                                fyText = it
                                it.toDoubleOrNull()?.let { v -> viewModel.updateConcreteInput { c -> c.copy(fyMpa = v) } }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumField(
                            value = dlText,
                            label = "Beban Mati D",
                            onValueChange = {
                                dlText = it
                                it.toDoubleOrNull()?.let { v -> viewModel.updateConcreteInput { c -> c.copy(deadLoadKn = v) } }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        NumField(
                            value = llText,
                            label = "Beban Hidup L",
                            onValueChange = {
                                llText = it
                                it.toDoubleOrNull()?.let { v -> viewModel.updateConcreteInput { c -> c.copy(liveLoadKn = v) } }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        item {
            ConcreteSectionCanvas(
                widthMm = input.widthMm,
                heightMm = input.heightMm,
                result = result
            )
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Hasil Analisis SNI", style = MaterialTheme.typography.titleMedium)
                            Text(result.sniReference, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        SniStatusChip(result.status, result.safetyRatio)
                    }

                    Text(result.reinforcementRecommendation, style = MaterialTheme.typography.titleSmall)
                    Text(result.stirrupRecommendation, style = MaterialTheme.typography.bodySmall)
                    Text(
                        "Estimasi Biaya Material Elemen: ${Formatters.formatIdr(result.estimatedCostIdr)}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                    result.steps.forEach { (stepTitle, stepDetail) ->
                        Column(modifier = Modifier.padding(vertical = 2.dp)) {
                            Text(stepTitle, style = MaterialTheme.typography.labelLarge)
                            Text(stepDetail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { viewModel.saveConcreteCalculationToProject(addToRab = true) },
                            modifier = Modifier.weight(1f).testTag("save_concrete_calc_button")
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Simpan + RAB")
                        }
                        OutlinedButton(
                            onClick = {
                                val uri = ReportExporter.exportCalculationPdf(
                                    context = context,
                                    title = result.title,
                                    sniReference = result.sniReference,
                                    status = result.status,
                                    safetyRatio = result.safetyRatio,
                                    steps = result.steps,
                                    recommendation = "${result.reinforcementRecommendation} | ${result.stirrupRecommendation}",
                                    estimatedCostIdr = result.estimatedCostIdr
                                )
                                ReportExporter.shareFile(context, uri, "application/pdf", "Bagikan Laporan Beton SNI (PDF)")
                            },
                            modifier = Modifier.weight(1f).testTag("export_concrete_pdf_button")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Ekspor PDF")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SteelCalculatorTab(viewModel: MainViewModel) {
    val context = LocalContext.current
    val input by viewModel.steelInput.collectAsStateWithLifecycle()
    val result by viewModel.steelResult.collectAsStateWithLifecycle()

    var spanText by remember(input.mode) { mutableStateOf(input.spanM.toString()) }
    var lbText by remember { mutableStateOf(input.unbracedLengthM.toString()) }
    var dlText by remember { mutableStateOf(input.deadLoadKn.toString()) }
    var llText by remember { mutableStateOf(input.liveLoadKn.toString()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SteelMode.entries.forEach { mode ->
                    FilterChip(
                        selected = input.mode == mode,
                        onClick = { viewModel.updateSteelInput { it.copy(mode = mode) } },
                        label = { Text(mode.label) }
                    )
                }
            }
        }

        item {
            Text("Pilih Profil Baja SNI", style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(IndonesianEngineeringStandards.steelProfiles, key = { it.id }) { prof ->
                    FilterChip(
                        selected = input.profile.id == prof.id,
                        onClick = { viewModel.updateSteelInput { it.copy(profile = prof) } },
                        label = { Text(prof.name) }
                    )
                }
            }
        }

        item {
            Text("Mutu Baja Struktural", style = MaterialTheme.typography.titleSmall)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(IndonesianEngineeringStandards.steelGrades, key = { it.code }) { grade ->
                    FilterChip(
                        selected = input.grade.code == grade.code,
                        onClick = { viewModel.updateSteelInput { it.copy(grade = grade) } },
                        label = { Text("${grade.code} (${grade.fyMpa.toInt()} MPa)") }
                    )
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumField(
                            value = spanText,
                            label = if (input.mode == SteelMode.BEAM) "Bentang L (m)" else "Tinggi Kolom (m)",
                            onValueChange = {
                                spanText = it
                                it.toDoubleOrNull()?.let { v -> viewModel.updateSteelInput { s -> s.copy(spanM = v) } }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        NumField(
                            value = lbText,
                            label = if (input.mode == SteelMode.BEAM) "Panjang Lb (m)" else "Faktor K",
                            onValueChange = {
                                lbText = it
                                it.toDoubleOrNull()?.let { v ->
                                    viewModel.updateSteelInput { s ->
                                        if (s.mode == SteelMode.BEAM) s.copy(unbracedLengthM = v) else s.copy(kFactor = v)
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NumField(
                            value = dlText,
                            label = if (input.mode == SteelMode.BEAM) "Beban Mati (kN/m)" else "Aksial Mati (kN)",
                            onValueChange = {
                                dlText = it
                                it.toDoubleOrNull()?.let { v -> viewModel.updateSteelInput { s -> s.copy(deadLoadKn = v) } }
                            },
                            modifier = Modifier.weight(1f)
                        )
                        NumField(
                            value = llText,
                            label = if (input.mode == SteelMode.BEAM) "Beban Hidup (kN/m)" else "Aksial Hidup (kN)",
                            onValueChange = {
                                llText = it
                                it.toDoubleOrNull()?.let { v -> viewModel.updateSteelInput { s -> s.copy(liveLoadKn = v) } }
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        item {
            SteelProfileCanvas(
                profile = input.profile,
                safetyRatio = result.safetyRatio,
                status = result.status
            )
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${result.profileName} • ${result.gradeName}", style = MaterialTheme.typography.titleMedium)
                            Text(result.sniReference, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                        SniStatusChip(result.status, result.safetyRatio)
                    }

                    Text(result.compactnessStatus, style = MaterialTheme.typography.titleSmall)
                    Text(result.boltRecommendation, style = MaterialTheme.typography.bodySmall)
                    Text(
                        "Estimasi Biaya Baja + Sambungan: ${Formatters.formatIdr(result.estimatedCostIdr)} (${Formatters.formatDecimal(result.totalWeightKg)} kg)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )

                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                    result.steps.forEach { (t, d) ->
                        Column {
                            Text(t, style = MaterialTheme.typography.labelLarge)
                            Text(d, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { viewModel.saveSteelCalculationToProject(addToRab = true) },
                            modifier = Modifier.weight(1f).testTag("save_steel_calc_button")
                        ) {
                            Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Simpan + RAB")
                        }
                        OutlinedButton(
                            onClick = {
                                val uri = ReportExporter.exportCalculationPdf(
                                    context = context,
                                    title = "${result.title} (${result.profileName})",
                                    sniReference = result.sniReference,
                                    status = result.status,
                                    safetyRatio = result.safetyRatio,
                                    steps = result.steps,
                                    recommendation = "${result.compactnessStatus} | ${result.boltRecommendation}",
                                    estimatedCostIdr = result.estimatedCostIdr
                                )
                                ReportExporter.shareFile(context, uri, "application/pdf", "Bagikan Laporan Baja SNI (PDF)")
                            },
                            modifier = Modifier.weight(1f).testTag("export_steel_pdf_button")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Ekspor PDF")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalculationHistoryTab(
    viewModel: MainViewModel,
    calculations: List<CalculationEntity>
) {
    val context = LocalContext.current
    if (calculations.isEmpty()) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text("Belum Ada Riwayat Kalkulasi", style = MaterialTheme.typography.titleMedium)
            Text(
                "Simpan hasil perhitungan beton atau baja SNI untuk masuk ke RAB dan arsip cloud.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(calculations, key = { it.id }) { calc ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(calc.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(calc.sniCode, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        SniStatusChip(calc.status, calc.safetyRatio)
                    }
                    Text(calc.inputSummary, style = MaterialTheme.typography.bodySmall)
                    Text(calc.resultSummary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            Formatters.formatIdr(calc.estimatedCostIdr),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                        Row {
                            IconButton(onClick = {
                                val uri = ReportExporter.exportCalculationPdf(
                                    context = context,
                                    title = calc.title,
                                    sniReference = calc.sniCode,
                                    status = calc.status,
                                    safetyRatio = calc.safetyRatio,
                                    steps = listOf("Parameter Input" to calc.inputSummary, "Hasil Desain" to calc.resultSummary),
                                    recommendation = calc.resultSummary,
                                    estimatedCostIdr = calc.estimatedCostIdr
                                )
                                ReportExporter.shareFile(context, uri, "application/pdf", "Bagikan PDF")
                            }) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = "Ekspor PDF")
                            }
                            IconButton(onClick = { viewModel.deleteCalculation(calc.id) }) {
                                Icon(Icons.Default.Delete, contentDescription = "Hapus", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NumField(
    value: String,
    label: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = value,
        onValueChange = { txt -> onValueChange(txt.filter { it.isDigit() || it == '.' }) },
        label = { Text(label, maxLines = 1) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = modifier
    )
}
