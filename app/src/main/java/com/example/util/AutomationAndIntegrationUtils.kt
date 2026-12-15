package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import com.example.data.model.InkCalculator
import com.example.data.model.InkCartridge
import com.example.data.model.InkColorType
import com.example.data.model.StockStatus
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

// --- #29 Voice Command Parser ---

enum class VoiceCommandAction(val label: String) {
    ADD_STOCK("Tambah Stok"),
    REMOVE_STOCK("Keluarkan Stok"),
    SEARCH("Cari Barang")
}

data class ParsedVoiceCommand(
    val action: VoiceCommandAction,
    val quantity: Int,
    val query: String,
    val rawSpokenText: String
)

object VoiceCommandParser {

    private val addKeywords = listOf("tambah", "tambahkan", "masuk", "restock", "isi", "plus")
    private val removeKeywords = listOf("keluar", "keluarkan", "kurang", "kurangi", "ambil", "pakai", "cetak", "minus")
    private val unitFillers = setOf(
        "botol", "btl", "pcs", "unit", "buah", "dus", "box", "kotak",
        "tinta", "stok", "stock", "ke", "dari", "untuk", "warna"
    )
    private val numberWords = mapOf(
        "satu" to 1,
        "dua" to 2,
        "tiga" to 3,
        "empat" to 4,
        "lima" to 5,
        "enam" to 6,
        "tujuh" to 7,
        "delapan" to 8,
        "sembilan" to 9,
        "sepuluh" to 10
    )

    fun parse(rawText: String): ParsedVoiceCommand {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty()) {
            return ParsedVoiceCommand(VoiceCommandAction.SEARCH, 1, "", rawText)
        }
        val tokens = trimmed.lowercase()
            .replace(Regex("[^a-z0-9\\s/-]"), " ")
            .split(Regex("\\s+"))
            .filter { it.isNotBlank() }

        val firstAction = when {
            tokens.any { it in addKeywords } -> VoiceCommandAction.ADD_STOCK
            tokens.any { it in removeKeywords } -> VoiceCommandAction.REMOVE_STOCK
            else -> VoiceCommandAction.SEARCH
        }

        if (firstAction == VoiceCommandAction.SEARCH) {
            return ParsedVoiceCommand(
                action = VoiceCommandAction.SEARCH,
                quantity = 1,
                query = trimmed,
                rawSpokenText = rawText
            )
        }

        var detectedQty = 1
        var qtyTokenIndex = -1
        for ((index, token) in tokens.withIndex()) {
            val numeric = token.toIntOrNull()
            if (numeric != null && numeric in 1..500 && !looksLikeInkCode(token)) {
                detectedQty = numeric
                qtyTokenIndex = index
                break
            }
            val wordQty = numberWords[token]
            if (wordQty != null) {
                detectedQty = wordQty
                qtyTokenIndex = index
                break
            }
        }

        val queryTokens = tokens.filterIndexed { index, token ->
            index != qtyTokenIndex &&
                token !in addKeywords &&
                token !in removeKeywords &&
                token !in unitFillers
        }
        val cleanQuery = queryTokens.joinToString(" ").trim()

        return ParsedVoiceCommand(
            action = firstAction,
            quantity = detectedQty.coerceIn(1, 500),
            query = cleanQuery.ifBlank { trimmed },
            rawSpokenText = rawText
        )
    }

    private fun looksLikeInkCode(token: String): Boolean {
        // Common ink numbers like 003, 001, 008, 664, 673, 774 shouldn't be mistaken for quantities if leading zero
        return (token.startsWith("0") && token.length >= 3) || token.toIntOrNull()?.let { it >= 500 } == true
    }

    fun matchBestInks(query: String, inks: List<InkCartridge>): List<InkCartridge> {
        val terms = query.lowercase().split(Regex("\\s+")).filter { it.isNotBlank() }
        if (terms.isEmpty()) return inks
        return inks.mapNotNull { ink ->
            val haystack = listOf(
                ink.brand,
                ink.printerModel,
                ink.inkCode,
                ink.resolvedColor.displayName,
                ink.resolvedColor.shortCode,
                ink.barcodeSku,
                ink.effectiveSku(),
                ink.division,
                ink.rackLocation,
                ink.effectiveWarehouse()
            ).joinToString(" ").lowercase()

            var score = 0
            terms.forEach { term ->
                if (ink.inkCode.equals(term, ignoreCase = true) || ink.effectiveSku().equals(term, ignoreCase = true)) {
                    score += 4
                } else if (haystack.contains(term)) {
                    score += 1
                }
            }
            if (score > 0) ink to score else null
        }.sortedByDescending { it.second }.map { it.first }
    }
}

