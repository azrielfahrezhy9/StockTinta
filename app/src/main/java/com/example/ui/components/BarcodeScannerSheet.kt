package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.view.ViewGroup
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.ImageAnalysis
import androidx.camera.mlkit.vision.MlKitAnalyzer
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.FlashlightOff
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.model.InkCalculator
import com.example.data.model.InkCartridge
import com.example.ui.theme.OrangePrimary
import com.example.ui.theme.StatusAvailable
import com.example.ui.theme.StatusEmpty
import com.example.ui.theme.StatusLow
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode

enum class ScanActionMode(val label: String) {
    LOOKUP("Cari / Cek Lokasi"),
    STOCK_IN("Stok Masuk (+1)"),
    STOCK_OUT("Stok Keluar (-1)"),
    DAMAGED("Catat Rusak (-1)")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BarcodeScannerSheet(
    inks: List<InkCartridge>,
    isPickCodeOnly: Boolean = false,
    onDismiss: () -> Unit,
    onCodePickedForForm: ((String) -> Unit)? = null,
    onLocateInk: (InkCartridge) -> Unit,
    onScanStockIn: (InkCartridge, String) -> Unit,
    onScanStockOut: (InkCartridge, String) -> Unit,
    onScanDamaged: (InkCartridge, String) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val hardwareFocusRequester = remember { FocusRequester() }

    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
    }

    val hasCameraHardware = remember {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
    }

    var scanMode by remember { mutableStateOf(ScanActionMode.LOOKUP) }
    var codeInput by remember { mutableStateOf("") }
    var lastDetectedCode by remember { mutableStateOf("") }
    var lastDetectedAtMs by remember { mutableLongStateOf(0L) }
    var scanReason by remember { mutableStateOf("") }
    var torchEnabled by remember { mutableStateOf(false) }
    var lastScanFeedback by remember { mutableStateOf<String?>(null) }

    val matchedInk = remember(lastDetectedCode, inks) {
        val clean = lastDetectedCode.trim()
        if (clean.isEmpty()) null else findInkByBarcodeOrQuery(inks, clean)
    }

    LaunchedEffect(Unit) {
        if (hasCameraHardware && !hasCameraPermission) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
        try {
            hardwareFocusRequester.requestFocus()
        } catch (_: Exception) {
        }
    }

