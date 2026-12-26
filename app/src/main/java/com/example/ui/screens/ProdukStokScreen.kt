package com.example.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FileUpload
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.ai.NewProductPhotoState
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.StockMovementEntity
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.components.ProductPhotoCaptureDialog
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AmberWarningBg
import com.example.ui.theme.EmeraldProfit
import com.example.ui.theme.EmeraldProfitBg
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.RoseDanger
import com.example.ui.theme.RoseDangerBg
import com.example.util.Formatters
import com.example.util.ImportedProductRow
import com.example.util.PosConstants
import com.example.util.ProductImportParser
import com.example.util.ProductImportResult
import com.example.util.ProductPhotoStorage
import com.example.util.ProductPhotoThumbnail
import kotlinx.coroutines.launch

@Composable
fun ProdukStokScreen(
    products: List<ProductEntity>,
    stockMovements: List<StockMovementEntity>,
    newProductPhotoState: NewProductPhotoState,
    onAnalyzeProductPhoto: (Bitmap) -> Unit,
    onResetProductPhotoState: () -> Unit,
    onSaveProduct: (
        existingId: String?,
        name: String,
        barcode: String,
        category: String,
        unit: String,
        costPrice: Long,
        sellPrice: Long,
        minWholesaleQty: Double,
        wholesalePrice: Long,
        stock: Double,
        minStock: Double,
        photoPath: String,
        packUnit: String,
        packQty: Double,
        packPrice: Long
    ) -> Unit,
    onDeleteProduct: (ProductEntity) -> Unit,
    onRestockProduct: (ProductEntity, Double, Long, String, String) -> Unit,
    onImportProducts: (List<ImportedProductRow>, Boolean) -> Unit = { _, _ -> },
    section: String? = null,
    onBackToProducts: () -> Unit = {}
) {
    val activeTab = when (section) { "KULAKAN" -> 1; "IMPORT" -> 2; "HARGA" -> 3; "RIWAYAT_STOK" -> 4; else -> 0 }
    var search by remember { mutableStateOf("") }
    var stockFilter by remember { mutableStateOf("SEMUA") }
    var categoryFilter by remember { mutableStateOf("SEMUA") }
    var editingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var showAddProduct by remember { mutableStateOf(false) }
    var startAddWithPhoto by remember { mutableStateOf(false) }
    var restockTarget by remember { mutableStateOf<ProductEntity?>(null) }
    var showImportInfo by remember { mutableStateOf(false) }
    var showBulkPrice by remember { mutableStateOf(false) }
    var importPreview by remember { mutableStateOf<ProductImportResult?>(null) }
    var importFileName by remember { mutableStateOf("") }
    var updateExisting by remember { mutableStateOf(true) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val name = uri.lastPathSegment ?: "produk.csv"
                    importFileName = name.substringAfterLast('/')
                    val bytes = context.contentResolver.openInputStream(uri)?.readBytes()
                        ?: throw IllegalStateException("File tidak terbaca")
                    importPreview = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                        ProductImportParser.parse(importFileName, bytes)
                    }
                } catch (e: Exception) {
                    importPreview = ProductImportResult(emptyList(), listOf("Gagal membaca file: ${e.localizedMessage}"))
                }
            }
        }
    }
    val sampleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    context.contentResolver.openOutputStream(uri)?.use {
                        it.write(ProductImportParser.sampleCsv.toByteArray(Charsets.UTF_8))
                    }
                } catch (_: Exception) { }
            }
        }
    }

    val lowCount = products.count { it.stock > 0.0 && it.stock <= it.minStock }
    val zeroCount = products.count { it.stock <= 0.0 }

    val categories = remember(products) {
        products.map { it.category.trim() }.filter { it.isNotBlank() }
            .groupingBy { it }.eachCount().entries.sortedBy { it.key.lowercase() }
    }
    val filteredProducts = remember(products, search, stockFilter, categoryFilter) {
        products.filter { p ->
            val matchQuery = search.isBlank() ||
                p.name.contains(search, ignoreCase = true) ||
                p.barcode.contains(search, ignoreCase = true)
            val matchFilter = when (stockFilter) {
                "MENIPIS" -> p.stock > 0.0 && p.stock <= p.minStock
                "HABIS" -> p.stock <= 0.0
                else -> true
            }
            matchQuery && matchFilter && (categoryFilter == "SEMUA" || p.category.trim().equals(categoryFilter, ignoreCase = true))
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (section != null) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TextButton(onClick = onBackToProducts, contentPadding = PaddingValues(horizontal = 6.dp)) {
                        Text("‹ Produk", maxLines = 1, softWrap = false)
                    }
                    Text(
                        text = when (section) {
                            "KULAKAN" -> "Daftar Kulakan"
                            "IMPORT" -> "Import File"
                            "HARGA" -> "Ubah Harga Massal"
                            else -> "Riwayat Stok"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1, softWrap = false
                    )
                }
            }

            if (activeTab == 0) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (lowCount > 0 || zeroCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = RoseDangerBg,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Default.Warning, contentDescription = "Peringatan Stok", tint = RoseDanger)
                                Text(
                                    text = "Habis $zeroCount • Menipis $lowCount",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = RoseDanger
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        placeholder = { Text("Cari barang / barcode") },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = stockFilter == "SEMUA",
                            onClick = { stockFilter = "SEMUA" },
                            label = { Text("Semua (${products.size})") }
                        )
                        FilterChip(
                            selected = stockFilter == "MENIPIS",
                            onClick = { stockFilter = "MENIPIS" },
                            label = { Text("Menipis ($lowCount)") }
                        )
                        FilterChip(
                            selected = stockFilter == "HABIS",
                            onClick = { stockFilter = "HABIS" },
                            label = { Text("Habis ($zeroCount)") }
                        )
                    }

                    if (categories.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = categoryFilter == "SEMUA",
                                    onClick = { categoryFilter = "SEMUA" },
                                    label = { Text("Semua Jenis", maxLines = 1, softWrap = false) }
                                )
                            }
                            items(categories, key = { it.key }) { (cat, count) ->
                                FilterChip(
                                    selected = categoryFilter.equals(cat, ignoreCase = true),
                                    onClick = { categoryFilter = cat },
                                    label = { Text("$cat ($count)", maxLines = 1, softWrap = false) }
                                )
                            }
                        }
                    }

                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 120.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(filteredProducts, key = { it.id }) { p ->
                            ProductManageCard(
                                product = p,
                                onRestock = { restockTarget = p },
                                onEdit = {
                                    onResetProductPhotoState()
                                    startAddWithPhoto = false
                                    editingProduct = p
                                },
                                onDelete = { onDeleteProduct(p) }
                            )
                        }
                    }
                }
            } else if (activeTab == 1) {
                val low = products.filter { it.stock <= it.minStock }.sortedBy { it.stock }
                Column(
                    modifier = Modifier.fillMaxSize().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (low.isEmpty()) "Stok aman, tidak ada yang perlu kulakan." else "${low.size} barang perlu kulakan",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Button(
                        onClick = {
                            val text = if (low.isEmpty()) "Stok aman, tidak ada yang perlu kulakan." else
                                "Daftar Kulakan:\n" + low.joinToString("\n") { "- ${it.name}: sisa ${Formatters.formatQty(it.stock)} ${it.unit}" }
                            val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                type = "text/plain"; setPackage("com.whatsapp"); putExtra(android.content.Intent.EXTRA_TEXT, text)
                            }
                            try { context.startActivity(intent) } catch (_: Exception) {
                                context.startActivity(android.content.Intent.createChooser(
                                    android.content.Intent(android.content.Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(android.content.Intent.EXTRA_TEXT, text) },
                                    "Bagikan Daftar Kulakan"))
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("Kirim Daftar Kulakan ke WhatsApp", maxLines = 1, softWrap = false) }
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                        items(low, key = { it.id }) { prod ->
                            Card(
                                shape = RoundedCornerShape(12.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(prod.name, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 2)
                                    Text(
                                        text = "Sisa ${Formatters.formatQty(prod.stock)} ${prod.unit}",
                                        color = RoseDanger,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (activeTab == 2) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Import dari Distributor", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Pilih file Excel (.xlsx) atau CSV dari distributor. Produk lama tidak dihapus, ada pratinjau sebelum disimpan.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = { showImportInfo = true },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("import_products_button")
                    ) {
                        Icon(Icons.Default.FileUpload, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Import Produk (Excel/CSV)", maxLines = 1, softWrap = false)
                    }
                    OutlinedButton(
                        onClick = { sampleLauncher.launch("contoh-import-produk.csv") },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("Unduh Contoh File", maxLines = 1, softWrap = false) }
                }
            } else if (activeTab == 3) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Ubah Harga Massal", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = "Naikkan atau turunkan harga satu kategori sekaligus, persen atau nominal. Ada pratinjau sebelum disimpan.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = { showBulkPrice = true },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) { Text("Ubah Harga Massal", maxLines = 1, softWrap = false) }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val restocks = stockMovements.filter { it.type == "RESTOCK" }
                    if (restocks.isEmpty()) {
                        item {
                            Text(
                                text = "Belum ada catatan stok masuk (kulakan).",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(16.dp)
                            )
                        }
                    } else {
                        items(restocks, key = { it.id }) { mov ->
                            Card(
                                shape = RoundedCornerShape(16.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(mov.productName, fontWeight = FontWeight.Bold)
                                        Text(
                                            text = "${mov.supplierOrNote} • Oleh ${mov.actorName}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = Formatters.formatDateTime(mov.timestampMillis),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = "+${Formatters.formatQty(mov.quantityDelta)} ${mov.unit}",
                                            fontFamily = JetBrainsMono,
                                            fontWeight = FontWeight.Bold,
                                            color = EmeraldProfit
                                        )
                                        if (mov.costPerUnit > 0L) {
                                            Text(
                                                text = "@${Formatters.formatRupiah(mov.costPerUnit)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = JetBrainsMono
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        if (activeTab == 0) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FloatingActionButton(
                    onClick = {
                        onResetProductPhotoState()
                        startAddWithPhoto = true
                        showAddProduct = true
                    },
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("add_product_photo_fab")
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = "Tambah Produk Pakai Foto")
                }
                FloatingActionButton(
                    onClick = {
                        onResetProductPhotoState()
                        startAddWithPhoto = false
                        showAddProduct = true
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.testTag("add_product_fab")
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Tambah Produk Baru")
                }
            }
        }
    }


    if (showImportInfo) {
        AlertDialog(
            onDismissRequest = { showImportInfo = false },
            title = { Text("Import Produk dari Distributor") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Pilih file Excel (.xlsx) atau CSV dari distributor. Produk lama tidak dihapus.")
                    Text("Baris pertama file harus judul kolom. Urutan kolom bebas. Kolom yang dikenali:", fontWeight = FontWeight.SemiBold)
                    Text("• Nama Produk (wajib)\n• Barcode / Kode\n• Harga Jual\n• Harga Modal / HPP\n• Stok\n• Kategori\n• Satuan\n• Stok Minimum")
                    Text("Contoh isi file:", fontWeight = FontWeight.SemiBold)
                    Text(ProductImportParser.sampleCsv, style = MaterialTheme.typography.bodySmall, fontFamily = JetBrainsMono)
                }
            },
            confirmButton = {
                Button(onClick = {
                    showImportInfo = false
                    importLauncher.launch(arrayOf(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                        "text/csv", "text/comma-separated-values", "application/csv", "*/*"
                    ))
                }) { Text("Pilih File") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { sampleLauncher.launch("contoh-import-produk.csv") }) { Text("Unduh Contoh") }
                    TextButton(onClick = { showImportInfo = false }) { Text("Batal") }
                }
            }
        )
    }

    importPreview?.let { preview ->
        val existingBarcodes = products.map { it.barcode.trim() }.filter { it.isNotBlank() }.toSet()
        val dupCount = preview.rows.count { it.barcode.isNotBlank() && it.barcode.trim() in existingBarcodes }
        AlertDialog(
            onDismissRequest = { importPreview = null },
            title = { Text("Pratinjau Import") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("File: $importFileName")
                    Text("${preview.rows.size} produk siap diimport, $dupCount barcode sudah ada di toko, ${preview.errors.size} baris bermasalah.", fontWeight = FontWeight.SemiBold)
                    preview.rows.take(8).forEach { r ->
                        Text("• ${r.name} | ${r.barcode.ifBlank { "tanpa barcode" }} | jual ${Formatters.formatRupiah(r.sellPrice)} | modal ${Formatters.formatRupiah(r.costPrice)} | stok ${Formatters.formatQty(r.stock)} ${r.unit}", style = MaterialTheme.typography.bodySmall)
                    }
                    if (preview.rows.size > 8) Text("…dan ${preview.rows.size - 8} produk lainnya", style = MaterialTheme.typography.bodySmall)
                    if (preview.errors.isNotEmpty()) {
                        Text("Baris bermasalah (dilewati):", fontWeight = FontWeight.SemiBold, color = RoseDanger)
                        preview.errors.take(10).forEach { Text("• $it", style = MaterialTheme.typography.bodySmall, color = RoseDanger) }
                    }
                    if (dupCount > 0) {
                        Text("Barcode yang sudah ada:", fontWeight = FontWeight.SemiBold)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = updateExisting, onClick = { updateExisting = true }, label = { Text("Perbarui harga & stok") })
                            FilterChip(selected = !updateExisting, onClick = { updateExisting = false }, label = { Text("Lewati") })
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = preview.rows.isNotEmpty(),
                    onClick = {
                        onImportProducts(preview.rows, updateExisting)
                        importPreview = null
                    }
                ) { Text("Import Sekarang") }
            },
            dismissButton = {
                TextButton(onClick = { importPreview = null }) { Text("Batal") }
            }
        )
    }

    if (showAddProduct || editingProduct != null) {
        ProductFormDialog(
            initial = editingProduct,
            autoOpenPhotoPicker = startAddWithPhoto && editingProduct == null,
            photoAiState = newProductPhotoState,
            onAnalyzePhoto = onAnalyzeProductPhoto,
            onResetPhotoAi = onResetProductPhotoState,
            onSave = { name, barcode, category, unit, cost, sell, minW, priceW, stock, minStock, photoPath, packUnit, packQty, packPrice ->
                onSaveProduct(
                    editingProduct?.id,
                    name,
                    barcode,
                    category,
                    unit,
                    cost,
                    sell,
                    minW,
                    priceW,
                    stock,
                    minStock,
                    photoPath,
                    packUnit,
                    packQty,
                    packPrice
                )
                onResetProductPhotoState()
                startAddWithPhoto = false
                showAddProduct = false
                editingProduct = null
            },
            onDismiss = {
                onResetProductPhotoState()
                startAddWithPhoto = false
                showAddProduct = false
                editingProduct = null
            }
        )
    }

    if (showBulkPrice) {
        var bulkCategory by remember { mutableStateOf(categories.firstOrNull()?.key ?: "") }
        var bulkMode by remember { mutableStateOf("PERSEN") }
        var bulkText by remember { mutableStateOf("") }
        var bulkDown by remember { mutableStateOf(false) }
        val targets = products.filter { it.category.equals(bulkCategory, ignoreCase = true) }
        val raw = bulkText.filter { it.isDigit() }.toLongOrNull() ?: 0L
        fun newPrice(old: Long): Long {
            val delta = if (bulkMode == "PERSEN") old * raw / 100L else raw
            return if (bulkDown) (old - delta).coerceAtLeast(0L) else old + delta
        }
        AlertDialog(
            onDismissRequest = { showBulkPrice = false },
            title = { Text("Ubah Harga Massal") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        categories.forEach { (cat, _) ->
                            FilterChip(selected = bulkCategory == cat, onClick = { bulkCategory = cat }, label = { Text(cat, maxLines = 1, softWrap = false) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = !bulkDown, onClick = { bulkDown = false }, label = { Text("Naik") })
                        FilterChip(selected = bulkDown, onClick = { bulkDown = true }, label = { Text("Turun") })
                        FilterChip(selected = bulkMode == "PERSEN", onClick = { bulkMode = "PERSEN" }, label = { Text("%") })
                        FilterChip(selected = bulkMode == "NOMINAL", onClick = { bulkMode = "NOMINAL" }, label = { Text("Rp") })
                    }
                    OutlinedTextField(
                        value = bulkText,
                        onValueChange = { bulkText = it.filter { ch -> ch.isDigit() } },
                        label = { Text(if (bulkMode == "PERSEN") "Persen (%)" else "Nominal (Rp)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("${targets.size} produk berubah. Contoh: " + (targets.firstOrNull()?.let { "${it.name} ${Formatters.formatRupiah(it.sellPrice)} jadi ${Formatters.formatRupiah(newPrice(it.sellPrice))}" } ?: "-"))
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        targets.forEach { prod ->
                            onSaveProduct(prod.id, prod.name, prod.barcode, prod.category, prod.unit, prod.costPrice, newPrice(prod.sellPrice), prod.minWholesaleQty, prod.wholesalePrice, prod.stock, prod.minStock, prod.photoPath, prod.packUnit, prod.packQty, prod.packPrice)
                        }
                        showBulkPrice = false
                    },
                    enabled = targets.isNotEmpty() && raw > 0L
                ) { Text("Simpan") }
            },
            dismissButton = { TextButton(onClick = { showBulkPrice = false }) { Text("Batal") } }
        )
    }

    restockTarget?.let { target ->
        RestockDialog(
            product = target,
            onConfirm = { qty, costPerUnit, supplier, unit ->
                onRestockProduct(target, qty, costPerUnit, supplier, unit)
                restockTarget = null
            },
            onDismiss = { restockTarget = null }
        )
    }
}

@Composable
private fun ProductManageCard(
    product: ProductEntity,
    onRestock: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val isZero = product.stock <= 0.0
    val isLow = !isZero && product.stock <= product.minStock

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            when {
                isZero -> RoseDanger
                isLow -> AmberWarning
                else -> MaterialTheme.colorScheme.outline
            }
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (product.photoPath.isNotBlank()) {
                        ProductPhotoThumbnail(
                            photoPath = product.photoPath,
                            contentDescription = "Foto ${product.name}",
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(product.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            text = "${product.category} • ${if (product.barcode.isBlank()) "Tanpa Barcode" else "SKU: ${product.barcode}"}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = when {
                        isZero -> RoseDanger
                        isLow -> RoseDangerBg
                        else -> EmeraldProfitBg
                    }
                ) {
                    Text(
                        text = when {
                            isZero -> "STOK 0"
                            isLow -> "MENIPIS: ${Formatters.formatQty(product.stock)} ${product.unit}"
                            else -> "Stok: ${Formatters.formatQty(product.stock)} ${product.unit}"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            isZero -> androidx.compose.ui.graphics.Color.White
                            isLow -> RoseDanger
                            else -> EmeraldProfit
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text("HPP (Modal)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(Formatters.formatRupiah(product.costPrice), fontFamily = JetBrainsMono, fontWeight = FontWeight.SemiBold)
                }
                Column {
                    Text("Harga Eceran", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        Formatters.formatRupiah(product.sellPrice),
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Batas Min", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${Formatters.formatQty(product.minStock)} ${product.unit}", fontFamily = JetBrainsMono)
                }
            }

            if (product.minWholesaleQty > 0.0 && product.wholesalePrice > 0L) {
                Surface(shape = RoundedCornerShape(8.dp), color = EmeraldProfitBg, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Harga Grosir: Min ${Formatters.formatQty(product.minWholesaleQty)} ${product.unit} → ${Formatters.formatRupiah(product.wholesalePrice)} / ${product.unit}",
                        style = MaterialTheme.typography.labelMedium,
                        color = EmeraldProfit,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onRestock,
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Inventory, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Restock")
                }
                OutlinedButton(
                    onClick = onEdit,
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Edit")
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Hapus produk", tint = RoseDanger)
                }
            }
        }
    }
}


@Composable
private fun ScrollChipRow(options: List<String>, selected: String, onSelect: (String) -> Unit) {
    val state = rememberScrollState()
    val selectedIndex = options.indexOfFirst { it.equals(selected, ignoreCase = true) }
    LaunchedEffect(selectedIndex) {
        if (selectedIndex > 2) state.animateScrollTo((selectedIndex - 2) * 90)
    }
    Row(
        modifier = Modifier.fillMaxWidth().horizontalScroll(state),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        options.forEach { option ->
            FilterChip(
                selected = selected.equals(option, ignoreCase = true),
                onClick = { onSelect(option) },
                label = { Text(option, maxLines = 1, softWrap = false) }
            )
        }
    }
    Text("Geser ke samping untuk pilihan lain", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProductFormDialog(
    initial: ProductEntity?,
    autoOpenPhotoPicker: Boolean = false,
    photoAiState: NewProductPhotoState,
    onAnalyzePhoto: (Bitmap) -> Unit,
    onResetPhotoAi: () -> Unit,
    onSave: (
        name: String,
        barcode: String,
        category: String,
        unit: String,
        costPrice: Long,
        sellPrice: Long,
        minWholesaleQty: Double,
        wholesalePrice: Long,
        stock: Double,
        minStock: Double,
        photoPath: String,
        packUnit: String,
        packQty: Double,
        packPrice: Long
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var name by remember { mutableStateOf(initial?.name ?: "") }
    var barcode by remember { mutableStateOf(initial?.barcode ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: PosConstants.CATEGORIES.first()) }
    var unit by remember { mutableStateOf(initial?.unit ?: PosConstants.UNITS.first()) }
    var photoPath by remember { mutableStateOf(initial?.photoPath ?: "") }
    var packUnit by remember { mutableStateOf(initial?.packUnit?.ifBlank { "karton" } ?: "karton") }
    var packQtyText by remember { mutableStateOf(if (initial != null && initial.packQty > 0.0) initial.packQty.toString().removeSuffix(".0") else "") }
    var packPriceText by remember { mutableStateOf(if (initial != null && initial.packPrice > 0L) initial.packPrice.toString() else "") }
    var costText by remember { mutableStateOf(initial?.costPrice?.toString() ?: "") }
    var sellText by remember { mutableStateOf(initial?.sellPrice?.toString() ?: "") }
    var minWholesaleText by remember {
        mutableStateOf(
            if (initial != null && initial.minWholesaleQty > 0.0) Formatters.formatQty(initial.minWholesaleQty).replace(',', '.')
            else ""
        )
    }
    var wholesalePriceText by remember {
        mutableStateOf(
            if (initial != null && initial.wholesalePrice > 0L) initial.wholesalePrice.toString()
            else ""
        )
    }
    var stockText by remember {
        mutableStateOf(
            if (initial != null) initial.stock.toString().removeSuffix(".0") else "0"
        )
    }
    var minStockText by remember {
        mutableStateOf(
            if (initial != null) initial.minStock.toString().removeSuffix(".0") else "5"
        )
    }
    var showBarcodeScanner by remember { mutableStateOf(false) }
    var showPhotoCaptureDialog by remember { mutableStateOf(autoOpenPhotoPicker) }
    var photoSaveError by remember { mutableStateOf<String?>(null) }

    val handlePickedOrCapturedBitmap: (Bitmap) -> Unit = { bmp ->
        photoSaveError = null
        scope.launch {
            try {
                val savedPath = ProductPhotoStorage.saveBitmap(context, bmp)
                photoPath = savedPath
                onAnalyzePhoto(bmp)
            } catch (e: Exception) {
                photoSaveError = "Gagal menyimpan foto: ${e.localizedMessage}"
            }
        }
    }

    val galleryPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            try {
                val bmp = ProductPhotoStorage.decodeUriBitmap(context, uri)
                handlePickedOrCapturedBitmap(bmp)
            } catch (e: Exception) {
                photoSaveError = "Gagal membuka gambar dari galeri: ${e.localizedMessage}"
            }
        }
    }

    LaunchedEffect(photoAiState) {
        if (photoAiState is NewProductPhotoState.Success) {
            val suggestion = photoAiState.suggestion
            if (name.isBlank() || initial == null) {
                name = suggestion.suggestedName
            }
            category = suggestion.suggestedCategory
            unit = suggestion.suggestedUnit
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 680.dp)
                .padding(6.dp),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (initial == null) "Tambah Barang Sembako" else "Edit Barang Sembako",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .heightIn(max = 510.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                // Foto Produk (Cocok untuk barang tanpa barcode)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            ProductPhotoThumbnail(
                                photoPath = photoPath,
                                contentDescription = "Pratinjau foto produk",
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                                placeholder = {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CameraAlt,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Foto Produk",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "Foto barang untuk katalog.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = { showPhotoCaptureDialog = true },
                                contentPadding = PaddingValues(horizontal = 6.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("form_take_photo_button")
                            ) {
                                Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Ambil Foto", maxLines = 1, softWrap = false, fontSize = 13.sp)
                            }
                            OutlinedButton(
                                onClick = {
                                    galleryPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("form_gallery_photo_button")
                            ) {
                                Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Galeri", maxLines = 1, softWrap = false, fontSize = 13.sp)
                            }
                            if (photoPath.isNotBlank()) {
                                IconButton(
                                    onClick = {
                                        photoPath = ""
                                        onResetPhotoAi()
                                    }
                                ) {
                                    Icon(
                                        Icons.Default.DeleteOutline,
                                        contentDescription = "Hapus foto produk",
                                        tint = RoseDanger
                                    )
                                }
                            }
                        }

                        when (photoAiState) {
                            is NewProductPhotoState.Analyzing -> {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Text(
                                        text = "AI sedang mengenali nama & kategori produk...",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            is NewProductPhotoState.Success -> {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = EmeraldProfitBg,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.AutoAwesome,
                                            contentDescription = null,
                                            tint = EmeraldProfit,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "Terisi otomatis: ${photoAiState.suggestion.visualNote}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = EmeraldProfit,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                            NewProductPhotoState.OfflineManual -> {
                                Text(
                                    text = "Mode Offline: isi nama barang manual.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            is NewProductPhotoState.Error -> {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = AmberWarningBg,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = photoAiState.message,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = AmberWarning,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                    )
                                }
                            }
                            NewProductPhotoState.Idle -> Unit
                        }

                        if (!photoSaveError.isNullOrBlank()) {
                            Text(
                                text = photoSaveError.orEmpty(),
                                style = MaterialTheme.typography.labelSmall,
                                color = RoseDanger
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nama Barang*") },
                    placeholder = { Text("Contoh: Kue Lemper / Beras Curah") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("form_product_name_input")
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = barcode,
                        onValueChange = { barcode = it },
                        label = { Text("Barcode/SKU") },
                        placeholder = { Text("Opsional") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { showBarcodeScanner = true }) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = "Scan Barcode Produk")
                    }
                    TextButton(
                        onClick = { barcode = "SKU-${(1000..9999).random()}" },
                        contentPadding = PaddingValues(horizontal = 6.dp)
                    ) {
                        Text("Buat SKU", style = MaterialTheme.typography.labelMedium)
                    }
                }

                Text("Kategori", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                ScrollChipRow(PosConstants.CATEGORIES, category) { category = it }

                Text("Satuan", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                ScrollChipRow(PosConstants.UNITS, unit) { unit = it }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = costText.toLongOrNull()?.let { Formatters.formatNumber(it) } ?: costText,
                        onValueChange = { costText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Harga Modal") },
                        placeholder = { Text("0") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = sellText.toLongOrNull()?.let { Formatters.formatNumber(it) } ?: sellText,
                        onValueChange = { sellText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Harga Jual*") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = EmeraldProfitBg.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Harga Grosir (Opsional)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = EmeraldProfit
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = minWholesaleText,
                                onValueChange = { minWholesaleText = it.replace(',', '.') },
                                label = { Text("Min Grosir") },
                                placeholder = { Text("10") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = wholesalePriceText.toLongOrNull()?.let { Formatters.formatNumber(it) } ?: wholesalePriceText,
                                onValueChange = { wholesalePriceText = it.filter { ch -> ch.isDigit() } },
                                label = { Text("Harga Grosir") },
                                placeholder = { Text("3100") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = stockText,
                        onValueChange = { stockText = it.replace(',', '.') },
                        label = { Text("Stok Saat Ini ($unit)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = minStockText,
                        onValueChange = { minStockText = it.replace(',', '.') },
                        label = { Text("Batas Min ($unit)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }
                Text("Jenis Stok", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                ScrollChipRow(PosConstants.UNITS, unit) { unit = it }
                Text("Kemasan (Opsional)", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                ScrollChipRow(listOf("karton", "dus", "ball", "pack", "renteng"), packUnit) { packUnit = it }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = packQtyText,
                        onValueChange = { packQtyText = it.replace(',', '.') },
                        label = { Text("Isi per $packUnit ($unit)") },
                        placeholder = { Text("Contoh: 24") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = packPriceText.toLongOrNull()?.let { Formatters.formatNumber(it) } ?: packPriceText,
                        onValueChange = { packPriceText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Harga per $packUnit") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }
                Text("Kosongkan bila tidak jual per kemasan. Stok tetap dihitung per $unit.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Batal")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = {
                            val cost = costText.toLongOrNull() ?: 0L
                            val sell = sellText.toLongOrNull() ?: 0L
                            val minW = minWholesaleText.toDoubleOrNull() ?: 0.0
                            val priceW = wholesalePriceText.toLongOrNull() ?: 0L
                            val stk = stockText.toDoubleOrNull() ?: 0.0
                            val minStk = minStockText.toDoubleOrNull() ?: 0.0
                            if (name.isNotBlank() && sell > 0L) {
                                onSave(name, barcode, category, unit, cost, sell, minW, priceW, stk, minStk, photoPath,
                                    if ((packQtyText.toDoubleOrNull() ?: 0.0) > 0.0) packUnit else "",
                                    packQtyText.toDoubleOrNull() ?: 0.0,
                                    packPriceText.toLongOrNull() ?: 0L)
                            }
                        },
                        enabled = name.isNotBlank() && (sellText.toLongOrNull() ?: 0L) > 0L,
                        modifier = Modifier.testTag("form_save_product_button")
                    ) {
                        Text("Simpan")
                    }
                }
            }
        }
    }

    if (showBarcodeScanner) {
        BarcodeScannerDialog(
            title = "Scan Barcode Produk",
            onBarcodeScanned = { code ->
                barcode = code
                showBarcodeScanner = false
            },
            onDismiss = { showBarcodeScanner = false }
        )
    }

    if (showPhotoCaptureDialog) {
        ProductPhotoCaptureDialog(
            title = "Foto Produk Tanpa Barcode",
            onPhotoCaptured = { bmp ->
                showPhotoCaptureDialog = false
                handlePickedOrCapturedBitmap(bmp)
            },
            onDismiss = { showPhotoCaptureDialog = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RestockDialog(
    product: ProductEntity,
    onConfirm: (Double, Long, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var qtyText by remember { mutableStateOf("10") }
    var costText by remember { mutableStateOf(product.costPrice.toString()) }
    var supplierText by remember { mutableStateOf("") }
    var restockUnit by remember { mutableStateOf(product.unit) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Stok Masuk (Kulakan)") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(product.name, fontWeight = FontWeight.Bold)
                Text("Stok saat ini: ${Formatters.formatQty(product.stock)} ${product.unit}")
                OutlinedTextField(
                    value = qtyText,
                    onValueChange = { qtyText = it.replace(',', '.') },
                    label = { Text("Jumlah Masuk ($restockUnit)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                ScrollChipRow(PosConstants.UNITS, restockUnit) { restockUnit = it }
                OutlinedTextField(
                    value = costText.toLongOrNull()?.let { Formatters.formatNumber(it) } ?: costText,
                    onValueChange = { costText = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Harga Modal per $restockUnit (Rp)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = supplierText,
                    onValueChange = { supplierText = it },
                    label = { Text("Supplier / Catatan Kulakan") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val qty = qtyText.toDoubleOrNull() ?: 0.0
                    val cost = costText.toLongOrNull() ?: product.costPrice
                    if (qty > 0.0) onConfirm(qty, cost, supplierText, restockUnit)
                }
            ) {
                Text("Simpan Stok")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Batal")
            }
        }
    )
}
