package com.example.ui.screens

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.PauseCircleOutline
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.ai.FoodScanUiState
import com.example.data.local.entity.KasbonCustomerEntity
import com.example.data.local.entity.ProductEntity
import com.example.data.repository.CartItem
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.components.FoodVisionScannerDialog
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AmberWarningBg
import com.example.ui.theme.EmeraldProfit
import com.example.ui.theme.EmeraldProfitBg
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.RoseDanger
import com.example.ui.viewmodel.HeldCart
import com.example.util.Formatters
import com.example.util.PosConstants
import com.example.util.ProductPhotoThumbnail

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KasirScreen(
    products: List<ProductEntity>,
    cart: List<CartItem>,
    heldCarts: List<HeldCart>,
    todayTxCount: Int,
    todayOmzet: Long,
    cloudSyncEnabled: Boolean,
    isOwner: Boolean,
    kasbonCustomers: List<KasbonCustomerEntity>,
    searchQuery: String,
    selectedCategory: String,
    foodScanState: FoodScanUiState,
    onSearchChange: (String) -> Unit,
    onCategoryChange: (String) -> Unit,
    onAddProduct: (ProductEntity, Double) -> Unit,
    onScanBarcode: (String) -> Boolean,
    onAnalyzeFoodPhoto: (Bitmap) -> Unit,
    onResetFoodScan: () -> Unit,
    onUpdateQty: (String, Double) -> Unit,
    onChangeCartUnit: (String, String) -> Unit = { _, _ -> },
    onRemoveFromCart: (String) -> Unit,
    onClearCart: () -> Unit,
    onHoldCart: (String) -> Unit,
    onResumeHeldCart: (String) -> Unit,
    onDiscardHeldCart: (String) -> Unit,
    onOpenSettings: () -> Unit,
    onCheckout: (paymentMethod: String, paidAmount: Long, customerName: String, discountAmount: Long) -> Unit,
    favoriteProductIds: List<String> = emptyList()
) {
    val context = LocalContext.current
    var showScanner by remember { mutableStateOf(false) }
    var showFoodScanner by remember { mutableStateOf(false) }
    var showMobileCartSheet by remember { mutableStateOf(false) }
    var showHeldCartsDialog by remember { mutableStateOf(false) }
    var editingQtyItem by remember { mutableStateOf<CartItem?>(null) }

    val filteredProducts = remember(products, searchQuery, selectedCategory) {
        products.filter { p ->
            val matchCategory = selectedCategory == "Semua" || p.category == selectedCategory
            val q = searchQuery.trim()
            val matchQuery = q.isEmpty() ||
                p.name.contains(q, ignoreCase = true) ||
                p.barcode.contains(q, ignoreCase = true)
            matchCategory && matchQuery
        }
    }

    val cartQtyById = remember(cart) {
        cart.associate { it.product.id to it.quantity }
    }

    val totalAmount = cart.sumOf { it.subtotal }
    val totalSavings = cart.sumOf { it.wholesaleSavings }
    val totalItemCount = cart.size

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isTablet = maxWidth >= 780.dp

        if (isTablet) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                CatalogPane(
                    isTablet = true,
                    filteredProducts = filteredProducts,
                    cartQtyById = cartQtyById,
                    heldCartsCount = heldCarts.size,
                    todayTxCount = todayTxCount,
                    todayOmzet = todayOmzet,
                    cloudSyncEnabled = cloudSyncEnabled,
                    isOwner = isOwner,
                    searchQuery = searchQuery,
                    selectedCategory = selectedCategory,
                    onSearchChange = onSearchChange,
                    onCategoryChange = onCategoryChange,
                    onOpenScanner = { showScanner = true },
                    onOpenFoodScanner = {
                        onResetFoodScan()
                        showFoodScanner = true
                    },
                    onOpenHeldCarts = { showHeldCartsDialog = true },
                    onOpenSettings = onOpenSettings,
                    onAddProduct = onAddProduct,
                    onUpdateQty = onUpdateQty,
                    onChangeCartUnit = onChangeCartUnit,
                    favoriteProducts = products.filter { it.id in favoriteProductIds && it.stock > 0 },
                    modifier = Modifier
                        .weight(0.58f)
                        .fillMaxHeight()
                )
                CartAndCheckoutPane(
                    cart = cart,
                    kasbonCustomers = kasbonCustomers,
                    onEditQtyClick = { editingQtyItem = it },
                    onUpdateQty = onUpdateQty,
                    onChangeCartUnit = onChangeCartUnit,
                    onRemove = onRemoveFromCart,
                    onClearCart = onClearCart,
                    onHoldCart = { onHoldCart("") },
                    onCheckout = onCheckout,
                    modifier = Modifier
                        .weight(0.42f)
                        .fillMaxHeight()
                )
            }
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                CatalogPane(
                    isTablet = false,
                    filteredProducts = filteredProducts,
                    cartQtyById = cartQtyById,
                    heldCartsCount = heldCarts.size,
                    todayTxCount = todayTxCount,
                    todayOmzet = todayOmzet,
                    cloudSyncEnabled = cloudSyncEnabled,
                    isOwner = isOwner,
                    searchQuery = searchQuery,
                    selectedCategory = selectedCategory,
                    onSearchChange = onSearchChange,
                    onCategoryChange = onCategoryChange,
                    onOpenScanner = { showScanner = true },
                    onOpenFoodScanner = {
                        onResetFoodScan()
                        showFoodScanner = true
                    },
                    onOpenHeldCarts = { showHeldCartsDialog = true },
                    onOpenSettings = onOpenSettings,
                    onAddProduct = onAddProduct,
                    onUpdateQty = onUpdateQty,
                    onChangeCartUnit = onChangeCartUnit,
                    favoriteProducts = products.filter { it.id in favoriteProductIds && it.stock > 0 },
                    bottomExtraPadding = if (cart.isNotEmpty()) 94.dp else 16.dp,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                )

                if (cart.isNotEmpty()) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .clickable { showMobileCartSheet = true }
                            .testTag("mobile_cart_summary_bar"),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.primary,
                        shadowElevation = 8.dp
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.White.copy(alpha = 0.2f),
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.ShoppingCart,
                                            contentDescription = "Keranjang Belanja",
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = "$totalItemCount produk • Bayar",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (totalSavings > 0L) {
                                        Text(
                                            text = "Hemat grosir ${Formatters.formatRupiah(totalSavings)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.9f)
                                        )
                                    } else {
                                        Text(
                                            text = "Lihat rincian keranjang",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = Color.White.copy(alpha = 0.85f)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = Formatters.formatRupiah(totalAmount),
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }

    if (showMobileCartSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showMobileCartSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            CartAndCheckoutPane(
                cart = cart,
                kasbonCustomers = kasbonCustomers,
                onEditQtyClick = { editingQtyItem = it },
                onUpdateQty = onUpdateQty,
                    onChangeCartUnit = onChangeCartUnit,
                onRemove = onRemoveFromCart,
                onClearCart = {
                    onClearCart()
                    showMobileCartSheet = false
                },
                onHoldCart = {
                    onHoldCart("")
                    showMobileCartSheet = false
                },
                onCheckout = { method, paid, customer, discount ->
                    onCheckout(method, paid, customer, discount)
                    showMobileCartSheet = false
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 640.dp)
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            )
        }
    }

    if (showHeldCartsDialog) {
        HeldCartsDialog(
            heldCarts = heldCarts,
            onResume = { id ->
                onResumeHeldCart(id)
                showHeldCartsDialog = false
            },
            onDiscard = onDiscardHeldCart,
            onDismiss = { showHeldCartsDialog = false }
        )
    }

    if (showScanner) {
        BarcodeScannerDialog(
            title = "Scan Barcode ke Keranjang",
            onBarcodeScanned = { code ->
                val ok = onScanBarcode(code)
                if (ok) {
                    val prefs = context.getSharedPreferences("kasirx_ui", android.content.Context.MODE_PRIVATE)
                    if (prefs.getBoolean("scan_sound", true)) {
                        try { android.media.ToneGenerator(android.media.AudioManager.STREAM_MUSIC, 80).startTone(android.media.ToneGenerator.TONE_PROP_BEEP, 120) } catch (_: Exception) {}
                    }
                    if (prefs.getBoolean("scan_vibrate", true)) {
                        try {
                            val vib = context.getSystemService(android.os.Vibrator::class.java)
                            vib?.vibrate(android.os.VibrationEffect.createOneShot(60, android.os.VibrationEffect.DEFAULT_AMPLITUDE))
                        } catch (_: Exception) {}
                    }
                }
                showScanner = false
            },
            onSwitchToFoodScan = {
                showScanner = false
                onResetFoodScan()
                showFoodScanner = true
            },
            onDismiss = { showScanner = false }
        )
    }

    if (showFoodScanner) {
        FoodVisionScannerDialog(
            scanState = foodScanState,
            onAnalyzeBitmap = onAnalyzeFoodPhoto,
            onResetScan = onResetFoodScan,
            onAddMatchedProduct = { product, qty ->
                onAddProduct(product, qty)
                onResetFoodScan()
                showFoodScanner = false
            },
            onSearchKeywordInKasir = { keyword ->
                onSearchChange(keyword)
                onCategoryChange("Semua")
                onResetFoodScan()
                showFoodScanner = false
            },
            onSwitchToBarcode = {
                onResetFoodScan()
                showFoodScanner = false
                showScanner = true
            },
            onDismiss = {
                onResetFoodScan()
                showFoodScanner = false
            }
        )
    }

    editingQtyItem?.let { item ->
        DecimalQuantityDialog(
            item = item,
            onConfirm = { newQty ->
                onUpdateQty(item.product.id, newQty)
                editingQtyItem = null
            },
            onDismiss = { editingQtyItem = null }
        )
    }
}

