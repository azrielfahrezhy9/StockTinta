package com.example.util

import android.content.Context
import android.net.Uri
import com.example.data.model.InkCartridge
import com.example.data.model.InkColorType
import com.example.data.model.InkFormulaType
import com.example.data.model.PrintJobLog
import com.example.data.model.Supplier
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LocalBackupFileInfo(
    val fileName: String,
    val absolutePath: String,
    val sizeBytes: Long,
    val lastModifiedMillis: Long
)

data class ParsedBackupSnapshot(
    val exportedAtMillis: Long,
    val inks: List<InkCartridge>,
    val suppliers: List<Supplier>
)

object BackupRestoreManager {

    private const val BACKUP_DIR_NAME = "backups"
    private const val MAX_LOCAL_BACKUPS = 7

    fun serializeWorkspaceToJson(
        userEmail: String?,
        inks: List<InkCartridge>,
        logs: List<PrintJobLog>,
        suppliers: List<Supplier>,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val root = JSONObject().apply {
            put("app", "TintaStok LIXIL")
            put("schemaVersion", 2)
            put("exportedAtMillis", nowMillis)
            put("workspaceEmail", userEmail.orEmpty())
        }

        val inksArr = JSONArray()
        inks.forEach { ink ->
            inksArr.put(
                JSONObject().apply {
                    put("brand", ink.brand)
                    put("printerModel", ink.printerModel)
                    put("inkCode", ink.inkCode)
                    put("colorType", ink.colorType)
                    put("inkType", ink.inkType)
                    put("division", ink.division)
                    put("barcodeSku", ink.barcodeSku)
                    put("rackLocation", ink.rackLocation)
                    put("warehouseName", ink.warehouseName)
                    put("serialNumbersJson", ink.serialNumbersJson)
                    put("unitPriceIdr", ink.unitPriceIdr)
                    put("stockBottles", ink.stockBottles)
                    put("currentLevelPercent", ink.currentLevelPercent)
                    put("capacityMl", ink.capacityMl)
                    put("yieldPagesPerUnit", ink.yieldPagesPerUnit)
                    put("lowStockThreshold", ink.lowStockThreshold)
                    put("sheetRowId", ink.sheetRowId)
                    put("extraSummary", ink.extraSummary)
                    put("notes", ink.notes)
                    put("baseUnitName", ink.baseUnitName)
                    put("packUnitName", ink.packUnitName)
                    put("unitsPerPack", ink.unitsPerPack)
                    put("batchCode", ink.batchCode)
                    put("expiryDateMillis", ink.expiryDateMillis)
                    put("supplierId", ink.supplierId)
                }
            )
        }
        root.put("inks", inksArr)

        val suppliersArr = JSONArray()
        suppliers.forEach { sup ->
            suppliersArr.put(
                JSONObject().apply {
                    put("name", sup.name)
                    put("contactPerson", sup.contactPerson)
                    put("phone", sup.phone)
                    put("email", sup.email)
                    put("address", sup.address)
                    put("leadTimeDays", sup.leadTimeDays)
                    put("notes", sup.notes)
                }
            )
        }
        root.put("suppliers", suppliersArr)

        val logsArr = JSONArray()
        logs.take(200).forEach { log ->
            logsArr.put(
                JSONObject().apply {
                    put("inkLabel", log.inkLabel)
                    put("actionType", log.actionType)
                    put("pagesCount", log.pagesCount)
                    put("coveragePercent", log.coveragePercent)
                    put("deltaBottles", log.deltaBottles)
                    put("deltaPercent", log.deltaPercent)
                    put("reason", log.reason)
                    put("actorName", log.actorName)
                    put("actorRole", log.actorRole)
                    put("createdAtMillis", log.createdAt?.toDate()?.time ?: 0L)
                }
            )
        }
        root.put("auditLogs", logsArr)

        return root.toString(2)
    }

