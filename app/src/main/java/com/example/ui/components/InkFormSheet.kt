package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.InkCalculator
import com.example.data.model.InkCartridge
import com.example.data.model.InkColorType
import com.example.data.model.InkFormulaType
import com.example.data.model.InkPresets
import com.example.data.model.Supplier
import com.example.data.model.WarehouseLocation
import com.example.util.MediaAndBarcodeUtils
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

data class CatalogInkSelection(
    val selectionId: Long,
    val brand: String,
    val printerModel: String,
    val inkCode: String,
    val colorType: InkColorType,
    val inkType: InkFormulaType,
    val capacityMl: Int,
    val yieldPagesPerUnit: Int,
    val notes: String
)

private val commonRackPresets = listOf(
    "Gudang Utama - Rak A1",
    "Gudang Utama - Rak B2",
    "Lemari IT Lt.1",
    "Ruang Admin",
    "Meja Finance"
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun InkFormSheet(
    existingInk: InkCartridge?,
    coveragePercent: Int,
    isSubmitting: Boolean,
    canEditUnitPrice: Boolean = true,
    canDelete: Boolean = true,
    suppliers: List<Supplier> = emptyList(),
    warehouses: List<WarehouseLocation> = emptyList(),
    catalogSelection: CatalogInkSelection? = null,
    scannedBarcode: String? = null,
    onClearScannedBarcode: () -> Unit = {},
    onOpenCatalogClick: (() -> Unit)? = null,
    onOpenBarcodeScanner: (() -> Unit)? = null,
    onDismiss: () -> Unit,
    onSave: (
        brand: String,
        printerModel: String,
        inkCode: String,
        colorType: InkColorType,
        inkType: InkFormulaType,
        division: String,
        barcodeSku: String,
        rackLocation: String,
        photoBase64: String,
        unitPriceIdr: Long,
        stockBottles: Long,
        currentLevelPercent: Long,
        capacityMl: Long,
        yieldPagesPerUnit: Long,
        lowStockThreshold: Long,
        notes: String,
        baseUnitName: String,
        packUnitName: String,
        unitsPerPack: Long,
        batchCode: String,
        expiryDateMillis: Long,
        supplierId: String,
        warehouseName: String,
        serialNumbersJson: String,
        wholesalePriceIdr: Long,
        retailPriceIdr: Long,
        taxIncluded: Boolean,
        syncToSheet: Boolean
    ) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focusManager = LocalFocusManager.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isEditing = existingInk != null

    var brand by remember(existingInk) { mutableStateOf(existingInk?.brand ?: "Epson") }
    var printerModel by remember(existingInk) { mutableStateOf(existingInk?.printerModel ?: "") }
    var inkCode by remember(existingInk) { mutableStateOf(existingInk?.inkCode ?: "") }
    var colorType by remember(existingInk) {
        mutableStateOf(existingInk?.resolvedColor ?: InkColorType.BLACK)
    }
    var inkType by remember(existingInk) {
        mutableStateOf(existingInk?.resolvedInkType ?: InkFormulaType.DYE)
    }
    var division by remember(existingInk) { mutableStateOf(existingInk?.division ?: "") }
    var barcodeSku by remember(existingInk) { mutableStateOf(existingInk?.barcodeSku ?: "") }
    var rackLocation by remember(existingInk) { mutableStateOf(existingInk?.rackLocation ?: "") }
    var warehouseName by remember(existingInk) {
        mutableStateOf(
            existingInk?.warehouseName?.ifBlank { "Gudang Utama" }
                ?: warehouses.firstOrNull { it.defaultLocation }?.name
                ?: "Gudang Utama"
        )
    }
    var serialNumbersText by remember(existingInk) {
        mutableStateOf(existingInk?.parsedSerialNumbers()?.joinToString(", ").orEmpty())
    }
    var photoBase64 by remember(existingInk) { mutableStateOf(existingInk?.photoBase64 ?: "") }
    var unitPriceText by remember(existingInk) {
        mutableStateOf(
            if ((existingInk?.unitPriceIdr ?: 0L) > 0L) existingInk?.unitPriceIdr.toString() else ""
        )
    }
    var wholesalePriceText by remember(existingInk) {
        mutableStateOf(if ((existingInk?.wholesalePriceIdr ?: 0L) > 0L) existingInk?.wholesalePriceIdr.toString() else "")
    }
    var retailPriceText by remember(existingInk) {
        mutableStateOf(if ((existingInk?.retailPriceIdr ?: 0L) > 0L) existingInk?.retailPriceIdr.toString() else "")
    }
    var taxIncluded by remember(existingInk) {
        mutableStateOf(existingInk?.taxIncluded ?: true)
    }
    var stockText by remember(existingInk) {
        mutableStateOf((existingInk?.stockBottles ?: 2L).toString())
    }
    var levelSlider by remember(existingInk) {
        mutableFloatStateOf((existingInk?.currentLevelPercent ?: 100L).toFloat())
    }
    var capacityText by remember(existingInk) {
        mutableStateOf((existingInk?.capacityMl ?: 65L).toString())
    }
    var yieldText by remember(existingInk) {
        mutableStateOf((existingInk?.yieldPagesPerUnit ?: 4500L).toString())
    }
    var lowStockText by remember(existingInk) {
        mutableStateOf((existingInk?.lowStockThreshold ?: 1L).toString())
    }
    var baseUnitName by remember(existingInk) {
        mutableStateOf(existingInk?.baseUnitName?.ifBlank { "Botol" } ?: "Botol")
    }
    var packUnitName by remember(existingInk) {
        mutableStateOf(existingInk?.packUnitName ?: "")
    }
    var unitsPerPackText by remember(existingInk) {
        mutableStateOf(
            if ((existingInk?.unitsPerPack ?: 1L) > 1L) existingInk?.unitsPerPack.toString() else ""
        )
    }
    var batchCode by remember(existingInk) {
        mutableStateOf(existingInk?.batchCode ?: "")
    }
    val expiryFmt = remember { SimpleDateFormat("dd-MM-yyyy", Locale.US).apply { isLenient = false } }
    var expiryText by remember(existingInk) {
        mutableStateOf(
            if ((existingInk?.expiryDateMillis ?: 0L) > 0L) {
                expiryFmt.format(Date(existingInk!!.expiryDateMillis))
            } else ""
        )
    }
    var supplierId by remember(existingInk) {
        mutableStateOf(existingInk?.supplierId ?: "")
    }
    var notes by remember(existingInk) { mutableStateOf(existingInk?.notes ?: "") }
    var syncToSheet by remember { mutableStateOf(true) }
    var validationError by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val decodedPhoto = remember(photoBase64) {
        MediaAndBarcodeUtils.decodeBase64ToImageBitmap(photoBase64)
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val encoded = MediaAndBarcodeUtils.encodeUriToCompressedBase64(context, uri)
                if (encoded != null) {
                    photoBase64 = encoded
                } else {
                    validationError = "Gagal memproses foto yang dipilih."
                }
            }
        }
    }

    val cameraPreviewLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            val encoded = MediaAndBarcodeUtils.encodeBitmapToCompressedBase64(bitmap)
            if (encoded != null) {
                photoBase64 = encoded
            } else {
                validationError = "Foto terlalu besar atau gagal dikompresi."
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            cameraPreviewLauncher.launch(null)
        } else {
            validationError = "Izin kamera ditolak. Gunakan 'Pilih Foto' dari galeri."
        }
    }

    val hasCameraHardware = remember {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
    }

    LaunchedEffect(catalogSelection?.selectionId) {
        val picked = catalogSelection ?: return@LaunchedEffect
        brand = picked.brand
        printerModel = picked.printerModel
        inkCode = picked.inkCode
        colorType = picked.colorType
        inkType = picked.inkType
        capacityText = picked.capacityMl.toString()
        yieldText = picked.yieldPagesPerUnit.toString()
        if (picked.notes.isNotBlank()) {
            notes = picked.notes
        }
        validationError = null
    }

    LaunchedEffect(scannedBarcode) {
        val code = scannedBarcode?.trim()
        if (!code.isNullOrEmpty()) {
            barcodeSku = code
            onClearScannedBarcode()
        }
    }

    val previewInk = InkCartridge(
        stockBottles = stockText.toLongOrNull()?.coerceIn(0L, 10000L) ?: 0L,
        currentLevelPercent = levelSlider.roundToLong().coerceIn(0L, 100L),
        yieldPagesPerUnit = yieldText.toLongOrNull()?.coerceIn(1L, 500000L) ?: 4500L
    )
    val previewPages = InkCalculator.totalEstimatedPages(previewInk, coveragePercent)

    fun Modifier.enterAdvancesFocus(): Modifier = this.onPreviewKeyEvent { ev ->
        if (ev.type == KeyEventType.KeyUp &&
            (ev.key == Key.Enter || ev.key == Key.NumPadEnter)
        ) {
            focusManager.moveFocus(FocusDirection.Next)
            true
        } else {
            false
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (isEditing) "Edit Tinta Printer" else "Tambah Tinta Printer",
                style = MaterialTheme.typography.headlineSmall
            )

            if (!isEditing) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (onOpenCatalogClick != null) {
                        OutlinedButton(
                            onClick = onOpenCatalogClick,
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("form_open_epson_catalog_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.MenuBook,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Pilih dari Katalog Lengkap Epson (180+ Printer)")
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Isi Cepat Template Populer",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        InkPresets.commonTemplates.forEach { preset ->
                            AssistChip(
                                onClick = {
                                    brand = preset.brand
                                    printerModel = preset.printerModel
                                    inkCode = preset.inkCode
                                    colorType = preset.colorType
                                    inkType = preset.inkType
                                    capacityText = preset.capacityMl.toString()
                                    yieldText = preset.yieldPagesPerUnit.toString()
                                    validationError = null
                                },
                                label = { Text(preset.title) }
                            )
                        }
                    }
                }
            }

            // Photo Attachment Section (Zero-Permission Photo Picker + Camera Capture)
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (decodedPhoto != null) {
                        Box {
                            Image(
                                bitmap = decodedPhoto,
                                contentDescription = "Foto barang",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                            IconButton(
                                onClick = { photoBase64 = "" },
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .size(24.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(99),
                                    color = Color.Black.copy(alpha = 0.65f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Hapus foto",
                                        tint = Color.White,
                                        modifier = Modifier
                                            .padding(3.dp)
                                            .size(14.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        ColorDropletBadge(colorType = colorType, size = 50.dp)
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Foto Fisik Barang (Opsional)",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("form_pick_photo_button")
                            ) {
                                Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Galeri", maxLines = 1)
                            }
                            if (hasCameraHardware) {
                                OutlinedButton(
                                    onClick = {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.CAMERA
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (granted) {
                                            cameraPreviewLauncher.launch(null)
                                        } else {
                                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("form_camera_photo_button")
                                ) {
                                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Kamera", maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = brand,
                    onValueChange = { if (it.length <= 60) brand = it },
                    label = { Text("Merek*") },
                    placeholder = { Text("Epson") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) }),
                    modifier = Modifier
                        .weight(1f)
                        .enterAdvancesFocus()
                        .testTag("brand_input")
                )
                OutlinedTextField(
                    value = inkCode,
                    onValueChange = { if (it.length <= 50) inkCode = it },
                    label = { Text("Kode Tinta*") },
                    placeholder = { Text("003") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) }),
                    modifier = Modifier
                        .weight(1f)
                        .enterAdvancesFocus()
                        .testTag("ink_code_input")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = printerModel,
                    onValueChange = { if (it.length <= 80) printerModel = it },
                    label = { Text("Seri / Model Printer*") },
                    placeholder = { Text("Epson L3210") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) }),
                    modifier = Modifier
                        .weight(1.3f)
                        .enterAdvancesFocus()
                        .testTag("printer_model_input")
                )
                OutlinedTextField(
                    value = division,
                    onValueChange = { if (it.length <= 60) division = it },
                    label = { Text("Divisi") },
                    placeholder = { Text("Office LIXIL") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) }),
                    modifier = Modifier
                        .weight(1f)
                        .enterAdvancesFocus()
                        .testTag("division_input")
                )
            }

            // SKU / Barcode + Scan Trigger
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = barcodeSku,
                    onValueChange = { if (it.length <= 64) barcodeSku = it },
                    label = { Text("Kode Barcode / SKU") },
                    placeholder = { Text("Kosongkan untuk auto-SKU") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) }),
                    modifier = Modifier
                        .weight(1f)
                        .enterAdvancesFocus()
                        .testTag("barcode_sku_input")
                )
                if (onOpenBarcodeScanner != null) {
                    OutlinedButton(
                        onClick = onOpenBarcodeScanner,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("form_scan_barcode_button")
                    ) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = "Scan barcode", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Pindai")
                    }
                }
            }

            // Warehouse + Rack Location + Presets (#24)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val warehouseOptions = remember(warehouses) {
                    val base = warehouses.map { it.name }.ifEmpty { listOf("Gudang Utama", "Gudang Cabang", "Kantor Pusat") }
                    if (warehouseName.isNotBlank() && warehouseName !in base) base + warehouseName else base
                }
                Text(
                    text = "Lokasi Gudang / Cabang",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    warehouseOptions.forEach { wh ->
                        FilterChip(
                            selected = warehouseName.equals(wh, ignoreCase = true),
                            onClick = { warehouseName = wh },
                            label = { Text(wh) }
                        )
                    }
                }
                OutlinedTextField(
                    value = warehouseName,
                    onValueChange = { if (it.length <= 60) warehouseName = it },
                    label = { Text("Nama Gudang") },
                    placeholder = { Text("Gudang Utama") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .enterAdvancesFocus()
                        .testTag("warehouse_name_input")
                )
                OutlinedTextField(
                    value = rackLocation,
                    onValueChange = { if (it.length <= 80) rackLocation = it },
                    label = { Text("Lokasi Rak / Penyimpanan") },
                    placeholder = { Text("Misal: Gudang Utama - Rak B2") },
                    leadingIcon = { Icon(Icons.Outlined.Place, contentDescription = null) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .enterAdvancesFocus()
                        .testTag("rack_location_input")
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    commonRackPresets.forEach { preset ->
                        AssistChip(
                            onClick = { rackLocation = preset },
                            label = { Text(preset) }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Warna Tinta",
                    style = MaterialTheme.typography.labelLarge
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    InkColorType.entries.forEach { option ->
                        FilterChip(
                            selected = colorType == option,
                            onClick = { colorType = option },
                            leadingIcon = {
                                ColorDropletBadge(colorType = option, size = 20.dp)
                            },
                            label = { Text(option.displayName) },
                            modifier = Modifier.testTag("color_chip_${option.name}")
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Jenis Tinta (Formula)",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    InkFormulaType.entries.forEach { formula ->
                        FilterChip(
                            selected = inkType == formula,
                            onClick = { inkType = formula },
                            label = { Text(formula.label) },
                            modifier = Modifier.testTag("formula_chip_${formula.name}")
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = stockText,
                    onValueChange = { stockText = it.filter(Char::isDigit).take(5) },
                    label = { Text("Stok Botol*") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) }),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .enterAdvancesFocus()
                        .testTag("stock_bottles_input")
                )
                OutlinedTextField(
                    value = lowStockText,
                    onValueChange = { lowStockText = it.filter(Char::isDigit).take(4) },
                    label = { Text("Batas Alert") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) }),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .enterAdvancesFocus()
                        .testTag("low_stock_input")
                )
            }

            if (canEditUnitPrice) {
                OutlinedTextField(
                    value = unitPriceText,
                    onValueChange = { unitPriceText = it.filter(Char::isDigit).take(10) },
                    label = { Text("Harga Modal (Buy Price) Rp — Admin") },
                    placeholder = { Text("Misal: 90000") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) }),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .enterAdvancesFocus()
                        .testTag("unit_price_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = wholesalePriceText,
                        onValueChange = { wholesalePriceText = it.filter(Char::isDigit).take(10) },
                        label = { Text("Harga Grosir Rp") },
                        placeholder = { Text("105000") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .enterAdvancesFocus()
                            .testTag("wholesale_price_input")
                    )
                    OutlinedTextField(
                        value = retailPriceText,
                        onValueChange = { retailPriceText = it.filter(Char::isDigit).take(10) },
                        label = { Text("Harga Eceran Rp") },
                        placeholder = { Text("120000") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .enterAdvancesFocus()
                            .testTag("retail_price_input")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    androidx.compose.material3.Checkbox(
                        checked = taxIncluded,
                        onCheckedChange = { taxIncluded = it },
                        modifier = Modifier.testTag("tax_included_checkbox")
                    )
                    Text("Sudah Termasuk PPN 11% (Tax Included)")
                }
            } else {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceVariant
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Kolom Harga Modal hanya dapat dilihat & diubah oleh Admin.",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Level Tangki / Kartrid Aktif",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Text(
                        text = "${levelSlider.roundToLong()}%",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = levelSlider,
                    onValueChange = { levelSlider = it },
                    valueRange = 0f..100f,
                    modifier = Modifier.testTag("tank_level_slider")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = capacityText,
                    onValueChange = { capacityText = it.filter(Char::isDigit).take(4) },
                    label = { Text("Isi (mL)*") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) }),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .enterAdvancesFocus()
                        .testTag("capacity_ml_input")
                )
                OutlinedTextField(
                    value = yieldText,
                    onValueChange = { yieldText = it.filter(Char::isDigit).take(6) },
                    label = { Text("Kapasitas Hal (5%)*") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Next) }),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1.5f)
                        .enterAdvancesFocus()
                        .testTag("yield_pages_input")
                )
            }

            // Multi-Unit Conversion Section (#6)
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Konversi Satuan Bertingkat (Opsional)",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = baseUnitName,
                            onValueChange = { if (it.length <= 20) baseUnitName = it },
                            label = { Text("Satuan Kecil") },
                            placeholder = { Text("Botol / Pcs") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .enterAdvancesFocus()
                                .testTag("base_unit_input")
                        )
                        OutlinedTextField(
                            value = packUnitName,
                            onValueChange = { if (it.length <= 20) packUnitName = it },
                            label = { Text("Satuan Besar") },
                            placeholder = { Text("Dus / Box") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .enterAdvancesFocus()
                                .testTag("pack_unit_input")
                        )
                        OutlinedTextField(
                            value = unitsPerPackText,
                            onValueChange = { unitsPerPackText = it.filter(Char::isDigit).take(4) },
                            label = { Text("Isi/Kemasan") },
                            placeholder = { Text("10") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                            singleLine = true,
                            modifier = Modifier
                                .weight(0.85f)
                                .enterAdvancesFocus()
                                .testTag("units_per_pack_input")
                        )
                    }
                    val packQtyPreview = unitsPerPackText.toLongOrNull() ?: 1L
                    if (packUnitName.isNotBlank() && packQtyPreview > 1L) {
                        val stockVal = stockText.toLongOrNull() ?: 0L
                        val previewFormatted = InkCalculator.formatMultiUnitStock(
                            InkCartridge(
                                stockBottles = stockVal,
                                baseUnitName = baseUnitName.ifBlank { "Botol" },
                                packUnitName = packUnitName,
                                unitsPerPack = packQtyPreview
                            )
                        )
                        Text(
                            text = "1 ${packUnitName.trim()} = $packQtyPreview ${baseUnitName.ifBlank { "Botol" }} • Stok: $previewFormatted",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Batch & Expiry Date (FEFO) Section (#7)
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Pelacakan Batch & Kedaluwarsa (FEFO)",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = batchCode,
                            onValueChange = { if (it.length <= 40) batchCode = it },
                            label = { Text("Kode Batch / Lot") },
                            placeholder = { Text("LOT-2026A") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .enterAdvancesFocus()
                                .testTag("batch_code_input")
                        )
                        OutlinedTextField(
                            value = expiryText,
                            onValueChange = { if (it.length <= 10) expiryText = it },
                            label = { Text("Exp (DD-MM-YYYY)") },
                            placeholder = { Text("31-12-2026") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1.1f)
                                .enterAdvancesFocus()
                                .testTag("expiry_date_input")
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("+3 Bln" to 3, "+6 Bln" to 6, "+1 Thn" to 12, "+2 Thn" to 24).forEach { (label, months) ->
                            AssistChip(
                                onClick = {
                                    val cal = Calendar.getInstance().apply { add(Calendar.MONTH, months) }
                                    expiryText = expiryFmt.format(cal.time)
                                },
                                label = { Text(label) }
                            )
                        }
                        if (expiryText.isNotBlank()) {
                            AssistChip(
                                onClick = { expiryText = "" },
                                label = { Text("Hapus Exp") }
                            )
                        }
                    }
                }
            }

            // Supplier Selector (#22)
            if (suppliers.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Pemasok / Supplier Utama",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = supplierId.isBlank(),
                            onClick = { supplierId = "" },
                            label = { Text("Tanpa Supplier") }
                        )
                        suppliers.forEach { sup ->
                            FilterChip(
                                selected = supplierId == sup.id,
                                onClick = { supplierId = sup.id },
                                label = { Text(sup.name) }
                            )
                        }
                    }
                }
            }

            // Serial Number Tracking (#25)
            val parsedSerialList = remember(serialNumbersText) {
                InkCartridge.parseSerialInputText(serialNumbersText)
            }
            OutlinedTextField(
                value = serialNumbersText,
                onValueChange = { if (it.length <= 4000) serialNumbersText = it },
                label = { Text("Nomor Seri / S/N (${parsedSerialList.size} tercatat)") },
                placeholder = { Text("Pisahkan koma/baris: SN-001, SN-002") },
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("serial_numbers_input")
            )

            OutlinedTextField(
                value = notes,
                onValueChange = { if (it.length <= 300) notes = it },
                label = { Text("Catatan Tambahan (Opsional)") },
                maxLines = 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("notes_input")
            )

            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Pratinjau Estimasi (${coveragePercent}% cakupan)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "~${formatNumberId(previewPages)} hal",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            if (validationError != null) {
                Text(
                    text = validationError!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            if (!isEditing) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Checkbox(
                        checked = syncToSheet,
                        onCheckedChange = { syncToSheet = it },
                        modifier = Modifier.testTag("sync_to_sheet_checkbox")
                    )
                    Text(
                        text = "Simpan & Sinkronkan ke Google Sheet",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (isEditing && canDelete && onDelete != null) {
                    OutlinedButton(
                        onClick = { showDeleteConfirm = true },
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("delete_ink_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Delete,
                            contentDescription = "Hapus tinta",
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                ) {
                    Text("Batal")
                }

                Button(
                    onClick = {
                        val b = brand.trim()
                        val p = printerModel.trim()
                        val c = inkCode.trim()
                        val div = division.trim()
                        val sku = barcodeSku.trim()
                        val rack = rackLocation.trim()
                        val unitPrice = if (canEditUnitPrice) {
                            unitPriceText.toLongOrNull()?.coerceIn(0L, 1_000_000_000L) ?: 0L
                        } else {
                            existingInk?.unitPriceIdr ?: 0L
                        }
                        val stock = stockText.toLongOrNull()?.coerceIn(0L, 10000L) ?: 0L
                        val cap = capacityText.toLongOrNull()?.coerceIn(1L, 5000L) ?: 65L
                        val yieldPages = yieldText.toLongOrNull()?.coerceIn(1L, 500000L) ?: 4500L
                        val threshold = lowStockText.toLongOrNull() ?: 1L
                        val level = levelSlider.roundToLong().coerceIn(0L, 100L)
                        val cleanBaseUnit = baseUnitName.trim().ifBlank { "Botol" }
                        val cleanPackUnit = packUnitName.trim()
                        val perPack = unitsPerPackText.toLongOrNull()?.coerceIn(1L, 10000L) ?: 1L
                        val parsedExpiryMillis = if (expiryText.trim().isEmpty()) {
                            0L
                        } else {
                            try {
                                expiryFmt.parse(expiryText.trim())?.time ?: -1L
                            } catch (_: Exception) {
                                -1L
                            }
                        }

                        when {
                            b.isEmpty() -> validationError = "Merek tinta wajib diisi."
                            p.isEmpty() -> validationError = "Seri / model printer wajib diisi."
                            c.isEmpty() -> validationError = "Kode tinta wajib diisi."
                            threshold !in 0L..1000L ->
                                validationError = "Batas alert harus 0–1.000."
                            parsedExpiryMillis < 0L ->
                                validationError = "Format tanggal kedaluwarsa harus DD-MM-YYYY (contoh: 31-12-2026)."
                            cleanPackUnit.isNotEmpty() && perPack <= 1L ->
                                validationError = "Jika Satuan Besar diisi, isi per kemasan harus minimal 2."
                            else -> {
                                validationError = null
                                val serialJson = InkCartridge.encodeSerialNumbers(
                                    InkCartridge.parseSerialInputText(serialNumbersText)
                                )
                                val wholesalePrice = wholesalePriceText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
                                val retailPrice = retailPriceText.toLongOrNull()?.coerceAtLeast(0L) ?: 0L
                                onSave(
                                    b, p, c, colorType, inkType, div,
                                    sku, rack, photoBase64, unitPrice,
                                    stock, level, cap, yieldPages, threshold, notes.trim(),
                                    cleanBaseUnit, cleanPackUnit, if (cleanPackUnit.isEmpty()) 1L else perPack,
                                    batchCode.trim(), parsedExpiryMillis, supplierId,
                                    warehouseName.trim().ifBlank { "Gudang Utama" },
                                    serialJson,
                                    wholesalePrice,
                                    retailPrice,
                                    taxIncluded,
                                    syncToSheet
                                )
                            }
                        }
                    },
                    enabled = !isSubmitting,
                    modifier = Modifier
                        .weight(1.4f)
                        .minimumInteractiveComponentSize()
                        .testTag("save_ink_button")
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(if (isEditing) "Simpan Perubahan" else "Simpan Tinta")
                }
            }
        }
    }

    if (showDeleteConfirm && onDelete != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Hapus Data Tinta?") },
            text = { Text("Tinta ${existingInk?.brand} ${existingInk?.inkCode} akan dihapus dari daftar inventaris Anda.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    }
                ) {
                    Text("Hapus", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Batal")
                }
            }
        )
    }
}
