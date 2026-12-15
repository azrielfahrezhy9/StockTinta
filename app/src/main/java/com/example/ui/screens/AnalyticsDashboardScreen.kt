package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Brightness4
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.ShoppingCartCheckout
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.AutoGraph
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EventBusy
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Inventory
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.InkCalculator
import com.example.data.model.InventoryAnalyticsSummary
import com.example.data.model.RestockPrediction
import com.example.data.model.UserRole
import com.example.ui.components.formatNumberId
import com.example.ui.theme.OrangePrimary
import com.example.ui.theme.StatusAvailable
import com.example.ui.theme.StatusAvailableBg
import com.example.ui.theme.StatusEmpty
import com.example.ui.theme.StatusLow
import com.example.ui.theme.StatusLowBg
import com.example.util.PdfAndPrintHelper
import com.example.util.ThemeModePreference

@Composable
fun AnalyticsDashboardScreen(
    summary: InventoryAnalyticsSummary,
    effectiveRole: UserRole,
    themeMode: ThemeModePreference,
    pendingApprovalCount: Int,
    supplierCount: Int,
    activePoCount: Int,
    warehousesCount: Int = 0,
    activeLoansCount: Int = 0,
    bundlesCount: Int = 0,
    badStockCount: Int = 0,
    recycleBinCount: Int = 0,
    onThemeChange: (ThemeModePreference) -> Unit,
    onOpenLabelGenerator: () -> Unit,
    onOpenApprovals: () -> Unit,
    onOpenSupplierPo: () -> Unit,
    onOpenBackupSettings: () -> Unit,
    onOpenWarehouseTransfer: () -> Unit = {},
    onOpenLoans: () -> Unit = {},
    onOpenBundles: () -> Unit = {},
    onOpenInvoiceOcr: () -> Unit = {},
    onOpenBadStock: () -> Unit = {},
    onOpenAutomation: () -> Unit = {},
    onOpenRecycleBin: () -> Unit = {},
    onCreateDraftPoFromPredictions: (List<RestockPrediction>) -> Unit,
    modifier: Modifier = Modifier
) {
    val canViewCost = effectiveRole == UserRole.ADMIN

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Theme Selector Card (#9)
            item(key = "theme_switcher_card") {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Brightness4,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Tampilan Tema (Terang / Gelap)",
                                style = MaterialTheme.typography.titleSmall
                            )
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ThemeModePreference.entries.forEach { mode ->
                                FilterChip(
                                    selected = themeMode == mode,
                                    onClick = { onThemeChange(mode) },
                                    label = { Text(mode.label) },
                                    modifier = Modifier.testTag("theme_chip_${mode.name}")
                                )
                            }
                        }
                    }
                }
            }

            // 2. KPI Summary Grid (#13)
            item(key = "kpi_summary_cards") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DashboardKpiCard(
                            label = "Total Nilai Aset",
                            value = if (canViewCost) {
                                PdfAndPrintHelper.formatRupiah(summary.totalAssetValueIdr)
                            } else {
                                "Khusus Admin"
                            },
                            subtitle = if (canViewCost) "${summary.totalItemTypes} SKU aktif" else "Harga modal terkunci",
                            accent = if (canViewCost) StatusAvailable else MaterialTheme.colorScheme.onSurfaceVariant,
                            locked = !canViewCost,
                            modifier = Modifier.weight(1f)
                        )
                        DashboardKpiCard(
                            label = "Total Stok & Hal",
                            value = "${formatNumberId(summary.totalBottles)} unit",
                            subtitle = "~${formatNumberId(summary.totalPagesCapacity)} hal",
                            accent = OrangePrimary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DashboardKpiCard(
                            label = "Stok Kritis",
                            value = "${summary.emptyCount} Habis / ${summary.lowStockCount} Tipis",
                            subtitle = "${summary.availableCount} item aman",
                            accent = if (summary.emptyCount > 0) StatusEmpty else StatusLow,
                            modifier = Modifier.weight(1f)
                        )
                        DashboardKpiCard(
                            label = "Batch & Exp (FEFO)",
                            value = "${summary.expiredCount} Exp / ${summary.expiringSoonCount} Dekat",
                            subtitle = "Pantau batas kedaluwarsa",
                            accent = if (summary.expiredCount > 0) StatusEmpty else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 3. Collaboration & Hardware Shortcuts (#15, #21, #22, #23)
            item(key = "workflow_shortcuts") {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Kolaborasi, Label Printer & Pencadangan",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onOpenApprovals,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("dashboard_open_approvals")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Persetujuan ($pendingApprovalCount)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = onOpenSupplierPo,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("dashboard_open_supplier_po")
                            ) {
                                Icon(Icons.Default.LocalShipping, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("PO ($activePoCount) • Sup ($supplierCount)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onOpenLabelGenerator,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("dashboard_open_label_generator")
                            ) {
                                Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Cetak Label A4/Thermal", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = onOpenBackupSettings,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("dashboard_open_backup")
                            ) {
                                Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Auto-Backup", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                        Text(
                            text = "Multi-Gudang, Kitting, OCR & Integrasi Otomasi",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onOpenWarehouseTransfer,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.AutoMirrored.Filled.CompareArrows, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Gudang ($warehousesCount)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = onOpenLoans,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Outlined.Handshake, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Pinjam ($activeLoansCount)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onOpenBundles,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.Inventory, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Paket ($bundlesCount)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = onOpenInvoiceOcr,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.DocumentScanner, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Scan Nota OCR", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onOpenBadStock,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.ReportProblem, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Retur ($badStockCount)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = onOpenAutomation,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("dashboard_open_automation")
                            ) {
                                Icon(Icons.Outlined.Hub, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("WA/Webhook", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = onOpenRecycleBin,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Sampah ($recycleBinCount)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            // 4. Stock Health Stacked Bar + Fast-Moving Chart (#13)
            item(key = "visual_charts_card") {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.Analytics, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("Kesehatan Stok & Tinta Terlaris (Fast-Moving)", style = MaterialTheme.typography.titleMedium)
                        }

                        StockHealthStackedBar(
                            available = summary.availableCount,
                            low = summary.lowStockCount,
                            empty = summary.emptyCount
                        )

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

                        if (summary.fastMovingItems.isEmpty()) {
                            Text(
                                text = "Belum ada riwayat pemakaian/cetak untuk menghitung grafik barang terlaris.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            val maxScore = summary.fastMovingItems.maxOf { it.consumedBottlesEquivalent }.coerceAtLeast(0.5)
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                summary.fastMovingItems.forEach { item ->
                                    val ratio = (item.consumedBottlesEquivalent / maxScore).toFloat().coerceIn(0.08f, 1f)
                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = "${item.ink.brand} ${item.ink.inkCode} (${item.ink.resolvedColor.shortCode}) • ${item.ink.printerModel}",
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f)
                                            )
                                            Spacer(Modifier.width(8.dp))
                                            val equivStr = String.format(java.util.Locale.US, "%.1f", item.consumedBottlesEquivalent)
                                            Text(
                                                text = "$equivStr unit • ${formatNumberId(item.printedPages)} hal",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Canvas(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(10.dp)
                                        ) {
                                            drawRoundRect(
                                                color = Color(0x33EA580C),
                                                cornerRadius = CornerRadius(8f, 8f),
                                                size = size
                                            )
                                            drawRoundRect(
                                                color = OrangePrimary,
                                                cornerRadius = CornerRadius(8f, 8f),
                                                size = Size(size.width * ratio, size.height)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. Prediksi Kebutuhan Restock (#14)
            item(key = "restock_prediction_card") {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.AutoGraph, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Column {
                                    Text("Prediksi Kebutuhan Restock", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "Saran pemesanan ulang otomatis berbasis rata-rata pemakaian.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        if (summary.restockPredictions.isEmpty()) {
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = StatusAvailableBg
                            ) {
                                Text(
                                    text = "Semua stok dalam kondisi aman untuk periode pemakaian mendatang.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StatusAvailable,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        } else {
                            summary.restockPredictions.take(8).forEach { pred ->
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${pred.ink.brand} ${pred.ink.inkCode} • ${pred.ink.printerModel}",
                                                style = MaterialTheme.typography.labelLarge,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val burnLabel = String.format(java.util.Locale.US, "%.2f/mgg", pred.avgWeeklyBottles)
                                            val daysLabel = pred.estimatedDaysRemaining?.let { "$it hari tersisa" } ?: "Stok di bawah batas"
                                            Text(
                                                text = "Sisa ${InkCalculator.formatMultiUnitStock(pred.ink)} • Pakai $burnLabel • $daysLabel",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Spacer(Modifier.width(8.dp))
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = StatusLowBg
                                        ) {
                                            Text(
                                                text = "Order +${pred.suggestedReorderBottles}",
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                color = StatusLow,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            Button(
                                onClick = { onCreateDraftPoFromPredictions(summary.restockPredictions) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("create_auto_po_from_prediction_button")
                            ) {
                                Icon(Icons.Default.ShoppingCartCheckout, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Buat Draft Purchase Order (${summary.restockPredictions.size} Item)")
                            }
                        }
                    }
                }
            }

            // 6. Barang Mengendap (Dead Stock) (#13)
            item(key = "dead_stock_card") {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.EventBusy, contentDescription = null, tint = StatusLow)
                            Column {
                                Text("Barang Mengendap (Dead Stock)", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = "Stok fisik masih ada namun belum ada pergerakan keluar dalam 30 hari.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (summary.deadStockItems.isEmpty()) {
                            Text(
                                text = "Tidak ada barang mengendap saat ini — perputaran stok sehat.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            summary.deadStockItems.take(8).forEach { deadItem ->
                                val ink = deadItem.ink
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${ink.brand} ${ink.inkCode} (${ink.printerModel})",
                                            style = MaterialTheme.typography.labelLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = ink.rackLocation.ifBlank { "Lokasi rak belum diisi" },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = InkCalculator.formatMultiUnitStock(ink),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = StatusLow
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardKpiCard(
    label: String,
    value: String,
    subtitle: String,
    accent: Color,
    locked: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = if (locked) Icons.Outlined.Lock else Icons.Outlined.TrendingUp,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = accent,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StockHealthStackedBar(
    available: Int,
    low: Int,
    empty: Int
) {
    val total = (available + low + empty).coerceAtLeast(1)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(14.dp)
        ) {
            val w = size.width
            val h = size.height
            val availW = w * (available.toFloat() / total)
            val lowW = w * (low.toFloat() / total)
            val emptyW = (w - availW - lowW).coerceAtLeast(0f)

            var x = 0f
            if (availW > 0f) {
                drawRect(color = StatusAvailable, topLeft = Offset(x, 0f), size = Size(availW, h))
                x += availW
            }
            if (lowW > 0f) {
                drawRect(color = StatusLow, topLeft = Offset(x, 0f), size = Size(lowW, h))
                x += lowW
            }
            if (emptyW > 0f) {
                drawRect(color = StatusEmpty, topLeft = Offset(x, 0f), size = Size(emptyW, h))
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Tersedia: $available", style = MaterialTheme.typography.labelSmall, color = StatusAvailable)
            Text("Menipis: $low", style = MaterialTheme.typography.labelSmall, color = StatusLow)
            Text("Habis: $empty", style = MaterialTheme.typography.labelSmall, color = StatusEmpty)
        }
    }
}
