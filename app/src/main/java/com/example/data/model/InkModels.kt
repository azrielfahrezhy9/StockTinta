package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.ceil
import kotlin.math.roundToLong

enum class InkColorType(
    val displayName: String,
    val shortCode: String,
    val swatchHex: Long
) {
    BLACK("Hitam (Black)", "K", 0xFF1E293B),
    CYAN("Biru (Cyan)", "C", 0xFF00AEEF),
    MAGENTA("Merah (Magenta)", "M", 0xFFEC008C),
    YELLOW("Kuning (Yellow)", "Y", 0xFFF2C900),
    PHOTO_BLACK("Photo Black", "PK", 0xFF334155),
    TRICOLOR("Tri-Color", "CMY", 0xFF8B5CF6),
    OTHER("Lainnya", "INK", 0xFF64748B);

    companion object {
        fun fromRaw(raw: String?): InkColorType =
            entries.firstOrNull { it.name == raw } ?: OTHER

        fun parseFromSheetLabel(raw: String?): InkColorType {
            val clean = raw.orEmpty().trim().lowercase()
            return when {
                clean.contains("photo") && clean.contains("black") -> PHOTO_BLACK
                clean.contains("tri") || clean.contains("cmy") -> TRICOLOR
                clean.contains("black") || clean.contains("hitam") || clean == "k" || clean == "bk" -> BLACK
                clean.contains("cyan") || clean.contains("biru") || clean == "c" -> CYAN
                clean.contains("magenta") || clean.contains("merah") || clean.contains("pink") || clean == "m" -> MAGENTA
                clean.contains("yellow") || clean.contains("kuning") || clean == "y" -> YELLOW
                else -> OTHER
            }
        }
    }
}

enum class InkFormulaType(val label: String) {
    PIGMENT("Pigment"),
    DYE("Dye"),
    OTHER("Lainnya");

    companion object {
        fun fromRaw(raw: String?): InkFormulaType =
            entries.firstOrNull { it.name == raw } ?: OTHER

        fun parseFromSheetLabel(raw: String?): InkFormulaType {
            val clean = raw.orEmpty().trim().lowercase()
            return when {
                clean.contains("pigment") -> PIGMENT
                clean.contains("dye") -> DYE
                else -> OTHER
            }
        }
    }
}

enum class StockStatus(val label: String) {
    TERSEDIA("Tersedia"),
    MENIPIS("Menipis"),
    HABIS("Habis")
}

enum class ExpiryStatus(val label: String) {
    NONE("Tanpa Exp"),
    SAFE("Aman"),
    NEAR_EXPIRY("Mendekati Exp"),
    EXPIRED("Kedaluwarsa")
}

enum class PrintCoveragePreset(
    val percent: Int,
    val label: String,
    val subtitle: String
) {
    TEXT_DRAFT(5, "5% Teks", "Surat & dokumen teks standar ISO"),
    MIXED_DOCUMENT(15, "15% Dokumen", "Teks dengan grafik/tabel ringan"),
    PRESENTATION(30, "30% Brosur", "Slide presentasi & ilustrasi warna"),
    PHOTO_FULL(50, "50% Foto", "Cetak gambar atau blok warna pekat")
}

enum class PrintActionType(val label: String) {
    PRINT("Keluar / Cetak"),
    RESTOCK("Barang Masuk"),
    REPLACE_CARTRIDGE("Pasang Botol Baru"),
    ADJUST("Penyesuaian"),
    DAMAGED("Barang Rusak"),
    OPNAME("Stock Opname"),
    TRANSFER("Transfer Gudang"),
    LOAN("Peminjaman"),
    RETURN("Pengembalian"),
    BUNDLE("Paket / Kitting"),
    SUPPLIER_RETURN("Retur Pemasok"),
    RESTORE("Pulihkan / Undo");

    companion object {
        fun fromRaw(raw: String?): PrintActionType =
            entries.firstOrNull { it.name == raw } ?: ADJUST
    }
}

enum class UserRole(val label: String, val badgeText: String) {
    ADMIN("Admin", "Akses Penuh • Persetujuan & Harga Modal"),
    STAFF("Staf", "Catat Masuk / Ajukan Keluar / Opname");

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.name == raw } ?: STAFF
    }
}

