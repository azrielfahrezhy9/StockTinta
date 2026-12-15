package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.InkCartridge
import com.example.util.InvoiceOcrParser
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InvoiceOcrSheet(
    inks: List<InkCartridge>,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onApplyRestockBatch: (List<Pair<InkCartridge, Int>>) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var isScanning by remember { mutableStateOf(false) }
    var ocrError by remember { mutableStateOf<String?>(null) }
    var rawOcrText by remember { mutableStateOf("") }
    val qtyOverrides = remember { mutableStateMapOf<String, Int>() }

    fun reparseText(text: String) {
        rawOcrText = text
        qtyOverrides.clear()
        InvoiceOcrParser.parseInvoiceLines(text, inks).forEach { line ->
            qtyOverrides[line.ink.id] = line.detectedQty
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isScanning = true
                ocrError = null
                val res = InvoiceOcrParser.recognizeTextFromUri(context, uri)
                isScanning = false
                res.fold(
                    onSuccess = { text ->
                        if (text.isBlank()) {
                            ocrError = "Teks tidak terbaca pada gambar. Coba foto lebih terang atau ketik manual."
                        } else {
                            reparseText(text)
                        }
                    },
                    onFailure = { err ->
                        ocrError = err.localizedMessage ?: "Gagal memproses OCR."
                    }
                )
            }
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap ->
        if (bitmap != null) {
            scope.launch {
                isScanning = true
                ocrError = null
                val res = InvoiceOcrParser.recognizeTextFromBitmap(bitmap)
                isScanning = false
                res.fold(
                    onSuccess = { text ->
                        if (text.isBlank()) {
                            ocrError = "Teks tidak terbaca dari kamera."
                        } else {
                            reparseText(text)
                        }
                    },
                    onFailure = { err ->
                        ocrError = err.localizedMessage ?: "Gagal membaca teks kamera."
                    }
                )
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) cameraLauncher.launch(null)
        else ocrError = "Izin kamera ditolak. Gunakan 'Pilih Foto Nota' dari galeri."
    }

    val hasCamera = remember {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
    }

    val matchedLines = remember(rawOcrText, inks) {
        InvoiceOcrParser.parseInvoiceLines(rawOcrText, inks)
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.DocumentScanner, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Scan Nota / Surat Jalan (OCR)", style = MaterialTheme.typography.headlineSmall)
            }

            Text(
                text = "Ambil foto nota pengiriman atau surat jalan untuk mendeteksi kode tinta & jumlah barang secara otomatis dengan ML Kit.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isScanning,
                    modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("ocr_pick_photo")
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Pilih Foto Nota")
                }
                if (hasCamera) {
                    OutlinedButton(
                        onClick = {
                            val ok = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                                PackageManager.PERMISSION_GRANTED
                            if (ok) cameraLauncher.launch(null)
                            else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        },
                        enabled = !isScanning,
                        modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("ocr_camera_capture")
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Foto Kamera")
                    }
                }
            }

            if (isScanning) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Text("Membaca teks nota dengan ML Kit OCR...", style = MaterialTheme.typography.bodySmall)
                }
            }

            if (ocrError != null) {
                Text(ocrError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            OutlinedTextField(
                value = rawOcrText,
                onValueChange = { reparseText(it) },
                label = { Text("Teks Hasil OCR / Tempel Teks Nota") },
                placeholder = { Text("Contoh:\nEpson 003 Hitam 5 botol\nEpson 003 Cyan 3 pcs") },
                minLines = 3,
                maxLines = 6,
                modifier = Modifier.fillMaxWidth().testTag("ocr_raw_text_input")
            )

            HorizontalDivider()
            Text(
                text = "Barang Terdeteksi (${matchedLines.size})",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            if (matchedLines.isEmpty()) {
                Text(
                    text = "Belum ada baris nota yang cocok dengan daftar SKU/Kode Tinta Anda.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                matchedLines.forEach { match ->
                    val qty = qtyOverrides[match.ink.id] ?: match.detectedQty
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${match.ink.brand} ${match.ink.inkCode} (${match.ink.resolvedColor.shortCode})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Baris: \"${match.rawLine}\"",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        val cur = qtyOverrides[match.ink.id] ?: match.detectedQty
                                        if (cur > 0) qtyOverrides[match.ink.id] = cur - 1
                                    },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Default.Remove, contentDescription = "Kurangi")
                                }
                                Text("+$qty", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                IconButton(
                                    onClick = {
                                        val cur = qtyOverrides[match.ink.id] ?: match.detectedQty
                                        qtyOverrides[match.ink.id] = cur + 1
                                    },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Tambah")
                                }
                            }
                        }
                    }
                }

                val additions = matchedLines.mapNotNull { line ->
                    val q = qtyOverrides[line.ink.id] ?: line.detectedQty
                    if (q > 0) line.ink to q else null
                }
                val totalUnits = additions.sumOf { it.second }
                Button(
                    onClick = {
                        if (additions.isNotEmpty()) {
                            onApplyRestockBatch(additions)
                        }
                    },
                    enabled = !isSubmitting && additions.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("ocr_apply_restock_button")
                ) {
                    Text("Masukkan Semua ke Stok (+$totalUnits Unit)")
                }
            }

            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize()
            ) {
                Text("Tutup")
            }
        }
    }
}
