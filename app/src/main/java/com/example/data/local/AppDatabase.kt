package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.local.dao.ActivityLogDao
import com.example.data.local.dao.EmployeeDao
import com.example.data.local.dao.ExpenseDao
import com.example.data.local.dao.KasbonDao
import com.example.data.local.dao.OrderNoteDao
import com.example.data.local.dao.ProductDao
import com.example.data.local.dao.StockMovementDao
import com.example.data.local.dao.StoreSettingsDao
import com.example.data.local.dao.TransactionDao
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

@Database(
    entities = [
        ProductEntity::class,
        EmployeeEntity::class,
        TransactionEntity::class,
        TransactionItemEntity::class,
        KasbonCustomerEntity::class,
        KasbonPaymentEntity::class,
        StockMovementEntity::class,
        ExpenseEntity::class,
        ActivityLogEntity::class,
        StoreSettingsEntity::class,
        OrderNoteEntity::class,
    ],
    version = 5,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun productDao(): ProductDao
    abstract fun employeeDao(): EmployeeDao
    abstract fun transactionDao(): TransactionDao
    abstract fun kasbonDao(): KasbonDao
    abstract fun stockMovementDao(): StockMovementDao
    abstract fun expenseDao(): ExpenseDao
    abstract fun activityLogDao(): ActivityLogDao
    abstract fun storeSettingsDao(): StoreSettingsDao
    abstract fun orderNoteDao(): OrderNoteDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE store_settings ADD COLUMN showDemoAccounts INTEGER NOT NULL DEFAULT 1"
                )
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE products ADD COLUMN photoPath TEXT NOT NULL DEFAULT ''"
                )
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS order_notes (
                        id TEXT NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        category TEXT NOT NULL,
                        scheduleTime TEXT NOT NULL,
                        detail TEXT NOT NULL,
                        isDone INTEGER NOT NULL DEFAULT 0,
                        authorName TEXT NOT NULL,
                        createdAtMillis INTEGER NOT NULL,
                        updatedAtMillis INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE products ADD COLUMN packUnit TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE products ADD COLUMN packQty REAL NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE products ADD COLUMN packPrice INTEGER NOT NULL DEFAULT 0")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "kasir_sembako_pro.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5)
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}

object SeedData {
    fun defaultEmployees(now: Long): List<EmployeeEntity> = listOf(
        EmployeeEntity(
            id = "emp_owner_1",
            name = "Owner",
            pin = "1234",
            role = "OWNER",
            active = true,
            updatedAtMillis = now
        ),
        EmployeeEntity(
            id = "emp_kasir_1",
            name = "Kasir 1",
            pin = "0000",
            role = "KASIR",
            active = true,
            updatedAtMillis = now
        )
    )

