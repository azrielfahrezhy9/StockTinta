package com.example.data.remote

import com.example.data.model.InkColorType
import com.example.data.model.InkFormulaType
import com.example.data.model.LixilSheetConfig
import com.example.data.model.SheetRowImport
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

class SpreadsheetSyncService(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
) {
    suspend fun pushItemToAppsScript(
        scriptUrl: String = LixilSheetConfig.APPS_SCRIPT_URL,
        brand: String,
        printerModel: String,
        inkCode: String,
        colorType: String,
        inkType: String,
        division: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val cleanUrl = scriptUrl.trim().ifBlank { LixilSheetConfig.APPS_SCRIPT_URL }
            val apiKey = LixilSheetConfig.APPS_SCRIPT_API_KEY.ifBlank { "lixil_secure_key_2026" }
            val encodedBrand = java.net.URLEncoder.encode(brand, "UTF-8")
            val encodedPrinter = java.net.URLEncoder.encode(printerModel, "UTF-8")
            val encodedCode = java.net.URLEncoder.encode(inkCode, "UTF-8")
            val encodedColor = java.net.URLEncoder.encode(colorType, "UTF-8")
            val encodedType = java.net.URLEncoder.encode(inkType, "UTF-8")
            val encodedDiv = java.net.URLEncoder.encode(division, "UTF-8")

            val url = "$cleanUrl?action=create&api_key=$apiKey&merek=$encodedBrand&tipe_printer=$encodedPrinter&kode_tinta=$encodedCode&warna=$encodedColor&jenis_tinta=$encodedType&departemen=$encodedDiv"

            val request = Request.Builder()
                .url(url)
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val responseBody = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    Result.success(Unit)
                } else {
                    Result.failure(IllegalStateException("Gagal push ke Google Sheet (HTTP ${response.code}): $responseBody"))
                }
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchFromGoogleSheet(
        spreadsheetId: String = LixilSheetConfig.SPREADSHEET_ID,
        headerRow: Int = LixilSheetConfig.HEADER_ROW,
        dataStartRow: Int = LixilSheetConfig.DATA_START_ROW
    ): Result<List<SheetRowImport>> = withContext(Dispatchers.IO) {
        try {
            val cleanId = spreadsheetId.trim()
            require(cleanId.isNotBlank()) { "Spreadsheet ID tidak boleh kosong." }

            val url = "https://docs.google.com/spreadsheets/d/$cleanId/gviz/tq?tqx=out:json&range=A$headerRow:Z500"
            val request = Request.Builder().url(url).get().build()

            client.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Gagal mengakses Google Sheet (HTTP ${response.code}). Pastikan akses sheet disetel ke 'Siapa saja yang memiliki link'.")
                    )
                }
                if (body.contains("<html", ignoreCase = true) || body.contains("accounts.google.com")) {
                    return@withContext Result.failure(
                        IllegalStateException("Google Sheet bersifat privat/memerlukan login Workspace. Aktifkan 'Siapa saja yang memiliki link' atau tempel data tabel langsung.")
                    )
                }
                val parsed = parseGvizResponse(body, dataStartRow)
                Result.success(parsed)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchFromAppsScriptJson(scriptUrl: String): Result<List<SheetRowImport>> =
        withContext(Dispatchers.IO) {
            try {
                val cleanUrl = scriptUrl.trim()
                require(cleanUrl.startsWith("https://")) { "URL Apps Script harus diawali https://" }

                val request = Request.Builder().url(cleanUrl).get().build()
                client.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty().trim()
                    if (!response.isSuccessful) {
                        return@withContext Result.failure(
                            IllegalStateException("Apps Script mengembalikan HTTP ${response.code}.")
                        )
                    }
                    if (!body.startsWith("{") && !body.startsWith("[")) {
                        return@withContext Result.failure(
                            IllegalStateException("URL Web App mengembalikan halaman HTML, bukan JSON. Gunakan Sinkronisasi Spreadsheet ID atau tempel data tabel.")
                        )
                    }
                    val parsed = parseAppsScriptJson(body)
                    Result.success(parsed)
                }
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    companion object {

        fun isExcludedSheetHeader(label: String?): Boolean {
            val clean = label.orEmpty().trim().lowercase()
            if (clean.isEmpty()) return true
            if (clean == "no" || clean == "nomor") return true
            if (
                clean.startsWith("daftar") ||
                clean.startsWith("data inventaris") ||
                clean.contains("inventaris kode tinta")
            ) {
                return true
            }
            return false
        }

        fun parseGvizResponse(rawBody: String, dataStartRow: Int = LixilSheetConfig.DATA_START_ROW): List<SheetRowImport> {
            val startIdx = rawBody.indexOf('{')
            val endIdx = rawBody.lastIndexOf('}')
            if (startIdx < 0 || endIdx <= startIdx) {
                throw IllegalArgumentException("Format respons Google Sheets tidak dikenali.")
            }
            val json = SimpleJsonParser.parseObject(rawBody.substring(startIdx, endIdx + 1))
            val status = json["status"]?.toString().orEmpty()
            if (status == "error") {
                val errors = json["errors"] as? List<*>
                val firstErr = errors?.firstOrNull() as? Map<*, *>
                val msg = firstErr?.get("detailed_message")?.toString()
                    ?: "Gagal membaca data Google Sheet."
                throw IllegalStateException(msg)
            }

            val table = json["table"] as? Map<*, *>
                ?: throw IllegalStateException("Tabel Google Sheet kosong.")
            val colsList = table["cols"] as? List<*> ?: return emptyList()
            val rowsList = table["rows"] as? List<*> ?: return emptyList()

            val headers = MutableList(colsList.size) { idx ->
                val colMap = colsList[idx] as? Map<*, *>
                val label = colMap?.get("label")?.toString().orEmpty().trim()
                label.ifBlank { "Kolom ${idx + 1}" }
            }

            var dataRowOffset = 0
            if (rowsList.isNotEmpty() && headers.all { it.startsWith("Kolom ") }) {
                val firstRowMap = rowsList[0] as? Map<*, *>
                val firstRowCells = firstRowMap?.get("c") as? List<*>
                if (firstRowCells != null) {
                    for (c in 0 until minOf(headers.size, firstRowCells.size)) {
                        val v = extractCellText(firstRowCells[c] as? Map<*, *>)
                        if (v.isNotBlank()) headers[c] = v
                    }
                    dataRowOffset = 1
                }
            }

            val result = mutableListOf<SheetRowImport>()
            for (rIdx in dataRowOffset until rowsList.size) {
                val rowMap = rowsList[rIdx] as? Map<*, *> ?: continue
                val cells = rowMap["c"] as? List<*> ?: continue
                val cellValues = List(headers.size) { c ->
                    if (c < cells.size) extractCellText(cells[c] as? Map<*, *>) else ""
                }
                val rowImport = mapColumnsToRowImport(
                    rowId = (dataStartRow + (rIdx - dataRowOffset)).toLong(),
                    headers = headers,
                    values = cellValues
                )
                if (rowImport != null) result.add(rowImport)
            }
            return result
        }

        fun parseAppsScriptJson(rawJson: String): List<SheetRowImport> {
            val root = SimpleJsonParser.parseObject(rawJson)
            val rowsArray = root["rows"] as? List<*> ?: return emptyList()
            val list = mutableListOf<SheetRowImport>()
            for (i in rowsArray.indices) {
                val obj = rowsArray[i] as? Map<*, *> ?: continue
                val rowId = (obj["id"] as? Number)?.toLong() ?: (LixilSheetConfig.DATA_START_ROW + i).toLong()
                val merek = obj["merek"]?.toString().orEmpty().trim().ifBlank { "Epson" }
                val seri = (obj["tipe_printer"] ?: obj["seri"])?.toString().orEmpty().trim().ifBlank { "-" }
                val kode = (obj["kode_tinta"] ?: obj["kode"])?.toString().orEmpty().trim().ifBlank { "-" }
                val warnaRaw = obj["warna"]?.toString().orEmpty().trim()
                val jenisRaw = (obj["jenis_tinta"] ?: obj["jenis"])?.toString().orEmpty().trim()
                val divisi = (obj["departemen"] ?: obj["divisi"])?.toString().orEmpty().trim().ifBlank { "-" }

                val extraObj = obj["extra"] as? Map<*, *>
                var parsedStock: Long? = null
                val extraParts = mutableListOf<String>()
                if (extraObj != null) {
                    for ((rawKey, rawVal) in extraObj) {
                        val key = rawKey?.toString().orEmpty()
                        val value = rawVal?.toString().orEmpty().trim()
                        if (key.contains("stok", ignoreCase = true) || key.contains("qty", ignoreCase = true) || key.contains("jumlah", ignoreCase = true)) {
                            parsedStock = value.filter(Char::isDigit).toLongOrNull() ?: parsedStock
                        } else if (!isExcludedSheetHeader(key) && value.isNotBlank() && value != "-") {
                            val lower = key.lowercase()
                            if (lower !in listOf("merek", "seri", "kode", "warna", "jenis", "divisi", "lokasi")) {
                                extraParts.add("$key: $value")
                            }
                        }
                    }
                }

                list.add(
                    SheetRowImport(
                        rowId = rowId,
                        brand = merek.take(60),
                        printerModel = seri.take(80),
                        inkCode = kode.take(50),
                        colorType = InkColorType.parseFromSheetLabel(warnaRaw),
                        inkType = InkFormulaType.parseFromSheetLabel(jenisRaw),
                        division = divisi.take(60),
                        parsedStockBottles = parsedStock,
                        extraSummary = extraParts.joinToString(" • ").take(500)
                    )
                )
            }
            return list
        }

        fun parseDelimitedTableText(rawText: String): List<SheetRowImport> {
            val cleaned = rawText.removePrefix("\uFEFF")
            val lines = cleaned.lines()
                .map { it.trim() }
                .filter { it.isNotBlank() }
            if (lines.isEmpty()) return emptyList()

            val delimiter = when {
                lines.first().contains('\t') -> '\t'
                lines.first().contains(';') -> ';'
                else -> ','
            }

            val tokenized = lines.map { line ->
                parseCsvLine(line, delimiter)
            }

            val firstLineLower = tokenized.first().joinToString(" ").lowercase()
            val hasHeader = firstLineLower.contains("merek") ||
                firstLineLower.contains("seri") ||
                firstLineLower.contains("kode") ||
                firstLineLower.contains("warna") ||
                firstLineLower.contains("sku") ||
                firstLineLower.contains("barcode") ||
                firstLineLower.contains("printer")

            val headers = if (hasHeader) {
                tokenized.first()
            } else {
                listOf("No", "Merek", "Seri", "Kode", "Warna", "Jenis", "Divisi", "Stok")
            }

            val startIdx = if (hasHeader) 1 else 0
            val results = mutableListOf<SheetRowImport>()
            for (i in startIdx until tokenized.size) {
                val row = tokenized[i]
                val mapped = mapColumnsToRowImport(
                    rowId = (LixilSheetConfig.DATA_START_ROW + (i - startIdx)).toLong(),
                    headers = headers,
                    values = row
                )
                if (mapped != null) results.add(mapped)
            }
            return results
        }

        private fun mapColumnsToRowImport(
            rowId: Long,
            headers: List<String>,
            values: List<String>
        ): SheetRowImport? {
            val hasContent = values.drop(1).any { it.isNotBlank() && it != "-" }
            if (!hasContent) return null

            var merek = ""
            var seri = ""
            var kode = ""
            var warna = ""
            var jenis = ""
            var divisi = ""
            var sku = ""
            var rak = ""
            var baseUnit = "Botol"
            var packUnit = ""
            var unitsPerPack = 1L
            var batchCode = ""
            var expiryMillis = 0L
            var parsedPrice: Long? = null
            var parsedStock: Long? = null
            val extraParts = mutableListOf<String>()

            for (c in headers.indices) {
                val label = headers[c]
                val value = values.getOrNull(c).orEmpty().trim()
                if (isExcludedSheetHeader(label)) continue

                val lower = label.lowercase()
                when {
                    lower.contains("barcode") || lower.contains("sku") -> sku = value
                    lower.contains("rak") || lower.contains("rack") || lower.contains("gudang") -> rak = value
                    lower.contains("harga") || lower.contains("modal") || lower.contains("price") -> {
                        parsedPrice = value.filter(Char::isDigit).toLongOrNull() ?: parsedPrice
                    }
                    lower.contains("satuan kemasan") || lower.contains("pack") -> {
                        if (value.isNotBlank() && value != "-") packUnit = value
                    }
                    lower.contains("isi per") || lower.contains("konversi") -> {
                        unitsPerPack = value.filter(Char::isDigit).toLongOrNull()?.coerceIn(1L, 1000L) ?: 1L
                    }
                    lower.contains("satuan") || lower.contains("unit") -> {
                        if (value.isNotBlank() && value != "-") baseUnit = value
                    }
                    lower.contains("batch") || lower.contains("lot") -> {
                        if (value.isNotBlank() && value != "-") batchCode = value
                    }
                    lower.contains("exp") || lower.contains("kedaluwarsa") || lower.contains("kadaluarsa") -> {
                        expiryMillis = parseFlexibleExpiryMillis(value)
                    }
                    lower.contains("merek") -> merek = value
                    lower.contains("seri") || lower.contains("printer") || lower.contains("model") -> seri = value
                    lower.contains("kode") -> kode = value
                    lower.contains("warna") || lower.contains("color") -> warna = value
                    lower.contains("jenis") || lower.contains("tipe") -> jenis = value
                    lower.contains("divisi") || lower.contains("lokasi") -> divisi = value
                    lower.contains("stok") || lower.contains("qty") || lower.contains("jumlah") -> {
                        parsedStock = value.filter(Char::isDigit).toLongOrNull() ?: parsedStock
                    }
                    else -> {
                        if (value.isNotBlank() && value != "-") {
                            extraParts.add("$label: $value")
                        }
                    }
                }
            }

            if (merek.isBlank() && values.size > 1) merek = values[1]
            if (seri.isBlank() && values.size > 2) seri = values[2]
            if (kode.isBlank() && values.size > 3) kode = values[3]
            if (warna.isBlank() && values.size > 4) warna = values[4]
            if (jenis.isBlank() && values.size > 5) jenis = values[5]
            if (divisi.isBlank() && values.size > 6) divisi = values[6]

            val finalBrand = merek.ifBlank { "Epson" }.take(60)
            val finalSeri = seri.ifBlank { "-" }.take(80)
            val finalKode = kode.ifBlank { "-" }.take(50)
            if (finalSeri == "-" && finalKode == "-") return null

            return SheetRowImport(
                rowId = rowId,
                brand = finalBrand,
                printerModel = finalSeri,
                inkCode = finalKode,
                colorType = InkColorType.parseFromSheetLabel(warna),
                inkType = InkFormulaType.parseFromSheetLabel(jenis),
                division = divisi.ifBlank { "-" }.take(60),
                barcodeSku = sku.take(80),
                rackLocation = rak.take(80),
                unitPriceIdr = parsedPrice?.coerceIn(0L, 100000000L),
                parsedStockBottles = parsedStock,
                extraSummary = extraParts.joinToString(" • ").take(500),
                baseUnitName = baseUnit.take(30),
                packUnitName = packUnit.take(30),
                unitsPerPack = unitsPerPack,
                batchCode = batchCode.take(50),
                expiryDateMillis = expiryMillis
            )
        }

        private fun parseFlexibleExpiryMillis(raw: String): Long {
            val clean = raw.trim()
            if (clean.isEmpty() || clean == "-") return 0L
            val patterns = listOf("yyyy-MM-dd", "dd-MM-yyyy", "dd/MM/yyyy", "yyyy/MM/dd")
            for (p in patterns) {
                try {
                    val sdf = java.text.SimpleDateFormat(p, java.util.Locale.US).apply {
                        isLenient = false
                    }
                    val parsed = sdf.parse(clean)
                    if (parsed != null) return parsed.time
                } catch (_: Exception) {
                }
            }
            return 0L
        }

        private fun parseCsvLine(line: String, delimiter: Char): List<String> {
            val out = mutableListOf<String>()
            val current = StringBuilder()
            var inQuotes = false
            var i = 0
            while (i < line.length) {
                val ch = line[i]
                when {
                    ch == '"' -> {
                        if (inQuotes && i + 1 < line.length && line[i + 1] == '"') {
                            current.append('"')
                            i++
                        } else {
                            inQuotes = !inQuotes
                        }
                    }
                    ch == delimiter && !inQuotes -> {
                        out.add(current.toString().trim())
                        current.clear()
                    }
                    else -> current.append(ch)
                }
                i++
            }
            out.add(current.toString().trim())
            return out
        }

        private fun extractCellText(cellMap: Map<*, *>?): String {
            if (cellMap == null) return ""
            val formatted = cellMap["f"]?.toString().orEmpty().trim()
            if (formatted.isNotEmpty() && formatted != "null") return formatted
            val raw = cellMap["v"] ?: return ""
            return raw.toString().trim()
        }
    }
}

private object SimpleJsonParser {

    fun parseObject(json: String): Map<String, Any?> {
        val state = Cursor(json)
        state.skipWhitespace()
        val parsed = state.readValue()
        @Suppress("UNCHECKED_CAST")
        return parsed as? Map<String, Any?>
            ?: throw IllegalArgumentException("JSON root harus berupa object.")
    }

    private class Cursor(private val input: String) {
        private var pos = 0

        fun skipWhitespace() {
            while (pos < input.length && input[pos].isWhitespace()) pos++
        }

        fun readValue(): Any? {
            skipWhitespace()
            if (pos >= input.length) throw IllegalArgumentException("JSON berakhir tidak terduga.")
            return when (val ch = input[pos]) {
                '{' -> readObject()
                '[' -> readArray()
                '"' -> readString()
                't', 'f' -> readBoolean()
                'n' -> readNullOrNewDate()
                '-', in '0'..'9' -> readNumber()
                else -> throw IllegalArgumentException("Karakter JSON tidak valid '$ch' pada indeks $pos.")
            }
        }

        private fun readObject(): Map<String, Any?> {
            pos++ // '{'
            val map = LinkedHashMap<String, Any?>()
            skipWhitespace()
            if (pos < input.length && input[pos] == '}') {
                pos++
                return map
            }
            while (pos < input.length) {
                skipWhitespace()
                val key = readString()
                skipWhitespace()
                if (pos >= input.length || input[pos] != ':') {
                    throw IllegalArgumentException("Diharapkan ':' setelah kunci JSON '$key'.")
                }
                pos++
                map[key] = readValue()
                skipWhitespace()
                if (pos >= input.length) break
                when (input[pos]) {
                    ',' -> pos++
                    '}' -> {
                        pos++
                        return map
                    }
                    else -> throw IllegalArgumentException("Diharapkan ',' atau '}' pada indeks $pos.")
                }
            }
            throw IllegalArgumentException("Object JSON tidak ditutup.")
        }

        private fun readArray(): List<Any?> {
            pos++ // '['
            val list = ArrayList<Any?>()
            skipWhitespace()
            if (pos < input.length && input[pos] == ']') {
                pos++
                return list
            }
            while (pos < input.length) {
                list.add(readValue())
                skipWhitespace()
                if (pos >= input.length) break
                when (input[pos]) {
                    ',' -> pos++
                    ']' -> {
                        pos++
                        return list
                    }
                    else -> throw IllegalArgumentException("Diharapkan ',' atau ']' pada indeks $pos.")
                }
            }
            throw IllegalArgumentException("Array JSON tidak ditutup.")
        }

        private fun readString(): String {
            if (input[pos] != '"') throw IllegalArgumentException("Diharapkan '\"' pada indeks $pos.")
            pos++
            val sb = StringBuilder()
            while (pos < input.length) {
                val ch = input[pos++]
                when (ch) {
                    '"' -> return sb.toString()
                    '\\' -> {
                        if (pos >= input.length) throw IllegalArgumentException("Escape JSON tidak lengkap.")
                        when (val esc = input[pos++]) {
                            '"', '\\', '/' -> sb.append(esc)
                            'b' -> sb.append('\b')
                            'f' -> sb.append('\u000C')
                            'n' -> sb.append('\n')
                            'r' -> sb.append('\r')
                            't' -> sb.append('\t')
                            'u' -> {
                                if (pos + 4 > input.length) throw IllegalArgumentException("Unicode escape tidak lengkap.")
                                val hex = input.substring(pos, pos + 4)
                                sb.append(hex.toInt(16).toChar())
                                pos += 4
                            }
                            else -> sb.append(esc)
                        }
                    }
                    else -> sb.append(ch)
                }
            }
            throw IllegalArgumentException("String JSON tidak ditutup.")
        }

        private fun readBoolean(): Boolean {
            return if (input.startsWith("true", pos)) {
                pos += 4
                true
            } else if (input.startsWith("false", pos)) {
                pos += 5
                false
            } else {
                throw IllegalArgumentException("Boolean JSON tidak valid pada indeks $pos.")
            }
        }

        private fun readNullOrNewDate(): Any? {
            if (input.startsWith("null", pos)) {
                pos += 4
                return null
            }
            if (input.startsWith("new Date(", pos)) {
                val close = input.indexOf(')', pos)
                if (close > pos) {
                    val literal = input.substring(pos, close + 1)
                    pos = close + 1
                    return literal
                }
            }
            throw IllegalArgumentException("Token JSON tidak valid pada indeks $pos.")
        }

        private fun readNumber(): Number {
            val start = pos
            while (pos < input.length && input[pos] in "0123456789+-.eE") {
                pos++
            }
            val token = input.substring(start, pos)
            return if (token.contains('.') || token.contains('e', ignoreCase = true)) {
                token.toDouble()
            } else {
                token.toLong()
            }
        }
    }
}
