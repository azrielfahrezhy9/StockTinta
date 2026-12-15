package com.example.ui.components

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.RestoreFromTrash
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.DeletedInventoryItem
import com.example.data.model.UndoableStockTransaction
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecycleBinAndUndoSheet(
    lastUndoable: UndoableStockTransaction?,
    recycleBinItems: List<DeletedInventoryItem>,
    isAdmin: Boolean,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onUndoLastTransaction: () -> Unit,
    onRestoreDeletedItem: (DeletedInventoryItem) -> Unit,
    onPurgeDeletedItem: (DeletedInventoryItem) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val dateFmt = remember { SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.forLanguageTag("id-ID")) }
    val now = System.currentTimeMillis()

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
                Icon(Icons.Outlined.RestoreFromTrash, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Recycle Bin & Undo Transaksi", style = MaterialTheme.typography.headlineSmall)
            }

            // #32b Instant Undo Card
            if (lastUndoable != null) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Transaksi Terakhir Dapat Dibatalkan",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${lastUndoable.inkLabel} • ${lastUndoable.summary} " +
                                "(sebelumnya ${lastUndoable.previousStockBottles} unit, ${lastUndoable.previousLevelPercent}%)",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Button(
                            onClick = onUndoLastTransaction,
                            enabled = !isSubmitting,
                            modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("undo_last_tx_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Undo, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Urungkan Transaksi Terakhir")
                        }
                    }
                }
            } else {
                Text(
                    text = "Belum ada transaksi penyesuaian stok terakhir untuk dibatalkan pada sesi ini.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider()
            Text(
                text = "Tong Sampah Barang (Retensi 30 Hari • ${recycleBinItems.size} item)",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )

            if (recycleBinItems.isEmpty()) {
                Text(
                    text = "Recycle Bin kosong. Barang yang dihapus Admin akan disimpan di sini selama 30 hari sebelum dihapus permanen.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                recycleBinItems.forEach { item ->
                    val daysLeft = ((item.expiresAtMillis - now) / 86_400_000L).coerceAtLeast(0L)
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.inkLabel, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = "Dihapus ${dateFmt.format(Date(item.deletedAtMillis))} • ${item.deletedByName}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Sisa masa simpan: $daysLeft hari",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (isAdmin) {
                                OutlinedButton(
                                    onClick = { onRestoreDeletedItem(item) },
                                    enabled = !isSubmitting,
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("restore_trash_${item.id}")
                                ) {
                                    Text("Pulihkan")
                                }
                                IconButton(
                                    onClick = { onPurgeDeletedItem(item) },
                                    enabled = !isSubmitting,
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        Icons.Outlined.DeleteForever,
                                        contentDescription = "Hapus permanen",
                                        tint = MaterialTheme.colorScheme.error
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
