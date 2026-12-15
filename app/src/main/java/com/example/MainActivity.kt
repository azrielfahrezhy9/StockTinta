package com.example

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FactCheck
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOut
import com.example.data.model.BadStockStatus
import com.example.data.model.InkCartridge
import com.example.data.model.LoanStatus
import com.example.data.model.PurchaseOrderItem
import com.example.data.model.RequestStatus
import com.example.data.model.UserRole
import com.example.data.repository.InkRepository
import com.example.ui.components.ApprovalWorkflowSheet
import com.example.ui.components.AutomationIntegrationSheet
import com.example.ui.components.BackupAndRestoreDialog
import com.example.ui.components.BadStockAndReturnSheet
import com.example.ui.components.BarcodeScannerSheet
import com.example.ui.components.BundleKittingSheet
import com.example.ui.components.CatalogInkSelection
import com.example.ui.components.DamagedInkDialog
import com.example.ui.components.EpsonCatalogSheet
import com.example.ui.components.HandoverWithSignatureDialog
import com.example.ui.components.InkFormSheet
import com.example.ui.components.InvoiceOcrSheet
import com.example.ui.components.LabelGeneratorDialog
import com.example.ui.components.LoanManagementSheet
import com.example.ui.components.QuickPrintDialog
import com.example.ui.components.RecycleBinAndUndoSheet
import com.example.ui.components.RestockPlannerSheet
import com.example.ui.components.SheetSyncDialog
import com.example.ui.components.ShiftPinDialog
import com.example.ui.components.StockOpnameSheet
import com.example.ui.components.SupplierAndPoSheet
import com.example.ui.components.TankLevelQuickDialog
import com.example.ui.components.VoiceCommandDialog
import com.example.ui.components.WarehouseTransferSheet
import com.example.ui.screens.AnalyticsDashboardScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.HistoryAndAccountScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.SimulatorScreen
import com.example.ui.theme.TintaStokTheme
import com.example.ui.viewmodel.InkInventoryViewModel
import com.example.ui.viewmodel.UiState
import com.example.util.AppSettingsManager
import com.example.util.LowStockNotifier
import com.example.util.PdfAndPrintHelper
import com.example.util.ThemeModePreference
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class AppTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
) {
    INVENTORY("Inventaris", Icons.Filled.Inventory2, Icons.Outlined.Inventory2, "nav_inventory"),
    DASHBOARD("Analitik", Icons.Filled.Analytics, Icons.Outlined.Analytics, "nav_dashboard"),
    SIMULATOR("Simulasi", Icons.Filled.Calculate, Icons.Outlined.Calculate, "nav_simulator"),
    HISTORY("Riwayat", Icons.Filled.History, Icons.Outlined.History, "nav_history")
}

private enum class ScannerTarget {
    WAREHOUSE,
    FORM_SKU,
    OPNAME
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val settingsManager = remember(context) { AppSettingsManager(context) }
            val themeMode by settingsManager.themeMode.collectAsStateWithLifecycle()
            val darkTheme = when (themeMode) {
                ThemeModePreference.SYSTEM -> isSystemInDarkTheme()
                ThemeModePreference.LIGHT -> false
                ThemeModePreference.DARK -> true
            }
            TintaStokTheme(darkTheme = darkTheme) {
                AppContent(settingsManager = settingsManager)
            }
        }
    }
}

