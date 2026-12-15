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
import androidx.compose.material.icons.automirrored.filled.AssignmentReturn
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Handshake
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.InkCartridge
import com.example.data.model.ItemLoan
import com.example.data.model.LoanStatus
import com.example.ui.theme.StatusAvailable
import com.example.ui.theme.StatusAvailableBg
import com.example.ui.theme.StatusEmpty
import com.example.ui.theme.StatusEmptyBg
import com.example.ui.theme.StatusLow
import com.example.ui.theme.StatusLowBg
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun LoanManagementSheet(
    inks: List<InkCartridge>,
    loans: List<ItemLoan>,
    isAdmin: Boolean,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onCreateLoan: (
        ink: InkCartridge,
        borrowerName: String,
        borrowerDivision: String,
        qtyBottles: Int,
        selectedSerials: List<String>,
        dueDateMillis: Long,
        notes: String
    ) -> Unit,
    onReturnLoan: (ItemLoan) -> Unit,
    onDeleteLoan: (ItemLoan) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activeTab by remember { mutableIntStateOf(0) }
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy", Locale.forLanguageTag("id-ID")) }

    val availableInks = remember(inks) { inks.filter { it.stockBottles > 0L } }
    var selectedInkId by remember(availableInks) { mutableStateOf(availableInks.firstOrNull()?.id ?: "") }
    val selectedInk = availableInks.firstOrNull { it.id == selectedInkId }

    var borrowerName by remember { mutableStateOf("") }
    var borrowerDivision by remember { mutableStateOf("") }
    var qtyText by remember { mutableStateOf("1") }
    var dueDays by remember { mutableIntStateOf(7) }
    var selectedSerials by remember(selectedInkId) { mutableStateOf<Set<String>>(emptySet()) }
    var notes by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }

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
                Icon(Icons.Outlined.Handshake, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Peminjaman & Pengembalian", style = MaterialTheme.typography.headlineSmall)
            }

            val borrowedCount = loans.count { it.resolvedStatus == LoanStatus.BORROWED }
            PrimaryTabRow(selectedTabIndex = activeTab) {
                Tab(selected = activeTab == 0, onClick = { activeTab = 0 }, text = { Text("Aktif ($borrowedCount)") })
                Tab(selected = activeTab == 1, onClick = { activeTab = 1 }, text = { Text("Pinjam Baru") })
            }

            if (activeTab == 0) {
                if (loans.isEmpty()) {
                    Text(
                        text = "Belum ada catatan peminjaman barang.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    loans.forEach { loan ->
                        val isReturned = loan.resolvedStatus == LoanStatus.RETURNED
                        val isOverdue = loan.isOverdue()
                        val (badgeBg, badgeFg, badgeText) = when {
                            isReturned -> Triple(StatusAvailableBg, StatusAvailable, "Dikembalikan")
                            isOverdue -> Triple(StatusEmptyBg, StatusEmpty, "Terlambat")
                            else -> Triple(StatusLowBg, StatusLow, "Dipinjam")
                        }
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            border = BorderStroke(1.dp, if (isOverdue) StatusEmpty else MaterialTheme.colorScheme.outline)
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
                                        Text(loan.inkLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = "Peminjam: ${loan.borrowerName}" +
                                                if (loan.borrowerDivision.isNotBlank()) " (${loan.borrowerDivision})" else "",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                    Surface(shape = MaterialTheme.shapes.small, color = badgeBg) {
                                        Text(
                                            text = badgeText,
                                            color = badgeFg,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Jumlah: ${loan.qtyBottles} unit", style = MaterialTheme.typography.labelMedium)
                                    if (loan.dueDateMillis > 0L) {
                                        Text(
                                            text = "Jatuh tempo: ${dateFmt.format(Date(loan.dueDateMillis))}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isOverdue) StatusEmpty else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                if (loan.serialNumbers.isNotBlank()) {
                                    Text("S/N: ${loan.serialNumbers}", style = MaterialTheme.typography.labelSmall)
                                }
                                if (loan.notes.isNotBlank()) {
                                    Text(loan.notes, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (!isReturned) {
                                        Button(
                                            onClick = { onReturnLoan(loan) },
                                            enabled = !isSubmitting,
                                            modifier = Modifier.minimumInteractiveComponentSize().testTag("return_loan_${loan.id}")
                                        ) {
                                            Icon(Icons.AutoMirrored.Filled.AssignmentReturn, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Kembalikan ke Stok")
                                        }
                                    } else if (isAdmin) {
                                        IconButton(onClick = { onDeleteLoan(loan) }) {
                                            Icon(Icons.Outlined.Delete, contentDescription = "Hapus riwayat pinjaman", tint = MaterialTheme.colorScheme.error)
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
                        text = "Tidak ada barang dengan stok > 0 untuk dipinjamkan.",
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
                                onClick = { selectedInkId = ink.id },
                                label = { Text("${ink.brand} ${ink.inkCode} (${ink.resolvedColor.shortCode}) [${ink.stockBottles}]") }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = borrowerName,
                            onValueChange = { if (it.length <= 80) borrowerName = it },
                            label = { Text("Nama Peminjam*") },
                            singleLine = true,
                            modifier = Modifier.weight(1.2f).testTag("loan_borrower_name")
                        )
                        OutlinedTextField(
                            value = borrowerDivision,
                            onValueChange = { if (it.length <= 60) borrowerDivision = it },
                            label = { Text("Divisi") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it.filter(Char::isDigit).take(4) },
                        label = { Text("Jumlah Pinjam (maks ${selectedInk?.stockBottles ?: 0})") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("loan_qty_input")
                    )

                    Text("Durasi Jatuh Tempo", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(3 to "3 Hari", 7 to "7 Hari", 14 to "14 Hari", 30 to "30 Hari").forEach { (days, label) ->
                            AssistChip(
                                onClick = { dueDays = days },
                                label = { Text(if (dueDays == days) "✓ $label" else label) }
                            )
                        }
                    }

                    val serials = selectedInk?.parsedSerialNumbers().orEmpty()
                    if (serials.isNotEmpty()) {
                        Text("Pilih Nomor Seri (Opsional)", style = MaterialTheme.typography.labelLarge)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            serials.forEach { sn ->
                                FilterChip(
                                    selected = sn in selectedSerials,
                                    onClick = {
                                        selectedSerials = if (sn in selectedSerials) selectedSerials - sn else selectedSerials + sn
                                    },
                                    label = { Text(sn, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = notes,
                        onValueChange = { if (it.length <= 200) notes = it },
                        label = { Text("Keperluan / Catatan") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (validationError != null) {
                        Text(validationError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }

                    Button(
                        onClick = {
                            val target = selectedInk
                            val qty = qtyText.toIntOrNull() ?: 0
                            when {
                                target == null -> validationError = "Pilih barang terlebih dahulu."
                                borrowerName.isBlank() -> validationError = "Nama peminjam wajib diisi."
                                qty !in 1..target.stockBottles.toInt() ->
                                    validationError = "Jumlah harus 1–${target.stockBottles}."
                                else -> {
                                    validationError = null
                                    val dueMillis = System.currentTimeMillis() + (dueDays * 86_400_000L)
                                    onCreateLoan(
                                        target,
                                        borrowerName.trim(),
                                        borrowerDivision.trim(),
                                        qty,
                                        selectedSerials.toList(),
                                        dueMillis,
                                        notes.trim()
                                    )
                                    borrowerName = ""
                                    notes = ""
                                    activeTab = 0
                                }
                            }
                        },
                        enabled = !isSubmitting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("submit_loan_button")
                    ) {
                        Text("Catat Peminjaman & Kurangi Stok")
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
