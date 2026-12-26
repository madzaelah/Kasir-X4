package com.example.data.repository

import androidx.room.withTransaction
import com.example.data.local.AppDatabase
import com.example.data.local.SeedData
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
import com.example.util.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.roundToLong

data class CartItem(
    val product: ProductEntity,
    val quantity: Double,
    val orderUnit: String = product.unit
) {
    val isBulkUnit: Boolean
        get() = orderUnit.lowercase() in listOf("karton", "dus", "ball") && !orderUnit.equals(product.unit, ignoreCase = true)
    val isWholesaleApplied: Boolean
        get() = product.minWholesaleQty > 0.0 &&
            product.wholesalePrice > 0L &&
            quantity >= product.minWholesaleQty

    val isPackUnit: Boolean
        get() = product.packQty > 0.0 && product.packUnit.isNotBlank() &&
            orderUnit.equals(product.packUnit, ignoreCase = true) &&
            !orderUnit.equals(product.unit, ignoreCase = true)
    val stockDelta: Double
        get() = if (isPackUnit) quantity * product.packQty else quantity
    val effectiveUnitPrice: Long
        get() = when {
            isPackUnit && product.packPrice > 0L -> product.packPrice
            isWholesaleApplied || (isBulkUnit && product.wholesalePrice > 0L) -> product.wholesalePrice
            else -> product.sellPrice
        }

    val subtotal: Long
        get() = (effectiveUnitPrice * quantity).roundToLong()

    val wholesaleSavings: Long
        get() = if (isWholesaleApplied) {
            ((product.sellPrice - product.wholesalePrice) * quantity).roundToLong().coerceAtLeast(0L)
        } else 0L
}

class PosRepository(private val db: AppDatabase) {

    val activeProducts: Flow<List<ProductEntity>> = db.productDao().observeActiveProducts()
    val allProducts: Flow<List<ProductEntity>> = db.productDao().observeAllProducts()
    val employees: Flow<List<EmployeeEntity>> = db.employeeDao().observeEmployees()
    val transactions: Flow<List<TransactionEntity>> = db.transactionDao().observeAllTransactions()
    val transactionItems: Flow<List<TransactionItemEntity>> = db.transactionDao().observeAllTransactionItems()
    val kasbonCustomers: Flow<List<KasbonCustomerEntity>> = db.kasbonDao().observeCustomers()
    val kasbonPayments: Flow<List<KasbonPaymentEntity>> = db.kasbonDao().observePayments()
    val stockMovements: Flow<List<StockMovementEntity>> = db.stockMovementDao().observeMovements()
    val expenses: Flow<List<ExpenseEntity>> = db.expenseDao().observeExpenses()
    val activityLogs: Flow<List<ActivityLogEntity>> = db.activityLogDao().observeLogs()
    val orderNotes: Flow<List<OrderNoteEntity>> = db.orderNoteDao().observeNotes()
    val settings: Flow<StoreSettingsEntity> = db.storeSettingsDao().observeSettings()
        .map { it ?: StoreSettingsEntity() }

    suspend fun ensureSeeded() {
        val now = System.currentTimeMillis()
        if (db.employeeDao().getAllEmployeesOnce().isEmpty()) {
            db.employeeDao().upsertAll(SeedData.defaultEmployees(now))
        }
        if (db.productDao().getAllProductsOnce().isEmpty()) {
            db.productDao().upsertAll(SeedData.defaultProducts(now))
        }
        if (db.storeSettingsDao().getSettingsOnce() == null) {
            db.storeSettingsDao().upsertSettings(StoreSettingsEntity(updatedAtMillis = now))
        }
    }

    // Tanpa PIN: sesi otomatis memakai Owner aktif (atau karyawan aktif pertama).
    // Kolom pin di database dipertahankan agar data lama, backup, dan sinkronisasi tetap kompatibel.
    suspend fun defaultUser(): EmployeeEntity {
        val all = db.employeeDao().getAllEmployeesOnce()
        val picked = all.firstOrNull { it.active && it.role == "OWNER" }
            ?: all.firstOrNull { it.active }
            ?: all.firstOrNull { it.role == "OWNER" }
            ?: all.firstOrNull()
        if (picked != null) return picked.copy(role = "OWNER", active = true)
        val owner = SeedData.defaultEmployees(System.currentTimeMillis()).first()
        db.employeeDao().upsertEmployee(owner)
        return owner
    }

