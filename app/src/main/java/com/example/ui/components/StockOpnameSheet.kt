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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.Place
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.InkCartridge
import com.example.data.model.StockOpnameAdjustment
import com.example.ui.theme.StatusAvailable
import com.example.ui.theme.StatusAvailableBg
import com.example.ui.theme.StatusEmpty
import com.example.ui.theme.StatusEmptyBg
import com.example.ui.theme.StatusLow
import com.example.ui.theme.StatusLowBg

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StockOpnameSheet(
    inks: List<InkCartridge>,
    isSubmitting: Boolean,
    scannedBarcode: String? = null,
    onClearScannedBarcode: () -> Unit = {},
    onOpenCameraScanner: () -> Unit,
    onDismiss: () -> Unit,
    onConfirmOpname: (List<StockOpnameAdjustment>) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusManager = LocalFocusManager.current

    var searchQuery by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf("ALL") } // ALL, DIFF_ONLY, MATCHED
    var opnameReason by remember { mutableStateOf("Stock Opname Berkala") }
    var scanFeedback by remember { mutableStateOf<String?>(null) }

    val physicalCounts = remember { mutableStateMapOf<String, String>() }
    LaunchedEffect(inks) {
        val validIds = inks.mapTo(HashSet()) { it.id }
        physicalCounts.keys.retainAll(validIds)
        inks.forEach { ink ->
            physicalCounts.putIfAbsent(ink.id, ink.stockBottles.toString())
        }
    }

    // Handle external barcode scan coming back from camera scanner
    LaunchedEffect(scannedBarcode) {
        val code = scannedBarcode?.trim()
        if (!code.isNullOrEmpty()) {
            val match = findInkByBarcodeOrQuery(inks, code)
            if (match != null) {
                searchQuery = match.effectiveSku()
                val cur = physicalCounts[match.id]?.toLongOrNull() ?: match.stockBottles
                physicalCounts[match.id] = (cur + 1L).toString()
                scanFeedback = "Scan '${code}' cocok dengan ${match.brand} ${match.inkCode}: stok fisik ditambah menjadi ${cur + 1} btl."
            } else {
                searchQuery = code
                scanFeedback = "Kode '$code' tidak ditemukan di daftar opname."
            }
            onClearScannedBarcode()
        }
    }

    val adjustments = inks.mapNotNull { ink ->
        val physical = physicalCounts[ink.id]?.toLongOrNull() ?: ink.stockBottles
        if (physical != ink.stockBottles) {
            StockOpnameAdjustment(
                ink = ink,
                physicalBottles = physical.coerceIn(0L, 10000L),
                reason = opnameReason.trim().ifBlank { "Stock Opname" }
            )
        } else {
            null
        }
    }

    val visibleInks = remember(inks, searchQuery, filterMode, physicalCounts.toMap()) {
        val q = searchQuery.trim().lowercase()
        inks.filter { ink ->
            val physical = physicalCounts[ink.id]?.toLongOrNull() ?: ink.stockBottles
            val hasDiff = physical != ink.stockBottles
            val matchesFilter = when (filterMode) {
                "DIFF_ONLY" -> hasDiff
                "MATCHED" -> !hasDiff
                else -> true
            }
            val matchesQuery = q.isEmpty() ||
                ink.brand.lowercase().contains(q) ||
                ink.inkCode.lowercase().contains(q) ||
                ink.printerModel.lowercase().contains(q) ||
                ink.barcodeSku.lowercase().contains(q) ||
                ink.effectiveSku().lowercase().contains(q) ||
                ink.rackLocation.lowercase().contains(q)
            matchesFilter && matchesQuery
        }.sortedWith(
            compareByDescending<InkCartridge> {
                val physical = physicalCounts[it.id]?.toLongOrNull() ?: it.stockBottles
                physical != it.stockBottles
            }.thenBy { it.rackLocation }
                .thenBy { it.printerModel }
        )
    }

    val surplusCount = adjustments.count { it.deltaBottles > 0L }
    val deficitCount = adjustments.count { it.deltaBottles < 0L }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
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
                        imageVector = Icons.AutoMirrored.Filled.FactCheck,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Stock Opname Cepat",
                        style = MaterialTheme.typography.headlineSmall
                    )
                    Text(
                        text = "Cocokkan stok fisik gudang dengan sistem. Selisih dihitung otomatis.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onOpenCameraScanner,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("opname_camera_scan_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.QrCodeScanner,
                        contentDescription = "Pindai barcode untuk opname",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            // Summary strip
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = if (adjustments.isEmpty()) StatusAvailableBg else StatusLowBg,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (adjustments.isEmpty()) {
                            "Semua ${inks.size} item cocok dengan sistem (0 selisih)"
                        } else {
                            "${adjustments.size} item berselisih (+$surplusCount lebih, -$deficitCount kurang)"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = if (adjustments.isEmpty()) StatusAvailable else StatusLow
                    )
                }
            }

            if (scanFeedback != null) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = scanFeedback!!,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Cari SKU / Rak / Tinta (atau scan USB)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            val match = findInkByBarcodeOrQuery(inks, searchQuery)
                            if (match != null) {
                                val cur = physicalCounts[match.id]?.toLongOrNull() ?: match.stockBottles
                                physicalCounts[match.id] = (cur + 1L).toString()
                                scanFeedback = "Scan USB '${searchQuery}': fisik ${match.brand} ${match.inkCode} = ${cur + 1} btl."
                            }
                        }
                    ),
                    modifier = Modifier
                        .weight(1.3f)
                        .onPreviewKeyEvent { ev ->
                            if (ev.type == KeyEventType.KeyUp &&
                                (ev.key == Key.Enter || ev.key == Key.NumPadEnter) &&
                                searchQuery.isNotBlank()
                            ) {
                                val match = findInkByBarcodeOrQuery(inks, searchQuery)
                                if (match != null) {
                                    val cur = physicalCounts[match.id]?.toLongOrNull() ?: match.stockBottles
                                    physicalCounts[match.id] = (cur + 1L).toString()
                                    scanFeedback = "Scan USB '${searchQuery}': fisik ${match.brand} ${match.inkCode} = ${cur + 1} btl."
                                    true
                                } else {
                                    false
                                }
                            } else {
                                false
                            }
                        }
                        .testTag("opname_search_input")
                )
                OutlinedTextField(
                    value = opnameReason,
                    onValueChange = { if (it.length <= 80) opnameReason = it },
                    label = { Text("Catatan") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = filterMode == "ALL",
                    onClick = { filterMode = "ALL" },
                    label = { Text("Semua (${inks.size})") }
                )
                FilterChip(
                    selected = filterMode == "DIFF_ONLY",
                    onClick = { filterMode = "DIFF_ONLY" },
                    label = { Text("Ada Selisih (${adjustments.size})") }
                )
                FilterChip(
                    selected = filterMode == "MATCHED",
                    onClick = { filterMode = "MATCHED" },
                    label = { Text("Sesuai (${inks.size - adjustments.size})") }
                )
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(visibleInks, key = { it.id }) { ink ->
                    val physicalText = physicalCounts[ink.id] ?: ink.stockBottles.toString()
                    val physicalLong = physicalText.toLongOrNull() ?: ink.stockBottles
                    val diff = physicalLong - ink.stockBottles

                    val (diffText, diffColor, diffBg) = when {
                        diff > 0L -> Triple("+$diff btl", StatusAvailable, StatusAvailableBg)
                        diff < 0L -> Triple("$diff btl", StatusEmpty, StatusEmptyBg)
                        else -> Triple("Sesuai (0)", MaterialTheme.colorScheme.onSurfaceVariant, MaterialTheme.colorScheme.surfaceVariant)
                    }

                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = if (diff != 0L) 1.5.dp else 1.dp,
                            color = if (diff != 0L) diffColor else MaterialTheme.colorScheme.outline
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                InkPhotoOrDropletThumb(ink = ink, size = 38.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${ink.brand} ${ink.inkCode} • ${ink.resolvedColor.shortCode}",
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${ink.printerModel} • SKU: ${ink.effectiveSku()}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (ink.rackLocation.isNotBlank()) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Outlined.Place,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                text = ink.rackLocation,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(99),
                                    color = diffBg
                                ) {
                                    Text(
                                        text = diffText,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = diffColor,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = "Stok Sistem",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${ink.stockBottles} botol",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    IconButton(
                                        onClick = {
                                            val next = (physicalLong - 1L).coerceAtLeast(0L)
                                            physicalCounts[ink.id] = next.toString()
                                        },
                                        enabled = physicalLong > 0L,
                                        colors = IconButtonDefaults.filledTonalIconButtonColors(),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .size(38.dp)
                                    ) {
                                        Icon(Icons.Default.Remove, contentDescription = "Kurangi fisik", modifier = Modifier.size(16.dp))
                                    }

                                    OutlinedTextField(
                                        value = physicalText,
                                        onValueChange = { raw ->
                                            physicalCounts[ink.id] = raw.filter(Char::isDigit).take(5)
                                        },
                                        label = { Text("Fisik") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.Number,
                                            imeAction = ImeAction.Next
                                        ),
                                        keyboardActions = KeyboardActions(
                                            onNext = { focusManager.moveFocus(FocusDirection.Next) }
                                        ),
                                        modifier = Modifier
                                            .width(86.dp)
                                            .onPreviewKeyEvent { ev ->
                                                if (ev.type == KeyEventType.KeyUp &&
                                                    (ev.key == Key.Enter || ev.key == Key.NumPadEnter)
                                                ) {
                                                    focusManager.moveFocus(FocusDirection.Next)
                                                    true
                                                } else {
                                                    false
                                                }
                                            }
                                            .testTag("opname_physical_input_${ink.id}")
                                    )

                                    IconButton(
                                        onClick = {
                                            val next = (physicalLong + 1L).coerceAtMost(10000L)
                                            physicalCounts[ink.id] = next.toString()
                                        },
                                        colors = IconButtonDefaults.filledTonalIconButtonColors(),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .size(38.dp)
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = "Tambah fisik", modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                ) {
                    Text("Tutup")
                }

                Button(
                    onClick = { onConfirmOpname(adjustments) },
                    enabled = adjustments.isNotEmpty() && !isSubmitting,
                    modifier = Modifier
                        .weight(1.7f)
                        .minimumInteractiveComponentSize()
                        .testTag("confirm_opname_button")
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Menyimpan...")
                    } else {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Simpan Selisih (${adjustments.size} Item)")
                    }
                }
            }
        }
    }
}
