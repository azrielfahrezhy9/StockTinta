package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.BadStockRecord
import com.example.data.model.BadStockStatus
import com.example.data.model.BadStockType
import com.example.data.model.BundleComponentItem
import com.example.data.model.DeletedInventoryItem
import com.example.data.model.EpsonPrinterFamily
import com.example.data.model.FirestoreSyncStatus
import com.example.data.model.InkCalculator
import com.example.data.model.InkCartridge
import com.example.data.model.InkColorType
import com.example.data.model.InkFormulaType
import com.example.data.model.ItemLoan
import com.example.data.model.LoanStatus
import com.example.data.model.MultiPrintDeductionItem
import com.example.data.model.PrintActionType
import com.example.data.model.PrintJobLog
import com.example.data.model.ProductBundle
import com.example.data.model.PurchaseOrder
import com.example.data.model.PurchaseOrderItem
import com.example.data.model.PurchaseOrderStatus
import com.example.data.model.RequestStatus
import com.example.data.model.SheetRowImport
import com.example.data.model.SheetSyncReport
import com.example.data.model.ShiftProfile
import com.example.data.model.StockOpnameAdjustment
import com.example.data.model.StockOutRequest
import com.example.data.model.StockTransfer
import com.example.data.model.Supplier
import com.example.data.model.UndoableStockTransaction
import com.example.data.model.UserRole
import com.example.data.model.WarehouseLocation
import com.example.data.model.WorkspaceMember
import com.example.data.remote.OperationType
import com.example.data.remote.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.persistentCacheSettings
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

data class InksSnapshotPayload(
    val inks: List<InkCartridge>,
    val syncStatus: FirestoreSyncStatus
)

data class AuditActor(
    val name: String,
    val role: UserRole
)

class InkRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        provideOfflineEnabledFirestore(context.applicationContext)
    )

    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")
        if (expectedUserId != null && uid != expectedUserId) {
            throw IllegalStateException("Sesi pengguna berubah; operasi dibatalkan.")
        }
        return uid
    }

    fun observeInksWithSync(userId: String): Flow<InksSnapshotPayload> = flow {
        require(userId.isNotBlank()) { "User ID kosong" }
        val uid = requireUserId(userId)
        val path = "users/$uid/inks"
        emitAll(
            db.collection("users").document(uid).collection("inks")
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    val items = snapshot.toObjects(
                        InkCartridge::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(
                        compareBy<InkCartridge> { it.division.lowercase() }
                            .thenBy { it.printerModel.lowercase() }
                            .thenBy { it.resolvedColor.ordinal }
                            .thenBy { it.inkCode.lowercase() }
                    )
                    val sync = FirestoreSyncStatus(
                        hasPendingWrites = snapshot.metadata.hasPendingWrites(),
                        isFromCache = snapshot.metadata.isFromCache()
                    )
                    InksSnapshotPayload(items, sync)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observePrintLogs(userId: String): Flow<List<PrintJobLog>> = flow {
        require(userId.isNotBlank()) { "User ID kosong" }
        val uid = requireUserId(userId)
        val path = "users/$uid/print_logs"
        emitAll(
            db.collection("users").document(uid).collection("print_logs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    snapshot.toObjects(
                        PrintJobLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeAccountRole(userId: String, userEmail: String?): Flow<UserRole> {
        if (isBootstrappedAdminEmail(userEmail)) {
            return flowOf(UserRole.ADMIN)
        }
        return flow {
            val uid = requireUserId(userId)
            val path = "workspace_members/$uid"
            emitAll(
                db.collection("workspace_members").document(uid)
                    .snapshots()
                    .map { snapshot ->
                        if (snapshot.exists()) {
                            val member = snapshot.toObject(WorkspaceMember::class.java)
                            member?.resolvedRole ?: UserRole.STAFF
                        } else {
                            UserRole.STAFF
                        }
                    }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val exceptionToLog = firestoreError ?: (error as? Exception)
                        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                            handleFirestoreError(exceptionToLog, OperationType.GET, path)
                        }
                        emit(UserRole.STAFF)
                    }
            )
        }
    }

    fun observeWorkspaceMembers(isBootstrappedAdmin: Boolean): Flow<List<WorkspaceMember>> {
        if (!isBootstrappedAdmin) return flowOf(emptyList())
        val path = "workspace_members"
        return db.collection("workspace_members")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    WorkspaceMember::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ).sortedBy { it.email.lowercase() }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                }
                emit(emptyList())
            }
    }

    suspend fun upsertWorkspaceMember(
        targetUid: String,
        email: String,
        displayName: String,
        role: UserRole
    ): Result<Unit> {
        val cleanUid = targetUid.trim()
        val path = "workspace_members/$cleanUid"
        return try {
            requireUserId()
            require(cleanUid.length in 1..128 && cleanUid.matches(Regex("^[a-zA-Z0-9_\\-]+$"))) {
                "UID pengguna tidak valid."
            }
            val cleanEmail = email.trim()
            val cleanName = displayName.trim().take(80)
            require(cleanEmail.length in 3..120) { "Email anggota harus 3–120 karakter." }

            val docRef = db.collection("workspace_members").document(cleanUid)
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "email" to cleanEmail,
                        "displayName" to cleanName,
                        "role" to role.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to cleanUid,
                        "email" to cleanEmail,
                        "displayName" to cleanName,
                        "role" to role.name,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun removeWorkspaceMember(memberUid: String): Result<Unit> {
        val path = "workspace_members/$memberUid"
        return try {
            requireUserId()
            require(memberUid.isNotBlank()) { "UID tidak valid." }
            db.collection("workspace_members").document(memberUid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addInk(
        userId: String,
        brand: String,
        printerModel: String,
        inkCode: String,
        colorType: InkColorType,
        inkType: InkFormulaType,
        division: String,
        barcodeSku: String,
        rackLocation: String,
        photoBase64: String,
        unitPriceIdr: Long,
        canEditUnitPrice: Boolean,
        stockBottles: Long,
        currentLevelPercent: Long,
        capacityMl: Long,
        yieldPagesPerUnit: Long,
        lowStockThreshold: Long,
        notes: String,
        baseUnitName: String = "Botol",
        packUnitName: String = "",
        unitsPerPack: Long = 1L,
        batchCode: String = "",
        expiryDateMillis: Long = 0L,
        supplierId: String = "",
        warehouseName: String = "",
        serialNumbersJson: String = "[]",
        wholesalePriceIdr: Long = 0L,
        retailPriceIdr: Long = 0L,
        taxIncluded: Boolean = true,
        actor: AuditActor
    ): Result<String> {
        var docPath = "users/$userId/inks"
        return try {
            val uid = requireUserId(userId)
            val cleanBrand = brand.trim()
            val cleanPrinter = printerModel.trim()
            val cleanCode = inkCode.trim()
            val cleanDivision = division.trim()
            val cleanBarcode = barcodeSku.trim()
            val cleanRack = rackLocation.trim()
            val cleanWarehouse = warehouseName.trim().take(60)
            val cleanSerialJson = serialNumbersJson.trim().ifBlank { "[]" }.take(19500)
            val cleanPhoto = photoBase64.trim()
            val cleanNotes = notes.trim()
            val cleanBaseUnit = baseUnitName.trim().ifBlank { "Botol" }.take(30)
            val cleanPackUnit = packUnitName.trim().take(30)
            val safeUnitsPerPack = unitsPerPack.coerceIn(1L, 1000L)
            val cleanBatch = batchCode.trim().take(50)
            val safeExpiry = expiryDateMillis.coerceIn(0L, 4_102_444_800_000L)
            val cleanSupplierId = supplierId.trim().take(128)
            val safePrice = if (canEditUnitPrice) unitPriceIdr.coerceIn(0L, 100_000_000L) else 0L
            val safeWholesale = if (canEditUnitPrice) wholesalePriceIdr.coerceIn(0L, 100_000_000L) else 0L
            val safeRetail = if (canEditUnitPrice) retailPriceIdr.coerceIn(0L, 100_000_000L) else 0L

            require(cleanBrand.length in 1..60) { "Merek harus 1–60 karakter." }
            require(cleanPrinter.length in 1..80) { "Model printer harus 1–80 karakter." }
            require(cleanCode.length in 1..50) { "Kode tinta harus 1–50 karakter." }
            require(cleanDivision.length <= 60) { "Divisi maksimal 60 karakter." }
            require(cleanBarcode.length <= 80) { "Barcode/SKU maksimal 80 karakter." }
            require(cleanRack.length <= 80) { "Lokasi rak maksimal 80 karakter." }
            require(cleanPhoto.length <= 120000) { "Ukuran foto terlalu besar." }
            require(stockBottles in 0L..10000L) { "Stok botol harus 0–10.000." }
            require(currentLevelPercent in 0L..100L) { "Level tangki aktif harus 0–100%." }
            require(capacityMl in 1L..5000L) { "Kapasitas harus 1–5.000 mL." }
            require(yieldPagesPerUnit in 1L..500000L) { "Estimasi halaman per unit harus 1–500.000." }
            require(lowStockThreshold in 0L..1000L) { "Batas peringatan stok harus 0–1.000." }
            require(cleanNotes.length <= 300) { "Catatan maksimal 300 karakter." }

            val docRef = db.collection("users").document(uid).collection("inks").document()
            docPath = docRef.path

            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "brand" to cleanBrand,
                "printerModel" to cleanPrinter,
                "inkCode" to cleanCode,
                "colorType" to colorType.name,
                "inkType" to inkType.name,
                "division" to cleanDivision,
                "barcodeSku" to cleanBarcode,
                "rackLocation" to cleanRack,
                "warehouseName" to cleanWarehouse,
                "serialNumbersJson" to cleanSerialJson,
                "unitPriceIdr" to safePrice,
                "wholesalePriceIdr" to safeWholesale,
                "retailPriceIdr" to safeRetail,
                "taxIncluded" to taxIncluded,
                "stockBottles" to stockBottles,
                "currentLevelPercent" to currentLevelPercent,
                "capacityMl" to capacityMl,
                "yieldPagesPerUnit" to yieldPagesPerUnit,
                "lowStockThreshold" to lowStockThreshold,
                "sheetRowId" to 0L,
                "baseUnitName" to cleanBaseUnit,
                "packUnitName" to cleanPackUnit,
                "unitsPerPack" to safeUnitsPerPack,
                "batchCode" to cleanBatch,
                "expiryDateMillis" to safeExpiry,
                "supplierId" to cleanSupplierId,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanPhoto.isNotEmpty()) {
                payload["photoBase64"] = cleanPhoto
            }
            if (cleanNotes.isNotEmpty()) {
                payload["notes"] = cleanNotes
            }

            val logRef = db.collection("users").document(uid).collection("print_logs").document()
            db.runBatch { batch ->
                batch.set(docRef, payload)
                if (stockBottles > 0L) {
                    batch.set(
                        logRef,
                        buildAuditLogMap(
                            uid = uid,
                            inkId = docRef.id,
                            inkLabel = "$cleanBrand $cleanCode • ${colorType.displayName}".take(120),
                            actionType = PrintActionType.RESTOCK,
                            pagesCount = 0L,
                            coveragePercent = 5,
                            deltaBottles = stockBottles,
                            deltaPercent = 0L,
                            reason = "Input barang baru" + if (cleanRack.isNotEmpty()) " ($cleanRack)" else "",
                            actor = actor
                        )
                    )
                }
            }.await()

            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateInk(
        userId: String,
        inkId: String,
        brand: String,
        printerModel: String,
        inkCode: String,
        colorType: InkColorType,
        inkType: InkFormulaType,
        division: String,
        barcodeSku: String,
        rackLocation: String,
        photoBase64: String,
        unitPriceIdr: Long,
        canEditUnitPrice: Boolean,
        stockBottles: Long,
        currentLevelPercent: Long,
        capacityMl: Long,
        yieldPagesPerUnit: Long,
        lowStockThreshold: Long,
        notes: String,
        baseUnitName: String = "Botol",
        packUnitName: String = "",
        unitsPerPack: Long = 1L,
        batchCode: String = "",
        expiryDateMillis: Long = 0L,
        supplierId: String = "",
        warehouseName: String = "",
        serialNumbersJson: String = "[]",
        wholesalePriceIdr: Long = 0L,
        retailPriceIdr: Long = 0L,
        taxIncluded: Boolean = true
    ): Result<Unit> {
        var docPath = "users/$userId/inks/$inkId"
        return try {
            val uid = requireUserId(userId)
            require(inkId.isNotBlank()) { "ID tinta tidak valid." }

            val cleanBrand = brand.trim()
            val cleanPrinter = printerModel.trim()
            val cleanCode = inkCode.trim()
            val cleanDivision = division.trim()
            val cleanBarcode = barcodeSku.trim()
            val cleanRack = rackLocation.trim()
            val cleanWarehouse = warehouseName.trim().take(60)
            val cleanSerialJson = serialNumbersJson.trim().ifBlank { "[]" }.take(19500)
            val cleanPhoto = photoBase64.trim()
            val cleanNotes = notes.trim()
            val cleanBaseUnit = baseUnitName.trim().ifBlank { "Botol" }.take(30)
            val cleanPackUnit = packUnitName.trim().take(30)
            val safeUnitsPerPack = unitsPerPack.coerceIn(1L, 1000L)
            val cleanBatch = batchCode.trim().take(50)
            val safeExpiry = expiryDateMillis.coerceIn(0L, 4_102_444_800_000L)
            val cleanSupplierId = supplierId.trim().take(128)

            require(cleanBrand.length in 1..60) { "Merek harus 1–60 karakter." }
            require(cleanPrinter.length in 1..80) { "Model printer harus 1–80 karakter." }
            require(cleanCode.length in 1..50) { "Kode tinta harus 1–50 karakter." }
            require(cleanDivision.length <= 60) { "Divisi maksimal 60 karakter." }
            require(cleanBarcode.length <= 80) { "Barcode/SKU maksimal 80 karakter." }
            require(cleanRack.length <= 80) { "Lokasi rak maksimal 80 karakter." }
            require(cleanPhoto.length <= 120000) { "Ukuran foto terlalu besar." }
            require(stockBottles in 0L..10000L) { "Stok botol harus 0–10.000." }
            require(currentLevelPercent in 0L..100L) { "Level tangki aktif harus 0–100%." }
            require(capacityMl in 1L..5000L) { "Kapasitas harus 1–5.000 mL." }
            require(yieldPagesPerUnit in 1L..500000L) { "Estimasi halaman per unit harus 1–500.000." }
            require(lowStockThreshold in 0L..1000L) { "Batas peringatan stok harus 0–1.000." }
            require(cleanNotes.length <= 300) { "Catatan maksimal 300 karakter." }

            val docRef = db.collection("users").document(uid).collection("inks").document(inkId)
            docPath = docRef.path

            val updates = mutableMapOf<String, Any>(
                "brand" to cleanBrand,
                "printerModel" to cleanPrinter,
                "inkCode" to cleanCode,
                "colorType" to colorType.name,
                "inkType" to inkType.name,
                "division" to cleanDivision,
                "barcodeSku" to cleanBarcode,
                "rackLocation" to cleanRack,
                "warehouseName" to cleanWarehouse,
                "serialNumbersJson" to cleanSerialJson,
                "photoBase64" to cleanPhoto,
                "stockBottles" to stockBottles,
                "currentLevelPercent" to currentLevelPercent,
                "capacityMl" to capacityMl,
                "yieldPagesPerUnit" to yieldPagesPerUnit,
                "lowStockThreshold" to lowStockThreshold,
                "notes" to cleanNotes,
                "baseUnitName" to cleanBaseUnit,
                "packUnitName" to cleanPackUnit,
                "unitsPerPack" to safeUnitsPerPack,
                "batchCode" to cleanBatch,
                "expiryDateMillis" to safeExpiry,
                "supplierId" to cleanSupplierId,
                "taxIncluded" to taxIncluded,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (canEditUnitPrice) {
                updates["unitPriceIdr"] = unitPriceIdr.coerceIn(0L, 100_000_000L)
                updates["wholesalePriceIdr"] = wholesalePriceIdr.coerceIn(0L, 100_000_000L)
                updates["retailPriceIdr"] = retailPriceIdr.coerceIn(0L, 100_000_000L)
            }

            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun importSheetRows(
        userId: String,
        existingInks: List<InkCartridge>,
        rows: List<SheetRowImport>,
        canEditUnitPrice: Boolean
    ): Result<SheetSyncReport> {
        val basePath = "users/$userId/inks"
        return try {
            val uid = requireUserId(userId)
            if (rows.isEmpty()) {
                return Result.success(SheetSyncReport(createdCount = 0, updatedCount = 0, totalProcessed = 0))
            }

            val inksCol = db.collection("users").document(uid).collection("inks")
            var created = 0
            var updated = 0

            rows.chunked(400).forEach { chunk ->
                db.runBatch { batch ->
                    chunk.forEach { row ->
                        val matched = existingInks.firstOrNull { existing ->
                            (row.barcodeSku.isNotBlank() && existing.barcodeSku.equals(row.barcodeSku, ignoreCase = true)) ||
                                (row.rowId > 0L && existing.sheetRowId == row.rowId) ||
                                (existing.brand.equals(row.brand, ignoreCase = true) &&
                                    existing.printerModel.equals(row.printerModel, ignoreCase = true) &&
                                    existing.inkCode.equals(row.inkCode, ignoreCase = true) &&
                                    existing.resolvedColor == row.colorType &&
                                    existing.division.equals(row.division, ignoreCase = true))
                        }

                        if (matched != null && matched.id.isNotBlank()) {
                            val docRef = inksCol.document(matched.id)
                            val updatedStock = row.parsedStockBottles?.coerceIn(0L, 10000L)
                                ?: matched.stockBottles
                            val updateMap = mutableMapOf<String, Any>(
                                "brand" to row.brand.take(60),
                                "printerModel" to row.printerModel.take(80),
                                "inkCode" to row.inkCode.take(50),
                                "colorType" to row.colorType.name,
                                "inkType" to row.inkType.name,
                                "division" to row.division.take(60),
                                "barcodeSku" to (row.barcodeSku.ifBlank { matched.barcodeSku }).take(80),
                                "rackLocation" to (row.rackLocation.ifBlank { matched.rackLocation }).take(80),
                                "photoBase64" to matched.photoBase64,
                                "stockBottles" to updatedStock,
                                "sheetRowId" to row.rowId.coerceIn(0L, 100000L),
                                "extraSummary" to row.extraSummary.take(500),
                                "baseUnitName" to (row.baseUnitName.ifBlank { matched.baseUnitName.ifBlank { "Botol" } }).take(30),
                                "packUnitName" to (row.packUnitName.ifBlank { matched.packUnitName }).take(30),
                                "unitsPerPack" to (if (row.unitsPerPack > 1L) row.unitsPerPack else matched.unitsPerPack.coerceIn(1L, 1000L)),
                                "batchCode" to (row.batchCode.ifBlank { matched.batchCode }).take(50),
                                "expiryDateMillis" to (if (row.expiryDateMillis > 0L) row.expiryDateMillis else matched.expiryDateMillis),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                            if (canEditUnitPrice && row.unitPriceIdr != null) {
                                updateMap["unitPriceIdr"] = row.unitPriceIdr.coerceIn(0L, 100_000_000L)
                            }
                            batch.update(docRef, updateMap)
                            updated++
                        } else {
                            val docRef = inksCol.document()
                            val defaultYield = InkCalculator.defaultYieldForSheetRow(
                                brand = row.brand,
                                colorType = row.colorType,
                                inkType = row.inkType
                            )
                            val payload = mutableMapOf<String, Any>(
                                "userId" to uid,
                                "brand" to row.brand.take(60),
                                "printerModel" to row.printerModel.take(80),
                                "inkCode" to row.inkCode.take(50),
                                "colorType" to row.colorType.name,
                                "inkType" to row.inkType.name,
                                "division" to row.division.take(60),
                                "barcodeSku" to row.barcodeSku.take(80),
                                "rackLocation" to row.rackLocation.take(80),
                                "unitPriceIdr" to if (canEditUnitPrice) (row.unitPriceIdr ?: 0L).coerceIn(0L, 100_000_000L) else 0L,
                                "stockBottles" to (row.parsedStockBottles?.coerceIn(0L, 10000L) ?: 1L),
                                "currentLevelPercent" to 100L,
                                "capacityMl" to if (row.inkType == InkFormulaType.PIGMENT) 127L else 65L,
                                "yieldPagesPerUnit" to defaultYield,
                                "lowStockThreshold" to 1L,
                                "sheetRowId" to row.rowId.coerceIn(0L, 100000L),
                                "extraSummary" to row.extraSummary.take(500),
                                "baseUnitName" to row.baseUnitName.ifBlank { "Botol" }.take(30),
                                "packUnitName" to row.packUnitName.take(30),
                                "unitsPerPack" to row.unitsPerPack.coerceIn(1L, 1000L),
                                "batchCode" to row.batchCode.take(50),
                                "expiryDateMillis" to row.expiryDateMillis.coerceAtLeast(0L),
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                            batch.set(docRef, payload)
                            created++
                        }
                    }
                }.await()
            }

            Result.success(
                SheetSyncReport(
                    createdCount = created,
                    updatedCount = updated,
                    totalProcessed = rows.size
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, basePath)
            Result.failure(e)
        }
    }

    suspend fun importCatalogFamily(
        userId: String,
        existingInks: List<InkCartridge>,
        family: EpsonPrinterFamily,
        selectedPrinterModel: String,
        division: String,
        stockBottles: Long
    ): Result<SheetSyncReport> {
        val basePath = "users/$userId/inks"
        return try {
            val uid = requireUserId(userId)
            val cleanModel = selectedPrinterModel.trim().ifBlank { family.printerModels.first() }.take(80)
            val cleanDivision = division.trim().take(60)
            val safeStock = stockBottles.coerceIn(0L, 10000L)

            val inksCol = db.collection("users").document(uid).collection("inks")
            var created = 0
            var skipped = 0

            val specsToCreate = family.inks.filter { spec ->
                val duplicate = existingInks.any { existing ->
                    existing.brand.equals("Epson", ignoreCase = true) &&
                        existing.printerModel.equals(cleanModel, ignoreCase = true) &&
                        existing.inkCode.equals(spec.inkCode, ignoreCase = true) &&
                        existing.resolvedColor == spec.colorType &&
                        existing.division.equals(cleanDivision, ignoreCase = true)
                }
                if (duplicate) skipped++
                !duplicate
            }

            if (specsToCreate.isNotEmpty()) {
                db.runBatch { batch ->
                    specsToCreate.forEach { spec ->
                        val docRef = inksCol.document()
                        val noteParts = buildList {
                            if (!spec.shadeLabel.isNullOrBlank()) add("Warna: ${spec.shadeLabel}")
                            if (spec.altCode.isNotBlank()) add("Kode ref: ${spec.altCode}")
                        }
                        val sku = "EPS-${spec.inkCode}-${spec.colorType.shortCode}".take(80)
                        val payload = mutableMapOf<String, Any>(
                            "userId" to uid,
                            "brand" to "Epson",
                            "printerModel" to cleanModel,
                            "inkCode" to spec.inkCode.take(50),
                            "colorType" to spec.colorType.name,
                            "inkType" to spec.inkType.name,
                            "division" to cleanDivision,
                            "barcodeSku" to sku,
                            "rackLocation" to "",
                            "unitPriceIdr" to 0L,
                            "stockBottles" to safeStock,
                            "currentLevelPercent" to 100L,
                            "capacityMl" to spec.capacityMl.toLong().coerceIn(1L, 5000L),
                            "yieldPagesPerUnit" to spec.yieldPagesPerUnit.toLong().coerceIn(1L, 500000L),
                            "lowStockThreshold" to 1L,
                            "sheetRowId" to 0L,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        val note = noteParts.joinToString(" • ").take(300)
                        if (note.isNotEmpty()) {
                            payload["notes"] = note
                        }
                        batch.set(docRef, payload)
                        created++
                    }
                }.await()
            }

            Result.success(
                SheetSyncReport(
                    createdCount = created,
                    updatedCount = skipped,
                    totalProcessed = family.inks.size
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, basePath)
            Result.failure(e)
        }
    }

    suspend fun adjustStockBottles(
        userId: String,
        ink: InkCartridge,
        deltaBottles: Int,
        reason: String,
        actionOverride: PrintActionType? = null,
        actor: AuditActor
    ): Result<Unit> {
        var docPath = "users/$userId/inks/${ink.id}"
        return try {
            val uid = requireUserId(userId)
            require(ink.id.isNotBlank()) { "ID tinta tidak valid." }
            require(deltaBottles in -1000..1000 && deltaBottles != 0) { "Perubahan stok tidak valid." }

            val newStock = (ink.stockBottles + deltaBottles).coerceIn(0L, 10000L)
            val actualDelta = (newStock - ink.stockBottles).toInt()
            if (actualDelta == 0) return Result.success(Unit)

            val inkRef = db.collection("users").document(uid).collection("inks").document(ink.id)
            docPath = inkRef.path
            val logRef = db.collection("users").document(uid).collection("print_logs").document()

            val action = actionOverride ?: if (actualDelta > 0) PrintActionType.RESTOCK else PrintActionType.ADJUST
            val cleanReason = reason.trim().ifBlank {
                if (actualDelta > 0) "Barang masuk cepat (+$actualDelta)" else "Barang keluar cepat ($actualDelta)"
            }

            db.runBatch { batch ->
                batch.update(
                    inkRef,
                    mapOf(
                        "stockBottles" to newStock,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    logRef,
                    buildAuditLogMap(
                        uid = uid,
                        inkId = ink.id,
                        inkLabel = buildInkLabel(ink),
                        actionType = action,
                        pagesCount = 0L,
                        coveragePercent = 5,
                        deltaBottles = actualDelta.toLong(),
                        deltaPercent = 0L,
                        reason = cleanReason,
                        actor = actor
                    )
                )
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordDamagedStock(
        userId: String,
        ink: InkCartridge,
        damagedBottles: Int,
        reason: String,
        actor: AuditActor
    ): Result<Unit> {
        return adjustStockBottles(
            userId = userId,
            ink = ink,
            deltaBottles = -damagedBottles.coerceIn(1, 1000),
            reason = reason.trim().ifBlank { "Tinta rusak / kadaluwarsa / bocor" },
            actionOverride = PrintActionType.DAMAGED,
            actor = actor
        )
    }

    suspend fun recordPrintOrReplacement(
        userId: String,
        ink: InkCartridge,
        newStockBottles: Long,
        newLevelPercent: Long,
        actionType: PrintActionType,
        pagesCount: Long,
        coveragePercent: Int,
        deltaBottles: Long,
        deltaPercent: Long,
        reason: String,
        actor: AuditActor
    ): Result<Unit> {
        var docPath = "users/$userId/inks/${ink.id}"
        return try {
            val uid = requireUserId(userId)
            require(ink.id.isNotBlank()) { "ID tinta tidak valid." }
            require(newStockBottles in 0L..10000L) { "Stok botol di luar batas." }
            require(newLevelPercent in 0L..100L) { "Level tangki harus 0–100%." }
            require(pagesCount in 0L..1000000L) { "Jumlah halaman tidak valid." }
            require(coveragePercent in 1..100) { "Cakupan cetak harus 1–100%." }

            val safeDeltaBottles = deltaBottles.coerceIn(-1000L, 1000L)
            val safeDeltaPercent = deltaPercent.coerceIn(-100L, 100L)

            val inkRef = db.collection("users").document(uid).collection("inks").document(ink.id)
            docPath = inkRef.path
            val logRef = db.collection("users").document(uid).collection("print_logs").document()

            db.runBatch { batch ->
                batch.update(
                    inkRef,
                    mapOf(
                        "stockBottles" to newStockBottles,
                        "currentLevelPercent" to newLevelPercent,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    logRef,
                    buildAuditLogMap(
                        uid = uid,
                        inkId = ink.id,
                        inkLabel = buildInkLabel(ink),
                        actionType = actionType,
                        pagesCount = pagesCount,
                        coveragePercent = coveragePercent,
                        deltaBottles = safeDeltaBottles,
                        deltaPercent = safeDeltaPercent,
                        reason = reason,
                        actor = actor
                    )
                )
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTankLevel(
        userId: String,
        ink: InkCartridge,
        newLevelPercent: Long,
        actor: AuditActor
    ): Result<Unit> {
        var docPath = "users/$userId/inks/${ink.id}"
        return try {
            val uid = requireUserId(userId)
            require(ink.id.isNotBlank()) { "ID tinta tidak valid." }
            val safeLevel = newLevelPercent.coerceIn(0L, 100L)
            val deltaPercent = (safeLevel - ink.currentLevelPercent).coerceIn(-100L, 100L)
            if (deltaPercent == 0L) return Result.success(Unit)

            val inkRef = db.collection("users").document(uid).collection("inks").document(ink.id)
            docPath = inkRef.path
            val logRef = db.collection("users").document(uid).collection("print_logs").document()

            db.runBatch { batch ->
                batch.update(
                    inkRef,
                    mapOf(
                        "stockBottles" to ink.stockBottles.coerceIn(0L, 10000L),
                        "currentLevelPercent" to safeLevel,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    logRef,
                    buildAuditLogMap(
                        uid = uid,
                        inkId = ink.id,
                        inkLabel = buildInkLabel(ink),
                        actionType = PrintActionType.ADJUST,
                        pagesCount = 0L,
                        coveragePercent = 5,
                        deltaBottles = 0L,
                        deltaPercent = deltaPercent,
                        reason = "Kalibrasi tangki aktif ($safeLevel%)",
                        actor = actor
                    )
                )
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun executeMultiColorPrintJob(
        userId: String,
        items: List<MultiPrintDeductionItem>,
        pagesCount: Long,
        coveragePercent: Int,
        actor: AuditActor
    ): Result<Unit> {
        val basePath = "users/$userId/inks"
        return try {
            val uid = requireUserId(userId)
            require(items.isNotEmpty()) { "Daftar tinta printer kosong." }
            require(pagesCount in 1L..1000000L) { "Jumlah halaman tidak valid." }
            require(coveragePercent in 1..100) { "Cakupan cetak harus 1–100%." }
            require(items.all { it.simulation.isSufficient && it.ink.id.isNotBlank() }) {
                "Salah satu warna tinta tidak mencukupi."
            }

            val userDoc = db.collection("users").document(uid)
            val inksCol = userDoc.collection("inks")
            val logsCol = userDoc.collection("print_logs")

            items.chunked(200).forEach { chunk ->
                db.runBatch { batch ->
                    chunk.forEach { entry ->
                        val ink = entry.ink
                        val sim = entry.simulation
                        val deltaBottles = (sim.resultingStockBottles - ink.stockBottles).coerceIn(-1000L, 1000L)
                        val deltaPercent = (sim.resultingLevelPercent - ink.currentLevelPercent).coerceIn(-100L, 100L)

                        batch.update(
                            inksCol.document(ink.id),
                            mapOf(
                                "stockBottles" to sim.resultingStockBottles.coerceIn(0L, 10000L),
                                "currentLevelPercent" to sim.resultingLevelPercent.coerceIn(0L, 100L),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        batch.set(
                            logsCol.document(),
                            buildAuditLogMap(
                                uid = uid,
                                inkId = ink.id,
                                inkLabel = buildInkLabel(ink),
                                actionType = PrintActionType.PRINT,
                                pagesCount = pagesCount,
                                coveragePercent = coveragePercent,
                                deltaBottles = deltaBottles,
                                deltaPercent = deltaPercent,
                                reason = "Cetak CMYK ${ink.printerModel}",
                                actor = actor
                            )
                        )
                    }
                }.await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, basePath)
            Result.failure(e)
        }
    }

    suspend fun restockBatch(
        userId: String,
        additions: List<Pair<InkCartridge, Int>>,
        actor: AuditActor
    ): Result<Int> {
        val basePath = "users/$userId/inks"
        return try {
            val uid = requireUserId(userId)
            val valid = additions.filter { (ink, qty) -> ink.id.isNotBlank() && qty in 1..1000 }
            if (valid.isEmpty()) return Result.success(0)

            val userDoc = db.collection("users").document(uid)
            val inksCol = userDoc.collection("inks")
            val logsCol = userDoc.collection("print_logs")
            var totalAddedBottles = 0

            valid.chunked(200).forEach { chunk ->
                db.runBatch { batch ->
                    chunk.forEach { (ink, qty) ->
                        val newStock = (ink.stockBottles + qty).coerceIn(0L, 10000L)
                        val actualDelta = (newStock - ink.stockBottles).coerceIn(0L, 1000L)
                        if (actualDelta > 0L) {
                            totalAddedBottles += actualDelta.toInt()
                            batch.update(
                                inksCol.document(ink.id),
                                mapOf(
                                    "stockBottles" to newStock,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                            batch.set(
                                logsCol.document(),
                                buildAuditLogMap(
                                    uid = uid,
                                    inkId = ink.id,
                                    inkLabel = buildInkLabel(ink),
                                    actionType = PrintActionType.RESTOCK,
                                    pagesCount = 0L,
                                    coveragePercent = 5,
                                    deltaBottles = actualDelta,
                                    deltaPercent = 0L,
                                    reason = "Terima barang restock (+$actualDelta btl)",
                                    actor = actor
                                )
                            )
                        }
                    }
                }.await()
            }

            Result.success(totalAddedBottles)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, basePath)
            Result.failure(e)
        }
    }

    suspend fun applyStockOpnameBatch(
        userId: String,
        adjustments: List<StockOpnameAdjustment>,
        actor: AuditActor
    ): Result<Int> {
        val basePath = "users/$userId/inks"
        return try {
            val uid = requireUserId(userId)
            val valid = adjustments.filter { it.ink.id.isNotBlank() && it.deltaBottles != 0L }
            if (valid.isEmpty()) return Result.success(0)

            val userDoc = db.collection("users").document(uid)
            val inksCol = userDoc.collection("inks")
            val logsCol = userDoc.collection("print_logs")
            var updatedCount = 0

            valid.chunked(200).forEach { chunk ->
                db.runBatch { batch ->
                    chunk.forEach { adj ->
                        val safePhysical = adj.physicalBottles.coerceIn(0L, 10000L)
                        val safeDelta = (safePhysical - adj.ink.stockBottles).coerceIn(-1000L, 1000L)
                        if (safeDelta != 0L) {
                            updatedCount++
                            batch.update(
                                inksCol.document(adj.ink.id),
                                mapOf(
                                    "stockBottles" to safePhysical,
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                            val diffStr = if (safeDelta > 0) "+$safeDelta" else "$safeDelta"
                            val reasonText = adj.reason.trim().ifBlank {
                                "Opname fisik $safePhysical vs sistem ${adj.ink.stockBottles} (selisih $diffStr)"
                            }
                            batch.set(
                                logsCol.document(),
                                buildAuditLogMap(
                                    uid = uid,
                                    inkId = adj.ink.id,
                                    inkLabel = buildInkLabel(adj.ink),
                                    actionType = PrintActionType.OPNAME,
                                    pagesCount = 0L,
                                    coveragePercent = 5,
                                    deltaBottles = safeDelta,
                                    deltaPercent = 0L,
                                    reason = reasonText,
                                    actor = actor
                                )
                            )
                        }
                    }
                }.await()
            }

            Result.success(updatedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, basePath)
            Result.failure(e)
        }
    }

    suspend fun deleteInk(userId: String, inkId: String): Result<Unit> {
        var docPath = "users/$userId/inks/$inkId"
        return try {
            val uid = requireUserId(userId)
            require(inkId.isNotBlank()) { "ID tinta tidak valid." }
            val docRef = db.collection("users").document(uid).collection("inks").document(inkId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deletePrintLog(userId: String, logId: String): Result<Unit> {
        var docPath = "users/$userId/print_logs/$logId"
        return try {
            val uid = requireUserId(userId)
            require(logId.isNotBlank()) { "ID riwayat tidak valid." }
            val docRef = db.collection("users").document(uid).collection("print_logs").document(logId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- Stock Out Approval Workflow (#21) ---

    fun observeStockRequests(userId: String): Flow<List<StockOutRequest>> = flow {
        require(userId.isNotBlank()) { "User ID kosong" }
        val uid = requireUserId(userId)
        val path = "users/$uid/stock_requests"
        emitAll(
            db.collection("users").document(uid).collection("stock_requests")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    snapshot.toObjects(
                        StockOutRequest::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    suspend fun createStockOutRequest(
        userId: String,
        ink: InkCartridge,
        requestedBottles: Long,
        reason: String,
        actor: AuditActor
    ): Result<String> {
        var docPath = "users/$userId/stock_requests"
        return try {
            val uid = requireUserId(userId)
            require(ink.id.isNotBlank()) { "ID tinta tidak valid." }
            val safeQty = requestedBottles.coerceIn(1L, 1000L)
            val docRef = db.collection("users").document(uid).collection("stock_requests").document()
            docPath = docRef.path
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "inkId" to ink.id,
                "inkLabel" to buildInkLabel(ink),
                "requestedBottles" to safeQty,
                "reason" to reason.trim().ifBlank { "Permintaan keluar barang" }.take(200),
                "requesterUid" to uid,
                "requesterName" to actor.name.trim().ifBlank { "Staf Gudang" }.take(80),
                "status" to RequestStatus.PENDING.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun approveStockOutRequest(
        userId: String,
        request: StockOutRequest,
        targetInk: InkCartridge,
        reviewNote: String,
        adminActor: AuditActor
    ): Result<Unit> {
        val reqPath = "users/$userId/stock_requests/${request.id}"
        return try {
            val uid = requireUserId(userId)
            require(request.id.isNotBlank() && targetInk.id == request.inkId) { "Permintaan tidak cocok dengan barang." }
            require(targetInk.stockBottles >= request.requestedBottles) {
                "Stok saat ini (${targetInk.stockBottles}) tidak cukup untuk mengeluarkan ${request.requestedBottles} botol."
            }

            val newStock = (targetInk.stockBottles - request.requestedBottles).coerceIn(0L, 10000L)
            val delta = -(targetInk.stockBottles - newStock).coerceIn(1L, 1000L)

            val userDoc = db.collection("users").document(uid)
            val reqRef = userDoc.collection("stock_requests").document(request.id)
            val inkRef = userDoc.collection("inks").document(targetInk.id)
            val logRef = userDoc.collection("print_logs").document()

            db.runBatch { batch ->
                batch.update(
                    inkRef,
                    mapOf(
                        "stockBottles" to newStock,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    reqRef,
                    mapOf(
                        "status" to RequestStatus.APPROVED.name,
                        "reviewedByName" to adminActor.name.trim().ifBlank { "Admin" }.take(80),
                        "reviewNote" to reviewNote.trim().ifBlank { "Disetujui" }.take(200),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    logRef,
                    buildAuditLogMap(
                        uid = uid,
                        inkId = targetInk.id,
                        inkLabel = request.inkLabel,
                        actionType = PrintActionType.ADJUST,
                        pagesCount = 0L,
                        coveragePercent = 5,
                        deltaBottles = delta,
                        deltaPercent = 0L,
                        reason = "Disetujui (${request.requesterName}): ${request.reason}".take(200),
                        actor = adminActor
                    )
                )
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, reqPath)
            Result.failure(e)
        }
    }

    suspend fun rejectStockOutRequest(
        userId: String,
        request: StockOutRequest,
        reviewNote: String,
        adminActor: AuditActor
    ): Result<Unit> {
        val reqPath = "users/$userId/stock_requests/${request.id}"
        return try {
            val uid = requireUserId(userId)
            require(request.id.isNotBlank()) { "ID permintaan tidak valid." }
            db.collection("users").document(uid).collection("stock_requests").document(request.id)
                .update(
                    mapOf(
                        "status" to RequestStatus.REJECTED.name,
                        "reviewedByName" to adminActor.name.trim().ifBlank { "Admin" }.take(80),
                        "reviewNote" to reviewNote.trim().ifBlank { "Ditolak" }.take(200),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, reqPath)
            Result.failure(e)
        }
    }

    // --- Suppliers & Purchase Orders (#22) ---

    fun observeSuppliers(userId: String): Flow<List<Supplier>> = flow {
        require(userId.isNotBlank()) { "User ID kosong" }
        val uid = requireUserId(userId)
        val path = "users/$uid/suppliers"
        emitAll(
            db.collection("users").document(uid).collection("suppliers")
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    snapshot.toObjects(
                        Supplier::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.name.lowercase() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    suspend fun saveSupplier(
        userId: String,
        existingId: String?,
        name: String,
        contactPerson: String,
        phone: String,
        email: String,
        address: String,
        leadTimeDays: Long,
        notes: String
    ): Result<String> {
        var docPath = "users/$userId/suppliers"
        return try {
            val uid = requireUserId(userId)
            val cleanName = name.trim()
            require(cleanName.length in 1..80) { "Nama supplier wajib 1–80 karakter." }
            val safeLead = leadTimeDays.coerceIn(0L, 365L)

            val col = db.collection("users").document(uid).collection("suppliers")
            if (existingId.isNullOrBlank()) {
                val docRef = col.document()
                docPath = docRef.path
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to cleanName,
                        "contactPerson" to contactPerson.trim().take(80),
                        "phone" to phone.trim().take(30),
                        "email" to email.trim().take(100),
                        "address" to address.trim().take(160),
                        "leadTimeDays" to safeLead,
                        "notes" to notes.trim().take(300),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(docRef.id)
            } else {
                val docRef = col.document(existingId)
                docPath = docRef.path
                docRef.update(
                    mapOf(
                        "name" to cleanName,
                        "contactPerson" to contactPerson.trim().take(80),
                        "phone" to phone.trim().take(30),
                        "email" to email.trim().take(100),
                        "address" to address.trim().take(160),
                        "leadTimeDays" to safeLead,
                        "notes" to notes.trim().take(300),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(existingId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSupplier(userId: String, supplierId: String): Result<Unit> {
        val docPath = "users/$userId/suppliers/$supplierId"
        return try {
            val uid = requireUserId(userId)
            require(supplierId.isNotBlank()) { "ID supplier tidak valid." }
            db.collection("users").document(uid).collection("suppliers").document(supplierId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observePurchaseOrders(userId: String): Flow<List<PurchaseOrder>> = flow {
        require(userId.isNotBlank()) { "User ID kosong" }
        val uid = requireUserId(userId)
        val path = "users/$uid/purchase_orders"
        emitAll(
            db.collection("users").document(uid).collection("purchase_orders")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(60)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    snapshot.toObjects(
                        PurchaseOrder::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    suspend fun createPurchaseOrder(
        userId: String,
        poNumber: String,
        supplier: Supplier?,
        supplierNameFallback: String,
        items: List<PurchaseOrderItem>,
        notes: String,
        actor: AuditActor
    ): Result<String> {
        var docPath = "users/$userId/purchase_orders"
        return try {
            val uid = requireUserId(userId)
            require(items.isNotEmpty()) { "Daftar barang PO tidak boleh kosong." }
            val totalQty = items.sumOf { it.qtyBottles.coerceAtLeast(1L) }.coerceIn(1L, 50000L)
            val totalCost = items.sumOf { it.qtyBottles * it.unitPriceIdr.coerceAtLeast(0L) }.coerceIn(0L, 2_000_000_000L)
            val supName = (supplier?.name ?: supplierNameFallback).trim().ifBlank { "Supplier Umum" }.take(80)
            val docRef = db.collection("users").document(uid).collection("purchase_orders").document()
            docPath = docRef.path

            docRef.set(
                mapOf(
                    "userId" to uid,
                    "poNumber" to poNumber.trim().take(40),
                    "supplierId" to (supplier?.id ?: "").take(128),
                    "supplierName" to supName,
                    "supplierPhone" to (supplier?.phone ?: "").take(30),
                    "status" to PurchaseOrderStatus.DRAFT.name,
                    "itemsJson" to PurchaseOrder.encodeOrderItems(items),
                    "totalBottles" to totalQty,
                    "totalEstimatedCostIdr" to totalCost,
                    "notes" to notes.trim().take(300),
                    "createdByName" to actor.name.trim().ifBlank { "Petugas" }.take(80),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updatePurchaseOrderStatus(
        userId: String,
        poId: String,
        status: PurchaseOrderStatus
    ): Result<Unit> {
        val docPath = "users/$userId/purchase_orders/$poId"
        return try {
            val uid = requireUserId(userId)
            require(poId.isNotBlank()) { "ID PO tidak valid." }
            db.collection("users").document(uid).collection("purchase_orders").document(poId)
                .update(
                    mapOf(
                        "status" to status.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun receivePurchaseOrder(
        userId: String,
        po: PurchaseOrder,
        currentInks: List<InkCartridge>,
        actor: AuditActor
    ): Result<Int> {
        val docPath = "users/$userId/purchase_orders/${po.id}"
        return try {
            val uid = requireUserId(userId)
            require(po.id.isNotBlank()) { "ID PO tidak valid." }
            val inkById = currentInks.associateBy { it.id }
            val itemsToAdd = po.parsedItems().mapNotNull { item ->
                val ink = inkById[item.inkId] ?: return@mapNotNull null
                ink to item.qtyBottles.coerceIn(1L, 1000L)
            }

            val userDoc = db.collection("users").document(uid)
            val inksCol = userDoc.collection("inks")
            val logsCol = userDoc.collection("print_logs")
            val poRef = userDoc.collection("purchase_orders").document(po.id)
            var totalAdded = 0

            db.runBatch { batch ->
                itemsToAdd.forEach { (ink, addQty) ->
                    val newStock = (ink.stockBottles + addQty).coerceIn(0L, 10000L)
                    val actualDelta = (newStock - ink.stockBottles).coerceIn(0L, 1000L)
                    if (actualDelta > 0L) {
                        totalAdded += actualDelta.toInt()
                        batch.update(
                            inksCol.document(ink.id),
                            mapOf(
                                "stockBottles" to newStock,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                        batch.set(
                            logsCol.document(),
                            buildAuditLogMap(
                                uid = uid,
                                inkId = ink.id,
                                inkLabel = buildInkLabel(ink),
                                actionType = PrintActionType.RESTOCK,
                                pagesCount = 0L,
                                coveragePercent = 5,
                                deltaBottles = actualDelta,
                                deltaPercent = 0L,
                                reason = "Terima PO ${po.poNumber} (${po.supplierName})".take(200),
                                actor = actor
                            )
                        )
                    }
                }
                batch.update(
                    poRef,
                    mapOf(
                        "status" to PurchaseOrderStatus.RECEIVED.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()

            Result.success(totalAdded)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deletePurchaseOrder(userId: String, poId: String): Result<Unit> {
        val docPath = "users/$userId/purchase_orders/$poId"
        return try {
            val uid = requireUserId(userId)
            db.collection("users").document(uid).collection("purchase_orders").document(poId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun restoreFromBackup(
        userId: String,
        existingInks: List<InkCartridge>,
        existingSuppliers: List<Supplier>,
        restoredInks: List<InkCartridge>,
        restoredSuppliers: List<Supplier>,
        canEditUnitPrice: Boolean
    ): Result<Pair<Int, Int>> {
        val basePath = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val userDoc = db.collection("users").document(uid)
            val inksCol = userDoc.collection("inks")
            val supCol = userDoc.collection("suppliers")
            var restoredInksCount = 0
            var restoredSupCount = 0

            val existingSupNames = existingSuppliers.associateBy { it.name.lowercase() }
            restoredSuppliers.filter { it.name.isNotBlank() && existingSupNames[it.name.lowercase()] == null }
                .chunked(200)
                .forEach { chunk ->
                    db.runBatch { batch ->
                        chunk.forEach { sup ->
                            batch.set(
                                supCol.document(),
                                mapOf(
                                    "userId" to uid,
                                    "name" to sup.name.take(80),
                                    "contactPerson" to sup.contactPerson.take(80),
                                    "phone" to sup.phone.take(30),
                                    "email" to sup.email.take(100),
                                    "address" to sup.address.take(160),
                                    "leadTimeDays" to sup.leadTimeDays.coerceIn(0L, 365L),
                                    "notes" to sup.notes.take(300),
                                    "createdAt" to FieldValue.serverTimestamp(),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                            restoredSupCount++
                        }
                    }.await()
                }

            restoredInks.chunked(200).forEach { chunk ->
                db.runBatch { batch ->
                    chunk.forEach { ink ->
                        val matched = existingInks.firstOrNull { ex ->
                            (ink.barcodeSku.isNotBlank() && ex.barcodeSku.equals(ink.barcodeSku, ignoreCase = true)) ||
                                (ex.brand.equals(ink.brand, ignoreCase = true) &&
                                    ex.printerModel.equals(ink.printerModel, ignoreCase = true) &&
                                    ex.inkCode.equals(ink.inkCode, ignoreCase = true) &&
                                    ex.resolvedColor == ink.resolvedColor &&
                                    ex.division.equals(ink.division, ignoreCase = true))
                        }
                        if (matched != null && matched.id.isNotBlank()) {
                            val upd = mutableMapOf<String, Any>(
                                "brand" to ink.brand.take(60),
                                "printerModel" to ink.printerModel.take(80),
                                "inkCode" to ink.inkCode.take(50),
                                "colorType" to ink.colorType,
                                "inkType" to ink.inkType,
                                "division" to ink.division.take(60),
                                "barcodeSku" to ink.barcodeSku.take(80),
                                "rackLocation" to ink.rackLocation.take(80),
                                "warehouseName" to ink.warehouseName.take(60),
                                "serialNumbersJson" to ink.serialNumbersJson.ifBlank { "[]" }.take(19500),
                                "photoBase64" to matched.photoBase64,
                                "stockBottles" to ink.stockBottles.coerceIn(0L, 10000L),
                                "currentLevelPercent" to ink.currentLevelPercent.coerceIn(0L, 100L),
                                "capacityMl" to ink.capacityMl.coerceIn(1L, 5000L),
                                "yieldPagesPerUnit" to ink.yieldPagesPerUnit.coerceIn(1L, 500000L),
                                "lowStockThreshold" to ink.lowStockThreshold.coerceIn(0L, 1000L),
                                "sheetRowId" to ink.sheetRowId.coerceIn(0L, 100000L),
                                "extraSummary" to ink.extraSummary.take(500),
                                "notes" to ink.notes.take(300),
                                "baseUnitName" to ink.baseUnitName.ifBlank { "Botol" }.take(30),
                                "packUnitName" to ink.packUnitName.take(30),
                                "unitsPerPack" to ink.unitsPerPack.coerceIn(1L, 1000L),
                                "batchCode" to ink.batchCode.take(50),
                                "expiryDateMillis" to ink.expiryDateMillis.coerceAtLeast(0L),
                                "supplierId" to ink.supplierId.take(128),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                            if (canEditUnitPrice) {
                                upd["unitPriceIdr"] = ink.unitPriceIdr.coerceIn(0L, 100_000_000L)
                            }
                            batch.update(inksCol.document(matched.id), upd)
                        } else {
                            val payload = mutableMapOf<String, Any>(
                                "userId" to uid,
                                "brand" to ink.brand.take(60),
                                "printerModel" to ink.printerModel.take(80),
                                "inkCode" to ink.inkCode.take(50),
                                "colorType" to ink.colorType,
                                "inkType" to ink.inkType,
                                "division" to ink.division.take(60),
                                "barcodeSku" to ink.barcodeSku.take(80),
                                "rackLocation" to ink.rackLocation.take(80),
                                "warehouseName" to ink.warehouseName.take(60),
                                "serialNumbersJson" to ink.serialNumbersJson.ifBlank { "[]" }.take(19500),
                                "unitPriceIdr" to if (canEditUnitPrice) ink.unitPriceIdr.coerceIn(0L, 100_000_000L) else 0L,
                                "stockBottles" to ink.stockBottles.coerceIn(0L, 10000L),
                                "currentLevelPercent" to ink.currentLevelPercent.coerceIn(0L, 100L),
                                "capacityMl" to ink.capacityMl.coerceIn(1L, 5000L),
                                "yieldPagesPerUnit" to ink.yieldPagesPerUnit.coerceIn(1L, 500000L),
                                "lowStockThreshold" to ink.lowStockThreshold.coerceIn(0L, 1000L),
                                "sheetRowId" to ink.sheetRowId.coerceIn(0L, 100000L),
                                "extraSummary" to ink.extraSummary.take(500),
                                "notes" to ink.notes.take(300),
                                "baseUnitName" to ink.baseUnitName.ifBlank { "Botol" }.take(30),
                                "packUnitName" to ink.packUnitName.take(30),
                                "unitsPerPack" to ink.unitsPerPack.coerceIn(1L, 1000L),
                                "batchCode" to ink.batchCode.take(50),
                                "expiryDateMillis" to ink.expiryDateMillis.coerceAtLeast(0L),
                                "supplierId" to ink.supplierId.take(128),
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                            batch.set(inksCol.document(), payload)
                        }
                        restoredInksCount++
                    }
                }.await()
            }

            Result.success(restoredInksCount to restoredSupCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, basePath)
            Result.failure(e)
        }
    }

    // --- #24 & #25 Multi-Warehouse, Stock Transfer & Serial Number Tracking ---

    fun observeWarehouses(userId: String): Flow<List<WarehouseLocation>> = flow {
        require(userId.isNotBlank()) { "User ID kosong" }
        val uid = requireUserId(userId)
        val path = "users/$uid/warehouses"
        emitAll(
            db.collection("users").document(uid).collection("warehouses")
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    snapshot.toObjects(
                        WarehouseLocation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareByDescending<WarehouseLocation> { it.defaultLocation }.thenBy { it.name.lowercase() })
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    suspend fun saveWarehouse(
        userId: String,
        existingId: String?,
        name: String,
        code: String,
        address: String,
        defaultLocation: Boolean
    ): Result<String> {
        var docPath = "users/$userId/warehouses"
        return try {
            val uid = requireUserId(userId)
            val cleanName = name.trim().take(60)
            val cleanCode = code.trim().uppercase().take(24)
            require(cleanName.isNotEmpty()) { "Nama gudang wajib diisi." }
            require(cleanCode.isNotEmpty()) { "Kode gudang wajib diisi." }
            val col = db.collection("users").document(uid).collection("warehouses")
            if (existingId.isNullOrBlank()) {
                val docRef = col.document()
                docPath = docRef.path
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to cleanName,
                        "code" to cleanCode,
                        "address" to address.trim().take(160),
                        "defaultLocation" to defaultLocation,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(docRef.id)
            } else {
                val docRef = col.document(existingId)
                docPath = docRef.path
                docRef.update(
                    mapOf(
                        "name" to cleanName,
                        "code" to cleanCode,
                        "address" to address.trim().take(160),
                        "defaultLocation" to defaultLocation,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(existingId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteWarehouse(userId: String, warehouseId: String): Result<Unit> {
        val docPath = "users/$userId/warehouses/$warehouseId"
        return try {
            val uid = requireUserId(userId)
            db.collection("users").document(uid).collection("warehouses").document(warehouseId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeStockTransfers(userId: String): Flow<List<StockTransfer>> = flow {
        require(userId.isNotBlank()) { "User ID kosong" }
        val uid = requireUserId(userId)
        val path = "users/$uid/stock_transfers"
        emitAll(
            db.collection("users").document(uid).collection("stock_transfers")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(60)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    snapshot.toObjects(
                        StockTransfer::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    suspend fun transferStockBetweenWarehouses(
        userId: String,
        sourceInk: InkCartridge,
        existingInks: List<InkCartridge>,
        toWarehouse: String,
        qtyBottles: Int,
        selectedSerials: List<String>,
        notes: String,
        canEditUnitPrice: Boolean,
        actor: AuditActor
    ): Result<Unit> {
        val basePath = "users/$userId/stock_transfers"
        return try {
            val uid = requireUserId(userId)
            require(sourceInk.id.isNotBlank()) { "ID tinta asal tidak valid." }
            val cleanTargetWh = toWarehouse.trim().take(60)
            val fromWh = sourceInk.effectiveWarehouse().take(60)
            require(cleanTargetWh.isNotEmpty()) { "Gudang tujuan wajib diisi." }
            require(!cleanTargetWh.equals(fromWh, ignoreCase = true)) { "Gudang tujuan harus berbeda dari gudang asal." }
            require(qtyBottles in 1..sourceInk.stockBottles.toInt().coerceAtLeast(0)) {
                "Jumlah transfer ($qtyBottles) melebihi stok asal (${sourceInk.stockBottles})."
            }

            val userDoc = db.collection("users").document(uid)
            val inksCol = userDoc.collection("inks")
            val logsCol = userDoc.collection("print_logs")
            val transfersCol = userDoc.collection("stock_transfers")

            val matchingTarget = existingInks.firstOrNull { ex ->
                ex.id != sourceInk.id &&
                    ex.effectiveWarehouse().equals(cleanTargetWh, ignoreCase = true) &&
                    ex.brand.equals(sourceInk.brand, ignoreCase = true) &&
                    ex.printerModel.equals(sourceInk.printerModel, ignoreCase = true) &&
                    ex.inkCode.equals(sourceInk.inkCode, ignoreCase = true) &&
                    ex.resolvedColor == sourceInk.resolvedColor
            }

            val cleanTransferSerials = selectedSerials.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            val updatedSourceSerials = sourceInk.parsedSerialNumbers().filterNot { it in cleanTransferSerials }
            val sourceNewStock = (sourceInk.stockBottles - qtyBottles).coerceIn(0L, 10000L)

            val targetRef = matchingTarget?.id?.takeIf { it.isNotBlank() }?.let { inksCol.document(it) }
                ?: inksCol.document()
            val transferRef = transfersCol.document()

            db.runBatch { batch ->
                // 1. Deduct source ink
                batch.update(
                    inksCol.document(sourceInk.id),
                    mapOf(
                        "stockBottles" to sourceNewStock,
                        "serialNumbersJson" to InkCartridge.encodeSerialNumbers(updatedSourceSerials),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )

                // 2. Increment or create target ink
                if (matchingTarget != null) {
                    val targetNewStock = (matchingTarget.stockBottles + qtyBottles).coerceIn(0L, 10000L)
                    val targetSerials = (matchingTarget.parsedSerialNumbers() + cleanTransferSerials).distinct()
                    batch.update(
                        targetRef,
                        mapOf(
                            "stockBottles" to targetNewStock,
                            "serialNumbersJson" to InkCartridge.encodeSerialNumbers(targetSerials),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                } else {
                    val payload = mutableMapOf<String, Any>(
                        "userId" to uid,
                        "brand" to sourceInk.brand.take(60),
                        "printerModel" to sourceInk.printerModel.take(80),
                        "inkCode" to sourceInk.inkCode.take(50),
                        "colorType" to sourceInk.colorType,
                        "inkType" to sourceInk.inkType,
                        "division" to sourceInk.division.take(60),
                        "barcodeSku" to sourceInk.barcodeSku.take(80),
                        "rackLocation" to sourceInk.rackLocation.take(80),
                        "warehouseName" to cleanTargetWh,
                        "serialNumbersJson" to InkCartridge.encodeSerialNumbers(cleanTransferSerials),
                        "unitPriceIdr" to if (canEditUnitPrice) sourceInk.unitPriceIdr.coerceIn(0L, 100_000_000L) else 0L,
                        "stockBottles" to qtyBottles.toLong().coerceIn(0L, 10000L),
                        "currentLevelPercent" to 100L,
                        "capacityMl" to sourceInk.capacityMl.coerceIn(1L, 5000L),
                        "yieldPagesPerUnit" to sourceInk.yieldPagesPerUnit.coerceIn(1L, 500000L),
                        "lowStockThreshold" to sourceInk.lowStockThreshold.coerceIn(0L, 1000L),
                        "sheetRowId" to 0L,
                        "baseUnitName" to sourceInk.baseUnitName.ifBlank { "Botol" }.take(30),
                        "packUnitName" to sourceInk.packUnitName.take(30),
                        "unitsPerPack" to sourceInk.unitsPerPack.coerceIn(1L, 1000L),
                        "batchCode" to sourceInk.batchCode.take(50),
                        "expiryDateMillis" to sourceInk.expiryDateMillis.coerceAtLeast(0L),
                        "supplierId" to sourceInk.supplierId.take(128),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    batch.set(targetRef, payload)
                }

                // 3. Record StockTransfer
                batch.set(
                    transferRef,
                    mapOf(
                        "userId" to uid,
                        "sourceInkId" to sourceInk.id,
                        "targetInkId" to targetRef.id,
                        "inkLabel" to buildInkLabel(sourceInk),
                        "fromWarehouse" to fromWh,
                        "toWarehouse" to cleanTargetWh,
                        "qtyBottles" to qtyBottles.toLong(),
                        "serialNumbers" to cleanTransferSerials.joinToString(", ").take(1000),
                        "notes" to notes.trim().take(200),
                        "actorName" to actor.name.trim().ifBlank { "Petugas" }.take(80),
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )

                // 4. Audit Logs for source & target
                batch.set(
                    logsCol.document(),
                    buildAuditLogMap(
                        uid = uid,
                        inkId = sourceInk.id,
                        inkLabel = buildInkLabel(sourceInk),
                        actionType = PrintActionType.TRANSFER,
                        pagesCount = 0L,
                        coveragePercent = 5,
                        deltaBottles = -qtyBottles.toLong(),
                        deltaPercent = 0L,
                        reason = "Transfer keluar $fromWh -> $cleanTargetWh ($qtyBottles unit)",
                        actor = actor
                    )
                )
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, basePath)
            Result.failure(e)
        }
    }

    // --- #26 Item Loan & Return Workflow ---

    fun observeItemLoans(userId: String): Flow<List<ItemLoan>> = flow {
        require(userId.isNotBlank()) { "User ID kosong" }
        val uid = requireUserId(userId)
        val path = "users/$uid/item_loans"
        emitAll(
            db.collection("users").document(uid).collection("item_loans")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(80)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    snapshot.toObjects(
                        ItemLoan::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    suspend fun createItemLoan(
        userId: String,
        ink: InkCartridge,
        borrowerName: String,
        borrowerDivision: String,
        qtyBottles: Int,
        selectedSerials: List<String>,
        dueDateMillis: Long,
        notes: String,
        actor: AuditActor
    ): Result<String> {
        var docPath = "users/$userId/item_loans"
        return try {
            val uid = requireUserId(userId)
            val cleanBorrower = borrowerName.trim().take(80)
            require(cleanBorrower.isNotEmpty()) { "Nama peminjam wajib diisi." }
            require(ink.id.isNotBlank()) { "Barang tidak valid." }
            require(qtyBottles in 1..ink.stockBottles.toInt().coerceAtLeast(0)) {
                "Stok tersedia (${ink.stockBottles}) tidak cukup untuk dipinjam $qtyBottles."
            }

            val cleanSerials = selectedSerials.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
            val remainingSerials = ink.parsedSerialNumbers().filterNot { it in cleanSerials }
            val newStock = (ink.stockBottles - qtyBottles).coerceIn(0L, 10000L)

            val userDoc = db.collection("users").document(uid)
            val loanRef = userDoc.collection("item_loans").document()
            docPath = loanRef.path
            val inkRef = userDoc.collection("inks").document(ink.id)
            val logRef = userDoc.collection("print_logs").document()

            db.runBatch { batch ->
                batch.update(
                    inkRef,
                    mapOf(
                        "stockBottles" to newStock,
                        "serialNumbersJson" to InkCartridge.encodeSerialNumbers(remainingSerials),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    loanRef,
                    mapOf(
                        "userId" to uid,
                        "inkId" to ink.id,
                        "inkLabel" to buildInkLabel(ink),
                        "borrowerName" to cleanBorrower,
                        "borrowerDivision" to borrowerDivision.trim().take(60),
                        "qtyBottles" to qtyBottles.toLong().coerceIn(1L, 1000L),
                        "serialNumbers" to cleanSerials.joinToString(", ").take(1000),
                        "status" to LoanStatus.BORROWED.name,
                        "dueDateMillis" to dueDateMillis.coerceIn(0L, 4_102_444_800_000L),
                        "returnedAtMillis" to 0L,
                        "notes" to notes.trim().take(200),
                        "actorName" to actor.name.trim().ifBlank { "Petugas" }.take(80),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    logRef,
                    buildAuditLogMap(
                        uid = uid,
                        inkId = ink.id,
                        inkLabel = buildInkLabel(ink),
                        actionType = PrintActionType.LOAN,
                        pagesCount = 0L,
                        coveragePercent = 5,
                        deltaBottles = -qtyBottles.toLong(),
                        deltaPercent = 0L,
                        reason = "Dipinjam oleh $cleanBorrower" + if (borrowerDivision.isNotBlank()) " ($borrowerDivision)" else "",
                        actor = actor
                    )
                )
            }.await()

            Result.success(loanRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun returnItemLoan(
        userId: String,
        loan: ItemLoan,
        targetInk: InkCartridge?,
        returnNotes: String,
        actor: AuditActor
    ): Result<Unit> {
        val docPath = "users/$userId/item_loans/${loan.id}"
        return try {
            val uid = requireUserId(userId)
            require(loan.id.isNotBlank()) { "ID peminjaman tidak valid." }
            val userDoc = db.collection("users").document(uid)
            val loanRef = userDoc.collection("item_loans").document(loan.id)
            val nowMillis = System.currentTimeMillis()

            db.runBatch { batch ->
                batch.update(
                    loanRef,
                    mapOf(
                        "status" to LoanStatus.RETURNED.name,
                        "returnedAtMillis" to nowMillis,
                        "notes" to returnNotes.trim().ifBlank { loan.notes }.take(200),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (targetInk != null && targetInk.id.isNotBlank()) {
                    val returnedSerials = InkCartridge.parseSerialInputText(loan.serialNumbers)
                    val mergedSerials = (targetInk.parsedSerialNumbers() + returnedSerials).distinct()
                    val newStock = (targetInk.stockBottles + loan.qtyBottles).coerceIn(0L, 10000L)
                    batch.update(
                        userDoc.collection("inks").document(targetInk.id),
                        mapOf(
                            "stockBottles" to newStock,
                            "serialNumbersJson" to InkCartridge.encodeSerialNumbers(mergedSerials),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    batch.set(
                        userDoc.collection("print_logs").document(),
                        buildAuditLogMap(
                            uid = uid,
                            inkId = targetInk.id,
                            inkLabel = loan.inkLabel,
                            actionType = PrintActionType.RETURN,
                            pagesCount = 0L,
                            coveragePercent = 5,
                            deltaBottles = loan.qtyBottles.coerceIn(1L, 1000L),
                            deltaPercent = 0L,
                            reason = "Dikembalikan oleh ${loan.borrowerName}",
                            actor = actor
                        )
                    )
                }
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteItemLoan(userId: String, loanId: String): Result<Unit> {
        val docPath = "users/$userId/item_loans/$loanId"
        return try {
            val uid = requireUserId(userId)
            db.collection("users").document(uid).collection("item_loans").document(loanId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- #27 Bundling / Kitting ---

    fun observeProductBundles(userId: String): Flow<List<ProductBundle>> = flow {
        require(userId.isNotBlank()) { "User ID kosong" }
        val uid = requireUserId(userId)
        val path = "users/$uid/bundles"
        emitAll(
            db.collection("users").document(uid).collection("bundles")
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    snapshot.toObjects(
                        ProductBundle::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.name.lowercase() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    suspend fun saveProductBundle(
        userId: String,
        existingId: String?,
        name: String,
        bundleSku: String,
        components: List<BundleComponentItem>,
        notes: String
    ): Result<String> {
        var docPath = "users/$userId/bundles"
        return try {
            val uid = requireUserId(userId)
            val cleanName = name.trim().take(80)
            require(cleanName.isNotEmpty()) { "Nama paket wajib diisi." }
            require(components.isNotEmpty()) { "Pilih minimal 1 komponen barang dalam paket." }
            val col = db.collection("users").document(uid).collection("bundles")
            val encoded = ProductBundle.encodeComponents(components)
            if (existingId.isNullOrBlank()) {
                val docRef = col.document()
                docPath = docRef.path
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to cleanName,
                        "bundleSku" to bundleSku.trim().take(60),
                        "itemsJson" to encoded,
                        "notes" to notes.trim().take(200),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(docRef.id)
            } else {
                val docRef = col.document(existingId)
                docPath = docRef.path
                docRef.update(
                    mapOf(
                        "name" to cleanName,
                        "bundleSku" to bundleSku.trim().take(60),
                        "itemsJson" to encoded,
                        "notes" to notes.trim().take(200),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(existingId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProductBundle(userId: String, bundleId: String): Result<Unit> {
        val docPath = "users/$userId/bundles/$bundleId"
        return try {
            val uid = requireUserId(userId)
            db.collection("users").document(uid).collection("bundles").document(bundleId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun executeBundleIssuance(
        userId: String,
        bundle: ProductBundle,
        kitCount: Int,
        existingInks: List<InkCartridge>,
        actor: AuditActor
    ): Result<Int> {
        val basePath = "users/$userId/bundles/${bundle.id}"
        return try {
            val uid = requireUserId(userId)
            require(kitCount in 1..100) { "Jumlah paket tidak valid." }
            val inkById = existingInks.associateBy { it.id }
            val components = bundle.parsedComponents()
            require(components.isNotEmpty()) { "Paket tidak memiliki komponen barang." }

            val deductions = components.map { comp ->
                val ink = inkById[comp.inkId]
                    ?: throw IllegalStateException("Komponen '${comp.inkLabel}' tidak ditemukan di inventaris.")
                val needed = comp.qtyBottles * kitCount
                if (ink.stockBottles < needed) {
                    throw IllegalStateException("Stok '${ink.brand} ${ink.inkCode}' kurang (butuh $needed, sisa ${ink.stockBottles}).")
                }
                ink to needed
            }

            val userDoc = db.collection("users").document(uid)
            val inksCol = userDoc.collection("inks")
            val logsCol = userDoc.collection("print_logs")
            var totalDeducted = 0

            db.runBatch { batch ->
                deductions.forEach { (ink, needed) ->
                    val newStock = (ink.stockBottles - needed).coerceIn(0L, 10000L)
                    totalDeducted += needed.toInt()
                    batch.update(
                        inksCol.document(ink.id),
                        mapOf(
                            "stockBottles" to newStock,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    batch.set(
                        logsCol.document(),
                        buildAuditLogMap(
                            uid = uid,
                            inkId = ink.id,
                            inkLabel = buildInkLabel(ink),
                            actionType = PrintActionType.BUNDLE,
                            pagesCount = 0L,
                            coveragePercent = 5,
                            deltaBottles = -needed.coerceIn(1L, 1000L),
                            deltaPercent = 0L,
                            reason = "Keluar paket ${bundle.name} (${kitCount}x)",
                            actor = actor
                        )
                    )
                }
            }.await()

            Result.success(totalDeducted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, basePath)
            Result.failure(e)
        }
    }

    // --- #32 Recycle Bin (30-Day Soft Delete) & Undo ---

    fun observeRecycleBin(userId: String): Flow<List<DeletedInventoryItem>> = flow {
        require(userId.isNotBlank()) { "User ID kosong" }
        val uid = requireUserId(userId)
        val path = "users/$uid/recycle_bin"
        emitAll(
            db.collection("users").document(uid).collection("recycle_bin")
                .orderBy("deletedAtMillis", Query.Direction.DESCENDING)
                .limit(60)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    snapshot.toObjects(
                        DeletedInventoryItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    suspend fun softDeleteInkToRecycleBin(
        userId: String,
        ink: InkCartridge,
        actor: AuditActor
    ): Result<Unit> {
        val docPath = "users/$userId/recycle_bin"
        return try {
            val uid = requireUserId(userId)
            require(ink.id.isNotBlank()) { "ID tinta tidak valid." }
            val userDoc = db.collection("users").document(uid)
            val inkRef = userDoc.collection("inks").document(ink.id)
            val trashRef = userDoc.collection("recycle_bin").document()
            val now = System.currentTimeMillis()
            val expires = now + DeletedInventoryItem.RETENTION_MILLIS

            db.runBatch { batch ->
                batch.set(
                    trashRef,
                    mapOf(
                        "userId" to uid,
                        "originalInkId" to ink.id,
                        "inkLabel" to buildInkLabel(ink),
                        "inkSnapshotJson" to DeletedInventoryItem.encodeInkSnapshot(ink),
                        "deletedByName" to actor.name.trim().ifBlank { "Admin" }.take(80),
                        "deletedAtMillis" to now,
                        "expiresAtMillis" to expires,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.delete(inkRef)
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun restoreFromRecycleBin(
        userId: String,
        trashItem: DeletedInventoryItem,
        canEditUnitPrice: Boolean,
        actor: AuditActor
    ): Result<Unit> {
        val docPath = "users/$userId/recycle_bin/${trashItem.id}"
        return try {
            val uid = requireUserId(userId)
            val decoded = trashItem.decodeInkSnapshot()
                ?: throw IllegalStateException("Snapshot barang rusak atau tidak dapat dipulihkan.")

            val userDoc = db.collection("users").document(uid)
            val inksCol = userDoc.collection("inks")
            val restoredRef = if (trashItem.originalInkId.isNotBlank()) {
                inksCol.document(trashItem.originalInkId)
            } else {
                inksCol.document()
            }
            val trashRef = userDoc.collection("recycle_bin").document(trashItem.id)
            val logRef = userDoc.collection("print_logs").document()

            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "brand" to decoded.brand.take(60),
                "printerModel" to decoded.printerModel.take(80),
                "inkCode" to decoded.inkCode.take(50),
                "colorType" to decoded.colorType,
                "inkType" to decoded.inkType,
                "division" to decoded.division.take(60),
                "barcodeSku" to decoded.barcodeSku.take(80),
                "rackLocation" to decoded.rackLocation.take(80),
                "warehouseName" to decoded.warehouseName.take(60),
                "serialNumbersJson" to decoded.serialNumbersJson.ifBlank { "[]" }.take(19500),
                "unitPriceIdr" to if (canEditUnitPrice) decoded.unitPriceIdr.coerceIn(0L, 100_000_000L) else 0L,
                "stockBottles" to decoded.stockBottles.coerceIn(0L, 10000L),
                "currentLevelPercent" to decoded.currentLevelPercent.coerceIn(0L, 100L),
                "capacityMl" to decoded.capacityMl.coerceIn(1L, 5000L),
                "yieldPagesPerUnit" to decoded.yieldPagesPerUnit.coerceIn(1L, 500000L),
                "lowStockThreshold" to decoded.lowStockThreshold.coerceIn(0L, 1000L),
                "sheetRowId" to decoded.sheetRowId.coerceIn(0L, 100000L),
                "extraSummary" to decoded.extraSummary.take(500),
                "notes" to decoded.notes.take(300),
                "baseUnitName" to decoded.baseUnitName.ifBlank { "Botol" }.take(30),
                "packUnitName" to decoded.packUnitName.take(30),
                "unitsPerPack" to decoded.unitsPerPack.coerceIn(1L, 1000L),
                "batchCode" to decoded.batchCode.take(50),
                "expiryDateMillis" to decoded.expiryDateMillis.coerceAtLeast(0L),
                "supplierId" to decoded.supplierId.take(128),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (decoded.photoBase64.isNotBlank()) {
                payload["photoBase64"] = decoded.photoBase64.take(120000)
            }

            db.runBatch { batch ->
                batch.set(restoredRef, payload)
                batch.delete(trashRef)
                batch.set(
                    logRef,
                    buildAuditLogMap(
                        uid = uid,
                        inkId = restoredRef.id,
                        inkLabel = trashItem.inkLabel,
                        actionType = PrintActionType.RESTORE,
                        pagesCount = 0L,
                        coveragePercent = 5,
                        deltaBottles = decoded.stockBottles.coerceIn(-1000L, 1000L),
                        deltaPercent = 0L,
                        reason = "Dipulihkan dari Recycle Bin",
                        actor = actor
                    )
                )
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun purgeRecycleBinItem(userId: String, trashId: String): Result<Unit> {
        val docPath = "users/$userId/recycle_bin/$trashId"
        return try {
            val uid = requireUserId(userId)
            db.collection("users").document(uid).collection("recycle_bin").document(trashId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun executeUndoStockTransaction(
        userId: String,
        undo: UndoableStockTransaction,
        currentInk: InkCartridge,
        actor: AuditActor
    ): Result<Unit> {
        val docPath = "users/$userId/inks/${undo.inkId}"
        return try {
            val uid = requireUserId(userId)
            val deltaBottles = (undo.previousStockBottles - currentInk.stockBottles).coerceIn(-1000L, 1000L)
            val deltaPercent = (undo.previousLevelPercent - currentInk.currentLevelPercent).coerceIn(-100L, 100L)
            val userDoc = db.collection("users").document(uid)

            db.runBatch { batch ->
                batch.update(
                    userDoc.collection("inks").document(undo.inkId),
                    mapOf(
                        "stockBottles" to undo.previousStockBottles.coerceIn(0L, 10000L),
                        "currentLevelPercent" to undo.previousLevelPercent.coerceIn(0L, 100L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    userDoc.collection("print_logs").document(),
                    buildAuditLogMap(
                        uid = uid,
                        inkId = undo.inkId,
                        inkLabel = undo.inkLabel,
                        actionType = PrintActionType.RESTORE,
                        pagesCount = 0L,
                        coveragePercent = 5,
                        deltaBottles = deltaBottles,
                        deltaPercent = deltaPercent,
                        reason = "Undo transaksi: ${undo.summary}".take(200),
                        actor = actor
                    )
                )
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- #33 Bad Stock & Supplier Returns ---

    fun observeBadStockRecords(userId: String): Flow<List<BadStockRecord>> = flow {
        require(userId.isNotBlank()) { "User ID kosong" }
        val uid = requireUserId(userId)
        val path = "users/$uid/bad_stock"
        emitAll(
            db.collection("users").document(uid).collection("bad_stock")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(80)
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    snapshot.toObjects(
                        BadStockRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    suspend fun recordBadStockQuarantine(
        userId: String,
        ink: InkCartridge,
        qtyBottles: Int,
        conditionType: BadStockType,
        supplier: Supplier?,
        reason: String,
        actor: AuditActor
    ): Result<String> {
        var docPath = "users/$userId/bad_stock"
        return try {
            val uid = requireUserId(userId)
            require(ink.id.isNotBlank()) { "ID tinta tidak valid." }
            require(qtyBottles in 1..ink.stockBottles.toInt().coerceAtLeast(0)) {
                "Jumlah karantina ($qtyBottles) melebihi stok baik saat ini (${ink.stockBottles})."
            }

            val userDoc = db.collection("users").document(uid)
            val inkRef = userDoc.collection("inks").document(ink.id)
            val badRef = userDoc.collection("bad_stock").document()
            docPath = badRef.path
            val logRef = userDoc.collection("print_logs").document()
            val newStock = (ink.stockBottles - qtyBottles).coerceIn(0L, 10000L)
            val cleanReason = reason.trim().ifBlank { conditionType.label }.take(200)

            db.runBatch { batch ->
                batch.update(
                    inkRef,
                    mapOf(
                        "stockBottles" to newStock,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    badRef,
                    mapOf(
                        "userId" to uid,
                        "inkId" to ink.id,
                        "inkLabel" to buildInkLabel(ink),
                        "supplierId" to (supplier?.id ?: ink.supplierId).take(128),
                        "supplierName" to (supplier?.name ?: "").take(80),
                        "qtyBottles" to qtyBottles.toLong(),
                        "conditionType" to conditionType.name,
                        "status" to BadStockStatus.QUARANTINE.name,
                        "reason" to cleanReason,
                        "actorName" to actor.name.trim().ifBlank { "Petugas" }.take(80),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.set(
                    logRef,
                    buildAuditLogMap(
                        uid = uid,
                        inkId = ink.id,
                        inkLabel = buildInkLabel(ink),
                        actionType = if (conditionType == BadStockType.RETURN_TO_SUPPLIER) {
                            PrintActionType.SUPPLIER_RETURN
                        } else {
                            PrintActionType.DAMAGED
                        },
                        pagesCount = 0L,
                        coveragePercent = 5,
                        deltaBottles = -qtyBottles.toLong(),
                        deltaPercent = 0L,
                        reason = "${conditionType.label}: $cleanReason".take(200),
                        actor = actor
                    )
                )
            }.await()

            Result.success(badRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateBadStockStatus(
        userId: String,
        record: BadStockRecord,
        nextStatus: BadStockStatus,
        targetInk: InkCartridge?,
        actor: AuditActor
    ): Result<Unit> {
        val docPath = "users/$userId/bad_stock/${record.id}"
        return try {
            val uid = requireUserId(userId)
            val userDoc = db.collection("users").document(uid)
            val badRef = userDoc.collection("bad_stock").document(record.id)

            db.runBatch { batch ->
                batch.update(
                    badRef,
                    mapOf(
                        "status" to nextStatus.name,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                if (nextStatus == BadStockStatus.REPLACED &&
                    record.resolvedStatus != BadStockStatus.REPLACED &&
                    targetInk != null && targetInk.id.isNotBlank()
                ) {
                    val newStock = (targetInk.stockBottles + record.qtyBottles).coerceIn(0L, 10000L)
                    batch.update(
                        userDoc.collection("inks").document(targetInk.id),
                        mapOf(
                            "stockBottles" to newStock,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    batch.set(
                        userDoc.collection("print_logs").document(),
                        buildAuditLogMap(
                            uid = uid,
                            inkId = targetInk.id,
                            inkLabel = record.inkLabel,
                            actionType = PrintActionType.RESTOCK,
                            pagesCount = 0L,
                            coveragePercent = 5,
                            deltaBottles = record.qtyBottles.coerceIn(1L, 1000L),
                            deltaPercent = 0L,
                            reason = "Terima barang pengganti retur (${record.supplierName.ifBlank { "Pemasok" }})",
                            actor = actor
                        )
                    )
                }
            }.await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteBadStockRecord(userId: String, recordId: String): Result<Unit> {
        val docPath = "users/$userId/bad_stock/$recordId"
        return try {
            val uid = requireUserId(userId)
            db.collection("users").document(uid).collection("bad_stock").document(recordId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- #34 Quick Shift PIN Profiles ---

    fun observeShiftProfiles(userId: String): Flow<List<ShiftProfile>> = flow {
        require(userId.isNotBlank()) { "User ID kosong" }
        val uid = requireUserId(userId)
        val path = "users/$uid/shift_profiles"
        emitAll(
            db.collection("users").document(uid).collection("shift_profiles")
                .snapshots(MetadataChanges.INCLUDE)
                .map { snapshot ->
                    snapshot.toObjects(
                        ShiftProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.staffName.lowercase() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    suspend fun saveShiftProfile(
        userId: String,
        existingId: String?,
        staffName: String,
        role: UserRole,
        rawPin: String
    ): Result<String> {
        var docPath = "users/$userId/shift_profiles"
        return try {
            val uid = requireUserId(userId)
            val cleanName = staffName.trim().take(80)
            val cleanPin = rawPin.trim()
            require(cleanName.isNotEmpty()) { "Nama petugas shift wajib diisi." }
            require(cleanPin.length in 4..8 && cleanPin.all { it.isDigit() }) {
                "PIN harus berupa 4–8 digit angka."
            }
            val pinHash = ShiftProfile.hashPin(cleanPin)
            val col = db.collection("users").document(uid).collection("shift_profiles")

            if (existingId.isNullOrBlank()) {
                val docRef = col.document()
                docPath = docRef.path
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "staffName" to cleanName,
                        "role" to role.name,
                        "pinHash" to pinHash,
                        "activeShift" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(docRef.id)
            } else {
                val docRef = col.document(existingId)
                docPath = docRef.path
                docRef.update(
                    mapOf(
                        "staffName" to cleanName,
                        "role" to role.name,
                        "pinHash" to pinHash,
                        "activeShift" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                Result.success(existingId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteShiftProfile(userId: String, profileId: String): Result<Unit> {
        val docPath = "users/$userId/shift_profiles/$profileId"
        return try {
            val uid = requireUserId(userId)
            db.collection("users").document(uid).collection("shift_profiles").document(profileId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun buildAuditLogMap(
        uid: String,
        inkId: String,
        inkLabel: String,
        actionType: PrintActionType,
        pagesCount: Long,
        coveragePercent: Int,
        deltaBottles: Long,
        deltaPercent: Long,
        reason: String,
        actor: AuditActor
    ): Map<String, Any> {
        val map = mutableMapOf<String, Any>(
            "userId" to uid,
            "inkId" to inkId,
            "inkLabel" to inkLabel.take(120),
            "actionType" to actionType.name,
            "pagesCount" to pagesCount.coerceIn(0L, 1000000L),
            "coveragePercent" to coveragePercent.coerceIn(1, 100).toLong(),
            "deltaBottles" to deltaBottles.coerceIn(-1000L, 1000L),
            "deltaPercent" to deltaPercent.coerceIn(-100L, 100L),
            "actorName" to actor.name.trim().ifBlank { "Pengguna" }.take(80),
            "actorRole" to actor.role.name,
            "createdAt" to FieldValue.serverTimestamp()
        )
        val cleanReason = reason.trim().take(200)
        if (cleanReason.isNotEmpty()) {
            map["reason"] = cleanReason
        }
        return map
    }

    private fun buildInkLabel(ink: InkCartridge): String {
        val divPart = if (ink.division.isNotBlank() && ink.division != "-") " (${ink.division})" else ""
        val raw = "${ink.brand} ${ink.inkCode} • ${ink.resolvedColor.displayName}$divPart"
        return raw.take(120).ifBlank { "Tinta Printer" }
    }

    companion object {
        const val BOOTSTRAPPED_ADMIN_EMAIL = "azrielfahrezhy965@gmail.com"

        fun isBootstrappedAdminEmail(email: String?): Boolean =
            email?.trim().equals(BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true)

        fun provideOfflineEnabledFirestore(context: Context): FirebaseFirestore {
            val dbId = context.getString(R.string.firestore_database_id)
            val instance = FirebaseFirestore.getInstance(dbId)
            try {
                val settings = FirebaseFirestoreSettings.Builder()
                    .setLocalCacheSettings(
                        persistentCacheSettings {
                            setSizeBytes(FirebaseFirestoreSettings.CACHE_SIZE_UNLIMITED)
                        }
                    )
                    .build()
                instance.firestoreSettings = settings
            } catch (_: IllegalStateException) {
                // Settings already frozen after first Firestore operation; persistent cache is active by default.
            }
            return instance
        }
    }
}
