package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "products")
data class ProductEntity(
    @PrimaryKey val id: String,
    val name: String,
    val barcode: String,
    val category: String,
    val unit: String,
    val costPrice: Long,
    val sellPrice: Long,
    val minWholesaleQty: Double = 0.0,
    val wholesalePrice: Long = 0L,
    val stock: Double,
    val minStock: Double,
    val photoPath: String = "",
    val packUnit: String = "",
    val packQty: Double = 0.0,
    val packPrice: Long = 0L,
    val active: Boolean = true,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "employees")
data class EmployeeEntity(
    @PrimaryKey val id: String,
    val name: String,
    val pin: String,
    val role: String, // "OWNER" or "KASIR"
    val active: Boolean = true,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey val id: String,
    val invoiceNumber: String,
    val timestampMillis: Long,
    val cashierId: String,
    val cashierName: String,
    val paymentMethod: String, // "TUNAI", "QRIS", "KASBON"
    val customerName: String = "",
    val customerId: String = "",
    val totalAmount: Long,
    val totalCost: Long,
    val paidAmount: Long,
    val changeAmount: Long,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "transaction_items",
    indices = [Index(value = ["transactionId"]), Index(value = ["timestampMillis"])]
)
data class TransactionItemEntity(
    @PrimaryKey val id: String,
    val transactionId: String,
    val productId: String,
    val productName: String,
    val unit: String,
    val quantity: Double,
    val unitPrice: Long,
    val costPrice: Long,
    val wholesaleApplied: Boolean,
    val regularUnitPrice: Long,
    val subtotal: Long,
    val timestampMillis: Long
)

@Entity(tableName = "kasbon_customers")
data class KasbonCustomerEntity(
    @PrimaryKey val id: String,
    val name: String,
    val phone: String = "",
    val totalDebt: Long,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "kasbon_payments",
    indices = [Index(value = ["customerId"])]
)
data class KasbonPaymentEntity(
    @PrimaryKey val id: String,
    val customerId: String,
    val customerName: String,
    val amount: Long,
    val paymentType: String, // "CICIL" or "LUNAS"
    val cashierName: String,
    val note: String = "",
    val timestampMillis: Long
)

@Entity(
    tableName = "stock_movements",
    indices = [Index(value = ["productId"])]
)
data class StockMovementEntity(
    @PrimaryKey val id: String,
    val productId: String,
    val productName: String,
    val type: String, // "RESTOCK", "SALE", "ADJUSTMENT"
    val quantityDelta: Double,
    val unit: String,
    val costPerUnit: Long,
    val supplierOrNote: String,
    val actorName: String,
    val timestampMillis: Long
)

@Entity(tableName = "expenses")
data class ExpenseEntity(
    @PrimaryKey val id: String,
    val title: String,
    val amount: Long,
    val category: String, // "Operasional", "Kulakan/Stok", "Lainnya"
    val note: String = "",
    val cashierName: String,
    val timestampMillis: Long,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "activity_logs")
data class ActivityLogEntity(
    @PrimaryKey val id: String,
    val actorName: String,
    val actorRole: String,
    val action: String,
    val description: String,
    val timestampMillis: Long
)

@Entity(tableName = "store_settings")
data class StoreSettingsEntity(
    @PrimaryKey val id: String = "default",
    val storeName: String = "Toko Sembako Berkah",
    val storeAddress: String = "Jl. Pasar Raya No. 12",
    val storePhone: String = "0812-3456-7890",
    val cloudSyncEnabled: Boolean = false,
    val conflictStrategy: String = "LWW", // "LWW", "LOCAL", "CLOUD", "ASK"
    val lastSyncMillis: Long = 0L,
    val showDemoAccounts: Boolean = true,
    val updatedAtMillis: Long = System.currentTimeMillis()
)

@Entity(tableName = "order_notes")
data class OrderNoteEntity(
    @PrimaryKey val id: String,
    val title: String,
    val category: String,
    val scheduleTime: String,
    val detail: String = "",
    val isDone: Boolean = false,
    val authorName: String,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
)