enum class RequestStatus(val label: String) {
    PENDING("Menunggu Persetujuan"),
    APPROVED("Disetujui"),
    REJECTED("Ditolak");

    companion object {
        fun fromRaw(raw: String?): RequestStatus =
            entries.firstOrNull { it.name == raw } ?: PENDING
    }
}

enum class PurchaseOrderStatus(val label: String) {
    DRAFT("Draf PO"),
    ORDERED("Dipesan"),
    PARTIAL_RECEIVED("Diterima Sebagian (Backorder)"),
    RECEIVED("Diterima Lunas"),
    CANCELLED("Dibatalkan");

    companion object {
        fun fromRaw(raw: String?): PurchaseOrderStatus =
            entries.firstOrNull { it.name == raw } ?: DRAFT
    }
}

enum class InventoryViewMode(val label: String) {
    CARDS("Kartu"),
    TABLE("Tabel Grid")
}

enum class InventorySortField(val label: String) {
    PRINTER("Seri Printer"),
    INK_CODE("Kode / SKU"),
    RACK("Lokasi Rak"),
    STOCK("Stok Botol"),
    EST_PAGES("Estimasi Hal"),
    STATUS("Status"),
    FEFO("FEFO (Exp Terdekat)")
}

enum class GridColumn(val label: String) {
    SKU("SKU / Barcode"),
    PRINTER("Printer"),
    INK("Kode & Warna"),
    WAREHOUSE("Gudang"),
    RACK("Lokasi Rak"),
    DIVISION("Divisi"),
    STOCK("Stok"),
    MULTI_UNIT("Konversi Satuan"),
    SERIAL_NUMBERS("Nomor Seri"),
    TANK("Tangki"),
    PAGES("Est. Hal"),
    BATCH_EXP("Batch & Exp (FEFO)"),
    STATUS("Status"),
    COST("Harga Modal")
}