@Composable
private fun CatalogPane(
    isTablet: Boolean,
    filteredProducts: List<ProductEntity>,
    cartQtyById: Map<String, Double>,
    heldCartsCount: Int,
    todayTxCount: Int,
    todayOmzet: Long,
    cloudSyncEnabled: Boolean,
    isOwner: Boolean,
    searchQuery: String,
    selectedCategory: String,
    onSearchChange: (String) -> Unit,
    onCategoryChange: (String) -> Unit,
    onOpenScanner: () -> Unit,
    onOpenFoodScanner: () -> Unit,
    onOpenHeldCarts: () -> Unit,
    onOpenSettings: () -> Unit,
    onAddProduct: (ProductEntity, Double) -> Unit,
    onUpdateQty: (String, Double) -> Unit,
    onChangeCartUnit: (String, String) -> Unit = { _, _ -> },
    favoriteProducts: List<ProductEntity> = emptyList(),
    bottomExtraPadding: androidx.compose.ui.unit.Dp = 12.dp,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Slim today shift summary + held orders & sync mode chip
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = "Hari ini: $todayTxCount trx",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "•",
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.5f)
                    )
                    Text(
                        text = Formatters.formatRupiah(todayOmzet),
                        style = MaterialTheme.typography.labelLarge,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (heldCartsCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = AmberWarningBg,
                            modifier = Modifier
                                .clickable { onOpenHeldCarts() }
                                .testTag("held_carts_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Default.PauseCircleOutline,
                                    contentDescription = "Antrian ditahan",
                                    tint = AmberWarning,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Antrian ($heldCartsCount)",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = AmberWarning
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (cloudSyncEnabled) EmeraldProfitBg else MaterialTheme.colorScheme.surface,
                        modifier = Modifier.clickable(enabled = isOwner) { onOpenSettings() }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = if (cloudSyncEnabled) Icons.Default.CloudDone else Icons.Default.CloudOff,
                                contentDescription = "Mode Penyimpanan",
                                tint = if (cloudSyncEnabled) EmeraldProfit else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = if (cloudSyncEnabled) "Cloud" else "Lokal",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (cloudSyncEnabled) EmeraldProfit else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Clean search bar & spacious scan buttons
        if (isTablet) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                SearchBarField(
                    searchQuery = searchQuery,
                    onSearchChange = onSearchChange,
                    modifier = Modifier.weight(1f)
                )
                FilledTonalButton(
                    onClick = onOpenScanner,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("pos_scan_barcode_button")
                ) {
                    Icon(Icons.Default.QrCodeScanner, contentDescription = "Scan Barcode", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Scan Barcode", maxLines = 1)
                }
                Button(
                    onClick = onOpenFoodScanner,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("pos_scan_food_button")
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = "Foto Tanpa Barcode", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Foto Makanan", maxLines = 1)
                }
            }
        } else {
            SearchBarField(
                searchQuery = searchQuery,
                onSearchChange = onSearchChange,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilledTonalButton(
                    onClick = onOpenScanner,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("pos_scan_barcode_button")
                ) {
                    Icon(Icons.Default.QrCodeScanner, contentDescription = "Scan Barcode", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Scan Barcode", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                }
                FilledTonalButton(
                    onClick = onOpenFoodScanner,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(44.dp)
                        .testTag("pos_scan_food_button")
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = "Foto Tanpa Barcode", modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Foto Produk", style = MaterialTheme.typography.labelLarge, maxLines = 1, softWrap = false)
                }
            }
        }

        if (favoriteProducts.isNotEmpty()) {
            Text("Terlaris", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
            Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                favoriteProducts.forEach { fav ->
                    FilterChip(selected = false, onClick = { onAddProduct(fav, 1.0) }, label = { Text(fav.name, maxLines = 1, softWrap = false) })
                }
            }
        }

        // Category pills
        val categories = remember { listOf("Semua") + PosConstants.CATEGORIES }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            categories.forEach { cat ->
                val selected = selectedCategory == cat
                FilterChip(
                    selected = selected,
                    onClick = { onCategoryChange(cat) },
                    label = {
                        Text(
                            text = cat,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    },
                    shape = RoundedCornerShape(20.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = Color.White
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = selected,
                        borderColor = MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier.testTag("category_chip_$cat")
                )
            }
        }

        if (filteredProducts.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(40.dp)
                    )
                    Text(
                        text = "Barang tidak ditemukan",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (searchQuery.isNotBlank() || selectedCategory != "Semua") {
                        TextButton(onClick = {
                            onSearchChange("")
                            onCategoryChange("Semua")
                        }) {
                            Text("Tampilkan Semua Barang")
                        }
                    }
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 158.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = bottomExtraPadding),
                modifier = Modifier.weight(1f)
            ) {
                items(filteredProducts, key = { it.id }) { product ->
                    val qtyInCart = cartQtyById[product.id] ?: 0.0
                    PosProductCard(
                        product = product,
                        qtyInCart = qtyInCart,
                        onAdd = { qty -> onAddProduct(product, qty) },
                        onUpdateQty = { nextQty -> onUpdateQty(product.id, nextQty) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchBarField(
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    OutlinedTextField(
        value = searchQuery,
        onValueChange = onSearchChange,
        placeholder = {
            Text(
                text = "Cari barang / barcode",
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Cari barang") },
        trailingIcon = {
            if (searchQuery.isNotEmpty()) {
                IconButton(onClick = { onSearchChange("") }) {
                    Icon(Icons.Default.Clear, contentDescription = "Bersihkan pencarian")
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedContainerColor = MaterialTheme.colorScheme.surface,
            unfocusedBorderColor = MaterialTheme.colorScheme.outline
        ),
        modifier = modifier.testTag("pos_search_input")
    )
}

@Composable
private fun PosProductCard(
    product: ProductEntity,
    qtyInCart: Double,
    onAdd: (Double) -> Unit,
    onUpdateQty: (Double) -> Unit
) {
    val outOfStock = product.stock <= 0.0
    val lowStock = !outOfStock && product.stock <= product.minStock
    val supportsHalf = product.unit in listOf("kg", "liter")
    val inCart = qtyInCart > 0.0
    val step = if (supportsHalf) 0.5 else 1.0

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = when {
                outOfStock -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                else -> MaterialTheme.colorScheme.surface
            }
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (inCart) 2.dp else 0.dp),
        border = BorderStroke(
            width = if (inCart) 1.5.dp else 1.dp,
            color = when {
                inCart -> MaterialTheme.colorScheme.primary
                outOfStock -> RoseDanger.copy(alpha = 0.35f)
                else -> MaterialTheme.colorScheme.outline
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !outOfStock) { onAdd(1.0) }
            .testTag("pos_product_card_${product.id}")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Tier 1: Minimal stock indicator & active cart badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(
                                when {
                                    outOfStock -> RoseDanger
                                    lowStock -> AmberWarning
                                    else -> EmeraldProfit
                                }
                            )
                    )
                    Text(
                        text = when {
                            outOfStock -> "Habis"
                            lowStock -> "Sisa ${Formatters.formatQty(product.stock)} ${product.unit}"
                            else -> "Stok ${Formatters.formatQty(product.stock)} ${product.unit}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (outOfStock || lowStock) FontWeight.Bold else FontWeight.Medium,
                        color = when {
                            outOfStock -> RoseDanger
                            lowStock -> AmberWarning
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (inCart) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primary
                    ) {
                        Text(
                            text = "${Formatters.formatQty(qtyInCart)}x",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                } else if (product.minWholesaleQty > 0.0 && product.wholesalePrice > 0L) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = EmeraldProfitBg
                    ) {
                        Text(
                            text = "Grosir",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldProfit,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            // Tier 2: Product title, optional thumbnail & price
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (product.photoPath.isNotBlank()) {
                    ProductPhotoThumbnail(
                        photoPath = product.photoPath,
                        contentDescription = "Foto ${product.name}",
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        minLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = Formatters.formatRupiah(product.sellPrice),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            softWrap = false,
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "/${product.unit}",
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            softWrap = false,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                    }
                }
            }

            // Tier 3: Calm quick add or inline cart stepper
            if (inCart) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(40.dp)
                            .fillMaxHeight()
                            .clickable { onUpdateQty(qtyInCart - step) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Remove,
                            contentDescription = "Kurangi",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Text(
                        text = "${Formatters.formatQty(qtyInCart)} ${product.unit}",
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        softWrap = false,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Box(
                        modifier = Modifier
                            .width(40.dp)
                            .fillMaxHeight()
                            .clickable { onUpdateQty(qtyInCart + step) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Add,
                            contentDescription = "Tambah",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (supportsHalf) {
                        OutlinedButton(
                            onClick = { onAdd(0.5) },
                            enabled = !outOfStock,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp),
                            modifier = Modifier
                                .weight(0.9f)
                                .height(44.dp)
                        ) {
                            Text("+0.5", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    FilledTonalButton(
                        onClick = { onAdd(1.0) },
                        enabled = !outOfStock,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier
                            .weight(1.1f)
                            .height(44.dp)
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = if (outOfStock) "Habis" else "Tambah",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CartAndCheckoutPane(
    cart: List<CartItem>,
    kasbonCustomers: List<KasbonCustomerEntity>,
    onEditQtyClick: (CartItem) -> Unit,
    onUpdateQty: (String, Double) -> Unit,
    onChangeCartUnit: (String, String) -> Unit = { _, _ -> },
    onRemove: (String) -> Unit,
    onClearCart: () -> Unit,
    onHoldCart: () -> Unit,
    onCheckout: (paymentMethod: String, paidAmount: Long, customerName: String, discountAmount: Long) -> Unit,
    modifier: Modifier = Modifier
) {
    var paymentMethod by remember { mutableStateOf("TUNAI") }
    var cashInputText by remember { mutableStateOf("") }
    var customerNameInput by remember { mutableStateOf("") }
    var discountMode by remember { mutableStateOf("PERSEN") }
    var discountText by remember { mutableStateOf("") }

    val subtotalAmount = cart.sumOf { it.subtotal }
    val discountAmount = run {
        val raw = discountText.filter { it.isDigit() }.toLongOrNull() ?: 0L
        val calc = if (discountMode == "PERSEN") subtotalAmount * raw.coerceIn(0L, 100L) / 100L else raw
        calc.coerceIn(0L, subtotalAmount)
    }
    val totalAmount = subtotalAmount - discountAmount
    val totalSavings = cart.sumOf { it.wholesaleSavings }
    val paidAmount = cashInputText.filter { it.isDigit() }.toLongOrNull() ?: 0L
    val changeAmount = (paidAmount - totalAmount).coerceAtLeast(0L)

    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Keranjang (${cart.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (cart.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        TextButton(
                            onClick = onHoldCart,
                            modifier = Modifier.testTag("hold_cart_button")
                        ) {
                            Icon(
                                Icons.Default.PauseCircleOutline,
                                contentDescription = "Tahan pesanan",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Tahan")
                        }
                        TextButton(onClick = onClearCart) {
                            Text("Hapus", color = RoseDanger)
                        }
                    }
                }
            }

            if (cart.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 180.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.ShoppingCart,
                            contentDescription = "Keranjang kosong",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "Pilih barang untuk memulai transaksi",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 430.dp)
                        .padding(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(cart, key = { it.product.id }) { item ->
                        CartItemRow(
                            item = item,
                            onEditQtyClick = { onEditQtyClick(item) },
                            onIncrement = {
                                val step = if (item.product.unit in listOf("kg", "liter")) 0.5 else 1.0
                                onUpdateQty(item.product.id, item.quantity + step)
                            },
                            onDecrement = {
                                val step = if (item.product.unit in listOf("kg", "liter")) 0.5 else 1.0
                                onUpdateQty(item.product.id, item.quantity - step)
                            },
                            onRemove = { onRemove(item.product.id) },
                            onChangeUnit = { unit -> onChangeCartUnit(item.product.id, unit) }
                        )
                    }
                }
                }

                HorizontalDivider()

                if (totalSavings > 0L) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = EmeraldProfitBg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.LocalOffer,
                                    contentDescription = "Hemat Grosir",
                                    tint = EmeraldProfit,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    "Hemat Harga Grosir",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = EmeraldProfit,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Text(
                                "-${Formatters.formatRupiah(totalSavings)}",
                                style = MaterialTheme.typography.labelLarge,
                                fontFamily = JetBrainsMono,
                                color = EmeraldProfit,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Subtotal", style = MaterialTheme.typography.bodyMedium)
                    Text(Formatters.formatRupiah(subtotalAmount), fontFamily = JetBrainsMono, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Diskon", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    FilterChip(selected = discountMode == "PERSEN", onClick = { discountMode = "PERSEN"; discountText = "" }, label = { Text("%", maxLines = 1, softWrap = false) })
                    FilterChip(selected = discountMode == "NOMINAL", onClick = { discountMode = "NOMINAL"; discountText = "" }, label = { Text("Rp", maxLines = 1, softWrap = false) })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = discountText,
                        onValueChange = { discountText = it.filter { ch -> ch.isDigit() } },
                        label = { Text(if (discountMode == "PERSEN") "Diskon (%)" else "Diskon (Rp)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    if (discountMode == "PERSEN") {
                        listOf(5L, 10L, 20L).forEach { pct ->
                            FilterChip(selected = discountText == pct.toString(), onClick = { discountText = pct.toString() }, label = { Text("$pct%", maxLines = 1, softWrap = false) })
                        }
                    }
                }
                if (discountAmount > 0L) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Potongan", style = MaterialTheme.typography.bodyLarge, color = EmeraldProfit)
                        Text("-" + Formatters.formatRupiah(discountAmount), fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold, color = EmeraldProfit, maxLines = 1, softWrap = false)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Total Tagihan", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    Text(
                        text = Formatters.formatRupiah(totalAmount),
                        style = MaterialTheme.typography.titleLarge,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("TUNAI" to "Tunai", "QRIS" to "QRIS", "KASBON" to "Kasbon").forEach { (code, label) ->
                        FilterChip(
                            selected = paymentMethod == code,
                            onClick = { paymentMethod = code },
                            label = { Text(label, fontWeight = FontWeight.SemiBold) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("payment_method_$code")
                        )
                    }
                }

                when (paymentMethod) {
                    "TUNAI" -> {
                        OutlinedTextField(
                            value = cashInputText.toLongOrNull()?.let { Formatters.formatNumber(it) } ?: cashInputText,
                            onValueChange = { raw -> cashInputText = raw.filter { it.isDigit() } },
                            label = { Text("Uang Diterima (Rp)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cash_received_input")
                        )
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedButton(
                                onClick = { cashInputText = totalAmount.toString() },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier.height(40.dp)
                            ) {
                                Text("Uang Pas", style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                            }
                            listOf(10000L, 20000L, 50000L, 100000L).forEach { nominal ->
                                OutlinedButton(
                                    onClick = { cashInputText = nominal.toString() },
                                    contentPadding = PaddingValues(horizontal = 10.dp),
                                    modifier = Modifier.height(44.dp)
                                ) {
                                    Text(Formatters.formatRupiah(nominal), style = MaterialTheme.typography.labelMedium, maxLines = 1, softWrap = false)
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Kembalian", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                            Text(
                                text = if (paidAmount >= totalAmount) Formatters.formatRupiah(changeAmount) else "Kurang ${Formatters.formatRupiah(totalAmount - paidAmount)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                                color = if (paidAmount >= totalAmount) EmeraldProfit else RoseDanger
                            )
                        }
                    }

                    "KASBON" -> {
                        OutlinedTextField(
                            value = customerNameInput,
                            onValueChange = { customerNameInput = it },
                            label = { Text("Nama Pelanggan Kasbon (Wajib)") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("kasbon_customer_name_input")
                        )
                        if (kasbonCustomers.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                kasbonCustomers.take(8).forEach { c ->
                                    FilterChip(
                                        selected = customerNameInput.equals(c.name, ignoreCase = true),
                                        onClick = { customerNameInput = c.name },
                                        label = { Text(c.name) }
                                    )
                                }
                            }
                        }
                    }
                }

                val canPay = when (paymentMethod) {
                    "TUNAI" -> paidAmount >= totalAmount
                    "KASBON" -> customerNameInput.isNotBlank()
                    else -> true
                }

                Button(
                    onClick = {
                        onCheckout(
                            paymentMethod,
                            if (paymentMethod == "TUNAI") paidAmount else totalAmount,
                            customerNameInput,
                            discountAmount
                        )
                        cashInputText = ""
                        customerNameInput = ""
                        discountText = ""
                    },
                    enabled = canPay,
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 56.dp)
                        .testTag("checkout_pay_button")
                ) {
                    Icon(Icons.Default.Payments, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Bayar & Cetak Struk",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun HeldCartsDialog(
    heldCarts: List<HeldCart>,
    onResume: (String) -> Unit,
    onDiscard: (String) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Pesanan Ditahan (${heldCarts.size})") },
        text = {
            if (heldCarts.isEmpty()) {
                Text("Tidak ada pesanan yang ditahan.")
            } else {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.heightIn(max = 360.dp)
                ) {
                    heldCarts.forEach { held ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(held.label, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "${held.items.size} barang • ${Formatters.formatRupiah(held.totalAmount)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontFamily = JetBrainsMono,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    IconButton(onClick = { onDiscard(held.id) }) {
                                        Icon(
                                            Icons.Default.DeleteOutline,
                                            contentDescription = "Hapus antrian",
                                            tint = RoseDanger
                                        )
                                    }
                                    FilledTonalButton(onClick = { onResume(held.id) }) {
                                        Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Lanjut")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Tutup") }
        }
    )
}

@Composable
private fun CartItemRow(
    item: CartItem,
    onEditQtyClick: () -> Unit,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    onRemove: () -> Unit,
    onChangeUnit: (String) -> Unit = {}
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = item.product.name,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (item.isWholesaleApplied) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = EmeraldProfitBg
                            ) {
                                Text(
                                    text = "Harga Grosir",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = EmeraldProfit,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "${Formatters.formatQty(item.quantity)} ${item.orderUnit} × ${Formatters.formatRupiah(item.effectiveUnitPrice)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMono,
                            color = if (item.isWholesaleApplied) EmeraldProfit else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (item.isWholesaleApplied) FontWeight.Bold else FontWeight.Normal
                        )
                        if (item.isWholesaleApplied && item.product.sellPrice > item.effectiveUnitPrice) {
                            Text(
                                text = Formatters.formatRupiah(item.product.sellPrice),
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMono,
                                textDecoration = TextDecoration.LineThrough,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                IconButton(onClick = onRemove, modifier = Modifier.size(36.dp)) {
                    Icon(
                        Icons.Default.DeleteOutline,
                        contentDescription = "Hapus item",
                        tint = RoseDanger
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .size(40.dp)
                            .clickable { onDecrement() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Remove, contentDescription = "Kurangi", modifier = Modifier.size(18.dp))
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .height(36.dp)
                            .clickable { onEditQtyClick() }
                    ) {
                        Text(
                            text = "${Formatters.formatQty(item.quantity)} ${item.orderUnit}",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(40.dp)
                            .clickable { onIncrement() }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.Default.Add, contentDescription = "Tambah", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                Text(
                    text = Formatters.formatRupiah(item.subtotal),
                    style = MaterialTheme.typography.labelLarge,
                    fontFamily = JetBrainsMono,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PosConstants.UNITS.forEach { u ->
                    FilterChip(
                        selected = item.orderUnit.equals(u, ignoreCase = true),
                        onClick = { onChangeUnit(u) },
                        label = { Text(u, maxLines = 1, softWrap = false) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DecimalQuantityDialog(
    item: CartItem,
    onConfirm: (Double) -> Unit,
    onDismiss: () -> Unit
) {
    var qtyText by remember { mutableStateOf(item.quantity.toString().removeSuffix(".0")) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ubah Jumlah (${item.product.unit})") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(item.product.name, fontWeight = FontWeight.Bold)
                Text(
                    text = "Stok tersedia: ${Formatters.formatQty(item.product.stock)} ${item.product.unit}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (item.product.minWholesaleQty > 0.0 && item.product.wholesalePrice > 0L) {
                    Text(
                        text = "Beli ≥ ${Formatters.formatQty(item.product.minWholesaleQty)} ${item.product.unit} otomatis Harga Grosir (${Formatters.formatRupiah(item.product.wholesalePrice)})",
                        style = MaterialTheme.typography.labelMedium,
                        color = EmeraldProfit
                    )
                }
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { raw -> qtyText = raw.replace(',', '.') },
                    label = { Text("Jumlah (contoh: 0.5, 1.5, 10)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = qtyText.toDoubleOrNull() ?: 0.0
                    onConfirm(parsed)
                }
            ) {
                Text("Simpan")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