    fun handleDetectedCode(rawCode: String) {
        val clean = rawCode.trim()
        if (clean.isEmpty()) return
        lastDetectedCode = clean
        lastDetectedAtMs = System.currentTimeMillis()
        codeInput = clean

        if (isPickCodeOnly && onCodePickedForForm != null) {
            onCodePickedForForm(clean)
            return
        }

        val match = findInkByBarcodeOrQuery(inks, clean)
        if (match == null) {
            lastScanFeedback = "Kode '$clean' belum terdaftar di inventaris."
        } else {
            lastScanFeedback = when (scanMode) {
                ScanActionMode.LOOKUP -> "Ditemukan: ${match.brand} ${match.inkCode} (${match.rackLocation.ifBlank { "Rak belum diatur" }})"
                ScanActionMode.STOCK_IN -> {
                    val reason = scanReason.trim().ifBlank { "Scan masuk (${clean})" }
                    onScanStockIn(match, reason)
                    "Stok masuk +1 dicatat untuk ${match.brand} ${match.inkCode}."
                }
                ScanActionMode.STOCK_OUT -> {
                    val reason = scanReason.trim().ifBlank { "Scan keluar (${clean})" }
                    onScanStockOut(match, reason)
                    "Stok keluar -1 dicatat untuk ${match.brand} ${match.inkCode}."
                }
                ScanActionMode.DAMAGED -> {
                    val reason = scanReason.trim().ifBlank { "Scan barang rusak (${clean})" }
                    onScanDamaged(match, reason)
                    "Barang rusak -1 dicatat untuk ${match.brand} ${match.inkCode}."
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.9f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(42.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.QrCodeScanner,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isPickCodeOnly) "Pindai Barcode / QR Barang" else "Scanner Barcode & QR",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "Gunakan kamera Android atau scanner USB/Bluetooth (Enter otomatis).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!isPickCodeOnly) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ScanActionMode.entries.forEach { mode ->
                        FilterChip(
                            selected = scanMode == mode,
                            onClick = { scanMode = mode },
                            label = {
                                Text(
                                    text = mode.label,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.testTag("scan_mode_${mode.name}")
                        )
                    }
                }
            }

            // CameraX + MLKit Live Scanner Viewport
            if (hasCameraHardware && hasCameraPermission) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                        .clip(MaterialTheme.shapes.large)
                        .background(Color.Black)
                ) {
                    CameraBarcodePreview(
                        torchEnabled = torchEnabled,
                        onBarcodeDetected = { scanned ->
                            val now = System.currentTimeMillis()
                            val cooldownMs = when {
                                isPickCodeOnly -> Long.MAX_VALUE
                                scanMode == ScanActionMode.LOOKUP -> 2500L
                                else -> 1800L
                            }
                            if (scanned != lastDetectedCode || (now - lastDetectedAtMs) >= cooldownMs) {
                                handleDetectedCode(scanned)
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    // Framing guide
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(width = 220.dp, height = 120.dp)
                            .background(Color.Transparent)
                            .padding(2.dp)
                    ) {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            shape = RoundedCornerShape(12.dp),
                            color = Color.Transparent,
                            border = BorderStroke(2.dp, OrangePrimary)
                        ) {}
                    }

                    IconButton(
                        onClick = { torchEnabled = !torchEnabled },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp)
                            .minimumInteractiveComponentSize()
                            .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(50))
                    ) {
                        Icon(
                            imageVector = if (torchEnabled) Icons.Default.FlashlightOff else Icons.Default.FlashlightOn,
                            contentDescription = "Lampu kilat kamera",
                            tint = Color.White
                        )
                    }

                    Surface(
                        color = Color.Black.copy(alpha = 0.58f),
                        shape = RoundedCornerShape(99),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 10.dp)
                    ) {
                        Text(
                            text = "Arahkan kamera ke Barcode atau QR Code",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            } else {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (hasCameraHardware) Icons.Default.CameraAlt else Icons.Outlined.Keyboard,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = if (hasCameraHardware) {
                                    "Izin kamera diperlukan untuk scan langsung"
                                } else {
                                    "Mode Scanner USB / Bluetooth (PC)"
                                },
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        Text(
                            text = if (hasCameraHardware) {
                                "Aktifkan izin kamera untuk memindai dengan HP, atau langsung gunakan barcode scanner USB/Bluetooth pada kolom di bawah."
                            } else {
                                "Perangkat tanpa kamera siap menerima input langsung dari alat barcode scanner USB atau Bluetooth pada kolom di bawah."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (hasCameraHardware && !hasCameraPermission) {
                            OutlinedButton(
                                onClick = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text("Izinkan Akses Kamera")
                            }
                        }
                    }
                }
            }

            // USB / Bluetooth HID Scanner & Manual Code Entry
            OutlinedTextField(
                value = codeInput,
                onValueChange = { codeInput = it },
                label = { Text("Input / Scanner USB & Bluetooth (Barcode / SKU)") },
                placeholder = { Text("Pindai dengan alat atau ketik kode lalu tekan Enter...") },
                leadingIcon = {
                    Icon(imageVector = Icons.Outlined.Keyboard, contentDescription = null)
                },
                trailingIcon = {
                    IconButton(onClick = { handleDetectedCode(codeInput) }) {
                        Icon(imageVector = Icons.Default.Search, contentDescription = "Proses kode")
                    }
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { handleDetectedCode(codeInput) }),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(hardwareFocusRequester)
                    .onPreviewKeyEvent { event ->
                        if (event.type == KeyEventType.KeyUp &&
                            (event.key == Key.Enter || event.key == Key.NumPadEnter)
                        ) {
                            handleDetectedCode(codeInput)
                            true
                        } else {
                            false
                        }
                    }
                    .testTag("scanner_usb_code_input")
            )

            if (!isPickCodeOnly && scanMode != ScanActionMode.LOOKUP) {
                OutlinedTextField(
                    value = scanReason,
                    onValueChange = { if (it.length <= 150) scanReason = it },
                    label = { Text("Keterangan Mutasi (Opsional)") },
                    placeholder = { Text("Misal: Masuk gudang, Dipakai Finance, Botol bocor") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (lastScanFeedback != null) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = lastScanFeedback!!,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (!isPickCodeOnly && matchedInk != null) {
                val status = InkCalculator.stockStatus(matchedInk)
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            InkPhotoOrDropletThumb(ink = matchedInk, size = 46.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${matchedInk.brand} ${matchedInk.inkCode} • ${matchedInk.resolvedColor.displayName}",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    text = "${matchedInk.printerModel} • SKU: ${matchedInk.effectiveSku()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (matchedInk.rackLocation.isNotBlank()) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Place,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = matchedInk.rackLocation,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                            StockStatusChip(status = status)
                        }

                        Text(
                            text = "Stok Gudang: ${matchedInk.stockBottles} botol • Tangki Aktif: ${matchedInk.currentLevelPercent}%",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val reason = scanReason.trim().ifBlank { "Scan masuk manual" }
                                    onScanStockIn(matchedInk, reason)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp), tint = StatusAvailable)
                                Spacer(Modifier.width(4.dp))
                                Text("+1 Masuk")
                            }
                            OutlinedButton(
                                onClick = {
                                    val reason = scanReason.trim().ifBlank { "Scan keluar manual" }
                                    onScanStockOut(matchedInk, reason)
                                },
                                enabled = matchedInk.stockBottles > 0L,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.Remove, contentDescription = null, modifier = Modifier.size(16.dp), tint = StatusLow)
                                Spacer(Modifier.width(4.dp))
                                Text("-1 Keluar")
                            }
                            OutlinedButton(
                                onClick = {
                                    val reason = scanReason.trim().ifBlank { "Scan rusak" }
                                    onScanDamaged(matchedInk, reason)
                                },
                                enabled = matchedInk.stockBottles > 0L,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusEmpty),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.ReportProblem, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Rusak")
                            }
                        }

                        Button(
                            onClick = {
                                onLocateInk(matchedInk)
                                onDismiss()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                        ) {
                            Text("Buka / Filter Barang Ini di Daftar")
                        }
                    }
                }
            } else if (lastDetectedCode.isNotBlank() && isPickCodeOnly && onCodePickedForForm != null) {
                Button(
                    onClick = { onCodePickedForForm(lastDetectedCode) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                ) {
                    Text("Gunakan Kode '$lastDetectedCode'")
                }
            }
        }
    }
}

