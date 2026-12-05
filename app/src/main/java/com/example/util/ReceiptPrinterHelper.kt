package com.example.util

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.data.local.entity.StoreSettingsEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.local.entity.TransactionItemEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.OutputStream
import java.util.UUID

object ReceiptPrinterHelper {

    private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    fun buildWhatsAppReceiptText(
        store: StoreSettingsEntity,
        tx: TransactionEntity,
        items: List<TransactionItemEntity>
    ): String {
        val sb = StringBuilder()
        sb.appendLine("*${store.storeName.uppercase()}*")
        if (store.storeAddress.isNotBlank()) sb.appendLine(store.storeAddress)
        if (store.storePhone.isNotBlank()) sb.appendLine("Telp: ${store.storePhone}")
        sb.appendLine("--------------------------------")
        sb.appendLine("No: ${tx.invoiceNumber}")
        sb.appendLine("Tgl: ${Formatters.formatDateTime(tx.timestampMillis)}")
        sb.appendLine("Kasir: ${tx.cashierName}")
        if (tx.customerName.isNotBlank()) {
            sb.appendLine("Pelanggan: ${tx.customerName}")
        }
        sb.appendLine("--------------------------------")
        items.forEach { item ->
            sb.appendLine("*${item.productName}*")
            val qtyStr = "${Formatters.formatQty(item.quantity)} ${item.unit}"
            val priceStr = Formatters.formatRupiah(item.unitPrice)
            val subStr = Formatters.formatRupiah(item.subtotal)
            val grosirTag = if (item.wholesaleApplied) " [Harga Grosir]" else ""
            sb.appendLine("  $qtyStr x $priceStr$grosirTag = $subStr")
        }
        sb.appendLine("--------------------------------")
        sb.appendLine("*TOTAL: ${Formatters.formatRupiah(tx.totalAmount)}*")
        val methodLabel = when (tx.paymentMethod) {
            "TUNAI" -> "Tunai"
            "QRIS" -> "QRIS / Transfer"
            "KASBON" -> "Kasbon (Hutang)"
            else -> tx.paymentMethod
        }
        sb.appendLine("Metode: $methodLabel")
        if (tx.paymentMethod == "TUNAI") {
            sb.appendLine("Bayar : ${Formatters.formatRupiah(tx.paidAmount)}")
            sb.appendLine("Kembali: ${Formatters.formatRupiah(tx.changeAmount)}")
        }
        sb.appendLine("--------------------------------")
        sb.appendLine("Terima kasih telah berbelanja!")
        return sb.toString()
    }

