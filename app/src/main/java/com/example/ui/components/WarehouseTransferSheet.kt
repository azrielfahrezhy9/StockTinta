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
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Warehouse
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.InkCalculator
import com.example.data.model.InkCartridge
import com.example.data.model.StockTransfer
import com.example.data.model.WarehouseLocation
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WarehouseTransferSheet(
    inks: List<InkCartridge>,
    warehouses: List<WarehouseLocation>,
    transfers: List<StockTransfer>,
    isAdmin: Boolean,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSaveWarehouse: (existingId: String?, name: String, code: String, address: String, defaultLocation: Boolean) -> Unit,
    onDeleteWarehouse: (WarehouseLocation) -> Unit,
    onTransferStock: (sourceInk: InkCartridge, toWarehouse: String, qty: Int, serials: List<String>, notes: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activeTab by remember { mutableIntStateOf(0) }
    val dateFmt = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.forLanguageTag("id-ID")) }

    val availableSourceInks = remember(inks) { inks.filter { it.stockBottles > 0L } }
    var selectedSourceId by remember(availableSourceInks) {
        mutableStateOf(availableSourceInks.firstOrNull()?.id ?: "")
    }
    val selectedSource = availableSourceInks.firstOrNull { it.id == selectedSourceId }

    val allWarehouseNames = remember(warehouses, inks) {
        (warehouses.map { it.name } + inks.map { it.effectiveWarehouse() } + listOf("Gudang Utama", "Gudang Cabang", "Kantor Pusat"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
    }
    var targetWarehouse by remember { mutableStateOf("Gudang Cabang") }
    var transferQtyText by remember { mutableStateOf("1") }
    var selectedSerials by remember(selectedSourceId) { mutableStateOf<Set<String>>(emptySet()) }
    var transferNotes by remember { mutableStateOf("") }
    var formError by remember { mutableStateOf<String?>(null) }

    // Warehouse management form state
    var whName by remember { mutableStateOf("") }
    var whCode by remember { mutableStateOf("") }
    var whAddress by remember { mutableStateOf("") }
    var whDefault by remember { mutableStateOf(false) }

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
                Icon(Icons.Outlined.Warehouse, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Multi-Gudang & Transfer Stok", style = MaterialTheme.typography.headlineSmall)
            }

            PrimaryTabRow(selectedTabIndex = activeTab) {
                Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("Transfer") })
                Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("Gudang (${warehouses.size})") })
                Tab(selected = activeTab == 2, onClick = { activeTab = 2 }, text = { Text("Riwayat (${transfers.size})") })
            }

            when (activeTab) {
                0 -> {
                    if (availableSourceInks.isEmpty()) {
                        Text(
                            text = "Belum ada barang dengan stok > 0 untuk ditransfer.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text("1. Pilih Barang Asal", style = MaterialTheme.typography.labelLarge)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            availableSourceInks.forEach { ink ->
                                FilterChip(
                                    selected = ink.id == selectedSourceId,
                                    onClick = { selectedSourceId = ink.id },
                                    label = {
                                        Text("${ink.brand} ${ink.inkCode} (${ink.resolvedColor.shortCode}) • ${ink.effectiveWarehouse()} [${ink.stockBottles}]")
                                    }
                                )
                            }
                        }

                        if (selectedSource != null) {
                            Text(
                                text = "Asal: ${selectedSource.effectiveWarehouse()} • Sisa ${selectedSource.stockBottles} ${InkCalculator.effectiveBaseUnit(selectedSource)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )

                            Text("2. Pilih Gudang Tujuan", style = MaterialTheme.typography.labelLarge)
                            val destChoices = allWarehouseNames.filterNot {
                                it.equals(selectedSource.effectiveWarehouse(), ignoreCase = true)
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                destChoices.forEach { wh ->
                                    FilterChip(
                                        selected = targetWarehouse.equals(wh, ignoreCase = true),
                                        onClick = { targetWarehouse = wh },
                                        label = { Text(wh) }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = targetWarehouse,
                                onValueChange = { if (it.length <= 60) targetWarehouse = it },
                                label = { Text("Nama Gudang Tujuan") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("transfer_target_warehouse")
                            )

                            OutlinedTextField(
                                value = transferQtyText,
                                onValueChange = { transferQtyText = it.filter(Char::isDigit).take(4) },
                                label = { Text("Jumlah Transfer (maks ${selectedSource.stockBottles})") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("transfer_qty_input")
                            )

                            val serials = selectedSource.parsedSerialNumbers()
                            if (serials.isNotEmpty()) {
                                Text(
                                    text = "Pilih Nomor Seri yang Dipindahkan (Opsional)",
                                    style = MaterialTheme.typography.labelLarge
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    serials.forEach { sn ->
                                        FilterChip(
                                            selected = sn in selectedSerials,
                                            onClick = {
                                                selectedSerials = if (sn in selectedSerials) {
                                                    selectedSerials - sn
                                                } else {
                                                    selectedSerials + sn
                                                }
                                            },
                                            label = { Text(sn, style = MaterialTheme.typography.labelSmall) }
                                        )
                                    }
                                }
                            }

                            OutlinedTextField(
                                value = transferNotes,
                                onValueChange = { if (it.length <= 200) transferNotes = it },
                                label = { Text("Catatan Transfer") },
                                placeholder = { Text("Misal: Permintaan stok cabang lt. 2") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )

                            if (formError != null) {
                                Text(formError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                            }

                            Button(
                                onClick = {
                                    val qty = transferQtyText.toIntOrNull() ?: 0
                                    val dest = targetWarehouse.trim()
                                    when {
                                        dest.isEmpty() -> formError = "Gudang tujuan wajib diisi."
                                        dest.equals(selectedSource.effectiveWarehouse(), ignoreCase = true) ->
                                            formError = "Gudang tujuan harus berbeda dari gudang asal."
                                        qty !in 1..selectedSource.stockBottles.toInt() ->
                                            formError = "Jumlah transfer harus 1–${selectedSource.stockBottles}."
                                        else -> {
                                            formError = null
                                            onTransferStock(selectedSource, dest, qty, selectedSerials.toList(), transferNotes)
                                        }
                                    }
                                },
                                enabled = !isSubmitting,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("confirm_transfer_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.CompareArrows, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Proses Transfer Antar-Gudang")
                            }
                        }
                    }
                }

                1 -> {
                    Text("Tambah Lokasi Gudang / Cabang", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = whName,
                            onValueChange = { if (it.length <= 60) whName = it },
                            label = { Text("Nama Gudang*") },
                            placeholder = { Text("Gudang Barat") },
                            singleLine = true,
                            modifier = Modifier.weight(1.4f).testTag("warehouse_add_name")
                        )
                        OutlinedTextField(
                            value = whCode,
                            onValueChange = { if (it.length <= 24) whCode = it.uppercase() },
                            label = { Text("Kode*") },
                            placeholder = { Text("GD-BRT") },
                            singleLine = true,
                            modifier = Modifier.weight(1f).testTag("warehouse_add_code")
                        )
                    }
                    OutlinedTextField(
                        value = whAddress,
                        onValueChange = { if (it.length <= 160) whAddress = it },
                        label = { Text("Alamat / Ruangan") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = whDefault, onCheckedChange = { whDefault = it })
                        Text("Jadikan gudang default saat tambah barang", style = MaterialTheme.typography.bodySmall)
                    }
                    Button(
                        onClick = {
                            if (whName.isNotBlank() && whCode.isNotBlank()) {
                                onSaveWarehouse(null, whName, whCode, whAddress, whDefault)
                                whName = ""
                                whCode = ""
                                whAddress = ""
                                whDefault = false
                            }
                        },
                        enabled = !isSubmitting && whName.isNotBlank() && whCode.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("save_warehouse_button")
                    ) {
                        Text("Simpan Gudang")
                    }

                    HorizontalDivider()
                    if (warehouses.isEmpty()) {
                        Text(
                            text = "Belum ada gudang khusus. Default aktif: Gudang Utama.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        warehouses.forEach { wh ->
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
                                            text = "${wh.name} (${wh.code})" + if (wh.defaultLocation) " • Default" else "",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        if (wh.address.isNotBlank()) {
                                            Text(wh.address, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    if (isAdmin) {
                                        IconButton(onClick = { onDeleteWarehouse(wh) }) {
                                            Icon(Icons.Outlined.Delete, contentDescription = "Hapus gudang", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    if (transfers.isEmpty()) {
                        Text(
                            text = "Belum ada riwayat transfer antar-gudang.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        transfers.forEach { tr ->
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(tr.inkLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text("${tr.qtyBottles} unit", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                                    }
                                    Text(
                                        text = "${tr.fromWarehouse} ➔ ${tr.toWarehouse}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (tr.serialNumbers.isNotBlank()) {
                                        Text("S/N: ${tr.serialNumbers}", style = MaterialTheme.typography.labelSmall)
                                    }
                                    val timeStr = tr.createdAt?.toDate()?.let { dateFmt.format(it) } ?: "Baru saja"
                                    Text(
                                        text = "$timeStr • ${tr.actorName}" + if (tr.notes.isNotBlank()) " • ${tr.notes}" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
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
