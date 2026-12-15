package com.example.ui.screens

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.TableRows
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.Place
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Warehouse
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.model.ExpiryStatus
import com.example.data.model.FirestoreSyncStatus
import com.example.data.model.GridColumn
import com.example.data.model.InkCalculator
import com.example.data.model.InkCartridge
import com.example.data.model.InkColorType
import com.example.data.model.InventorySortField
import com.example.data.model.InventoryViewMode
import com.example.data.model.PrintCoveragePreset
import com.example.data.model.PrinterBottleneckSummary
import com.example.data.model.StockStatus
import com.example.data.model.UndoableStockTransaction
import com.example.data.model.UserRole
import com.example.data.model.WarehouseLocation
import com.example.ui.components.ColorDropletBadge
import com.example.ui.components.InkCartridgeCard
import com.example.ui.components.InventoryDataGrid
import com.example.ui.components.formatNumberId
import com.example.ui.theme.OrangeBright
import com.example.ui.theme.OrangeDeep
import com.example.ui.theme.OrangePrimary
import com.example.ui.theme.StatusEmpty
import com.example.ui.theme.StatusEmptyBg
import com.example.ui.theme.StatusLow
import com.example.ui.theme.StatusLowBg
import com.example.ui.viewmodel.InventoryControlsState
import com.example.ui.viewmodel.UiState
import kotlin.math.roundToInt

