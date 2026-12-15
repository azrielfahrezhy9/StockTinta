package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.InkCalculator
import com.example.data.model.InkCartridge
import com.example.data.model.StockStatus
import com.example.ui.theme.StatusAvailable
import com.example.ui.theme.StatusAvailableBg
import kotlin.math.roundToLong

object InventoryReportFormatter {

    fun suggestedOrderQty(ink: InkCartridge): Int {
        val status = InkCalculator.stockStatus(ink)
        if (status == StockStatus.TERSEDIA) return 0
        val target = (ink.lowStockThreshold.coerceAtLeast(1L) * 2L).coerceAtLeast(2L)
        return (target - ink.stockBottles.coerceAtLeast(0L)).coerceIn(1L, 100L).toInt()
    }

    fun buildProcurementText(orders: List<Pair<InkCartridge, Int>>): String {
        val activeOrders = orders.filter { it.second > 0 }
        if (activeOrders.isEmpty()) {
            return "Semua stok tinta printer dalam kondisi aman. Tidak ada pengadaan yang diperlukan."
        }
        val totalBottles = activeOrders.sumOf { it.second }
        return buildString {
            appendLine("*Daftar Pengadaan Tinta Printer - LIXIL Office*")
            appendLine("Total: ${activeOrders.size} item ($totalBottles botol)")
            appendLine()
            activeOrders.forEachIndexed { idx, (ink, qty) ->
                val statusLabel = InkCalculator.stockStatus(ink).label.uppercase()
                val divPart = ink.division.takeIf { it.isNotBlank() && it != "-" }
                    ?.let { " | Divisi: $it" } ?: ""
                appendLine(
                    "${idx + 1}. ${ink.brand} ${ink.inkCode} (${ink.resolvedColor.displayName}, ${ink.resolvedInkType.label})" +
                        " — $qty botol [$statusLabel, sisa ${ink.stockBottles} btl, ${ink.printerModel}$divPart]"
                )
            }
        }.trim()
    }

    fun buildInventoryCsv(
        inks: List<InkCartridge>,
        coveragePercent: Int,
        includeCostPrice: Boolean = false
    ): String {
        fun escapeCsv(value: String): String {
            val clean = value.replace("\"", "\"\"")
            return if (clean.contains(',') || clean.contains('"') || clean.contains('\n')) {
                "\"$clean\""
            } else {
                clean
            }
        }
        val dateFmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        return buildString {
            val baseHeader = "SKU,Merek,Seri Printer,Kode Tinta,Warna,Jenis,Lokasi Rak,Divisi,Stok (${coveragePercent}%),Satuan Konversi,Kode Batch,Kedaluwarsa,Tangki Aktif (%),Status,Estimasi Halaman (${coveragePercent}%)"
            appendLine(if (includeCostPrice) "$baseHeader,Harga Modal (Rp)" else baseHeader)
            inks.forEach { ink ->
                val estPages = InkCalculator.totalEstimatedPages(ink, coveragePercent)
                val status = InkCalculator.stockStatus(ink).label
                val expStr = if (ink.expiryDateMillis > 0L) dateFmt.format(java.util.Date(ink.expiryDateMillis)) else "-"
                val cols = mutableListOf(
                    escapeCsv(ink.effectiveSku()),
                    escapeCsv(ink.brand),
                    escapeCsv(ink.printerModel),
                    escapeCsv(ink.inkCode),
                    escapeCsv(ink.resolvedColor.displayName),
                    escapeCsv(ink.resolvedInkType.label),
                    escapeCsv(ink.rackLocation.ifBlank { "-" }),
                    escapeCsv(ink.division.ifBlank { "-" }),
                    ink.stockBottles.toString(),
                    escapeCsv(InkCalculator.formatMultiUnitStock(ink)),
                    escapeCsv(ink.batchCode.ifBlank { "-" }),
                    escapeCsv(expStr),
                    ink.currentLevelPercent.toString(),
                    escapeCsv(status),
                    estPages.toString()
                )
                if (includeCostPrice) {
                    cols.add(ink.unitPriceIdr.toString())
                }
                appendLine(cols.joinToString(","))
            }
        }.trim()
    }

