package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.outlined.ViewColumn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.model.ExpiryStatus
import com.example.data.model.GridColumn
import com.example.data.model.InkCalculator
import com.example.data.model.InkCartridge
import com.example.data.model.InventorySortField
import com.example.ui.theme.StatusEmpty
import com.example.ui.theme.StatusLow
import com.example.util.PdfAndPrintHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InventoryDataGrid(
    inks: List<InkCartridge>,
    coveragePercent: Int,
    canViewCost: Boolean,
    sortField: InventorySortField,
    sortAscending: Boolean,
    hiddenColumns: Set<GridColumn>,
    onToggleSort: (InventorySortField) -> Unit,
    onToggleColumn: (GridColumn) -> Unit,
    onRowClick: (InkCartridge) -> Unit,
    onIncrementStock: (InkCartridge) -> Unit,
    onDecrementStock: (InkCartridge) -> Unit,
    onReportDamaged: (InkCartridge) -> Unit,
    onQuickPrint: (InkCartridge) -> Unit,
    onPrintLabel: (InkCartridge) -> Unit,
    onRequestStockOut: (InkCartridge) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var showColumnConfig by remember { mutableStateOf(false) }
    var multiPrinterFilter by remember { mutableStateOf("") }
    var multiRackFilter by remember { mutableStateOf("") }

    val gridFilteredInks = remember(inks, multiPrinterFilter, multiRackFilter) {
        val pQ = multiPrinterFilter.trim().lowercase()
        val rQ = multiRackFilter.trim().lowercase()
        if (pQ.isEmpty() && rQ.isEmpty()) {
            inks
        } else {
            inks.filter { ink ->
                (pQ.isEmpty() || ink.printerModel.lowercase().contains(pQ) || ink.inkCode.lowercase().contains(pQ)) &&
                    (rQ.isEmpty() || ink.rackLocation.lowercase().contains(rQ) || ink.division.lowercase().contains(rQ))
            }
        }
    }

    val availableColumns = remember(canViewCost) {
        if (canViewCost) GridColumn.entries else GridColumn.entries.filter { it != GridColumn.COST }
    }
    val visibleColumns = remember(availableColumns, hiddenColumns) {
        availableColumns.filterNot { it in hiddenColumns }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Multi-column quick filter + column visibility toggle
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = multiPrinterFilter,
                        onValueChange = { multiPrinterFilter = it },
                        label = { Text("Filter Printer / Kode") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("grid_filter_printer")
                    )
                    OutlinedTextField(
                        value = multiRackFilter,
                        onValueChange = { multiRackFilter = it },
                        label = { Text("Filter Rak / Divisi") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("grid_filter_rack")
                    )
                    FilterChip(
                        selected = showColumnConfig,
                        onClick = { showColumnConfig = !showColumnConfig },
                        leadingIcon = {
                            Icon(Icons.Outlined.ViewColumn, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text("Kolom") },
                        modifier = Modifier.testTag("grid_toggle_columns_chip")
                    )
                }

                if (showColumnConfig) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        availableColumns.forEach { col ->
                            val isVisible = col !in hiddenColumns
                            FilterChip(
                                selected = isVisible,
                                onClick = { onToggleColumn(col) },
                                label = { Text(col.label, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            }
        }

        // Dense horizontally scrollable Data Grid
        val horizontalScroll = rememberScrollState()
        Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(horizontalScroll)
            ) {
                // Header Row
                Row(
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f))
                        .padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (GridColumn.SKU in visibleColumns) {
                        SortableHeaderCell("SKU", InventorySortField.INK_CODE, sortField, sortAscending, 118.dp, onToggleSort)
                    }
                    if (GridColumn.PRINTER in visibleColumns) {
                        SortableHeaderCell("Printer", InventorySortField.PRINTER, sortField, sortAscending, 155.dp, onToggleSort)
                    }
                    if (GridColumn.INK in visibleColumns) {
                        HeaderLabelCell("Tinta & Warna", 140.dp)
                    }
                    if (GridColumn.WAREHOUSE in visibleColumns) {
                        HeaderLabelCell("Gudang", 118.dp)
                    }
                    if (GridColumn.RACK in visibleColumns) {
                        SortableHeaderCell("Lokasi Rak", InventorySortField.RACK, sortField, sortAscending, 145.dp, onToggleSort)
                    }
                    if (GridColumn.DIVISION in visibleColumns) {
                        HeaderLabelCell("Divisi", 105.dp)
                    }
                    if (GridColumn.STOCK in visibleColumns) {
                        SortableHeaderCell("Stok", InventorySortField.STOCK, sortField, sortAscending, 86.dp, onToggleSort)
                    }
                    if (GridColumn.MULTI_UNIT in visibleColumns) {
                        HeaderLabelCell("Konversi", 118.dp)
                    }
                    if (GridColumn.SERIAL_NUMBERS in visibleColumns) {
                        HeaderLabelCell("Nomor Seri", 112.dp)
                    }
                    if (GridColumn.TANK in visibleColumns) {
                        HeaderLabelCell("Tangki", 68.dp)
                    }
                    if (GridColumn.PAGES in visibleColumns) {
                        SortableHeaderCell("Est. Hal", InventorySortField.EST_PAGES, sortField, sortAscending, 92.dp, onToggleSort)
                    }
                    if (GridColumn.BATCH_EXP in visibleColumns) {
                        SortableHeaderCell("Batch & Exp", InventorySortField.FEFO, sortField, sortAscending, 138.dp, onToggleSort)
                    }
                    if (GridColumn.STATUS in visibleColumns) {
                        SortableHeaderCell("Status", InventorySortField.STATUS, sortField, sortAscending, 96.dp, onToggleSort)
                    }
                    if (GridColumn.COST in visibleColumns && canViewCost) {
                        HeaderLabelCell("Harga Modal", 112.dp)
                    }
                    HeaderLabelCell("Aksi Cepat", 244.dp)
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                if (gridFilteredInks.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Tidak ada baris yang cocok dengan filter tabel.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    gridFilteredInks.forEachIndexed { index, ink ->
                        val status = InkCalculator.stockStatus(ink)
                        val estPages = InkCalculator.totalEstimatedPages(ink, coveragePercent)
                        val rowBg = if (index % 2 == 1) {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f)
                        } else {
                            MaterialTheme.colorScheme.surface
                        }

                        Row(
                            modifier = Modifier
                                .background(rowBg)
                                .clickable { onRowClick(ink) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("grid_row_${ink.id}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (GridColumn.SKU in visibleColumns) {
                                GridTextCell(ink.effectiveSku(), 118.dp, bold = true)
                            }
                            if (GridColumn.PRINTER in visibleColumns) {
                                GridTextCell(ink.printerModel, 155.dp)
                            }
                            if (GridColumn.INK in visibleColumns) {
                                Row(
                                    modifier = Modifier.width(140.dp).padding(end = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    InkPhotoOrDropletThumb(ink = ink, size = 26.dp)
                                    Text(
                                        text = "${ink.brand} ${ink.inkCode} (${ink.resolvedColor.shortCode})",
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (GridColumn.WAREHOUSE in visibleColumns) {
                                GridTextCell(ink.effectiveWarehouse(), 118.dp)
                            }
                            if (GridColumn.RACK in visibleColumns) {
                                GridTextCell(ink.rackLocation.ifBlank { "-" }, 145.dp)
                            }
                            if (GridColumn.DIVISION in visibleColumns) {
                                GridTextCell(ink.division.ifBlank { "-" }, 105.dp)
                            }
                            if (GridColumn.STOCK in visibleColumns) {
                                GridTextCell("${ink.stockBottles} ${InkCalculator.effectiveBaseUnit(ink).take(3).lowercase()}", 86.dp, bold = true)
                            }
                            if (GridColumn.MULTI_UNIT in visibleColumns) {
                                GridTextCell(InkCalculator.formatMultiUnitStock(ink, compact = true), 118.dp)
                            }
                            if (GridColumn.SERIAL_NUMBERS in visibleColumns) {
                                val sns = ink.parsedSerialNumbers()
                                val snDisplay = if (sns.isEmpty()) "-" else "${sns.size} S/N (${sns.first()})"
                                GridTextCell(snDisplay, 112.dp)
                            }
                            if (GridColumn.TANK in visibleColumns) {
                                GridTextCell("${ink.currentLevelPercent}%", 68.dp)
                            }
                            if (GridColumn.PAGES in visibleColumns) {
                                GridTextCell(formatNumberId(estPages), 92.dp)
                            }
                            if (GridColumn.BATCH_EXP in visibleColumns) {
                                val expStatus = InkCalculator.expiryStatus(ink)
                                val expDateStr = if (ink.expiryDateMillis > 0L) {
                                    SimpleDateFormat("dd/MM/yy", Locale.US).format(Date(ink.expiryDateMillis))
                                } else "-"
                                val batchExpText = listOfNotNull(
                                    ink.batchCode.takeIf { it.isNotBlank() },
                                    expDateStr.takeIf { it != "-" }
                                ).joinToString(" • ").ifBlank { "-" }
                                Text(
                                    text = batchExpText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = when (expStatus) {
                                        ExpiryStatus.EXPIRED -> StatusEmpty
                                        ExpiryStatus.NEAR_EXPIRY -> StatusLow
                                        else -> MaterialTheme.colorScheme.onSurface
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.width(138.dp).padding(end = 6.dp)
                                )
                            }
                            if (GridColumn.STATUS in visibleColumns) {
                                Box(modifier = Modifier.width(96.dp)) {
                                    StockStatusChip(status = status)
                                }
                            }
                            if (GridColumn.COST in visibleColumns && canViewCost) {
                                val costStr = if (ink.unitPriceIdr > 0L) {
                                    PdfAndPrintHelper.formatRupiah(ink.unitPriceIdr)
                                } else {
                                    "-"
                                }
                                GridTextCell(costStr, 112.dp)
                            }

                            // Inline quick action buttons
                            Row(
                                modifier = Modifier.width(244.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                IconButton(
                                    onClick = { onDecrementStock(ink) },
                                    enabled = ink.stockBottles > 0L,
                                    modifier = Modifier.minimumInteractiveComponentSize().size(38.dp)
                                ) {
                                    Icon(Icons.Default.Remove, contentDescription = "Kurangi stok", modifier = Modifier.size(16.dp))
                                }
                                IconButton(
                                    onClick = { onIncrementStock(ink) },
                                    modifier = Modifier.minimumInteractiveComponentSize().size(38.dp)
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Tambah stok", modifier = Modifier.size(16.dp))
                                }
                                IconButton(
                                    onClick = { onRequestStockOut(ink) },
                                    enabled = ink.stockBottles > 0L,
                                    modifier = Modifier.minimumInteractiveComponentSize().size(38.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.Send,
                                        contentDescription = "Ajukan pengeluaran barang",
                                        tint = if (ink.stockBottles > 0L) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onReportDamaged(ink) },
                                    enabled = ink.stockBottles > 0L,
                                    modifier = Modifier.minimumInteractiveComponentSize().size(38.dp)
                                ) {
                                    Icon(
                                        Icons.Default.ReportProblem,
                                        contentDescription = "Catat barang rusak",
                                        tint = if (ink.stockBottles > 0L) StatusEmpty else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onQuickPrint(ink) },
                                    enabled = estPages > 0L,
                                    modifier = Modifier.minimumInteractiveComponentSize().size(38.dp)
                                ) {
                                    Icon(Icons.Default.Print, contentDescription = "Catat cetak", modifier = Modifier.size(16.dp))
                                }
                                IconButton(
                                    onClick = { onPrintLabel(ink) },
                                    modifier = Modifier.minimumInteractiveComponentSize().size(38.dp)
                                ) {
                                    Icon(Icons.Default.QrCode2, contentDescription = "Cetak label QR", modifier = Modifier.size(16.dp))
                                }
                                IconButton(
                                    onClick = { onRowClick(ink) },
                                    modifier = Modifier.minimumInteractiveComponentSize().size(38.dp)
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = "Edit tinta", modifier = Modifier.size(16.dp))
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                    }
                }
            }
        }
    }
}

@Composable
private fun SortableHeaderCell(
    title: String,
    field: InventorySortField,
    activeField: InventorySortField,
    ascending: Boolean,
    width: Dp,
    onToggleSort: (InventorySortField) -> Unit
) {
    val isActive = field == activeField
    Row(
        modifier = Modifier
            .width(width)
            .clickable { onToggleSort(field) }
            .padding(end = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
            color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (isActive) {
            Icon(
                imageVector = if (ascending) Icons.Default.ArrowUpward else Icons.Default.ArrowDownward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun HeaderLabelCell(title: String, width: Dp) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onPrimaryContainer,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .width(width)
            .padding(end = 6.dp)
    )
}

@Composable
private fun GridTextCell(
    text: String,
    width: Dp,
    bold: Boolean = false
) {
    Text(
        text = text,
        style = if (bold) {
            MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
        } else {
            MaterialTheme.typography.bodySmall
        },
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .width(width)
            .padding(end = 6.dp)
    )
}