    suspend fun logActivity(actorName: String, actorRole: String, action: String, description: String) {
        db.activityLogDao().insertLog(
            ActivityLogEntity(
                id = "log_${UUID.randomUUID()}",
                actorName = actorName,
                actorRole = actorRole,
                action = action,
                description = description,
                timestampMillis = System.currentTimeMillis()
            )
        )
    }

    suspend fun saveProduct(product: ProductEntity, actor: EmployeeEntity) {
        val now = System.currentTimeMillis()
        val existing = db.productDao().getProductById(product.id)
        db.productDao().upsertProduct(product.copy(updatedAtMillis = now))
        logActivity(
            actor.name,
            actor.role,
            "PRODUK",
            if (existing == null) "Menambah produk: ${product.name}" else "Mengubah produk: ${product.name}"
        )
    }

    suspend fun deleteProduct(product: ProductEntity, actor: EmployeeEntity) {
        db.productDao().deleteProductById(product.id)
        logActivity(actor.name, actor.role, "PRODUK", "Menghapus produk: ${product.name}")
    }

    suspend fun restockProduct(
        product: ProductEntity,
        addedQty: Double,
        costPerUnit: Long,
        supplierOrNote: String,
        actor: EmployeeEntity,
        unit: String = product.unit
    ) {
        val now = System.currentTimeMillis()
        db.withTransaction {
            val latest = db.productDao().getProductById(product.id) ?: product
            val baseQty = if (latest.packQty > 0.0 && unit.equals(latest.packUnit, ignoreCase = true) &&
                !unit.equals(latest.unit, ignoreCase = true)) addedQty * latest.packQty else addedQty
            val updated = latest.copy(
                stock = latest.stock + baseQty,
                costPrice = if (costPerUnit > 0L) costPerUnit else latest.costPrice,
                updatedAtMillis = now
            )
            db.productDao().upsertProduct(updated)
            db.stockMovementDao().insertMovement(
                StockMovementEntity(
                    id = "stk_${UUID.randomUUID()}",
                    productId = latest.id,
                    productName = latest.name,
                    type = "RESTOCK",
                    quantityDelta = baseQty,
                    unit = latest.unit,
                    costPerUnit = costPerUnit,
                    supplierOrNote = supplierOrNote.ifBlank { "Kulakan rutin" },
                    actorName = actor.name,
                    timestampMillis = now
                )
            )
        }
        logActivity(
            actor.name,
            actor.role,
            "RESTOCK",
            "Stok masuk ${Formatters.formatQty(addedQty)} $unit ${product.name}"
        )
    }

