package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.CreditScore
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ai.configureAppCheck
import com.example.data.cloud.ConflictResolutionPolicy
import com.example.data.cloud.GoogleAuthHelper
import com.example.ui.components.ConflictResolutionDialog
import com.example.ui.components.GoogleSignInDialog
import com.example.ui.components.ReceiptDialog
import com.example.ui.screens.CatatanScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.KasbonScreen
import com.example.ui.screens.KasirScreen
import com.example.ui.screens.LaporanScreen
import com.example.ui.screens.PengaturanScreen
import com.example.ui.screens.PengeluaranScreen
import com.example.ui.screens.ProdukStokScreen
import com.example.ui.screens.RiwayatScreen
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AmberWarningBg
import com.example.ui.theme.KasirSembakoTheme
import com.example.ui.theme.RoseDanger
import com.example.ui.viewmodel.PosViewModel
import com.example.util.Formatters

enum class PosDestination(
    val title: String,
    val shortLabel: String,
    val icon: ImageVector,
    val ownerOnly: Boolean = false
) {
    DASHBOARD("KASIR X", "Dashboard", Icons.Default.Dashboard, false),
    KASIR("KASIR X", "Kasir", Icons.Default.PointOfSale, false),
    CATATAN("Catatan & Pengingat", "Catatan", Icons.Default.EditNote, false),
    PRODUK("Produk & Stok", "Produk", Icons.Default.Inventory2, true),
    KASBON("Buku Kasbon", "Kasbon", Icons.Default.CreditScore, false),
    PENGELUARAN("Pengeluaran Toko", "Biaya", Icons.Default.ReceiptLong, false),
    LAPORAN("Laporan Keuangan", "Laporan", Icons.Default.Assessment, true),
    RIWAYAT("Transaksi & Log", "Transaksi", Icons.Default.History, false),
    PENGATURAN("Pengaturan Toko", "Pengaturan", Icons.Default.Settings, true)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            val prefs = remember { getSharedPreferences("kasirx_ui", MODE_PRIVATE) }
            var themeMode by remember { mutableStateOf(prefs.getString("theme_mode", "SISTEM") ?: "SISTEM") }
            KasirSembakoTheme(themeMode = themeMode) {
                KasirSembakoApp(themeMode = themeMode, onThemeModeChange = {
                    themeMode = it
                    prefs.edit().putString("theme_mode", it).apply()
                })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KasirSembakoApp(themeMode: String = "SISTEM", onThemeModeChange: (String) -> Unit = {}) {
    val context = LocalContext.current
    val viewModel: PosViewModel = viewModel(factory = PosViewModel.factory(context))

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val products by viewModel.products.collectAsStateWithLifecycle()
    val allProducts by viewModel.allProducts.collectAsStateWithLifecycle()
    val employees by viewModel.employees.collectAsStateWithLifecycle()
    val transactions by viewModel.transactions.collectAsStateWithLifecycle()
    val transactionItems by viewModel.transactionItems.collectAsStateWithLifecycle()
    val kasbonCustomers by viewModel.kasbonCustomers.collectAsStateWithLifecycle()
    val kasbonPayments by viewModel.kasbonPayments.collectAsStateWithLifecycle()
    val stockMovements by viewModel.stockMovements.collectAsStateWithLifecycle()
    val expenses by viewModel.expenses.collectAsStateWithLifecycle()
    val activityLogs by viewModel.activityLogs.collectAsStateWithLifecycle()
    val orderNotes by viewModel.orderNotes.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val firebaseUser by viewModel.firebaseUser.collectAsStateWithLifecycle()
    val foodScanState by viewModel.foodScanState.collectAsStateWithLifecycle()
    val newProductPhotoState by viewModel.newProductPhotoState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var currentDest by remember { mutableStateOf(PosDestination.DASHBOARD) }
    var produkSection by remember { mutableStateOf<String?>(null) }
    var showConflictDialog by remember { mutableStateOf(false) }
    var showAlertsDialog by remember { mutableStateOf(false) }
    var showProfileDialog by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.currentUser?.id) {
        currentDest = PosDestination.DASHBOARD
    }

    // Silent auto sign-in ONLY when user previously enabled Cloud Mode
    LaunchedEffect(uiState.isInitialized, settings.cloudSyncEnabled) {
        if (uiState.isInitialized && settings.cloudSyncEnabled && firebaseUser == null) {
            val cm = CredentialManager.create(context)
            GoogleAuthHelper.attemptAutoSignIn(
                context = context,
                credentialManager = cm,
                onAuthSuccess = { viewModel.syncNow(silent = true) },
                onUnauthenticated = {},
                scope = this
            )
        }
    }

    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    LaunchedEffect(uiState.pendingConflicts) {
        if (uiState.pendingConflicts.isNotEmpty()) {
            showConflictDialog = true
        }
    }

    if (!uiState.isInitialized) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    // Tanpa PIN: langsung masuk sebagai Owner (sesi dibuat otomatis di ViewModel).
    val currentUser = uiState.currentUser ?: run {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val isOwner = currentUser.role == "OWNER"
    if (currentDest.ownerOnly && !isOwner) {
        currentDest = PosDestination.DASHBOARD
    }

    if (currentDest != PosDestination.DASHBOARD) {
        BackHandler { currentDest = PosDestination.DASHBOARD }
    }

    val top5Products = remember(transactionItems, uiState.reportPeriod) {
        viewModel.computeTop5Products(uiState.reportPeriod)
    }

    val todayStartMillis = remember(transactions.size, currentDest) { Formatters.startOfTodayMillis() }
    val yesterdayStartMillis = remember(todayStartMillis) { todayStartMillis - 86_400_000L }
    val todayTransactions = remember(transactions, todayStartMillis) {
        transactions.filter { it.timestampMillis >= todayStartMillis }
    }
    val todayTxCount = todayTransactions.size
    val todayOmzet = remember(todayTransactions) {
        todayTransactions.sumOf { it.totalAmount }
    }
    val yesterdayOmzet = remember(transactions, todayStartMillis, yesterdayStartMillis) {
        transactions.filter { it.timestampMillis in yesterdayStartMillis until todayStartMillis }
            .sumOf { it.totalAmount }
    }
    val totalUnpaidKasbon = remember(kasbonCustomers) {
        kasbonCustomers.sumOf { it.totalDebt }
    }
    val lowStockProducts = remember(allProducts) {
        allProducts.filter { it.active && it.stock <= it.minStock }
    }
    val activeNotes = remember(orderNotes) {
        orderNotes.filter { !it.isDone }
    }

    // 5 bottom tabs modeled cleanly after Area Kasir (Dashboard, Transaksi, elevated Kasir center, Produk/Kasbon, Pengaturan/Biaya)
    val phoneNavItems = remember(isOwner) {
        if (isOwner) {
            listOf(
                PosDestination.DASHBOARD,
                PosDestination.RIWAYAT,
                PosDestination.KASIR,
                PosDestination.PRODUK,
                PosDestination.PENGATURAN
            )
        } else {
            listOf(
                PosDestination.DASHBOARD,
                PosDestination.RIWAYAT,
                PosDestination.KASIR,
                PosDestination.KASBON,
                PosDestination.PENGELUARAN
            )
        }
    }

    val railItems = remember(isOwner) {
        PosDestination.entries.filter { isOwner || !it.ownerOnly }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 780.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.navigationBars,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .clickable { currentDest = PosDestination.DASHBOARD },
                                contentAlignment = Alignment.Center
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.kasir_x_logo),
                                    contentDescription = "Beranda KASIR X",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Column {
                                Text(
                                    text = currentDest.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${settings.storeName} • ${currentUser.name}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { showAlertsDialog = true },
                            modifier = Modifier.testTag("topbar_alerts_button")
                        ) {
                            Box {
                                Icon(
                                    imageVector = Icons.Default.Notifications,
                                    contentDescription = "Notifikasi Stok dan Catatan",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (lowStockProducts.isNotEmpty() || activeNotes.isNotEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(RoseDanger)
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = { showProfileDialog = true },
                            modifier = Modifier
                                .padding(end = 4.dp)
                                .testTag("topbar_profile_button")
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = currentUser.name.firstOrNull()?.uppercase() ?: "K",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    AreaKasirBottomBar(
                        items = phoneNavItems,
                        currentDest = currentDest,
                        onSelect = { if (it == PosDestination.PRODUK) produkSection = null; currentDest = it }
                    )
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
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Spacer(modifier = Modifier.size(8.dp))
                            railItems.forEach { dest ->
                                NavigationRailItem(
                                    selected = currentDest == dest,
                                    onClick = { if (dest == PosDestination.PRODUK) produkSection = null; currentDest = dest },
                                    icon = { Icon(dest.icon, contentDescription = dest.title) },
                                    label = { Text(dest.shortLabel) },
                                    modifier = Modifier.testTag("rail_${dest.name.lowercase()}")
                                )
                            }
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    when (currentDest) {
                        PosDestination.DASHBOARD -> DashboardScreen(
                            currentUser = currentUser,
                            settings = settings,
                            products = products,
                            todayTxCount = todayTxCount,
                            todayOmzet = todayOmzet,
                            yesterdayOmzet = yesterdayOmzet,
                            activeNotesCount = activeNotes.size,
                            latestActiveNote = activeNotes.firstOrNull(),
                            onNavigate = { currentDest = it }
                        )

                        PosDestination.CATATAN -> CatatanScreen(
                            notes = orderNotes,
                            onSaveNote = viewModel::saveOrderNote,
                            onToggleDone = viewModel::toggleOrderNoteDone,
                            onDeleteNote = viewModel::deleteOrderNote
                        )

                        PosDestination.KASIR -> KasirScreen(
                            products = products,
                            cart = uiState.cart,
                            heldCarts = uiState.heldCarts,
                            todayTxCount = todayTxCount,
                            todayOmzet = todayOmzet,
                            cloudSyncEnabled = settings.cloudSyncEnabled,
                            isOwner = isOwner,
                            kasbonCustomers = kasbonCustomers,
                            searchQuery = uiState.searchQuery,
                            selectedCategory = uiState.selectedCategory,
                            foodScanState = foodScanState,
                            onSearchChange = viewModel::setSearchQuery,
                            onCategoryChange = viewModel::setSelectedCategory,
                            onAddProduct = viewModel::addProductToCart,
                            onScanBarcode = viewModel::addProductByBarcode,
                            onAnalyzeFoodPhoto = viewModel::analyzeFoodPhoto,
                            onResetFoodScan = viewModel::resetFoodScanState,
                            onUpdateQty = viewModel::updateCartQuantity,
                            onChangeCartUnit = viewModel::changeCartUnit,
                            onRemoveFromCart = viewModel::removeFromCart,
                            onClearCart = viewModel::clearCart,
                            onHoldCart = viewModel::holdCurrentCart,
                            onResumeHeldCart = viewModel::resumeHeldCart,
                            onDiscardHeldCart = viewModel::discardHeldCart,
                            onOpenSettings = { currentDest = PosDestination.PENGATURAN },
                            onCheckout = viewModel::checkout,
                            favoriteProductIds = transactionItems.groupBy { it.productId }
                                .entries.sortedByDescending { e -> e.value.sumOf { it.quantity } }
                                .take(8).map { it.key }
                        )

                        PosDestination.PRODUK -> ProdukStokScreen(
                            products = allProducts,
                            stockMovements = stockMovements,
                            newProductPhotoState = newProductPhotoState,
                            onAnalyzeProductPhoto = viewModel::analyzeNewProductPhoto,
                            onResetProductPhotoState = viewModel::resetNewProductPhotoState,
                            onSaveProduct = viewModel::saveProduct,
                            onDeleteProduct = viewModel::deleteProduct,
                            onRestockProduct = viewModel::restockProduct,
                            onImportProducts = viewModel::importProducts,
                            section = produkSection,
                            onBackToProducts = { produkSection = null }
                        )

                        PosDestination.KASBON -> KasbonScreen(
                            customers = kasbonCustomers,
                            payments = kasbonPayments,
                            transactions = transactions,
                            onPayKasbon = viewModel::payKasbon,
                            onAddCustomer = viewModel::addKasbonCustomer
                        )

                        PosDestination.PENGELUARAN -> PengeluaranScreen(
                            expenses = expenses,
                            isOwner = isOwner,
                            onAddExpense = viewModel::addExpense,
                            onDeleteExpense = viewModel::deleteExpense
                        )

                        PosDestination.LAPORAN -> LaporanScreen(
                            period = uiState.reportPeriod,
                            periodStartMillis = viewModel.periodStartMillis(uiState.reportPeriod),
                            transactions = transactions,
                            expenses = expenses,
                            kasbonCustomers = kasbonCustomers,
                            kasbonPayments = kasbonPayments,
                            top5Products = top5Products,
                            onSelectPeriod = viewModel::setReportPeriod,
                            onBuildCsv = viewModel::buildFinancialCsv,
                            onNotify = viewModel::showMessage
                        )

                        PosDestination.RIWAYAT -> RiwayatScreen(
                            isOwner = isOwner,
                            transactions = transactions,
                            activityLogs = activityLogs,
                            onOpenReceipt = viewModel::openReceiptForTransaction
                        )

                        PosDestination.PENGATURAN -> PengaturanScreen(
                            settings = settings,
                            employees = employees,
                            firebaseUser = firebaseUser,
                            isSyncing = uiState.isSyncing,
                            syncStatusMessage = uiState.syncStatusMessage,
                            pendingConflictCount = uiState.pendingConflicts.size,
                            onToggleCloudMode = viewModel::setCloudSyncMode,
                            onSelectConflictPolicy = viewModel::setConflictStrategy,
                            onSyncNow = { viewModel.syncNow(silent = false) },
                            onOpenConflictDialog = { showConflictDialog = true },
                            onOpenGoogleSignIn = { viewModel.setCloudSyncMode(true) },
                            onUpdateStoreInfo = viewModel::updateStoreInfo,
                            onSaveEmployee = viewModel::saveEmployee,
                            onExportJson = viewModel::exportBackupJson,
                            onImportJson = viewModel::importBackupJson,
                            onNotify = viewModel::showMessage,
                            themeMode = themeMode,
                            onThemeModeChange = onThemeModeChange,
                            onOpenRiwayatTransaksi = { currentDest = PosDestination.RIWAYAT },
                            onOpenProdukSection = { produkSection = it; currentDest = PosDestination.PRODUK }
                        )
                    }
                }
            }
        }
    }

    uiState.activeReceipt?.let { receipt ->
        ReceiptDialog(
            store = settings,
            receipt = receipt,
            onNotify = viewModel::showMessage,
            onDismiss = viewModel::closeReceipt
        )
    }

    if (uiState.showGoogleSignInPrompt) {
        GoogleSignInDialog(
            onSuccess = {
                viewModel.dismissGoogleSignInPrompt()
                viewModel.syncNow(silent = false)
            },
            onError = { err ->
                viewModel.showMessage(err)
            },
            onDismiss = {
                viewModel.dismissGoogleSignInPrompt()
                viewModel.setCloudSyncMode(false)
            }
        )
    }

    if (showConflictDialog && uiState.pendingConflicts.isNotEmpty()) {
        ConflictResolutionDialog(
            conflicts = uiState.pendingConflicts,
            onResolve = viewModel::resolveConflict,
            onResolveAllNewest = {
                viewModel.resolveAllConflictsWithNewest()
                showConflictDialog = false
            },
            onDismiss = { showConflictDialog = false }
        )
    }

    if (showAlertsDialog) {
        AlertDialog(
            onDismissRequest = { showAlertsDialog = false },
            title = { Text("Info & Peringatan Toko") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (lowStockProducts.isEmpty()) {
                        Text("Semua stok produk sembako saat ini dalam kondisi aman.")
                    } else {
                        Text(
                            text = "${lowStockProducts.size} produk memiliki stok menipis atau habis:",
                            fontWeight = FontWeight.SemiBold,
                            color = AmberWarning
                        )
                        lowStockProducts.take(5).forEach { prod ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = AmberWarningBg,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = prod.name,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = if (prod.stock <= 0.0) "Habis" else "${Formatters.formatQty(prod.stock)} ${prod.unit}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = if (prod.stock <= 0.0) RoseDanger else AmberWarning
                                    )
                                }
                            }
                        }
                    }
                    if (activeNotes.isNotEmpty()) {
                        HorizontalDivider()
                        Text(
                            text = "${activeNotes.size} Pengingat Order Aktif:",
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        activeNotes.take(3).forEach { note ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        showAlertsDialog = false
                                        currentDest = PosDestination.CATATAN
                                    }
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = note.title,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = listOfNotNull(
                                                note.category,
                                                note.scheduleTime.takeIf { it.isNotBlank() }
                                            ).joinToString(" • "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                    if (totalUnpaidKasbon > 0L) {
                        HorizontalDivider()
                        Text(
                            text = "Total Kasbon Belum Lunas: ${Formatters.formatRupiah(totalUnpaidKasbon)}",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            },
            confirmButton = {
                if (activeNotes.isNotEmpty()) {
                    Button(
                        onClick = {
                            showAlertsDialog = false
                            currentDest = PosDestination.CATATAN
                        }
                    ) {
                        Text("Buka Catatan")
                    }
                } else if (isOwner && lowStockProducts.isNotEmpty()) {
                    Button(
                        onClick = {
                            showAlertsDialog = false
                            currentDest = PosDestination.PRODUK
                        }
                    ) {
                        Text("Kelola Stok")
                    }
                } else {
                    TextButton(onClick = { showAlertsDialog = false }) { Text("Tutup") }
                }
            },
            dismissButton = {
                if (activeNotes.isNotEmpty() || (isOwner && lowStockProducts.isNotEmpty())) {
                    TextButton(onClick = { showAlertsDialog = false }) { Text("Tutup") }
                }
            }
        )
    }

    if (showProfileDialog) {
        AlertDialog(
            onDismissRequest = { showProfileDialog = false },
            title = { Text("Profil Sesi Aktif") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = currentUser.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Peran: ${if (isOwner) "Owner / Admin" else "Kasir"}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "Toko: ${settings.storeName}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = "Mode Data: ${if (settings.cloudSyncEnabled) "Cloud (Firestore + Lokal)" else "Offline Lokal"}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (isOwner) {
                        Spacer(modifier = Modifier.height(4.dp))
                        OutlinedButton(
                            onClick = {
                                showProfileDialog = false
                                currentDest = PosDestination.PENGATURAN
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Buka Pengaturan Toko")
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = { showProfileDialog = false }) {
                    Text("Tutup")
                }
            },
        )
    }
}

@Composable
private fun AreaKasirBottomBar(
    items: List<PosDestination>,
    currentDest: PosDestination,
    onSelect: (PosDestination) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
    ) {
        // White bottom bar background sitting 8dp below top so center Kasir button floats cleanly without clipping
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 10.dp,
            tonalElevation = 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .height(66.dp)
                .align(Alignment.BottomCenter)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                    modifier = Modifier.align(Alignment.TopCenter)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(74.dp)
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom
        ) {
            items.forEach { dest ->
                val selected = currentDest == dest
                val isCenterKasir = dest == PosDestination.KASIR

                if (isCenterKasir) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Top,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onSelect(dest) }
                            .padding(top = 2.dp, bottom = 6.dp)
                            .testTag("nav_${dest.name.lowercase()}")
                    ) {
                        Surface(
                            shape = RoundedCornerShape(15.dp),
                            color = MaterialTheme.colorScheme.primary,
                            shadowElevation = 6.dp,
                            modifier = Modifier.size(46.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = dest.icon,
                                    contentDescription = dest.title,
                                    tint = Color.White,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = dest.shortLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                letterSpacing = (-0.2).sp
                            ),
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(66.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelect(dest) }
                            .testTag("nav_${dest.name.lowercase()}")
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                            modifier = Modifier.size(width = 42.dp, height = 28.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = dest.icon,
                                    contentDescription = dest.title,
                                    tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = dest.shortLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                letterSpacing = (-0.2).sp
                            ),
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