    fun defaultProducts(now: Long): List<ProductEntity> = listOf(
        ProductEntity(
            id = "prod_beras_5kg",
            name = "Beras Ramos Premium 5kg",
            barcode = "8991001001011",
            category = "Beras & Biji-bijian",
            unit = "pack",
            costPrice = 65000L,
            sellPrice = 74000L,
            minWholesaleQty = 5.0,
            wholesalePrice = 71500L,
            stock = 18.0,
            minStock = 5.0,
            active = true,
            updatedAtMillis = now
        ),
        ProductEntity(
            id = "prod_beras_curah",
            name = "Beras Curah Medium",
            barcode = "8991001001028",
            category = "Beras & Biji-bijian",
            unit = "kg",
            costPrice = 12200L,
            sellPrice = 14000L,
            minWholesaleQty = 10.0,
            wholesalePrice = 13200L,
            stock = 45.5,
            minStock = 10.0,
            active = true,
            updatedAtMillis = now
        ),
        ProductEntity(
            id = "prod_minyak_1l",
            name = "Minyak Goreng Kita 1L",
            barcode = "8991002002018",
            category = "Minyak & Bumbu",
            unit = "liter",
            costPrice = 14500L,
            sellPrice = 16500L,
            minWholesaleQty = 12.0,
            wholesalePrice = 15800L,
            stock = 24.0,
            minStock = 6.0,
            active = true,
            updatedAtMillis = now
        ),
        ProductEntity(
            id = "prod_gula_1kg",
            name = "Gula Pasir Curah",
            barcode = "8991002002025",
            category = "Minyak & Bumbu",
            unit = "kg",
            costPrice = 15500L,
            sellPrice = 17500L,
            minWholesaleQty = 10.0,
            wholesalePrice = 16800L,
            stock = 12.5,
            minStock = 5.0,
            active = true,
            updatedAtMillis = now
        ),
        ProductEntity(
            id = "prod_telur_1kg",
            name = "Telur Ayam Negeri",
            barcode = "8991002002032",
            category = "Minyak & Bumbu",
            unit = "kg",
            costPrice = 25000L,
            sellPrice = 28500L,
            minWholesaleQty = 5.0,
            wholesalePrice = 27000L,
            stock = 4.0, // Stok menipis (<= minStock 5.0)
            minStock = 5.0,
            active = true,
            updatedAtMillis = now
        ),
        ProductEntity(
            id = "prod_indomie_goreng",
            name = "Indomie Goreng Original",
            barcode = "089686010947",
            category = "Mie Instan",
            unit = "pcs",
            costPrice = 2700L,
            sellPrice = 3500L,
            minWholesaleQty = 10.0,
            wholesalePrice = 3100L,
            stock = 80.0,
            minStock = 20.0,
            active = true,
            updatedAtMillis = now
        ),
        ProductEntity(
            id = "prod_kopi_renteng",
            name = "Kopi Kapal Api Mix",
            barcode = "8991004004016",
            category = "Minuman",
            unit = "renteng",
            costPrice = 13500L,
            sellPrice = 16000L,
            minWholesaleQty = 5.0,
            wholesalePrice = 15000L,
            stock = 15.0,
            minStock = 4.0,
            active = true,
            updatedAtMillis = now
        ),
        ProductEntity(
            id = "prod_air_dus",
            name = "Air Mineral Gelas 240ml",
            barcode = "8996001301012",
            category = "Minuman",
            unit = "dus/karton",
            costPrice = 18500L,
            sellPrice = 22000L,
            minWholesaleQty = 5.0,
            wholesalePrice = 20500L,
            stock = 14.0,
            minStock = 5.0,
            active = true,
            updatedAtMillis = now
        ),
        ProductEntity(
            id = "prod_gas_3kg",
            name = "Gas LPG 3kg",
            barcode = "8991005005013",
            category = "Sabun & Kebutuhan Rumah",
            unit = "pcs",
            costPrice = 18000L,
            sellPrice = 22000L,
            minWholesaleQty = 0.0,
            wholesalePrice = 0L,
            stock = 3.0, // Stok menipis
            minStock = 4.0,
            active = true,
            updatedAtMillis = now
        ),
        ProductEntity(
            id = "prod_sabun_cuci",
            name = "Rinso Detergen Cair 750ml",
            barcode = "8999999006010",
            category = "Sabun & Kebutuhan Rumah",
            unit = "pcs",
            costPrice = 16500L,
            sellPrice = 19500L,
            minWholesaleQty = 6.0,
            wholesalePrice = 18200L,
            stock = 0.0, // Stok habis (0)
            minStock = 3.0,
            active = true,
            updatedAtMillis = now
        ),
        ProductEntity(
            id = "prod_rokok_surya",
            name = "Gudang Garam Surya 12",
            barcode = "8998989100124",
            category = "Rokok",
            unit = "pack",
            costPrice = 23500L,
            sellPrice = 26000L,
            minWholesaleQty = 10.0,
            wholesalePrice = 25000L,
            stock = 22.0,
            minStock = 5.0,
            active = true,
            updatedAtMillis = now
        )
    )
}
