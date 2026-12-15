package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.InkCartridge
import com.example.util.LabelPrintFormat
import com.example.util.MediaAndBarcodeUtils

@Composable
fun LabelGeneratorDialog(
    inks: List<InkCartridge>,
    initialSelectedInk: InkCartridge? = null,
    onDismiss: () -> Unit,
    onPrintLabels: (List<InkCartridge>, LabelPrintFormat) -> Unit
) {
    var printScopeAll by remember(initialSelectedInk) { mutableStateOf(initialSelectedInk == null) }
    var selectedFormat by remember { mutableStateOf(LabelPrintFormat.A4_SHEET) }

    val targetInks = remember(inks, initialSelectedInk, printScopeAll) {
        if (printScopeAll || initialSelectedInk == null) inks.take(60) else listOf(initialSelectedInk)
    }
    val previewInk = targetInks.firstOrNull()

    val previewQr = remember(previewInk?.effectiveSku()) {
        previewInk?.let { MediaAndBarcodeUtils.generateQrBitmap(it.effectiveSku(), 160)?.asImageBitmap() }
    }
    val previewBarcode = remember(previewInk?.effectiveSku()) {
        previewInk?.let { MediaAndBarcodeUtils.generateBarcodeBitmap(it.effectiveSku(), 280, 56)?.asImageBitmap() }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.QrCode2, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Generator & Cetak Label QR/Barcode")
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (initialSelectedInk != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !printScopeAll,
                            onClick = { printScopeAll = false },
                            label = { Text("1 Item Ini") }
                        )
                        FilterChip(
                            selected = printScopeAll,
                            onClick = { printScopeAll = true },
                            label = { Text("Semua (${inks.size})") }
                        )
                    }
                } else {
                    Text(
                        text = "Siap mencetak ${targetInks.size} stiker QR + Barcode Code128.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = "Pilih Jenis Printer & Kertas",
                    style = MaterialTheme.typography.labelLarge
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LabelPrintFormat.entries.forEach { format ->
                        val selected = selectedFormat == format
                        Surface(
                            onClick = { selectedFormat = format },
                            shape = MaterialTheme.shapes.medium,
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier.testTag("label_format_${format.name}")
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 9.dp)
                            ) {
                                Text(
                                    text = format.label,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = format.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                if (previewInk != null) {
                    Text(
                        text = "Pratinjau Stiker (${previewInk.effectiveSku()})",
                        style = MaterialTheme.typography.labelLarge
                    )
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = Color.White,
                        border = BorderStroke(1.dp, Color(0xFFCBD5E1))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (previewQr != null) {
                                    Image(
                                        bitmap = previewQr,
                                        contentDescription = "Pratinjau QR Code",
                                        modifier = Modifier.size(64.dp)
                                    )
                                }
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "${previewInk.brand} ${previewInk.inkCode} (${previewInk.resolvedColor.shortCode})",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color.Black,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Printer: ${previewInk.printerModel}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF475569),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Rak: ${previewInk.rackLocation.ifBlank { "Gudang" }}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color(0xFFEA580C)
                                    )
                                }
                            }
                            if (previewBarcode != null) {
                                Image(
                                    bitmap = previewBarcode,
                                    contentDescription = "Pratinjau Barcode Code128",
                                    contentScale = ContentScale.FillBounds,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(34.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onPrintLabels(targetInks, selectedFormat) },
                enabled = targetInks.isNotEmpty(),
                modifier = Modifier.testTag("confirm_print_labels_button")
            ) {
                Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Cetak (${targetInks.size})")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
