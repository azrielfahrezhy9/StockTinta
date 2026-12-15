package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.DeleteOutline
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.InkCalculator
import com.example.data.model.InkCartridge
import com.example.data.model.PurchaseOrder
import com.example.data.model.PurchaseOrderItem
import com.example.data.model.PurchaseOrderStatus
import com.example.data.model.RestockPrediction
import com.example.data.model.StockStatus
import com.example.data.model.Supplier
import com.example.data.model.UserRole
import com.example.ui.theme.StatusAvailable
import com.example.ui.theme.StatusAvailableBg
import com.example.ui.theme.StatusEmpty
import com.example.ui.theme.StatusEmptyBg
import com.example.ui.theme.StatusLow
import com.example.ui.theme.StatusLowBg
import com.example.util.PdfAndPrintHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SupplierAndPoSheet(
    inks: List<InkCartridge>,
    predictions: List<RestockPrediction>,
    suppliers: List<Supplier>,
    purchaseOrders: List<PurchaseOrder>,
    effectiveRole: UserRole,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSaveSupplier: (
        existingId: String?,
        name: String,
        contactPerson: String,
        phone: String,
        email: String,
        address: String,
        leadTimeDays: Long,
        notes: String
    ) -> Unit,
    onDeleteSupplier: (Supplier) -> Unit,
    onCreatePurchaseOrder: (
        supplier: Supplier?,
        supplierNameFallback: String,
        items: List<PurchaseOrderItem>,
        notes: String
    ) -> Unit,
    onUpdatePoStatus: (PurchaseOrder, PurchaseOrderStatus) -> Unit,
    onReceivePo: (PurchaseOrder) -> Unit,
    onDeletePo: (PurchaseOrder) -> Unit,
    onPrintPoPdf: (PurchaseOrder) -> Unit,
    onSharePoText: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedTab by remember { mutableIntStateOf(0) }
    val isAdmin = effectiveRole == UserRole.ADMIN

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Default.LocalShipping, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text("Supplier & Purchase Order (PO)", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "Kelola kontak pemasok & buat draf pesanan otomatis untuk stok menipis.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Purchase Order (${purchaseOrders.size})") },
                    modifier = Modifier.testTag("tab_purchase_orders")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Supplier (${suppliers.size})") },
                    modifier = Modifier.testTag("tab_suppliers")
                )
            }

            if (selectedTab == 0) {
                PurchaseOrderTabContent(
                    inks = inks,
                    predictions = predictions,
                    suppliers = suppliers,
                    purchaseOrders = purchaseOrders,
                    isAdmin = isAdmin,
                    isSubmitting = isSubmitting,
                    onCreatePurchaseOrder = onCreatePurchaseOrder,
                    onUpdatePoStatus = onUpdatePoStatus,
                    onReceivePo = onReceivePo,
                    onDeletePo = onDeletePo,
                    onPrintPoPdf = onPrintPoPdf,
                    onSharePoText = onSharePoText
                )
            } else {
                SupplierTabContent(
                    suppliers = suppliers,
                    isAdmin = isAdmin,
                    isSubmitting = isSubmitting,
                    onSaveSupplier = onSaveSupplier,
                    onDeleteSupplier = onDeleteSupplier
                )
            }
        }
    }
}