    fun parseBackupJson(rawJson: String): ParsedBackupSnapshot {
        val root = JSONObject(rawJson)
        val exportedAt = root.optLong("exportedAtMillis", 0L)

        val inksArr = root.optJSONArray("inks") ?: JSONArray()
        val parsedInks = buildList {
            for (i in 0 until inksArr.length()) {
                val obj = inksArr.optJSONObject(i) ?: continue
                val brand = obj.optString("brand").trim().take(60)
                val model = obj.optString("printerModel").trim().take(80)
                val code = obj.optString("inkCode").trim().take(50)
                if (brand.isEmpty() || model.isEmpty() || code.isEmpty()) continue
                add(
                    InkCartridge(
                        brand = brand,
                        printerModel = model,
                        inkCode = code,
                        colorType = InkColorType.fromRaw(obj.optString("colorType")).name,
                        inkType = InkFormulaType.fromRaw(obj.optString("inkType")).name,
                        division = obj.optString("division", "").take(60),
                        barcodeSku = obj.optString("barcodeSku", "").take(80),
                        rackLocation = obj.optString("rackLocation", "").take(80),
                        warehouseName = obj.optString("warehouseName", "").take(60),
                        serialNumbersJson = obj.optString("serialNumbersJson", "[]").ifBlank { "[]" }.take(19500),
                        unitPriceIdr = obj.optLong("unitPriceIdr", 0L).coerceIn(0L, 100_000_000L),
                        stockBottles = obj.optLong("stockBottles", 0L).coerceIn(0L, 10_000L),
                        currentLevelPercent = obj.optLong("currentLevelPercent", 100L).coerceIn(0L, 100L),
                        capacityMl = obj.optLong("capacityMl", 65L).coerceIn(1L, 5000L),
                        yieldPagesPerUnit = obj.optLong("yieldPagesPerUnit", 4500L).coerceIn(1L, 500_000L),
                        lowStockThreshold = obj.optLong("lowStockThreshold", 1L).coerceIn(0L, 1000L),
                        sheetRowId = obj.optLong("sheetRowId", 0L).coerceIn(0L, 100_000L),
                        extraSummary = obj.optString("extraSummary", "").take(500),
                        notes = obj.optString("notes", "").take(300),
                        baseUnitName = obj.optString("baseUnitName", "Botol").ifBlank { "Botol" }.take(30),
                        packUnitName = obj.optString("packUnitName", "").take(30),
                        unitsPerPack = obj.optLong("unitsPerPack", 1L).coerceIn(1L, 1000L),
                        batchCode = obj.optString("batchCode", "").take(50),
                        expiryDateMillis = obj.optLong("expiryDateMillis", 0L).coerceAtLeast(0L),
                        supplierId = obj.optString("supplierId", "").take(128)
                    )
                )
            }
        }

        val supArr = root.optJSONArray("suppliers") ?: JSONArray()
        val parsedSuppliers = buildList {
            for (i in 0 until supArr.length()) {
                val obj = supArr.optJSONObject(i) ?: continue
                val name = obj.optString("name").trim().take(80)
                if (name.isEmpty()) continue
                add(
                    Supplier(
                        name = name,
                        contactPerson = obj.optString("contactPerson", "").take(80),
                        phone = obj.optString("phone", "").take(30),
                        email = obj.optString("email", "").take(100),
                        address = obj.optString("address", "").take(160),
                        leadTimeDays = obj.optLong("leadTimeDays", 3L).coerceIn(0L, 365L),
                        notes = obj.optString("notes", "").take(300)
                    )
                )
            }
        }

        return ParsedBackupSnapshot(
            exportedAtMillis = exportedAt,
            inks = parsedInks,
            suppliers = parsedSuppliers
        )
    }

    fun saveLocalBackupFile(
        context: Context,
        jsonContent: String,
        prefix: String = "tintastok_backup"
    ): LocalBackupFileInfo {
        val dir = File(context.applicationContext.filesDir, BACKUP_DIR_NAME).apply {
            if (!exists()) mkdirs()
        }
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val file = File(dir, "${prefix}_$stamp.json")
        file.writeText(jsonContent, Charsets.UTF_8)

        // Retain at most MAX_LOCAL_BACKUPS newest files
        val existing = dir.listFiles { f -> f.isFile && f.name.endsWith(".json") }
            ?.sortedByDescending { it.lastModified() }
            .orEmpty()
        if (existing.size > MAX_LOCAL_BACKUPS) {
            existing.drop(MAX_LOCAL_BACKUPS).forEach { old -> old.delete() }
        }

        return LocalBackupFileInfo(
            fileName = file.name,
            absolutePath = file.absolutePath,
            sizeBytes = file.length(),
            lastModifiedMillis = file.lastModified()
        )
    }

    fun listLocalBackups(context: Context): List<LocalBackupFileInfo> {
        val dir = File(context.applicationContext.filesDir, BACKUP_DIR_NAME)
        if (!dir.exists()) return emptyList()
        return dir.listFiles { f -> f.isFile && f.name.endsWith(".json") }
            ?.sortedByDescending { it.lastModified() }
            ?.map { f ->
                LocalBackupFileInfo(
                    fileName = f.name,
                    absolutePath = f.absolutePath,
                    sizeBytes = f.length(),
                    lastModifiedMillis = f.lastModified()
                )
            }
            .orEmpty()
    }

    fun writeJsonToUri(context: Context, uri: Uri, jsonContent: String): Boolean {
        return try {
            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(jsonContent.toByteArray(Charsets.UTF_8))
                out.flush()
            } != null
        } catch (_: Exception) {
            false
        }
    }

    fun readTextFromUri(context: Context, uri: Uri): String? {
        return try {
            context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
                it.readText()
            }
        } catch (_: Exception) {
            null
        }
    }
}