    fun buildExcelFriendlyCsv(
        inks: List<InkCartridge>,
        coveragePercent: Int,
        includeCostPrice: Boolean = false
    ): String = "\uFEFF" + buildInventoryCsv(inks, coveragePercent, includeCostPrice)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RestockPlannerSheet(
    inks: List<InkCartridge>,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onCopyReport: (String) -> Unit,
    onShareReport: (String) -> Unit,
    onConfirmRestockBatch: (List<Pair<InkCartridge, Int>>) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var includeHealthy by remember { mutableStateOf(false) }

    val quantities = remember { mutableStateMapOf<String, Int>() }
    LaunchedEffect(inks) {
        val validIds = inks.mapTo(HashSet()) { it.id }
        quantities.keys.retainAll(validIds)
        inks.forEach { ink ->
            quantities.putIfAbsent(ink.id, InventoryReportFormatter.suggestedOrderQty(ink))
        }
    }

    val visibleInks = remember(inks, includeHealthy) {
        if (includeHealthy) {
            inks.sortedBy { InkCalculator.stockStatus(it).ordinal * -1 }
        } else {
            inks.filter { InkCalculator.stockStatus(it) != StockStatus.TERSEDIA }
                .sortedBy { InkCalculator.stockStatus(it).ordinal * -1 }
        }
    }

    val selectedOrders = inks.mapNotNull { ink ->
        val qty = quantities[ink.id] ?: 0
        if (qty > 0) ink to qty else null
    }
    val totalOrderBottles = selectedOrders.sumOf { it.second }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.88f)
                .padding(horizontal = 20.dp),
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
                        imageVector = Icons.Outlined.ShoppingCart,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Daftar Belanja & Pengadaan",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "${selectedOrders.size} item dipilih • Total $totalOrderBottles botol",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !includeHealthy,
                    onClick = { includeHealthy = false },
                    label = { Text("Perlu Restock Saja") },
                    modifier = Modifier.testTag("restock_filter_alerts")
                )
                FilterChip(
                    selected = includeHealthy,
                    onClick = { includeHealthy = true },
                    label = { Text("Semua Tinta (${inks.size})") },
                    modifier = Modifier.testTag("restock_filter_all")
                )
            }

            if (visibleInks.isEmpty()) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = StatusAvailableBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = StatusAvailable,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "Semua Stok Tinta Aman",
                            style = MaterialTheme.typography.titleMedium,
                            color = StatusAvailable
                        )
                        Text(
                            text = "Tidak ada tinta yang menipis atau habis saat ini. Ketuk 'Semua Tinta' jika ingin merencanakan stok cadangan lebih awal.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f))
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(visibleInks, key = { it.id }) { ink ->
                        val qty = quantities[ink.id] ?: 0
                        val status = InkCalculator.stockStatus(ink)
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ColorDropletBadge(colorType = ink.resolvedColor, size = 34.dp)
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "${ink.brand} ${ink.inkCode} • ${ink.resolvedColor.shortCode}",
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val div = ink.division.takeIf { it.isNotBlank() && it != "-" }
                                    Text(
                                        text = buildString {
                                            append(ink.printerModel)
                                            if (div != null) append(" • $div")
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        StockStatusChip(status = status)
                                        Text(
                                            text = "Sisa ${ink.stockBottles} btl",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    IconButton(
                                        onClick = { quantities[ink.id] = (qty - 1).coerceAtLeast(0) },
                                        enabled = qty > 0,
                                        colors = IconButtonDefaults.filledTonalIconButtonColors(),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Remove,
                                            contentDescription = "Kurangi jumlah pesanan",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Text(
                                        text = "$qty",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    )
                                    IconButton(
                                        onClick = { quantities[ink.id] = (qty + 1).coerceAtMost(999) },
                                        colors = IconButtonDefaults.filledTonalIconButtonColors(),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .size(36.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = "Tambah jumlah pesanan",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onCopyReport(InventoryReportFormatter.buildProcurementText(selectedOrders))
                        },
                        enabled = selectedOrders.isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("copy_procurement_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Salin Daftar")
                    }

                    OutlinedButton(
                        onClick = {
                            onShareReport(InventoryReportFormatter.buildProcurementText(selectedOrders))
                        },
                        enabled = selectedOrders.isNotEmpty(),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("share_procurement_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Bagikan")
                    }
                }

                Button(
                    onClick = { onConfirmRestockBatch(selectedOrders) },
                    enabled = selectedOrders.isNotEmpty() && !isSubmitting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("confirm_restock_batch_button")
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Menyimpan Stok...")
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Inventory2,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Terima Barang (+$totalOrderBottles Botol ke Stok)")
                    }
                }
            }
        }
    }
}

@Composable
fun TankLevelQuickDialog(
    ink: InkCartridge,
    coveragePercent: Int,
    onDismiss: () -> Unit,
    onConfirmLevel: (Long) -> Unit
) {
    var levelSlider by remember(ink.id) {
        mutableFloatStateOf(ink.currentLevelPercent.coerceIn(0L, 100L).toFloat())
    }
    val newLevel = levelSlider.roundToLong().coerceIn(0L, 100L)
    val previewInk = ink.copy(currentLevelPercent = newLevel)
    val activePages = InkCalculator.activeTankPages(previewInk, coveragePercent)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ColorDropletBadge(colorType = ink.resolvedColor, size = 32.dp)
                Column {
                    Text(
                        text = "Kalibrasi Tangki Aktif",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "${ink.brand} ${ink.inkCode} • ${ink.printerModel}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Sisa Tinta Fisik", style = MaterialTheme.typography.labelLarge)
                    Text(
                        text = "$newLevel%",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                InkTankGaugeBar(
                    percent = newLevel,
                    swatchColor = Color(ink.resolvedColor.swatchHex)
                )

                Slider(
                    value = levelSlider,
                    onValueChange = { levelSlider = it },
                    valueRange = 0f..100f,
                    modifier = Modifier.testTag("calibrate_tank_slider")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(0, 25, 50, 75, 100).forEach { pct ->
                        AssistChip(
                            onClick = { levelSlider = pct.toFloat() },
                            label = { Text("$pct%") }
                        )
                    }
                }

                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Estimasi tangki aktif ($coveragePercent%)",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "~${formatNumberId(activePages)} hal",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmLevel(newLevel) },
                modifier = Modifier.testTag("confirm_calibrate_tank_button")
            ) {
                Text("Simpan Level")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
