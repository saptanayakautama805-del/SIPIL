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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.data.local.MaterialEntity
import com.example.data.local.ProjectEntity
import com.example.data.local.TransactionEntity
import com.example.domain.ComparisonScenario
import com.example.export.ReportExporter
import com.example.ui.MainViewModel
import com.example.ui.components.MaterialComparisonBarChart
import com.example.ui.theme.DangerRed
import com.example.ui.theme.SafeGreen

@Composable
fun MaterialsFinanceScreen(
    viewModel: MainViewModel,
    activeProject: ProjectEntity?,
    materials: List<MaterialEntity>,
    transactions: List<TransactionEntity>,
    calculations: List<CalculationEntity>
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("Banding Biaya", "Database Material", "Keuangan & Ekspor")

    Column(modifier = Modifier.fillMaxSize()) {
        TabRow(selectedTabIndex = selectedTab) {
            tabs.forEachIndexed { idx, label ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(label, maxLines = 1) }
                )
            }
        }

        when (selectedTab) {
            0 -> MaterialComparisonTab(viewModel)
            1 -> MaterialDatabaseTab(viewModel, materials)
            else -> FinanceAndExportTab(viewModel, activeProject, transactions, calculations)
        }
    }
}

@Composable
private fun MaterialComparisonTab(viewModel: MainViewModel) {
    val scenario by viewModel.comparisonScenario.collectAsStateWithLifecycle()
    val area by viewModel.comparisonArea.collectAsStateWithLifecycle()
    val results by viewModel.comparisonResults.collectAsStateWithLifecycle()
    var areaText by remember { mutableStateOf(area.toInt().toString()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Pembanding Estimasi Biaya Material", style = MaterialTheme.typography.headlineSmall)
            Text(
                "Bandingkan biaya, durasi pengerjaan, dan jejak karbon berbagai opsi material sesuai harga database terkini.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ComparisonScenario.entries) { sc ->
                    FilterChip(
                        selected = scenario == sc,
                        onClick = { viewModel.updateComparison(sc, area) },
                        label = { Text(sc.label.substringBefore(" (")) }
                    )
                }
            }
        }

        item {
            OutlinedTextField(
                value = areaText,
                onValueChange = { txt ->
                    val cleaned = txt.filter { it.isDigit() }
                    areaText = cleaned
                    cleaned.toDoubleOrNull()?.let { viewModel.updateComparison(scenario, it) }
                },
                label = { Text("Luas / Volume Pekerjaan (${scenario.unitLabel})") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            MaterialComparisonBarChart(items = results)
        }

        items(results, key = { it.optionName }) { item ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(item.optionName, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                        Surface(color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.small) {
                            Text(
                                item.sniCode,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text(item.materialSummary, style = MaterialTheme.typography.bodySmall)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Harga/${scenario.unitLabel}: ${Formatters.formatIdr(item.costPerUnitIdr)}", style = MaterialTheme.typography.labelMedium)
                        Text("Total: ${Formatters.formatCompactIdr(item.totalCostIdr)}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.tertiary)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Est. Durasi: ${item.relativeDurationDays} hari", style = MaterialTheme.typography.bodySmall)
                        Text("Emisi: ${item.carbonKgTotal.toInt()} kg CO₂e • Ketahanan ${item.durabilityScore}/100", style = MaterialTheme.typography.bodySmall)
                    }
                    Text("Keunggulan: ${item.pros}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun MaterialDatabaseTab(
    viewModel: MainViewModel,
    materials: List<MaterialEntity>
) {
    var showRegionDialog by remember { mutableStateOf(false) }
    var editingMaterial by remember { mutableStateOf<MaterialEntity?>(null) }
    var showAddEditDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { showRegionDialog = true },
                    modifier = Modifier.weight(1f).testTag("refresh_material_prices_button")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Perbarui Indeks Harga")
                }
                OutlinedButton(
                    onClick = {
                        editingMaterial = null
                        showAddEditDialog = true
                    },
                    modifier = Modifier.testTag("add_material_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Tambah")
                }
            }
        }

        items(materials, key = { it.id }) { mat ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(mat.name, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${mat.code} • ${mat.sniSpec} • ${mat.region}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            "${Formatters.formatIdr(mat.unitPriceIdr)} / ${mat.unit}  (Karbon: ${mat.carbonKgPerUnit} kg/${mat.unit})",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = {
                        editingMaterial = mat
                        showAddEditDialog = true
                    }) {
                        Icon(Icons.Default.Edit, contentDescription = "Edit Material")
                    }
                }
            }
        }
    }

    if (showRegionDialog) {
        val regions = listOf(
            Triple("DKI Jakarta / Jabodetabek", 1.00, "Indeks dasar 1.00x"),
            Triple("Jawa Barat / Bandung", 0.96, "Indeks 0.96x"),
            Triple("Jawa Tengah / DIY", 0.92, "Indeks 0.92x"),
            Triple("Bali / Denpasar", 1.07, "Indeks 1.07x"),
            Triple("Kalimantan Timur / IKN", 1.22, "Indeks 1.22x"),
            Triple("Papua / Jayapura", 1.45, "Indeks 1.45x")
        )
        AlertDialog(
            onDismissRequest = { showRegionDialog = false },
            title = { Text("Perbarui Harga Wilayah (IKK)") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Pilih wilayah untuk memperbarui seluruh database harga satuan material secara berkala:", style = MaterialTheme.typography.bodySmall)
                    regions.forEach { (reg, mult, desc) ->
                        OutlinedButton(
                            onClick = {
                                viewModel.refreshPeriodicMaterialPrices(reg, mult)
                                showRegionDialog = false
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("$reg ($desc)")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showRegionDialog = false }) { Text("Tutup") }
            }
        )
    }

    if (showAddEditDialog) {
        MaterialEditorDialog(
            existing = editingMaterial,
            onDismiss = { showAddEditDialog = false },
            onSave = { code, name, cat, unit, price, region, sni, carbon ->
                viewModel.saveMaterial(editingMaterial?.id, code, name, cat, unit, price, region, sni, carbon)
                showAddEditDialog = false
            }
        )
    }
}

@Composable
private fun FinanceAndExportTab(
    viewModel: MainViewModel,
    activeProject: ProjectEntity?,
    transactions: List<TransactionEntity>,
    calculations: List<CalculationEntity>
) {
    val context = LocalContext.current
    var showAddTxDialog by remember { mutableStateOf(false) }

    val totalRab = (activeProject?.budgetPlanIdr ?: 0.0).takeIf { it > 0 }
        ?: calculations.sumOf { it.estimatedCostIdr }
    val totalIncome = transactions.filter { it.txType == "INCOME" }.sumOf { it.amountIdr }
    val totalExpense = transactions.filter { it.txType == "EXPENSE" }.sumOf { it.amountIdr }
    val remaining = totalRab - totalExpense

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "Laporan Keuangan & RAB Otomatis",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        "Proyek: ${activeProject?.name ?: "Semua Proyek"}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column {
                            Text("Total RAB", style = MaterialTheme.typography.labelSmall)
                            Text(Formatters.formatCompactIdr(totalRab), style = MaterialTheme.typography.titleSmall)
                        }
                        Column {
                            Text("Pemasukan", style = MaterialTheme.typography.labelSmall)
                            Text(Formatters.formatCompactIdr(totalIncome), style = MaterialTheme.typography.titleSmall, color = SafeGreen)
                        }
                        Column {
                            Text("Pengeluaran", style = MaterialTheme.typography.labelSmall)
                            Text(Formatters.formatCompactIdr(totalExpense), style = MaterialTheme.typography.titleSmall, color = DangerRed)
                        }
                    }
                    Text(
                        "Sisa Anggaran terhadap RAB: ${Formatters.formatIdr(remaining)}",
                        style = MaterialTheme.typography.titleSmall,
                        color = if (remaining >= 0) SafeGreen else DangerRed
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val uri = ReportExporter.exportFinancialPdf(context, activeProject, transactions, calculations)
                                ReportExporter.shareFile(context, uri, "application/pdf", "Bagikan Laporan Keuangan (PDF)")
                            },
                            modifier = Modifier.weight(1f).testTag("export_finance_pdf_button")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Ekspor PDF")
                        }
                        OutlinedButton(
                            onClick = {
                                val uri = ReportExporter.exportFinancialExcelXlsx(context, activeProject, transactions, calculations)
                                ReportExporter.shareFile(
                                    context,
                                    uri,
                                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                                    "Bagikan Laporan Keuangan (Excel .xlsx)"
                                )
                            },
                            modifier = Modifier.weight(1f).testTag("export_finance_excel_button")
                        ) {
                            Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Ekspor Excel")
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Buku Kas & Realisasi (${transactions.size})", style = MaterialTheme.typography.titleMedium)
                Button(
                    onClick = { showAddTxDialog = true },
                    modifier = Modifier.testTag("add_transaction_button")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Catat Kas")
                }
            }
        }

        items(transactions, key = { it.id }) { tx ->
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(tx.title, style = MaterialTheme.typography.titleSmall)
                        Text(
                            "${tx.txType} • ${tx.category} • ${Formatters.formatDate(tx.dateEpochMs)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = (if (tx.txType == "INCOME") "+ " else "") + Formatters.formatCompactIdr(tx.amountIdr),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (tx.txType == "INCOME") SafeGreen else MaterialTheme.colorScheme.primary
                    )
                    IconButton(onClick = { viewModel.deleteTransaction(tx.id) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Hapus Transaksi", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }

    if (showAddTxDialog) {
        AddTransactionDialog(
            onDismiss = { showAddTxDialog = false },
            onSave = { title, txType, category, amount, notes ->
                viewModel.saveTransaction(title, txType, category, amount, notes)
                showAddTxDialog = false
            }
        )
    }
}

@Composable
private fun MaterialEditorDialog(
    existing: MaterialEntity?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, Double, String, String, Double) -> Unit
) {
    var code by remember { mutableStateOf(existing?.code ?: "MAT-BARU-01") }
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var category by remember { mutableStateOf(existing?.category ?: "BETON") }
    var unit by remember { mutableStateOf(existing?.unit ?: "m³") }
    var price by remember { mutableStateOf(existing?.unitPriceIdr?.toLong()?.toString() ?: "100000") }
    var region by remember { mutableStateOf(existing?.region ?: "DKI Jakarta") }
    var sni by remember { mutableStateOf(existing?.sniSpec ?: "SNI 2847:2019") }
    var carbon by remember { mutableStateOf(existing?.carbonKgPerUnit?.toString() ?: "15.0") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Tambah Material Baru" else "Ubah Harga Material") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Nama Material") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Kode") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("Satuan") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(
                    value = price,
                    onValueChange = { price = it.filter { c -> c.isDigit() } },
                    label = { Text("Harga Satuan (Rp)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                OutlinedTextField(value = region, onValueChange = { region = it }, label = { Text("Wilayah") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        code,
                        name.ifBlank { "Material Konstruksi" },
                        category,
                        unit,
                        price.toDoubleOrNull() ?: 0.0,
                        region,
                        sni,
                        carbon.toDoubleOrNull() ?: 0.0
                    )
                }
            ) { Text("Simpan") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}

@Composable
private fun AddTransactionDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, Double, String?) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var txType by remember { mutableStateOf("EXPENSE") }
    var category by remember { mutableStateOf("MATERIAL") }
    var amount by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Catat Transaksi Keuangan") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Keterangan") }, singleLine = true)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("EXPENSE" to "Pengeluaran", "INCOME" to "Termin Masuk").forEach { (k, lbl) ->
                        FilterChip(selected = txType == k, onClick = { txType = k }, label = { Text(lbl) })
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("MATERIAL", "UPAH", "ALAT", "TERMIN", "PERIZINAN")) { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat) })
                    }
                }
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it.filter { c -> c.isDigit() } },
                    label = { Text("Nominal (IDR)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true
                )
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Catatan (opsional)") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        title.ifBlank { "Transaksi Proyek" },
                        txType,
                        category,
                        amount.toDoubleOrNull() ?: 0.0,
                        notes.takeIf { it.isNotBlank() }
                    )
                }
            ) { Text("Simpan") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
