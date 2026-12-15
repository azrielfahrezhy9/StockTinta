package com.example.ui.components

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.InkCartridge
import com.example.util.ParsedVoiceCommand
import com.example.util.VoiceCommandAction
import com.example.util.VoiceCommandParser
import java.util.Locale

@Composable
fun VoiceCommandDialog(
    inks: List<InkCartridge>,
    onDismiss: () -> Unit,
    onExecuteCommand: (ParsedVoiceCommand) -> Unit
) {
    var spokenText by remember { mutableStateOf("") }
    var micError by remember { mutableStateOf<String?>(null) }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val top = matches?.firstOrNull().orEmpty()
            if (top.isNotBlank()) {
                spokenText = top
                micError = null
            }
        }
    }

    val parsed = remember(spokenText) { VoiceCommandParser.parse(spokenText) }
    val matchedInk = remember(parsed, inks) {
        if (parsed.query.isBlank()) null else VoiceCommandParser.matchBestInks(parsed.query, inks).firstOrNull()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Mic, contentDescription = null) },
        title = { Text("Perintah & Pencarian Suara") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Ucapkan perintah seperti:\n• \"Tambah 5 Epson 003 hitam\"\n• \"Keluar 2 Cyan\"\n• \"Epson L3210\" (untuk mencari)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                OutlinedButton(
                    onClick = {
                        try {
                            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.forLanguageTag("id-ID").toLanguageTag())
                                putExtra(RecognizerIntent.EXTRA_PROMPT, "Sebutkan nama barang atau perintah stok")
                            }
                            speechLauncher.launch(intent)
                        } catch (_: ActivityNotFoundException) {
                            micError = "Layanan pengenal suara tidak tersedia di perangkat ini; ketik perintah di bawah."
                        }
                    },
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("voice_start_mic_button")
                ) {
                    Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Mulai Bicara (Mikrofon)")
                }

                if (micError != null) {
                    Text(micError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                }

                OutlinedTextField(
                    value = spokenText,
                    onValueChange = { spokenText = it },
                    label = { Text("Teks Perintah / Pencarian") },
                    placeholder = { Text("Contoh: tambah 3 epson 003") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("voice_text_input")
                )

                if (spokenText.isNotBlank()) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = "Deteksi Aksi: ${parsed.action.label}" +
                                    if (parsed.action != VoiceCommandAction.SEARCH) " (${parsed.quantity} unit)" else "",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (matchedInk != null) {
                                    "Target: ${matchedInk.brand} ${matchedInk.inkCode} (${matchedInk.resolvedColor.displayName})"
                                } else {
                                    "Kata kunci: \"${parsed.query}\""
                                },
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onExecuteCommand(parsed)
                    onDismiss()
                },
                enabled = spokenText.isNotBlank(),
                modifier = Modifier.testTag("execute_voice_command_button")
            ) {
                Text("Jalankan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
