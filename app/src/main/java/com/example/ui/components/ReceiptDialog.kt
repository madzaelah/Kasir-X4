package com.example.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.entity.StoreSettingsEntity
import com.example.ui.theme.EmeraldProfit
import com.example.ui.theme.EmeraldProfitBg
import com.example.ui.theme.JetBrainsMono
import com.example.ui.viewmodel.ReceiptData
import com.example.util.Formatters
import com.example.util.ReceiptPrinterHelper
import kotlinx.coroutines.launch

@SuppressLint("MissingPermission")
@Composable
fun ReceiptDialog(
    store: StoreSettingsEntity,
    receipt: ReceiptData,
    onNotify: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showPrinterPicker by remember { mutableStateOf(false) }
    var pairedDevices by remember { mutableStateOf<List<BluetoothDevice>>(emptyList()) }
    var isPrinting by remember { mutableStateOf(false) }

    val loadPrinters = {
        ReceiptPrinterHelper.getPairedDevices(context)
            .onSuccess { devices ->
                pairedDevices = devices
                if (devices.isEmpty()) {
                    onNotify("Belum ada printer Bluetooth 58mm yang dipasangkan di Pengaturan Bluetooth HP")
                } else {
                    showPrinterPicker = true
                }
            }
            .onFailure { err ->
                onNotify(err.localizedMessage ?: "Gagal membaca perangkat Bluetooth")
            }
    }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            loadPrinters()
        } else {
            onNotify("Izin Bluetooth ditolak. Tidak dapat mencetak ke printer thermal.")
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .heightIn(max = 680.dp),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = "Transaksi selesai",
                            tint = EmeraldProfit,
                            modifier = Modifier.size(28.dp)
                        )
                        Text(
                            text = "Struk Digital",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("receipt_close_button")
                    ) {
                        Icon(Icons.Default.Close, contentDescription = "Tutup struk")
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                ) {
                    Column(
                        modifier = Modifier
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = store.storeName.uppercase(),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (store.storeAddress.isNotBlank()) {
                            Text(
                                text = store.storeAddress,
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (store.storePhone.isNotBlank()) {
                            Text(
                                text = "Telp: ${store.storePhone}",
                                style = MaterialTheme.typography.labelMedium,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        ReceiptMetaRow("No. Struk", receipt.transaction.invoiceNumber)
                        ReceiptMetaRow("Tanggal", Formatters.formatDateTime(receipt.transaction.timestampMillis))
                        ReceiptMetaRow("Kasir", receipt.transaction.cashierName)
                        if (receipt.transaction.customerName.isNotBlank()) {
                            ReceiptMetaRow("Pelanggan", receipt.transaction.customerName)
                        }
                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

                        receipt.items.forEach { item ->
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = item.productName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (item.wholesaleApplied) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = EmeraldProfitBg
                                        ) {
                                            Text(
                                                text = "Harga Grosir",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = EmeraldProfit,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${Formatters.formatQty(item.quantity)} ${item.unit} x ${Formatters.formatRupiah(item.unitPrice)}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontFamily = JetBrainsMono,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = Formatters.formatRupiah(item.subtotal),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontFamily = JetBrainsMono,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        val receiptSubtotal = receipt.items.sumOf { it.subtotal }
                        val receiptDiscount = (receiptSubtotal - receipt.transaction.totalAmount).coerceAtLeast(0L)
                        if (receiptDiscount > 0L) {
                            ReceiptMetaRow("Subtotal", Formatters.formatRupiah(receiptSubtotal))
                            ReceiptMetaRow("Diskon", "-" + Formatters.formatRupiah(receiptDiscount))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("TOTAL", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                Formatters.formatRupiah(receipt.transaction.totalAmount),
                                style = MaterialTheme.typography.titleMedium,
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        ReceiptMetaRow(
                            "Metode Bayar",
                            when (receipt.transaction.paymentMethod) {
                                "TUNAI" -> "Tunai"
                                "QRIS" -> "QRIS / Transfer"
                                "KASBON" -> "Kasbon (Hutang)"
                                else -> receipt.transaction.paymentMethod
                            }
                        )
                        if (receipt.transaction.paymentMethod == "TUNAI") {
                            ReceiptMetaRow("Tunai", Formatters.formatRupiah(receipt.transaction.paidAmount))
                            ReceiptMetaRow("Kembalian", Formatters.formatRupiah(receipt.transaction.changeAmount))
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            ReceiptPrinterHelper.shareToWhatsApp(
                                context = context,
                                store = store,
                                tx = receipt.transaction,
                                items = receipt.items
                            )
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldProfit),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("share_whatsapp_button"),
                        contentPadding = PaddingValues(horizontal = 6.dp)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "Bagikan ke WhatsApp", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("WhatsApp", maxLines = 1, softWrap = false, fontSize = 13.sp)
                    }

                    Button(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                                !ReceiptPrinterHelper.hasBluetoothConnectPermission(context)
                            ) {
                                btPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                            } else {
                                loadPrinters()
                            }
                        },
                        enabled = !isPrinting,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("print_thermal_button"),
                        contentPadding = PaddingValues(horizontal = 6.dp)
                    ) {
                        Icon(Icons.Default.Print, contentDescription = "Cetak Struk Thermal", modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isPrinting) "Mencetak..." else "Cetak 58mm", maxLines = 1, softWrap = false, fontSize = 13.sp)
                    }
                }

                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Selesai / Transaksi Baru")
                }
            }
        }
    }

    if (showPrinterPicker) {
        AlertDialog(
            onDismissRequest = { showPrinterPicker = false },
            title = { Text("Pilih Printer Thermal 58mm") },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(pairedDevices) { device ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    MaterialTheme.colorScheme.surfaceVariant,
                                    RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    showPrinterPicker = false
                                    isPrinting = true
                                    scope.launch {
                                        ReceiptPrinterHelper.printToDevice(
                                            context = context,
                                            device = device,
                                            store = store,
                                            tx = receipt.transaction,
                                            items = receipt.items
                                        ).onSuccess {
                                            onNotify("Struk berhasil dicetak ke ${device.name ?: "Printer"}")
                                        }.onFailure { err ->
                                            onNotify(err.localizedMessage ?: "Gagal mencetak struk")
                                        }
                                        isPrinting = false
                                    }
                                }
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                Icons.Default.Bluetooth,
                                contentDescription = "Perangkat Bluetooth",
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Column {
                                Text(
                                    text = device.name ?: "Printer Thermal",
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = device.address,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPrinterPicker = false }) {
                    Text("Tutup")
                }
            }
        )
    }
}

@Composable
private fun ReceiptMetaRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium
        )
    }
}
