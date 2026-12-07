package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Architecture
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.ViewInAr
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.core.Formatters
import com.example.data.local.ProjectEntity
import com.example.notifications.DeadlineReminderScheduler
import com.example.ui.MainViewModel
import com.example.ui.theme.ChampagneGold
import java.util.concurrent.TimeUnit
import kotlin.math.roundToLong

@Composable
fun DashboardScreen(
    viewModel: MainViewModel,
    projects: List<ProjectEntity>,
    activeProject: ProjectEntity?,
    calculationsCount: Int,
    materialsCount: Int,
    isOnline: Boolean,
    manualOffline: Boolean,
    onNavigateToTab: (Int) -> Unit,
    onOpenArchitectSubTab: (Int) -> Unit = {}
) {
    val context = LocalContext.current
    var showProjectDialog by remember { mutableStateOf(false) }
    var editingProject by remember { mutableStateOf<ProjectEntity?>(null) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted && activeProject != null) {
            DeadlineReminderScheduler.showNotification(
                context = context,
                id = activeProject.id.hashCode(),
                projectName = activeProject.name,
                message = "Pengingat aktif! Progres: ${activeProject.progressPercent}%, Tenggat: ${Formatters.formatDate(activeProject.deadlineEpochMs)}"
            )
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(172.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .border(1.dp, ChampagneGold.copy(alpha = 0.48f), RoundedCornerShape(20.dp))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_blueprint),
                    contentDescription = "Banner Proyek Teknik Sipil",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(Color(0xF0090E17), Color(0x9E101D33))
                            )
                        )
                        .padding(18.dp),
                    contentAlignment = Alignment.BottomStart
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "WORKSPACE PROYEK EKSEKUTIF",
                            style = MaterialTheme.typography.labelSmall,
                            color = ChampagneGold
                        )
                        Text(
                            text = "Dashboard SipilNusa",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${projects.size} Proyek • $calculationsCount Kalkulasi SNI • $materialsCount Material",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFE5DFD0)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    editingProject = null
                                    showProjectDialog = true
                                },
                                modifier = Modifier.testTag("create_project_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Proyek Baru")
                            }
                            OutlinedButton(
                                onClick = { viewModel.syncNow() },
                                border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.7f)),
                                modifier = Modifier.testTag("sync_now_button")
                            ) {
                                Icon(Icons.Default.CloudSync, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Sinkron Cloud", color = Color.White)
                            }
                        }
                    }
                }
            }
        }

        // Offline Mode & Cloud Sync Control Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                shape = MaterialTheme.shapes.large
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Mode Offline Lapangan", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = if (manualOffline) {
                                "Aktif — semua kalkulasi & PDF bekerja tanpa internet"
                            } else if (isOnline) {
                                "Terhubung — sinkronisasi otomatis ke Cloud"
                            } else {
                                "Jaringan terputus — otomatis beralih ke cache offline"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = manualOffline,
                        onCheckedChange = { viewModel.setManualOfflineMode(it) },
                        modifier = Modifier.testTag("offline_mode_switch")
                    )
                }
            }
        }

        // Project Selector Pills
        if (projects.isNotEmpty()) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(projects, key = { it.id }) { proj ->
                        FilterChip(
                            selected = proj.id == activeProject?.id,
                            onClick = { viewModel.selectProject(proj.id) },
                            label = { Text(proj.name) }
                        )
                    }
                }
            }
        }

        // Active Project Progress & Deadline Notification Card
        item {
            if (activeProject == null) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Architecture,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(40.dp)
                        )
                        Text("Belum Ada Proyek Aktif", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Buat proyek konstruksi pertama Anda untuk melacak jadwal, pengingat tenggat otomatis, RAB, dan simulasi 7D.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(onClick = { showProjectDialog = true }) {
                            Text("Buat Proyek Pertama")
                        }
                    }
                }
            } else {
                val daysLeft = TimeUnit.MILLISECONDS.toDays(
                    (activeProject.deadlineEpochMs - System.currentTimeMillis()).coerceAtLeast(0L)
                )
                var sliderProgress by remember(activeProject.id, activeProject.progressPercent) {
                    mutableStateOf(activeProject.progressPercent.toFloat())
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                    shape = MaterialTheme.shapes.large
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(activeProject.name, style = MaterialTheme.typography.titleLarge)
                                Text(
                                    text = "${activeProject.location} • ${activeProject.floors} Lt • ${activeProject.areaSqm.toInt()} m² • ${activeProject.seismicZone}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(onClick = {
                                editingProject = activeProject
                                showProjectDialog = true
                            }) {
                                Text("Ubah")
                            }
                        }

                        if (!activeProject.activeDesignOption.isNullOrBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "Desain Aktif: ${activeProject.activeDesignOption}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Progres Lapangan: ${sliderProgress.toInt()}%",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = "Tenggat: ${Formatters.formatDate(activeProject.deadlineEpochMs)} ($daysLeft hari lagi)",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (daysLeft <= 7) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                            )
                        }

                        LinearProgressIndicator(
                            progress = { (sliderProgress / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(50))
                        )

                        Slider(
                            value = sliderProgress,
                            onValueChange = { sliderProgress = it },
                            onValueChangeFinished = {
                                viewModel.updateProjectProgress(
                                    context,
                                    activeProject,
                                    sliderProgress.roundToLong(),
                                    activeProject.reminderEnabled
                                )
                            },
                            valueRange = 0f..100f
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Switch(
                                    checked = activeProject.reminderEnabled,
                                    onCheckedChange = { enabled ->
                                        viewModel.updateProjectProgress(
                                            context,
                                            activeProject,
                                            sliderProgress.roundToLong(),
                                            enabled
                                        )
                                    }
                                )
                                Text("Pengingat H-7/3/1", style = MaterialTheme.typography.bodySmall)
                            }
                            OutlinedButton(
                                onClick = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                        ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.POST_NOTIFICATIONS
                                        ) != PackageManager.PERMISSION_GRANTED
                                    ) {
                                        notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        DeadlineReminderScheduler.showNotification(
                                            context = context,
                                            id = activeProject.id.hashCode(),
                                            projectName = activeProject.name,
                                            message = "Pengingat progres (${activeProject.progressPercent}%). Tenggat ${Formatters.formatDate(activeProject.deadlineEpochMs)}."
                                        )
                                    }
                                },
                                modifier = Modifier.testTag("test_notification_button")
                            ) {
                                Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Kirim Pengingat")
                            }
                        }
                    }
                }
            }
        }

        // Quick Module Hub
        item {
            Text("Modul Utama Teknik Sipil", style = MaterialTheme.typography.titleMedium)
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ModuleShortcutCard(
                        icon = Icons.Default.Architecture,
                        title = "Desain SNI → RAB",
                        subtitle = "Rancang dari Awal + RAB",
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenArchitectSubTab(0) }
                    )
                    ModuleShortcutCard(
                        icon = Icons.Default.Videocam,
                        title = "Video Real 3D",
                        subtitle = "Lumion Engine & Ekspor MP4",
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenArchitectSubTab(1) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ModuleShortcutCard(
                        icon = Icons.Default.Calculate,
                        title = "Struktur Beton & Baja",
                        subtitle = "SNI 2847 & SNI 1729 + PDF",
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateToTab(1) }
                    )
                    ModuleShortcutCard(
                        icon = Icons.Default.ViewInAr,
                        title = "Denah AI & BIM 7D",
                        subtitle = "Auto-Desain & Simulasi 7D",
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenArchitectSubTab(2) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ModuleShortcutCard(
                        icon = Icons.AutoMirrored.Filled.MenuBook,
                        title = "Peraturan Bangunan",
                        subtitle = "SNI, PP 16/2021, AHSP",
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateToTab(3) }
                    )
                    ModuleShortcutCard(
                        icon = Icons.Default.AccountBalanceWallet,
                        title = "Material, RAB & Excel",
                        subtitle = "Banding Biaya & Ekspor",
                        modifier = Modifier.weight(1f),
                        onClick = { onNavigateToTab(4) }
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ModuleShortcutCard(
                        icon = Icons.Default.CameraAlt,
                        title = "Scan Denah Kamera",
                        subtitle = "Foto Denah → Storage & AI",
                        modifier = Modifier.weight(1f).testTag("dashboard_scan_camera_card"),
                        onClick = { onOpenArchitectSubTab(4) }
                    )
                    ModuleShortcutCard(
                        icon = Icons.Default.Timeline,
                        title = "Simulator BIM 7D",
                        subtitle = "4D–7D Jadwal & Kurva-S",
                        modifier = Modifier.weight(1f),
                        onClick = { onOpenArchitectSubTab(3) }
                    )
                }
            }
        }
    }

    if (showProjectDialog) {
        ProjectEditorDialog(
            existing = editingProject,
            onDismiss = { showProjectDialog = false },
            onSave = { name, location, type, zone, floors, area, budget, daysFromNow, reminder ->
                viewModel.saveProject(
                    context = context,
                    existingId = editingProject?.id,
                    name = name,
                    location = location,
                    buildingType = type,
                    seismicZone = zone,
                    floors = floors,
                    areaSqm = area,
                    budgetPlanIdr = budget,
                    progressPercent = editingProject?.progressPercent ?: 10L,
                    deadlineEpochMs = System.currentTimeMillis() + daysFromNow * 86_400_000L,
                    reminderEnabled = reminder
                )
                showProjectDialog = false
            }
        )
    }
}

