package com.example.ui.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.ai.FoodScanUiState
import com.example.data.ai.NewProductPhotoState
import com.example.data.ai.ProductVisionRecognizer
import com.example.data.cloud.CloudSyncManager
import com.example.data.cloud.ConflictResolutionPolicy
import com.example.data.cloud.GoogleAuthHelper.authStateFlow
import com.example.data.cloud.SyncConflict
import com.example.data.local.AppDatabase
import com.example.data.local.entity.ActivityLogEntity
import com.example.data.local.entity.EmployeeEntity
import com.example.data.local.entity.ExpenseEntity
import com.example.data.local.entity.KasbonCustomerEntity
import com.example.data.local.entity.KasbonPaymentEntity
import com.example.data.local.entity.OrderNoteEntity
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.StockMovementEntity
import com.example.data.local.entity.StoreSettingsEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.local.entity.TransactionItemEntity
import com.example.data.repository.CartItem
import com.example.data.repository.PosRepository
import com.example.util.Formatters
import com.example.util.ImportedProductRow
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

enum class ReportPeriod(val label: String) {
    DAILY("Harian"),
    WEEKLY("Mingguan"),
    MONTHLY("Bulanan")
}

data class TopProductStat(
    val productId: String,
    val productName: String,
    val unit: String,
    val totalQuantity: Double,
    val totalRevenue: Long
)

data class ReceiptData(
    val transaction: TransactionEntity,
    val items: List<TransactionItemEntity>
)

data class HeldCart(
    val id: String,
    val label: String,
    val items: List<CartItem>,
    val createdAtMillis: Long
) {
    val totalAmount: Long get() = items.sumOf { it.subtotal }
}

data class PosUiState(
    val isInitialized: Boolean = false,
    val currentUser: EmployeeEntity? = null,
    val cart: List<CartItem> = emptyList(),
    val heldCarts: List<HeldCart> = emptyList(),
    val searchQuery: String = "",
    val selectedCategory: String = "Semua",
    val activeReceipt: ReceiptData? = null,
    val snackbarMessage: String? = null,
    val isSyncing: Boolean = false,
    val syncStatusMessage: String? = null,
    val pendingConflicts: List<SyncConflict> = emptyList(),
    val reportPeriod: ReportPeriod = ReportPeriod.DAILY,
    val showGoogleSignInPrompt: Boolean = false
)

