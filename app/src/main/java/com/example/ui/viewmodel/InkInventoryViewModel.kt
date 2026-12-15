package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.model.AnalyticsCalculator
import com.example.data.model.BadStockRecord
import com.example.data.model.BadStockStatus
import com.example.data.model.BadStockType
import com.example.data.model.BundleComponentItem
import com.example.data.model.DeletedInventoryItem
import com.example.data.model.EpsonPrinterFamily
import com.example.data.model.FirestoreSyncStatus
import com.example.data.model.GridColumn
import com.example.data.model.InkCalculator
import com.example.data.model.InkCartridge
import com.example.data.model.InkColorType
import com.example.data.model.InkFormulaType
import com.example.data.model.InventoryAnalyticsSummary
import com.example.data.model.InventorySortField
import com.example.data.model.InventoryViewMode
import com.example.data.model.ItemLoan
import com.example.data.model.LixilSheetConfig
import com.example.data.model.MultiPrintDeductionItem
import com.example.data.model.PrintActionType
import com.example.data.model.PrintJobLog
import com.example.data.model.ProductBundle
import com.example.data.model.PurchaseOrder
import com.example.data.model.PurchaseOrderItem
import com.example.data.model.PurchaseOrderStatus
import com.example.data.model.ShiftProfile
import com.example.data.model.StockOpnameAdjustment
import com.example.data.model.StockOutRequest
import com.example.data.model.StockStatus
import com.example.data.model.StockTransfer
import com.example.data.model.Supplier
import com.example.data.model.UndoableStockTransaction
import com.example.data.model.UserRole
import com.example.data.model.WarehouseLocation
import com.example.data.model.WorkspaceMember
import com.example.data.remote.SpreadsheetSyncService
import com.example.data.repository.AuditActor
import com.example.data.repository.InkRepository
import com.example.data.repository.InksSnapshotPayload
import com.example.util.AppSettingsManager
import com.example.util.BackupRestoreManager
import com.example.util.LocalBackupFileInfo
import com.example.util.NetworkConnectivityObserver
import com.example.util.NotifyChannelPreference
import com.example.util.ParsedVoiceCommand
import com.example.util.VoiceCommandAction
import com.example.util.VoiceCommandParser
import com.example.util.WebhookDispatchResult
import com.example.util.WebhookDispatcher
import com.example.util.WhatsAppTelegramNotifier
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class InventoryControlsState(
    val coveragePercent: Int = 5,
    val searchQuery: String = "",
    val selectedStatus: StockStatus? = null,
    val selectedColor: InkColorType? = null,
    val selectedDivision: String? = null,
    val selectedRack: String? = null,
    val selectedWarehouse: String? = null,
    val viewModeOverride: InventoryViewMode? = null,
    val sortField: InventorySortField = InventorySortField.PRINTER,
    val sortAscending: Boolean = true,
    val hiddenColumns: Set<GridColumn> = emptySet(),
    val previewAsStaff: Boolean = false,
    val isSubmitting: Boolean = false,
    val isSyncingSheet: Boolean = false,
    val syncError: String? = null,
    val snackbarMessage: String? = null
)