@Composable
private fun ModuleShortcutCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
        shape = MaterialTheme.shapes.medium
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = MaterialTheme.colorScheme.secondary
                    )
                }
            }
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ProjectEditorDialog(
    existing: ProjectEntity?,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, Long, Double, Double, Long, Boolean) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "Rumah Tinggal 2 Lantai") }
    var location by remember { mutableStateOf(existing?.location ?: "Bandung, Jawa Barat") }
    var buildingType by remember { mutableStateOf(existing?.buildingType ?: "RESIDENTIAL") }
    var seismicZone by remember { mutableStateOf(existing?.seismicZone ?: "KDS_D") }
    var floors by remember { mutableStateOf((existing?.floors ?: 2L).toString()) }
    var area by remember { mutableStateOf((existing?.areaSqm ?: 160.0).toInt().toString()) }
    var budget by remember { mutableStateOf(((existing?.budgetPlanIdr ?: 880_000_000.0) / 1_000_000.0).toInt().toString()) }
    var days by remember { mutableStateOf("90") }
    var reminder by remember { mutableStateOf(existing?.reminderEnabled ?: true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Proyek Konstruksi Baru" else "Edit Proyek") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Proyek") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    label = { Text("Lokasi") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = floors,
                        onValueChange = { floors = it.filter { c -> c.isDigit() } },
                        label = { Text("Lantai") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = area,
                        onValueChange = { area = it.filter { c -> c.isDigit() } },
                        label = { Text("Luas (m²)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = budget,
                        onValueChange = { budget = it.filter { c -> c.isDigit() } },
                        label = { Text("RAB (Juta Rp)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = days,
                        onValueChange = { days = it.filter { c -> c.isDigit() } },
                        label = { Text("Target (Hari)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Notifikasi Tenggat Otomatis", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = reminder, onCheckedChange = { reminder = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        name,
                        location,
                        buildingType,
                        seismicZone,
                        floors.toLongOrNull() ?: 2L,
                        area.toDoubleOrNull() ?: 160.0,
                        (budget.toDoubleOrNull() ?: 880.0) * 1_000_000.0,
                        days.toLongOrNull() ?: 90L,
                        reminder
                    )
                }
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Batal") }
        }
    )
}