@Composable
fun AppContent(settingsManager: AppSettingsManager) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        key(user.uid) {
            TintaStokMainWorkspace(
                currentUserId = user.uid,
                userEmail = user.email,
                userDisplayName = user.displayName,
                settingsManager = settingsManager
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TintaStokMainWorkspace(
    currentUserId: String,
    userEmail: String?,
    userDisplayName: String?,
    settingsManager: AppSettingsManager
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val viewModel: InkInventoryViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                InkInventoryViewModel(
                    repository = InkRepository(app.applicationContext),
                    currentUserId = currentUserId,
                    userEmail = userEmail,
                    userDisplayName = userDisplayName,
                    appContext = app.applicationContext,
                    settingsManager = settingsManager
                )
            }
        }
    )

    val inksState by viewModel.inksState.collectAsStateWithLifecycle()
    val logsState by viewModel.logsState.collectAsStateWithLifecycle()
    val controls by viewModel.controls.collectAsStateWithLifecycle()
    val syncStatus by viewModel.syncStatus.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val accountRole by viewModel.accountRole.collectAsStateWithLifecycle()
    val effectiveRole by viewModel.effectiveRole.collectAsStateWithLifecycle()
    val workspaceMembers by viewModel.workspaceMembers.collectAsStateWithLifecycle()
    val stockRequests by viewModel.stockRequests.collectAsStateWithLifecycle()
    val suppliers by viewModel.suppliers.collectAsStateWithLifecycle()
    val purchaseOrders by viewModel.purchaseOrders.collectAsStateWithLifecycle()
    val analyticsSummary by viewModel.analyticsSummary.collectAsStateWithLifecycle()
    val localBackups by viewModel.localBackups.collectAsStateWithLifecycle()
    val warehouses by viewModel.warehouses.collectAsStateWithLifecycle()
    val stockTransfers by viewModel.stockTransfers.collectAsStateWithLifecycle()
    val itemLoans by viewModel.itemLoans.collectAsStateWithLifecycle()
    val bundles by viewModel.bundles.collectAsStateWithLifecycle()
    val recycleBinItems by viewModel.recycleBinItems.collectAsStateWithLifecycle()
    val badStockRecords by viewModel.badStockRecords.collectAsStateWithLifecycle()
    val shiftProfiles by viewModel.shiftProfiles.collectAsStateWithLifecycle()
    val activeShiftOperator by viewModel.activeShiftOperator.collectAsStateWithLifecycle()
    val lastUndoableTransaction by viewModel.lastUndoableTransaction.collectAsStateWithLifecycle()
    val webhookDeliveryLogs by viewModel.webhookDeliveryLogs.collectAsStateWithLifecycle()
    val themeMode by settingsManager.themeMode.collectAsStateWithLifecycle()
    val backupSchedule by settingsManager.backupSchedule.collectAsStateWithLifecycle()
    val lastBackupAtMillis by settingsManager.lastBackupAtMillis.collectAsStateWithLifecycle()
    val notifyChannel by settingsManager.notifyChannel.collectAsStateWithLifecycle()
    val whatsappPhone by settingsManager.whatsappPhone.collectAsStateWithLifecycle()
    val telegramBotToken by settingsManager.telegramBotToken.collectAsStateWithLifecycle()
    val telegramChatId by settingsManager.telegramChatId.collectAsStateWithLifecycle()
    val notifyOnLowStock by settingsManager.notifyOnLowStock.collectAsStateWithLifecycle()
    val notifyOnApproval by settingsManager.notifyOnApproval.collectAsStateWithLifecycle()
    val webhookEnabled by settingsManager.webhookEnabled.collectAsStateWithLifecycle()
    val webhookUrl by settingsManager.webhookUrl.collectAsStateWithLifecycle()
    val webhookSecret by settingsManager.webhookSecret.collectAsStateWithLifecycle()
    val lastWebhookStatus by settingsManager.lastWebhookStatus.collectAsStateWithLifecycle()

    var hasNotificationPermission by remember {
        mutableStateOf(LowStockNotifier.hasNotificationPermission(context))
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
        if (granted) {
            val currentInks = (inksState as? UiState.Success)?.data.orEmpty()
            LowStockNotifier.notifyIfNeeded(context, currentInks)
            viewModel.showMessage("Notifikasi peringatan stok menipis diaktifkan.")
        }
    }

    val exportBackupSafLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportBackupToSafUri(uri)
        }
    }

    val restoreBackupSafLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.restoreFromSafUri(uri)
        }
    }

    LaunchedEffect(inksState, hasNotificationPermission) {
        val currentInks = (inksState as? UiState.Success)?.data ?: return@LaunchedEffect
        LowStockNotifier.notifyIfNeeded(context, currentInks)
    }

    LaunchedEffect(inksState) {
        if (inksState is UiState.Success) {
            viewModel.runScheduledAutoBackupIfDue()
        }
    }

    var selectedTab by rememberSaveable { mutableStateOf(AppTab.INVENTORY) }
    var showFormSheet by remember { mutableStateOf(false) }
    var showSyncSheet by remember { mutableStateOf(false) }
    var showCatalogSheet by remember { mutableStateOf(false) }
    var showRestockSheet by remember { mutableStateOf(false) }
    var showScannerSheet by remember { mutableStateOf(false) }
    var showOpnameSheet by remember { mutableStateOf(false) }
    var showApprovalsSheet by remember { mutableStateOf(false) }
    var approvalInitialInk by remember { mutableStateOf<InkCartridge?>(null) }
    var showSupplierPoSheet by remember { mutableStateOf(false) }
    var showBackupDialog by remember { mutableStateOf(false) }
    var showHandoverSignatureDialog by remember { mutableStateOf(false) }
    var showLabelGeneratorDialog by remember { mutableStateOf(false) }
    var labelGeneratorInitialInk by remember { mutableStateOf<InkCartridge?>(null) }
    var showWarehouseSheet by remember { mutableStateOf(false) }
    var showLoanSheet by remember { mutableStateOf(false) }
    var showBundleSheet by remember { mutableStateOf(false) }
    var showOcrSheet by remember { mutableStateOf(false) }
    var showBadStockSheet by remember { mutableStateOf(false) }
    var showRecycleBinSheet by remember { mutableStateOf(false) }
    var showAutomationSheet by remember { mutableStateOf(false) }
    var showShiftPinDialog by remember { mutableStateOf(false) }
    var showVoiceCommandDialog by remember { mutableStateOf(false) }
    var scannerTarget by remember { mutableStateOf(ScannerTarget.WAREHOUSE) }
    var scannedCodeForForm by remember { mutableStateOf<String?>(null) }
    var scannedCodeForOpname by remember { mutableStateOf<String?>(null) }
    var catalogOpenedFromForm by remember { mutableStateOf(false) }
    var catalogSelection by remember { mutableStateOf<CatalogInkSelection?>(null) }
    var editingInk by remember { mutableStateOf<InkCartridge?>(null) }
    var quickPrintTarget by remember { mutableStateOf<InkCartridge?>(null) }
    var calibrateTankTarget by remember { mutableStateOf<InkCartridge?>(null) }
    var damagedTarget by remember { mutableStateOf<InkCartridge?>(null) }
    val searchFocusRequester = remember { FocusRequester() }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(controls.snackbarMessage, lastUndoableTransaction) {
        val msg = controls.snackbarMessage
        if (msg != null) {
            val result = snackbarHostState.showSnackbar(
                message = msg,
                actionLabel = if (lastUndoableTransaction != null) "Urungkan" else null,
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                viewModel.undoLastStockTransaction()
            }
            viewModel.clearSnackbar()
        }
    }

    BackHandler(enabled = selectedTab != AppTab.INVENTORY) {
        selectedTab = AppTab.INVENTORY
    }

    val currentInksList = (inksState as? UiState.Success)?.data.orEmpty()
    val currentLogsList = (logsState as? UiState.Success)?.data.orEmpty()
    val pendingApprovalCount = remember(stockRequests) {
        stockRequests.count { it.resolvedStatus == RequestStatus.PENDING }
    }
    val activeLoansCount = remember(itemLoans) {
        itemLoans.count { it.resolvedStatus == LoanStatus.BORROWED }
    }
    val badStockQuarantineCount = remember(badStockRecords) {
        badStockRecords.count { it.resolvedStatus == BadStockStatus.QUARANTINE }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown && ev.isCtrlPressed) {
                    when (ev.key) {
                        Key.F -> {
                            selectedTab = AppTab.INVENTORY
                            runCatching { searchFocusRequester.requestFocus() }
                            true
                        }
                        Key.N -> {
                            editingInk = null
                            catalogSelection = null
                            showFormSheet = true
                            true
                        }
                        Key.B -> {
                            scannerTarget = ScannerTarget.WAREHOUSE
                            showScannerSheet = true
                            true
                        }
                        Key.P -> {
                            if (currentInksList.isNotEmpty()) {
                                labelGeneratorInitialInk = null
                                showLabelGeneratorDialog = true
                            }
                            true
                        }
                        else -> false
                    }
                } else {
                    false
                }
            }
    ) {
        val useRail = maxWidth >= 720.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                Column {
                    TopAppBar(
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.White,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.logo_lixil),
                                        contentDescription = "Logo LIXIL",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .padding(horizontal = 8.dp, vertical = 5.dp)
                                            .height(20.dp)
                                            .testTag("lixil_app_bar_logo")
                                    )
                                }
                                Column {
                                    Text(
                                        text = when (selectedTab) {
                                            AppTab.INVENTORY -> "TintaStok"
                                            AppTab.DASHBOARD -> "Dashboard Analitik"
                                            AppTab.SIMULATOR -> "Simulasi Cetak"
                                            AppTab.HISTORY -> "Riwayat & Akun"
                                        },
                                        style = MaterialTheme.typography.titleLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = buildString {
                                            append(effectiveRole.label)
                                            activeShiftOperator?.let { append(" • Shift: ${it.staffName}") }
                                                ?: append(" • Epson Office Inventory")
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        },
                        actions = {
                            if (selectedTab == AppTab.INVENTORY) {
                                IconButton(
                                    onClick = {
                                        scannerTarget = ScannerTarget.WAREHOUSE
                                        showScannerSheet = true
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("open_barcode_scanner_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.QrCodeScanner,
                                        contentDescription = "Pindai Barcode atau QR Code",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(
                                    onClick = { showOpnameSheet = true },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("open_stock_opname_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.FactCheck,
                                        contentDescription = "Stock Opname Cepat",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(
                                    onClick = { showRestockSheet = true },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("open_restock_planner_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ShoppingCart,
                                        contentDescription = "Daftar belanja dan restock",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        catalogOpenedFromForm = false
                                        showCatalogSheet = true
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("open_epson_catalog_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.MenuBook,
                                        contentDescription = "Katalog Printer & Tinta Epson",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        viewModel.clearSyncError()
                                        showSyncSheet = true
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("open_sheet_sync_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CloudSync,
                                        contentDescription = "Sinkronisasi Google Sheet / CSV",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            IconButton(
                                onClick = { showShiftPinDialog = true },
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("open_shift_pin_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Pin,
                                    contentDescription = "Ganti Shift Staf dengan PIN",
                                    tint = if (activeShiftOperator != null) {
                                        MaterialTheme.colorScheme.tertiary
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    }
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            titleContentColor = MaterialTheme.colorScheme.onBackground
                        )
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                }
            },
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            floatingActionButton = {
                if (selectedTab == AppTab.INVENTORY) {
                    FloatingActionButton(
                        onClick = {
                            editingInk = null
                            catalogSelection = null
                            showFormSheet = true
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("add_ink_fab")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Tambah tinta baru"
                        )
                    }
                }
            },
            bottomBar = {
                if (!useRail) {
                    Column {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            AppTab.entries.forEach { tab ->
                                val selected = selectedTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { selectedTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                    ),
                                    modifier = Modifier.testTag(tab.tag)
                                )
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (selectedTab) {
                        AppTab.INVENTORY -> InventoryScreen(
                            inksState = inksState,
                            controls = controls,
                            syncStatus = syncStatus,
                            isOnline = isOnline,
                            effectiveRole = effectiveRole,
                            hasNotificationPermission = hasNotificationPermission,
                            warehouses = warehouses,
                            lastUndoable = lastUndoableTransaction,
                            recycleBinCount = recycleBinItems.size,
                            activeLoanCount = activeLoansCount,
                            badStockQuarantineCount = badStockQuarantineCount,
                            searchFocusRequester = searchFocusRequester,
                            onRequestNotificationPermission = {
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                }
                            },
                            onCoverageChange = viewModel::setCoveragePercent,
                            onSearchChange = viewModel::setSearchQuery,
                            onStatusFilterToggle = viewModel::setStatusFilter,
                            onColorFilterToggle = viewModel::setColorFilter,
                            onDivisionFilterToggle = viewModel::setDivisionFilter,
                            onRackFilterToggle = viewModel::setRackFilter,
                            onWarehouseFilterToggle = viewModel::setWarehouseFilter,
                            onViewModeChange = viewModel::setViewMode,
                            onToggleSort = viewModel::toggleSort,
                            onToggleGridColumn = viewModel::toggleGridColumn,
                            onOpenSheetSyncClick = {
                                viewModel.clearSyncError()
                                showSyncSheet = true
                            },
                            onOpenCatalogClick = {
                                catalogOpenedFromForm = false
                                showCatalogSheet = true
                            },
                            onOpenRestockPlannerClick = { showRestockSheet = true },
                            onOpenBarcodeScanner = {
                                scannerTarget = ScannerTarget.WAREHOUSE
                                showScannerSheet = true
                            },
                            onOpenStockOpname = { showOpnameSheet = true },
                            onOpenVoiceCommand = { showVoiceCommandDialog = true },
                            onOpenInvoiceOcr = { showOcrSheet = true },
                            onOpenWarehouseTransfer = { showWarehouseSheet = true },
                            onOpenLoans = { showLoanSheet = true },
                            onOpenBundles = { showBundleSheet = true },
                            onOpenBadStock = { showBadStockSheet = true },
                            onOpenRecycleBin = { showRecycleBinSheet = true },
                            onUndoLastTransaction = { viewModel.undoLastStockTransaction() },
                            onAddInkClick = {
                                editingInk = null
                                catalogSelection = null
                                showFormSheet = true
                            },
                            onEditInkClick = { ink ->
                                editingInk = ink
                                showFormSheet = true
                            },
                            onAdjustStock = { ink, delta ->
                                viewModel.adjustStock(ink, delta)
                            },
                            onReplaceBottle = viewModel::replaceActiveCartridge,
                            onQuickPrint = { ink -> quickPrintTarget = ink },
                            onCalibrateTankLevel = { ink -> calibrateTankTarget = ink },
                            onReportDamaged = { ink -> damagedTarget = ink },
                            onPrintSingleLabel = { ink ->
                                labelGeneratorInitialInk = ink
                                showLabelGeneratorDialog = true
                            },
                            onRequestStockOut = { ink ->
                                approvalInitialInk = ink
                                showApprovalsSheet = true
                            }
                        )

                        AppTab.DASHBOARD -> AnalyticsDashboardScreen(
                            summary = analyticsSummary,
                            effectiveRole = effectiveRole,
                            themeMode = themeMode,
                            pendingApprovalCount = pendingApprovalCount,
                            supplierCount = suppliers.size,
                            activePoCount = purchaseOrders.size,
                            warehousesCount = warehouses.size,
                            activeLoansCount = activeLoansCount,
                            bundlesCount = bundles.size,
                            badStockCount = badStockQuarantineCount,
                            recycleBinCount = recycleBinItems.size,
                            onThemeChange = settingsManager::setThemeMode,
                            onOpenLabelGenerator = {
                                labelGeneratorInitialInk = null
                                showLabelGeneratorDialog = true
                            },
                            onOpenApprovals = {
                                approvalInitialInk = null
                                showApprovalsSheet = true
                            },
                            onOpenSupplierPo = { showSupplierPoSheet = true },
                            onOpenBackupSettings = { showBackupDialog = true },
                            onOpenWarehouseTransfer = { showWarehouseSheet = true },
                            onOpenLoans = { showLoanSheet = true },
                            onOpenBundles = { showBundleSheet = true },
                            onOpenInvoiceOcr = { showOcrSheet = true },
                            onOpenBadStock = { showBadStockSheet = true },
                            onOpenAutomation = { showAutomationSheet = true },
                            onOpenRecycleBin = { showRecycleBinSheet = true },
                            onCreateDraftPoFromPredictions = { preds ->
                                val items = preds.map { pred ->
                                    PurchaseOrderItem(
                                        inkId = pred.ink.id,
                                        inkLabel = "${pred.ink.brand} ${pred.ink.inkCode} (${pred.ink.resolvedColor.shortCode}) • ${pred.ink.printerModel}",
                                        qtyBottles = pred.suggestedReorderBottles.toLong().coerceAtLeast(1L),
                                        unitPriceIdr = pred.ink.unitPriceIdr,
                                        rackLocation = pred.ink.rackLocation
                                    )
                                }
                                if (items.isNotEmpty()) {
                                    viewModel.createPurchaseOrder(
                                        supplier = suppliers.firstOrNull(),
                                        supplierNameFallback = suppliers.firstOrNull()?.name ?: "Vendor Resmi Epson LIXIL",
                                        items = items,
                                        notes = "Draft otomatis dari prediksi restock TintaStok",
                                        onSuccess = { showSupplierPoSheet = true }
                                    )
                                }
                            }
                        )

                        AppTab.SIMULATOR -> SimulatorScreen(
                            inksState = inksState,
                            initialCoveragePercent = controls.coveragePercent,
                            isSubmitting = controls.isSubmitting,
                            onExecutePrint = { ink, pages, coverage ->
                                viewModel.executePrintJob(ink, pages, coverage)
                            },
                            onExecuteMultiPrinterPrint = { printerInks, pages, coverage ->
                                viewModel.executeMultiPrinterPrint(printerInks, pages, coverage)
                            }
                        )

                        AppTab.HISTORY -> HistoryAndAccountScreen(
                            userEmail = userEmail,
                            userDisplayName = userDisplayName,
                            accountRole = accountRole,
                            effectiveRole = effectiveRole,
                            isBootstrappedAdmin = viewModel.isBootstrappedAdmin,
                            previewAsStaff = controls.previewAsStaff,
                            workspaceMembers = workspaceMembers,
                            inksState = inksState,
                            coveragePercent = controls.coveragePercent,
                            logsState = logsState,
                            pendingApprovalCount = pendingApprovalCount,
                            activeShiftOperator = activeShiftOperator,
                            recycleBinCount = recycleBinItems.size,
                            activeLoanCount = activeLoansCount,
                            badStockCount = badStockQuarantineCount,
                            onTogglePreviewStaff = viewModel::togglePreviewStaffMode,
                            onUpsertMember = viewModel::upsertWorkspaceMember,
                            onRemoveMember = viewModel::removeWorkspaceMember,
                            onCopyCsv = { csv ->
                                copyTextToClipboard(context, "Laporan TintaStok CSV", csv)
                                viewModel.showMessage("Laporan CSV disalin ke papan klip.")
                            },
                            onShareCsv = { csv ->
                                sharePlainText(context, "Laporan Inventaris Tinta LIXIL (Excel CSV)", csv)
                            },
                            onShareWhatsAppSummary = { summary ->
                                sharePlainText(context, "Ringkasan Stok Tinta LIXIL", summary)
                            },
                            onPrintPdfReport = {
                                PdfAndPrintHelper.printFullInventoryReport(
                                    context = context,
                                    inks = currentInksList,
                                    coveragePercent = controls.coveragePercent,
                                    showCostPrice = effectiveRole == UserRole.ADMIN,
                                    actorName = activeShiftOperator?.staffName
                                        ?: userDisplayName?.takeIf { it.isNotBlank() }
                                        ?: userEmail
                                        ?: "Petugas"
                                )
                            },
                            onPrintMonthlyReport = {
                                PdfAndPrintHelper.printMonthlyValuationReport(
                                    context = context,
                                    inks = currentInksList,
                                    logs = (logsState as? UiState.Success)?.data.orEmpty(),
                                    actorName = activeShiftOperator?.staffName
                                        ?: userDisplayName?.takeIf { it.isNotBlank() }
                                        ?: userEmail
                                        ?: "Admin"
                                )
                            },
                            onPrintBarcodeLabels = {
                                labelGeneratorInitialInk = null
                                showLabelGeneratorDialog = true
                            },
                            onOpenHandoverSignatureDialog = {
                                showHandoverSignatureDialog = true
                            },
                            onOpenApprovals = {
                                approvalInitialInk = null
                                showApprovalsSheet = true
                            },
                            onOpenSupplierPo = { showSupplierPoSheet = true },
                            onOpenBackupDialog = { showBackupDialog = true },
                            onOpenShiftPin = { showShiftPinDialog = true },
                            onOpenAutomation = { showAutomationSheet = true },
                            onOpenWarehouseTransfer = { showWarehouseSheet = true },
                            onOpenLoans = { showLoanSheet = true },
                            onOpenBundles = { showBundleSheet = true },
                            onOpenBadStock = { showBadStockSheet = true },
                            onOpenRecycleBin = { showRecycleBinSheet = true },
                            onDeleteLog = viewModel::deleteLog,
                            onSignOutClick = {
                                signOut(
                                    credentialManager = credentialManager,
                                    scope = scope
                                )
                            }
                        )
                    }
                }
            }
        }
    }

    if (showFormSheet) {
        val currentEditing = editingInk
        val isAdmin = effectiveRole == UserRole.ADMIN
        InkFormSheet(
            existingInk = currentEditing,
            coveragePercent = controls.coveragePercent,
            isSubmitting = controls.isSubmitting,
            canEditUnitPrice = isAdmin,
            canDelete = isAdmin,
            suppliers = suppliers,
            warehouses = warehouses,
            catalogSelection = catalogSelection,
            scannedBarcode = scannedCodeForForm,
            onClearScannedBarcode = { scannedCodeForForm = null },
            onOpenCatalogClick = if (currentEditing == null) {
                {
                    catalogOpenedFromForm = true
                    showCatalogSheet = true
                }
            } else null,
            onOpenBarcodeScanner = {
                scannerTarget = ScannerTarget.FORM_SKU
                showScannerSheet = true
            },
            onDismiss = {
                showFormSheet = false
                editingInk = null
                catalogSelection = null
            },
            onSave = { brand, model, code, color, inkType, division, barcodeSku, rackLocation, photoBase64, unitPriceIdr, stock, level, capMl, yieldPages, threshold, notes, baseUnit, packUnit, perPack, batchCode, expiryMillis, supplierId, warehouseName, serialNumbersJson, wholesalePriceIdr, retailPriceIdr, taxIncluded, syncToSheet ->
                if (currentEditing == null) {
                    viewModel.addInk(
                        brand = brand,
                        printerModel = model,
                        inkCode = code,
                        colorType = color,
                        inkType = inkType,
                        division = division,
                        barcodeSku = barcodeSku,
                        rackLocation = rackLocation,
                        photoBase64 = photoBase64,
                        unitPriceIdr = unitPriceIdr,
                        stockBottles = stock,
                        currentLevelPercent = level,
                        capacityMl = capMl,
                        yieldPagesPerUnit = yieldPages,
                        lowStockThreshold = threshold,
                        notes = notes,
                        baseUnitName = baseUnit,
                        packUnitName = packUnit,
                        unitsPerPack = perPack,
                        batchCode = batchCode,
                        expiryDateMillis = expiryMillis,
                        supplierId = supplierId,
                        warehouseName = warehouseName,
                        serialNumbersJson = serialNumbersJson,
                        wholesalePriceIdr = wholesalePriceIdr,
                        retailPriceIdr = retailPriceIdr,
                        taxIncluded = taxIncluded,
                        syncToSheet = syncToSheet,
                        onSuccess = {
                            showFormSheet = false
                            editingInk = null
                        }
                    )
                } else {
                    viewModel.updateInk(
                        inkId = currentEditing.id,
                        brand = brand,
                        printerModel = model,
                        inkCode = code,
                        colorType = color,
                        inkType = inkType,
                        division = division,
                        barcodeSku = barcodeSku,
                        rackLocation = rackLocation,
                        photoBase64 = photoBase64,
                        unitPriceIdr = unitPriceIdr,
                        stockBottles = stock,
                        currentLevelPercent = level,
                        capacityMl = capMl,
                        yieldPagesPerUnit = yieldPages,
                        lowStockThreshold = threshold,
                        notes = notes,
                        baseUnitName = baseUnit,
                        packUnitName = packUnit,
                        unitsPerPack = perPack,
                        batchCode = batchCode,
                        expiryDateMillis = expiryMillis,
                        supplierId = supplierId,
                        warehouseName = warehouseName,
                        serialNumbersJson = serialNumbersJson,
                        wholesalePriceIdr = wholesalePriceIdr,
                        retailPriceIdr = retailPriceIdr,
                        taxIncluded = taxIncluded,
                        onSuccess = {
                            showFormSheet = false
                            editingInk = null
                        }
                    )
                }
            },
            onDelete = if (currentEditing != null && isAdmin) {
                {
                    viewModel.deleteInk(
                        ink = currentEditing,
                        onSuccess = {
                            showFormSheet = false
                            editingInk = null
                        }
                    )
                }
            } else null
        )
    }

    if (showLabelGeneratorDialog) {
        LabelGeneratorDialog(
            inks = currentInksList,
            initialSelectedInk = labelGeneratorInitialInk,
            onDismiss = { showLabelGeneratorDialog = false },
            onPrintLabels = { targets, format ->
                showLabelGeneratorDialog = false
                PdfAndPrintHelper.printBarcodeLabels(context, targets, format)
            }
        )
    }

    if (showHandoverSignatureDialog) {
        val issuer = userDisplayName?.takeIf { it.isNotBlank() } ?: userEmail ?: "Petugas LIXIL"
        HandoverWithSignatureDialog(
            defaultIssuerName = issuer,
            onDismiss = { showHandoverSignatureDialog = false },
            onConfirmPrint = { recipient, issuerSig, recipientSig ->
                showHandoverSignatureDialog = false
                PdfAndPrintHelper.printHandoverProof(
                    context = context,
                    logs = currentLogsList,
                    recipientName = recipient,
                    issuerName = issuer,
                    issuerSignature = issuerSig,
                    recipientSignature = recipientSig
                )
            }
        )
    }

    if (showApprovalsSheet) {
        ApprovalWorkflowSheet(
            inks = currentInksList,
            requests = stockRequests,
            initialSelectedInk = approvalInitialInk,
            effectiveRole = effectiveRole,
            isSubmitting = controls.isSubmitting,
            onDismiss = { showApprovalsSheet = false },
            onSubmitRequest = { ink, qty, reason ->
                viewModel.submitStockOutRequest(ink, qty, reason)
            },
            onApproveRequest = { req -> viewModel.approveStockRequest(req) },
            onRejectRequest = { req -> viewModel.rejectStockRequest(req) }
        )
    }

    if (showSupplierPoSheet) {
        SupplierAndPoSheet(
            inks = currentInksList,
            predictions = analyticsSummary.restockPredictions,
            suppliers = suppliers,
            purchaseOrders = purchaseOrders,
            effectiveRole = effectiveRole,
            isSubmitting = controls.isSubmitting,
            onDismiss = { showSupplierPoSheet = false },
            onSaveSupplier = { id, name, contact, phone, email, addr, lead, notes ->
                viewModel.saveSupplier(id, name, contact, phone, email, addr, lead, notes)
            },
            onDeleteSupplier = viewModel::deleteSupplier,
            onCreatePurchaseOrder = { supplier, fallbackName, items, notes ->
                viewModel.createPurchaseOrder(supplier, fallbackName, items, notes)
            },
            onUpdatePoStatus = viewModel::updatePurchaseOrderStatus,
            onReceivePo = viewModel::receivePurchaseOrder,
            onDeletePo = viewModel::deletePurchaseOrder,
            onPrintPoPdf = { po ->
                PdfAndPrintHelper.printPurchaseOrderPdf(
                    context = context,
                    po = po,
                    showPrice = effectiveRole == UserRole.ADMIN
                )
            },
            onSharePoText = { poText ->
                sharePlainText(context, "Purchase Order TintaStok LIXIL", poText)
            }
        )
    }

    if (showBackupDialog) {
        BackupAndRestoreDialog(
            schedule = backupSchedule,
            lastBackupAtMillis = lastBackupAtMillis,
            localBackups = localBackups,
            isSubmitting = controls.isSubmitting,
            onScheduleChange = settingsManager::setBackupSchedule,
            onRunLocalBackupNow = { viewModel.runLocalBackupNow(silent = false) },
            onExportToDriveSaf = {
                val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                exportBackupSafLauncher.launch("TintaStok_Backup_$stamp.json")
            },
            onRestoreFromFileSaf = {
                restoreBackupSafLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
            },
            onRestoreLocalBackup = { fileInfo ->
                viewModel.restoreFromLocalFile(fileInfo)
            },
            onDismiss = { showBackupDialog = false }
        )
    }

    if (showScannerSheet) {
        val isPickOnly = scannerTarget != ScannerTarget.WAREHOUSE
        BarcodeScannerSheet(
            inks = currentInksList,
            isPickCodeOnly = isPickOnly,
            onDismiss = { showScannerSheet = false },
            onCodePickedForForm = { code ->
                when (scannerTarget) {
                    ScannerTarget.FORM_SKU -> scannedCodeForForm = code
                    ScannerTarget.OPNAME -> scannedCodeForOpname = code
                    ScannerTarget.WAREHOUSE -> Unit
                }
                showScannerSheet = false
            },
            onLocateInk = { matched ->
                viewModel.setSearchQuery(matched.effectiveSku())
            },
            onScanStockIn = { ink, reason ->
                viewModel.adjustStock(ink, +1, reason)
            },
            onScanStockOut = { ink, reason ->
                viewModel.adjustStock(ink, -1, reason)
            },
            onScanDamaged = { ink, reason ->
                viewModel.recordDamagedStock(ink, 1, reason)
            }
        )
    }

    if (showOpnameSheet) {
        StockOpnameSheet(
            inks = currentInksList,
            isSubmitting = controls.isSubmitting,
            scannedBarcode = scannedCodeForOpname,
            onClearScannedBarcode = { scannedCodeForOpname = null },
            onOpenCameraScanner = {
                scannerTarget = ScannerTarget.OPNAME
                showScannerSheet = true
            },
            onDismiss = { showOpnameSheet = false },
            onConfirmOpname = { adjustments ->
                viewModel.applyStockOpnameBatch(
                    adjustments = adjustments,
                    onSuccess = { showOpnameSheet = false }
                )
            }
        )
    }

    if (showSyncSheet) {
        SheetSyncDialog(
            isSyncing = controls.isSyncingSheet,
            syncError = controls.syncError,
            onDismiss = { showSyncSheet = false },
            onClearError = viewModel::clearSyncError,
            onSyncGoogleSheet = { sheetId ->
                viewModel.syncFromGoogleSheet(
                    spreadsheetId = sheetId,
                    onSuccess = { showSyncSheet = false }
                )
            },
            onSyncAppsScriptUrl = { url ->
                viewModel.syncFromAppsScriptUrl(
                    scriptUrl = url,
                    onSuccess = { showSyncSheet = false }
                )
            },
            onImportPastedText = { rawText ->
                viewModel.importFromPastedText(
                    rawText = rawText,
                    onSuccess = { showSyncSheet = false }
                )
            }
        )
    }

    if (showCatalogSheet) {
        EpsonCatalogSheet(
            isSubmitting = controls.isSubmitting,
            isPickerMode = catalogOpenedFromForm,
            onDismiss = { showCatalogSheet = false },
            onSelectSingleInk = { _, selectedModel, spec ->
                val noteParts = buildList {
                    if (!spec.shadeLabel.isNullOrBlank()) add("Warna: ${spec.shadeLabel}")
                    if (spec.altCode.isNotBlank()) add("Kode ref: ${spec.altCode}")
                }
                catalogSelection = CatalogInkSelection(
                    selectionId = System.currentTimeMillis(),
                    brand = "Epson",
                    printerModel = selectedModel.take(80),
                    inkCode = spec.inkCode.take(50),
                    colorType = spec.colorType,
                    inkType = spec.inkType,
                    capacityMl = spec.capacityMl,
                    yieldPagesPerUnit = spec.yieldPagesPerUnit,
                    notes = noteParts.joinToString(" • ").take(300)
                )
                showCatalogSheet = false
                if (!catalogOpenedFromForm) {
                    editingInk = null
                    showFormSheet = true
                }
            },
            onImportFamilySet = { family, model, division, stock ->
                viewModel.importEpsonFamily(
                    family = family,
                    printerModel = model,
                    division = division,
                    stockBottles = stock,
                    onSuccess = { showCatalogSheet = false }
                )
            }
        )
    }

    if (showRestockSheet) {
        RestockPlannerSheet(
            inks = currentInksList,
            isSubmitting = controls.isSubmitting,
            onDismiss = { showRestockSheet = false },
            onCopyReport = { reportText ->
                copyTextToClipboard(context, "Daftar Pengadaan Tinta", reportText)
                viewModel.showMessage("Daftar pengadaan disalin ke papan klip.")
            },
            onShareReport = { reportText ->
                sharePlainText(context, "Daftar Pengadaan Tinta Printer - LIXIL", reportText)
            },
            onConfirmRestockBatch = { additions ->
                viewModel.receiveRestockBatch(
                    additions = additions,
                    onSuccess = { showRestockSheet = false }
                )
            }
        )
    }

    calibrateTankTarget?.let { targetInk ->
        TankLevelQuickDialog(
            ink = targetInk,
            coveragePercent = controls.coveragePercent,
            onDismiss = { calibrateTankTarget = null },
            onConfirmLevel = { newLevel ->
                viewModel.updateTankLevel(
                    ink = targetInk,
                    newLevelPercent = newLevel,
                    onSuccess = { calibrateTankTarget = null }
                )
            }
        )
    }

    damagedTarget?.let { targetInk ->
        DamagedInkDialog(
            ink = targetInk,
            onDismiss = { damagedTarget = null },
            onConfirmDamaged = { qty, reason ->
                viewModel.recordDamagedStock(
                    ink = targetInk,
                    damagedBottles = qty.toInt(),
                    reason = reason,
                    onSuccess = { damagedTarget = null }
                )
            }
        )
    }

    quickPrintTarget?.let { targetInk ->
        QuickPrintDialog(
            ink = targetInk,
            initialCoverage = controls.coveragePercent,
            onDismiss = { quickPrintTarget = null },
            onConfirmPrint = { pages, coverage ->
                viewModel.executePrintJob(
                    ink = targetInk,
                    pagesCount = pages,
                    coveragePercent = coverage,
                    onSuccess = { quickPrintTarget = null }
                )
            }
        )
    }

    if (showWarehouseSheet) {
        WarehouseTransferSheet(
            inks = currentInksList,
            warehouses = warehouses,
            transfers = stockTransfers,
            isAdmin = effectiveRole == UserRole.ADMIN,
            isSubmitting = controls.isSubmitting,
            onDismiss = { showWarehouseSheet = false },
            onSaveWarehouse = { existingId, name, code, addr, defaultLoc ->
                viewModel.saveWarehouse(existingId, name, code, addr, defaultLoc)
            },
            onDeleteWarehouse = viewModel::deleteWarehouse,
            onTransferStock = { source, toWh, qty, serials, notes ->
                viewModel.transferStockBetweenWarehouses(source, toWh, qty, serials, notes)
            }
        )
    }

    if (showLoanSheet) {
        LoanManagementSheet(
            inks = currentInksList,
            loans = itemLoans,
            isAdmin = effectiveRole == UserRole.ADMIN,
            isSubmitting = controls.isSubmitting,
            onDismiss = { showLoanSheet = false },
            onCreateLoan = { ink, borrower, div, qty, serials, dueMillis, notes ->
                viewModel.createItemLoan(ink, borrower, div, qty, serials, dueMillis, notes)
            },
            onReturnLoan = { loan -> viewModel.returnItemLoan(loan) },
            onDeleteLoan = viewModel::deleteItemLoan
        )
    }

    if (showBundleSheet) {
        BundleKittingSheet(
            inks = currentInksList,
            bundles = bundles,
            isAdmin = effectiveRole == UserRole.ADMIN,
            isSubmitting = controls.isSubmitting,
            onDismiss = { showBundleSheet = false },
            onSaveBundle = { existingId, name, sku, components, notes ->
                viewModel.saveProductBundle(existingId, name, sku, components, notes)
            },
            onDeleteBundle = viewModel::deleteProductBundle,
            onIssueBundle = { bundle, count ->
                viewModel.issueProductBundle(bundle, count)
            }
        )
    }

    if (showOcrSheet) {
        InvoiceOcrSheet(
            inks = currentInksList,
            isSubmitting = controls.isSubmitting,
            onDismiss = { showOcrSheet = false },
            onApplyRestockBatch = { additions ->
                viewModel.receiveRestockBatch(
                    additions = additions,
                    onSuccess = { showOcrSheet = false }
                )
            }
        )
    }

    if (showBadStockSheet) {
        BadStockAndReturnSheet(
            inks = currentInksList,
            suppliers = suppliers,
            records = badStockRecords,
            isAdmin = effectiveRole == UserRole.ADMIN,
            isSubmitting = controls.isSubmitting,
            onDismiss = { showBadStockSheet = false },
            onRecordQuarantine = { ink, qty, condition, supplier, reason ->
                viewModel.recordBadStockQuarantine(ink, qty, condition, supplier, reason)
            },
            onUpdateStatus = { record, nextStatus ->
                viewModel.updateBadStockStatus(record, nextStatus)
            },
            onDeleteRecord = viewModel::deleteBadStockRecord
        )
    }

    if (showRecycleBinSheet) {
        RecycleBinAndUndoSheet(
            lastUndoable = lastUndoableTransaction,
            recycleBinItems = recycleBinItems,
            isAdmin = effectiveRole == UserRole.ADMIN,
            isSubmitting = controls.isSubmitting,
            onDismiss = { showRecycleBinSheet = false },
            onUndoLastTransaction = { viewModel.undoLastStockTransaction() },
            onRestoreDeletedItem = viewModel::restoreDeletedInk,
            onPurgeDeletedItem = viewModel::purgeDeletedInk
        )
    }

    if (showAutomationSheet) {
        AutomationIntegrationSheet(
            inks = currentInksList,
            initialChannel = notifyChannel,
            initialWaPhone = whatsappPhone,
            initialBotToken = telegramBotToken,
            initialChatId = telegramChatId,
            initialNotifyLowStock = notifyOnLowStock,
            initialNotifyApproval = notifyOnApproval,
            initialWebhookEnabled = webhookEnabled,
            initialWebhookUrl = webhookUrl,
            initialWebhookSecret = webhookSecret,
            lastWebhookStatus = lastWebhookStatus,
            webhookLogs = webhookDeliveryLogs,
            isSubmitting = controls.isSubmitting,
            onDismiss = { showAutomationSheet = false },
            onSaveNotificationSettings = { ch, wa, token, chatId, low, approval ->
                settingsManager.updateNotificationSettings(ch, wa, token, chatId, low, approval)
                viewModel.showMessage("Pengaturan notifikasi otomatis disimpan.")
            },
            onSendTelegramLowStockNow = { viewModel.sendTelegramLowStockNow() },
            onSaveWebhookSettings = { enabled, url, secret ->
                settingsManager.updateWebhookSettings(enabled, url, secret)
                viewModel.showMessage("Konfigurasi API/Webhook disimpan.")
            },
            onTestWebhook = { viewModel.testWebhookConnection() }
        )
    }

    if (showShiftPinDialog) {
        ShiftPinDialog(
            activeShift = activeShiftOperator,
            shiftProfiles = shiftProfiles,
            isAccountAdmin = accountRole == UserRole.ADMIN,
            ownerDisplayName = userDisplayName?.takeIf { it.isNotBlank() } ?: userEmail ?: "Pemilik Akun",
            isSubmitting = controls.isSubmitting,
            onDismiss = { showShiftPinDialog = false },
            onSwitchByPin = { pin -> viewModel.switchShiftByPin(pin) },
            onResetToOwner = { viewModel.resetToGoogleOwnerShift() },
            onSaveProfile = { existingId, staffName, role, rawPin ->
                viewModel.saveShiftProfile(existingId, staffName, role, rawPin)
            },
            onDeleteProfile = viewModel::deleteShiftProfile
        )
    }

    if (showVoiceCommandDialog) {
        VoiceCommandDialog(
            inks = currentInksList,
            onDismiss = { showVoiceCommandDialog = false },
            onExecuteCommand = { parsed ->
                val summary = viewModel.applyVoiceCommand(parsed)
                viewModel.showMessage(summary)
                showVoiceCommandDialog = false
            }
        )
    }
}

private fun copyTextToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(ClipboardManager::class.java) ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
}

private fun sharePlainText(context: Context, subject: String, text: String) {
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, subject)
        putExtra(Intent.EXTRA_TEXT, text)
    }
    try {
        context.startActivity(Intent.createChooser(intent, subject))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, "Tidak ada aplikasi untuk membagikan teks.", Toast.LENGTH_SHORT).show()
    }
}
