package com.example.util

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeModePreference(val label: String) {
    SYSTEM("Ikuti Sistem"),
    LIGHT("Mode Terang"),
    DARK("Mode Gelap");

    companion object {
        fun fromRaw(raw: String?): ThemeModePreference =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

enum class BackupSchedulePreference(val label: String, val intervalMillis: Long) {
    OFF("Nonaktif", 0L),
    DAILY("Setiap Hari", 86_400_000L),
    WEEKLY("Setiap Minggu", 7L * 86_400_000L);

    companion object {
        fun fromRaw(raw: String?): BackupSchedulePreference =
            entries.firstOrNull { it.name == raw } ?: DAILY
    }
}

enum class NotifyChannelPreference(val label: String) {
    OFF("Nonaktif"),
    WHATSAPP("WhatsApp"),
    TELEGRAM("Telegram Bot");

    companion object {
        fun fromRaw(raw: String?): NotifyChannelPreference =
            entries.firstOrNull { it.name == raw } ?: OFF
    }
}

class AppSettingsManager(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _themeMode = MutableStateFlow(
        ThemeModePreference.fromRaw(prefs.getString(KEY_THEME_MODE, ThemeModePreference.SYSTEM.name))
    )
    val themeMode: StateFlow<ThemeModePreference> = _themeMode.asStateFlow()

    private val _backupSchedule = MutableStateFlow(
        BackupSchedulePreference.fromRaw(prefs.getString(KEY_BACKUP_SCHEDULE, BackupSchedulePreference.DAILY.name))
    )
    val backupSchedule: StateFlow<BackupSchedulePreference> = _backupSchedule.asStateFlow()

    private val _lastBackupAtMillis = MutableStateFlow(prefs.getLong(KEY_LAST_BACKUP_MILLIS, 0L))
    val lastBackupAtMillis: StateFlow<Long> = _lastBackupAtMillis.asStateFlow()

    private val _notifyChannel = MutableStateFlow(
        NotifyChannelPreference.fromRaw(prefs.getString(KEY_NOTIFY_CHANNEL, NotifyChannelPreference.OFF.name))
    )
    val notifyChannel: StateFlow<NotifyChannelPreference> = _notifyChannel.asStateFlow()

    private val _whatsappPhone = MutableStateFlow(prefs.getString(KEY_WHATSAPP_PHONE, "").orEmpty())
    val whatsappPhone: StateFlow<String> = _whatsappPhone.asStateFlow()

    private val _telegramBotToken = MutableStateFlow(prefs.getString(KEY_TELEGRAM_BOT_TOKEN, "").orEmpty())
    val telegramBotToken: StateFlow<String> = _telegramBotToken.asStateFlow()

    private val _telegramChatId = MutableStateFlow(prefs.getString(KEY_TELEGRAM_CHAT_ID, "").orEmpty())
    val telegramChatId: StateFlow<String> = _telegramChatId.asStateFlow()

    private val _notifyOnLowStock = MutableStateFlow(prefs.getBoolean(KEY_NOTIFY_LOW_STOCK, true))
    val notifyOnLowStock: StateFlow<Boolean> = _notifyOnLowStock.asStateFlow()

    private val _notifyOnApproval = MutableStateFlow(prefs.getBoolean(KEY_NOTIFY_APPROVAL, true))
    val notifyOnApproval: StateFlow<Boolean> = _notifyOnApproval.asStateFlow()

    private val _webhookEnabled = MutableStateFlow(prefs.getBoolean(KEY_WEBHOOK_ENABLED, false))
    val webhookEnabled: StateFlow<Boolean> = _webhookEnabled.asStateFlow()

    private val _webhookUrl = MutableStateFlow(prefs.getString(KEY_WEBHOOK_URL, "").orEmpty())
    val webhookUrl: StateFlow<String> = _webhookUrl.asStateFlow()

    private val _webhookSecret = MutableStateFlow(prefs.getString(KEY_WEBHOOK_SECRET, "").orEmpty())
    val webhookSecret: StateFlow<String> = _webhookSecret.asStateFlow()

    private val _lastWebhookStatus = MutableStateFlow(prefs.getString(KEY_LAST_WEBHOOK_STATUS, "").orEmpty())
    val lastWebhookStatus: StateFlow<String> = _lastWebhookStatus.asStateFlow()

    private val _appsScriptUrl = MutableStateFlow(
        prefs.getString(KEY_APPS_SCRIPT_URL, "").orEmpty().ifBlank { com.example.data.model.LixilSheetConfig.APPS_SCRIPT_URL }
    )
    val appsScriptUrl: StateFlow<String> = _appsScriptUrl.asStateFlow()

    fun setAppsScriptUrl(url: String) {
        val clean = url.trim().take(300)
        prefs.edit().putString(KEY_APPS_SCRIPT_URL, clean).apply()
        _appsScriptUrl.value = clean.ifBlank { com.example.data.model.LixilSheetConfig.APPS_SCRIPT_URL }
    }

    fun setThemeMode(mode: ThemeModePreference) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
        _themeMode.value = mode
    }

    fun setBackupSchedule(schedule: BackupSchedulePreference) {
        prefs.edit().putString(KEY_BACKUP_SCHEDULE, schedule.name).apply()
        _backupSchedule.value = schedule
    }

    fun recordBackupTimestamp(timestampMillis: Long = System.currentTimeMillis()) {
        prefs.edit().putLong(KEY_LAST_BACKUP_MILLIS, timestampMillis).apply()
        _lastBackupAtMillis.value = timestampMillis
    }

    fun isScheduledBackupDue(nowMillis: Long = System.currentTimeMillis()): Boolean {
        val schedule = _backupSchedule.value
        if (schedule == BackupSchedulePreference.OFF) return false
        val last = _lastBackupAtMillis.value
        if (last <= 0L) return true
        return (nowMillis - last) >= schedule.intervalMillis
    }

    fun updateNotificationSettings(
        channel: NotifyChannelPreference,
        whatsappPhone: String,
        telegramBotToken: String,
        telegramChatId: String,
        notifyOnLowStock: Boolean,
        notifyOnApproval: Boolean
    ) {
        val cleanPhone = whatsappPhone.trim().take(30)
        val cleanToken = telegramBotToken.trim().take(120)
        val cleanChatId = telegramChatId.trim().take(40)
        prefs.edit()
            .putString(KEY_NOTIFY_CHANNEL, channel.name)
            .putString(KEY_WHATSAPP_PHONE, cleanPhone)
            .putString(KEY_TELEGRAM_BOT_TOKEN, cleanToken)
            .putString(KEY_TELEGRAM_CHAT_ID, cleanChatId)
            .putBoolean(KEY_NOTIFY_LOW_STOCK, notifyOnLowStock)
            .putBoolean(KEY_NOTIFY_APPROVAL, notifyOnApproval)
            .apply()
        _notifyChannel.value = channel
        _whatsappPhone.value = cleanPhone
        _telegramBotToken.value = cleanToken
        _telegramChatId.value = cleanChatId
        _notifyOnLowStock.value = notifyOnLowStock
        _notifyOnApproval.value = notifyOnApproval
    }

    fun updateWebhookSettings(
        enabled: Boolean,
        url: String,
        secret: String
    ) {
        val cleanUrl = url.trim().take(300)
        val cleanSecret = secret.trim().take(120)
        prefs.edit()
            .putBoolean(KEY_WEBHOOK_ENABLED, enabled)
            .putString(KEY_WEBHOOK_URL, cleanUrl)
            .putString(KEY_WEBHOOK_SECRET, cleanSecret)
            .apply()
        _webhookEnabled.value = enabled
        _webhookUrl.value = cleanUrl
        _webhookSecret.value = cleanSecret
    }

    fun recordWebhookStatus(status: String) {
        val clean = status.trim().take(200)
        prefs.edit().putString(KEY_LAST_WEBHOOK_STATUS, clean).apply()
        _lastWebhookStatus.value = clean
    }

    companion object {
        private const val PREFS_NAME = "tintastok_settings"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_BACKUP_SCHEDULE = "backup_schedule"
        private const val KEY_LAST_BACKUP_MILLIS = "last_backup_millis"
        private const val KEY_NOTIFY_CHANNEL = "notify_channel"
        private const val KEY_WHATSAPP_PHONE = "whatsapp_phone"
        private const val KEY_TELEGRAM_BOT_TOKEN = "telegram_bot_token"
        private const val KEY_TELEGRAM_CHAT_ID = "telegram_chat_id"
        private const val KEY_NOTIFY_LOW_STOCK = "notify_on_low_stock"
        private const val KEY_NOTIFY_APPROVAL = "notify_on_approval"
        private const val KEY_WEBHOOK_ENABLED = "webhook_enabled"
        private const val KEY_WEBHOOK_URL = "webhook_url"
        private const val KEY_WEBHOOK_SECRET = "webhook_secret"
        private const val KEY_LAST_WEBHOOK_STATUS = "last_webhook_status"
        private const val KEY_APPS_SCRIPT_URL = "apps_script_url"
    }
}