class InkInventoryViewModel(
    private val repository: InkRepository,
    private val currentUserId: String,
    private val userEmail: String? = null,
    private val userDisplayName: String? = null,
    private val appContext: Context? = null,
    private val settingsManager: AppSettingsManager? = null,
    private val syncService: SpreadsheetSyncService = SpreadsheetSyncService()
) : ViewModel() {

    private val _controls = MutableStateFlow(InventoryControlsState())
    val controls: StateFlow<InventoryControlsState> = _controls.asStateFlow()

    private val _localBackups = MutableStateFlow(
        appContext?.let { BackupRestoreManager.listLocalBackups(it) }.orEmpty()
    )
    val localBackups: StateFlow<List<LocalBackupFileInfo>> = _localBackups.asStateFlow()

    val isBootstrappedAdmin: Boolean = InkRepository.isBootstrappedAdminEmail(userEmail)

    private val inksPayloadFlow = repository.observeInksWithSync(currentUserId)
        .map<InksSnapshotPayload, UiState<InksSnapshotPayload>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing inks", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Gagal memuat daftar tinta."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val inksState: StateFlow<UiState<List<InkCartridge>>> = inksPayloadFlow
        .map { state ->
            when (state) {
                UiState.Loading -> UiState.Loading
                is UiState.Error -> UiState.Error(state.message)
                is UiState.Success -> UiState.Success(state.data.inks)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val syncStatus: StateFlow<FirestoreSyncStatus> = inksPayloadFlow
        .map { state -> (state as? UiState.Success)?.data?.syncStatus ?: FirestoreSyncStatus() }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = FirestoreSyncStatus()
        )

    val isOnline: StateFlow<Boolean> = (
        appContext?.let { NetworkConnectivityObserver.observeOnline(it) } ?: flowOf(true)
        ).stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = true
    )

    private val _activeShiftOperator = MutableStateFlow<ShiftProfile?>(null)
    val activeShiftOperator: StateFlow<ShiftProfile?> = _activeShiftOperator.asStateFlow()

    private val _lastUndoableTransaction = MutableStateFlow<UndoableStockTransaction?>(null)
    val lastUndoableTransaction: StateFlow<UndoableStockTransaction?> = _lastUndoableTransaction.asStateFlow()

    private val _webhookDeliveryLogs = MutableStateFlow<List<WebhookDispatchResult>>(emptyList())
    val webhookDeliveryLogs: StateFlow<List<WebhookDispatchResult>> = _webhookDeliveryLogs.asStateFlow()

    val accountRole: StateFlow<UserRole> = repository.observeAccountRole(currentUserId, userEmail)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = if (isBootstrappedAdmin) UserRole.ADMIN else UserRole.STAFF
        )

    val effectiveRole: StateFlow<UserRole> = combine(accountRole, _controls, _activeShiftOperator) { realRole, ctrl, shift ->
        val roleAfterShift = if (shift != null) {
            if (realRole == UserRole.ADMIN) shift.resolvedRole else UserRole.STAFF
        } else {
            realRole
        }
        if (roleAfterShift == UserRole.ADMIN && ctrl.previewAsStaff) UserRole.STAFF else roleAfterShift
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = if (isBootstrappedAdmin) UserRole.ADMIN else UserRole.STAFF
    )

    val workspaceMembers: StateFlow<List<WorkspaceMember>> =
        repository.observeWorkspaceMembers(isBootstrappedAdmin)
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList()
            )

    val logsState: StateFlow<UiState<List<PrintJobLog>>> = repository.observePrintLogs(currentUserId)
        .map<List<PrintJobLog>, UiState<List<PrintJobLog>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing print logs", rootError)
            emit(UiState.Error(rootError.localizedMessage ?: "Gagal memuat riwayat cetak."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val stockRequests: StateFlow<List<StockOutRequest>> = repository.observeStockRequests(currentUserId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val suppliers: StateFlow<List<Supplier>> = repository.observeSuppliers(currentUserId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val purchaseOrders: StateFlow<List<PurchaseOrder>> = repository.observePurchaseOrders(currentUserId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val warehouses: StateFlow<List<WarehouseLocation>> = repository.observeWarehouses(currentUserId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val stockTransfers: StateFlow<List<StockTransfer>> = repository.observeStockTransfers(currentUserId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val itemLoans: StateFlow<List<ItemLoan>> = repository.observeItemLoans(currentUserId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val bundles: StateFlow<List<ProductBundle>> = repository.observeProductBundles(currentUserId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val recycleBinItems: StateFlow<List<DeletedInventoryItem>> = repository.observeRecycleBin(currentUserId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val badStockRecords: StateFlow<List<BadStockRecord>> = repository.observeBadStockRecords(currentUserId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val shiftProfiles: StateFlow<List<ShiftProfile>> = repository.observeShiftProfiles(currentUserId)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val analyticsSummary: StateFlow<InventoryAnalyticsSummary> = combine(
        inksState,
        logsState,
        _controls
    ) { inksUi, logsUi, ctrl ->
        val inks = (inksUi as? UiState.Success)?.data.orEmpty()
        val logs = (logsUi as? UiState.Success)?.data.orEmpty()
        AnalyticsCalculator.compute(inks = inks, logs = logs, coveragePercent = ctrl.coveragePercent)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = InventoryAnalyticsSummary()
    )

    private fun currentActor(): AuditActor {
        val shift = _activeShiftOperator.value
        if (shift != null) {
            return AuditActor(name = shift.staffName.ifBlank { "Petugas Shift" }, role = effectiveRole.value)
        }
        val display = userDisplayName?.trim()?.takeIf { it.isNotEmpty() }
            ?: userEmail?.substringBefore('@')?.takeIf { it.isNotEmpty() }
            ?: "Petugas"
        return AuditActor(name = display, role = effectiveRole.value)
    }

    fun setCoveragePercent(percent: Int) {
        _controls.update { it.copy(coveragePercent = percent.coerceIn(1, 100)) }
    }

    fun setSearchQuery(query: String) {
        _controls.update { it.copy(searchQuery = query) }
    }

    fun setStatusFilter(status: StockStatus?) {
        _controls.update {
            it.copy(selectedStatus = if (it.selectedStatus == status) null else status)
        }
    }

    fun setColorFilter(color: InkColorType?) {
        _controls.update {
            it.copy(selectedColor = if (it.selectedColor == color) null else color)
        }
    }

    fun setDivisionFilter(division: String?) {
        _controls.update {
            it.copy(selectedDivision = if (it.selectedDivision == division) null else division)
        }
    }

    fun setRackFilter(rack: String?) {
        _controls.update {
            it.copy(selectedRack = if (it.selectedRack == rack) null else rack)
        }
    }

    fun setWarehouseFilter(warehouse: String?) {
        _controls.update {
            it.copy(selectedWarehouse = if (it.selectedWarehouse == warehouse) null else warehouse)
        }
    }

    fun setViewMode(mode: InventoryViewMode) {
        _controls.update { it.copy(viewModeOverride = mode) }
    }

    fun toggleSort(field: InventorySortField) {
        _controls.update { state ->
            if (state.sortField == field) {
                state.copy(sortAscending = !state.sortAscending)
            } else {
                state.copy(sortField = field, sortAscending = true)
            }
        }
    }

    fun toggleGridColumn(column: GridColumn) {
        _controls.update { state ->
            val updated = if (column in state.hiddenColumns) {
                state.hiddenColumns - column
            } else {
                state.hiddenColumns + column
            }
            state.copy(hiddenColumns = updated)
        }
    }

    fun togglePreviewStaffMode() {
        if (accountRole.value != UserRole.ADMIN) return
        _controls.update { state ->
            val next = !state.previewAsStaff
            state.copy(
                previewAsStaff = next,
                snackbarMessage = if (next) {
                    "Mode Pratinjau Staf aktif (harga modal & hapus data disembunyikan)."
                } else {
                    "Kembali ke akses penuh Admin."
                }
            )
        }
    }

    fun clearSnackbar() {
        _controls.update { it.copy(snackbarMessage = null) }
    }

    fun showMessage(message: String) {
        _controls.update { it.copy(snackbarMessage = message) }
    }

    fun clearSyncError() {
        _controls.update { it.copy(syncError = null) }
    }

    fun syncFromGoogleSheet(
        spreadsheetId: String = LixilSheetConfig.SPREADSHEET_ID,
        onSuccess: () -> Unit = {}
    ) {
        val canEditPrice = effectiveRole.value == UserRole.ADMIN
        viewModelScope.launch {
            _controls.update { it.copy(isSyncingSheet = true, syncError = null) }
            val fetchResult = syncService.fetchFromGoogleSheet(spreadsheetId = spreadsheetId)
            fetchResult.fold(
                onSuccess = { rows ->
                    if (rows.isEmpty()) {
                        _controls.update {
                            it.copy(
                                isSyncingSheet = false,
                                syncError = "Tidak ada baris data tinta ditemukan mulai baris ${LixilSheetConfig.DATA_START_ROW}."
                            )
                        }
                    } else {
                        val currentInks = (inksState.value as? UiState.Success)?.data.orEmpty()
                        val importResult = repository.importSheetRows(currentUserId, currentInks, rows, canEditPrice)
                        importResult.fold(
                            onSuccess = { report ->
                                _controls.update {
                                    it.copy(
                                        isSyncingSheet = false,
                                        syncError = null,
                                        snackbarMessage = "Sinkronisasi LIXIL selesai: ${report.createdCount} baru, ${report.updatedCount} diperbarui."
                                    )
                                }
                                onSuccess()
                            },
                            onFailure = { err ->
                                _controls.update {
                                    it.copy(
                                        isSyncingSheet = false,
                                        syncError = err.localizedMessage ?: "Gagal menyimpan hasil sinkronisasi."
                                    )
                                }
                            }
                        )
                    }
                },
                onFailure = { err ->
                    _controls.update {
                        it.copy(
                            isSyncingSheet = false,
                            syncError = err.localizedMessage ?: "Gagal mengambil data Google Sheet."
                        )
                    }
                }
            )
        }
    }

    fun syncFromAppsScriptUrl(
        scriptUrl: String = LixilSheetConfig.APPS_SCRIPT_URL,
        onSuccess: () -> Unit = {}
    ) {
        val cleanUrl = scriptUrl.trim().ifBlank { LixilSheetConfig.APPS_SCRIPT_URL }
        settingsManager?.setAppsScriptUrl(cleanUrl)
        val canEditPrice = effectiveRole.value == UserRole.ADMIN
        viewModelScope.launch {
            _controls.update { it.copy(isSyncingSheet = true, syncError = null) }
            val fetchResult = syncService.fetchFromAppsScriptJson(cleanUrl)
            fetchResult.fold(
                onSuccess = { rows ->
                    if (rows.isEmpty()) {
                        _controls.update {
                            it.copy(
                                isSyncingSheet = false,
                                syncError = null,
                                snackbarMessage = "Web App terhubung, tetapi belum ada data baris tinta di Sheet."
                            )
                        }
                        onSuccess()
                    } else {
                        val currentInks = (inksState.value as? UiState.Success)?.data.orEmpty()
                        val importResult = repository.importSheetRows(currentUserId, currentInks, rows, canEditPrice)
                        importResult.fold(
                            onSuccess = { report ->
                                _controls.update {
                                    it.copy(
                                        isSyncingSheet = false,
                                        syncError = null,
                                        snackbarMessage = "Sinkronisasi Web App selesai: ${report.createdCount} baru, ${report.updatedCount} diperbarui."
                                    )
                                }
                                onSuccess()
                            },
                            onFailure = { err ->
                                _controls.update {
                                    it.copy(
                                        isSyncingSheet = false,
                                        syncError = err.localizedMessage ?: "Gagal menyimpan data."
                                    )
                                }
                            }
                        )
                    }
                },
                onFailure = { err ->
                    _controls.update {
                        it.copy(
                            isSyncingSheet = false,
                            syncError = err.localizedMessage ?: "Gagal menghubungi Apps Script Web App."
                        )
                    }
                }
            )
        }
    }

    fun importFromPastedText(rawText: String, onSuccess: () -> Unit = {}) {
        val canEditPrice = effectiveRole.value == UserRole.ADMIN
        val parsed = SpreadsheetSyncService.parseDelimitedTableText(rawText)
        if (parsed.isEmpty()) {
            _controls.update {
                it.copy(syncError = "Format teks tidak berisi baris tinta yang valid (gunakan pemisah Tab, titik koma, atau koma).")
            }
            return
        }
        viewModelScope.launch {
            _controls.update { it.copy(isSyncingSheet = true, syncError = null) }
            val currentInks = (inksState.value as? UiState.Success)?.data.orEmpty()
            val result = repository.importSheetRows(currentUserId, currentInks, parsed, canEditPrice)
            result.fold(
                onSuccess = { report ->
                    _controls.update {
                        it.copy(
                            isSyncingSheet = false,
                            syncError = null,
                            snackbarMessage = "Impor massal selesai: ${report.createdCount} baru, ${report.updatedCount} diperbarui."
                        )
                    }
                    onSuccess()
                },
                onFailure = { err ->
                    _controls.update {
                        it.copy(
                            isSyncingSheet = false,
                            syncError = err.localizedMessage ?: "Gagal mengimpor data."
                        )
                    }
                }
            )
        }
    }

    fun importEpsonFamily(
        family: EpsonPrinterFamily,
        printerModel: String,
        division: String,
        stockBottles: Long,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _controls.update { it.copy(isSubmitting = true) }
            val currentInks = (inksState.value as? UiState.Success)?.data.orEmpty()
            val result = repository.importCatalogFamily(
                userId = currentUserId,
                existingInks = currentInks,
                family = family,
                selectedPrinterModel = printerModel,
                division = division,
                stockBottles = stockBottles
            )
            _controls.update { state ->
                state.copy(
                    isSubmitting = false,
                    snackbarMessage = result.fold(
                        onSuccess = { report ->
                            if (report.createdCount > 0) {
                                "Set ${family.primaryInkCode} untuk $printerModel ditambahkan (${report.createdCount} warna)."
                            } else {
                                "Semua warna ${family.primaryInkCode} untuk $printerModel sudah ada di inventaris."
                            }
                        },
                        onFailure = { it.localizedMessage ?: "Gagal menambahkan set printer Epson." }
                    )
                )
            }
            if (result.isSuccess) onSuccess()
        }
    }

    fun addInk(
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
        syncToSheet: Boolean = true,
        onSuccess: () -> Unit
    ) {
        val canEditPrice = effectiveRole.value == UserRole.ADMIN
        val actor = currentActor()
        viewModelScope.launch {
            _controls.update { it.copy(isSubmitting = true) }
            val result = repository.addInk(
                userId = currentUserId,
                brand = brand,
                printerModel = printerModel,
                inkCode = inkCode,
                colorType = colorType,
                inkType = inkType,
                division = division,
                barcodeSku = barcodeSku,
                rackLocation = rackLocation,
                photoBase64 = photoBase64,
                unitPriceIdr = unitPriceIdr,
                canEditUnitPrice = canEditPrice,
                stockBottles = stockBottles,
                currentLevelPercent = currentLevelPercent,
                capacityMl = capacityMl,
                yieldPagesPerUnit = yieldPagesPerUnit,
                lowStockThreshold = lowStockThreshold,
                notes = notes,
                baseUnitName = baseUnitName,
                packUnitName = packUnitName,
                unitsPerPack = unitsPerPack,
                batchCode = batchCode,
                expiryDateMillis = expiryDateMillis,
                supplierId = supplierId,
                warehouseName = warehouseName,
                serialNumbersJson = serialNumbersJson,
                wholesalePriceIdr = wholesalePriceIdr,
                retailPriceIdr = retailPriceIdr,
                taxIncluded = taxIncluded,
                actor = actor
            )
            _controls.update { state ->
                state.copy(
                    isSubmitting = false,
                    snackbarMessage = result.fold(
                        onSuccess = { "Tinta $inkCode berhasil ditambahkan." },
                        onFailure = { it.localizedMessage ?: "Gagal menyimpan tinta." }
                    )
                )
            }
            if (result.isSuccess) {
                if (syncToSheet) {
                    viewModelScope.launch(Dispatchers.IO) {
                        try {
                            val activeUrl = settingsManager?.appsScriptUrl?.value?.ifBlank { LixilSheetConfig.APPS_SCRIPT_URL } ?: LixilSheetConfig.APPS_SCRIPT_URL
                            val pushRes = syncService.pushItemToAppsScript(
                                scriptUrl = activeUrl,
                                brand = brand,
                                printerModel = printerModel,
                                inkCode = inkCode,
                                colorType = colorType.displayName,
                                inkType = inkType.label,
                                division = division
                            )
                            pushRes.onFailure { err ->
                                _controls.update { it.copy(snackbarMessage = "Tersimpan lokal, gagal kirim ke Sheet: ${err.localizedMessage}") }
                            }
                        } catch (e: Exception) {
                            _controls.update { it.copy(snackbarMessage = "Tersimpan lokal, gagal kirim ke Sheet: ${e.localizedMessage}") }
                        }
                    }
                }
                dispatchIntegrationHooks(
                    eventName = "ITEM_CREATED",
                    itemLabel = "$brand $inkCode",
                    sku = barcodeSku,
                    warehouse = warehouseName.ifBlank { "Gudang Utama" },
                    deltaBottles = stockBottles,
                    currentStockBottles = stockBottles,
                    notes = "Tambah barang baru",
                    actor = actor
                )
                onSuccess()
            }
        }
    }

    fun updateInk(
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
        onSuccess: () -> Unit
    ) {
        val canEditPrice = effectiveRole.value == UserRole.ADMIN
        viewModelScope.launch {
            _controls.update { it.copy(isSubmitting = true) }
            val result = repository.updateInk(
                userId = currentUserId,
                inkId = inkId,
                brand = brand,
                printerModel = printerModel,
                inkCode = inkCode,
                colorType = colorType,
                inkType = inkType,
                division = division,
                barcodeSku = barcodeSku,
                rackLocation = rackLocation,
                photoBase64 = photoBase64,
                unitPriceIdr = unitPriceIdr,
                canEditUnitPrice = canEditPrice,
                stockBottles = stockBottles,
                currentLevelPercent = currentLevelPercent,
                capacityMl = capacityMl,
                yieldPagesPerUnit = yieldPagesPerUnit,
                lowStockThreshold = lowStockThreshold,
                notes = notes,
                baseUnitName = baseUnitName,
                packUnitName = packUnitName,
                unitsPerPack = unitsPerPack,
                batchCode = batchCode,
                expiryDateMillis = expiryDateMillis,
                supplierId = supplierId,
                warehouseName = warehouseName,
                serialNumbersJson = serialNumbersJson,
                wholesalePriceIdr = wholesalePriceIdr,
                retailPriceIdr = retailPriceIdr,
                taxIncluded = taxIncluded
            )
            _controls.update { state ->
                state.copy(
                    isSubmitting = false,
                    snackbarMessage = result.fold(
                        onSuccess = { "Data tinta $inkCode diperbarui." },
                        onFailure = { it.localizedMessage ?: "Gagal memperbarui tinta." }
                    )
                )
            }
            if (result.isSuccess) onSuccess()
        }
    }

    fun adjustStock(ink: InkCartridge, delta: Int, reason: String = "") {
        val actor = currentActor()
        val prevSnapshot = UndoableStockTransaction(
            inkId = ink.id,
            inkLabel = "${ink.brand} ${ink.inkCode} (${ink.resolvedColor.shortCode})",
            previousStockBottles = ink.stockBottles,
            previousLevelPercent = ink.currentLevelPercent,
            summary = if (delta > 0) "+$delta botol" else "$delta botol"
        )
        viewModelScope.launch {
            val result = repository.adjustStockBottles(
                userId = currentUserId,
                ink = ink,
                deltaBottles = delta,
                reason = reason,
                actor = actor
            )
            result.fold(
                onSuccess = {
                    val label = if (delta > 0) "+$delta botol masuk" else "$delta botol keluar"
                    val newStock = (ink.stockBottles + delta).coerceIn(0L, 10000L)
                    _lastUndoableTransaction.value = prevSnapshot
                    _controls.update {
                        it.copy(snackbarMessage = "${ink.brand} ${ink.inkCode}: $label dicatat.")
                    }
                    dispatchIntegrationHooks(
                        eventName = if (delta > 0) "STOCK_IN" else "STOCK_OUT",
                        itemLabel = "${ink.brand} ${ink.inkCode}",
                        sku = ink.effectiveSku(),
                        warehouse = ink.effectiveWarehouse(),
                        deltaBottles = delta.toLong(),
                        currentStockBottles = newStock,
                        notes = reason.ifBlank { label },
                        actor = actor,
                        alertInk = ink.copy(stockBottles = newStock)
                    )
                },
                onFailure = { error ->
                    _controls.update {
                        it.copy(snackbarMessage = error.localizedMessage ?: "Gagal memperbarui stok.")
                    }
                }
            )
        }
    }

    fun recordDamagedStock(ink: InkCartridge, damagedBottles: Int, reason: String, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            _controls.update { it.copy(isSubmitting = true) }
            val result = repository.recordDamagedStock(
                userId = currentUserId,
                ink = ink,
                damagedBottles = damagedBottles,
                reason = reason,
                actor = currentActor()
            )
            _controls.update { state ->
                state.copy(
                    isSubmitting = false,
                    snackbarMessage = result.fold(
                        onSuccess = { "Barang rusak (-$damagedBottles btl) untuk ${ink.brand} ${ink.inkCode} dicatat." },
                        onFailure = { it.localizedMessage ?: "Gagal mencatat barang rusak." }
                    )
                )
            }
            if (result.isSuccess) onSuccess()
        }
    }

    fun applyStockOpnameBatch(adjustments: List<StockOpnameAdjustment>, onSuccess: () -> Unit = {}) {
        if (adjustments.isEmpty()) return
        viewModelScope.launch {
            _controls.update { it.copy(isSubmitting = true) }
            val result = repository.applyStockOpnameBatch(
                userId = currentUserId,
                adjustments = adjustments,
                actor = currentActor()
            )
            _controls.update { state ->
                state.copy(
                    isSubmitting = false,
                    snackbarMessage = result.fold(
                        onSuccess = { count ->
                            "Stock Opname selesai: $count item diperbarui beserta riwayat auditnya."
                        },
                        onFailure = { it.localizedMessage ?: "Gagal menyimpan hasil Stock Opname." }
                    )
                )
            }
            if (result.isSuccess) onSuccess()
        }
    }

    fun replaceActiveCartridge(ink: InkCartridge) {
        if (ink.stockBottles <= 0L) {
            _controls.update { it.copy(snackbarMessage = "Tidak ada stok botol cadangan untuk dipasang.") }
            return
        }
        val prevSnapshot = UndoableStockTransaction(
            inkId = ink.id,
            inkLabel = "${ink.brand} ${ink.inkCode} (${ink.resolvedColor.shortCode})",
            previousStockBottles = ink.stockBottles,
            previousLevelPercent = ink.currentLevelPercent,
            summary = "Pasang botol baru (-1 btl)"
        )
        viewModelScope.launch {
            val newStock = (ink.stockBottles - 1L).coerceAtLeast(0L)
            val deltaPct = 100L - ink.currentLevelPercent.coerceIn(0L, 100L)
            val result = repository.recordPrintOrReplacement(
                userId = currentUserId,
                ink = ink,
                newStockBottles = newStock,
                newLevelPercent = 100L,
                actionType = PrintActionType.REPLACE_CARTRIDGE,
                pagesCount = 0L,
                coveragePercent = _controls.value.coveragePercent,
                deltaBottles = -1L,
                deltaPercent = deltaPct,
                reason = "Pasang botol cadangan ke tangki printer",
                actor = currentActor()
            )
            if (result.isSuccess) _lastUndoableTransaction.value = prevSnapshot
            _controls.update { state ->
                state.copy(
                    snackbarMessage = result.fold(
                        onSuccess = { "Botol baru ${ink.inkCode} dipasang (tangki 100%)." },
                        onFailure = { it.localizedMessage ?: "Gagal memasang botol baru." }
                    )
                )
            }
        }
    }

    fun executePrintJob(
        ink: InkCartridge,
        pagesCount: Int,
        coveragePercent: Int,
        onSuccess: () -> Unit = {}
    ) {
        if (pagesCount <= 0) return
        val sim = InkCalculator.simulatePrintDeduction(ink, pagesCount, coveragePercent)
        if (!sim.isSufficient) {
            _controls.update {
                it.copy(
                    snackbarMessage = "Stok tinta tidak mencukupi (kurang sekitar ${sim.shortfallPages} halaman)."
                )
            }
            return
        }
        val prevSnapshot = UndoableStockTransaction(
            inkId = ink.id,
            inkLabel = "${ink.brand} ${ink.inkCode} (${ink.resolvedColor.shortCode})",
            previousStockBottles = ink.stockBottles,
            previousLevelPercent = ink.currentLevelPercent,
            summary = "Cetak $pagesCount hal"
        )
        viewModelScope.launch {
            _controls.update { it.copy(isSubmitting = true) }
            val deltaBottles = sim.resultingStockBottles - ink.stockBottles
            val rawDeltaPct = sim.resultingLevelPercent - ink.currentLevelPercent
            val clampedDeltaPct = rawDeltaPct.coerceIn(-100L, 100L)
            val result = repository.recordPrintOrReplacement(
                userId = currentUserId,
                ink = ink,
                newStockBottles = sim.resultingStockBottles,
                newLevelPercent = sim.resultingLevelPercent,
                actionType = PrintActionType.PRINT,
                pagesCount = pagesCount.toLong(),
                coveragePercent = coveragePercent,
                deltaBottles = deltaBottles,
                deltaPercent = clampedDeltaPct,
                reason = "Cetak $pagesCount hal (${ink.printerModel})",
                actor = currentActor()
            )
            if (result.isSuccess) _lastUndoableTransaction.value = prevSnapshot
            _controls.update { state ->
                state.copy(
                    isSubmitting = false,
                    snackbarMessage = result.fold(
                        onSuccess = {
                            "Cetak $pagesCount halaman dicatat. Sisa estimasi: ${sim.remainingPagesAfterPrint} hal."
                        },
                        onFailure = { it.localizedMessage ?: "Gagal mencatat cetak." }
                    )
                )
            }
            if (result.isSuccess) onSuccess()
        }
    }

    fun updateTankLevel(
        ink: InkCartridge,
        newLevelPercent: Long,
        onSuccess: () -> Unit = {}
    ) {
        val prevSnapshot = UndoableStockTransaction(
            inkId = ink.id,
            inkLabel = "${ink.brand} ${ink.inkCode} (${ink.resolvedColor.shortCode})",
            previousStockBottles = ink.stockBottles,
            previousLevelPercent = ink.currentLevelPercent,
            summary = "Kalibrasi tangki ${newLevelPercent.coerceIn(0L, 100L)}%"
        )
        viewModelScope.launch {
            _controls.update { it.copy(isSubmitting = true) }
            val result = repository.updateTankLevel(
                userId = currentUserId,
                ink = ink,
                newLevelPercent = newLevelPercent,
                actor = currentActor()
            )
            if (result.isSuccess) _lastUndoableTransaction.value = prevSnapshot
            _controls.update { state ->
                state.copy(
                    isSubmitting = false,
                    snackbarMessage = result.fold(
                        onSuccess = {
                            "Level tangki ${ink.brand} ${ink.inkCode} (${ink.resolvedColor.shortCode}) disetel ke ${newLevelPercent.coerceIn(0L, 100L)}%."
                        },
                        onFailure = { it.localizedMessage ?: "Gagal memperbarui level tangki." }
                    )
                )
            }
            if (result.isSuccess) onSuccess()
        }
    }

    fun executeMultiPrinterPrint(
        printerInks: List<InkCartridge>,
        pagesCount: Int,
        coveragePercent: Int,
        onSuccess: () -> Unit = {}
    ) {
        if (pagesCount <= 0 || printerInks.isEmpty()) return
        val items = printerInks.map { ink ->
            MultiPrintDeductionItem(
                ink = ink,
                simulation = InkCalculator.simulatePrintDeduction(ink, pagesCount, coveragePercent)
            )
        }
        val failing = items.firstOrNull { !it.simulation.isSufficient }
        if (failing != null) {
            _controls.update {
                it.copy(
                    snackbarMessage = "Warna ${failing.ink.resolvedColor.displayName} kurang sekitar ${failing.simulation.shortfallPages} halaman."
                )
            }
            return
        }
        viewModelScope.launch {
            _controls.update { it.copy(isSubmitting = true) }
            val result = repository.executeMultiColorPrintJob(
                userId = currentUserId,
                items = items,
                pagesCount = pagesCount.toLong(),
                coveragePercent = coveragePercent,
                actor = currentActor()
            )
            _controls.update { state ->
                state.copy(
                    isSubmitting = false,
                    snackbarMessage = result.fold(
                        onSuccess = {
                            val printerName = printerInks.first().printerModel
                            "Cetak $pagesCount hal untuk $printerName (${items.size} warna) dicatat."
                        },
                        onFailure = { it.localizedMessage ?: "Gagal mencatat cetak multi-warna." }
                    )
                )
            }
            if (result.isSuccess) onSuccess()
        }
    }

    fun receiveRestockBatch(
        additions: List<Pair<InkCartridge, Int>>,
        onSuccess: () -> Unit = {}
    ) {
        if (additions.isEmpty()) return
        viewModelScope.launch {
            _controls.update { it.copy(isSubmitting = true) }
            val result = repository.restockBatch(
                userId = currentUserId,
                additions = additions,
                actor = currentActor()
            )
            _controls.update { state ->
                state.copy(
                    isSubmitting = false,
                    snackbarMessage = result.fold(
                        onSuccess = { totalBottles ->
                            "Restock selesai: +$totalBottles botol ditambahkan ke inventaris."
                        },
                        onFailure = { it.localizedMessage ?: "Gagal memproses restock." }
                    )
                )
            }
            if (result.isSuccess) onSuccess()
        }
    }

    fun deleteInk(ink: InkCartridge, onSuccess: () -> Unit = {}) {
        if (effectiveRole.value != UserRole.ADMIN) {
            _controls.update { it.copy(snackbarMessage = "Hanya Admin yang dapat menghapus data barang.") }
            return
        }
        val actor = currentActor()
        viewModelScope.launch {
            val result = repository.softDeleteInkToRecycleBin(currentUserId, ink, actor)
            _controls.update { state ->
                state.copy(
                    snackbarMessage = result.fold(
                        onSuccess = { "${ink.brand} ${ink.inkCode} dipindahkan ke Recycle Bin (30 hari)." },
                        onFailure = { it.localizedMessage ?: "Gagal menghapus tinta." }
                    )
                )
            }
            if (result.isSuccess) onSuccess()
        }
    }

    fun deleteLog(logId: String) {
        if (effectiveRole.value != UserRole.ADMIN) {
            _controls.update { it.copy(snackbarMessage = "Hanya Admin yang dapat menghapus riwayat audit.") }
            return
        }
        viewModelScope.launch {
            val result = repository.deletePrintLog(currentUserId, logId)
            result.onFailure { error ->
                _controls.update {
                    it.copy(snackbarMessage = error.localizedMessage ?: "Gagal menghapus riwayat.")
                }
            }
        }
    }

    fun upsertWorkspaceMember(
        uid: String,
        email: String,
        displayName: String,
        role: UserRole
    ) {
        if (!isBootstrappedAdmin) return
        viewModelScope.launch {
            val result = repository.upsertWorkspaceMember(uid, email, displayName, role)
            _controls.update { state ->
                state.copy(
                    snackbarMessage = result.fold(
                        onSuccess = { "Hak akses $email diperbarui ke ${role.label}." },
                        onFailure = { it.localizedMessage ?: "Gagal memperbarui hak akses." }
                    )
                )
            }
        }
    }

    fun removeWorkspaceMember(uid: String) {
        if (!isBootstrappedAdmin) return
        viewModelScope.launch {
            val result = repository.removeWorkspaceMember(uid)
            _controls.update { state ->
                state.copy(
                    snackbarMessage = result.fold(
                        onSuccess = { "Anggota workspace dihapus." },
                        onFailure = { it.localizedMessage ?: "Gagal menghapus anggota." }
                    )
                )
            }
        }
    }

    // --- Stock Out Approval Actions (#21) ---

    fun submitStockOutRequest(
        ink: InkCartridge,
        requestedBottles: Long,
        reason: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _controls.update { it.copy(isSubmitting = true) }
            val result = repository.createStockOutRequest(
                userId = currentUserId,
                ink = ink,
                requestedBottles = requestedBottles,
                reason = reason,
                actor = currentActor()
            )
            _controls.update { state ->
                state.copy(
                    isSubmitting = false,
                    snackbarMessage = result.fold(
                        onSuccess = { "Permintaan keluar ($requestedBottles ${InkCalculator.effectiveBaseUnit(ink)}) dikirim untuk persetujuan Admin." },
                        onFailure = { it.localizedMessage ?: "Gagal mengajukan permintaan barang keluar." }
                    )
                )
            }
            if (result.isSuccess) onSuccess()
        }
    }

    fun approveStockRequest(request: StockOutRequest, reviewNote: String = "") {
        if (effectiveRole.value != UserRole.ADMIN) {
            showMessage("Hanya Admin / Kepala Gudang yang dapat menyetujui permintaan.")
            return
        }
        val inks = (inksState.value as? UiState.Success)?.data.orEmpty()
        val targetInk = inks.firstOrNull { it.id == request.inkId }
        if (targetInk == null) {
            showMessage("Barang terkait sudah tidak ditemukan di inventaris.")
            return
        }
        viewModelScope.launch {
            _controls.update { it.copy(isSubmitting = true) }
            val result = repository.approveStockOutRequest(
                userId = currentUserId,
                request = request,
                targetInk = targetInk,
                reviewNote = reviewNote,
                adminActor = currentActor()
            )
            _controls.update { state ->
                state.copy(
                    isSubmitting = false,
                    snackbarMessage = result.fold(
                        onSuccess = { "Permintaan disetujui & stok otomatis dipotong (-${request.requestedBottles})." },
                        onFailure = { it.localizedMessage ?: "Gagal menyetujui permintaan." }
                    )
                )
            }
        }
    }

    fun rejectStockRequest(request: StockOutRequest, reviewNote: String = "") {
        if (effectiveRole.value != UserRole.ADMIN) {
            showMessage("Hanya Admin yang dapat menolak permintaan.")
            return
        }
        viewModelScope.launch {
            _controls.update { it.copy(isSubmitting = true) }
            val result = repository.rejectStockOutRequest(
                userId = currentUserId,
                request = request,
                reviewNote = reviewNote,
                adminActor = currentActor()
            )
            _controls.update { state ->
                state.copy(
                    isSubmitting = false,
                    snackbarMessage = result.fold(
                        onSuccess = { "Permintaan pengeluaran barang ditolak." },
                        onFailure = { it.localizedMessage ?: "Gagal menolak permintaan." }
                    )
                )
            }
        }
    }

    // --- Supplier & Purchase Order Actions (#22) ---

    fun saveSupplier(
        existingId: String?,
        name: String,
        contactPerson: String,
        phone: String,
        email: String,
        address: String,
        leadTimeDays: Long,
        notes: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _controls.update { it.copy(isSubmitting = true) }
            val result = repository.saveSupplier(
                userId = currentUserId,
                existingId = existingId,
                name = name,
                contactPerson = contactPerson,
                phone = phone,
                email = email,
                address = address,
                leadTimeDays = leadTimeDays,
                notes = notes
            )
            _controls.update { state ->
                state.copy(
                    isSubmitting = false,
                    snackbarMessage = result.fold(
                        onSuccess = { "Data supplier '$name' disimpan." },
                        onFailure = { it.localizedMessage ?: "Gagal menyimpan supplier." }
                    )
                )
            }
            if (result.isSuccess) onSuccess()
        }
    }

    fun deleteSupplier(supplier: Supplier) {
        if (effectiveRole.value != UserRole.ADMIN) {
            showMessage("Hanya Admin yang dapat menghapus data supplier.")
            return
        }
        viewModelScope.launch {
            val result = repository.deleteSupplier(currentUserId, supplier.id)
            _controls.update { state ->
                state.copy(
                    snackbarMessage = result.fold(
                        onSuccess = { "Supplier '${supplier.name}' dihapus." },
                        onFailure = { it.localizedMessage ?: "Gagal menghapus supplier." }
                    )
                )
            }
        }
    }

    fun createPurchaseOrder(
        supplier: Supplier?,
        supplierNameFallback: String,
        items: List<PurchaseOrderItem>,
        notes: String,
        onSuccess: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            _controls.update { it.copy(isSubmitting = true) }
            val dateCode = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
            val poNumber = "PO-$dateCode"
            val result = repository.createPurchaseOrder(
                userId = currentUserId,
                poNumber = poNumber,
                supplier = supplier,
                supplierNameFallback = supplierNameFallback,
                items = items,
                notes = notes,
                actor = currentActor()
            )
            _controls.update { state ->
                state.copy(
                    isSubmitting = false,
                    snackbarMessage = result.fold(
                        onSuccess = { "Draf $poNumber berhasil dibuat." },
                        onFailure = { it.localizedMessage ?: "Gagal membuat Purchase Order." }
                    )
                )
            }
            result.onSuccess { onSuccess(poNumber) }
        }
    }

    fun updatePurchaseOrderStatus(po: PurchaseOrder, nextStatus: PurchaseOrderStatus) {
        viewModelScope.launch {
            val result = repository.updatePurchaseOrderStatus(currentUserId, po.id, nextStatus)
            _controls.update { state ->
                state.copy(
                    snackbarMessage = result.fold(
                        onSuccess = { "${po.poNumber} diperbarui ke ${nextStatus.label}." },
                        onFailure = { it.localizedMessage ?: "Gagal memperbarui status PO." }
                    )
                )
            }
        }
    }

    fun receivePurchaseOrder(po: PurchaseOrder) {
        val currentInks = (inksState.value as? UiState.Success)?.data.orEmpty()
        viewModelScope.launch {
            _controls.update { it.copy(isSubmitting = true) }
            val result = repository.receivePurchaseOrder(
                userId = currentUserId,
                po = po,
                currentInks = currentInks,
                actor = currentActor()
            )
            _controls.update { state ->
                state.copy(
                    isSubmitting = false,
                    snackbarMessage = result.fold(
                        onSuccess = { added -> "PO ${po.poNumber} diterima (+$added unit masuk ke stok)." },
                        onFailure = { it.localizedMessage ?: "Gagal menerima barang PO." }
                    )
                )
            }
        }
    }

    fun deletePurchaseOrder(po: PurchaseOrder) {
        if (effectiveRole.value != UserRole.ADMIN) {
            showMessage("Hanya Admin yang dapat menghapus Purchase Order.")
            return
        }
        viewModelScope.launch {
            val result = repository.deletePurchaseOrder(currentUserId, po.id)
            _controls.update { state ->
                state.copy(
                    snackbarMessage = result.fold(
                        onSuccess = { "${po.poNumber} dihapus." },
                        onFailure = { it.localizedMessage ?: "Gagal menghapus PO." }
                    )
                )
            }
        }
    }

    // --- Scheduled Auto-Backup & Restore Actions (#23) ---

    fun runScheduledAutoBackupIfDue() {
        val ctx = appContext ?: return
        val settings = settingsManager ?: return
        val currentInks = (inksState.value as? UiState.Success)?.data.orEmpty()
        if (currentInks.isEmpty()) return
        if (!settings.isScheduledBackupDue()) return
        runLocalBackupNow(silent = true)
    }

    fun runLocalBackupNow(silent: Boolean = false) {
        val ctx = appContext ?: return
        val currentInks = (inksState.value as? UiState.Success)?.data.orEmpty()
        val currentLogs = (logsState.value as? UiState.Success)?.data.orEmpty()
        val currentSuppliers = suppliers.value
        viewModelScope.launch {
            val info = withContext(Dispatchers.IO) {
                val json = BackupRestoreManager.serializeWorkspaceToJson(
                    userEmail = userEmail,
                    inks = currentInks,
                    logs = currentLogs,
                    suppliers = currentSuppliers
                )
                val saved = BackupRestoreManager.saveLocalBackupFile(ctx, json)
                settingsManager?.recordBackupTimestamp()
                _localBackups.value = BackupRestoreManager.listLocalBackups(ctx)
                saved
            }
            if (!silent) {
                showMessage("Backup lokal tersimpan: ${info.fileName} (${currentInks.size} item).")
            }
        }
    }

    fun buildWorkspaceBackupJson(): String {
        val currentInks = (inksState.value as? UiState.Success)?.data.orEmpty()
        val currentLogs = (logsState.value as? UiState.Success)?.data.orEmpty()
        val currentSuppliers = suppliers.value
        return BackupRestoreManager.serializeWorkspaceToJson(
            userEmail = userEmail,
            inks = currentInks,
            logs = currentLogs,
            suppliers = currentSuppliers
        )
    }

    fun exportBackupToSafUri(uri: Uri) {
        val ctx = appContext ?: return
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                val json = buildWorkspaceBackupJson()
                val written = BackupRestoreManager.writeJsonToUri(ctx, uri, json)
                if (written) settingsManager?.recordBackupTimestamp()
                written
            }
            showMessage(
                if (ok) "Backup database berhasil diekspor ke Google Drive / Penyimpanan."
                else "Gagal mengekspor file backup."
            )
        }
    }

    fun restoreFromSafUri(uri: Uri) {
        val ctx = appContext ?: return
        viewModelScope.launch {
            _controls.update { it.copy(isSubmitting = true) }
            val raw = withContext(Dispatchers.IO) { BackupRestoreManager.readTextFromUri(ctx, uri) }
            if (raw.isNullOrBlank()) {
                _controls.update { it.copy(isSubmitting = false, snackbarMessage = "File backup kosong atau tidak terbaca.") }
                return@launch
            }
            restoreFromRawJson(raw)
        }
    }

    fun restoreFromLocalFile(fileInfo: LocalBackupFileInfo) {
        viewModelScope.launch {
            _controls.update { it.copy(isSubmitting = true) }
            val raw = withContext(Dispatchers.IO) {
                try {
                    File(fileInfo.absolutePath).readText(Charsets.UTF_8)
                } catch (_: Exception) {
                    null
                }
            }
            if (raw.isNullOrBlank()) {
                _controls.update { it.copy(isSubmitting = false, snackbarMessage = "Gagal membaca file backup lokal.") }
                return@launch
            }
            restoreFromRawJson(raw)
        }
    }

    private suspend fun restoreFromRawJson(rawJson: String) {
        val parsed = try {
            withContext(Dispatchers.Default) { BackupRestoreManager.parseBackupJson(rawJson) }
        } catch (e: Exception) {
            _controls.update {
                it.copy(
                    isSubmitting = false,
                    snackbarMessage = "Format file backup JSON tidak valid: ${e.localizedMessage ?: "error"}"
                )
            }
            return
        }
        val currentInks = (inksState.value as? UiState.Success)?.data.orEmpty()
        val result = repository.restoreFromBackup(
            userId = currentUserId,
            existingInks = currentInks,
            existingSuppliers = suppliers.value,
            restoredInks = parsed.inks,
            restoredSuppliers = parsed.suppliers,
            canEditUnitPrice = effectiveRole.value == UserRole.ADMIN
        )
        _controls.update { state ->
            state.copy(
                isSubmitting = false,
                snackbarMessage = result.fold(
                    onSuccess = { (inkCount, supCount) ->
                        "Pemulihan selesai: $inkCount item tinta & $supCount supplier baru dipulihkan."
                    },
                    onFailure = { it.localizedMessage ?: "Gagal memulihkan database dari backup." }
                )
            )
        }
    }

    // --- #24 & #25 Multi-Warehouse & Stock Transfer ---

    fun saveWarehouse(
        existingId: String?,
        name: String,
        code: String,
        address: String,
        defaultLocation: Boolean,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _controls.update { it.copy(isSubmitting = true) }
            val result = repository.saveWarehouse(
                userId = currentUserId,
                existingId = existingId,
                name = name,
                code = code,
                address = address,
                defaultLocation = defaultLocation
            )
            _controls.update { state ->
                state.copy(
                    isSubmitting = false,
                    snackbarMessage = result.fold(
                        onSuccess = { "Lokasi gudang '$name' disimpan." },
                        onFailure = { it.localizedMessage ?: "Gagal menyimpan gudang." }
                    )
                )
            }
            if (result.isSuccess) onSuccess()
        }
    }

    fun deleteWarehouse(warehouse: WarehouseLocation) {
        if (effectiveRole.value != UserRole.ADMIN) {
            showMessage("Hanya Admin yang dapat menghapus gudang.")
            return
        }
        viewModelScope.launch {
            val result = repository.deleteWarehouse(currentUserId, warehouse.id)
            _controls.update { state ->
                state.copy(
                    snackbarMessage = result.fold(
                        onSuccess = { "Gudang '${warehouse.name}' dihapus." },
                        onFailure = { it.localizedMessage ?: "Gagal menghapus gudang." }
                    )
                )
            }
        }
    }

    fun transferStockBetweenWarehouses(
        sourceInk: InkCartridge,
        toWarehouse: String,
        qtyBottles: Int,
        selectedSerials: List<String>,
        notes: String,
        onSuccess: () -> Unit = {}
    ) {
        val currentInks = (inksState.value as? UiState.Success)?.data.orEmpty()
        val actor = currentActor()
        val canEditPrice = effectiveRole.value == UserRole.ADMIN
        viewModelScope.launch {
            _controls.update { it.copy(isSubmitting = true) }
            val result = repository.transferStockBetweenWarehouses(
                userId = currentUserId,
                sourceInk = sourceInk,
                existingInks = currentInks,
                toWarehouse = toWarehouse,
                qtyBottles = qtyBottles,
                selectedSerials = selectedSerials,
                notes = notes,
                canEditUnitPrice = canEditPrice,
                actor = actor
            )
            _controls.update { state ->
                state.copy(
                    isSubmitting = false,
                    snackbarMessage = result.fold(
                        onSuccess = { "Transfer $qtyBottles unit dari ${sourceInk.effectiveWarehouse()} ke $toWarehouse berhasil." },
                        onFailure = { it.localizedMessage ?: "Gagal memindahkan stok antar gudang." }
                    )
                )
            }
            if (result.isSuccess) {
                dispatchIntegrationHooks(
                    eventName = "WAREHOUSE_TRANSFER",
                    itemLabel = "${sourceInk.brand} ${sourceInk.inkCode}",
                    sku = sourceInk.effectiveSku(),
                    warehouse = "${sourceInk.effectiveWarehouse()} -> $toWarehouse",
                    deltaBottles = -qtyBottles.toLong(),
                    currentStockBottles = (sourceInk.stockBottles - qtyBottles).coerceAtLeast(0L),
                    notes = notes,
                    actor = actor
                )
                onSuccess()
            }
        }
    }

    // --- #26 Item Loans & Returns ---

    fun createItemLoan(
        ink: InkCartridge,
        borrowerName: String,
        borrowerDivision: String,
        qtyBottles: Int,
        selectedSerials: List<String>,
        dueDateMillis: Long,
        notes: String,
        onSuccess: () -> Unit = {}
    ) {
        val actor = currentActor()
        viewModelScope.launch {
            _controls.update { it.copy(isSubmitting = true) }
            val result = repository.createItemLoan(
                userId = currentUserId,
                ink = ink,
                borrowerName = borrowerName,
                borrowerDivision = borrowerDivision,
                qtyBottles = qtyBottles,
                selectedSerials = selectedSerials,
                dueDateMillis = dueDateMillis,
                notes = notes,
                actor = actor
            )
            _controls.update { state ->
                state.copy(
                    isSubmitting = false,
                    snackbarMessage = result.fold(
                        onSuccess = { "Peminjaman $qtyBottles unit untuk $borrowerName dicatat." },
                        onFailure = { it.localizedMessage ?: "Gagal mencatat peminjaman." }
                    )
                )
            }
            if (result.isSuccess) {
                dispatchIntegrationHooks(
                    eventName = "ITEM_LOANED",
                    itemLabel = "${ink.brand} ${ink.inkCode}",
                    sku = ink.effectiveSku(),
                    warehouse = ink.effectiveWarehouse(),
                    deltaBottles = -qtyBottles.toLong(),
                    currentStockBottles = (ink.stockBottles - qtyBottles).coerceAtLeast(0L),
                    notes = "Peminjam: $borrowerName",
                    actor = actor
                )
                onSuccess()
            }
        }
    }

    fun returnItemLoan(loan: ItemLoan, returnNotes: String = "") {
        val currentInks = (inksState.value as? UiState.Success)?.data.orEmpty()
        val targetInk = currentInks.firstOrNull { it.id == loan.inkId }
        val actor = currentActor()
        viewModelScope.launch {
            _controls.update { it.copy(isSubmitting = true) }
            val result = repository.returnItemLoan(
                userId = currentUserId,
                loan = loan,
                targetInk = targetInk,
                returnNotes = returnNotes,
                actor = actor
            )
            _controls.update { state ->
                state.copy(
                    isSubmitting = false,
                    snackbarMessage = result.fold(
                        onSuccess = { "Pengembalian dari ${loan.borrowerName} dicatat (+${loan.qtyBottles} kembali ke stok)." },
                        onFailure = { it.localizedMessage ?: "Gagal mencatat pengembalian." }
                    )
                )
            }
            if (result.isSuccess && targetInk != null) {
                dispatchIntegrationHooks(
                    eventName = "ITEM_RETURNED",
                    itemLabel = loan.inkLabel,
                    sku = targetInk.effectiveSku(),
                    warehouse = targetInk.effectiveWarehouse(),
                    deltaBottles = loan.qtyBottles,
                    currentStockBottles = targetInk.stockBottles + loan.qtyBottles,
                    notes = "Dikembalikan ${loan.borrowerName}",
                    actor = actor
                )
            }
        }
    }

    fun deleteItemLoan(loan: ItemLoan) {
        if (effectiveRole.value != UserRole.ADMIN) {
            showMessage("Hanya Admin yang dapat menghapus arsip peminjaman.")
            return
        }
        viewModelScope.launch {
            val result = repository.deleteItemLoan(currentUserId, loan.id)
            _controls.update { state ->
                state.copy(
                    snackbarMessage = result.fold(
                        onSuccess = { "Catatan peminjaman dihapus." },
                        onFailure = { it.localizedMessage ?: "Gagal menghapus peminjaman." }
                    )
                )
            }
        }
    }

    // --- #27 Bundling / Kitting ---

    fun saveProductBundle(
        existingId: String?,
        name: String,
        bundleSku: String,
        components: List<BundleComponentItem>,
        notes: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _controls.update { it.copy(isSubmitting = true) }
            val result = repository.saveProductBundle(
                userId = currentUserId,
                existingId = existingId,
                name = name,
                bundleSku = bundleSku,
                components = components,
                notes = notes
            )
            _controls.update { state ->
                state.copy(
                    isSubmitting = false,
                    snackbarMessage = result.fold(
                        onSuccess = { "Paket kitting '$name' disimpan." },
                        onFailure = { it.localizedMessage ?: "Gagal menyimpan paket." }
                    )
                )
            }
            if (result.isSuccess) onSuccess()
        }
    }

    fun deleteProductBundle(bundle: ProductBundle) {
        if (effectiveRole.value != UserRole.ADMIN) {
            showMessage("Hanya Admin yang dapat menghapus template paket.")
            return
        }
        viewModelScope.launch {
            val result = repository.deleteProductBundle(currentUserId, bundle.id)
            _controls.update { state ->
                state.copy(
                    snackbarMessage = result.fold(
                        onSuccess = { "Paket '${bundle.name}' dihapus." },
                        onFailure = { it.localizedMessage ?: "Gagal menghapus paket." }
                    )
                )
            }
        }
    }

    fun issueProductBundle(bundle: ProductBundle, kitCount: Int, onSuccess: () -> Unit = {}) {
        val currentInks = (inksState.value as? UiState.Success)?.data.orEmpty()
        val actor = currentActor()
        viewModelScope.launch {
            _controls.update { it.copy(isSubmitting = true) }
            val result = repository.executeBundleIssuance(
                userId = currentUserId,
                bundle = bundle,
                kitCount = kitCount,
                existingInks = currentInks,
                actor = actor
            )
            _controls.update { state ->
                state.copy(
                    isSubmitting = false,
                    snackbarMessage = result.fold(
                        onSuccess = { totalDeducted ->
                            "Paket '${bundle.name}' (${kitCount}x) dikeluarkan ($totalDeducted unit terpotong)."
                        },
                        onFailure = { it.localizedMessage ?: "Gagal mengeluarkan paket kitting." }
                    )
                )
            }
            if (result.isSuccess) {
                dispatchIntegrationHooks(
                    eventName = "BUNDLE_ISSUED",
                    itemLabel = bundle.name,
                    sku = bundle.bundleSku,
                    deltaBottles = -(result.getOrDefault(0)).toLong(),
                    notes = "Kitting ${kitCount}x paket",
                    actor = actor
                )
                onSuccess()
            }
        }
    }

    // --- #29 Voice Command Processing ---

    fun applyVoiceCommand(parsed: ParsedVoiceCommand): String {
        val currentInks = (inksState.value as? UiState.Success)?.data.orEmpty()
        return when (parsed.action) {
            VoiceCommandAction.SEARCH -> {
                setSearchQuery(parsed.query)
                "Filter pencarian: \"${parsed.query}\""
            }
            VoiceCommandAction.ADD_STOCK, VoiceCommandAction.REMOVE_STOCK -> {
                val matches = VoiceCommandParser.matchBestInks(parsed.query, currentInks)
                val target = matches.firstOrNull()
                if (target == null) {
                    setSearchQuery(parsed.query)
                    "Tidak ada barang cocok dengan \"${parsed.query}\"."
                } else if (parsed.action == VoiceCommandAction.REMOVE_STOCK &&
                    effectiveRole.value == UserRole.STAFF
                ) {
                    submitStockOutRequest(
                        ink = target,
                        requestedBottles = parsed.quantity.toLong(),
                        reason = "Input suara: ${parsed.rawSpokenText}"
                    )
                    "Mengajukan pengeluaran ${parsed.quantity}x ${target.brand} ${target.inkCode}"
                } else {
                    val delta = if (parsed.action == VoiceCommandAction.ADD_STOCK) parsed.quantity else -parsed.quantity
                    adjustStock(target, delta, "Input suara: ${parsed.rawSpokenText}")
                    "${if (delta > 0) "+" else ""}$delta ${target.brand} ${target.inkCode} (${target.resolvedColor.shortCode})"
                }
            }
        }
    }

    // --- #32 Recycle Bin & Undo Actions ---

    fun undoLastStockTransaction() {
        val undo = _lastUndoableTransaction.value ?: return
        val currentInks = (inksState.value as? UiState.Success)?.data.orEmpty()
        val targetInk = currentInks.firstOrNull { it.id == undo.inkId }
        if (targetInk == null) {
            _lastUndoableTransaction.value = null
            showMessage("Barang sudah dipindahkan atau dihapus; tidak dapat dibatalkan.")
            return
        }
        val actor = currentActor()
        viewModelScope.launch {
            _controls.update { it.copy(isSubmitting = true) }
            val result = repository.executeUndoStockTransaction(currentUserId, undo, targetInk, actor)
            _controls.update { state ->
                state.copy(
                    isSubmitting = false,
                    snackbarMessage = result.fold(
                        onSuccess = {
                            _lastUndoableTransaction.value = null
                            "Transaksi dibatalkan (${undo.inkLabel} kembali ke ${undo.previousStockBottles} unit)."
                        },
                        onFailure = { it.localizedMessage ?: "Gagal membatalkan transaksi." }
                    )
                )
            }
        }
    }

    fun dismissUndoBanner() {
        _lastUndoableTransaction.value = null
    }

    fun restoreDeletedInk(trashItem: DeletedInventoryItem) {
        if (effectiveRole.value != UserRole.ADMIN) {
            showMessage("Hanya Admin yang dapat memulihkan barang dari Recycle Bin.")
            return
        }
        val actor = currentActor()
        viewModelScope.launch {
            _controls.update { it.copy(isSubmitting = true) }
            val result = repository.restoreFromRecycleBin(
                userId = currentUserId,
                trashItem = trashItem,
                canEditUnitPrice = true,
                actor = actor
            )
            _controls.update { state ->
                state.copy(
                    isSubmitting = false,
                    snackbarMessage = result.fold(
                        onSuccess = { "'${trashItem.inkLabel}' berhasil dipulihkan ke inventaris." },
                        onFailure = { it.localizedMessage ?: "Gagal memulihkan barang." }
                    )
                )
            }
        }
    }

    fun purgeDeletedInk(trashItem: DeletedInventoryItem) {
        if (effectiveRole.value != UserRole.ADMIN) {
            showMessage("Hanya Admin yang dapat menghapus permanen.")
            return
        }
        viewModelScope.launch {
            val result = repository.purgeRecycleBinItem(currentUserId, trashItem.id)
            _controls.update { state ->
                state.copy(
                    snackbarMessage = result.fold(
                        onSuccess = { "'${trashItem.inkLabel}' dihapus permanen." },
                        onFailure = { it.localizedMessage ?: "Gagal menghapus permanen." }
                    )
                )
            }
        }
    }

    // --- #33 Bad Stock & Supplier Returns ---

    fun recordBadStockQuarantine(
        ink: InkCartridge,
        qtyBottles: Int,
        conditionType: BadStockType,
        supplier: Supplier?,
        reason: String,
        onSuccess: () -> Unit = {}
    ) {
        val actor = currentActor()
        viewModelScope.launch {
            _controls.update { it.copy(isSubmitting = true) }
            val result = repository.recordBadStockQuarantine(
                userId = currentUserId,
                ink = ink,
                qtyBottles = qtyBottles,
                conditionType = conditionType,
                supplier = supplier,
                reason = reason,
                actor = actor
            )
            _controls.update { state ->
                state.copy(
                    isSubmitting = false,
                    snackbarMessage = result.fold(
                        onSuccess = { "$qtyBottles unit dipindahkan ke Karantina / Retur." },
                        onFailure = { it.localizedMessage ?: "Gagal mencatat barang rusak/retur." }
                    )
                )
            }
            if (result.isSuccess) {
                dispatchIntegrationHooks(
                    eventName = "BAD_STOCK_QUARANTINED",
                    itemLabel = "${ink.brand} ${ink.inkCode}",
                    sku = ink.effectiveSku(),
                    warehouse = ink.effectiveWarehouse(),
                    deltaBottles = -qtyBottles.toLong(),
                    currentStockBottles = (ink.stockBottles - qtyBottles).coerceAtLeast(0L),
                    notes = "${conditionType.label}: $reason",
                    actor = actor
                )
                onSuccess()
            }
        }
    }

    fun updateBadStockStatus(record: BadStockRecord, nextStatus: BadStockStatus) {
        val currentInks = (inksState.value as? UiState.Success)?.data.orEmpty()
        val targetInk = currentInks.firstOrNull { it.id == record.inkId }
        val actor = currentActor()
        viewModelScope.launch {
            _controls.update { it.copy(isSubmitting = true) }
            val result = repository.updateBadStockStatus(
                userId = currentUserId,
                record = record,
                nextStatus = nextStatus,
                targetInk = targetInk,
                actor = actor
            )
            _controls.update { state ->
                state.copy(
                    isSubmitting = false,
                    snackbarMessage = result.fold(
                        onSuccess = {
                            if (nextStatus == BadStockStatus.REPLACED) {
                                "Pengganti retur diterima (+${record.qtyBottles} kembali ke stok)."
                            } else {
                                "Status retur diperbarui ke ${nextStatus.label}."
                            }
                        },
                        onFailure = { it.localizedMessage ?: "Gagal memperbarui status barang rusak." }
                    )
                )
            }
        }
    }

    fun deleteBadStockRecord(record: BadStockRecord) {
        if (effectiveRole.value != UserRole.ADMIN) {
            showMessage("Hanya Admin yang dapat menghapus log barang rusak.")
            return
        }
        viewModelScope.launch {
            val result = repository.deleteBadStockRecord(currentUserId, record.id)
            _controls.update { state ->
                state.copy(
                    snackbarMessage = result.fold(
                        onSuccess = { "Catatan barang rusak dihapus." },
                        onFailure = { it.localizedMessage ?: "Gagal menghapus catatan." }
                    )
                )
            }
        }
    }

    // --- #34 Quick Shift PIN Switching ---

    fun switchShiftByPin(rawPin: String): Boolean {
        val clean = rawPin.trim()
        if (clean.length !in 4..8) {
            showMessage("Masukkan 4–8 digit PIN.")
            return false
        }
        val hash = ShiftProfile.hashPin(clean)
        val matched = shiftProfiles.value.firstOrNull { it.activeShift && it.pinHash == hash }
        return if (matched != null) {
            _activeShiftOperator.value = matched
            showMessage("Shift aktif: ${matched.staffName} (${matched.resolvedRole.label}).")
            true
        } else {
            showMessage("PIN tidak dikenali. Periksa daftar PIN Shift.")
            false
        }
    }

    fun resetToGoogleOwnerShift() {
        _activeShiftOperator.value = null
        showMessage("Kembali ke akun Google utama.")
    }

    fun saveShiftProfile(
        existingId: String?,
        staffName: String,
        role: UserRole,
        rawPin: String,
        onSuccess: () -> Unit = {}
    ) {
        if (accountRole.value != UserRole.ADMIN) {
            showMessage("Hanya Admin utama yang dapat mengelola PIN petugas shift.")
            return
        }
        viewModelScope.launch {
            _controls.update { it.copy(isSubmitting = true) }
            val result = repository.saveShiftProfile(
                userId = currentUserId,
                existingId = existingId,
                staffName = staffName,
                role = role,
                rawPin = rawPin
            )
            _controls.update { state ->
                state.copy(
                    isSubmitting = false,
                    snackbarMessage = result.fold(
                        onSuccess = { "Profil PIN untuk '$staffName' disimpan." },
                        onFailure = { it.localizedMessage ?: "Gagal menyimpan PIN shift." }
                    )
                )
            }
            if (result.isSuccess) onSuccess()
        }
    }

    fun deleteShiftProfile(profile: ShiftProfile) {
        if (accountRole.value != UserRole.ADMIN) return
        viewModelScope.launch {
            if (_activeShiftOperator.value?.id == profile.id) {
                _activeShiftOperator.value = null
            }
            val result = repository.deleteShiftProfile(currentUserId, profile.id)
            _controls.update { state ->
                state.copy(
                    snackbarMessage = result.fold(
                        onSuccess = { "Profil shift '${profile.staffName}' dihapus." },
                        onFailure = { it.localizedMessage ?: "Gagal menghapus profil shift." }
                    )
                )
            }
        }
    }

    // --- #28 Telegram Bot & #31 Webhook Testing & Auto-Dispatch ---

    fun testWebhookConnection() {
        val settings = settingsManager ?: return
        val url = settings.webhookUrl.value
        val secret = settings.webhookSecret.value
        val actor = currentActor()
        viewModelScope.launch {
            _controls.update { it.copy(isSubmitting = true) }
            val result = WebhookDispatcher.dispatchEvent(
                webhookUrl = url,
                webhookSecret = secret,
                eventName = "PING_TEST",
                actorName = actor.name,
                actorRole = actor.role.name,
                itemLabel = "TintaStok LIXIL Test",
                notes = "Pengujian koneksi API/Webhook"
            )
            settings.recordWebhookStatus(result.message)
            _webhookDeliveryLogs.update { (listOf(result) + it).take(15) }
            _controls.update {
                it.copy(
                    isSubmitting = false,
                    snackbarMessage = if (result.success) {
                        "Webhook terhubung: ${result.message}"
                    } else {
                        "Webhook gagal: ${result.message}"
                    }
                )
            }
        }
    }

    fun sendTelegramLowStockNow() {
        val settings = settingsManager ?: return
        val inks = (inksState.value as? UiState.Success)?.data.orEmpty()
        val message = WhatsAppTelegramNotifier.buildLowStockMessage(inks)
        viewModelScope.launch {
            _controls.update { it.copy(isSubmitting = true) }
            val res = WhatsAppTelegramNotifier.sendTelegramBotMessage(
                botToken = settings.telegramBotToken.value,
                chatId = settings.telegramChatId.value,
                message = message
            )
            _controls.update { state ->
                state.copy(
                    isSubmitting = false,
                    snackbarMessage = res.fold(
                        onSuccess = { "Notifikasi Telegram terkirim ($it)." },
                        onFailure = { it.localizedMessage ?: "Gagal mengirim pesan Telegram." }
                    )
                )
            }
        }
    }

    private fun dispatchIntegrationHooks(
        eventName: String,
        itemLabel: String,
        sku: String = "",
        warehouse: String = "",
        deltaBottles: Long = 0L,
        currentStockBottles: Long = 0L,
        notes: String = "",
        actor: AuditActor = currentActor(),
        alertInk: InkCartridge? = null
    ) {
        val settings = settingsManager ?: return
        if (settings.webhookEnabled.value && settings.webhookUrl.value.isNotBlank()) {
            viewModelScope.launch {
                val res = WebhookDispatcher.dispatchEvent(
                    webhookUrl = settings.webhookUrl.value,
                    webhookSecret = settings.webhookSecret.value,
                    eventName = eventName,
                    actorName = actor.name,
                    actorRole = actor.role.name,
                    itemLabel = itemLabel,
                    sku = sku,
                    warehouse = warehouse,
                    deltaBottles = deltaBottles,
                    currentStockBottles = currentStockBottles,
                    notes = notes
                )
                settings.recordWebhookStatus(res.message)
                _webhookDeliveryLogs.update { (listOf(res) + it).take(15) }
            }
        }
        if (alertInk != null &&
            settings.notifyChannel.value == NotifyChannelPreference.TELEGRAM &&
            settings.notifyOnLowStock.value
        ) {
            val status = InkCalculator.stockStatus(alertInk)
            if (status == StockStatus.HABIS || status == StockStatus.MENIPIS) {
                viewModelScope.launch {
                    val alertMsg = "⚠️ [LIXIL Stok ${status.label}]\n" +
                        "${alertInk.brand} ${alertInk.inkCode} (${alertInk.resolvedColor.displayName})\n" +
                        "Gudang: ${alertInk.effectiveWarehouse()} • Sisa: ${alertInk.stockBottles} ${InkCalculator.effectiveBaseUnit(alertInk)}\n" +
                        "Petugas: ${actor.name}"
                    WhatsAppTelegramNotifier.sendTelegramBotMessage(
                        botToken = settings.telegramBotToken.value,
                        chatId = settings.telegramChatId.value,
                        message = alertMsg
                    )
                }
            }
        }
    }

    private companion object {
        const val TAG = "InkInventoryVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
