package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.LibraryAdd
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.EpsonCatalog
import com.example.data.model.EpsonCategory
import com.example.data.model.EpsonInkSpec
import com.example.data.model.EpsonPrinterFamily
import com.example.data.model.InkFormulaType

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EpsonCatalogSheet(
    isSubmitting: Boolean,
    isPickerMode: Boolean,
    onDismiss: () -> Unit,
    onSelectSingleInk: (EpsonPrinterFamily, String, EpsonInkSpec) -> Unit,
    onImportFamilySet: (
        family: EpsonPrinterFamily,
        printerModel: String,
        division: String,
        stockBottles: Long
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<EpsonCategory?>(null) }
    var importDialogTarget by remember { mutableStateOf<Pair<EpsonPrinterFamily, String>?>(null) }

    val filteredFamilies = remember(searchQuery, selectedCategory) {
        EpsonCatalog.search(searchQuery, selectedCategory)
    }
    val modelCount = remember { EpsonCatalog.totalPrinterModelCount() }
    val inkCount = remember { EpsonCatalog.totalInkCodeCount() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.92f)
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (isPickerMode) "Pilih Printer & Tinta Epson" else "Katalog Printer & Tinta Epson",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "${EpsonCatalog.families.size} seri tinta • $modelCount+ model printer • $inkCount kode tinta resmi & kompatibel",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Cari model (L3210, M2140, WF-C5790, T60) atau kode (003, 008, 664)...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Cari katalog") },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Close, contentDescription = "Hapus pencarian")
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("catalog_search_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text("Semua") },
                    modifier = Modifier.testTag("catalog_cat_all")
                )
                EpsonCategory.entries.forEach { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = {
                            selectedCategory = if (selectedCategory == category) null else category
                        },
                        label = { Text(category.label) },
                        modifier = Modifier.testTag("catalog_cat_${category.name}")
                    )
                }
            }

            if (filteredFamilies.isEmpty()) {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 24.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Seri printer / nomor tinta tidak ditemukan",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = "Coba kata kunci lain seperti 003, 001, 008, 664, 673, 005, L3210, atau WF-C5790.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(filteredFamilies, key = { it.id }) { family ->
                        EpsonFamilyCatalogCard(
                            family = family,
                            searchQuery = searchQuery,
                            isPickerMode = isPickerMode,
                            onSelectInk = { model, spec ->
                                onSelectSingleInk(family, model, spec)
                            },
                            onImportSetClick = { model ->
                                importDialogTarget = family to model
                            }
                        )
                    }
                }
            }
        }
    }

    importDialogTarget?.let { (family, initialModel) ->
        ImportCatalogSetDialog(
            family = family,
            initialModel = initialModel,
            isSubmitting = isSubmitting,
            onDismiss = { importDialogTarget = null },
            onConfirm = { selectedModel, division, stock ->
                onImportFamilySet(family, selectedModel, division, stock)
                importDialogTarget = null
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EpsonFamilyCatalogCard(
    family: EpsonPrinterFamily,
    searchQuery: String,
    isPickerMode: Boolean,
    onSelectInk: (selectedModel: String, spec: EpsonInkSpec) -> Unit,
    onImportSetClick: (selectedModel: String) -> Unit
) {
    val defaultMatchedModel = remember(family, searchQuery) {
        val q = searchQuery.trim()
        if (q.isNotBlank()) {
            family.printerModels.firstOrNull { it.contains(q, ignoreCase = true) }
                ?: family.printerModels.first()
        } else {
            family.printerModels.first()
        }
    }
    var selectedModel by remember(family.id, defaultMatchedModel) {
        mutableStateOf(defaultMatchedModel)
    }
    var showAllModels by remember(family.id) { mutableStateOf(false) }

    val modelsToShow = if (showAllModels || family.printerModels.size <= 8) {
        family.printerModels
    } else {
        val base = family.printerModels.take(8).toMutableList()
        if (selectedModel !in base) base.add(0, selectedModel)
        base
    }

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
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = family.familyTitle,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = family.summary,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = family.primaryInkCode,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Print,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Seri Printer (${family.printerModels.size} model) • ketuk model untuk pilih:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    modelsToShow.forEach { model ->
                        val isChosen = selectedModel == model
                        FilterChip(
                            selected = isChosen,
                            onClick = { selectedModel = model },
                            label = { Text(model.removePrefix("Epson "), maxLines = 1) }
                        )
                    }
                    if (!showAllModels && family.printerModels.size > 8) {
                        TextButton(onClick = { showAllModels = true }) {
                            Text("+${family.printerModels.size - 8} lainnya")
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (isPickerMode) "Ketuk salah satu tinta untuk mengisi form:" else "Daftar Nomor & Warna Tinta:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                family.inks.forEach { spec ->
                    Surface(
                        onClick = { onSelectInk(selectedModel, spec) },
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("catalog_ink_${family.id}_${spec.inkCode}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ColorDropletBadge(colorType = spec.colorType, size = 30.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = spec.displayCode(),
                                        style = MaterialTheme.typography.labelLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Surface(
                                        shape = MaterialTheme.shapes.extraSmall,
                                        color = if (spec.inkType == InkFormulaType.PIGMENT) {
                                            MaterialTheme.colorScheme.secondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.tertiaryContainer
                                        }
                                    ) {
                                        Text(
                                            text = spec.inkType.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "${spec.colorType.displayName} • Ref ${spec.altCode} • ${spec.capacityMl} mL • ~${formatNumberId(spec.yieldPagesPerUnit.toLong())} hal",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = if (isPickerMode) "Pilih" else "Isi",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            if (!isPickerMode) {
                OutlinedButton(
                    onClick = { onImportSetClick(selectedModel) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("catalog_import_set_${family.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LibraryAdd,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Tambah Semua ${family.inks.size} Tinta ($selectedModel)")
                }
            }
        }
    }
}

@Composable
private fun ImportCatalogSetDialog(
    family: EpsonPrinterFamily,
    initialModel: String,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (printerModel: String, division: String, stockBottles: Long) -> Unit
) {
    var printerModel by remember(initialModel) { mutableStateOf(initialModel) }
    var division by remember { mutableStateOf("Office") }
    var stockText by remember { mutableStateOf("1") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Tambah Set ${family.primaryInkCode}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Akan menambahkan ${family.inks.size} warna tinta (${family.inks.joinToString { it.displayCode() }}) ke inventaris Anda.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = printerModel,
                    onValueChange = { if (it.length <= 80) printerModel = it },
                    label = { Text("Model Printer*") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = division,
                    onValueChange = { if (it.length <= 60) division = it },
                    label = { Text("Divisi / Lokasi (Opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = stockText,
                    onValueChange = { stockText = it.filter(Char::isDigit).take(4) },
                    label = { Text("Stok Awal per Warna (Botol)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = !isSubmitting && printerModel.isNotBlank(),
                onClick = {
                    val stock = stockText.toLongOrNull()?.coerceIn(0L, 10000L) ?: 1L
                    onConfirm(printerModel.trim(), division.trim(), stock)
                }
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                } else {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                }
                Text("Simpan Set")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
