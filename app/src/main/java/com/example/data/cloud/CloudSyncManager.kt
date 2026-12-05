package com.example.data.cloud

import android.content.Context
import com.example.R
import com.example.data.local.AppDatabase
import com.example.data.local.entity.EmployeeEntity
import com.example.data.local.entity.ExpenseEntity
import com.example.data.local.entity.KasbonCustomerEntity
import com.example.data.local.entity.KasbonPaymentEntity
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.StockMovementEntity
import com.example.data.local.entity.StoreSettingsEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.local.entity.TransactionItemEntity
import com.example.util.Formatters
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import kotlin.math.abs

data class SyncSummary(
    val pushedCount: Int = 0,
    val pulledCount: Int = 0,
    val autoResolvedConflicts: Int = 0,
    val pendingConflicts: List<SyncConflict> = emptyList(),
    val syncedAtMillis: Long = System.currentTimeMillis()
)

class CloudSyncManager(
    private val db: FirebaseFirestore,
    private val localDb: AppDatabase,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context, localDb: AppDatabase) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        localDb
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Silakan masuk dengan akun Google untuk sinkronisasi cloud.")
        }
        return uid
    }

    private suspend fun upsertDoc(
        collectionPath: String,
        docId: String,
        createMap: Map<String, Any>,
        updateMap: Map<String, Any>,
        existsInCloud: Boolean
    ) {
        val ref = db.collection(collectionPath).document(docId)
        try {
            if (existsInCloud) {
                ref.update(updateMap).await()
            } else {
                ref.set(createMap).await()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (existsInCloud) OperationType.UPDATE else OperationType.CREATE,
                ref.path
            )
            throw e
        }
    }

    suspend fun synchronize(policy: ConflictResolutionPolicy): Result<SyncSummary> {
        return try {
            val uid = requireUserId()
            var pushed = 0
            var pulled = 0
            var autoResolved = 0
            val pendingConflicts = mutableListOf<SyncConflict>()

            // 1. Sync Products (bidirectional with conflict detection)
            val prodPath = "users/$uid/products"
            val cloudProductSnap = try {
                db.collection(prodPath).get().await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.LIST, prodPath)
                throw e
            }

            val cloudProducts = cloudProductSnap.documents.associateBy { it.id }
            val localProducts = localDb.productDao().getAllProductsOnce().associateBy { it.id }
            val allProdIds = (cloudProducts.keys + localProducts.keys)

            for (id in allProdIds) {
                val local = localProducts[id]
                val doc = cloudProducts[id]
                val cloud = doc?.toObject(
                    ProductSyncDto::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )

                if (local != null && cloud == null) {
                    pushProduct(uid, id, local, existsInCloud = false)
                    pushed++
                } else if (local == null && cloud != null) {
                    localDb.productDao().upsertProduct(cloud.toEntity())
                    pulled++
                } else if (local != null && cloud != null) {
                    val differs = productsDiffer(local, cloud)
                    if (differs) {
                        val timeDiff = abs(local.updatedAtMillis - cloud.clientUpdatedAt)
                        when (policy) {
                            ConflictResolutionPolicy.LOCAL -> {
                                pushProduct(uid, id, local, existsInCloud = true)
                                pushed++
                                autoResolved++
                            }
                            ConflictResolutionPolicy.CLOUD -> {
                                localDb.productDao().upsertProduct(cloud.toEntity(local.photoPath))
                                pulled++
                                autoResolved++
                            }
                            ConflictResolutionPolicy.LWW -> {
                                if (local.updatedAtMillis >= cloud.clientUpdatedAt) {
                                    pushProduct(uid, id, local, existsInCloud = true)
                                    pushed++
                                } else {
                                    localDb.productDao().upsertProduct(cloud.toEntity(local.photoPath))
                                    pulled++
                                }
                                autoResolved++
                            }
                            ConflictResolutionPolicy.ASK -> {
                                if (timeDiff == 0L) {
                                    pushProduct(uid, id, local, existsInCloud = true)
                                } else {
                                    pendingConflicts.add(
                                        SyncConflict(
                                            id = "prod_$id",
                                            entityType = "Produk",
                                            entityTitle = local.name,
                                            localSummary = "Harga: ${Formatters.formatRupiah(local.sellPrice)} | Stok: ${Formatters.formatQty(local.stock)} ${local.unit}",
                                            cloudSummary = "Harga: ${Formatters.formatRupiah(cloud.sellPrice)} | Stok: ${Formatters.formatQty(cloud.stock)} ${cloud.unit}",
                                            localUpdatedAt = local.updatedAtMillis,
                                            cloudUpdatedAt = cloud.clientUpdatedAt,
                                            applyLocalToCloud = {
                                                pushProduct(uid, id, local, existsInCloud = true)
                                            },
                                            applyCloudToLocal = {
                                                localDb.productDao().upsertProduct(cloud.toEntity(local.photoPath))
                                            }
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2. Sync Employees
            val empPath = "users/$uid/employees"
            val cloudEmpSnap = try {
                db.collection(empPath).get().await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.LIST, empPath)
                throw e
            }
            val cloudEmps = cloudEmpSnap.documents.associateBy { it.id }
            val localEmps = localDb.employeeDao().getAllEmployeesOnce().associateBy { it.id }
            for (id in (cloudEmps.keys + localEmps.keys)) {
                val local = localEmps[id]
                val cloud = cloudEmps[id]?.toObject(
                    EmployeeSyncDto::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (local != null && cloud == null) {
                    pushEmployee(uid, id, local, existsInCloud = false)
                    pushed++
                } else if (local == null && cloud != null) {
                    localDb.employeeDao().upsertEmployee(cloud.toEntity())
                    pulled++
                } else if (local != null && cloud != null &&
                    (local.name != cloud.name || local.pin != cloud.pin || local.role != cloud.role || local.active != cloud.active)
                ) {
                    if (policy == ConflictResolutionPolicy.CLOUD ||
                        (policy != ConflictResolutionPolicy.LOCAL && cloud.clientUpdatedAt > local.updatedAtMillis)
                    ) {
                        localDb.employeeDao().upsertEmployee(cloud.toEntity())
                        pulled++
                    } else {
                        pushEmployee(uid, id, local, existsInCloud = true)
                        pushed++
                    }
                    autoResolved++
                }
            }

            // 3. Sync Kasbon Customers
            val custPath = "users/$uid/kasbon_customers"
            val cloudCustSnap = try {
                db.collection(custPath).get().await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.LIST, custPath)
                throw e
            }
            val cloudCusts = cloudCustSnap.documents.associateBy { it.id }
            val localCusts = localDb.kasbonDao().getAllCustomersOnce().associateBy { it.id }
            for (id in (cloudCusts.keys + localCusts.keys)) {
                val local = localCusts[id]
                val cloud = cloudCusts[id]?.toObject(
                    KasbonCustomerSyncDto::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (local != null && cloud == null) {
                    pushKasbonCustomer(uid, id, local, existsInCloud = false)
                    pushed++
                } else if (local == null && cloud != null) {
                    localDb.kasbonDao().upsertCustomer(cloud.toEntity())
                    pulled++
                } else if (local != null && cloud != null &&
                    (local.totalDebt != cloud.totalDebt || local.name != cloud.name || local.phone != cloud.phone)
                ) {
                    if (policy == ConflictResolutionPolicy.ASK) {
                        pendingConflicts.add(
                            SyncConflict(
                                id = "cust_$id",
                                entityType = "Kasbon Pelanggan",
                                entityTitle = local.name,
                                localSummary = "Sisa Hutang: ${Formatters.formatRupiah(local.totalDebt)}",
                                cloudSummary = "Sisa Hutang: ${Formatters.formatRupiah(cloud.totalDebt)}",
                                localUpdatedAt = local.updatedAtMillis,
                                cloudUpdatedAt = cloud.clientUpdatedAt,
                                applyLocalToCloud = { pushKasbonCustomer(uid, id, local, existsInCloud = true) },
                                applyCloudToLocal = { localDb.kasbonDao().upsertCustomer(cloud.toEntity()) }
                            )
                        )
                    } else if (policy == ConflictResolutionPolicy.CLOUD ||
                        (policy == ConflictResolutionPolicy.LWW && cloud.clientUpdatedAt > local.updatedAtMillis)
                    ) {
                        localDb.kasbonDao().upsertCustomer(cloud.toEntity())
                        pulled++
                        autoResolved++
                    } else {
                        pushKasbonCustomer(uid, id, local, existsInCloud = true)
                        pushed++
                        autoResolved++
                    }
                }
            }

            // 4. Sync Expenses (append/update)
            val expPath = "users/$uid/expenses"
            val cloudExpSnap = try {
                db.collection(expPath).get().await()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.LIST, expPath)
                throw e
            }
            val cloudExps = cloudExpSnap.documents.associateBy { it.id }
            val localExps = localDb.expenseDao().getAllExpensesOnce().associateBy { it.id }
            for (id in (cloudExps.keys + localExps.keys)) {
                val local = localExps[id]
                val cloud = cloudExps[id]?.toObject(
                    ExpenseSyncDto::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                if (local != null && cloud == null) {
                    pushExpense(uid, id, local, existsInCloud = false)
                    pushed++
                } else if (local == null && cloud != null) {
                    localDb.expenseDao().upsertExpense(cloud.toEntity())
                    pulled++
                } else if (local != null && cloud != null &&
                    (local.title != cloud.title || local.amount != cloud.amount || local.category != cloud.category)
                ) {
                    if (policy == ConflictResolutionPolicy.CLOUD ||
                        (policy != ConflictResolutionPolicy.LOCAL && cloud.clientUpdatedAt > local.updatedAtMillis)
                    ) {
                        localDb.expenseDao().upsertExpense(cloud.toEntity())
                        pulled++
                    } else {
                        pushExpense(uid, id, local, existsInCloud = true)
                        pushed++
                    }
                    autoResolved++
                }
            }

            // 5. Append-only Collections: Transactions, TransactionItems, KasbonPayments, StockMovements
            val txResult = syncAppendOnlyTransactions(uid)
            pushed += txResult.first
            pulled += txResult.second

            val itemResult = syncAppendOnlyTransactionItems(uid)
            pushed += itemResult.first
            pulled += itemResult.second

            val payResult = syncAppendOnlyKasbonPayments(uid)
            pushed += payResult.first
            pulled += payResult.second

            val moveResult = syncAppendOnlyStockMovements(uid)
            pushed += moveResult.first
            pulled += moveResult.second

            val now = System.currentTimeMillis()
            val settings = localDb.storeSettingsDao().getSettingsOnce() ?: StoreSettingsEntity()
            localDb.storeSettingsDao().upsertSettings(settings.copy(lastSyncMillis = now))

            Result.success(
                SyncSummary(
                    pushedCount = pushed,
                    pulledCount = pulled,
                    autoResolvedConflicts = autoResolved,
                    pendingConflicts = pendingConflicts,
                    syncedAtMillis = now
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun productsDiffer(local: ProductEntity, cloud: ProductSyncDto): Boolean {
        return local.name != cloud.name ||
            local.barcode != cloud.barcode ||
            local.category != cloud.category ||
            local.unit != cloud.unit ||
            local.costPrice != cloud.costPrice ||
            local.sellPrice != cloud.sellPrice ||
            abs(local.minWholesaleQty - cloud.minWholesaleQty) > 0.001 ||
            local.wholesalePrice != cloud.wholesalePrice ||
            abs(local.stock - cloud.stock) > 0.001 ||
            abs(local.minStock - cloud.minStock) > 0.001 ||
            local.active != cloud.active
    }

    private suspend fun pushProduct(uid: String, id: String, p: ProductEntity, existsInCloud: Boolean) {
        val base = mapOf(
            "name" to p.name,
            "barcode" to p.barcode,
            "category" to p.category,
            "unit" to p.unit,
            "costPrice" to p.costPrice,
            "sellPrice" to p.sellPrice,
            "minWholesaleQty" to p.minWholesaleQty,
            "wholesalePrice" to p.wholesalePrice,
            "stock" to p.stock,
            "minStock" to p.minStock,
            "active" to p.active,
            "clientUpdatedAt" to p.updatedAtMillis
        )
        upsertDoc(
            collectionPath = "users/$uid/products",
            docId = id,
            createMap = base + mapOf("userId" to uid) + serverCreateTimestampFields(),
            updateMap = base + serverUpdateTimestampFields(),
            existsInCloud = existsInCloud
        )
    }

    private suspend fun pushEmployee(uid: String, id: String, e: EmployeeEntity, existsInCloud: Boolean) {
        val base = mapOf(
            "name" to e.name,
            "pin" to e.pin,
            "role" to e.role,
            "active" to e.active,
            "clientUpdatedAt" to e.updatedAtMillis
        )
        upsertDoc(
            collectionPath = "users/$uid/employees",
            docId = id,
            createMap = base + mapOf("userId" to uid) + serverCreateTimestampFields(),
            updateMap = base + serverUpdateTimestampFields(),
            existsInCloud = existsInCloud
        )
    }

    private suspend fun pushKasbonCustomer(uid: String, id: String, c: KasbonCustomerEntity, existsInCloud: Boolean) {
        val base = mapOf(
            "name" to c.name,
            "phone" to c.phone,
            "totalDebt" to c.totalDebt,
            "clientUpdatedAt" to c.updatedAtMillis
        )
        upsertDoc(
            collectionPath = "users/$uid/kasbon_customers",
            docId = id,
            createMap = base + mapOf("userId" to uid) + serverCreateTimestampFields(),
            updateMap = base + serverUpdateTimestampFields(),
            existsInCloud = existsInCloud
        )
    }

    private suspend fun pushExpense(uid: String, id: String, e: ExpenseEntity, existsInCloud: Boolean) {
        val base = mapOf(
            "title" to e.title,
            "amount" to e.amount,
            "category" to e.category,
            "note" to e.note,
            "cashierName" to e.cashierName,
            "timestampMillis" to e.timestampMillis,
            "clientUpdatedAt" to e.updatedAtMillis
        )
        upsertDoc(
            collectionPath = "users/$uid/expenses",
            docId = id,
            createMap = base + mapOf("userId" to uid) + serverCreateTimestampFields(),
            updateMap = base + serverUpdateTimestampFields(),
            existsInCloud = existsInCloud
        )
    }

    private suspend fun syncAppendOnlyTransactions(uid: String): Pair<Int, Int> {
        val path = "users/$uid/transactions"
        val snap = try {
            db.collection(path).get().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            throw e
        }
        val cloudMap = snap.documents.associateBy { it.id }
        val localList = localDb.transactionDao().getAllTransactionsOnce()
        val localIds = localList.map { it.id }.toSet()
        var pushed = 0
        var pulled = 0

        for (tx in localList) {
            if (tx.id !in cloudMap) {
                val createMap = mapOf(
                    "userId" to uid,
                    "invoiceNumber" to tx.invoiceNumber,
                    "timestampMillis" to tx.timestampMillis,
                    "cashierId" to tx.cashierId,
                    "cashierName" to tx.cashierName,
                    "paymentMethod" to tx.paymentMethod,
                    "customerName" to tx.customerName,
                    "customerId" to tx.customerId,
                    "totalAmount" to tx.totalAmount,
                    "totalCost" to tx.totalCost,
                    "paidAmount" to tx.paidAmount,
                    "changeAmount" to tx.changeAmount,
                    "clientUpdatedAt" to tx.updatedAtMillis
                ) + serverCreateTimestampFields()
                upsertDoc(path, tx.id, createMap, emptyMap(), existsInCloud = false)
                pushed++
            }
        }
        val toPull = mutableListOf<TransactionEntity>()
        for ((id, doc) in cloudMap) {
            if (id !in localIds) {
                toPull.add(
                    TransactionEntity(
                        id = id,
                        invoiceNumber = doc.getString("invoiceNumber") ?: "",
                        timestampMillis = doc.getLong("timestampMillis") ?: 0L,
                        cashierId = doc.getString("cashierId") ?: "",
                        cashierName = doc.getString("cashierName") ?: "Kasir",
                        paymentMethod = doc.getString("paymentMethod") ?: "TUNAI",
                        customerName = doc.getString("customerName") ?: "",
                        customerId = doc.getString("customerId") ?: "",
                        totalAmount = doc.getLong("totalAmount") ?: 0L,
                        totalCost = doc.getLong("totalCost") ?: 0L,
                        paidAmount = doc.getLong("paidAmount") ?: 0L,
                        changeAmount = doc.getLong("changeAmount") ?: 0L,
                        updatedAtMillis = doc.getLong("clientUpdatedAt") ?: 0L
                    )
                )
                pulled++
            }
        }
        if (toPull.isNotEmpty()) localDb.transactionDao().insertTransactions(toPull)
        return pushed to pulled
    }

    private suspend fun syncAppendOnlyTransactionItems(uid: String): Pair<Int, Int> {
        val path = "users/$uid/transaction_items"
        val snap = try {
            db.collection(path).get().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            throw e
        }
        val cloudMap = snap.documents.associateBy { it.id }
        val localList = localDb.transactionDao().getAllTransactionItemsOnce()
        val localIds = localList.map { it.id }.toSet()
        var pushed = 0
        var pulled = 0

        for (item in localList) {
            if (item.id !in cloudMap) {
                val createMap = mapOf(
                    "userId" to uid,
                    "transactionId" to item.transactionId,
                    "productId" to item.productId,
                    "productName" to item.productName,
                    "unit" to item.unit,
                    "quantity" to item.quantity,
                    "unitPrice" to item.unitPrice,
                    "costPrice" to item.costPrice,
                    "wholesaleApplied" to item.wholesaleApplied,
                    "regularUnitPrice" to item.regularUnitPrice,
                    "subtotal" to item.subtotal,
                    "timestampMillis" to item.timestampMillis
                ) + serverCreateTimestampFields()
                upsertDoc(path, item.id, createMap, emptyMap(), existsInCloud = false)
                pushed++
            }
        }
        val toPull = mutableListOf<TransactionItemEntity>()
        for ((id, doc) in cloudMap) {
            if (id !in localIds) {
                toPull.add(
                    TransactionItemEntity(
                        id = id,
                        transactionId = doc.getString("transactionId") ?: "",
                        productId = doc.getString("productId") ?: "",
                        productName = doc.getString("productName") ?: "",
                        unit = doc.getString("unit") ?: "pcs",
                        quantity = doc.getDouble("quantity") ?: 1.0,
                        unitPrice = doc.getLong("unitPrice") ?: 0L,
                        costPrice = doc.getLong("costPrice") ?: 0L,
                        wholesaleApplied = doc.getBoolean("wholesaleApplied") ?: false,
                        regularUnitPrice = doc.getLong("regularUnitPrice") ?: 0L,
                        subtotal = doc.getLong("subtotal") ?: 0L,
                        timestampMillis = doc.getLong("timestampMillis") ?: 0L
                    )
                )
                pulled++
            }
        }
        if (toPull.isNotEmpty()) localDb.transactionDao().insertTransactionItems(toPull)
        return pushed to pulled
    }

    private suspend fun syncAppendOnlyKasbonPayments(uid: String): Pair<Int, Int> {
        val path = "users/$uid/kasbon_payments"
        val snap = try {
            db.collection(path).get().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            throw e
        }
        val cloudMap = snap.documents.associateBy { it.id }
        val localList = localDb.kasbonDao().getAllPaymentsOnce()
        val localIds = localList.map { it.id }.toSet()
        var pushed = 0
        var pulled = 0

        for (p in localList) {
            if (p.id !in cloudMap) {
                val createMap = mapOf(
                    "userId" to uid,
                    "customerId" to p.customerId,
                    "customerName" to p.customerName,
                    "amount" to p.amount,
                    "paymentType" to p.paymentType,
                    "cashierName" to p.cashierName,
                    "note" to p.note,
                    "timestampMillis" to p.timestampMillis
                ) + serverCreateTimestampFields()
                upsertDoc(path, p.id, createMap, emptyMap(), existsInCloud = false)
                pushed++
            }
        }
        val toPull = mutableListOf<KasbonPaymentEntity>()
        for ((id, doc) in cloudMap) {
            if (id !in localIds) {
                toPull.add(
                    KasbonPaymentEntity(
                        id = id,
                        customerId = doc.getString("customerId") ?: "",
                        customerName = doc.getString("customerName") ?: "",
                        amount = doc.getLong("amount") ?: 0L,
                        paymentType = doc.getString("paymentType") ?: "CICIL",
                        cashierName = doc.getString("cashierName") ?: "",
                        note = doc.getString("note") ?: "",
                        timestampMillis = doc.getLong("timestampMillis") ?: 0L
                    )
                )
                pulled++
            }
        }
        if (toPull.isNotEmpty()) localDb.kasbonDao().insertPayments(toPull)
        return pushed to pulled
    }

    private suspend fun syncAppendOnlyStockMovements(uid: String): Pair<Int, Int> {
        val path = "users/$uid/stock_movements"
        val snap = try {
            db.collection(path).get().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            throw e
        }
        val cloudMap = snap.documents.associateBy { it.id }
        val localList = localDb.stockMovementDao().getAllMovementsOnce()
        val localIds = localList.map { it.id }.toSet()
        var pushed = 0
        var pulled = 0

        for (m in localList) {
            if (m.id !in cloudMap) {
                val createMap = mapOf(
                    "userId" to uid,
                    "productId" to m.productId,
                    "productName" to m.productName,
                    "type" to m.type,
                    "quantityDelta" to m.quantityDelta,
                    "unit" to m.unit,
                    "costPerUnit" to m.costPerUnit,
                    "supplierOrNote" to m.supplierOrNote,
                    "actorName" to m.actorName,
                    "timestampMillis" to m.timestampMillis
                ) + serverCreateTimestampFields()
                upsertDoc(path, m.id, createMap, emptyMap(), existsInCloud = false)
                pushed++
            }
        }
        val toPull = mutableListOf<StockMovementEntity>()
        for ((id, doc) in cloudMap) {
            if (id !in localIds) {
                toPull.add(
                    StockMovementEntity(
                        id = id,
                        productId = doc.getString("productId") ?: "",
                        productName = doc.getString("productName") ?: "",
                        type = doc.getString("type") ?: "RESTOCK",
                        quantityDelta = doc.getDouble("quantityDelta") ?: 0.0,
                        unit = doc.getString("unit") ?: "pcs",
                        costPerUnit = doc.getLong("costPerUnit") ?: 0L,
                        supplierOrNote = doc.getString("supplierOrNote") ?: "",
                        actorName = doc.getString("actorName") ?: "",
                        timestampMillis = doc.getLong("timestampMillis") ?: 0L
                    )
                )
                pulled++
            }
        }
        if (toPull.isNotEmpty()) localDb.stockMovementDao().insertMovements(toPull)
        return pushed to pulled
    }

    private fun ProductSyncDto.toEntity(existingPhotoPath: String = "") = ProductEntity(
        id = id,
        name = name,
        barcode = barcode,
        category = category,
        unit = unit,
        costPrice = costPrice,
        sellPrice = sellPrice,
        minWholesaleQty = minWholesaleQty,
        wholesalePrice = wholesalePrice,
        stock = stock,
        minStock = minStock,
        photoPath = existingPhotoPath,
        active = active,
        updatedAtMillis = clientUpdatedAt
    )

    private fun EmployeeSyncDto.toEntity() = EmployeeEntity(
        id = id,
        name = name,
        pin = pin,
        role = role,
        active = active,
        updatedAtMillis = clientUpdatedAt
    )

    private fun KasbonCustomerSyncDto.toEntity() = KasbonCustomerEntity(
        id = id,
        name = name,
        phone = phone,
        totalDebt = totalDebt,
        updatedAtMillis = clientUpdatedAt
    )

    private fun ExpenseSyncDto.toEntity() = ExpenseEntity(
        id = id,
        title = title,
        amount = amount,
        category = category,
        note = note,
        cashierName = cashierName,
        timestampMillis = timestampMillis,
        updatedAtMillis = clientUpdatedAt
    )
}
