package com.example.data.cloud

import android.util.Log
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val auth = FirebaseAuth.getInstance()
    val currentUser = auth.currentUser

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

enum class ConflictResolutionPolicy(val code: String, val label: String, val description: String) {
    LWW("LWW", "Terbaru Menang (Otomatis)", "Data dengan waktu ubah terbaru otomatis dipakai"),
    LOCAL("LOCAL", "Prioritas Perangkat Ini", "Data lokal selalu menimpa data cloud saat konflik"),
    CLOUD("CLOUD", "Prioritas Cloud", "Data cloud selalu menimpa data lokal saat konflik"),
    ASK("ASK", "Tanya Saat Konflik", "Tampilkan perbandingan lokal vs cloud untuk dipilih manual")
}

data class SyncConflict(
    val id: String,
    val entityType: String, // "Produk", "Karyawan", "Pelanggan Kasbon", "Pengeluaran", "Pengaturan"
    val entityTitle: String,
    val localSummary: String,
    val cloudSummary: String,
    val localUpdatedAt: Long,
    val cloudUpdatedAt: Long,
    val applyLocalToCloud: suspend () -> Unit,
    val applyCloudToLocal: suspend () -> Unit
)

@Keep
@IgnoreExtraProperties
data class ProductSyncDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val barcode: String = "",
    val category: String = "",
    val unit: String = "pcs",
    val costPrice: Long = 0L,
    val sellPrice: Long = 0L,
    val minWholesaleQty: Double = 0.0,
    val wholesalePrice: Long = 0L,
    val stock: Double = 0.0,
    val minStock: Double = 0.0,
    val active: Boolean = true,
    val clientUpdatedAt: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class EmployeeSyncDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val pin: String = "0000",
    val role: String = "KASIR",
    val active: Boolean = true,
    val clientUpdatedAt: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ExpenseSyncDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val amount: Long = 0L,
    val category: String = "Operasional",
    val note: String = "",
    val cashierName: String = "",
    val timestampMillis: Long = 0L,
    val clientUpdatedAt: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class KasbonCustomerSyncDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val phone: String = "",
    val totalDebt: Long = 0L,
    val clientUpdatedAt: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

fun serverCreateTimestampFields(): Map<String, Any> = mapOf(
    "createdAt" to FieldValue.serverTimestamp(),
    "updatedAt" to FieldValue.serverTimestamp()
)

fun serverUpdateTimestampFields(): Map<String, Any> = mapOf(
    "updatedAt" to FieldValue.serverTimestamp()
)
