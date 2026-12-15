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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.data.model.MultiPrintDeductionItem
import com.example.data.model.PrintCoveragePreset
import com.example.ui.components.ColorDropletBadge
import com.example.ui.components.InkTankGaugeBar
import com.example.ui.components.formatNumberId
import com.example.ui.theme.StatusAvailable
import com.example.ui.theme.StatusAvailableBg
import com.example.ui.theme.StatusEmpty
import com.example.ui.theme.StatusEmptyBg
import com.example.ui.viewmodel.UiState
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SimulatorScreen(
    inksState: UiState<List<InkCartridge>>,
    initialCoveragePercent: Int,
    isSubmitting: Boolean,
    onExecutePrint: (ink: InkCartridge, pages: Int, coveragePercent: Int) -> Unit,
    onExecuteMultiPrinterPrint: (printerInks: List<InkCartridge>, pages: Int, coveragePercent: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val inks = (inksState as? UiState.Success)?.data.orEmpty()

    if (inks.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Calculate,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(48.dp)
                )
                Text(
                    text = "Simulasi Cetak Real-Time",
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = "Tambahkan minimal satu tinta di tab Daftar Tinta untuk menyimulasikan kebutuhan halaman cetak.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    var simulationMode by remember { mutableIntStateOf(0) } // 0 = Per Tinta, 1 = Per Printer (CMYK)

    val printerGroups = remember(inks) {
        inks.groupBy { it.printerModel.trim().ifBlank { "Printer Lainnya" } }
            .entries
            .sortedBy { it.key.lowercase() }
            .map { it.key to it.value }
    }

    var selectedInkId by remember(inks) {
        mutableStateOf(inks.firstOrNull()?.id ?: "")
    }
    val selectedInk = inks.firstOrNull { it.id == selectedInkId } ?: inks.first()

    var selectedPrinterName by remember(printerGroups) {
        mutableStateOf(printerGroups.firstOrNull()?.first ?: "")
    }
    val selectedPrinterGroup = printerGroups.firstOrNull { it.first == selectedPrinterName }
        ?: printerGroups.first()
    val printerInks = selectedPrinterGroup.second

    var pagesSlider by remember { mutableFloatStateOf(150f) }
    var coverageSlider by remember(initialCoveragePercent) {
        mutableFloatStateOf(initialCoveragePercent.toFloat())
    }

    val pages = pagesSlider.roundToInt().coerceAtLeast(1)
    val coverage = coverageSlider.roundToInt().coerceIn(1, 100)

    val singleSimulation = remember(selectedInk, pages, coverage) {
        InkCalculator.simulatePrintDeduction(selectedInk, pages, coverage)
    }

    val multiSimulations = remember(printerInks, pages, coverage) {
        printerInks.map { ink ->
            MultiPrintDeductionItem(
                ink = ink,
                simulation = InkCalculator.simulatePrintDeduction(ink, pages, coverage)
            )
        }
    }
    val allMultiSufficient = multiSimulations.all { it.simulation.isSufficient }
    val multiBottleneck = multiSimulations.minByOrNull {
        InkCalculator.totalEstimatedPages(it.ink, coverage)
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(16.dp)
                .padding(bottom = 80.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Simulasi & Kalkulator Cetak",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "Hitung kecukupan stok per warna atau satu set printer penuh sebelum mencetak.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            PrimaryTabRow(selectedTabIndex = simulationMode) {
                Tab(
                    selected = simulationMode == 0,
                    onClick = { simulationMode = 0 },
                    text = { Text("Per Tinta") },
                    icon = { Icon(Icons.Outlined.ColorLens, contentDescription = null) },
                    modifier = Modifier.testTag("sim_mode_single")
                )
                Tab(
                    selected = simulationMode == 1,
                    onClick = { simulationMode = 1 },
                    text = { Text("Per Printer (CMYK)") },
                    icon = { Icon(Icons.Outlined.Print, contentDescription = null) },
                    modifier = Modifier.testTag("sim_mode_printer")
                )
            }

            if (simulationMode == 0) {
                // Single-ink selector
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Pilih Tinta Target", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        inks.forEach { ink ->
                            val isSelected = ink.id == selectedInk.id
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedInkId = ink.id },
                                leadingIcon = {
                                    ColorDropletBadge(colorType = ink.resolvedColor, size = 20.dp)
                                },
                                label = { Text("${ink.brand} ${ink.inkCode} (${ink.resolvedColor.shortCode})") },
                                modifier = Modifier.testTag("sim_ink_chip_${ink.id}")
                            )
                        }
                    }
                }

                // Current Single State Card
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${selectedInk.brand} ${selectedInk.inkCode}",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "${selectedInk.printerModel} • ${selectedInk.stockBottles} btl cadangan",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = "${selectedInk.currentLevelPercent}%",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        InkTankGaugeBar(
                            percent = selectedInk.currentLevelPercent,
                            swatchColor = Color(selectedInk.resolvedColor.swatchHex)
                        )
                        Text(
                            text = "Kapasitas saat ini pada ${coverage}% cakupan: ~${formatNumberId(InkCalculator.totalEstimatedPages(selectedInk, coverage))} halaman",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                // Multi-color printer selector
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Pilih Printer Target", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        printerGroups.forEach { (model, group) ->
                            FilterChip(
                                selected = model == selectedPrinterGroup.first,
                                onClick = { selectedPrinterName = model },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Outlined.Print,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text("$model (${group.size} warna)") },
                                modifier = Modifier.testTag("sim_printer_chip_$model")
                            )
                        }
                    }
                }

                // Multi-color breakdown card
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Proyeksi Semua Warna (${selectedPrinterGroup.first})",
                            style = MaterialTheme.typography.titleSmall
                        )
                        multiSimulations.forEach { entry ->
                            val ink = entry.ink
                            val sim = entry.simulation
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                ColorDropletBadge(colorType = ink.resolvedColor, size = 28.dp)
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${ink.inkCode} • ${ink.resolvedColor.displayName}",
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = if (sim.isSufficient) {
                                                "Sisa ${sim.resultingLevelPercent}% (${sim.resultingStockBottles} btl)"
                                            } else {
                                                "Kurang ${formatNumberId(sim.shortfallPages)} hal"
                                            },
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = if (sim.isSufficient) StatusAvailable else StatusEmpty
                                        )
                                    }
                                    InkTankGaugeBar(
                                        percent = if (sim.isSufficient) sim.resultingLevelPercent else 0L,
                                        swatchColor = Color(ink.resolvedColor.swatchHex)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Shared Interactive Parameters
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Jumlah Halaman Cetak", style = MaterialTheme.typography.labelLarge)
                            Text(
                                text = "${formatNumberId(pages.toLong())} hal",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = pagesSlider,
                            onValueChange = { pagesSlider = it },
                            valueRange = 1f..2000f,
                            modifier = Modifier.testTag("sim_pages_slider")
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(50, 150, 300, 500, 1000).forEach { presetPages ->
                                AssistChip(
                                    onClick = { pagesSlider = presetPages.toFloat() },
                                    label = { Text("$presetPages hal") }
                                )
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Kepadatan / Cakupan Tinta", style = MaterialTheme.typography.labelLarge)
                            Text(
                                text = "$coverage%",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = coverageSlider,
                            onValueChange = { coverageSlider = it },
                            valueRange = 5f..80f,
                            modifier = Modifier.testTag("sim_coverage_slider")
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PrintCoveragePreset.entries.forEach { preset ->
                                AssistChip(
                                    onClick = { coverageSlider = preset.percent.toFloat() },
                                    label = { Text(preset.label) }
                                )
                            }
                        }
                    }
                }
            }

            if (simulationMode == 0) {
                // Single-ink Result Card
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = if (singleSimulation.isSufficient) StatusAvailableBg else StatusEmptyBg,
                    border = BorderStroke(
                        1.dp,
                        if (singleSimulation.isSufficient) StatusAvailable.copy(alpha = 0.35f) else StatusEmpty.copy(alpha = 0.35f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (singleSimulation.isSufficient) Icons.Default.CheckCircle else Icons.Outlined.WarningAmber,
                                contentDescription = null,
                                tint = if (singleSimulation.isSufficient) StatusAvailable else StatusEmpty
                            )
                            Text(
                                text = if (singleSimulation.isSufficient) {
                                    "Stok Mencukupi Untuk $pages Halaman"
                                } else {
                                    "Stok Tidak Mencukupi"
                                },
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (singleSimulation.isSufficient) StatusAvailable else StatusEmpty
                            )
                        }

                        if (singleSimulation.isSufficient) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                SimulationStat(
                                    label = "Pemakaian Tinta",
                                    value = "${singleSimulation.totalPercentRequired}% tangki"
                                )
                                SimulationStat(
                                    label = "Sisa Tangki",
                                    value = "${singleSimulation.resultingLevelPercent}% (${singleSimulation.resultingStockBottles} btl)"
                                )
                                SimulationStat(
                                    label = "Sisa Estimasi",
                                    value = "~${formatNumberId(singleSimulation.remainingPagesAfterPrint)} hal"
                                )
                            }
                            if (singleSimulation.bottlesOpenedCount > 0) {
                                Text(
                                    text = "Catatan: Proses ini membutuhkan pembukaan ${singleSimulation.bottlesOpenedCount} botol cadangan.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StatusAvailable
                                )
                            }
                        } else {
                            Text(
                                text = "Kekurangan sekitar ${formatNumberId(singleSimulation.shortfallPages)} halaman. Kurangi jumlah cetak atau tambah stok botol baru.",
                                style = MaterialTheme.typography.bodySmall,
                                color = StatusEmpty
                            )
                        }
                    }
                }

                Button(
                    onClick = { onExecutePrint(selectedInk, pages, coverage) },
                    enabled = singleSimulation.isSufficient && !isSubmitting,
                    contentPadding = PaddingValues(vertical = 14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("execute_simulation_print_button")
                ) {
                    Icon(imageVector = Icons.Default.Print, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Eksekusi Cetak & Potong Stok Real-Time")
                }
            } else {
                // Multi-color printer summary result
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = if (allMultiSufficient) StatusAvailableBg else StatusEmptyBg,
                    border = BorderStroke(
                        1.dp,
                        if (allMultiSufficient) StatusAvailable.copy(alpha = 0.35f) else StatusEmpty.copy(alpha = 0.35f)
                    )
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (allMultiSufficient) Icons.Default.CheckCircle else Icons.Outlined.WarningAmber,
                                contentDescription = null,
                                tint = if (allMultiSufficient) StatusAvailable else StatusEmpty
                            )
                            Text(
                                text = if (allMultiSufficient) {
                                    "Semua ${printerInks.size} Warna Siap Untuk $pages Hal"
                                } else {
                                    "Warna Pembatas Tidak Mencukupi"
                                },
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (allMultiSufficient) StatusAvailable else StatusEmpty
                            )
                        }
                        if (multiBottleneck != null) {
                            val maxBalanced = InkCalculator.totalEstimatedPages(multiBottleneck.ink, coverage)
                            Text(
                                text = "Batas seimbang printer saat ini: ~${formatNumberId(maxBalanced)} hal (warna ${multiBottleneck.ink.resolvedColor.displayName}).",
                                style = MaterialTheme.typography.bodySmall,
                                color = if (allMultiSufficient) StatusAvailable else StatusEmpty
                            )
                        }
                    }
                }

                Button(
                    onClick = { onExecuteMultiPrinterPrint(printerInks, pages, coverage) },
                    enabled = allMultiSufficient && !isSubmitting,
                    contentPadding = PaddingValues(vertical = 14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("execute_multi_printer_print_button")
                ) {
                    Icon(imageVector = Icons.Default.Print, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Eksekusi Cetak & Potong ${printerInks.size} Warna Sekaligus")
                }
            }
        }
    }
}

@Composable
private fun SimulationStat(
    label: String,
    value: String
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