// --- #30 Scan Nota / Surat Jalan Otomatis (ML Kit OCR + Parser) ---

data class OcrMatchedLine(
    val ink: InkCartridge,
    val detectedQty: Int,
    val rawLine: String
)

object InvoiceOcrParser {

    private val colorAliasMap = mapOf(
        InkColorType.BLACK to listOf("black", "hitam", "bk", "blk"),
        InkColorType.CYAN to listOf("cyan", "biru", "cyn"),
        InkColorType.MAGENTA to listOf("magenta", "merah", "pink", "mgt"),
        InkColorType.YELLOW to listOf("yellow", "kuning", "ylw"),
        InkColorType.PHOTO_BLACK to listOf("photo black", "pb", "pk"),
        InkColorType.TRICOLOR to listOf("tri", "tricolor", "color", "cmy")
    )

    suspend fun recognizeTextFromUri(context: Context, uri: Uri): Result<String> {
        return try {
            val image = withContext(Dispatchers.IO) {
                InputImage.fromFilePath(context.applicationContext, uri)
            }
            processInputImage(image)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun recognizeTextFromBitmap(bitmap: Bitmap): Result<String> {
        return try {
            val image = InputImage.fromBitmap(bitmap, 0)
            processInputImage(image)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun processInputImage(image: InputImage): Result<String> =
        suspendCancellableCoroutine { continuation ->
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    recognizer.close()
                    if (continuation.isActive) {
                        continuation.resume(Result.success(visionText.text))
                    }
                }
                .addOnFailureListener { error ->
                    recognizer.close()
                    if (continuation.isActive) {
                        continuation.resume(Result.failure(error))
                    }
                }
        }

    fun parseInvoiceLines(rawText: String, inks: List<InkCartridge>): List<OcrMatchedLine> {
        if (rawText.isBlank() || inks.isEmpty()) return emptyList()
        val lines = rawText.lines().map { it.trim() }.filter { it.length >= 3 }
        val aggregated = linkedMapOf<String, OcrMatchedLine>()

        for (line in lines) {
            val matchedInk = matchLineToInk(line, inks) ?: continue
            val qty = extractQuantityFromLine(line, matchedInk)
            val existing = aggregated[matchedInk.id]
            if (existing == null) {
                aggregated[matchedInk.id] = OcrMatchedLine(
                    ink = matchedInk,
                    detectedQty = qty,
                    rawLine = line.take(120)
                )
            } else {
                aggregated[matchedInk.id] = existing.copy(
                    detectedQty = (existing.detectedQty + qty).coerceIn(1, 1000)
                )
            }
        }
        return aggregated.values.toList()
    }

    private fun matchLineToInk(line: String, inks: List<InkCartridge>): InkCartridge? {
        val lower = line.lowercase()
        val exactSkuMatch = inks.firstOrNull { ink ->
            val sku = ink.effectiveSku().lowercase()
            val barcode = ink.barcodeSku.trim().lowercase()
            (barcode.length >= 4 && lower.contains(barcode)) ||
                (sku.length >= 4 && lower.contains(sku))
        }
        if (exactSkuMatch != null) return exactSkuMatch

        val candidatesByCode = inks.filter { ink ->
            val code = ink.inkCode.trim().lowercase()
            code.length >= 2 && Regex("\\b${Regex.escape(code)}\\b").containsMatchIn(lower)
        }
        if (candidatesByCode.isEmpty()) return null
        if (candidatesByCode.size == 1) return candidatesByCode.first()

        // Disambiguate by color cue if multiple inks share same code (e.g. Epson 003 C/M/Y/K)
        val colorScored = candidatesByCode.maxByOrNull { ink ->
            val aliases = colorAliasMap[ink.resolvedColor].orEmpty()
            var score = 0
            if (aliases.any { alias -> Regex("\\b${Regex.escape(alias)}\\b").containsMatchIn(lower) }) {
                score += 5
            }
            if (lower.contains(ink.brand.lowercase())) score += 2
            if (lower.contains(ink.printerModel.lowercase())) score += 2
            score
        }
        return colorScored
    }

    private fun extractQuantityFromLine(line: String, matchedInk: InkCartridge): Int {
        val withoutPrice = line.replace(Regex("rp\\s*[0-9.,]+", RegexOption.IGNORE_CASE), " ")
        val explicitQtyRegex = Regex(
            "(?:qty|jml|jumlah|x)\\s*[:=]?\\s*(\\d{1,3})|(\\d{1,3})\\s*(?:x|pcs|btl|botol|unit|dus|box)\\b",
            RegexOption.IGNORE_CASE
        )
        val explicitMatch = explicitQtyRegex.find(withoutPrice)
        if (explicitMatch != null) {
            val rawNum = explicitMatch.groupValues[1].ifBlank { explicitMatch.groupValues[2] }
            rawNum.toIntOrNull()?.takeIf { it in 1..500 }?.let { return it }
        }

        val cleanedLine = withoutPrice
            .replace(matchedInk.inkCode, " ", ignoreCase = true)
            .replace(matchedInk.effectiveSku(), " ", ignoreCase = true)
        val trailingInt = Regex("\\b(\\d{1,3})\\b")
            .findAll(cleanedLine)
            .mapNotNull { it.groupValues[1].toIntOrNull() }
            .filter { it in 1..200 }
            .lastOrNull()

        return trailingInt ?: 1
    }
}

// --- #31 External API / Webhook Dispatcher ---

data class WebhookDispatchResult(
    val success: Boolean,
    val statusCode: Int,
    val eventName: String,
    val message: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

object WebhookDispatcher {

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .writeTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    suspend fun dispatchEvent(
        webhookUrl: String,
        webhookSecret: String,
        eventName: String,
        actorName: String,
        actorRole: String,
        itemLabel: String,
        sku: String = "",
        warehouse: String = "",
        deltaBottles: Long = 0L,
        currentStockBottles: Long = 0L,
        notes: String = ""
    ): WebhookDispatchResult = withContext(Dispatchers.IO) {
        val cleanUrl = webhookUrl.trim()
        if (!cleanUrl.startsWith("https://", ignoreCase = true) &&
            !cleanUrl.startsWith("http://", ignoreCase = true)
        ) {
            return@withContext WebhookDispatchResult(
                success = false,
                statusCode = 0,
                eventName = eventName,
                message = "URL Webhook harus diawali http:// atau https://"
            )
        }

        val payloadJson = JSONObject().apply {
            put("app", "TintaStok LIXIL")
            put("event", eventName)
            put("timestampMillis", System.currentTimeMillis())
            put("actorName", actorName)
            put("actorRole", actorRole)
            put("itemLabel", itemLabel)
            put("sku", sku)
            put("warehouse", warehouse)
            put("deltaBottles", deltaBottles)
            put("currentStockBottles", currentStockBottles)
            put("notes", notes)
        }.toString()

        try {
            val body = payloadJson.toRequestBody("application/json; charset=utf-8".toMediaType())
            val reqBuilder = Request.Builder()
                .url(cleanUrl)
                .post(body)
                .header("Content-Type", "application/json")
                .header("X-TintaStok-Event", eventName)

            val secret = webhookSecret.trim()
            if (secret.isNotEmpty()) {
                reqBuilder.header("Authorization", "Bearer $secret")
                reqBuilder.header("X-Webhook-Secret", secret)
            }

            client.newCall(reqBuilder.build()).execute().use { response ->
                val ok = response.isSuccessful
                WebhookDispatchResult(
                    success = ok,
                    statusCode = response.code,
                    eventName = eventName,
                    message = if (ok) "HTTP ${response.code} terkirim" else "HTTP ${response.code}: ${response.message}"
                )
            }
        } catch (e: Exception) {
            WebhookDispatchResult(
                success = false,
                statusCode = 0,
                eventName = eventName,
                message = e.localizedMessage ?: "Gagal menghubungi endpoint webhook"
            )
        }
    }
}

// --- #28 WhatsApp & Telegram Automatic Notification Helper ---

object WhatsAppTelegramNotifier {

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    fun normalizeIndonesianPhone(rawPhone: String): String {
        val digits = rawPhone.filter { it.isDigit() }
        return when {
            digits.startsWith("0") -> "62" + digits.drop(1)
            digits.startsWith("8") -> "62$digits"
            else -> digits
        }
    }

    fun buildLowStockMessage(inks: List<InkCartridge>, warehouseFilter: String? = null): String {
        val critical = inks.filter {
            val status = InkCalculator.stockStatus(it)
            (status == StockStatus.HABIS || status == StockStatus.MENIPIS) &&
                (warehouseFilter == null || it.effectiveWarehouse().equals(warehouseFilter, ignoreCase = true))
        }
        return if (critical.isEmpty()) {
            "TintaStok LIXIL: Semua stok tinta dalam kondisi aman."
        } else {
            buildString {
                appendLine("*[PERINGATAN STOK TINTASTOK LIXIL]*")
                appendLine("${critical.size} item tinta menipis/habis:")
                critical.take(15).forEachIndexed { idx, ink ->
                    val status = InkCalculator.stockStatus(ink).label
                    appendLine(
                        "${idx + 1}. ${ink.brand} ${ink.inkCode} (${ink.resolvedColor.shortCode}) " +
                            "• ${ink.effectiveWarehouse()} • Sisa ${ink.stockBottles} ${InkCalculator.effectiveBaseUnit(ink)} [$status]"
                    )
                }
            }.trim()
        }
    }

    fun openWhatsAppChat(context: Context, phone: String, message: String): Boolean {
        return try {
            val encoded = URLEncoder.encode(message, "UTF-8")
            val normalized = normalizeIndonesianPhone(phone)
            val url = if (normalized.length >= 8) {
                "https://wa.me/$normalized?text=$encoded"
            } else {
                "https://wa.me/?text=$encoded"
            }
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            shareFallback(context, message)
        }
    }

    fun openTelegramShare(context: Context, message: String): Boolean {
        return try {
            val encoded = URLEncoder.encode(message, "UTF-8")
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/share/url?url=&text=$encoded")).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            shareFallback(context, message)
        }
    }

    private fun shareFallback(context: Context, message: String): Boolean {
        return try {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
            }
            context.startActivity(Intent.createChooser(sendIntent, "Kirim Notifikasi").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (_: Exception) {
            false
        }
    }

    suspend fun sendTelegramBotMessage(
        botToken: String,
        chatId: String,
        message: String
    ): Result<String> = withContext(Dispatchers.IO) {
        val cleanToken = botToken.trim()
        val cleanChat = chatId.trim()
        if (cleanToken.isEmpty() || cleanChat.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Bot Token dan Chat ID Telegram wajib diisi."))
        }
        try {
            val json = JSONObject().apply {
                put("chat_id", cleanChat)
                put("text", message.take(3900))
            }.toString()
            val body = json.toRequestBody("application/json; charset=utf-8".toMediaType())
            val req = Request.Builder()
                .url("https://api.telegram.org/bot$cleanToken/sendMessage")
                .post(body)
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) {
                    Result.success("Terkirim ke Telegram Chat $cleanChat")
                } else {
                    Result.failure(IllegalStateException("Telegram HTTP ${resp.code}: ${resp.message}"))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
