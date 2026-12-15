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
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.InkCartridge
import com.example.ui.theme.StatusAvailable
import com.example.ui.theme.StatusEmpty
import com.example.util.NotifyChannelPreference
import com.example.util.WebhookDispatchResult
import com.example.util.WhatsAppTelegramNotifier

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutomationIntegrationSheet(
    inks: List<InkCartridge>,
    initialChannel: NotifyChannelPreference,
    initialWaPhone: String,
    initialBotToken: String,
    initialChatId: String,
    initialNotifyLowStock: Boolean,
    initialNotifyApproval: Boolean,
    initialWebhookEnabled: Boolean,
    initialWebhookUrl: String,
    initialWebhookSecret: String,
    lastWebhookStatus: String,
    webhookLogs: List<WebhookDispatchResult>,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSaveNotificationSettings: (
        channel: NotifyChannelPreference,
        waPhone: String,
        botToken: String,
        chatId: String,
        lowStock: Boolean,
        approval: Boolean
    ) -> Unit,
    onSendTelegramLowStockNow: () -> Unit,
    onSaveWebhookSettings: (enabled: Boolean, url: String, secret: String) -> Unit,
    onTestWebhook: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var channel by remember { mutableStateOf(initialChannel) }
    var waPhone by remember { mutableStateOf(initialWaPhone) }
    var botToken by remember { mutableStateOf(initialBotToken) }
    var chatId by remember { mutableStateOf(initialChatId) }
    var notifyLow by remember { mutableStateOf(initialNotifyLowStock) }
    var notifyApproval by remember { mutableStateOf(initialNotifyApproval) }

    var webhookEnabled by remember { mutableStateOf(initialWebhookEnabled) }
    var webhookUrl by remember { mutableStateOf(initialWebhookUrl) }
    var webhookSecret by remember { mutableStateOf(initialWebhookSecret) }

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
                Icon(Icons.Outlined.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Notifikasi WA/Telegram & Webhook", style = MaterialTheme.typography.headlineSmall)
            }

            // #28 WhatsApp / Telegram Alerts
            Surface(
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Notifikasi Otomatis WhatsApp / Telegram (#28)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        NotifyChannelPreference.entries.forEach { opt ->
                            FilterChip(
                                selected = channel == opt,
                                onClick = { channel = opt },
                                label = { Text(opt.label) }
                            )
                        }
                    }

                    if (channel == NotifyChannelPreference.WHATSAPP) {
                        OutlinedTextField(
                            value = waPhone,
                            onValueChange = { if (it.length <= 24) waPhone = it },
                            label = { Text("Nomor WhatsApp Tujuan (misal 0812xxxx)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("wa_notify_phone_input")
                        )
                    } else if (channel == NotifyChannelPreference.TELEGRAM) {
                        OutlinedTextField(
                            value = botToken,
                            onValueChange = { if (it.length <= 120) botToken = it },
                            label = { Text("Telegram Bot Token (@BotFather)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("telegram_token_input")
                        )
                        OutlinedTextField(
                            value = chatId,
                            onValueChange = { if (it.length <= 40) chatId = it },
                            label = { Text("Telegram Chat ID / Group ID") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().testTag("telegram_chat_id_input")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Kirim peringatan otomatis saat stok menipis", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Switch(checked = notifyLow, onCheckedChange = { notifyLow = it })
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Kirim ringkasan saat permintaan keluar diajukan", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                        Switch(checked = notifyApproval, onCheckedChange = { notifyApproval = it })
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                onSaveNotificationSettings(channel, waPhone, botToken, chatId, notifyLow, notifyApproval)
                            },
                            modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("save_notify_settings_button")
                        ) {
                            Text("Simpan Notifikasi")
                        }
                        OutlinedButton(
                            onClick = {
                                val msg = WhatsAppTelegramNotifier.buildLowStockMessage(inks)
                                if (channel == NotifyChannelPreference.TELEGRAM && botToken.isNotBlank() && chatId.isNotBlank()) {
                                    onSaveNotificationSettings(channel, waPhone, botToken, chatId, notifyLow, notifyApproval)
                                    onSendTelegramLowStockNow()
                                } else {
                                    WhatsAppTelegramNotifier.openWhatsAppChat(context, waPhone, msg)
                                }
                            },
                            enabled = !isSubmitting,
                            modifier = Modifier.weight(1f).minimumInteractiveComponentSize()
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (channel == NotifyChannelPreference.TELEGRAM) "Tes Bot" else "Kirim WA")
                        }
                    }
                }
            }

            // #31 External API / Webhook Integration
            Surface(
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Outlined.Hub, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text("API / Webhook Eksternal (#31)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                        Switch(checked = webhookEnabled, onCheckedChange = { webhookEnabled = it })
                    }

                    Text(
                        text = "Setiap transaksi stok, transfer gudang, atau peminjaman akan mengirim HTTP POST JSON ke endpoint ERP/Slack/Discord/Sheets Anda.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedTextField(
                        value = webhookUrl,
                        onValueChange = { if (it.length <= 300) webhookUrl = it },
                        label = { Text("URL Webhook (https://...)") },
                        placeholder = { Text("https://api.perusahaan.co.id/webhook/stok") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("webhook_url_input")
                    )
                    OutlinedTextField(
                        value = webhookSecret,
                        onValueChange = { if (it.length <= 120) webhookSecret = it },
                        label = { Text("Bearer Token / Secret Header (Opsional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (lastWebhookStatus.isNotBlank()) {
                        Text("Status terakhir: $lastWebhookStatus", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { onSaveWebhookSettings(webhookEnabled, webhookUrl, webhookSecret) },
                            modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("save_webhook_button")
                        ) {
                            Text("Simpan Webhook")
                        }
                        OutlinedButton(
                            onClick = {
                                onSaveWebhookSettings(webhookEnabled, webhookUrl, webhookSecret)
                                onTestWebhook()
                            },
                            enabled = !isSubmitting && webhookUrl.isNotBlank(),
                            modifier = Modifier.weight(1f).minimumInteractiveComponentSize().testTag("test_webhook_button")
                        ) {
                            Text("Tes PING")
                        }
                    }

                    if (webhookLogs.isNotEmpty()) {
                        HorizontalDivider()
                        Text("Log Pengiriman Terbaru", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        webhookLogs.take(5).forEach { entry ->
                            Text(
                                text = "• ${entry.eventName}: ${entry.message}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (entry.success) StatusAvailable else StatusEmpty
                            )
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
