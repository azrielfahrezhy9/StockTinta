package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.model.InkCalculator
import com.example.data.model.InkCartridge
import com.example.ui.theme.StatusAvailable
import com.example.ui.theme.StatusAvailableBg
import com.example.ui.theme.StatusEmpty
import com.example.ui.theme.StatusEmptyBg
import kotlin.math.roundToInt

@Composable
fun QuickPrintDialog(
    ink: InkCartridge,
    initialCoverage: Int,
    onDismiss: () -> Unit,
    onConfirmPrint: (pagesCount: Int, coveragePercent: Int) -> Unit
) {
    var pagesText by remember { mutableStateOf("50") }
    var coverageSlider by remember { mutableFloatStateOf(initialCoverage.toFloat()) }

    val pages = (pagesText.toIntOrNull() ?: 0).coerceIn(0, 1000000)
    val coverage = coverageSlider.roundToInt().coerceIn(1, 100)
    val sim = InkCalculator.simulatePrintDeduction(ink, pages, coverage)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text("Catat Cetak Dokumen", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "${ink.brand} ${ink.inkCode} • ${ink.printerModel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = pagesText,
                    onValueChange = { pagesText = it.filter(Char::isDigit).take(6) },
                    label = { Text("Jumlah Halaman Dicetak") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_print_pages_input")
                )

                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Cakupan Tinta", style = MaterialTheme.typography.labelMedium)
                        Text(
                            "$coverage%",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = coverageSlider,
                        onValueChange = { coverageSlider = it },
                        valueRange = 5f..80f
                    )
                }

                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = if (sim.isSufficient) StatusAvailableBg else StatusEmptyBg
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (sim.isSufficient) {
                                "Tinta Mencukupi (-${sim.totalPercentRequired}% tangki)"
                            } else {
                                "Stok Tidak Cukup (Kurang ~${formatNumberId(sim.shortfallPages)} hal)"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = if (sim.isSufficient) StatusAvailable else StatusEmpty
                        )
                        if (sim.isSufficient) {
                            Text(
                                text = "Sisa setelah cetak: ${sim.resultingLevelPercent}% tangki + ${sim.resultingStockBottles} btl (~${formatNumberId(sim.remainingPagesAfterPrint)} hal)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (sim.bottlesOpenedCount > 0) {
                                Text(
                                    text = "Otomatis menggunakan ${sim.bottlesOpenedCount} botol cadangan.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StatusAvailable
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmPrint(pages, coverage) },
                enabled = pages > 0 && sim.isSufficient,
                modifier = Modifier.testTag("confirm_quick_print_button")
            ) {
                Text("Potong Stok")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
