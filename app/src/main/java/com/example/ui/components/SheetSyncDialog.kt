package com.example.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.LixilSheetConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SheetSyncDialog(
    isSyncing: Boolean,
    syncError: String?,
    onDismiss: () -> Unit,
    onClearError: () -> Unit,
    onSyncGoogleSheet: (spreadsheetId: String) -> Unit,
    onSyncAppsScriptUrl: (scriptUrl: String) -> Unit,
    onImportPastedText: (rawText: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedMode by remember { mutableIntStateOf(0) }
    var spreadsheetId by remember { mutableStateOf(LixilSheetConfig.SPREADSHEET_ID) }
    var scriptUrl by remember { mutableStateOf(LixilSheetConfig.APPS_SCRIPT_URL) }
    var pastedText by remember { mutableStateOf("") }
    var fileStatus by remember { mutableStateOf<String?>(null) }

    val csvFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val raw = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)
                            ?.bufferedReader()
                            ?.use { it.readText() }
                            .orEmpty()
                    }
                    if (raw.isNotBlank()) {
                        pastedText = raw
                        fileStatus = "File dimuat (${raw.lines().size} baris). Ketuk 'Impor Data' untuk menyimpan."
                        onClearError()
                    } else {
                        fileStatus = "File kosong atau format tidak terbaca."
                    }
                } catch (e: Exception) {
                    fileStatus = e.message ?: "Gagal membaca file CSV/TSV."
                }
            }
        }
    }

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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Sinkronisasi & Impor Massal CSV",
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = "${LixilSheetConfig.SHEET_TITLE} atau impor massal file CSV/TSV dari Excel.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            PrimaryTabRow(selectedTabIndex = selectedMode) {
                Tab(
                    selected = selectedMode == 0,
                    onClick = {
                        selectedMode = 0
                        onClearError()
                    },
                    text = { Text("Google Sheet") },
                    icon = { Icon(Icons.Outlined.TableChart, contentDescription = null) }
                )
                Tab(
                    selected = selectedMode == 1,
                    onClick = {
                        selectedMode = 1
                        onClearError()
                    },
                    text = { Text("Web App") },
                    icon = { Icon(Icons.Outlined.Link, contentDescription = null) }
                )
                Tab(
                    selected = selectedMode == 2,
                    onClick = {
                        selectedMode = 2
                        onClearError()
                    },
                    text = { Text("CSV / Tempel") },
                    icon = { Icon(Icons.Outlined.ContentPaste, contentDescription = null) }
                )
            }

            when (selectedMode) {
                0 -> {
                    OutlinedTextField(
                        value = spreadsheetId,
                        onValueChange = { spreadsheetId = it },
                        label = { Text("Google Spreadsheet ID") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sync_spreadsheet_id_input")
                    )
                    Text(
                        text = "Menarik kolom Merek, Seri, Kode, Warna, Jenis, Divisi, Barcode/SKU, Lokasi Rak, serta Stok & Harga Modal jika tersedia.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                1 -> {
                    OutlinedTextField(
                        value = scriptUrl,
                        onValueChange = { scriptUrl = it },
                        label = { Text("URL Google Apps Script (/exec)") },
                        maxLines = 3,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sync_webapp_url_input")
                    )
                    Text(
                        text = "Gunakan endpoint Apps Script yang mengembalikan JSON { \"rows\": [...] } dari getPrinterData().",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                else -> {
                    OutlinedButton(
                        onClick = {
                            csvFileLauncher.launch(
                                arrayOf(
                                    "text/csv",
                                    "text/comma-separated-values",
                                    "text/tab-separated-values",
                                    "text/plain",
                                    "*/*"
                                )
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("pick_csv_file_button")
                    ) {
                        Icon(Icons.Outlined.FileOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Pilih File CSV / Excel Export (.csv / .tsv)")
                    }

                    if (fileStatus != null) {
                        Text(
                            text = fileStatus!!,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    OutlinedTextField(
                        value = pastedText,
                        onValueChange = { pastedText = it },
                        label = { Text("Atau Tempel Baris Excel / CSV") },
                        placeholder = {
                            Text("Merek,Seri,Kode,Warna,Jenis,Divisi,SKU,Lokasi Rak,Stok\nEpson,L3210,003,Black,Dye,Office,EPS-003-K,Gudang Utama - Rak B2,5")
                        },
                        minLines = 4,
                        maxLines = 7,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sync_paste_input")
                    )
                    Text(
                        text = "Mendukung kolom SKU/Barcode, Lokasi Rak, Stok Botol, dan Harga Modal (khusus Admin) secara massal.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (syncError != null) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.errorContainer
                ) {
                    Text(
                        text = syncError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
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
                    onClick = {
                        when (selectedMode) {
                            0 -> onSyncGoogleSheet(spreadsheetId)
                            1 -> onSyncAppsScriptUrl(scriptUrl)
                            else -> onImportPastedText(pastedText)
                        }
                    },
                    enabled = !isSyncing && when (selectedMode) {
                        0 -> spreadsheetId.isNotBlank()
                        1 -> scriptUrl.isNotBlank()
                        else -> pastedText.isNotBlank()
                    },
                    modifier = Modifier
                        .weight(1.5f)
                        .minimumInteractiveComponentSize()
                        .testTag("confirm_sheet_sync_button")
                ) {
                    if (isSyncing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Menyinkronkan...")
                    } else {
                        Icon(
                            imageVector = Icons.Default.CloudDownload,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (selectedMode == 2) "Impor Data" else "Sinkronkan")
                    }
                }
            }
        }
    }
}