@Keep
@IgnoreExtraProperties
data class InkCartridge(
    @DocumentId val id: String = "",
    val userId: String = "",
    val brand: String = "",
    val printerModel: String = "",
    val inkCode: String = "",
    val colorType: String = InkColorType.BLACK.name,
    val inkType: String = InkFormulaType.DYE.name,
    val division: String = "",
    val barcodeSku: String = "",
    val rackLocation: String = "",
    val warehouseName: String = "",
    val serialNumbersJson: String = "[]",
    val photoBase64: String = "",
    val unitPriceIdr: Long = 0L,
    val stockBottles: Long = 0L,
    val currentLevelPercent: Long = 100L,
    val capacityMl: Long = 65L,
    val yieldPagesPerUnit: Long = 4500L,
    val lowStockThreshold: Long = 1L,
    val sheetRowId: Long = 0L,
    val extraSummary: String = "",
    val notes: String = "",
    // Multi-unit & Batch/FEFO & Supplier fields
    val baseUnitName: String = "Botol",
    val packUnitName: String = "",
    val unitsPerPack: Long = 1L,
    val batchCode: String = "",
    val expiryDateMillis: Long = 0L,
    val supplierId: String = "",
    val wholesalePriceIdr: Long = 0L,
    val retailPriceIdr: Long = 0L,
    val taxIncluded: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val resolvedColor: InkColorType
        get() = InkColorType.fromRaw(colorType)

    val resolvedInkType: InkFormulaType
        get() = InkFormulaType.fromRaw(inkType)

    fun effectiveWarehouse(): String = warehouseName.trim().ifBlank { "Gudang Utama" }

    fun parsedSerialNumbers(): List<String> = decodeSerialNumbers(serialNumbersJson)

    fun effectiveSku(): String = barcodeSku.trim().ifBlank {
        val brandPart = brand.trim().take(3).uppercase().ifBlank { "INK" }
        val codePart = inkCode.trim().replace(" ", "")
        "$brandPart-$codePart-${resolvedColor.shortCode}"
    }

    companion object {
        fun encodeSerialNumbers(serials: List<String>): String {
            val clean = serials.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            val arr = JSONArray()
            clean.forEach { arr.put(it.take(80)) }
            return arr.toString().take(19500)
        }

        fun decodeSerialNumbers(json: String): List<String> {
            if (json.isBlank() || json.trim() == "[]") return emptyList()
            return try {
                val arr = JSONArray(json)
                buildList {
                    for (i in 0 until arr.length()) {
                        val sn = arr.optString(i).trim()
                        if (sn.isNotEmpty()) add(sn)
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }

        fun parseSerialInputText(raw: String): List<String> =
            raw.split(',', ';', '\n', '\r')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
    }
}

@Keep
@IgnoreExtraProperties
data class PrintJobLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val inkId: String = "",
    val inkLabel: String = "",
    val actionType: String = PrintActionType.PRINT.name,
    val pagesCount: Long = 0L,
    val coveragePercent: Long = 5L,
    val deltaBottles: Long = 0L,
    val deltaPercent: Long = 0L,
    val reason: String = "",
    val actorName: String = "",
    val actorRole: String = UserRole.ADMIN.name,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    val resolvedAction: PrintActionType
        get() = PrintActionType.fromRaw(actionType)

    val resolvedActorRole: UserRole
        get() = UserRole.fromRaw(actorRole)
}

@Keep
@IgnoreExtraProperties
data class WorkspaceMember(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val role: String = UserRole.STAFF.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val resolvedRole: UserRole
        get() = UserRole.fromRaw(role)
}

@Keep
@IgnoreExtraProperties
data class StockOutRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val inkId: String = "",
    val inkLabel: String = "",
    val requestedBottles: Long = 1L,
    val reason: String = "",
    val requesterUid: String = "",
    val requesterName: String = "",
    val status: String = RequestStatus.PENDING.name,
    val reviewedByName: String = "",
    val reviewNote: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val resolvedStatus: RequestStatus
        get() = RequestStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class Supplier(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val contactPerson: String = "",
    val phone: String = "",
    val email: String = "",
    val address: String = "",
    val leadTimeDays: Long = 3L,
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class PurchaseOrderItem(
    val inkId: String,
    val inkLabel: String,
    val qtyBottles: Long,
    val unitPriceIdr: Long,
    val rackLocation: String = ""
)

@Keep
@IgnoreExtraProperties
data class PurchaseOrder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val poNumber: String = "",
    val supplierId: String = "",
    val supplierName: String = "",
    val supplierPhone: String = "",
    val status: String = PurchaseOrderStatus.DRAFT.name,
    val itemsJson: String = "[]",
    val totalBottles: Long = 0L,
    val totalEstimatedCostIdr: Long = 0L,
    val notes: String = "",
    val createdByName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val resolvedStatus: PurchaseOrderStatus
        get() = PurchaseOrderStatus.fromRaw(status)

    fun parsedItems(): List<PurchaseOrderItem> = decodeOrderItems(itemsJson)

    companion object {
        fun encodeOrderItems(items: List<PurchaseOrderItem>): String {
            val arr = JSONArray()
            items.forEach { item ->
                arr.put(
                    JSONObject().apply {
                        put("inkId", item.inkId)
                        put("inkLabel", item.inkLabel.take(120))
                        put("qtyBottles", item.qtyBottles.coerceIn(1L, 1000L))
                        put("unitPriceIdr", item.unitPriceIdr.coerceAtLeast(0L))
                        put("rackLocation", item.rackLocation.take(80))
                    }
                )
            }
            return arr.toString().take(19500)
        }

        fun decodeOrderItems(json: String): List<PurchaseOrderItem> {
            return try {
                val arr = JSONArray(json.ifBlank { "[]" })
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val inkId = obj.optString("inkId").trim()
                        if (inkId.isEmpty()) continue
                        add(
                            PurchaseOrderItem(
                                inkId = inkId,
                                inkLabel = obj.optString("inkLabel", "Tinta"),
                                qtyBottles = obj.optLong("qtyBottles", 1L).coerceIn(1L, 1000L),
                                unitPriceIdr = obj.optLong("unitPriceIdr", 0L).coerceAtLeast(0L),
                                rackLocation = obj.optString("rackLocation", "")
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}

data class FirestoreSyncStatus(
    val hasPendingWrites: Boolean = false,
    val isFromCache: Boolean = false
)

// --- Section E Models (#24 - #34) ---

@Keep
@IgnoreExtraProperties
data class WarehouseLocation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val code: String = "",
    val address: String = "",
    val defaultLocation: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StockTransfer(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sourceInkId: String = "",
    val targetInkId: String = "",
    val inkLabel: String = "",
    val fromWarehouse: String = "",
    val toWarehouse: String = "",
    val qtyBottles: Long = 1L,
    val serialNumbers: String = "",
    val notes: String = "",
    val actorName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

enum class LoanStatus(val label: String) {
    BORROWED("Dipinjam"),
    RETURNED("Dikembalikan");

    companion object {
        fun fromRaw(raw: String?): LoanStatus =
            entries.firstOrNull { it.name == raw } ?: BORROWED
    }
}

@Keep
@IgnoreExtraProperties
data class ItemLoan(
    @DocumentId val id: String = "",
    val userId: String = "",
    val inkId: String = "",
    val inkLabel: String = "",
    val borrowerName: String = "",
    val borrowerDivision: String = "",
    val qtyBottles: Long = 1L,
    val serialNumbers: String = "",
    val status: String = LoanStatus.BORROWED.name,
    val dueDateMillis: Long = 0L,
    val returnedAtMillis: Long = 0L,
    val notes: String = "",
    val actorName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val resolvedStatus: LoanStatus
        get() = LoanStatus.fromRaw(status)

    fun isOverdue(nowMillis: Long = System.currentTimeMillis()): Boolean =
        resolvedStatus == LoanStatus.BORROWED && dueDateMillis > 0L && nowMillis > dueDateMillis
}

data class BundleComponentItem(
    val inkId: String,
    val inkLabel: String,
    val qtyBottles: Long
)

@Keep
@IgnoreExtraProperties
data class ProductBundle(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val bundleSku: String = "",
    val itemsJson: String = "[]",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedComponents(): List<BundleComponentItem> = decodeComponents(itemsJson)

    companion object {
        fun encodeComponents(items: List<BundleComponentItem>): String {
            val arr = JSONArray()
            items.forEach { item ->
                arr.put(
                    JSONObject().apply {
                        put("inkId", item.inkId)
                        put("inkLabel", item.inkLabel.take(120))
                        put("qtyBottles", item.qtyBottles.coerceIn(1L, 1000L))
                    }
                )
            }
            return arr.toString().take(19500)
        }

        fun decodeComponents(json: String): List<BundleComponentItem> {
            return try {
                val arr = JSONArray(json.ifBlank { "[]" })
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        val inkId = obj.optString("inkId").trim()
                        if (inkId.isEmpty()) continue
                        add(
                            BundleComponentItem(
                                inkId = inkId,
                                inkLabel = obj.optString("inkLabel", "Item"),
                                qtyBottles = obj.optLong("qtyBottles", 1L).coerceIn(1L, 1000L)
                            )
                        )
                    }
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}

@Keep
@IgnoreExtraProperties
data class DeletedInventoryItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val originalInkId: String = "",
    val inkLabel: String = "",
    val inkSnapshotJson: String = "",
    val deletedByName: String = "",
    val deletedAtMillis: Long = 0L,
    val expiresAtMillis: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun decodeInkSnapshot(): InkCartridge? = try {
        val obj = JSONObject(inkSnapshotJson)
        val brand = obj.optString("brand").trim()
        val model = obj.optString("printerModel").trim()
        val code = obj.optString("inkCode").trim()
        if (brand.isEmpty() || model.isEmpty() || code.isEmpty()) {
            null
        } else {
            InkCartridge(
                id = originalInkId,
                userId = userId,
                brand = brand,
                printerModel = model,
                inkCode = code,
                colorType = InkColorType.fromRaw(obj.optString("colorType")).name,
                inkType = InkFormulaType.fromRaw(obj.optString("inkType")).name,
                division = obj.optString("division", ""),
                barcodeSku = obj.optString("barcodeSku", ""),
                rackLocation = obj.optString("rackLocation", ""),
                warehouseName = obj.optString("warehouseName", ""),
                serialNumbersJson = obj.optString("serialNumbersJson", "[]"),
                photoBase64 = obj.optString("photoBase64", ""),
                unitPriceIdr = obj.optLong("unitPriceIdr", 0L),
                stockBottles = obj.optLong("stockBottles", 0L),
                currentLevelPercent = obj.optLong("currentLevelPercent", 100L),
                capacityMl = obj.optLong("capacityMl", 65L),
                yieldPagesPerUnit = obj.optLong("yieldPagesPerUnit", 4500L),
                lowStockThreshold = obj.optLong("lowStockThreshold", 1L),
                sheetRowId = obj.optLong("sheetRowId", 0L),
                extraSummary = obj.optString("extraSummary", ""),
                notes = obj.optString("notes", ""),
                baseUnitName = obj.optString("baseUnitName", "Botol"),
                packUnitName = obj.optString("packUnitName", ""),
                unitsPerPack = obj.optLong("unitsPerPack", 1L),
                batchCode = obj.optString("batchCode", ""),
                expiryDateMillis = obj.optLong("expiryDateMillis", 0L),
                supplierId = obj.optString("supplierId", ""),
                wholesalePriceIdr = obj.optLong("wholesalePriceIdr", 0L),
                retailPriceIdr = obj.optLong("retailPriceIdr", 0L),
                taxIncluded = obj.optBoolean("taxIncluded", true)
            )
        }
    } catch (_: Exception) {
        null
    }

    companion object {
        const val RETENTION_MILLIS = 30L * 86_400_000L

        fun encodeInkSnapshot(ink: InkCartridge): String = JSONObject().apply {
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
            put("photoBase64", ink.photoBase64)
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
            put("wholesalePriceIdr", ink.wholesalePriceIdr)
            put("retailPriceIdr", ink.retailPriceIdr)
            put("taxIncluded", ink.taxIncluded)
        }.toString()
    }
}

enum class BadStockType(val label: String) {
    DAMAGED("Rusak di Gudang"),
    EXPIRED("Kedaluwarsa"),
    RETURN_TO_SUPPLIER("Retur ke Pemasok"),
    REPLACED_BY_SUPPLIER("Diganti Pemasok");

    companion object {
        fun fromRaw(raw: String?): BadStockType =
            entries.firstOrNull { it.name == raw } ?: DAMAGED
    }
}

enum class BadStockStatus(val label: String) {
    QUARANTINE("Karantina"),
    RETURNED_VENDOR("Dikirim Retur"),
    REPLACED("Sudah Diganti"),
    WRITTEN_OFF("Dihapus Buku");

    companion object {
        fun fromRaw(raw: String?): BadStockStatus =
            entries.firstOrNull { it.name == raw } ?: QUARANTINE
    }
}

@Keep
@IgnoreExtraProperties
data class BadStockRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val inkId: String = "",
    val inkLabel: String = "",
    val supplierId: String = "",
    val supplierName: String = "",
    val qtyBottles: Long = 1L,
    val conditionType: String = BadStockType.DAMAGED.name,
    val status: String = BadStockStatus.QUARANTINE.name,
    val reason: String = "",
    val actorName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val resolvedCondition: BadStockType
        get() = BadStockType.fromRaw(conditionType)

    val resolvedStatus: BadStockStatus
        get() = BadStockStatus.fromRaw(status)
}

@Keep
@IgnoreExtraProperties
data class ShiftProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val staffName: String = "",
    val role: String = UserRole.STAFF.name,
    val pinHash: String = "",
    val activeShift: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val resolvedRole: UserRole
        get() = UserRole.fromRaw(role)

    companion object {
        fun hashPin(pin: String): String {
            val digest = java.security.MessageDigest.getInstance("SHA-256")
                .digest("tintastok_pin_v1:${pin.trim()}".toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}

data class UndoableStockTransaction(
    val inkId: String,
    val inkLabel: String,
    val previousStockBottles: Long,
    val previousLevelPercent: Long,
    val summary: String,
    val timestampMillis: Long = System.currentTimeMillis()
)

data class StockOpnameAdjustment(
    val ink: InkCartridge,
    val physicalBottles: Long,
    val reason: String
) {
    val deltaBottles: Long
        get() = physicalBottles - ink.stockBottles
}

data class PrintSimulationResult(
    val isSufficient: Boolean,
    val totalPercentRequired: Int,
    val bottlesOpenedCount: Int,
    val resultingStockBottles: Long,
    val resultingLevelPercent: Long,
    val remainingPagesAfterPrint: Long,
    val shortfallPages: Long
)

data class PrinterBottleneckSummary(
    val printerModel: String,
    val brand: String,
    val inkCount: Int,
    val totalBottles: Long,
    val limitingInk: InkCartridge,
    val maxBalancedPages: Long
)

data class MultiPrintDeductionItem(
    val ink: InkCartridge,
    val simulation: PrintSimulationResult
)

data class InkPresetTemplate(
    val title: String,
    val brand: String,
    val printerModel: String,
    val inkCode: String,
    val colorType: InkColorType,
    val inkType: InkFormulaType,
    val capacityMl: Int,
    val yieldPagesPerUnit: Int
)

object InkPresets {
    val commonTemplates = listOf(
        InkPresetTemplate("Epson 003 Hitam", "Epson", "Epson L3210 / L3250", "003", InkColorType.BLACK, InkFormulaType.DYE, 65, 4500),
        InkPresetTemplate("Epson 003 Cyan", "Epson", "Epson L3210 / L3250", "003", InkColorType.CYAN, InkFormulaType.DYE, 65, 7500),
        InkPresetTemplate("Epson 003 Magenta", "Epson", "Epson L3210 / L3250", "003", InkColorType.MAGENTA, InkFormulaType.DYE, 65, 7500),
        InkPresetTemplate("Epson 003 Yellow", "Epson", "Epson L3210 / L3250", "003", InkColorType.YELLOW, InkFormulaType.DYE, 65, 7500),
        InkPresetTemplate("Epson 001 Pigment BK", "Epson", "Epson L6270 / L6290", "001", InkColorType.BLACK, InkFormulaType.PIGMENT, 127, 7500),
        InkPresetTemplate("Epson 008 Pigment BK", "Epson", "Epson L15160 / L6550", "008", InkColorType.BLACK, InkFormulaType.PIGMENT, 127, 7500),
        InkPresetTemplate("Epson 664 Hitam", "Epson", "Epson L360 / L1300", "664", InkColorType.BLACK, InkFormulaType.DYE, 70, 4500),
        InkPresetTemplate("Epson 005 Mono", "Epson", "Epson M2140 / M3170", "005", InkColorType.BLACK, InkFormulaType.PIGMENT, 120, 6000),
        InkPresetTemplate("Epson 673 Foto", "Epson", "Epson L805 / L1800", "673", InkColorType.BLACK, InkFormulaType.DYE, 70, 5400),
        InkPresetTemplate("Epson 774 Mono", "Epson", "Epson M100 / M200", "774", InkColorType.BLACK, InkFormulaType.PIGMENT, 140, 6000),
        InkPresetTemplate("Epson T948 RIPS", "Epson", "Epson WF-C5790", "T9481", InkColorType.BLACK, InkFormulaType.PIGMENT, 160, 10000),
        InkPresetTemplate("Canon GI-790 Hitam", "Canon", "Canon G2010 / G3010", "GI-790", InkColorType.BLACK, InkFormulaType.PIGMENT, 135, 6000),
        InkPresetTemplate("Brother BTD60BK", "Brother", "Brother DCP-T420W", "BTD60BK", InkColorType.BLACK, InkFormulaType.DYE, 108, 7500)
    )
}

object LixilSheetConfig {
    const val SPREADSHEET_ID = "13B9LfKeaAgGy21SQa5TfEA1bHae9jTfp_71UIvGVboE"
    const val HEADER_ROW = 1
    const val DATA_START_ROW = 2
    const val APPS_SCRIPT_URL =
        "https://script.google.com/macros/s/AKfycbyKMQdRMdMfPSavEFfG41qHtIcNHSKcptBJiGVg8cxVPxbNd37ARYaCNQEOtQkQ9Mge5w/exec"
    const val APPS_SCRIPT_API_KEY = "lixil_secure_key_2026"
    const val SHEET_TITLE = "Sheet1"
}

data class SheetRowImport(
    val rowId: Long,
    val brand: String,
    val printerModel: String,
    val inkCode: String,
    val colorType: InkColorType,
    val inkType: InkFormulaType,
    val division: String,
    val barcodeSku: String = "",
    val rackLocation: String = "",
    val unitPriceIdr: Long? = null,
    val parsedStockBottles: Long? = null,
    val extraSummary: String = "",
    val baseUnitName: String = "Botol",
    val packUnitName: String = "",
    val unitsPerPack: Long = 1L,
    val batchCode: String = "",
    val expiryDateMillis: Long = 0L
)

data class SheetSyncReport(
    val createdCount: Int,
    val updatedCount: Int,
    val totalProcessed: Int
)

object InkCalculator {

    private const val DAY_MILLIS = 86_400_000L
    const val NEAR_EXPIRY_DAYS = 45L

    fun effectiveBaseUnit(ink: InkCartridge): String =
        ink.baseUnitName.trim().ifBlank { "Botol" }

    fun hasPackConversion(ink: InkCartridge): Boolean =
        ink.unitsPerPack > 1L && ink.packUnitName.trim().isNotBlank()

    fun formatMultiUnitStock(ink: InkCartridge, compact: Boolean = false): String {
        val base = effectiveBaseUnit(ink)
        val total = ink.stockBottles.coerceAtLeast(0L)
        if (!hasPackConversion(ink)) {
            return if (compact) "$total ${base.take(3).lowercase()}" else "$total $base"
        }
        val perPack = ink.unitsPerPack.coerceAtLeast(1L)
        val pack = ink.packUnitName.trim()
        val packs = total / perPack
        val rem = total % perPack
        val breakdown = when {
            packs > 0L && rem > 0L -> "$packs $pack + $rem $base"
            packs > 0L -> "$packs $pack"
            else -> "$rem $base"
        }
        return if (compact) breakdown else "$total $base ($breakdown)"
    }

    fun daysUntilExpiry(
        expiryDateMillis: Long,
        nowMillis: Long = System.currentTimeMillis()
    ): Long? {
        if (expiryDateMillis <= 0L) return null
        val diff = expiryDateMillis - nowMillis
        return if (diff >= 0L) {
            diff / DAY_MILLIS
        } else {
            -(( -diff + DAY_MILLIS - 1L) / DAY_MILLIS)
        }
    }

    fun expiryStatus(
        ink: InkCartridge,
        nowMillis: Long = System.currentTimeMillis()
    ): ExpiryStatus {
        val days = daysUntilExpiry(ink.expiryDateMillis, nowMillis) ?: return ExpiryStatus.NONE
        return when {
            days < 0L -> ExpiryStatus.EXPIRED
            days <= NEAR_EXPIRY_DAYS -> ExpiryStatus.NEAR_EXPIRY
            else -> ExpiryStatus.SAFE
        }
    }

    fun activeTankPages(ink: InkCartridge, coveragePercent: Int): Long {
        val safeCoverage = coveragePercent.coerceIn(1, 100)
        val pct = ink.currentLevelPercent.coerceIn(0L, 100L)
        val pagesAt5 = (pct / 100.0) * ink.yieldPagesPerUnit.coerceAtLeast(0L)
        return (pagesAt5 * (5.0 / safeCoverage)).roundToLong().coerceAtLeast(0L)
    }

    fun reserveBottlesPages(ink: InkCartridge, coveragePercent: Int): Long {
        val safeCoverage = coveragePercent.coerceIn(1, 100)
        val bottles = ink.stockBottles.coerceAtLeast(0L)
        val pagesAt5 = bottles * ink.yieldPagesPerUnit.coerceAtLeast(0L).toDouble()
        return (pagesAt5 * (5.0 / safeCoverage)).roundToLong().coerceAtLeast(0L)
    }

    fun totalEstimatedPages(ink: InkCartridge, coveragePercent: Int): Long {
        val safeCoverage = coveragePercent.coerceIn(1, 100)
        val effectiveUnits = ink.stockBottles.coerceAtLeast(0L) +
            (ink.currentLevelPercent.coerceIn(0L, 100L) / 100.0)
        val pagesAt5 = effectiveUnits * ink.yieldPagesPerUnit.coerceAtLeast(0L)
        return (pagesAt5 * (5.0 / safeCoverage)).roundToLong().coerceAtLeast(0L)
    }

    fun stockStatus(ink: InkCartridge): StockStatus {
        val bottles = ink.stockBottles.coerceAtLeast(0L)
        val level = ink.currentLevelPercent.coerceIn(0L, 100L)
        return when {
            bottles == 0L && level == 0L -> StockStatus.HABIS
            bottles <= ink.lowStockThreshold && level < 30L -> StockStatus.MENIPIS
            bottles == 0L && level < 50L -> StockStatus.MENIPIS
            bottles < ink.lowStockThreshold -> StockStatus.MENIPIS
            else -> StockStatus.TERSEDIA
        }
    }

    fun simulatePrintDeduction(
        ink: InkCartridge,
        pagesToPrint: Int,
        coveragePercent: Int
    ): PrintSimulationResult {
        val safePages = pagesToPrint.coerceAtLeast(0)
        val safeCoverage = coveragePercent.coerceIn(1, 100)
        val safeYield = ink.yieldPagesPerUnit.coerceAtLeast(1L)

        val totalAvailablePct = (ink.stockBottles.coerceAtLeast(0L) * 100L) +
            ink.currentLevelPercent.coerceIn(0L, 100L)

        val pagesPerUnitAtCoverage = safeYield * (5.0 / safeCoverage)
        val exactPctNeeded = (safePages / pagesPerUnitAtCoverage) * 100.0
        val pctNeededInt = if (safePages == 0) 0 else ceil(exactPctNeeded).toInt().coerceAtLeast(1)

        if (pctNeededInt > totalAvailablePct) {
            val totalCapable = totalEstimatedPages(ink, safeCoverage)
            return PrintSimulationResult(
                isSufficient = false,
                totalPercentRequired = pctNeededInt,
                bottlesOpenedCount = 0,
                resultingStockBottles = 0L,
                resultingLevelPercent = 0L,
                remainingPagesAfterPrint = 0L,
                shortfallPages = (safePages - totalCapable).coerceAtLeast(0L)
            )
        }

        val currentLevel = ink.currentLevelPercent.coerceIn(0L, 100L)
        var bottles = ink.stockBottles.coerceAtLeast(0L)
        var levelAfter = currentLevel - pctNeededInt
        var opened = 0

        while (levelAfter < 0L && bottles > 0L) {
            bottles -= 1L
            levelAfter += 100L
            opened += 1
        }
        levelAfter = levelAfter.coerceIn(0L, 100L)

        val simulatedInk = ink.copy(
            stockBottles = bottles,
            currentLevelPercent = levelAfter
        )
        val remainingPages = totalEstimatedPages(simulatedInk, safeCoverage)

        return PrintSimulationResult(
            isSufficient = true,
            totalPercentRequired = pctNeededInt,
            bottlesOpenedCount = opened,
            resultingStockBottles = bottles,
            resultingLevelPercent = levelAfter,
            remainingPagesAfterPrint = remainingPages,
            shortfallPages = 0L
        )
    }

    fun analyzePrinters(
        inks: List<InkCartridge>,
        coveragePercent: Int
    ): List<PrinterBottleneckSummary> {
        if (inks.isEmpty()) return emptyList()
        return inks.groupBy { it.printerModel.trim().ifBlank { "Printer Lainnya" } }
            .map { (model, group) ->
                val limiting = group.minBy { totalEstimatedPages(it, coveragePercent) }
                PrinterBottleneckSummary(
                    printerModel = model,
                    brand = group.first().brand,
                    inkCount = group.size,
                    totalBottles = group.sumOf { it.stockBottles.coerceAtLeast(0L) },
                    limitingInk = limiting,
                    maxBalancedPages = totalEstimatedPages(limiting, coveragePercent)
                )
            }
            .sortedBy { it.maxBalancedPages }
    }

    fun defaultYieldForSheetRow(brand: String, colorType: InkColorType, inkType: InkFormulaType): Long {
        val isEpson = brand.contains("epson", ignoreCase = true)
        return when {
            isEpson && colorType == InkColorType.BLACK && inkType == InkFormulaType.PIGMENT -> 7500L
            isEpson && colorType == InkColorType.BLACK -> 4500L
            isEpson -> 7500L
            colorType == InkColorType.BLACK -> 6000L
            else -> 7000L
        }
    }
}
