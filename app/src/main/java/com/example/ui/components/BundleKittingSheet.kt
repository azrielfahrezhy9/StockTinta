package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.Button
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.BundleComponentItem
import com.example.data.model.InkCartridge
import com.example.data.model.ProductBundle
import com.example.ui.theme.StatusAvailable
import com.example.ui.theme.StatusAvailableBg
import com.example.ui.theme.StatusEmpty
import com.example.ui.theme.StatusEmptyBg

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BundleKittingSheet(
    inks: List<InkCartridge>,
    bundles: List<ProductBundle>,
    isAdmin: Boolean,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSaveBundle: (existingId: String?, name: String, bundleSku: String, components: List<BundleComponentItem>, notes: String) -> Unit,
    onDeleteBundle: (ProductBundle) -> Unit,
    onIssueBundle: (ProductBundle, kitCount: Int) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activeTab by remember { mutableIntStateOf(0) }
    val inkById = remember(inks) { inks.associateBy { it.id } }

    var kitCount by remember { mutableIntStateOf(1) }

    // Create bundle state
    var bundleName by remember { mutableStateOf("") }
    var bundleSku by remember { mutableStateOf("") }
    var bundleNotes by remember { mutableStateOf("") }
    val selectedQtyMap = remember { mutableStateMapOf<String, Int>() }
    var formError by remember { mutableStateOf<String?>(null) }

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
                Icon(Icons.Default.Inventory, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Bundling / Paket Barang (Kitting)", style = MaterialTheme.typography.headlineSmall)
            }

            PrimaryTabRow(selectedTabIndex = activeTab) {
                Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("Daftar Paket (${bundles.size})") })
                Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("Buat Paket Baru") })
            }

            if (activeTab == 0) {
                if (bundles.isEmpty()) {
                    Text(
                        text = "Belum ada template paket. Buat paket (misal: Set CMYK Epson 003) di tab 'Buat Paket Baru' untuk potong stok multi-item sekaligus.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Jumlah Paket Dikeluarkan:", style = MaterialTheme.typography.labelLarge)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { if (kitCount > 1) kitCount-- },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.Remove, contentDescription = "Kurangi jumlah paket")
                            }
                            Text("${kitCount}x", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            IconButton(
                                onClick = { if (kitCount < 50) kitCount++ },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Tambah jumlah paket")
                            }
                        }
                    }

                    bundles.forEach { bundle ->
                        val components = bundle.parsedComponents()
                        val canIssueAll = components.isNotEmpty() && components.all { comp ->
                            val stock = inkById[comp.inkId]?.stockBottles ?: 0L
                            stock >= (comp.qtyBottles * kitCount)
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
                                        Text(bundle.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        if (bundle.bundleSku.isNotBlank()) {
                                            Text("SKU: ${bundle.bundleSku}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        }
                                    }
                                    Surface(
                                        shape = MaterialTheme.shapes.small,
                                        color = if (canIssueAll) StatusAvailableBg else StatusEmptyBg
                                    ) {
                                        Text(
                                            text = if (canIssueAll) "Siap" else "Stok Kurang",
                                            color = if (canIssueAll) StatusAvailable else StatusEmpty,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                components.forEach { comp ->
                                    val available = inkById[comp.inkId]?.stockBottles ?: 0L
                                    val needed = comp.qtyBottles * kitCount
                                    Text(
                                        text = "• ${comp.inkLabel}: butuh $needed (sisa $available)",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (available >= needed) MaterialTheme.colorScheme.onSurface else StatusEmpty
                                    )
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (isAdmin) {
                                        IconButton(onClick = { onDeleteBundle(bundle) }) {
                                            Icon(Icons.Outlined.Delete, contentDescription = "Hapus paket", tint = MaterialTheme.colorScheme.error)
                                        }
                                    } else {
                                        Spacer(Modifier.width(1.dp))
                                    }
                                    Button(
                                        onClick = { onIssueBundle(bundle, kitCount) },
                                        enabled = !isSubmitting && canIssueAll,
                                        modifier = Modifier.minimumInteractiveComponentSize().testTag("issue_bundle_${bundle.id}")
                                    ) {
                                        Text("Keluarkan ${kitCount}x Paket")
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                OutlinedTextField(
                    value = bundleName,
                    onValueChange = { if (it.length <= 80) bundleName = it },
                    label = { Text("Nama Paket / Kit*") },
                    placeholder = { Text("Misal: Paket Lengkap CMYK Epson 003") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("bundle_name_input")
                )
                OutlinedTextField(
                    value = bundleSku,
                    onValueChange = { if (it.length <= 60) bundleSku = it },
                    label = { Text("Kode SKU Paket (Opsional)") },
                    placeholder = { Text("KIT-EPS-003") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Pilih Komponen Barang & Qty per Paket:", style = MaterialTheme.typography.labelLarge)
                if (inks.isEmpty()) {
                    Text("Tambahkan barang ke inventaris terlebih dahulu.", style = MaterialTheme.typography.bodySmall)
                } else {
                    inks.forEach { ink ->
                        val qty = selectedQtyMap[ink.id] ?: 0
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            FilterChip(
                                selected = qty > 0,
                                onClick = {
                                    if (qty > 0) selectedQtyMap.remove(ink.id)
                                    else selectedQtyMap[ink.id] = 1
                                },
                                label = {
                                    Text("${ink.brand} ${ink.inkCode} (${ink.resolvedColor.shortCode})")
                                },
                                modifier = Modifier.weight(1f)
                            )
                            if (qty > 0) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(onClick = {
                                        if (qty <= 1) selectedQtyMap.remove(ink.id) else selectedQtyMap[ink.id] = qty - 1
                                    }) {
                                        Icon(Icons.Default.Remove, contentDescription = "Kurangi")
                                    }
                                    Text("$qty", fontWeight = FontWeight.Bold)
                                    IconButton(onClick = { selectedQtyMap[ink.id] = qty + 1 }) {
                                        Icon(Icons.Default.Add, contentDescription = "Tambah")
                                    }
                                }
                            }
                        }
                    }
                }

                // Quick preset button for same-printer CMYK
                val printerGroups = remember(inks) {
                    inks.groupBy { it.printerModel }.filterValues { it.size >= 2 }.keys.toList()
                }
                if (printerGroups.isNotEmpty()) {
                    Text("Isi Cepat Set Warna Printer:", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        printerGroups.forEach { model ->
                            OutlinedButton(
                                onClick = {
                                    selectedQtyMap.clear()
                                    inks.filter { it.printerModel == model }.forEach { selectedQtyMap[it.id] = 1 }
                                    if (bundleName.isBlank()) bundleName = "Set Tinta $model"
                                }
                            ) {
                                Text("Set $model")
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = bundleNotes,
                    onValueChange = { if (it.length <= 200) bundleNotes = it },
                    label = { Text("Catatan Paket") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (formError != null) {
                    Text(formError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }

                HorizontalDivider()

                Button(
                    onClick = {
                        val comps = selectedQtyMap.entries.mapNotNull { (id, qty) ->
                            val ink = inkById[id] ?: return@mapNotNull null
                            BundleComponentItem(
                                inkId = ink.id,
                                inkLabel = "${ink.brand} ${ink.inkCode} (${ink.resolvedColor.shortCode})",
                                qtyBottles = qty.toLong().coerceIn(1L, 100L)
                            )
                        }
                        when {
                            bundleName.isBlank() -> formError = "Nama paket wajib diisi."
                            comps.isEmpty() -> formError = "Pilih minimal 1 barang komponen."
                            else -> {
                                formError = null
                                onSaveBundle(null, bundleName.trim(), bundleSku.trim(), comps, bundleNotes.trim())
                                bundleName = ""
                                bundleSku = ""
                                bundleNotes = ""
                                selectedQtyMap.clear()
                                activeTab = 0
                            }
                        }
                    },
                    enabled = !isSubmitting,
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("save_bundle_button")
                ) {
                    Text("Simpan Template Paket")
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