@Composable
private fun CameraBarcodePreview(
    torchEnabled: Boolean,
    onBarcodeDetected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val barcodeScanner = remember {
        val options = BarcodeScannerOptions.Builder()
            .setBarcodeFormats(Barcode.FORMAT_ALL_FORMATS)
            .build()
        BarcodeScanning.getClient(options)
    }

    val cameraController = remember {
        LifecycleCameraController(context).apply {
            setEnabledUseCases(CameraController.IMAGE_ANALYSIS)
        }
    }

    LaunchedEffect(torchEnabled) {
        try {
            cameraController.enableTorch(torchEnabled)
        } catch (_: Exception) {
        }
    }

    DisposableEffect(lifecycleOwner) {
        val mainExecutor = ContextCompat.getMainExecutor(context)
        cameraController.setImageAnalysisAnalyzer(
            mainExecutor,
            MlKitAnalyzer(
                listOf(barcodeScanner),
                ImageAnalysis.COORDINATE_SYSTEM_VIEW_REFERENCED,
                mainExecutor
            ) { result ->
                val barcodes = result?.getValue(barcodeScanner)
                val firstValue = barcodes?.firstOrNull()?.rawValue?.trim()
                if (!firstValue.isNullOrEmpty()) {
                    onBarcodeDetected(firstValue)
                }
            }
        )
        cameraController.bindToLifecycle(lifecycleOwner)
        onDispose {
            try {
                cameraController.clearImageAnalysisAnalyzer()
                cameraController.unbind()
                barcodeScanner.close()
            } catch (_: Exception) {
            }
        }
    }

    AndroidView(
        factory = { ctx ->
            PreviewView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                scaleType = PreviewView.ScaleType.FILL_CENTER
                controller = cameraController
            }
        },
        modifier = modifier
    )
}

fun findInkByBarcodeOrQuery(inks: List<InkCartridge>, query: String): InkCartridge? {
    val clean = query.trim()
    if (clean.isEmpty()) return null
    return inks.firstOrNull { it.barcodeSku.equals(clean, ignoreCase = true) }
        ?: inks.firstOrNull { it.effectiveSku().equals(clean, ignoreCase = true) }
        ?: inks.firstOrNull { it.inkCode.equals(clean, ignoreCase = true) }
        ?: inks.firstOrNull {
            it.barcodeSku.contains(clean, ignoreCase = true) ||
                it.inkCode.contains(clean, ignoreCase = true) ||
                it.printerModel.contains(clean, ignoreCase = true)
        }
}
