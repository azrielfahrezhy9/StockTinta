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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.outlined.Approval
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.model.RequestStatus
import com.example.data.model.StockOutRequest
import com.example.data.model.UserRole
import com.example.ui.theme.StatusAvailable
import com.example.ui.theme.StatusAvailableBg
import com.example.ui.theme.StatusEmpty
import com.example.ui.theme.StatusEmptyBg
import com.example.ui.theme.StatusLow
import com.example.ui.theme.StatusLowBg
import java.text.SimpleDateFormat
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApprovalWorkflowSheet(
    inks: List<InkCartridge>,
    requests: List<StockOutRequest>,
    initialSelectedInk: InkCartridge?,
    effectiveRole: UserRole,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSubmitRequest: (ink: InkCartridge, qty: Long, reason: String) -> Unit,
    onApproveRequest: (StockOutRequest) -> Unit,
    onRejectRequest: (StockOutRequest) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isAdmin = effectiveRole == UserRole.ADMIN
    val dateFmt = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.forLanguageTag("id-ID")) }

    val availableInks = remember(inks) { inks.filter { it.stockBottles > 0L } }
    var selectedInkId by remember(initialSelectedInk, availableInks) {
        mutableStateOf(
            initialSelectedInk?.id ?: availableInks.firstOrNull()?.id.orEmpty()
        )
    }
    var qtyText by remember { mutableStateOf("1") }
    var reasonText by remember { mutableStateOf("") }
    var statusFilter by remember { mutableStateOf<RequestStatus?>(null) }

    val selectedInk = remember(selectedInkId, inks) { inks.firstOrNull { it.id == selectedInkId } }
    val filteredRequests = remember(requests, statusFilter) {
        if (statusFilter == null) requests else requests.filter { it.resolvedStatus == statusFilter }
    }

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
                Icon(Icons.Outlined.Approval, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text("Persetujuan Barang Keluar (Approval)", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "Permintaan staf tidak memotong stok sebelum disetujui Admin / Kepala Gudang.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // New Stock-Out Request Form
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
                    Text("Ajukan Permintaan Barang Keluar", style = MaterialTheme.typography.labelLarge)
                    if (availableInks.isEmpty()) {
                        Text(
                            text = "Belum ada barang dengan stok > 0 untuk diajukan.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            availableInks.forEach { ink ->
                                FilterChip(
                                    selected = ink.id == selectedInkId,
                                    onClick = { selectedInkId = ink.id },
                                    label = {
                                        Text("${ink.inkCode} (${ink.stockBottles} ${InkCalculator.effectiveBaseUnit(ink).take(3)})")
                                    }
                                )
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = qtyText,
                                onValueChange = { qtyText = it.filter(Char::isDigit).take(4) },
                                label = { Text("Jumlah") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier
                                    .width(96.dp)
                                    .testTag("approval_qty_input")
                            )
                            OutlinedTextField(
                                value = reasonText,
                                onValueChange = { if (it.length <= 140) reasonText = it },
                                label = { Text("Keperluan / Divisi Penerima") },
                                placeholder = { Text("Misal: Printer Finance Lt.2") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("approval_reason_input")
                            )
                        }
                        val qtyVal = qtyText.toLongOrNull() ?: 0L
                        val maxAvailable = selectedInk?.stockBottles ?: 0L
                        Button(
                            onClick = {
                                val target = selectedInk ?: return@Button
                                onSubmitRequest(
                                    target,
                                    qtyVal.coerceIn(1L, maxAvailable.coerceAtLeast(1L)),
                                    reasonText.trim().ifBlank { "Permintaan keluar gudang" }
                                )
                                reasonText = ""
                            },
                            enabled = !isSubmitting && selectedInk != null && qtyVal in 1L..maxAvailable,
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("submit_stock_request_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Kirim Permintaan Keluar")
                        }
                    }
                }
            }

            // Status Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = statusFilter == null,
                    onClick = { statusFilter = null },
                    label = { Text("Semua (${requests.size})") }
                )
                RequestStatus.entries.forEach { st ->
                    val count = requests.count { it.resolvedStatus == st }
                    FilterChip(
                        selected = statusFilter == st,
                        onClick = { statusFilter = if (statusFilter == st) null else st },
                        label = { Text("${st.label} ($count)") }
                    )
                }
            }

            // List of Requests
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (filteredRequests.isEmpty()) {
                    item {
                        Text(
                            text = "Belum ada permintaan barang keluar pada kategori ini.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 12.dp)
                        )
                    }
                } else {
                    items(filteredRequests, key = { it.id }) { req ->
                        val st = req.resolvedStatus
                        val (bg, fg) = when (st) {
                            RequestStatus.PENDING -> StatusLowBg to StatusLow
                            RequestStatus.APPROVED -> StatusAvailableBg to StatusAvailable
                            RequestStatus.REJECTED -> StatusEmptyBg to StatusEmpty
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
                                    Text(
                                        text = req.inkLabel,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Surface(shape = RoundedCornerShape(99), color = bg) {
                                        Text(
                                            text = st.label,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = fg,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "Jumlah: ${req.requestedBottles} unit • Pemohon: ${req.requesterName.ifBlank { "Staf" }}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (req.reason.isNotBlank()) {
                                    Text(
                                        text = "Keperluan: ${req.reason}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                req.createdAt?.let { ts ->
                                    Text(
                                        text = dateFmt.format(ts.toDate()),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (st == RequestStatus.PENDING) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                                    if (isAdmin) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = { onRejectRequest(req) },
                                                enabled = !isSubmitting,
                                                colors = ButtonDefaults.outlinedButtonColors(contentColor = StatusEmpty),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("reject_req_${req.id}")
                                            ) {
                                                Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Tolak")
                                            }
                                            Button(
                                                onClick = { onApproveRequest(req) },
                                                enabled = !isSubmitting,
                                                modifier = Modifier
                                                    .weight(1.3f)
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("approve_req_${req.id}")
                                            ) {
                                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Setujui (-${req.requestedBottles})")
                                            }
                                        }
                                    } else {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                Icons.Outlined.Lock,
                                                contentDescription = null,
                                                modifier = Modifier.size(14.dp),
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = "Menunggu persetujuan Admin / Kepala Gudang.",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                } else if (req.reviewedByName.isNotBlank()) {
                                    Text(
                                        text = "Diproses oleh: ${req.reviewedByName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = fg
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
