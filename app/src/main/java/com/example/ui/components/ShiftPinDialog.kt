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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.model.ShiftProfile
import com.example.data.model.UserRole

@Composable
fun ShiftPinDialog(
    activeShift: ShiftProfile?,
    shiftProfiles: List<ShiftProfile>,
    isAccountAdmin: Boolean,
    ownerDisplayName: String,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSwitchByPin: (String) -> Boolean,
    onResetToOwner: () -> Unit,
    onSaveProfile: (existingId: String?, staffName: String, role: UserRole, rawPin: String) -> Unit,
    onDeleteProfile: (ShiftProfile) -> Unit
) {
    var pinInput by remember { mutableStateOf("") }
    var pinError by remember { mutableStateOf<String?>(null) }

    var newStaffName by remember { mutableStateOf("") }
    var newStaffRole by remember { mutableStateOf(UserRole.STAFF) }
    var newStaffPin by remember { mutableStateOf("") }
    var showManageSection by remember { mutableStateOf(shiftProfiles.isEmpty() && isAccountAdmin) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Default.Pin, contentDescription = null) },
        title = { Text("Ganti Shift Petugas (PIN)") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("Operator Aktif Saat Ini:", style = MaterialTheme.typography.labelSmall)
                        Text(
                            text = if (activeShift != null) {
                                "${activeShift.staffName} (${activeShift.resolvedRole.label})"
                            } else {
                                "$ownerDisplayName (Pemilik Akun Google)"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        if (activeShift != null) {
                            OutlinedButton(
                                onClick = {
                                    onResetToOwner()
                                    onDismiss()
                                },
                                modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize()
                            ) {
                                Text("Kembali ke Pemilik Akun")
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = pinInput,
                    onValueChange = {
                        pinInput = it.filter(Char::isDigit).take(8)
                        pinError = null
                    },
                    label = { Text("Masukkan PIN Petugas (4–8 digit)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("shift_pin_input")
                )

                if (pinError != null) {
                    Text(pinError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }

                Button(
                    onClick = {
                        if (onSwitchByPin(pinInput)) {
                            onDismiss()
                        } else {
                            pinError = "PIN tidak ditemukan."
                        }
                    },
                    enabled = pinInput.length in 4..8,
                    modifier = Modifier.fillMaxWidth().minimumInteractiveComponentSize().testTag("confirm_shift_pin_button")
                ) {
                    Text("Aktifkan Shift dengan PIN")
                }

                if (shiftProfiles.isNotEmpty()) {
                    Text(
                        text = "Petugas Terdaftar (${shiftProfiles.size}): " +
                            shiftProfiles.joinToString(", ") { "${it.staffName} (${it.resolvedRole.label})" },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (isAccountAdmin) {
                    HorizontalDivider()
                    OutlinedButton(
                        onClick = { showManageSection = !showManageSection },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(if (showManageSection) "Sembunyikan Kelola PIN" else "Kelola Daftar PIN Shift (Admin)")
                    }

                    if (showManageSection) {
                        OutlinedTextField(
                            value = newStaffName,
                            onValueChange = { if (it.length <= 60) newStaffName = it },
                            label = { Text("Nama Petugas Baru") },
                            placeholder = { Text("Misal: Budi (Shift Pagi)") },
                            leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("new_shift_staff_name")
                        )
                        OutlinedTextField(
                            value = newStaffPin,
                            onValueChange = { newStaffPin = it.filter(Char::isDigit).take(8) },
                            label = { Text("PIN Baru (4–8 angka)") },
                            visualTransformation = PasswordVisualTransformation(),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("new_shift_staff_pin")
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            UserRole.entries.forEach { roleOpt ->
                                FilterChip(
                                    selected = newStaffRole == roleOpt,
                                    onClick = { newStaffRole = roleOpt },
                                    label = { Text(roleOpt.label) }
                                )
                            }
                        }
                        Button(
                            onClick = {
                                if (newStaffName.isNotBlank() && newStaffPin.length in 4..8) {
                                    onSaveProfile(null, newStaffName.trim(), newStaffRole, newStaffPin)
                                    newStaffName = ""
                                    newStaffPin = ""
                                }
                            },
                            enabled = !isSubmitting && newStaffName.isNotBlank() && newStaffPin.length in 4..8,
                            modifier = Modifier.fillMaxWidth().testTag("save_shift_profile_button")
                        ) {
                            Text("Tambah Petugas PIN")
                        }

                        shiftProfiles.forEach { prof ->
                            Surface(
                                shape = MaterialTheme.shapes.small,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("${prof.staffName} • ${prof.resolvedRole.label}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                                    IconButton(onClick = { onDeleteProfile(prof) }) {
                                        Icon(Icons.Outlined.Delete, contentDescription = "Hapus shift", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Tutup")
            }
        }
    )
}
