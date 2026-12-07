package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.FloorDesignEntity
import com.example.data.local.ProjectEntity
import com.example.ui.BlueprintCameraUiState
import com.example.ui.MainViewModel
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.SafeGreen

@Composable
fun BlueprintCameraScreen(
    viewModel: MainViewModel,
    activeProject: ProjectEntity?,
    floorDesigns: List<FloorDesignEntity>,
    onOpenLive3D: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraUiState by viewModel.blueprintCameraState.collectAsStateWithLifecycle()

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isCapturing by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }
    var torchEnabled by remember { mutableStateOf(false) }
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var autoProcessAfterCapture by remember { mutableStateOf(true) }

    var floorsInput by remember(activeProject?.id) {
        mutableStateOf((activeProject?.floors ?: 2L).toString())
    }
    var areaInput by remember(activeProject?.id) {
        mutableStateOf((activeProject?.areaSqm ?: 160.0).toInt().toString())
    }
    var seismicZone by remember(activeProject?.id) {
        mutableStateOf(activeProject?.seismicZone ?: "KDS_D")
    }

    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY)
            .build()
    }

    DisposableEffect(lifecycleOwner, hasCameraPermission, capturedBitmap) {
        if (!hasCameraPermission || capturedBitmap != null) {
            boundCamera = null
            onDispose { }
        } else {
            val cameraProviderFuture = ProcessCameraProvider.getInstance(context)
            val mainExecutor = ContextCompat.getMainExecutor(context)
            var provider: ProcessCameraProvider? = null
            var cancelled = false

            cameraProviderFuture.addListener({
                if (cancelled) return@addListener
                try {
                    val camProvider = cameraProviderFuture.get()
                    provider = camProvider
                    val selector = when {
                        camProvider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) ->
                            CameraSelector.DEFAULT_BACK_CAMERA
                        camProvider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) ->
                            CameraSelector.DEFAULT_FRONT_CAMERA
                        else -> null
                    }

                    if (selector == null) {
                        cameraError = "Kamera perangkat tidak tersedia pada perangkat atau emulator ini."
                        return@addListener
                    }

                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    camProvider.unbindAll()
                    val cam = camProvider.bindToLifecycle(
                        lifecycleOwner,
                        selector,
                        preview,
                        imageCapture
                    )
                    boundCamera = cam
                    torchEnabled = false
                    cameraError = null
                } catch (e: Exception) {
                    cameraError = "Gagal membuka kamera: ${e.localizedMessage ?: "kesalahan tidak diketahui"}"
                }
            }, mainExecutor)

            onDispose {
                cancelled = true
                provider?.unbindAll()
                boundCamera = null
            }
        }
    }

    val isBusy = cameraUiState is BlueprintCameraUiState.Uploading ||
        cameraUiState is BlueprintCameraUiState.ProcessingAi

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                shape = MaterialTheme.shapes.large
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "SCANNER DENAH FISIK",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = "Kamera Denah → Firebase Storage → AI",
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.45f))
                        ) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = "Kamera Denah",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.padding(8.dp).size(20.dp)
                            )
                        }
                    }

                    Text(
                        text = "Foto denah kertas atau cetak biru fisik di meja kerja Anda. Foto otomatis diunggah aman ke Firebase Storage lalu langsung diproses AI menjadi 3 pilihan struktur SNI.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Otomatis Unggah & Analisis Setelah Foto", style = MaterialTheme.typography.labelLarge)
                            Text(
                                text = "Langsung kirim ke Firebase Storage & AI begitu foto diambil",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = autoProcessAfterCapture,
                            onCheckedChange = { autoProcessAfterCapture = it },
                            modifier = Modifier.testTag("auto_process_camera_switch")
                        )
                    }

                    if (!hasCameraPermission) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CameraAlt,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(40.dp)
                                )
                                Text(
                                    text = "Izin Kamera Diperlukan",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Izinkan akses kamera untuk memotret denah bangunan fisik secara langsung.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Button(
                                    onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("grant_camera_permission_button")
                                ) {
                                    Text("Izinkan Akses Kamera")
                                }
                            }
                        }
                    } else if (capturedBitmap == null) {
                        // Live CameraX Viewfinder
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(300.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color(0xFF090E17))
                                .border(1.5.dp, ChampagneGold.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                        ) {
                            if (cameraError == null) {
                                AndroidView(
                                    factory = { previewView },
                                    modifier = Modifier.fillMaxSize()
                                )

                                // Architectural Viewfinder Framing Guides
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val pad = 28.dp.toPx()
                                    val cornerLen = 28.dp.toPx()
                                    val stroke = 3.dp.toPx()
                                    val guideColor = ChampagneGold

                                    // Top-left
                                    drawLine(guideColor, Offset(pad, pad), Offset(pad + cornerLen, pad), stroke)
                                    drawLine(guideColor, Offset(pad, pad), Offset(pad, pad + cornerLen), stroke)
                                    // Top-right
                                    drawLine(guideColor, Offset(size.width - pad, pad), Offset(size.width - pad - cornerLen, pad), stroke)
                                    drawLine(guideColor, Offset(size.width - pad, pad), Offset(size.width - pad, pad + cornerLen), stroke)
                                    // Bottom-left
                                    drawLine(guideColor, Offset(pad, size.height - pad), Offset(pad + cornerLen, size.height - pad), stroke)
                                    drawLine(guideColor, Offset(pad, size.height - pad), Offset(pad, size.height - pad - cornerLen), stroke)
                                    // Bottom-right
                                    drawLine(guideColor, Offset(size.width - pad, size.height - pad), Offset(size.width - pad - cornerLen, size.height - pad), stroke)
                                    drawLine(guideColor, Offset(size.width - pad, size.height - pad), Offset(size.width - pad, size.height - pad - cornerLen), stroke)
                                }

                                // Alignment hint pill
                                Surface(
                                    color = Color(0xCC090E17),
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .padding(12.dp)
                                ) {
                                    Text(
                                        text = "Posisikan seluruh denah di dalam bingkai",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }

                                // Torch toggle if supported
                                if (boundCamera?.cameraInfo?.hasFlashUnit() == true) {
                                    IconButton(
                                        onClick = {
                                            val next = !torchEnabled
                                            boundCamera?.cameraControl?.enableTorch(next)
                                            torchEnabled = next
                                        },
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(8.dp)
                                            .size(48.dp)
                                            .background(Color(0xAA090E17), CircleShape)
                                            .testTag("toggle_torch_button")
                                    ) {
                                        Icon(
                                            imageVector = if (torchEnabled) Icons.Default.FlashOn else Icons.Default.FlashOff,
                                            contentDescription = if (torchEnabled) "Matikan Lampu Kilat" else "Nyalakan Lampu Kilat",
                                            tint = if (torchEnabled) ChampagneGold else Color.White
                                        )
                                    }
                                }
                            } else {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(20.dp),
                                    verticalArrangement = Arrangement.Center,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = cameraError.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFFCE8E6)
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = {
                                isCapturing = true
                                val executor = ContextCompat.getMainExecutor(context)
                                imageCapture.takePicture(
                                    executor,
                                    object : ImageCapture.OnImageCapturedCallback() {
                                        override fun onCaptureSuccess(image: ImageProxy) {
                                            val processed = try {
                                                extractNormalizedBitmap(image)
                                            } finally {
                                                image.close()
                                            }
                                            isCapturing = false
                                            if (processed != null) {
                                                capturedBitmap = processed
                                                viewModel.resetBlueprintCameraState()
                                                cameraError = null
                                                if (autoProcessAfterCapture) {
                                                    viewModel.uploadBlueprintToStorageAndAnalyze(
                                                        bitmap = processed,
                                                        floors = floorsInput.toIntOrNull() ?: 2,
                                                        seismicZone = seismicZone,
                                                        targetAreaSqm = areaInput.toDoubleOrNull() ?: 160.0,
                                                        location = activeProject?.location ?: "Indonesia"
                                                    )
                                                }
                                            } else {
                                                cameraError = "Gagal memproses foto dari kamera."
                                            }
                                        }

                                        override fun onError(exception: ImageCaptureException) {
                                            isCapturing = false
                                            cameraError = "Gagal mengambil gambar: ${exception.localizedMessage ?: "kesalahan kamera"}"
                                        }
                                    }
                                )
                            },
                            enabled = !isCapturing && cameraError == null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("capture_blueprint_button")
                        ) {
                            if (isCapturing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    strokeWidth = 2.dp
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Mengambil Gambar...")
                            } else {
                                Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Ambil Foto Denah Fisik")
                            }
                        }
                    } else {
                        // Captured Blueprint Preview & Storage Upload Controls
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(240.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(1.5.dp, ChampagneGold.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                        ) {
                            Image(
                                bitmap = capturedBitmap!!.asImageBitmap(),
                                contentDescription = "Hasil Foto Denah Fisik",
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                            Surface(
                                color = Color(0xCC090E17),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(10.dp)
                            ) {
                                Text(
                                    text = "Denah Siap Diunggah",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ChampagneGold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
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

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    capturedBitmap = null
                                    viewModel.resetBlueprintCameraState()
                                },
                                enabled = !isBusy,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("retake_blueprint_button")
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Foto Ulang")
                            }

                            Button(
                                onClick = {
                                    capturedBitmap?.let { bmp ->
                                        viewModel.uploadBlueprintToStorageAndAnalyze(
                                            bitmap = bmp,
                                            floors = floorsInput.toIntOrNull() ?: 2,
                                            seismicZone = seismicZone,
                                            targetAreaSqm = areaInput.toDoubleOrNull() ?: 160.0,
                                            location = activeProject?.location ?: "Indonesia"
                                        )
                                    }
                                },
                                enabled = !isBusy,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("upload_storage_analyze_button")
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        strokeWidth = 2.dp
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        if (cameraUiState is BlueprintCameraUiState.Uploading) {
                                            "Mengunggah..."
                                        } else {
                                            "Proses AI..."
                                        }
                                    )
                                } else {
                                    Icon(Icons.Default.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Unggah & Proses AI")
                                }
                            }
                        }
                    }

                    // Upload & AI Pipeline Progress / Status Feedback
                    when (val state = cameraUiState) {
                        is BlueprintCameraUiState.Uploading -> {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                LinearProgressIndicator(
                                    progress = { state.progress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(50))
                                )
                                Text(
                                    text = "Mengunggah ke Firebase Storage... ${(state.progress * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.secondary
                                )
                            }
                        }
                        is BlueprintCameraUiState.ProcessingAi -> {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = MaterialTheme.shapes.small
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                    Text(
                                        text = if (state.storagePath != null) {
                                            "Tersimpan di Firebase Storage (${state.storagePath}). AI sedang menyusun 3 desain struktur SNI..."
                                        } else {
                                            "AI sedang menganalisis denah tangkapan kamera..."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                        is BlueprintCameraUiState.Success -> {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, SafeGreen.copy(alpha = 0.45f))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CloudDone,
                                            contentDescription = null,
                                            tint = SafeGreen,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = if (state.storagePath != null) {
                                                "Terunggah ke Firebase Storage & Dianalisis AI"
                                            } else {
                                                "Dianalisis AI Langsung dari Kamera"
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer
                                        )
                                    }
                                    if (state.storagePath != null) {
                                        Text(
                                            text = "Path Storage: ${state.storagePath}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onTertiaryContainer
                                        )
                                    }
                                    Text(
                                        text = "Terdeteksi ±${state.analysis.detectedAreaSqm.toInt()} m² • Ruangan: ${state.analysis.detectedRooms}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                            }
                        }
                        is BlueprintCameraUiState.Error -> {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = MaterialTheme.shapes.small
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = state.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    if (state.isStorageError && capturedBitmap != null) {
                                        OutlinedButton(
                                            onClick = {
                                                capturedBitmap?.let { bmp ->
                                                    viewModel.analyzeBlueprintBitmapDirectly(
                                                        bitmap = bmp,
                                                        floors = floorsInput.toIntOrNull() ?: 2,
                                                        seismicZone = seismicZone,
                                                        targetAreaSqm = areaInput.toDoubleOrNull() ?: 160.0,
                                                        location = activeProject?.location ?: "Indonesia"
                                                    )
                                                }
                                            },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("fallback_direct_ai_button")
                                        ) {
                                            Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Tetap Proses AI Tanpa Upload Storage")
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
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(48.dp)
                                            .testTag("camera_offline_sni_design_button")
                                    ) {
                                        Text("Buat 3 Opsi Desain SNI (Mode Lokal)")
                                    }
                                }
                            }
                        }
                        BlueprintCameraUiState.Idle -> Unit
                    }
                }
            }
        }

        if (floorDesigns.isNotEmpty()) {
            item {
                Text(
                    text = "Hasil Opsi Desain AI dari Denah",
                    style = MaterialTheme.typography.titleMedium
                )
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

private fun extractNormalizedBitmap(image: ImageProxy): Bitmap? {
    return try {
        val raw = image.toBitmap()
        val rotation = image.imageInfo.rotationDegrees.toFloat()
        val maxDim = 1600
        val needsScale = raw.width > maxDim || raw.height > maxDim
        val scale = if (needsScale) {
            minOf(maxDim.toFloat() / raw.width, maxDim.toFloat() / raw.height)
        } else {
            1f
        }
        if (rotation == 0f && !needsScale) {
            raw
        } else {
            val matrix = Matrix().apply {
                if (needsScale) postScale(scale, scale)
                if (rotation != 0f) postRotate(rotation)
            }
            val transformed = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
            if (transformed !== raw) {
                raw.recycle()
            }
            transformed
        }
    } catch (_: Exception) {
        null
    }
}