    fun shareToWhatsApp(
        context: Context,
        store: StoreSettingsEntity,
        tx: TransactionEntity,
        items: List<TransactionItemEntity>
    ) {
        val text = buildWhatsAppReceiptText(store, tx, items)
        val waIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            setPackage("com.whatsapp")
            putExtra(Intent.EXTRA_TEXT, text)
        }
        try {
            context.startActivity(waIntent)
        } catch (_: Exception) {
            val fallback = Intent.createChooser(
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, text)
                },
                "Bagikan Struk Belanja"
            )
            context.startActivity(fallback)
        }
    }

    fun hasBluetoothConnectPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    @SuppressLint("MissingPermission")
    fun getPairedDevices(context: Context): Result<List<BluetoothDevice>> {
        if (!hasBluetoothConnectPermission(context)) {
            return Result.failure(SecurityException("Izin Bluetooth belum diberikan."))
        }
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter: BluetoothAdapter? = manager?.adapter
        if (adapter == null) {
            return Result.failure(IllegalStateException("Perangkat tidak mendukung Bluetooth."))
        }
        if (!adapter.isEnabled) {
            return Result.failure(IllegalStateException("Bluetooth sedang mati. Aktifkan Bluetooth terlebih dahulu."))
        }
        return Result.success(adapter.bondedDevices?.toList().orEmpty())
    }

    private fun padLine58mm(left: String, right: String): String {
        val width = 32
        val maxLeft = (width - right.length - 1).coerceAtLeast(4)
        val trimmedLeft = if (left.length > maxLeft) left.take(maxLeft) else left
        val spaces = (width - trimmedLeft.length - right.length).coerceAtLeast(1)
        return trimmedLeft + " ".repeat(spaces) + right
    }

    fun buildEscPos58mmBytes(
        store: StoreSettingsEntity,
        tx: TransactionEntity,
        items: List<TransactionItemEntity>
    ): ByteArray {
        val out = mutableListOf<Byte>()
        fun writeCmd(vararg bytes: Int) = bytes.forEach { out.add(it.toByte()) }
        fun writeText(text: String) {
            val sanitized = text.replace("Rp", "Rp")
            out.addAll(sanitized.toByteArray(Charsets.US_ASCII).toList())
        }
        fun line(text: String = "") {
            writeText(text)
            writeCmd(0x0A)
        }

        // ESC @ Initialize
        writeCmd(0x1B, 0x40)
        // Center align
        writeCmd(0x1B, 0x61, 0x01)
        // Bold on
        writeCmd(0x1B, 0x45, 0x01)
        line(store.storeName.take(32))
        // Bold off
        writeCmd(0x1B, 0x45, 0x00)
        if (store.storeAddress.isNotBlank()) line(store.storeAddress.take(32))
        if (store.storePhone.isNotBlank()) line(store.storePhone.take(32))
        line("--------------------------------")

        // Left align
        writeCmd(0x1B, 0x61, 0x00)
        line("No   : ${tx.invoiceNumber}")
        line("Tgl  : ${Formatters.formatDateTime(tx.timestampMillis)}")
        line("Kasir: ${tx.cashierName}")
        if (tx.customerName.isNotBlank()) {
            line("Plg  : ${tx.customerName}")
        }
        line("--------------------------------")

        items.forEach { item ->
            val grosirNote = if (item.wholesaleApplied) " (Grosir)" else ""
            line("${item.productName.take(24)}$grosirNote")
            val qtyDetail = "${Formatters.formatQty(item.quantity)} ${item.unit} x ${Formatters.formatRupiah(item.unitPrice)}"
            line(padLine58mm(qtyDetail, Formatters.formatRupiah(item.subtotal)))
        }
        line("--------------------------------")

        writeCmd(0x1B, 0x45, 0x01)
        line(padLine58mm("TOTAL", Formatters.formatRupiah(tx.totalAmount)))
        writeCmd(0x1B, 0x45, 0x00)
        line(padLine58mm("Metode", tx.paymentMethod))
        if (tx.paymentMethod == "TUNAI") {
            line(padLine58mm("Tunai", Formatters.formatRupiah(tx.paidAmount)))
            line(padLine58mm("Kembali", Formatters.formatRupiah(tx.changeAmount)))
        }
        line("--------------------------------")
        writeCmd(0x1B, 0x61, 0x01)
        line("Terima Kasih!")
        line("Barang yg dibeli tidak dapat")
        line("ditukar/dikembalikan")
        writeCmd(0x0A, 0x0A, 0x0A)
        // Feed & partial cut (if supported)
        writeCmd(0x1D, 0x56, 0x41, 0x10)
        return out.toByteArray()
    }

    @SuppressLint("MissingPermission")
    suspend fun printToDevice(
        context: Context,
        device: BluetoothDevice,
        store: StoreSettingsEntity,
        tx: TransactionEntity,
        items: List<TransactionItemEntity>
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!hasBluetoothConnectPermission(context)) {
            return@withContext Result.failure(SecurityException("Izin Bluetooth belum diberikan."))
        }
        val bytes = buildEscPos58mmBytes(store, tx, items)
        var socket: android.bluetooth.BluetoothSocket? = null
        try {
            socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
            socket.connect()
            val stream: OutputStream = socket.outputStream
            stream.write(bytes)
            stream.flush()
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(
                    "Gagal mencetak ke ${device.name ?: device.address}: ${e.localizedMessage ?: "Koneksi terputus"}"
                )
            )
        } finally {
            try {
                socket?.close()
            } catch (_: Exception) {
            }
        }
    }
}
