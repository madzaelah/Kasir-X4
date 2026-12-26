package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.entity.KasbonCustomerEntity
import com.example.data.local.entity.KasbonPaymentEntity
import com.example.data.local.entity.TransactionEntity
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AmberWarningBg
import com.example.ui.theme.EmeraldProfit
import com.example.ui.theme.EmeraldProfitBg
import com.example.ui.theme.JetBrainsMono
import com.example.util.Formatters

@Composable
fun KasbonScreen(
    customers: List<KasbonCustomerEntity>,
    payments: List<KasbonPaymentEntity>,
    transactions: List<TransactionEntity>,
    onPayKasbon: (KasbonCustomerEntity, Long, String) -> Unit,
    onAddCustomer: (String, String) -> Unit
) {
    val context = LocalContext.current
    var payTarget by remember { mutableStateOf<KasbonCustomerEntity?>(null) }
    var historyTarget by remember { mutableStateOf<KasbonCustomerEntity?>(null) }
    var showAddCustomer by remember { mutableStateOf(false) }

    val totalDebt = customers.sumOf { it.totalDebt }
    val activeDebtors = customers.count { it.totalDebt > 0L }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Total Piutang Kasbon",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = Formatters.formatRupiah(totalDebt),
                        style = MaterialTheme.typography.headlineMedium,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "$activeDebtors pelanggan masih memiliki hutang",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    )
                }
                Button(
                    onClick = { showAddCustomer = true },
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Default.PersonAdd, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Pelanggan")
                }
            }
        }

        if (customers.isEmpty()) {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Belum ada catatan kasbon pelanggan", fontWeight = FontWeight.Bold)
                    Text(
                        "Transaksi dengan metode Kasbon di menu Kasir akan otomatis tercatat di sini.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(customers.sortedByDescending { it.totalDebt }, key = { it.id }) { cust ->
                    val hasDebt = cust.totalDebt > 0L
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(
                            1.dp,
                            if (hasDebt) AmberWarning.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outline
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(cust.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    if (cust.phone.isNotBlank()) {
                                        Text(
                                            cust.phone,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (hasDebt) AmberWarningBg else EmeraldProfitBg
                                ) {
                                    Text(
                                        text = if (hasDebt) Formatters.formatRupiah(cust.totalDebt) else "LUNAS",
                                        fontFamily = JetBrainsMono,
                                        fontWeight = FontWeight.Bold,
                                        color = if (hasDebt) AmberWarning else EmeraldProfit,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { historyTarget = cust },
                                    contentPadding = PaddingValues(horizontal = 4.dp),
                                    modifier = Modifier.weight(1f).height(44.dp)
                                ) {
                                    Text("Riwayat", fontSize = 13.sp, maxLines = 1, softWrap = false)
                                }
                                if (hasDebt) {
                                    OutlinedButton(
                                        onClick = {
                                            val msg = "Halo ${cust.name}, pengingat kasbon di toko kami sebesar ${Formatters.formatRupiah(cust.totalDebt)}. Terima kasih."
                                            val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                                type = "text/plain"; setPackage("com.whatsapp"); putExtra(android.content.Intent.EXTRA_TEXT, msg)
                                            }
                                            try { context.startActivity(intent) } catch (_: Exception) {
                                                context.startActivity(android.content.Intent.createChooser(
                                                    android.content.Intent(android.content.Intent.ACTION_SEND).apply { type = "text/plain"; putExtra(android.content.Intent.EXTRA_TEXT, msg) },
                                                    "Ingatkan Kasbon"))
                                            }
                                        },
                                        contentPadding = PaddingValues(horizontal = 4.dp),
                                        modifier = Modifier.weight(1f).height(44.dp)
                                    ) { Text("Ingatkan", fontSize = 13.sp, maxLines = 1, softWrap = false) }
                                    Button(
                                        onClick = { payTarget = cust },
                                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldProfit),
                                        contentPadding = PaddingValues(horizontal = 4.dp),
                                        modifier = Modifier.weight(1f).height(44.dp)
                                    ) {
                                        Text("Cicil/Lunas", fontSize = 13.sp, maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    payTarget?.let { customer ->
        var amountText by remember { mutableStateOf(customer.totalDebt.toString()) }
        var noteText by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { payTarget = null },
            title = { Text("Pelunasan Kasbon") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(customer.name, fontWeight = FontWeight.Bold)
                    Text(
                        "Sisa hutang: ${Formatters.formatRupiah(customer.totalDebt)}",
                        fontFamily = JetBrainsMono,
                        color = AmberWarning,
                        fontWeight = FontWeight.Bold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { amountText = (customer.totalDebt / 2).coerceAtLeast(1000L).toString() },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Cicil 50%")
                        }
                        Button(
                            onClick = { amountText = customer.totalDebt.toString() },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Bayar Lunas")
                        }
                    }
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Nominal Bayar (Rp)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = noteText,
                        onValueChange = { noteText = it },
                        label = { Text("Catatan (opsional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amt = amountText.toLongOrNull() ?: 0L
                        if (amt > 0L) {
                            onPayKasbon(customer, amt, noteText)
                            payTarget = null
                        }
                    },
                    enabled = (amountText.toLongOrNull() ?: 0L) > 0L
                ) {
                    Text("Simpan Pembayaran")
                }
            },
            dismissButton = {
                TextButton(onClick = { payTarget = null }) { Text("Batal") }
            }
        )
    }

    historyTarget?.let { customer ->
        val custTx = transactions.filter {
            it.paymentMethod == "KASBON" &&
                (it.customerId == customer.id || it.customerName.equals(customer.name, ignoreCase = true))
        }
        val custPay = payments.filter { it.customerId == customer.id }

        AlertDialog(
            onDismissRequest = { historyTarget = null },
            title = { Text("Riwayat Kasbon: ${customer.name}") },
            text = {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        Text("Belanja Kasbon (${custTx.size})", fontWeight = FontWeight.Bold)
                    }
                    if (custTx.isEmpty()) {
                        item { Text("Belum ada transaksi kasbon", style = MaterialTheme.typography.bodyMedium) }
                    } else {
                        items(custTx) { tx ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(Formatters.formatDateTime(tx.timestampMillis), style = MaterialTheme.typography.bodyMedium)
                                Text(Formatters.formatRupiah(tx.totalAmount), fontFamily = JetBrainsMono, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    item {
                        Spacer(modifier = Modifier.padding(top = 6.dp))
                        Text("Riwayat Pembayaran (${custPay.size})", fontWeight = FontWeight.Bold)
                    }
                    if (custPay.isEmpty()) {
                        item { Text("Belum ada pembayaran", style = MaterialTheme.typography.bodyMedium) }
                    } else {
                        items(custPay) { pay ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("${pay.paymentType} • ${pay.cashierName}", fontWeight = FontWeight.SemiBold)
                                    Text(Formatters.formatDateTime(pay.timestampMillis), style = MaterialTheme.typography.labelSmall)
                                }
                                Text(
                                    "-${Formatters.formatRupiah(pay.amount)}",
                                    fontFamily = JetBrainsMono,
                                    fontWeight = FontWeight.Bold,
                                    color = EmeraldProfit
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { historyTarget = null }) { Text("Tutup") }
            }
        )
    }

    if (showAddCustomer) {
        var name by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddCustomer = false },
            title = { Text("Tambah Pelanggan Kasbon") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Nama Pelanggan*") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Nomor HP / WhatsApp") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            onAddCustomer(name, phone)
                            showAddCustomer = false
                        }
                    },
                    enabled = name.isNotBlank()
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Tambah")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddCustomer = false }) { Text("Batal") }
            }
        )
    }
}