@Composable
fun InventoryScreen(
    inksState: UiState<List<InkCartridge>>,
    controls: InventoryControlsState,
    syncStatus: FirestoreSyncStatus,
    isOnline: Boolean,
    effectiveRole: UserRole,
    hasNotificationPermission: Boolean,
    warehouses: List<WarehouseLocation> = emptyList(),
    lastUndoable: UndoableStockTransaction? = null,
    recycleBinCount: Int = 0,
    activeLoanCount: Int = 0,
    badStockQuarantineCount: Int = 0,
    searchFocusRequester: FocusRequester = remember { FocusRequester() },
    onRequestNotificationPermission: () -> Unit,
    onCoverageChange: (Int) -> Unit,
    onSearchChange: (String) -> Unit,
    onStatusFilterToggle: (StockStatus) -> Unit,
    onColorFilterToggle: (InkColorType) -> Unit,
    onDivisionFilterToggle: (String) -> Unit,
    onRackFilterToggle: (String) -> Unit,
    onWarehouseFilterToggle: (String) -> Unit = {},
    onViewModeChange: (InventoryViewMode) -> Unit,
    onToggleSort: (InventorySortField) -> Unit,
    onToggleGridColumn: (GridColumn) -> Unit,
    onOpenSheetSyncClick: () -> Unit,
    onOpenCatalogClick: () -> Unit,
    onOpenRestockPlannerClick: () -> Unit,
    onOpenBarcodeScanner: () -> Unit,
    onOpenStockOpname: () -> Unit,
    onOpenVoiceCommand: () -> Unit = {},
    onOpenInvoiceOcr: () -> Unit = {},
    onOpenWarehouseTransfer: () -> Unit = {},
    onOpenLoans: () -> Unit = {},
    onOpenBundles: () -> Unit = {},
    onOpenBadStock: () -> Unit = {},
    onOpenRecycleBin: () -> Unit = {},
    onUndoLastTransaction: () -> Unit = {},
    onAddInkClick: () -> Unit,
    onEditInkClick: (InkCartridge) -> Unit,
    onAdjustStock: (InkCartridge, Int) -> Unit,
    onReplaceBottle: (InkCartridge) -> Unit,
    onQuickPrint: (InkCartridge) -> Unit,
    onCalibrateTankLevel: (InkCartridge) -> Unit,
    onReportDamaged: (InkCartridge) -> Unit,
    onPrintSingleLabel: (InkCartridge) -> Unit,
    onRequestStockOut: (InkCartridge) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val canViewCost = effectiveRole == UserRole.ADMIN

    when (inksState) {
        UiState.Loading -> {
            Box(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator()
                    Text(
                        text = "Menyinkronkan stok tinta secara real-time...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        is UiState.Error -> {
            Box(
                modifier = modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = "Gagal Memuat Inventaris",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Text(
                            text = inksState.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }
        }

        is UiState.Success -> {
            val allInks = inksState.data
            if (allInks.isEmpty()) {
                EmptyInventoryState(
                    onAddInkClick = onAddInkClick,
                    onOpenSheetSyncClick = onOpenSheetSyncClick,
                    onOpenCatalogClick = onOpenCatalogClick,
                    modifier = modifier
                )
            } else {
                val divisions = remember(allInks) {
                    allInks.mapNotNull { ink ->
                        ink.division.trim().takeIf { it.isNotEmpty() && it != "-" }
                    }.distinct().sorted()
                }
                val rackLocations = remember(allInks) {
                    allInks.mapNotNull { ink ->
                        ink.rackLocation.trim().takeIf { it.isNotEmpty() }
                    }.distinct().sorted()
                }
                val warehouseNames = remember(allInks, warehouses) {
                    (warehouses.map { it.name.trim() } + allInks.map { it.effectiveWarehouse() })
                        .filter { it.isNotEmpty() }
                        .distinct()
                        .sorted()
                }

                val filteredInks = remember(allInks, controls) {
                    val q = controls.searchQuery.trim()
                    val filtered = allInks.filter { ink ->
                        val matchesQuery = q.isEmpty() ||
                            ink.brand.contains(q, ignoreCase = true) ||
                            ink.printerModel.contains(q, ignoreCase = true) ||
                            ink.inkCode.contains(q, ignoreCase = true) ||
                            ink.division.contains(q, ignoreCase = true) ||
                            ink.barcodeSku.contains(q, ignoreCase = true) ||
                            ink.effectiveSku().contains(q, ignoreCase = true) ||
                            ink.rackLocation.contains(q, ignoreCase = true) ||
                            ink.batchCode.contains(q, ignoreCase = true) ||
                            ink.effectiveWarehouse().contains(q, ignoreCase = true) ||
                            ink.parsedSerialNumbers().any { it.contains(q, ignoreCase = true) }
                        val matchesStatus = controls.selectedStatus == null ||
                            InkCalculator.stockStatus(ink) == controls.selectedStatus
                        val matchesColor = controls.selectedColor == null ||
                            ink.resolvedColor == controls.selectedColor
                        val matchesDivision = controls.selectedDivision == null ||
                            ink.division.equals(controls.selectedDivision, ignoreCase = true)
                        val matchesRack = controls.selectedRack == null ||
                            ink.rackLocation.equals(controls.selectedRack, ignoreCase = true)
                        val matchesWarehouse = controls.selectedWarehouse == null ||
                            ink.effectiveWarehouse().equals(controls.selectedWarehouse, ignoreCase = true)
                        matchesQuery && matchesStatus && matchesColor && matchesDivision && matchesRack && matchesWarehouse
                    }
                    val comparator: Comparator<InkCartridge> = when (controls.sortField) {
                        InventorySortField.PRINTER -> compareBy<InkCartridge> { it.printerModel.lowercase() }
                            .thenBy { it.inkCode.lowercase() }
                        InventorySortField.INK_CODE -> compareBy<InkCartridge> { it.effectiveSku().lowercase() }
                        InventorySortField.RACK -> compareBy<InkCartridge> { it.rackLocation.lowercase() }
                            .thenBy { it.printerModel.lowercase() }
                        InventorySortField.STOCK -> compareBy<InkCartridge> { it.stockBottles }
                        InventorySortField.EST_PAGES -> compareBy<InkCartridge> {
                            InkCalculator.totalEstimatedPages(it, controls.coveragePercent)
                        }
                        InventorySortField.STATUS -> compareBy<InkCartridge> {
                            InkCalculator.stockStatus(it).ordinal
                        }
                        InventorySortField.FEFO -> compareBy<InkCartridge> {
                            if (it.expiryDateMillis > 0L) it.expiryDateMillis else Long.MAX_VALUE
                        }.thenBy { it.printerModel.lowercase() }
                    }
                    if (controls.sortAscending) {
                        filtered.sortedWith(comparator)
                    } else {
                        filtered.sortedWith(comparator.reversed())
                    }
                }

                val printerSummaries = remember(allInks, controls.coveragePercent) {
                    InkCalculator.analyzePrinters(allInks, controls.coveragePercent)
                }

                val emptyCount = remember(allInks) {
                    allInks.count { InkCalculator.stockStatus(it) == StockStatus.HABIS }
                }
                val lowCount = remember(allInks) {
                    allInks.count { InkCalculator.stockStatus(it) == StockStatus.MENIPIS }
                }
                val expiryAlertCount = remember(allInks) {
                    allInks.count {
                        val st = InkCalculator.expiryStatus(it)
                        st == ExpiryStatus.EXPIRED || st == ExpiryStatus.NEAR_EXPIRY
                    }
                }

                BoxWithConstraints(modifier = modifier.fillMaxSize()) {
                    val isWideScreen = maxWidth >= 840.dp
                    val activeViewMode = controls.viewModeOverride
                        ?: if (isWideScreen) InventoryViewMode.TABLE else InventoryViewMode.CARDS
                    val columns = if (maxWidth >= 680.dp) 2 else 1
                    val chunkedInks = remember(filteredInks, columns) {
                        filteredInks.chunked(columns)
                    }

                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 12.dp,
                            bottom = 96.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        if (!isOnline || syncStatus.hasPendingWrites || syncStatus.isFromCache) {
                            item(key = "offline_sync_banner") {
                                OfflineSyncStatusBanner(
                                    isOnline = isOnline,
                                    syncStatus = syncStatus
                                )
                            }
                        }

                        if (emptyCount > 0 || lowCount > 0) {
                            item(key = "low_stock_alert_banner") {
                                LowStockAlertBanner(
                                    emptyCount = emptyCount,
                                    lowCount = lowCount,
                                    hasNotificationPermission = hasNotificationPermission,
                                    onRequestNotificationPermission = onRequestNotificationPermission,
                                    onOpenRestockPlanner = onOpenRestockPlannerClick
                                )
                            }
                        }

                        if (lastUndoable != null) {
                            item(key = "quick_undo_banner") {
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("quick_undo_banner")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Undo,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "Mutasi terakhir: ${lastUndoable.inkLabel} (${lastUndoable.summary})",
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        TextButton(
                                            onClick = onUndoLastTransaction,
                                            modifier = Modifier.testTag("banner_undo_button")
                                        ) {
                                            Text("Urungkan", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }

                        item(key = "hero_summary") {
                            LiveSummaryHeroCard(
                                inks = allInks,
                                coveragePercent = controls.coveragePercent,
                                onCoverageChange = onCoverageChange,
                                onOpenRestockPlannerClick = onOpenRestockPlannerClick
                            )
                        }

                        if (printerSummaries.isNotEmpty()) {
                            item(key = "printer_bottlenecks") {
                                PrinterBottleneckStrip(
                                    summaries = printerSummaries,
                                    coveragePercent = controls.coveragePercent,
                                    activeSearchQuery = controls.searchQuery,
                                    onPrinterSelected = { model ->
                                        val next = if (controls.searchQuery.equals(model, ignoreCase = true)) {
                                            ""
                                        } else {
                                            model
                                        }
                                        onSearchChange(next)
                                    }
                                )
                            }
                        }

                        item(key = "search_and_filters") {
                            SearchAndFilterSection(
                                searchQuery = controls.searchQuery,
                                searchFocusRequester = searchFocusRequester,
                                divisions = divisions,
                                rackLocations = rackLocations,
                                warehouseNames = warehouseNames,
                                selectedStatus = controls.selectedStatus,
                                selectedColor = controls.selectedColor,
                                selectedDivision = controls.selectedDivision,
                                selectedRack = controls.selectedRack,
                                selectedWarehouse = controls.selectedWarehouse,
                                activeViewMode = activeViewMode,
                                sortField = controls.sortField,
                                expiryAlertCount = expiryAlertCount,
                                recycleBinCount = recycleBinCount,
                                activeLoanCount = activeLoanCount,
                                badStockQuarantineCount = badStockQuarantineCount,
                                onSearchChange = onSearchChange,
                                onStatusFilterToggle = onStatusFilterToggle,
                                onColorFilterToggle = onColorFilterToggle,
                                onDivisionFilterToggle = onDivisionFilterToggle,
                                onRackFilterToggle = onRackFilterToggle,
                                onWarehouseFilterToggle = onWarehouseFilterToggle,
                                onViewModeChange = onViewModeChange,
                                onToggleFefoSort = { onToggleSort(InventorySortField.FEFO) },
                                onOpenBarcodeScanner = onOpenBarcodeScanner,
                                onOpenStockOpname = onOpenStockOpname,
                                onOpenVoiceCommand = onOpenVoiceCommand,
                                onOpenInvoiceOcr = onOpenInvoiceOcr,
                                onOpenWarehouseTransfer = onOpenWarehouseTransfer,
                                onOpenLoans = onOpenLoans,
                                onOpenBundles = onOpenBundles,
                                onOpenBadStock = onOpenBadStock,
                                onOpenRecycleBin = onOpenRecycleBin
                            )
                        }

                        if (filteredInks.isEmpty()) {
                            item(key = "no_filter_matches") {
                                Surface(
                                    shape = MaterialTheme.shapes.large,
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(24.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "Tidak ada tinta yang cocok",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = "Coba ubah kata kunci SKU/pencarian atau filter status/warna/rak/divisi.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        } else if (activeViewMode == InventoryViewMode.TABLE) {
                            item(key = "desktop_data_grid") {
                                InventoryDataGrid(
                                    inks = filteredInks,
                                    coveragePercent = controls.coveragePercent,
                                    canViewCost = canViewCost,
                                    sortField = controls.sortField,
                                    sortAscending = controls.sortAscending,
                                    hiddenColumns = controls.hiddenColumns,
                                    onToggleSort = onToggleSort,
                                    onToggleColumn = onToggleGridColumn,
                                    onRowClick = onEditInkClick,
                                    onIncrementStock = { onAdjustStock(it, +1) },
                                    onDecrementStock = { onAdjustStock(it, -1) },
                                    onReportDamaged = onReportDamaged,
                                    onQuickPrint = onQuickPrint,
                                    onPrintLabel = onPrintSingleLabel,
                                    onRequestStockOut = onRequestStockOut
                                )
                            }
                        } else {
                            items(
                                items = chunkedInks,
                                key = { row -> row.joinToString("_") { it.id } }
                            ) { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    rowItems.forEach { ink ->
                                        InkCartridgeCard(
                                            ink = ink,
                                            coveragePercent = controls.coveragePercent,
                                            canViewCost = canViewCost,
                                            onCardClick = { onEditInkClick(ink) },
                                            onDecrementStock = { onAdjustStock(ink, -1) },
                                            onIncrementStock = { onAdjustStock(ink, +1) },
                                            onReplaceBottle = { onReplaceBottle(ink) },
                                            onQuickPrint = { onQuickPrint(ink) },
                                            onCalibrateTankLevel = { onCalibrateTankLevel(ink) },
                                            onReportDamaged = { onReportDamaged(ink) },
                                            onPrintLabel = { onPrintSingleLabel(ink) },
                                            onIncrementPack = if (InkCalculator.hasPackConversion(ink)) {
                                                { onAdjustStock(ink, ink.unitsPerPack.toInt().coerceAtLeast(1)) }
                                            } else null,
                                            onRequestStockOut = { onRequestStockOut(ink) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (columns == 2 && rowItems.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }

                        item(key = "home_creator_watermark") {
                            HomeCreatorWatermark(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp, bottom = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OfflineSyncStatusBanner(
    isOnline: Boolean,
    syncStatus: FirestoreSyncStatus
) {
    val isOffline = !isOnline
    val bgColor = if (isOffline) StatusLowBg else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
    val fgColor = if (isOffline) StatusLow else MaterialTheme.colorScheme.onPrimaryContainer
    val text = when {
        isOffline && syncStatus.hasPendingWrites ->
            "Mode Offline • Perubahan tersimpan lokal dan akan otomatis terunggah saat koneksi stabil."
        isOffline ->
            "Mode Offline • Menampilkan data cache perangkat. Pencatatan tetap tersimpan aman."
        syncStatus.hasPendingWrites ->
            "Mengunggah antrean data offline ke cloud..."
        else ->
            "Menampilkan data cache lokal..."
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = bgColor,
        border = BorderStroke(1.dp, fgColor.copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("offline_sync_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = if (isOffline) Icons.Outlined.CloudOff else Icons.Default.Sync,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = text,
                style = MaterialTheme.typography.labelMedium,
                color = fgColor,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun LowStockAlertBanner(
    emptyCount: Int,
    lowCount: Int,
    hasNotificationPermission: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onOpenRestockPlanner: () -> Unit
) {
    val isUrgent = emptyCount > 0
    val bg = if (isUrgent) StatusEmptyBg else StatusLowBg
    val fg = if (isUrgent) StatusEmpty else StatusLow
    val summary = when {
        emptyCount > 0 && lowCount > 0 -> "$emptyCount tinta HABIS & $lowCount MENIPIS"
        emptyCount > 0 -> "$emptyCount tinta HABIS — segera lakukan pengadaan!"
        else -> "$lowCount tinta MENIPIS mendekati batas minimum"
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("low_stock_alert_banner")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.WarningAmber,
                contentDescription = "Peringatan stok menipis",
                tint = fg,
                modifier = Modifier.size(20.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Peringatan Stok Minimum",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = fg
                )
                Text(
                    text = summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = fg
                )
            }
            if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                IconButton(
                    onClick = onRequestNotificationPermission,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Default.NotificationsActive,
                        contentDescription = "Aktifkan notifikasi stok menipis",
                        tint = fg
                    )
                }
            }
            TextButton(onClick = onOpenRestockPlanner) {
                Text("Pengadaan", color = fg, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun LiveSummaryHeroCard(
    inks: List<InkCartridge>,
    coveragePercent: Int,
    onCoverageChange: (Int) -> Unit,
    onOpenRestockPlannerClick: () -> Unit
) {
    var showCustomSlider by remember { mutableStateOf(false) }

    val totalPages = remember(inks, coveragePercent) {
        inks.sumOf { InkCalculator.totalEstimatedPages(it, coveragePercent) }
    }
    val totalBottles = remember(inks) {
        inks.sumOf { it.stockBottles.coerceAtLeast(0L) }
    }
    val alertCount = remember(inks) {
        inks.count { InkCalculator.stockStatus(it) != StockStatus.TERSEDIA }
    }

    Surface(
        shape = MaterialTheme.shapes.large,
        color = OrangePrimary,
        contentColor = Color.White,
        shadowElevation = 3.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
            ) {
                Box(Modifier.weight(1f).fillMaxSize().background(Color.White.copy(alpha = 0.92f)))
                Box(Modifier.weight(1f).fillMaxSize().background(Color(0xFFFFEDD5)))
                Box(Modifier.weight(1f).fillMaxSize().background(Color(0xFFFED7AA)))
                Box(Modifier.weight(1f).fillMaxSize().background(Color.White.copy(alpha = 0.85f)))
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            colors = listOf(OrangeBright, OrangePrimary, Color(0xFFC2410C))
                        )
                    )
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "ESTIMASI TOTAL HALAMAN (REAL-TIME)",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFFFEDD5)
                        )
                        Text(
                            text = "${formatNumberId(totalPages)} hal",
                            style = MaterialTheme.typography.displaySmall,
                            color = Color.White
                        )
                        Text(
                            text = "Pada cakupan cetak $coveragePercent% • ${inks.size} jenis tinta",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                    }

                    IconButton(
                        onClick = { showCustomSlider = !showCustomSlider },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("toggle_custom_coverage_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = "Atur cakupan tinta kustom",
                            tint = Color.White
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HeroMetricPill(
                        label = "Stok Cadangan",
                        value = "${formatNumberId(totalBottles)} btl",
                        accent = Color.White,
                        modifier = Modifier.weight(1f)
                    )
                    HeroMetricPill(
                        label = "Perlu Perhatian",
                        value = if (alertCount == 0) "Semua Aman" else "$alertCount Belanja →",
                        accent = if (alertCount == 0) Color(0xFFECFDF5) else Color(0xFFFEF3C7),
                        onClick = onOpenRestockPlannerClick,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hero_restock_planner_pill")
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PrintCoveragePreset.entries.forEach { preset ->
                            val selected = coveragePercent == preset.percent
                            FilterChip(
                                selected = selected,
                                onClick = { onCoverageChange(preset.percent) },
                                label = { Text(preset.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = Color.White.copy(alpha = 0.16f),
                                    labelColor = Color.White,
                                    selectedContainerColor = Color.White,
                                    selectedLabelColor = OrangeDeep
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = selected,
                                    borderColor = Color.White.copy(alpha = 0.35f)
                                ),
                                modifier = Modifier.testTag("coverage_preset_${preset.percent}")
                            )
                        }
                    }

                    AnimatedVisibility(visible = showCustomSlider) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Cakupan Tinta Kustom",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.9f)
                                )
                                Text(
                                    text = "$coveragePercent%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White
                                )
                            }
                            Slider(
                                value = coveragePercent.toFloat(),
                                onValueChange = { onCoverageChange(it.roundToInt()) },
                                valueRange = 1f..80f,
                                colors = SliderDefaults.colors(
                                    thumbColor = Color.White,
                                    activeTrackColor = Color.White,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.35f)
                                ),
                                modifier = Modifier.testTag("custom_coverage_slider")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroMetricPill(
    label: String,
    value: String,
    accent: Color,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        onClick = onClick ?: {},
        enabled = onClick != null,
        shape = MaterialTheme.shapes.medium,
        color = Color.White.copy(alpha = 0.14f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.8f)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PrinterBottleneckStrip(
    summaries: List<PrinterBottleneckSummary>,
    coveragePercent: Int,
    activeSearchQuery: String,
    onPrinterSelected: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Print,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "Kesiapan per Printer (${coveragePercent}% cakupan)",
                style = MaterialTheme.typography.titleSmall
            )
        }
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(summaries, key = { it.printerModel }) { summary ->
                val limitColor = summary.limitingInk.resolvedColor
                val status = InkCalculator.stockStatus(summary.limitingInk)
                val isSelected = activeSearchQuery.equals(summary.printerModel, ignoreCase = true)
                Surface(
                    onClick = { onPrinterSelected(summary.printerModel) },
                    shape = MaterialTheme.shapes.medium,
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f) else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier.testTag("printer_summary_${summary.printerModel}")
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ColorDropletBadge(colorType = limitColor, size = 34.dp)
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = summary.printerModel,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Batas warna ${limitColor.displayName}: ~${formatNumberId(summary.maxBalancedPages)} hal",
                                style = MaterialTheme.typography.bodySmall,
                                color = when (status) {
                                    StockStatus.HABIS -> StatusEmpty
                                    StockStatus.MENIPIS -> StatusLow
                                    StockStatus.TERSEDIA -> MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                        if (status != StockStatus.TERSEDIA) {
                            Icon(
                                imageVector = Icons.Outlined.WarningAmber,
                                contentDescription = "Perhatian stok",
                                tint = if (status == StockStatus.HABIS) StatusEmpty else StatusLow,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchAndFilterSection(
    searchQuery: String,
    searchFocusRequester: FocusRequester,
    divisions: List<String>,
    rackLocations: List<String>,
    warehouseNames: List<String>,
    selectedStatus: StockStatus?,
    selectedColor: InkColorType?,
    selectedDivision: String?,
    selectedRack: String?,
    selectedWarehouse: String?,
    activeViewMode: InventoryViewMode,
    sortField: InventorySortField,
    expiryAlertCount: Int,
    recycleBinCount: Int,
    activeLoanCount: Int,
    badStockQuarantineCount: Int,
    onSearchChange: (String) -> Unit,
    onStatusFilterToggle: (StockStatus) -> Unit,
    onColorFilterToggle: (InkColorType) -> Unit,
    onDivisionFilterToggle: (String) -> Unit,
    onRackFilterToggle: (String) -> Unit,
    onWarehouseFilterToggle: (String) -> Unit,
    onViewModeChange: (InventoryViewMode) -> Unit,
    onToggleFefoSort: () -> Unit,
    onOpenBarcodeScanner: () -> Unit,
    onOpenStockOpname: () -> Unit,
    onOpenVoiceCommand: () -> Unit,
    onOpenInvoiceOcr: () -> Unit,
    onOpenWarehouseTransfer: () -> Unit,
    onOpenLoans: () -> Unit,
    onOpenBundles: () -> Unit,
    onOpenBadStock: () -> Unit,
    onOpenRecycleBin: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("Cari SKU, barcode, S/N, gudang, printer, batch, atau rak...") },
            leadingIcon = {
                Icon(imageVector = Icons.Default.Search, contentDescription = "Cari")
            },
            trailingIcon = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(imageVector = Icons.Default.Close, contentDescription = "Hapus pencarian")
                        }
                    }
                    IconButton(
                        onClick = onOpenVoiceCommand,
                        modifier = Modifier.testTag("open_voice_command_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Mic,
                            contentDescription = "Pencarian atau input stok dengan suara",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(onClick = onOpenBarcodeScanner) {
                        Icon(
                            imageVector = Icons.Default.QrCodeScanner,
                            contentDescription = "Pindai barcode",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            },
            singleLine = true,
            shape = MaterialTheme.shapes.medium,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface
            ),
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(searchFocusRequester)
                .testTag("search_ink_input")
        )

        // Device workflow toolbar: Card / Data Grid toggle + FEFO Sort + Scan + Nota OCR + Opname
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = activeViewMode == InventoryViewMode.CARDS,
                onClick = { onViewModeChange(InventoryViewMode.CARDS) },
                leadingIcon = { Icon(Icons.Default.ViewAgenda, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("Kartu") },
                modifier = Modifier.testTag("view_mode_cards_chip")
            )
            FilterChip(
                selected = activeViewMode == InventoryViewMode.TABLE,
                onClick = { onViewModeChange(InventoryViewMode.TABLE) },
                leadingIcon = { Icon(Icons.Default.TableRows, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = { Text("Tabel Grid") },
                modifier = Modifier.testTag("view_mode_table_chip")
            )
            FilterChip(
                selected = sortField == InventorySortField.FEFO,
                onClick = onToggleFefoSort,
                leadingIcon = { Icon(Icons.Outlined.Event, contentDescription = null, modifier = Modifier.size(16.dp)) },
                label = {
                    Text(if (expiryAlertCount > 0) "FEFO ($expiryAlertCount)" else "Urut FEFO")
                },
                modifier = Modifier.testTag("sort_fefo_chip")
            )
            OutlinedButton(
                onClick = onOpenBarcodeScanner,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(Icons.Default.QrCodeScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("Pindai", style = MaterialTheme.typography.labelMedium)
            }
            OutlinedButton(
                onClick = onOpenInvoiceOcr,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("open_invoice_ocr_button")
            ) {
                Icon(Icons.Default.DocumentScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("Scan Nota", style = MaterialTheme.typography.labelMedium)
            }
            OutlinedButton(
                onClick = onOpenStockOpname,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(Icons.AutoMirrored.Filled.FactCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(5.dp))
                Text("Opname", style = MaterialTheme.typography.labelMedium)
            }
        }

        // Warehouse & Advanced Operations strip (#24, #26, #27, #32, #33)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onOpenWarehouseTransfer,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("open_warehouse_transfer_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.CompareArrows, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Transfer Gudang", style = MaterialTheme.typography.labelMedium)
            }
            OutlinedButton(
                onClick = onOpenLoans,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("open_loans_button")
            ) {
                Icon(Icons.Outlined.Handshake, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (activeLoanCount > 0) "Pinjam ($activeLoanCount)" else "Peminjaman", style = MaterialTheme.typography.labelMedium)
            }
            OutlinedButton(
                onClick = onOpenBundles,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("open_bundles_button")
            ) {
                Icon(Icons.Default.Inventory, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text("Paket Kit", style = MaterialTheme.typography.labelMedium)
            }
            OutlinedButton(
                onClick = onOpenBadStock,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("open_bad_stock_button")
            ) {
                Icon(Icons.Default.ReportProblem, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (badStockQuarantineCount > 0) "Retur ($badStockQuarantineCount)" else "Retur/Rusak", style = MaterialTheme.typography.labelMedium)
            }
            OutlinedButton(
                onClick = onOpenRecycleBin,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("open_recycle_bin_button")
            ) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(4.dp))
                Text(if (recycleBinCount > 0) "Sampah ($recycleBinCount)" else "Recycle Bin", style = MaterialTheme.typography.labelMedium)
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            StockStatus.entries.forEach { status ->
                FilterChip(
                    selected = selectedStatus == status,
                    onClick = { onStatusFilterToggle(status) },
                    label = { Text(status.label) },
                    modifier = Modifier.testTag("filter_status_${status.name}")
                )
            }
            listOf(
                InkColorType.BLACK,
                InkColorType.CYAN,
                InkColorType.MAGENTA,
                InkColorType.YELLOW
            ).forEach { color ->
                FilterChip(
                    selected = selectedColor == color,
                    onClick = { onColorFilterToggle(color) },
                    leadingIcon = { ColorDropletBadge(colorType = color, size = 18.dp) },
                    label = { Text(color.shortCode) },
                    modifier = Modifier.testTag("filter_color_${color.name}")
                )
            }
        }

        if (warehouseNames.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                warehouseNames.forEach { wh ->
                    FilterChip(
                        selected = selectedWarehouse == wh,
                        onClick = { onWarehouseFilterToggle(wh) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Warehouse,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(wh) },
                        modifier = Modifier.testTag("filter_warehouse_$wh")
                    )
                }
            }
        }

        if (rackLocations.isNotEmpty() || divisions.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                rackLocations.forEach { rack ->
                    FilterChip(
                        selected = selectedRack == rack,
                        onClick = { onRackFilterToggle(rack) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Place,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(rack) },
                        modifier = Modifier.testTag("filter_rack_$rack")
                    )
                }
                divisions.forEach { div ->
                    FilterChip(
                        selected = selectedDivision == div,
                        onClick = { onDivisionFilterToggle(div) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Business,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(div) },
                        modifier = Modifier.testTag("filter_division_$div")
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyInventoryState(
    onAddInkClick: () -> Unit,
    onOpenSheetSyncClick: () -> Unit,
    onOpenCatalogClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Surface(
                shape = MaterialTheme.shapes.large,
                tonalElevation = 1.dp
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_empty_ink_shelf),
                    contentDescription = "Rak inventaris tinta masih kosong",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp)
                )
            }
            Text(
                text = "Belum Ada Daftar Tinta",
                style = MaterialTheme.typography.headlineSmall
            )
            Text(
                text = "Tambahkan tinta manual, pilih dari Katalog Lengkap Epson, atau tarik data dari Google Sheet LIXIL / file CSV untuk memantau stok secara real-time.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(
                onClick = onOpenCatalogClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .minimumInteractiveComponentSize()
                    .testTag("empty_open_catalog_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Outlined.MenuBook,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Buka Katalog Lengkap Epson (180+ Printer)")
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenSheetSyncClick,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("empty_sync_sheet_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.CloudDownload,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Impor Sheet / CSV")
                }
                Button(
                    onClick = onAddInkClick,
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("empty_add_ink_button")
                ) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Tambah Tinta")
                }
            }

            HomeCreatorWatermark(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp)
            )
        }
    }
}

@Composable
private fun HomeCreatorWatermark(
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.testTag("home_creator_watermark"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = stringResource(id = R.string.home_creator_watermark),
            style = MaterialTheme.typography.labelMedium.copy(
                fontStyle = FontStyle.Italic,
                fontWeight = FontWeight.Medium,
                letterSpacing = 0.6.sp
            ),
            color = OrangeDeep.copy(alpha = 0.42f),
            textAlign = TextAlign.Center
        )
    }
}
