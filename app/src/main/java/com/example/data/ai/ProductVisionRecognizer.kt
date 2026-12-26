package com.example.data.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.local.entity.ProductEntity
import com.example.util.Formatters
import com.example.util.PosConstants
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

data class FoodVisionMatch(
    val detectedFoodName: String,
    val visualDescription: String,
    val confidence: String,
    val matchedProducts: List<ProductEntity>,
    val searchKeyword: String
)

sealed interface FoodScanUiState {
    data object Idle : FoodScanUiState
    data class Analyzing(val capturedBitmap: Bitmap) : FoodScanUiState
    data class Success(val capturedBitmap: Bitmap, val match: FoodVisionMatch) : FoodScanUiState
    data class Error(val capturedBitmap: Bitmap?, val message: String) : FoodScanUiState
}

data class NewProductDraftSuggestion(
    val suggestedName: String,
    val suggestedCategory: String,
    val suggestedUnit: String,
    val visualNote: String
)

sealed interface NewProductPhotoState {
    data object Idle : NewProductPhotoState
    data object Analyzing : NewProductPhotoState
    data class Success(val suggestion: NewProductDraftSuggestion) : NewProductPhotoState
    data object OfflineManual : NewProductPhotoState
    data class Error(val message: String) : NewProductPhotoState
}

class ProductVisionRecognizer {