    suspend fun completeCheckout(
        cartItems: List<CartItem>,
        paymentMethod: String,
        paidAmount: Long,
        customerNameInput: String,
        cashier: EmployeeEntity,
        discountAmount: Long = 0L
    ): Result<Pair<TransactionEntity, List<TransactionItemEntity>>> = withContext(Dispatchers.IO) {
        try {
            val now = System.currentTimeMillis()
            val txId = "tx_${UUID.randomUUID()}"
            val invoiceNumber = "INV-${Formatters.formatInvoiceDate(now)}-${(now % 10000).toString().padStart(4, '0')}"
            val totalAmount = (cartItems.sumOf { it.subtotal } - discountAmount.coerceIn(0L, cartItems.sumOf { it.subtotal })).coerceAtLeast(0L)
            val totalCost = cartItems.sumOf { (it.product.costPrice * it.stockDelta).roundToLong() }
            val changeAmount = if (paymentMethod == "TUNAI") (paidAmount - totalAmount).coerceAtLeast(0L) else 0L
            val actualPaid = when (paymentMethod) {
                "TUNAI" -> paidAmount
                "QRIS" -> totalAmount
                else -> 0L
            }

            var resolvedCustomerId = ""
            val trimmedCustomer = customerNameInput.trim()

            lateinit var savedTx: TransactionEntity
            lateinit var savedItems: List<TransactionItemEntity>

            db.withTransaction {
                if (paymentMethod == "KASBON") {
                    require(trimmedCustomer.isNotBlank()) { "Nama pelanggan wajib diisi untuk Kasbon" }
                    val existingCust = db.kasbonDao().findCustomerByName(trimmedCustomer)
                    if (existingCust != null) {
                        resolvedCustomerId = existingCust.id
                        db.kasbonDao().upsertCustomer(
                            existingCust.copy(
                                totalDebt = existingCust.totalDebt + totalAmount,
                                updatedAtMillis = now
                            )
                        )
                    } else {
                        resolvedCustomerId = "cust_${UUID.randomUUID()}"
                        db.kasbonDao().upsertCustomer(
                            KasbonCustomerEntity(
                                id = resolvedCustomerId,
                                name = trimmedCustomer,
                                phone = "",
                                totalDebt = totalAmount,
                                updatedAtMillis = now
                            )
                        )
                    }
                }

                savedTx = TransactionEntity(
                    id = txId,
                    invoiceNumber = invoiceNumber,
                    timestampMillis = now,
                    cashierId = cashier.id,
                    cashierName = cashier.name,
                    paymentMethod = paymentMethod,
                    customerName = trimmedCustomer,
                    customerId = resolvedCustomerId,
                    totalAmount = totalAmount,
                    totalCost = totalCost,
                    paidAmount = actualPaid,
                    changeAmount = changeAmount,
                    updatedAtMillis = now
                )

                savedItems = cartItems.map { item ->
                    TransactionItemEntity(
                        id = "item_${UUID.randomUUID()}",
                        transactionId = txId,
                        productId = item.product.id,
                        productName = item.product.name,
                        unit = item.orderUnit,
                        quantity = item.quantity,
                        unitPrice = item.effectiveUnitPrice,
                        costPrice = item.product.costPrice,
                        wholesaleApplied = item.isWholesaleApplied,
                        regularUnitPrice = item.product.sellPrice,
                        subtotal = item.subtotal,
                        timestampMillis = now
                    )
                }

                db.transactionDao().insertTransaction(savedTx)
                db.transactionDao().insertTransactionItems(savedItems)

                cartItems.forEach { item ->
                    val latest = db.productDao().getProductById(item.product.id) ?: item.product
                    val newStock = (latest.stock - item.stockDelta).coerceAtLeast(0.0)
                    db.productDao().upsertProduct(
                        latest.copy(stock = newStock, updatedAtMillis = now)
                    )
                    db.stockMovementDao().insertMovement(
                        StockMovementEntity(
                            id = "stk_${UUID.randomUUID()}",
                            productId = latest.id,
                            productName = latest.name,
                            type = "SALE",
                            quantityDelta = -item.stockDelta,
                            unit = latest.unit,
                            costPerUnit = latest.costPrice,
                            supplierOrNote = "Penjualan $invoiceNumber",
                            actorName = cashier.name,
                            timestampMillis = now
                        )
                    )
                }
            }

            logActivity(
                cashier.name,
                cashier.role,
                "TRANSAKSI",
                "$invoiceNumber ($paymentMethod) sebesar ${Formatters.formatRupiah(totalAmount)}"
            )

            Result.success(savedTx to savedItems)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getTransactionItems(txId: String): List<TransactionItemEntity> {
        return db.transactionDao().getItemsForTransaction(txId)
    }

    suspend fun payKasbon(
        customer: KasbonCustomerEntity,
        amount: Long,
        note: String,
        cashier: EmployeeEntity
    ): Result<Unit> {
        return try {
            require(amount > 0L) { "Nominal pembayaran harus lebih dari Rp0" }
            val now = System.currentTimeMillis()
            val actualPay = amount.coerceAtMost(customer.totalDebt)
            val remaining = (customer.totalDebt - actualPay).coerceAtLeast(0L)
            val type = if (remaining == 0L) "LUNAS" else "CICIL"

            db.withTransaction {
                val latest = db.kasbonDao().getCustomerById(customer.id) ?: customer
                db.kasbonDao().upsertCustomer(
                    latest.copy(
                        totalDebt = (latest.totalDebt - actualPay).coerceAtLeast(0L),
                        updatedAtMillis = now
                    )
                )
                db.kasbonDao().insertPayment(
                    KasbonPaymentEntity(
                        id = "pay_${UUID.randomUUID()}",
                        customerId = latest.id,
                        customerName = latest.name,
                        amount = actualPay,
                        paymentType = type,
                        cashierName = cashier.name,
                        note = note.ifBlank { if (type == "LUNAS") "Pelunasan kasbon" else "Cicilan kasbon" },
                        timestampMillis = now
                    )
                )
            }
            logActivity(
                cashier.name,
                cashier.role,
                "KASBON",
                "$type ${customer.name} sebesar ${Formatters.formatRupiah(actualPay)}"
            )
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun addKasbonCustomer(name: String, phone: String, actor: EmployeeEntity): KasbonCustomerEntity {
        val now = System.currentTimeMillis()
        val existing = db.kasbonDao().findCustomerByName(name.trim())
        if (existing != null) return existing
        val created = KasbonCustomerEntity(
            id = "cust_${UUID.randomUUID()}",
            name = name.trim(),
            phone = phone.trim(),
            totalDebt = 0L,
            updatedAtMillis = now
        )
        db.kasbonDao().upsertCustomer(created)
        logActivity(actor.name, actor.role, "KASBON", "Menambah pelanggan kasbon: ${created.name}")
        return created
    }

    suspend fun addExpense(
        title: String,
        amount: Long,
        category: String,
        note: String,
        actor: EmployeeEntity
    ) {
        val now = System.currentTimeMillis()
        val expense = ExpenseEntity(
            id = "exp_${UUID.randomUUID()}",
            title = title.trim(),
            amount = amount,
            category = category,
            note = note.trim(),
            cashierName = actor.name,
            timestampMillis = now,
            updatedAtMillis = now
        )
        db.expenseDao().upsertExpense(expense)
        logActivity(
            actor.name,
            actor.role,
            "PENGELUARAN",
            "${expense.title} (${expense.category}) sebesar ${Formatters.formatRupiah(amount)}"
        )
    }

    suspend fun deleteExpense(expense: ExpenseEntity, actor: EmployeeEntity) {
        db.expenseDao().deleteExpenseById(expense.id)
        logActivity(actor.name, actor.role, "PENGELUARAN", "Menghapus pengeluaran: ${expense.title}")
    }

    suspend fun saveOrderNote(note: OrderNoteEntity, isEdit: Boolean, actor: EmployeeEntity) {
        db.orderNoteDao().upsertNote(note)
        logActivity(
            actor.name,
            actor.role,
            "CATATAN",
            if (isEdit) "Mengubah catatan: ${note.title}" else "Menambah catatan (${note.category}): ${note.title}"
        )
    }

    suspend fun toggleOrderNoteDone(note: OrderNoteEntity, actor: EmployeeEntity) {
        val now = System.currentTimeMillis()
        val nextDone = !note.isDone
        db.orderNoteDao().upsertNote(note.copy(isDone = nextDone, updatedAtMillis = now))
        logActivity(
            actor.name,
            actor.role,
            "CATATAN",
            if (nextDone) "Menyelesaikan catatan: ${note.title}" else "Mengaktifkan ulang catatan: ${note.title}"
        )
    }

    suspend fun deleteOrderNote(note: OrderNoteEntity, actor: EmployeeEntity) {
        db.orderNoteDao().deleteNoteById(note.id)
        logActivity(actor.name, actor.role, "CATATAN", "Menghapus catatan: ${note.title}")
    }

    suspend fun saveEmployee(employee: EmployeeEntity, actor: EmployeeEntity) {
        val now = System.currentTimeMillis()
        db.employeeDao().upsertEmployee(employee.copy(updatedAtMillis = now))
        logActivity(actor.name, actor.role, "KARYAWAN", "Menyimpan akun ${employee.name} (${employee.role})")
    }

    suspend fun updateSettings(settings: StoreSettingsEntity) {
        db.storeSettingsDao().upsertSettings(settings.copy(updatedAtMillis = System.currentTimeMillis()))
    }

    suspend fun exportBackupJson(): String = withContext(Dispatchers.IO) {
        val root = JSONObject()
        root.put("version", 2)
        root.put("exportedAt", System.currentTimeMillis())

        val settings = db.storeSettingsDao().getSettingsOnce() ?: StoreSettingsEntity()
        root.put("settings", JSONObject().apply {
            put("storeName", settings.storeName)
            put("storeAddress", settings.storeAddress)
            put("storePhone", settings.storePhone)
            put("conflictStrategy", settings.conflictStrategy)
            put("showDemoAccounts", settings.showDemoAccounts)
        })

        root.put("products", JSONArray().apply {
            db.productDao().getAllProductsOnce().forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id)
                    put("name", p.name)
                    put("barcode", p.barcode)
                    put("category", p.category)
                    put("unit", p.unit)
                    put("costPrice", p.costPrice)
                    put("sellPrice", p.sellPrice)
                    put("minWholesaleQty", p.minWholesaleQty)
                    put("wholesalePrice", p.wholesalePrice)
                    put("stock", p.stock)
                    put("minStock", p.minStock)
                    put("photoPath", p.photoPath)
                    put("active", p.active)
                    put("updatedAtMillis", p.updatedAtMillis)
                })
            }
        })

        root.put("employees", JSONArray().apply {
            db.employeeDao().getAllEmployeesOnce().forEach { e ->
                put(JSONObject().apply {
                    put("id", e.id)
                    put("name", e.name)
                    put("pin", e.pin)
                    put("role", e.role)
                    put("active", e.active)
                    put("updatedAtMillis", e.updatedAtMillis)
                })
            }
        })

        root.put("transactions", JSONArray().apply {
            db.transactionDao().getAllTransactionsOnce().forEach { t ->
                put(JSONObject().apply {
                    put("id", t.id)
                    put("invoiceNumber", t.invoiceNumber)
                    put("timestampMillis", t.timestampMillis)
                    put("cashierId", t.cashierId)
                    put("cashierName", t.cashierName)
                    put("paymentMethod", t.paymentMethod)
                    put("customerName", t.customerName)
                    put("customerId", t.customerId)
                    put("totalAmount", t.totalAmount)
                    put("totalCost", t.totalCost)
                    put("paidAmount", t.paidAmount)
                    put("changeAmount", t.changeAmount)
                    put("updatedAtMillis", t.updatedAtMillis)
                })
            }
        })

        root.put("transaction_items", JSONArray().apply {
            db.transactionDao().getAllTransactionItemsOnce().forEach { i ->
                put(JSONObject().apply {
                    put("id", i.id)
                    put("transactionId", i.transactionId)
                    put("productId", i.productId)
                    put("productName", i.productName)
                    put("unit", i.unit)
                    put("quantity", i.quantity)
                    put("unitPrice", i.unitPrice)
                    put("costPrice", i.costPrice)
                    put("wholesaleApplied", i.wholesaleApplied)
                    put("regularUnitPrice", i.regularUnitPrice)
                    put("subtotal", i.subtotal)
                    put("timestampMillis", i.timestampMillis)
                })
            }
        })

        root.put("kasbon_customers", JSONArray().apply {
            db.kasbonDao().getAllCustomersOnce().forEach { c ->
                put(JSONObject().apply {
                    put("id", c.id)
                    put("name", c.name)
                    put("phone", c.phone)
                    put("totalDebt", c.totalDebt)
                    put("updatedAtMillis", c.updatedAtMillis)
                })
            }
        })

        root.put("kasbon_payments", JSONArray().apply {
            db.kasbonDao().getAllPaymentsOnce().forEach { p ->
                put(JSONObject().apply {
                    put("id", p.id)
                    put("customerId", p.customerId)
                    put("customerName", p.customerName)
                    put("amount", p.amount)
                    put("paymentType", p.paymentType)
                    put("cashierName", p.cashierName)
                    put("note", p.note)
                    put("timestampMillis", p.timestampMillis)
                })
            }
        })

        root.put("stock_movements", JSONArray().apply {
            db.stockMovementDao().getAllMovementsOnce().forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id)
                    put("productId", s.productId)
                    put("productName", s.productName)
                    put("type", s.type)
                    put("quantityDelta", s.quantityDelta)
                    put("unit", s.unit)
                    put("costPerUnit", s.costPerUnit)
                    put("supplierOrNote", s.supplierOrNote)
                    put("actorName", s.actorName)
                    put("timestampMillis", s.timestampMillis)
                })
            }
        })

        root.put("expenses", JSONArray().apply {
            db.expenseDao().getAllExpensesOnce().forEach { ex ->
                put(JSONObject().apply {
                    put("id", ex.id)
                    put("title", ex.title)
                    put("amount", ex.amount)
                    put("category", ex.category)
                    put("note", ex.note)
                    put("cashierName", ex.cashierName)
                    put("timestampMillis", ex.timestampMillis)
                    put("updatedAtMillis", ex.updatedAtMillis)
                })
            }
        })

        root.put("order_notes", JSONArray().apply {
            db.orderNoteDao().getAllNotesOnce().forEach { n ->
                put(JSONObject().apply {
                    put("id", n.id)
                    put("title", n.title)
                    put("category", n.category)
                    put("scheduleTime", n.scheduleTime)
                    put("detail", n.detail)
                    put("isDone", n.isDone)
                    put("authorName", n.authorName)
                    put("createdAtMillis", n.createdAtMillis)
                    put("updatedAtMillis", n.updatedAtMillis)
                })
            }
        })

        root.toString(2)
    }

    suspend fun importBackupJson(jsonString: String, actor: EmployeeEntity): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val root = JSONObject(jsonString)
            val products = mutableListOf<ProductEntity>()
            root.optJSONArray("products")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    products.add(
                        ProductEntity(
                            id = o.getString("id"),
                            name = o.getString("name"),
                            barcode = o.optString("barcode", ""),
                            category = o.getString("category"),
                            unit = o.getString("unit"),
                            costPrice = o.getLong("costPrice"),
                            sellPrice = o.getLong("sellPrice"),
                            minWholesaleQty = o.optDouble("minWholesaleQty", 0.0),
                            wholesalePrice = o.optLong("wholesalePrice", 0L),
                            stock = o.getDouble("stock"),
                            minStock = o.optDouble("minStock", 0.0),
                            photoPath = o.optString("photoPath", ""),
                            active = o.optBoolean("active", true),
                            updatedAtMillis = o.optLong("updatedAtMillis", System.currentTimeMillis())
                        )
                    )
                }
            }

            val employees = mutableListOf<EmployeeEntity>()
            root.optJSONArray("employees")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    employees.add(
                        EmployeeEntity(
                            id = o.getString("id"),
                            name = o.getString("name"),
                            pin = o.getString("pin"),
                            role = o.getString("role"),
                            active = o.optBoolean("active", true),
                            updatedAtMillis = o.optLong("updatedAtMillis", System.currentTimeMillis())
                        )
                    )
                }
            }

            val transactions = mutableListOf<TransactionEntity>()
            root.optJSONArray("transactions")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    transactions.add(
                        TransactionEntity(
                            id = o.getString("id"),
                            invoiceNumber = o.getString("invoiceNumber"),
                            timestampMillis = o.getLong("timestampMillis"),
                            cashierId = o.optString("cashierId", ""),
                            cashierName = o.getString("cashierName"),
                            paymentMethod = o.getString("paymentMethod"),
                            customerName = o.optString("customerName", ""),
                            customerId = o.optString("customerId", ""),
                            totalAmount = o.getLong("totalAmount"),
                            totalCost = o.getLong("totalCost"),
                            paidAmount = o.optLong("paidAmount", 0L),
                            changeAmount = o.optLong("changeAmount", 0L),
                            updatedAtMillis = o.optLong("updatedAtMillis", System.currentTimeMillis())
                        )
                    )
                }
            }

            val txItems = mutableListOf<TransactionItemEntity>()
            root.optJSONArray("transaction_items")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    txItems.add(
                        TransactionItemEntity(
                            id = o.getString("id"),
                            transactionId = o.getString("transactionId"),
                            productId = o.getString("productId"),
                            productName = o.getString("productName"),
                            unit = o.getString("unit"),
                            quantity = o.getDouble("quantity"),
                            unitPrice = o.getLong("unitPrice"),
                            costPrice = o.optLong("costPrice", 0L),
                            wholesaleApplied = o.optBoolean("wholesaleApplied", false),
                            regularUnitPrice = o.optLong("regularUnitPrice", o.getLong("unitPrice")),
                            subtotal = o.getLong("subtotal"),
                            timestampMillis = o.optLong("timestampMillis", 0L)
                        )
                    )
                }
            }

            val customers = mutableListOf<KasbonCustomerEntity>()
            root.optJSONArray("kasbon_customers")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    customers.add(
                        KasbonCustomerEntity(
                            id = o.getString("id"),
                            name = o.getString("name"),
                            phone = o.optString("phone", ""),
                            totalDebt = o.getLong("totalDebt"),
                            updatedAtMillis = o.optLong("updatedAtMillis", System.currentTimeMillis())
                        )
                    )
                }
            }

            val payments = mutableListOf<KasbonPaymentEntity>()
            root.optJSONArray("kasbon_payments")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    payments.add(
                        KasbonPaymentEntity(
                            id = o.getString("id"),
                            customerId = o.getString("customerId"),
                            customerName = o.getString("customerName"),
                            amount = o.getLong("amount"),
                            paymentType = o.getString("paymentType"),
                            cashierName = o.getString("cashierName"),
                            note = o.optString("note", ""),
                            timestampMillis = o.getLong("timestampMillis")
                        )
                    )
                }
            }

            val movements = mutableListOf<StockMovementEntity>()
            root.optJSONArray("stock_movements")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    movements.add(
                        StockMovementEntity(
                            id = o.getString("id"),
                            productId = o.getString("productId"),
                            productName = o.getString("productName"),
                            type = o.getString("type"),
                            quantityDelta = o.getDouble("quantityDelta"),
                            unit = o.getString("unit"),
                            costPerUnit = o.optLong("costPerUnit", 0L),
                            supplierOrNote = o.optString("supplierOrNote", ""),
                            actorName = o.getString("actorName"),
                            timestampMillis = o.getLong("timestampMillis")
                        )
                    )
                }
            }

            val expensesList = mutableListOf<ExpenseEntity>()
            root.optJSONArray("expenses")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    expensesList.add(
                        ExpenseEntity(
                            id = o.getString("id"),
                            title = o.getString("title"),
                            amount = o.getLong("amount"),
                            category = o.getString("category"),
                            note = o.optString("note", ""),
                            cashierName = o.getString("cashierName"),
                            timestampMillis = o.getLong("timestampMillis"),
                            updatedAtMillis = o.optLong("updatedAtMillis", System.currentTimeMillis())
                        )
                    )
                }
            }

            val notesList = mutableListOf<OrderNoteEntity>()
            root.optJSONArray("order_notes")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    notesList.add(
                        OrderNoteEntity(
                            id = o.getString("id"),
                            title = o.getString("title"),
                            category = o.optString("category", "KIRIM BARANG"),
                            scheduleTime = o.optString("scheduleTime", ""),
                            detail = o.optString("detail", ""),
                            isDone = o.optBoolean("isDone", false),
                            authorName = o.optString("authorName", actor.name),
                            createdAtMillis = o.optLong("createdAtMillis", System.currentTimeMillis()),
                            updatedAtMillis = o.optLong("updatedAtMillis", System.currentTimeMillis())
                        )
                    )
                }
            }

            db.withTransaction {
                if (products.isNotEmpty()) {
                    db.productDao().clearAll()
                    db.productDao().upsertAll(products)
                }
                if (employees.isNotEmpty()) {
                    db.employeeDao().clearAll()
                    db.employeeDao().upsertAll(employees)
                }
                db.transactionDao().clearTransactions()
                db.transactionDao().clearTransactionItems()
                if (transactions.isNotEmpty()) db.transactionDao().insertTransactions(transactions)
                if (txItems.isNotEmpty()) db.transactionDao().insertTransactionItems(txItems)

                db.kasbonDao().clearCustomers()
                db.kasbonDao().clearPayments()
                if (customers.isNotEmpty()) db.kasbonDao().upsertCustomers(customers)
                if (payments.isNotEmpty()) db.kasbonDao().insertPayments(payments)

                db.stockMovementDao().clearAll()
                if (movements.isNotEmpty()) db.stockMovementDao().insertMovements(movements)

                db.expenseDao().clearAll()
                if (expensesList.isNotEmpty()) db.expenseDao().upsertAll(expensesList)

                db.orderNoteDao().clearAll()
                if (notesList.isNotEmpty()) db.orderNoteDao().upsertAll(notesList)

                root.optJSONObject("settings")?.let { s ->
                    val current = db.storeSettingsDao().getSettingsOnce() ?: StoreSettingsEntity()
                    db.storeSettingsDao().upsertSettings(
                        current.copy(
                            storeName = s.optString("storeName", current.storeName),
                            storeAddress = s.optString("storeAddress", current.storeAddress),
                            storePhone = s.optString("storePhone", current.storePhone),
                            conflictStrategy = s.optString("conflictStrategy", current.conflictStrategy),
                            showDemoAccounts = s.optBoolean("showDemoAccounts", current.showDemoAccounts),
                            updatedAtMillis = System.currentTimeMillis()
                        )
                    )
                }
            }

            logActivity(actor.name, actor.role, "BACKUP", "Memulihkan data toko dari file JSON")
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(IllegalArgumentException("File backup JSON tidak valid: ${e.localizedMessage}"))
        }
    }

    fun buildFinancialCsv(
        periodLabel: String,
        transactions: List<TransactionEntity>,
        expenses: List<ExpenseEntity>,
        kasbonCustomers: List<KasbonCustomerEntity>,
        totalOmzet: Long,
        grossProfit: Long,
        totalExpenses: Long,
        netCashBalance: Long,
        totalUnpaidKasbon: Long
    ): String {
        val sb = StringBuilder()
        // UTF-8 BOM for Microsoft Excel compatibility
        sb.append('\uFEFF')
        sb.appendLine("LAPORAN KEUANGAN KASIR X - PERIODE $periodLabel")
        sb.appendLine("Ringkasan,Nominal (Rp)")
        sb.appendLine("Total Omzet,$totalOmzet")
        sb.appendLine("Estimasi Laba Kotor,$grossProfit")
        sb.appendLine("Total Pengeluaran,$totalExpenses")
        sb.appendLine("Saldo Kas Bersih,$netCashBalance")
        sb.appendLine("Total Kasbon Belum Lunas,$totalUnpaidKasbon")
        sb.appendLine()
        sb.appendLine("DAFTAR TRANSAKSI")
        sb.appendLine("No Invoice,Tanggal,Kasir,Metode,Pelanggan,Total Belanja,Total HPP")
        transactions.forEach { tx ->
            sb.appendLine(
                "${csvEscape(tx.invoiceNumber)},${csvEscape(Formatters.formatDateTime(tx.timestampMillis))},${csvEscape(tx.cashierName)},${csvEscape(tx.paymentMethod)},${csvEscape(tx.customerName)},${tx.totalAmount},${tx.totalCost}"
            )
        }
        sb.appendLine()
        sb.appendLine("DAFTAR PENGELUARAN")
        sb.appendLine("Tanggal,Nama Pengeluaran,Kategori,Nominal,Pencatat,Catatan")
        expenses.forEach { ex ->
            sb.appendLine(
                "${csvEscape(Formatters.formatDateTime(ex.timestampMillis))},${csvEscape(ex.title)},${csvEscape(ex.category)},${ex.amount},${csvEscape(ex.cashierName)},${csvEscape(ex.note)}"
            )
        }
        sb.appendLine()
        sb.appendLine("DAFTAR KASBON PELANGGAN")
        sb.appendLine("Nama Pelanggan,Telepon,Sisa Hutang")
        kasbonCustomers.filter { it.totalDebt > 0 }.forEach { c ->
            sb.appendLine("${csvEscape(c.name)},${csvEscape(c.phone)},${c.totalDebt}")
        }
        return sb.toString()
    }

    private fun csvEscape(value: String): String {
        val clean = value.replace("\"", "\"\"")
        return "\"$clean\""
    }
}
