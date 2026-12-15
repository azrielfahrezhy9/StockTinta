package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.AssignmentReturn
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AssignmentTurnedIn
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.InkCalculator
import com.example.data.model.InkCartridge
import com.example.data.model.PrintActionType
import com.example.data.model.PrintJobLog
import com.example.data.model.ShiftProfile
import com.example.data.model.StockStatus
import com.example.data.model.UserRole
import com.example.data.model.WorkspaceMember
import com.example.ui.components.InventoryReportFormatter
import com.example.ui.components.formatNumberId
import com.example.ui.theme.OrangeBright
import com.example.ui.theme.OrangePrimary
import com.example.ui.theme.StatusAvailable
import com.example.ui.theme.StatusAvailableBg
import com.example.ui.theme.StatusEmpty
import com.example.ui.theme.StatusLow
import com.example.ui.theme.StatusLowBg
import com.example.ui.viewmodel.UiState
import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun HistoryAndAccountScreen(
    userEmail: String?,
    userDisplayName: String?,
    accountRole: UserRole,
    effectiveRole: UserRole,
    isBootstrappedAdmin: Boolean,
    previewAsStaff: Boolean,
    workspaceMembers: List<WorkspaceMember>,
    inksState: UiState<List<InkCartridge>>,
    coveragePercent: Int,
    logsState: UiState<List<PrintJobLog>>,
    pendingApprovalCount: Int = 0,
    activeShiftOperator: ShiftProfile? = null,
    recycleBinCount: Int = 0,
    activeLoanCount: Int = 0,
    badStockCount: Int = 0,
    onTogglePreviewStaff: () -> Unit,
    onUpsertMember: (uid: String, email: String, name: String, role: UserRole) -> Unit,
    onRemoveMember: (uid: String) -> Unit,
    onCopyCsv: (String) -> Unit,
    onShareCsv: (String) -> Unit,
    onShareWhatsAppSummary: (String) -> Unit,
    onPrintPdfReport: () -> Unit,
    onPrintMonthlyReport: () -> Unit = {},
    onPrintBarcodeLabels: () -> Unit,
    onOpenHandoverSignatureDialog: () -> Unit,
    onOpenApprovals: () -> Unit = {},
    onOpenSupplierPo: () -> Unit = {},
    onOpenBackupDialog: () -> Unit = {},
    onOpenShiftPin: () -> Unit = {},
    onOpenAutomation: () -> Unit = {},
    onOpenWarehouseTransfer: () -> Unit = {},
    onOpenLoans: () -> Unit = {},
    onOpenBundles: () -> Unit = {},
    onOpenBadStock: () -> Unit = {},
    onOpenRecycleBin: () -> Unit = {},
    onDeleteLog: (String) -> Unit,
    onSignOutClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dateFormat = remember {
        SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.forLanguageTag("id-ID"))
    }
    val inks = (inksState as? UiState.Success)?.data.orEmpty()
    val logs = (logsState as? UiState.Success)?.data.orEmpty()
    val canViewCost = effectiveRole == UserRole.ADMIN
    val canDeleteLogs = effectiveRole == UserRole.ADMIN

    var selectedActionFilter by remember { mutableStateOf<PrintActionType?>(null) }
    var showMemberManager by remember { mutableStateOf(false) }

    val filteredLogs = remember(logs, selectedActionFilter) {
        if (selectedActionFilter == null) logs else logs.filter { it.resolvedAction == selectedActionFilter }
    }

    val totalPrintedPages = remember(logs) {
        logs.filter { it.resolvedAction == PrintActionType.PRINT }.sumOf { it.pagesCount.coerceAtLeast(0L) }
    }
    val totalRestockedBottles = remember(logs) {
        logs.filter { it.resolvedAction == PrintActionType.RESTOCK }.sumOf { it.deltaBottles.coerceAtLeast(0L) }
    }
    val totalDamagedBottles = remember(logs) {
        logs.filter { it.resolvedAction == PrintActionType.DAMAGED }.sumOf { kotlin.math.abs(it.deltaBottles) }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "account_card") {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(46.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = "Akun pengguna",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                            Column {
                                Text(
                                    text = userDisplayName?.takeIf { it.isNotBlank() } ?: "Pengguna Google",
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = userEmail?.takeIf { it.isNotBlank() } ?: "Tersinkronisasi dengan Cloud",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        OutlinedButton(
                            onClick = onSignOutClick,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("sign_out_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Keluar")
                        }
                    }
                }
            }

            item(key = "rbac_role_card") {
                val isAdminNow = effectiveRole == UserRole.ADMIN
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AdminPanelSettings,
                                    contentDescription = null,
                                    tint = if (isAdminNow) StatusAvailable else StatusLow,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column {
                                    Text(
                                        text = "Hak Akses: ${effectiveRole.label}",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = effectiveRole.badgeText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(99),
                                color = if (isAdminNow) StatusAvailableBg else StatusLowBg
                            ) {
                                Text(
                                    text = effectiveRole.label.uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = if (isAdminNow) StatusAvailable else StatusLow,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        if (accountRole == UserRole.ADMIN) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Simulasi Tampilan Staf",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    Text(
                                        text = "Uji batasan Staf (sembunyikan harga modal & tombol hapus).",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = previewAsStaff,
                                    onCheckedChange = { onTogglePreviewStaff() },
                                    modifier = Modifier.testTag("rbac_preview_staff_switch")
                                )
                            }
                        }

                        if (isBootstrappedAdmin) {
                            OutlinedButton(
                                onClick = { showMemberManager = true },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .testTag("manage_workspace_members_button")
                            ) {
                                Icon(Icons.Default.ManageAccounts, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Kelola Anggota & Peran (${workspaceMembers.size})")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onOpenApprovals,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Approval ($pendingApprovalCount)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = onOpenSupplierPo,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.LocalShipping, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Supplier & PO", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        OutlinedButton(
                            onClick = onOpenBackupDialog,
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("history_open_backup_button")
                        ) {
                            Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Auto-Backup Terjadwal & Pemulihan Database")
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onOpenShiftPin,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("history_open_shift_pin_button")
                            ) {
                                Icon(Icons.Default.Pin, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = activeShiftOperator?.let { "Shift: ${it.staffName}" } ?: "Ganti Shift (PIN)",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(
                                onClick = onOpenAutomation,
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("history_open_automation_button")
                            ) {
                                Icon(Icons.Outlined.Hub, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("WA/Telegram & API", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            item(key = "warehouse_automation_card") {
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
                        Text(
                            text = "Multi-Gudang, Peminjaman, Kitting & Pemulihan",
                            style = MaterialTheme.typography.titleSmall
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onOpenWarehouseTransfer,
                                modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.AutoMirrored.Filled.CompareArrows, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Transfer Gudang", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = onOpenLoans,
                                modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Outlined.Handshake, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Pinjam ($activeLoanCount)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onOpenBundles,
                                modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.Inventory, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Paket Kit", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = onOpenBadStock,
                                modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.ReportProblem, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Retur ($badStockCount)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = onOpenRecycleBin,
                                modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Sampah ($recycleBinCount)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                }
            }

            if (inks.isNotEmpty() || logs.isNotEmpty()) {
                item(key = "export_and_print_card") {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.TableChart,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = "Laporan, Ekspor & Cetak Printer",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    Text(
                                        text = "${inks.size} data tinta • PDF, Excel CSV, Label QR/Barcode & Bukti Serah Terima.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        onCopyCsv(InventoryReportFormatter.buildInventoryCsv(inks, coveragePercent, canViewCost))
                                    },
                                    enabled = inks.isNotEmpty(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("export_copy_csv_button")
                                ) {
                                    Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Salin CSV")
                                }
                                OutlinedButton(
                                    onClick = {
                                        onShareCsv(InventoryReportFormatter.buildExcelFriendlyCsv(inks, coveragePercent, canViewCost))
                                    },
                                    enabled = inks.isNotEmpty(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("export_share_csv_button")
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Ekspor Excel")
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = onPrintPdfReport,
                                    enabled = inks.isNotEmpty(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("print_pdf_report_button")
                                ) {
                                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Laporan PDF")
                                }
                                Button(
                                    onClick = onPrintBarcodeLabels,
                                    enabled = inks.isNotEmpty(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("print_barcode_labels_button")
                                ) {
                                    Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Label QR")
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onOpenHandoverSignatureDialog,
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("print_handover_button")
                                ) {
                                    Icon(Icons.Default.AssignmentTurnedIn, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Serah Terima (TTD)")
                                }
                                OutlinedButton(
                                    onClick = {
                                        onShareWhatsAppSummary(buildWhatsAppStockSummary(inks, coveragePercent))
                                    },
                                    enabled = inks.isNotEmpty(),
                                    modifier = Modifier
                                        .weight(1f)
                                        .minimumInteractiveComponentSize()
                                        .testTag("share_whatsapp_summary_button")
                                ) {
                                    Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Ringkasan WA")
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onPrintMonthlyReport,
                                    enabled = inks.isNotEmpty(),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .testTag("print_monthly_report_button")
                                ) {
                                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Cetak Laporan Valuasi & Rekap Bulanan (PDF)")
                                }
                            }
                        }
                    }
                }
            }

            if (logs.isNotEmpty()) {
                item(key = "activity_summary_card") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HistoryStatTile(
                            label = "Tercetak",
                            value = "${formatNumberId(totalPrintedPages)} hal",
                            accent = OrangePrimary,
                            modifier = Modifier.weight(1f)
                        )
                        HistoryStatTile(
                            label = "Barang Masuk",
                            value = "+${formatNumberId(totalRestockedBottles)} btl",
                            accent = StatusAvailable,
                            modifier = Modifier.weight(1f)
                        )
                        HistoryStatTile(
                            label = "Rusak",
                            value = "-${formatNumberId(totalDamagedBottles)} btl",
                            accent = StatusEmpty,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            item(key = "history_header") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Audit Log Mutasi Barang",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = selectedActionFilter == null,
                            onClick = { selectedActionFilter = null },
                            label = { Text("Semua") }
                        )
                        PrintActionType.entries.forEach { actionType ->
                            FilterChip(
                                selected = selectedActionFilter == actionType,
                                onClick = {
                                    selectedActionFilter = if (selectedActionFilter == actionType) null else actionType
                                },
                                label = { Text(actionType.label) }
                            )
                        }
                    }
                }
            }

            when (logsState) {
                UiState.Loading -> {
                    item(key = "logs_loading") {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }

                is UiState.Error -> {
                    item(key = "logs_error") {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.errorContainer
                        ) {
                            Text(
                                text = logsState.message,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                }

                is UiState.Success -> {
                    if (filteredLogs.isEmpty()) {
                        item(key = "logs_empty") {
                            Surface(
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(24.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "Belum ada log mutasi pada filter ini",
                                        style = MaterialTheme.typography.titleMedium
                                    )
                                    Text(
                                        text = "Setiap barang masuk, keluar, rusak, cetak, atau Stock Opname tercatat otomatis lengkap dengan waktu, jumlah, keterangan, dan nama petugas.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        items(filteredLogs, key = { it.id }) { log ->
                            val action = log.resolvedAction
                            val (icon, tint) = when (action) {
                                PrintActionType.PRINT -> Icons.Default.Print to OrangePrimary
                                PrintActionType.RESTOCK -> Icons.Default.AddBox to StatusAvailable
                                PrintActionType.REPLACE_CARTRIDGE -> Icons.Default.Autorenew to OrangeBright
                                PrintActionType.ADJUST -> Icons.Default.Tune to StatusLow
                                PrintActionType.DAMAGED -> Icons.Default.ReportProblem to StatusEmpty
                                PrintActionType.OPNAME -> Icons.AutoMirrored.Filled.FactCheck to OrangePrimary
                                PrintActionType.TRANSFER -> Icons.AutoMirrored.Filled.CompareArrows to OrangePrimary
                                PrintActionType.LOAN -> Icons.Outlined.Handshake to StatusLow
                                PrintActionType.RETURN -> Icons.AutoMirrored.Filled.AssignmentReturn to StatusAvailable
                                PrintActionType.BUNDLE -> Icons.Default.Inventory to OrangeBright
                                PrintActionType.SUPPLIER_RETURN -> Icons.Default.LocalShipping to StatusEmpty
                                PrintActionType.RESTORE -> Icons.Outlined.RestoreFromTrash to StatusAvailable
                            }
                            val ts = log.createdAt ?: Timestamp.now()

                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = tint.copy(alpha = 0.14f),
                                        modifier = Modifier.size(40.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = icon,
                                                contentDescription = null,
                                                tint = tint,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }

                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = log.inkLabel,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val detailLine = buildString {
                                            append(action.label)
                                            if (log.pagesCount > 0L) {
                                                append(" • ${formatNumberId(log.pagesCount)} hal (${log.coveragePercent}%)")
                                            }
                                            if (log.deltaBottles != 0L) {
                                                val sign = if (log.deltaBottles > 0) "+" else ""
                                                append(" • $sign${log.deltaBottles} btl")
                                            }
                                            if (log.deltaPercent != 0L && action != PrintActionType.REPLACE_CARTRIDGE) {
                                                val sign = if (log.deltaPercent > 0) "+" else ""
                                                append(" • $sign${log.deltaPercent}%")
                                            }
                                        }
                                        Text(
                                            text = detailLine,
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                            color = tint
                                        )
                                        if (log.reason.isNotBlank()) {
                                            Text(
                                                text = "Ket: ${log.reason}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        val actorLine = buildString {
                                            append(dateFormat.format(ts.toDate()))
                                            if (log.actorName.isNotBlank()) {
                                                append(" • Oleh: ${log.actorName} (${log.resolvedActorRole.label})")
                                            }
                                        }
                                        Text(
                                            text = actorLine,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    if (canDeleteLogs) {
                                        IconButton(
                                            onClick = { onDeleteLog(log.id) },
                                            modifier = Modifier
                                                .minimumInteractiveComponentSize()
                                                .testTag("delete_log_${log.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.DeleteOutline,
                                                contentDescription = "Hapus riwayat",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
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
    }

    if (showMemberManager && isBootstrappedAdmin) {
        WorkspaceMemberManagerDialog(
            members = workspaceMembers,
            onDismiss = { showMemberManager = false },
            onUpsertMember = onUpsertMember,
            onRemoveMember = onRemoveMember
        )
    }
}

@Composable
private fun WorkspaceMemberManagerDialog(
    members: List<WorkspaceMember>,
    onDismiss: () -> Unit,
    onUpsertMember: (uid: String, email: String, name: String, role: UserRole) -> Unit,
    onRemoveMember: (uid: String) -> Unit
) {
    var uidInput by remember { mutableStateOf("") }
    var emailInput by remember { mutableStateOf("") }
    var nameInput by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf(UserRole.STAFF) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kelola Hak Akses (RBAC)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Tambahkan UID pengguna Google sebagai Admin atau Staf Gudang.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = uidInput,
                    onValueChange = { uidInput = it.trim() },
                    label = { Text("Firebase UID") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = emailInput,
                    onValueChange = { emailInput = it.trim() },
                    label = { Text("Email Google") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Nama Tampilan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    UserRole.entries.forEach { role ->
                        FilterChip(
                            selected = selectedRole == role,
                            onClick = { selectedRole = role },
                            label = { Text(role.label) }
                        )
                    }
                }
                Button(
                    onClick = {
                        if (uidInput.isNotBlank() && emailInput.isNotBlank()) {
                            onUpsertMember(uidInput, emailInput, nameInput.ifBlank { emailInput }, selectedRole)
                            uidInput = ""
                            emailInput = ""
                            nameInput = ""
                        }
                    },
                    enabled = uidInput.isNotBlank() && emailInput.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Simpan Anggota")
                }

                if (members.isNotEmpty()) {
                    Text(
                        text = "Daftar Anggota Terdaftar:",
                        style = MaterialTheme.typography.labelMedium
                    )
                    members.take(5).forEach { member ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(member.email, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                                Text(
                                    text = "${member.resolvedRole.label} • ${member.id.take(10)}...",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onRemoveMember(member.id) }) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus anggota")
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup")
            }
        }
    )
}

@Composable
private fun HistoryStatTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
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

private fun buildWhatsAppStockSummary(inks: List<InkCartridge>, coveragePercent: Int): String {
    val emptyItems = inks.filter { InkCalculator.stockStatus(it) == StockStatus.HABIS }
    val lowItems = inks.filter { InkCalculator.stockStatus(it) == StockStatus.MENIPIS }
    val totalBottles = inks.sumOf { it.stockBottles.coerceAtLeast(0L) }
    val totalPages = inks.sumOf { InkCalculator.totalEstimatedPages(it, coveragePercent) }

    return buildString {
        appendLine("*Ringkasan Stok Tinta Printer - LIXIL Office*")
        appendLine("Total Item: ${inks.size} | Total Botol: $totalBottles btl | Est. Cetak: ${formatNumberId(totalPages)} hal (${coveragePercent}%)")
        if (emptyItems.isNotEmpty()) {
            appendLine()
            appendLine("🔴 *HABIS (${emptyItems.size}):*")
            emptyItems.take(8).forEach {
                val rack = it.rackLocation.takeIf { r -> r.isNotBlank() }?.let { r -> " [$r]" } ?: ""
                appendLine("- ${it.brand} ${it.inkCode} (${it.resolvedColor.shortCode}) • ${it.printerModel}$rack")
            }
        }
        if (lowItems.isNotEmpty()) {
            appendLine()
            appendLine("🟡 *MENIPIS (${lowItems.size}):*")
            lowItems.take(8).forEach {
                val rack = it.rackLocation.takeIf { r -> r.isNotBlank() }?.let { r -> " [$r]" } ?: ""
                appendLine("- ${it.brand} ${it.inkCode} (${it.resolvedColor.shortCode}) — sisa ${it.stockBottles} btl$rack")
            }
        }
        if (emptyItems.isEmpty() && lowItems.isEmpty()) {
            appendLine("✅ Semua stok tinta dalam kondisi aman.")
        }
    }.trim()
}
