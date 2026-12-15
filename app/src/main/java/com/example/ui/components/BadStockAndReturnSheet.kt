package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.outlined.Delete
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
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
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
import com.example.data.model.BadStockRecord
import com.example.data.model.BadStockStatus
import com.example.data.model.BadStockType
import com.example.data.model.InkCartridge
import com.example.data.model.Supplier
import com.example.ui.theme.StatusAvailable
import com.example.ui.theme.StatusAvailableBg
import com.example.ui.theme.StatusEmpty
import com.example.ui.theme.StatusEmptyBg
import com.example.ui.theme.StatusLow
import com.example.ui.theme.StatusLowBg
import com.example.util.WhatsAppTelegramNotifier

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BadStockAndReturnSheet(
    inks: List<InkCartridge>,
    suppliers: List<Supplier>,
    records: List<BadStockRecord>,
    isAdmin: Boolean,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onRecordQuarantine: (
        ink: InkCartridge,
        qty: Int,
        condition: BadStockType,
        supplier: Supplier?,
        reason: String
    ) -> Unit,
    onUpdateStatus: (BadStockRecord, BadStockStatus) -> Unit,
    onDeleteRecord: (BadStockRecord) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activeTab by remember { mutableIntStateOf(0) }

    val availableInks = remember(inks) { inks.filter { it.stockBottles > 0L } }
    var selectedInkId by remember(availableInks) { mutableStateOf(availableInks.firstOrNull()?.id ?: "") }
    val selectedInk = availableInks.firstOrNull { it.id == selectedInkId }

    var qtyText by remember { mutableStateOf("1") }
    var conditionType by remember { mutableStateOf(BadStockType.DAMAGED) }
    var selectedSupplierId by remember { mutableStateOf("") }
    var reason by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }

    val supplierById = remember(suppliers) { suppliers.associateBy { it.id } }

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
                Icon(Icons.Default.ReportProblem, contentDescription = null, tint = StatusEmpty)
                Text("Retur & Barang Rusak (Bad Stock)", style = MaterialTheme.typography.headlineSmall)
            }

            PrimaryTabRow(selectedTabIndex = activeTab) {
                Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("Karantina (${records.size})") })
                Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("Catat Baru") })
            }

            if (activeTab == 0) {
                if (records.isEmpty()) {
                    Text(
                        text = "Belum ada barang rusak atau retur pemasok yang tercatat.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    records.forEach { rec ->
                        val (bg, fg) = when (rec.resolvedStatus) {
                            BadStockStatus.QUARANTINE -> StatusLowBg to StatusLow
                            BadStockStatus.RETURNED_VENDOR -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                            BadStockStatus.REPLACED -> StatusAvailableBg to StatusAvailable
                            BadStockStatus.WRITTEN_OFF -> StatusEmptyBg to StatusEmpty
                        }
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(rec.inkLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = "${rec.resolvedCondition.label} • ${rec.qtyBottles} unit",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    Surface(shape = MaterialTheme.shapes.small, color = bg) {
                                        Text(
                                            text = rec.resolvedStatus.label,
                                            color = fg,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                if (rec.supplierName.isNotBlank()) {
                                    Text("Supplier: ${rec.supplierName}", style = MaterialTheme.typography.labelSmall)
                                }
                                if (rec.reason.isNotBlank()) {
                                    Text(rec.reason, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (rec.resolvedStatus == BadStockStatus.QUARANTINE) {
                                        OutlinedButton(
                                            onClick = {
                                                val supPhone = supplierById[rec.supplierId]?.phone.orEmpty()
                                                val msg = "Halo ${rec.supplierName.ifBlank { "Supplier" }}, kami mengajukan retur barang rusak:\n" +
                                                    "• ${rec.inkLabel} (${rec.qtyBottles} unit)\n" +
                                                    "• Alasan: ${rec.reason}"
                                                WhatsAppTelegramNotifier.openWhatsAppChat(context, supPhone, msg)
                                                onUpdateStatus(rec, BadStockStatus.RETURNED_VENDOR)
                                            },
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Kirim Retur WA")
                                        }
                                    }
                                    if (rec.resolvedStatus == BadStockStatus.QUARANTINE ||
                                        rec.resolvedStatus == BadStockStatus.RETURNED_VENDOR
                                    ) {
                                        Button(
                                            onClick = { onUpdateStatus(rec, BadStockStatus.REPLACED) },
                                            enabled = !isSubmitting,
                                            modifier = Modifier.minimumInteractiveComponentSize().testTag("replace_bad_stock_${rec.id}")
                                        ) {
                                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Terima Pengganti (+Stok)")
                                        }
                                        OutlinedButton(
                                            onClick = { onUpdateStatus(rec, BadStockStatus.WRITTEN_OFF) },
                                            enabled = !isSubmitting,
                                            modifier = Modifier.minimumInteractiveComponentSize()
                                        ) {
                                            Text("Hapus Buku")
                                        }
                                    }
                                    if (isAdmin) {
                                        IconButton(onClick = { onDeleteRecord(rec) }) {
                                            Icon(Icons.Outlined.Delete, contentDescription = "Hapus log", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                if (availableInks.isEmpty()) {
                    Text(
                        text = "Tidak ada barang dengan stok > 0 untuk dikarantina.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text("Pilih Barang", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        availableInks.forEach { ink ->
                            FilterChip(
                                selected = ink.id == selectedInkId,
                                onClick = {
                                    selectedInkId = ink.id
                                    if (ink.supplierId.isNotBlank()) selectedSupplierId = ink.supplierId
                                },
                                label = { Text("${ink.brand} ${ink.inkCode} (${ink.resolvedColor.shortCode}) [${ink.stockBottles}]") }
                            )
                        }
                    }

                    Text("Jenis Kondisi", style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        BadStockType.entries.forEach { type ->
                            FilterChip(
                                selected = conditionType == type,
                                onClick = { conditionType = type },
                                label = { Text(type.label) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it.filter(Char::isDigit).take(4) },
                        label = { Text("Jumlah Karantina (maks ${selectedInk?.stockBottles ?: 0})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("bad_stock_qty_input")
                    )

                    if (suppliers.isNotEmpty()) {
                        Text("Supplier Terkait (untuk Retur)", style = MaterialTheme.typography.labelLarge)
                        Row(
                            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            FilterChip(
                                selected = selectedSupplierId.isBlank(),
                                onClick = { selectedSupplierId = "" },
                                label = { Text("Umum") }
                            )
                            suppliers.forEach { sup ->
                                FilterChip(
                                    selected = selectedSupplierId == sup.id,
                                    onClick = { selectedSupplierId = sup.id },
                                    label = { Text(sup.name) }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = reason,
                        onValueChange = { if (it.length <= 200) reason = it },
                        label = { Text("Keterangan Kerusakan / Retur") },
                        placeholder = { Text("Misal: Segel bocor / kedaluwarsa saat diterima") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("bad_stock_reason_input")
                    )

                    if (formError != null) {
                        Text(formError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }

                    Button(
                        onClick = {
                            val target = selectedInk
                            val qty = qtyText.toIntOrNull() ?: 0
                            when {
                                target == null -> formError = "Pilih barang terlebih dahulu."
                                qty !in 1..target.stockBottles.toInt() ->
                                    formError = "Jumlah harus 1–${target.stockBottles}."
                                else -> {
                                    formError = null
                                    onRecordQuarantine(
                                        target,
                                        qty,
                                        conditionType,
                                        supplierById[selectedSupplierId],
                                        reason.trim().ifBlank { conditionType.label }
                                    )
                                    reason = ""
                                    activeTab = 0
                                }
                            }
                        },
                        enabled = !isSubmitting,
                        colors = ButtonDefaults.buttonColors(containerColor = StatusEmpty),
                        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("submit_bad_stock_button")
                    ) {
                        Text("Pisahkan ke Karantina Bad Stock")
                    }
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