    private val visionSchema = Schema.obj(
        properties = mapOf(
            "detectedFoodName" to Schema.string(
                description = "Nama makanan atau produk sembako yang terlihat pada foto dalam bahasa Indonesia"
            ),
            "visualDescription" to Schema.string(
                description = "Penjelasan singkat 1 kalimat tentang makanan/barang yang terlihat"
            ),
            "confidence" to Schema.enumeration(
                values = listOf("TINGGI", "SEDANG", "RENDAH"),
                description = "Tingkat keyakinan identifikasi visual"
            ),
            "matchedProductIds" to Schema.array(
                items = Schema.string(),
                description = "Daftar maksimal 3 ID produk dari katalog toko yang cocok dengan barang pada foto, diurutkan paling cocok dulu. Kosong jika tidak ada di katalog."
            ),
            "searchKeyword" to Schema.string(
                description = "1-2 kata kunci singkat dalam bahasa Indonesia untuk mencari barang ini di kasir"
            )
        )
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = visionSchema
        maxOutputTokens = 512
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW)
        )
    }

    private val newProductSchema = Schema.obj(
        properties = mapOf(
            "suggestedName" to Schema.string(
                description = "Nama barang atau makanan dalam bahasa Indonesia yang jelas untuk katalog kasir toko sembako (contoh: Telur Ayam Negeri, Kerupuk Udang Curah, Kue Lemper Ayam, Minyak Goreng Kemasan)"
            ),
            "suggestedCategory" to Schema.enumeration(
                values = PosConstants.CATEGORIES,
                description = "Kategori barang yang paling sesuai dari daftar yang tersedia"
            ),
            "suggestedUnit" to Schema.enumeration(
                values = PosConstants.UNITS,
                description = "Satuan jual yang paling umum di toko sembako (pcs, pack, renteng, kg, liter, dus/karton)"
            ),
            "visualNote" to Schema.string(
                description = "Keterangan singkat 1 kalimat tentang ciri fisik barang yang terlihat pada foto"
            )
        )
    )

    private fun buildNewProductConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = newProductSchema
        maxOutputTokens = 512
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryNewProductModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildNewProductConfig(ThinkingLevel.MINIMAL)
        )
    }

    private val fallbackNewProductModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildNewProductConfig(ThinkingLevel.LOW)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel = primaryModel,
        fallback: GenerativeModel = fallbackModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        if (!ensureAppCheckToken()) {
            throw IllegalStateException("App Check token tidak tersedia")
        }
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary vision model timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary vision model hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun identifyFoodProduct(
        bitmap: Bitmap,
        catalog: List<ProductEntity>
    ): FoodVisionMatch = withContext(Dispatchers.Default) {
        val scaledBitmap = scaleBitmapForAi(bitmap, maxDimension = 768)
        val catalogText = if (catalog.isEmpty()) {
            "(Katalog toko masih kosong)"
        } else {
            catalog.joinToString(separator = "\n") { product ->
                "- ID: ${product.id} | Nama: ${product.name} | Kategori: ${product.category}"
            }
        }

        val prompt = content {
            image(scaledBitmap)
            text(
                """
                Anda adalah asisten kasir pintar untuk Toko Sembako di Indonesia.
                Tugas Anda adalah mengenali makanan, bahan pokok, bumbu, minuman, atau barang toko pada foto pelanggan yang TIDAK memiliki barcode.
                Cocokkan hasil pengamatan Anda dengan daftar katalog produk toko berikut:

                $catalogText

                Aturan:
                1. Jika foto cocok dengan salah satu atau beberapa produk di katalog (misalnya beras curah/kemasan, telur ayam, gula pasir, minyak goreng, mie instan, kopi sachet, gas LPG 3kg, sabun, rokok, snack, gorengan, dsb), masukkan ID produk yang paling relevan ke `matchedProductIds` (maksimal 3, paling akurat di urutan pertama).
                2. Jika tidak ada yang cocok di katalog, biarkan `matchedProductIds` kosong `[]`, tetapi tetap isi `detectedFoodName`, `visualDescription`, dan `searchKeyword` dengan nama makanan/produk yang terlihat di foto.
                3. Gunakan bahasa Indonesia yang singkat dan jelas.
                """.trimIndent()
            )
        }

        val rawJson = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("AI tidak mengembalikan hasil pengenalan produk.")
        }

        val json = JSONObject(rawJson)
        val detectedName = json.optString("detectedFoodName").ifBlank { "Makanan / Produk Tidak Dikenal" }
        val description = json.optString("visualDescription").ifBlank { "Objek berhasil dipindai dari kamera." }
        val confidence = json.optString("confidence", "SEDANG")
        val searchKeyword = json.optString("searchKeyword").ifBlank { detectedName }

        val idArray = json.optJSONArray("matchedProductIds")
        val matchedIds = mutableListOf<String>()
        if (idArray != null) {
            for (i in 0 until idArray.length()) {
                val id = idArray.optString(i)
                if (id.isNotBlank()) matchedIds.add(id)
            }
        }

        val productById = catalog.associateBy { it.id }
        val matchedProducts = matchedIds.mapNotNull { productById[it] }.distinctBy { it.id }

        FoodVisionMatch(
            detectedFoodName = detectedName,
            visualDescription = description,
            confidence = confidence,
            matchedProducts = matchedProducts,
            searchKeyword = searchKeyword
        )
    }

    suspend fun identifyNewProductForForm(
        bitmap: Bitmap
    ): NewProductDraftSuggestion = withContext(Dispatchers.Default) {
        val scaledBitmap = scaleBitmapForAi(bitmap, maxDimension = 768)
        val prompt = content {
            image(scaledBitmap)
            text(
                """
                Anda adalah asisten pemilik Toko Sembako di Indonesia yang sedang menambahkan barang baru TANPA barcode ke katalog kasir.
                Amati foto barang, makanan, kue, snack, bahan curah, bumbu, atau minuman tersebut dan sarankan isian formulir produk:
                1. `suggestedName`: nama produk yang singkat, jelas, dan mudah dicari kasir (bahasa Indonesia).
                2. `suggestedCategory`: pilih tepat satu kategori yang paling cocok dari daftar: ${PosConstants.CATEGORIES.joinToString(", ")}.
                3. `suggestedUnit`: pilih satuan jual yang paling cocok dari: ${PosConstants.UNITS.joinToString(", ")}.
                4. `visualNote`: deskripsi singkat 1 kalimat tentang barang yang terlihat.
                """.trimIndent()
            )
        }

        val rawJson = runWithFallback(
            primary = primaryNewProductModel,
            fallback = fallbackNewProductModel
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("AI tidak mengembalikan saran produk baru.")
        }

        val json = JSONObject(rawJson)
        val name = json.optString("suggestedName").trim().ifBlank { "Produk Baru" }
        val rawCategory = json.optString("suggestedCategory").trim()
        val category = if (rawCategory in PosConstants.CATEGORIES) rawCategory else PosConstants.CATEGORIES.last()
        val rawUnit = json.optString("suggestedUnit").trim()
        val unit = if (rawUnit in PosConstants.UNITS) rawUnit else PosConstants.UNITS.first()
        val note = json.optString("visualNote").trim().ifBlank { "Produk terdeteksi dari foto." }

        NewProductDraftSuggestion(
            suggestedName = name,
            suggestedCategory = category,
            suggestedUnit = unit,
            visualNote = note
        )
    }

    private fun scaleBitmapForAi(source: Bitmap, maxDimension: Int): Bitmap {
        val width = source.width
        val height = source.height
        if (width <= maxDimension && height <= maxDimension) return source
        val ratio = maxDimension.toFloat() / maxOf(width, height).toFloat()
        val targetW = (width * ratio).toInt().coerceAtLeast(1)
        val targetH = (height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, targetW, targetH, true)
    }

    companion object {
        private const val TAG = "ProductVisionAI"
        private const val PRIMARY_TIMEOUT_MS = 10_000L
        private const val FALLBACK_TIMEOUT_MS = 15_000L
        private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded"
        )
    }
}