@Composable
private fun PurchaseOrderTabContent(
    inks: List<InkCartridge>,
    predictions: List<RestockPrediction>,
    suppliers: List<Supplier>,
    purchaseOrders: List<PurchaseOrder>,
    isAdmin: Boolean,
    isSubmitting: Boolean,
    onCreatePurchaseOrder: (Supplier?, String, List<PurchaseOrderItem>, String) -> Unit,
    onUpdatePoStatus: (PurchaseOrder, PurchaseOrderStatus) -> Unit,
    onReceivePo: (PurchaseOrder) -> Unit,
    onDeletePo: (PurchaseOrder) -> Unit,
    onPrintPoPdf: (PurchaseOrder) -> Unit,
    onSharePoText: (String) -> Unit
) {
    var selectedSupplierId by remember(suppliers) { mutableStateOf(suppliers.firstOrNull()?.id.orEmpty()) }
    var customSupplierName by remember { mutableStateOf("Vendor Resmi Epson LIXIL") }
    var poNotes by remember { mutableStateOf("Pengadaan rutin stok tinta printer kantor") }

    val draftSuggestionItems = remember(inks, predictions) {
        if (predictions.isNotEmpty()) {
            predictions.map { pred ->
                PurchaseOrderItem(
                    inkId = pred.ink.id,
                    inkLabel = "${pred.ink.brand} ${pred.ink.inkCode} (${pred.ink.resolvedColor.shortCode}) • ${pred.ink.printerModel}",
                    qtyBottles = pred.suggestedReorderBottles.toLong().coerceAtLeast(1L),
                    unitPriceIdr = pred.ink.unitPriceIdr,
                    rackLocation = pred.ink.rackLocation
                )
            }
        } else {
            inks.filter { InkCalculator.stockStatus(it) != StockStatus.TERSEDIA }.map { ink ->
                val targetQty = (ink.lowStockThreshold - ink.stockBottles + 2L).coerceAtLeast(2L)
                PurchaseOrderItem(
                    inkId = ink.id,
                    inkLabel = "${ink.brand} ${ink.inkCode} (${ink.resolvedColor.shortCode}) • ${ink.printerModel}",
                    qtyBottles = targetQty,
                    unitPriceIdr = ink.unitPriceIdr,
                    rackLocation = ink.rackLocation
                )
            }
        }
    }

    val selectedSupplier = suppliers.firstOrNull { it.id == selectedSupplierId }

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 420.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "po_auto_draft_card") {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Buat Draf PO Otomatis (${draftSuggestionItems.size} item menipis/prediksi)",
                        style = MaterialTheme.typography.labelLarge
                    )
                    if (suppliers.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            suppliers.forEach { sup ->
                                FilterChip(
                                    selected = selectedSupplierId == sup.id,
                                    onClick = { selectedSupplierId = sup.id },
                                    label = { Text(sup.name) }
                                )
                            }
                            FilterChip(
                                selected = selectedSupplierId.isBlank(),
                                onClick = { selectedSupplierId = "" },
                                label = { Text("Input Manual") }
                            )
                        }
                    }
                    if (selectedSupplier == null) {
                        OutlinedTextField(
                            value = customSupplierName,
                            onValueChange = { if (it.length <= 80) customSupplierName = it },
                            label = { Text("Nama Supplier") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    OutlinedTextField(
                        value = poNotes,
                        onValueChange = { if (it.length <= 160) poNotes = it },
                        label = { Text("Catatan PO") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onCreatePurchaseOrder(
                                selectedSupplier,
                                customSupplierName.trim().ifBlank { "Supplier Umum" },
                                draftSuggestionItems,
                                poNotes.trim()
                            )
                        },
                        enabled = !isSubmitting && draftSuggestionItems.isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("create_po_draft_button")
                    ) {
                        Icon(Icons.Default.AddShoppingCart, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (draftSuggestionItems.isEmpty()) "Semua Stok Aman (Tidak Perlu PO)"
                            else "Simpan Draf PO (${draftSuggestionItems.sumOf { it.qtyBottles }} unit)"
                        )
                    }
                }
            }
        }

        if (purchaseOrders.isEmpty()) {
            item(key = "po_empty") {
                Text(
                    text = "Belum ada Purchase Order. Buat draf PO otomatis di atas saat ada stok menipis.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
        } else {
            items(purchaseOrders, key = { it.id }) { po ->
                val st = po.resolvedStatus
                val (bg, fg) = when (st) {
                    PurchaseOrderStatus.DRAFT -> StatusLowBg to StatusLow
                    PurchaseOrderStatus.ORDERED -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
                    PurchaseOrderStatus.PARTIAL_RECEIVED -> MaterialTheme.colorScheme.tertiaryContainer to MaterialTheme.colorScheme.tertiary
                    PurchaseOrderStatus.RECEIVED -> StatusAvailableBg to StatusAvailable
                    PurchaseOrderStatus.CANCELLED -> StatusEmptyBg to StatusEmpty
                }
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(po.poNumber, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${po.supplierName} • ${po.totalBottles} unit",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(shape = RoundedCornerShape(99), color = bg) {
                                Text(
                                    text = st.label,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = fg,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        if (isAdmin && po.totalEstimatedCostIdr > 0L) {
                            Text(
                                text = "Estimasi Total: ${PdfAndPrintHelper.formatRupiah(po.totalEstimatedCostIdr)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = StatusAvailable
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onPrintPoPdf(po) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("PDF")
                            }
                            OutlinedButton(
                                onClick = {
                                    val shareBody = buildString {
                                        appendLine("*${po.poNumber}* — ${po.supplierName}")
                                        appendLine("Status: ${st.label}")
                                        po.parsedItems().forEach { item ->
                                            appendLine("- ${item.inkLabel} x ${item.qtyBottles} unit")
                                        }
                                        if (po.notes.isNotBlank()) appendLine("Catatan: ${po.notes}")
                                    }.trim()
                                    onSharePoText(shareBody)
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Kirim WA")
                            }
                            if (st == PurchaseOrderStatus.DRAFT) {
                                OutlinedButton(
                                    onClick = { onUpdatePoStatus(po, PurchaseOrderStatus.ORDERED) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Text("Tandai Dipesan")
                                }
                            }
                            if (st == PurchaseOrderStatus.DRAFT || st == PurchaseOrderStatus.ORDERED) {
                                Button(
                                    onClick = { onReceivePo(po) },
                                    enabled = !isSubmitting,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("receive_po_${po.id}")
                                ) {
                                    Icon(Icons.Default.Inventory, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Terima (+Stok)")
                                }
                            }
                            if (isAdmin) {
                                IconButton(
                                    onClick = { onDeletePo(po) },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus PO", tint = StatusEmpty)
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
private fun SupplierTabContent(
    suppliers: List<Supplier>,
    isAdmin: Boolean,
    isSubmitting: Boolean,
    onSaveSupplier: (String?, String, String, String, String, String, Long, String) -> Unit,
    onDeleteSupplier: (Supplier) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var contact by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var leadDaysText by remember { mutableStateOf("3") }
    var notes by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 420.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "add_supplier_form") {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Tambah Supplier / Pemasok Baru", style = MaterialTheme.typography.labelLarge)
                    OutlinedTextField(
                        value = name,
                        onValueChange = { if (it.length <= 80) name = it },
                        label = { Text("Nama Perusahaan / Toko*") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("supplier_name_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = contact,
                            onValueChange = { if (it.length <= 60) contact = it },
                            label = { Text("PIC / Kontak") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { if (it.length <= 30) phone = it },
                            label = { Text("No. WA / Telp") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = email,
                            onValueChange = { if (it.length <= 80) email = it },
                            label = { Text("Email") },
                            singleLine = true,
                            modifier = Modifier.weight(1.4f)
                        )
                        OutlinedTextField(
                            value = leadDaysText,
                            onValueChange = { leadDaysText = it.filter(Char::isDigit).take(3) },
                            label = { Text("Lead (Hr)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(0.7f)
                        )
                    }
                    Button(
                        onClick = {
                            onSaveSupplier(
                                null,
                                name.trim(),
                                contact.trim(),
                                phone.trim(),
                                email.trim(),
                                "",
                                leadDaysText.toLongOrNull() ?: 3L,
                                notes.trim()
                            )
                            name = ""
                            contact = ""
                            phone = ""
                            email = ""
                            notes = ""
                        },
                        enabled = !isSubmitting && name.trim().isNotEmpty(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("save_supplier_button")
                    ) {
                        Text("Simpan Data Supplier")
                    }
                }
            }
        }

        if (suppliers.isEmpty()) {
            item(key = "supplier_empty") {
                Text(
                    text = "Belum ada data supplier. Tambahkan vendor utama untuk mempercepat pembuatan PO.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            }
        } else {
            items(suppliers, key = { it.id }) { sup ->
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
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(sup.name, style = MaterialTheme.typography.titleSmall)
                            val detail = listOfNotNull(
                                sup.contactPerson.takeIf { it.isNotBlank() },
                                sup.phone.takeIf { it.isNotBlank() },
                                "Lead ${sup.leadTimeDays} hr"
                            ).joinToString(" • ")
                            Text(
                                text = detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (sup.email.isNotBlank()) {
                                Text(sup.email, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        if (isAdmin) {
                            IconButton(
                                onClick = { onDeleteSupplier(sup) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Hapus supplier", tint = StatusEmpty)
                            }
                        }
                    }
                }
            }
        }
    }
}