class PosViewModel(
    private val repository: PosRepository,
    private val cloudSyncManager: CloudSyncManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(PosUiState())
    val uiState: StateFlow<PosUiState> = _uiState.asStateFlow()

    private val visionRecognizer = ProductVisionRecognizer()
    private val _foodScanState = MutableStateFlow<FoodScanUiState>(FoodScanUiState.Idle)
    val foodScanState: StateFlow<FoodScanUiState> = _foodScanState.asStateFlow()

    private val _newProductPhotoState = MutableStateFlow<NewProductPhotoState>(NewProductPhotoState.Idle)
    val newProductPhotoState: StateFlow<NewProductPhotoState> = _newProductPhotoState.asStateFlow()

    val products: StateFlow<List<ProductEntity>> = repository.activeProducts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allProducts: StateFlow<List<ProductEntity>> = repository.allProducts
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val employees: StateFlow<List<EmployeeEntity>> = repository.employees
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val transactions: StateFlow<List<TransactionEntity>> = repository.transactions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val transactionItems: StateFlow<List<TransactionItemEntity>> = repository.transactionItems
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val kasbonCustomers: StateFlow<List<KasbonCustomerEntity>> = repository.kasbonCustomers
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val kasbonPayments: StateFlow<List<KasbonPaymentEntity>> = repository.kasbonPayments
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val stockMovements: StateFlow<List<StockMovementEntity>> = repository.stockMovements
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val expenses: StateFlow<List<ExpenseEntity>> = repository.expenses
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activityLogs: StateFlow<List<ActivityLogEntity>> = repository.activityLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val orderNotes: StateFlow<List<OrderNoteEntity>> = repository.orderNotes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<StoreSettingsEntity> = repository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), StoreSettingsEntity())

    val firebaseUser: StateFlow<FirebaseUser?> = Firebase.auth.authStateFlow()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Firebase.auth.currentUser)

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            // Aplikasi offline: mode cloud lama dimatikan, tidak ada pilihan mode lagi.
            val savedSettings = repository.settings.first()
            if (savedSettings.cloudSyncEnabled) {
                repository.updateSettings(savedSettings.copy(cloudSyncEnabled = false))
            }
            val user = repository.defaultUser()
            _uiState.update { it.copy(isInitialized = true, currentUser = user) }
        }
    }

    fun clearSnackbar() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    fun showMessage(msg: String) {
        _uiState.update { it.copy(snackbarMessage = msg) }
    }


    // --- POS / Kasir Actions ---

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun setSelectedCategory(category: String) {
        _uiState.update { it.copy(selectedCategory = category) }
    }

    fun addProductToCart(product: ProductEntity, deltaQty: Double = 1.0) {
        if (product.stock <= 0.0) {
            showMessage("Stok ${product.name} habis (0 ${product.unit})")
            return
        }
        _uiState.update { state ->
            val existingIndex = state.cart.indexOfFirst { it.product.id == product.id }
            val updatedCart = state.cart.toMutableList()
            if (existingIndex >= 0) {
                val existing = updatedCart[existingIndex]
                val nextQty = existing.quantity + deltaQty
                if (nextQty > product.stock) {
                    return@update state.copy(
                        snackbarMessage = "Stok maksimal ${Formatters.formatQty(product.stock)} ${product.unit}"
                    )
                }
                updatedCart[existingIndex] = existing.copy(product = product, quantity = nextQty)
            } else {
                val initQty = deltaQty.coerceAtMost(product.stock)
                updatedCart.add(CartItem(product = product, quantity = initQty))
            }
            state.copy(cart = updatedCart)
        }
    }

    fun addProductByBarcode(barcode: String): Boolean {
        val clean = barcode.trim()
        if (clean.isEmpty()) return false
        val matched = products.value.firstOrNull {
            it.barcode.equals(clean, ignoreCase = true)
        }
        return if (matched != null) {
            addProductToCart(matched, 1.0)
            showMessage("Ditambahkan: ${matched.name}")
            true
        } else {
            showMessage("Barcode '$clean' tidak ditemukan di katalog")
            false
        }
    }

    fun analyzeFoodPhoto(bitmap: Bitmap) {
        if (!settings.value.cloudSyncEnabled) {
            _foodScanState.value = FoodScanUiState.Error(bitmap, "Mode Offline: cari barang manual.")
            return
        }
        viewModelScope.launch {
            _foodScanState.value = FoodScanUiState.Analyzing(bitmap)
            try {
                val match = visionRecognizer.identifyFoodProduct(bitmap, products.value)
                _foodScanState.value = FoodScanUiState.Success(bitmap, match)
            } catch (e: TimeoutCancellationException) {
                Log.e("PosViewModel", "Food vision analysis timed out", e)
                _foodScanState.value = FoodScanUiState.Error(
                    bitmap,
                    "Nama belum terisi otomatis. Isi manual dulu."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("PosViewModel", "Food vision analysis failed", e)
                _foodScanState.value = FoodScanUiState.Error(
                    bitmap,
                    friendlyAiError(e, "Nama belum terisi otomatis. Cari barang manual dulu.")
                )
            }
        }
    }

    private fun friendlyAiError(e: Exception, fallback: String): String {
        val msg = generateSequence<Throwable>(e) { it.cause }.joinToString(" ") { it.message.orEmpty() }.lowercase()
        return when {
            "app check" in msg || "attestation" in msg || "403" in msg ->
                "Nama belum terisi otomatis. Isi manual dulu."
            "quota" in msg || "429" in msg -> "Nama belum terisi otomatis. Isi manual dulu."
            "unavailable" in msg || "503" in msg -> "Nama belum terisi otomatis. Isi manual dulu."
            else -> fallback
        }
    }

    fun resetFoodScanState() {
        _foodScanState.value = FoodScanUiState.Idle
    }

    fun analyzeNewProductPhoto(bitmap: Bitmap) {
        if (!settings.value.cloudSyncEnabled) {
            _newProductPhotoState.value = NewProductPhotoState.OfflineManual
            return
        }
        viewModelScope.launch {
            _newProductPhotoState.value = NewProductPhotoState.Analyzing
            try {
                val suggestion = visionRecognizer.identifyNewProductForForm(bitmap)
                _newProductPhotoState.value = NewProductPhotoState.Success(suggestion)
            } catch (e: TimeoutCancellationException) {
                Log.e("PosViewModel", "New product photo analysis timed out", e)
                _newProductPhotoState.value = NewProductPhotoState.Error(
                    "Nama belum terisi otomatis. Isi manual dulu."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("PosViewModel", "New product photo analysis failed", e)
                _newProductPhotoState.value = NewProductPhotoState.Error(
                    friendlyAiError(e, "Nama belum terisi otomatis. Isi manual dulu.")
                )
            }
        }
    }

    fun resetNewProductPhotoState() {
        _newProductPhotoState.value = NewProductPhotoState.Idle
    }

    fun changeCartUnit(productId: String, unit: String) {
        _uiState.update { state ->
            state.copy(cart = state.cart.map { if (it.product.id == productId) it.copy(orderUnit = unit) else it })
        }
    }

    fun updateCartQuantity(productId: String, newQty: Double) {
        _uiState.update { state ->
            val updatedCart = state.cart.toMutableList()
            val idx = updatedCart.indexOfFirst { it.product.id == productId }
            if (idx >= 0) {
                if (newQty <= 0.0) {
                    updatedCart.removeAt(idx)
                } else {
                    val item = updatedCart[idx]
                    val capped = newQty.coerceAtMost(item.product.stock)
                    if (newQty > item.product.stock) {
                        return@update state.copy(
                            cart = updatedCart.apply { set(idx, item.copy(quantity = capped)) },
                            snackbarMessage = "Stok maksimal ${Formatters.formatQty(item.product.stock)} ${item.product.unit}"
                        )
                    }
                    updatedCart[idx] = item.copy(quantity = capped)
                }
            }
            state.copy(cart = updatedCart)
        }
    }

    fun removeFromCart(productId: String) {
        _uiState.update { state ->
            state.copy(cart = state.cart.filterNot { it.product.id == productId })
        }
    }

    fun clearCart() {
        _uiState.update { it.copy(cart = emptyList()) }
    }

    fun holdCurrentCart(note: String = "") {
        val currentCart = _uiState.value.cart
        if (currentCart.isEmpty()) return
        val nextNum = _uiState.value.heldCarts.size + 1
        val label = note.trim().ifBlank { "Antrian #$nextNum" }
        val held = HeldCart(
            id = "held_${UUID.randomUUID()}",
            label = label,
            items = currentCart,
            createdAtMillis = System.currentTimeMillis()
        )
        _uiState.update { state ->
            state.copy(
                cart = emptyList(),
                heldCarts = state.heldCarts + held,
                snackbarMessage = "Pesanan '$label' ditahan sementara"
            )
        }
    }

    fun resumeHeldCart(heldId: String) {
        _uiState.update { state ->
            val target = state.heldCarts.firstOrNull { it.id == heldId } ?: return@update state
            val remainingHeld = state.heldCarts.filterNot { it.id == heldId }.toMutableList()
            if (state.cart.isNotEmpty()) {
                val parkedLabel = "Antrian #${remainingHeld.size + 1}"
                remainingHeld.add(
                    HeldCart(
                        id = "held_${UUID.randomUUID()}",
                        label = parkedLabel,
                        items = state.cart,
                        createdAtMillis = System.currentTimeMillis()
                    )
                )
            }
            state.copy(
                cart = target.items,
                heldCarts = remainingHeld,
                snackbarMessage = "Melanjutkan pesanan '${target.label}'"
            )
        }
    }

    fun discardHeldCart(heldId: String) {
        _uiState.update { state ->
            state.copy(
                heldCarts = state.heldCarts.filterNot { it.id == heldId },
                snackbarMessage = "Pesanan ditahan dihapus"
            )
        }
    }

    fun checkout(
        paymentMethod: String,
        paidAmount: Long,
        customerName: String,
        discountAmount: Long = 0L
    ) {
        val cashier = _uiState.value.currentUser ?: return
        val cart = _uiState.value.cart
        if (cart.isEmpty()) {
            showMessage("Keranjang belanja masih kosong")
            return
        }
        val total = (cart.sumOf { it.subtotal } - discountAmount.coerceIn(0L, cart.sumOf { it.subtotal })).coerceAtLeast(0L)
        if (paymentMethod == "TUNAI" && paidAmount < total) {
            showMessage("Uang tunai kurang dari total belanja")
            return
        }
        if (paymentMethod == "KASBON" && customerName.isBlank()) {
            showMessage("Masukkan atau pilih nama pelanggan untuk Kasbon")
            return
        }

        viewModelScope.launch {
            val result = repository.completeCheckout(
                cartItems = cart,
                paymentMethod = paymentMethod,
                paidAmount = paidAmount,
                customerNameInput = customerName,
                cashier = cashier,
                discountAmount = discountAmount
            )
            result.onSuccess { (tx, items) ->
                _uiState.update {
                    it.copy(
                        cart = emptyList(),
                        activeReceipt = ReceiptData(tx, items),
                        snackbarMessage = "Transaksi ${tx.invoiceNumber} berhasil!"
                    )
                }
                autoSyncIfEnabled()
            }.onFailure { err ->
                showMessage(err.localizedMessage ?: "Gagal memproses transaksi")
            }
        }
    }

    fun openReceiptForTransaction(tx: TransactionEntity) {
        viewModelScope.launch {
            val items = repository.getTransactionItems(tx.id)
            _uiState.update { it.copy(activeReceipt = ReceiptData(tx, items)) }
        }
    }

    fun closeReceipt() {
        _uiState.update { it.copy(activeReceipt = null) }
    }

    // --- Produk & Stok (Owner) ---

    fun saveProduct(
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
        photoPath: String = "",
        packUnit: String = "",
        packQty: Double = 0.0,
        packPrice: Long = 0L
    ) {
        val actor = _uiState.value.currentUser ?: return
        viewModelScope.launch {
            val entity = ProductEntity(
                id = existingId ?: "prod_${UUID.randomUUID()}",
                name = name.trim(),
                barcode = barcode.trim(),
                category = category,
                unit = unit,
                costPrice = costPrice,
                sellPrice = sellPrice,
                minWholesaleQty = minWholesaleQty.coerceAtLeast(0.0),
                wholesalePrice = wholesalePrice.coerceAtLeast(0L),
                stock = stock.coerceAtLeast(0.0),
                minStock = minStock.coerceAtLeast(0.0),
                photoPath = photoPath.trim(),
                packUnit = packUnit.trim(),
                packQty = packQty.coerceAtLeast(0.0),
                packPrice = packPrice.coerceAtLeast(0L),
                active = true
            )
            repository.saveProduct(entity, actor)
            showMessage("Produk ${entity.name} tersimpan")
            autoSyncIfEnabled()
        }
    }

    fun importProducts(rows: List<ImportedProductRow>, updateExisting: Boolean) {
        val actor = _uiState.value.currentUser ?: return
        viewModelScope.launch {
            val existingByBarcode = allProducts.value
                .filter { it.barcode.isNotBlank() }
                .associateBy { it.barcode.trim() }
            var added = 0
            var updated = 0
            var skipped = 0
            val seenInFile = mutableSetOf<String>()
            for (row in rows) {
                val key = row.barcode.trim()
                val existing = if (key.isNotBlank()) existingByBarcode[key] else null
                if (key.isNotBlank() && !seenInFile.add(key) && existing == null) {
                    // Baris duplikat di file yang sama: baris terakhir memperbarui yang baru dibuat bila updateExisting
                    if (!updateExisting) { skipped++; continue }
                }
                if (existing != null && !updateExisting) { skipped++; continue }
                val entity = ProductEntity(
                    id = existing?.id ?: "prod_${UUID.randomUUID()}",
                    name = row.name,
                    barcode = row.barcode,
                    category = row.category,
                    unit = row.unit,
                    costPrice = row.costPrice.coerceAtLeast(0L),
                    sellPrice = row.sellPrice.coerceAtLeast(0L),
                    minWholesaleQty = row.minWholesaleQty.coerceAtLeast(0.0),
                    wholesalePrice = row.wholesalePrice.coerceAtLeast(0L),
                    stock = row.stock.coerceAtLeast(0.0),
                    minStock = row.minStock.coerceAtLeast(0.0),
                    photoPath = existing?.photoPath ?: "",
                    packUnit = existing?.packUnit ?: "",
                    packQty = existing?.packQty ?: 0.0,
                    packPrice = existing?.packPrice ?: 0L,
                    active = true
                )
                repository.saveProduct(entity, actor)
                if (existing != null) updated++ else added++
            }
            showMessage("Import selesai: $added produk baru, $updated diperbarui, $skipped dilewati")
            autoSyncIfEnabled()
        }
    }

    fun deleteProduct(product: ProductEntity) {
        val actor = _uiState.value.currentUser ?: return
        viewModelScope.launch {
            repository.deleteProduct(product, actor)
            showMessage("Produk ${product.name} dihapus")
        }
    }

    fun restockProduct(
        product: ProductEntity,
        addedQty: Double,
        costPerUnit: Long,
        supplierOrNote: String,
        unit: String = product.unit
    ) {
        val actor = _uiState.value.currentUser ?: return
        if (addedQty <= 0.0) {
            showMessage("Jumlah stok masuk harus lebih dari 0")
            return
        }
        viewModelScope.launch {
            repository.restockProduct(product, addedQty, costPerUnit, supplierOrNote, actor, unit)
            showMessage("Stok ${product.name} bertambah ${Formatters.formatQty(addedQty)} $unit")
            autoSyncIfEnabled()
        }
    }

    // --- Kasbon ---

    fun payKasbon(customer: KasbonCustomerEntity, amount: Long, note: String) {
        val actor = _uiState.value.currentUser ?: return
        viewModelScope.launch {
            repository.payKasbon(customer, amount, note, actor)
                .onSuccess {
                    showMessage("Pembayaran kasbon ${customer.name} dicatat")
                    autoSyncIfEnabled()
                }
                .onFailure { err ->
                    showMessage(err.localizedMessage ?: "Gagal mencatat pembayaran")
                }
        }
    }

    fun addKasbonCustomer(name: String, phone: String) {
        val actor = _uiState.value.currentUser ?: return
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.addKasbonCustomer(name, phone, actor)
            showMessage("Pelanggan $name ditambahkan")
            autoSyncIfEnabled()
        }
    }

    // --- Pengeluaran Operasional ---

    fun addExpense(title: String, amount: Long, category: String, note: String) {
        val actor = _uiState.value.currentUser ?: return
        if (title.isBlank() || amount <= 0L) {
            showMessage("Isi nama pengeluaran dan nominal yang valid")
            return
        }
        viewModelScope.launch {
            repository.addExpense(title, amount, category, note, actor)
            showMessage("Pengeluaran '${title.trim()}' dicatat")
            autoSyncIfEnabled()
        }
    }

    fun deleteExpense(expense: ExpenseEntity) {
        val actor = _uiState.value.currentUser ?: return
        viewModelScope.launch {
            repository.deleteExpense(expense, actor)
            showMessage("Catatan pengeluaran dihapus")
        }
    }

    // --- Catatan Order & Pengingat ---

    fun saveOrderNote(
        existingNote: OrderNoteEntity?,
        title: String,
        category: String,
        scheduleTime: String,
        detail: String
    ) {
        val actor = _uiState.value.currentUser ?: return
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank()) {
            showMessage("Judul atau isi catatan pengingat wajib diisi")
            return
        }
        val now = System.currentTimeMillis()
        val entity = OrderNoteEntity(
            id = existingNote?.id ?: "note_${UUID.randomUUID()}",
            title = cleanTitle,
            category = category.ifBlank { "KIRIM BARANG" },
            scheduleTime = scheduleTime.trim(),
            detail = detail.trim(),
            isDone = existingNote?.isDone ?: false,
            authorName = existingNote?.authorName ?: actor.name,
            createdAtMillis = existingNote?.createdAtMillis ?: now,
            updatedAtMillis = now
        )
        viewModelScope.launch {
            repository.saveOrderNote(entity, isEdit = existingNote != null, actor = actor)
            showMessage(if (existingNote == null) "Catatan pengingat ditambahkan" else "Catatan diperbarui")
        }
    }

    fun toggleOrderNoteDone(note: OrderNoteEntity) {
        val actor = _uiState.value.currentUser ?: return
        viewModelScope.launch {
            repository.toggleOrderNoteDone(note, actor)
            showMessage(if (!note.isDone) "Catatan ditandai selesai" else "Catatan diaktifkan kembali")
        }
    }

    fun deleteOrderNote(note: OrderNoteEntity) {
        val actor = _uiState.value.currentUser ?: return
        viewModelScope.launch {
            repository.deleteOrderNote(note, actor)
            showMessage("Catatan dihapus")
        }
    }

    // --- Karyawan & Pengaturan ---

    fun saveEmployee(existing: EmployeeEntity?, name: String, role: String, active: Boolean) {
        val actor = _uiState.value.currentUser ?: return
        if (name.isBlank()) {
            showMessage("Nama wajib diisi")
            return
        }
        // PIN tidak dipakai lagi; nilai lama dipertahankan / dibuat unik internal
        // hanya agar skema database, backup, dan sinkronisasi lama tetap kompatibel.
        val pin = existing?.pin ?: generateSequence { (100000..999999).random().toString() }
            .first { candidate -> employees.value.none { it.pin == candidate } }
        viewModelScope.launch {
            val emp = EmployeeEntity(
                id = existing?.id ?: "emp_${UUID.randomUUID()}",
                name = name.trim(),
                pin = pin,
                role = role,
                active = active
            )
            repository.saveEmployee(emp, actor)
            showMessage("Karyawan ${emp.name} tersimpan")
            autoSyncIfEnabled()
        }
    }

    fun updateStoreInfo(storeName: String, storeAddress: String, storePhone: String) {
        viewModelScope.launch {
            val current = settings.value
            repository.updateSettings(
                current.copy(
                    storeName = storeName.ifBlank { "Toko Sembako Berkah" },
                    storeAddress = storeAddress,
                    storePhone = storePhone
                )
            )
            showMessage("Identitas toko diperbarui")
        }
    }


    fun setReportPeriod(period: ReportPeriod) {
        _uiState.update { it.copy(reportPeriod = period) }
    }

    // --- Backup & Restore JSON ---

    suspend fun exportBackupJson(): String = repository.exportBackupJson()

    fun importBackupJson(json: String) {
        val actor = _uiState.value.currentUser ?: return
        viewModelScope.launch {
            repository.importBackupJson(json, actor)
                .onSuccess { showMessage("Data berhasil dipulihkan dari Backup JSON") }
                .onFailure { err -> showMessage(err.localizedMessage ?: "Gagal memulihkan backup") }
        }
    }

    fun buildFinancialCsv(): String {
        val period = _uiState.value.reportPeriod
        val startMillis = periodStartMillis(period)
        val filteredTx = transactions.value.filter { it.timestampMillis >= startMillis }
        val filteredExp = expenses.value.filter { it.timestampMillis >= startMillis }
        val filteredPayments = kasbonPayments.value.filter { it.timestampMillis >= startMillis }

        val totalOmzet = filteredTx.sumOf { it.totalAmount }
        val totalCost = filteredTx.sumOf { it.totalCost }
        val grossProfit = totalOmzet - totalCost
        val totalExpenses = filteredExp.sumOf { it.amount }
        val cashSales = filteredTx.filter { it.paymentMethod == "TUNAI" || it.paymentMethod == "QRIS" }
            .sumOf { it.totalAmount }
        val kasbonCashIn = filteredPayments.sumOf { it.amount }
        val netCashBalance = (cashSales + kasbonCashIn) - totalExpenses
        val totalUnpaidKasbon = kasbonCustomers.value.sumOf { it.totalDebt }

        return repository.buildFinancialCsv(
            periodLabel = period.label.uppercase(),
            transactions = filteredTx,
            expenses = filteredExp,
            kasbonCustomers = kasbonCustomers.value,
            totalOmzet = totalOmzet,
            grossProfit = grossProfit,
            totalExpenses = totalExpenses,
            netCashBalance = netCashBalance,
            totalUnpaidKasbon = totalUnpaidKasbon
        )
    }

    fun periodStartMillis(period: ReportPeriod): Long = when (period) {
        ReportPeriod.DAILY -> Formatters.startOfTodayMillis()
        ReportPeriod.WEEKLY -> Formatters.startOfWeekMillis()
        ReportPeriod.MONTHLY -> Formatters.startOfMonthMillis()
    }

    fun computeTop5Products(period: ReportPeriod): List<TopProductStat> {
        val start = periodStartMillis(period)
        val items = transactionItems.value.filter { it.timestampMillis >= start }
        return items.groupBy { it.productId }
            .map { (prodId, group) ->
                val first = group.first()
                TopProductStat(
                    productId = prodId,
                    productName = first.productName,
                    unit = first.unit,
                    totalQuantity = group.sumOf { it.quantity },
                    totalRevenue = group.sumOf { it.subtotal }
                )
            }
            .sortedByDescending { it.totalQuantity }
            .take(5)
    }

    // --- Cloud Sync & Conflict Handling ---

    fun setCloudSyncMode(enabled: Boolean) {
        viewModelScope.launch {
            val current = settings.value
            repository.updateSettings(current.copy(cloudSyncEnabled = enabled))
            if (enabled) {
                if (Firebase.auth.currentUser == null) {
                    _uiState.update {
                        it.copy(
                            showGoogleSignInPrompt = true,
                            syncStatusMessage = "Masuk dengan Google untuk mengaktifkan sinkronisasi cloud"
                        )
                    }
                } else {
                    syncNow()
                }
            } else {
                _uiState.update {
                    it.copy(
                        showGoogleSignInPrompt = false,
                        syncStatusMessage = "Mode Offline (Lokal) aktif"
                    )
                }
            }
        }
    }

    fun dismissGoogleSignInPrompt() {
        _uiState.update { it.copy(showGoogleSignInPrompt = false) }
    }

    fun setConflictStrategy(policy: ConflictResolutionPolicy) {
        viewModelScope.launch {
            val current = settings.value
            repository.updateSettings(current.copy(conflictStrategy = policy.code))
            showMessage("Aturan konflik diatur ke: ${policy.label}")
        }
    }

    private fun autoSyncIfEnabled() {
        if (settings.value.cloudSyncEnabled && Firebase.auth.currentUser != null) {
            syncNow(silent = true)
        }
    }

    fun syncNow(silent: Boolean = false) {
        if (Firebase.auth.currentUser == null) {
            if (!silent) {
                _uiState.update {
                    it.copy(
                        showGoogleSignInPrompt = true,
                        snackbarMessage = "Masuk dengan akun Google terlebih dahulu untuk sinkronisasi cloud"
                    )
                }
            }
            return
        }
        val policy = ConflictResolutionPolicy.entries
            .firstOrNull { it.code == settings.value.conflictStrategy }
            ?: ConflictResolutionPolicy.LWW

        viewModelScope.launch {
            _uiState.update { it.copy(isSyncing = true) }
            val result = cloudSyncManager.synchronize(policy)
            result.onSuccess { summary ->
                val statusMsg = buildString {
                    append("Sinkronisasi selesai: ${summary.pushedCount} unggah, ${summary.pulledCount} unduh")
                    if (summary.autoResolvedConflicts > 0) {
                        append(", ${summary.autoResolvedConflicts} konflik diselesaikan")
                    }
                    if (summary.pendingConflicts.isNotEmpty()) {
                        append(", ${summary.pendingConflicts.size} perlu pilihan manual")
                    }
                }
                _uiState.update {
                    it.copy(
                        isSyncing = false,
                        syncStatusMessage = statusMsg,
                        pendingConflicts = summary.pendingConflicts,
                        snackbarMessage = if (!silent || summary.pendingConflicts.isNotEmpty()) statusMsg else it.snackbarMessage
                    )
                }
                _uiState.value.currentUser?.let { actor ->
                    repository.logActivity(actor.name, actor.role, "SYNC", statusMsg)
                }
            }.onFailure { err ->
                val msg = "Sinkronisasi gagal: ${err.localizedMessage ?: "Periksa koneksi internet"}"
                _uiState.update {
                    it.copy(
                        isSyncing = false,
                        syncStatusMessage = msg,
                        snackbarMessage = if (!silent) msg else it.snackbarMessage
                    )
                }
            }
        }
    }

    fun resolveConflict(conflict: SyncConflict, chooseLocal: Boolean) {
        viewModelScope.launch {
            try {
                if (chooseLocal) conflict.applyLocalToCloud() else conflict.applyCloudToLocal()
                _uiState.update { state ->
                    state.copy(
                        pendingConflicts = state.pendingConflicts.filterNot { it.id == conflict.id },
                        snackbarMessage = "Konflik '${conflict.entityTitle}' diselesaikan (${if (chooseLocal) "Data Lokal" else "Data Cloud"})"
                    )
                }
            } catch (e: Exception) {
                showMessage("Gagal menyelesaikan konflik: ${e.localizedMessage}")
            }
        }
    }

    fun resolveAllConflictsWithNewest() {
        val list = _uiState.value.pendingConflicts
        if (list.isEmpty()) return
        viewModelScope.launch {
            list.forEach { conflict ->
                try {
                    if (conflict.localUpdatedAt >= conflict.cloudUpdatedAt) {
                        conflict.applyLocalToCloud()
                    } else {
                        conflict.applyCloudToLocal()
                    }
                } catch (_: Exception) {
                }
            }
            _uiState.update {
                it.copy(
                    pendingConflicts = emptyList(),
                    snackbarMessage = "Semua konflik diselesaikan dengan data terbaru"
                )
            }
        }
    }

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val appContext = context.applicationContext
                val db = AppDatabase.getInstance(appContext)
                val repo = PosRepository(db)
                val sync = CloudSyncManager(appContext, db)
                PosViewModel(repo, sync)
            }
        }
    }
}
