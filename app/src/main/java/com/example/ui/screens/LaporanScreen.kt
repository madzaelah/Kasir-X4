package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.CreditScore
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.MoneyOff
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.ExpenseEntity
import com.example.data.local.entity.KasbonCustomerEntity
import com.example.data.local.entity.KasbonPaymentEntity
import com.example.data.local.entity.TransactionEntity
import com.example.ui.components.BestSellingProductsChart
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AmberWarningBg
import com.example.ui.theme.EmeraldProfit
import com.example.ui.theme.EmeraldProfitBg
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.RoseDanger
import com.example.ui.theme.RoseDangerBg
import com.example.ui.viewmodel.ReportPeriod
import com.example.ui.viewmodel.TopProductStat
import com.example.util.Formatters

@Composable
fun LaporanScreen(
    period: ReportPeriod,
    periodStartMillis: Long,
    transactions: List<TransactionEntity>,
    expenses: List<ExpenseEntity>,
    kasbonCustomers: List<KasbonCustomerEntity>,
    kasbonPayments: List<KasbonPaymentEntity>,
    top5Products: List<TopProductStat>,
    onSelectPeriod: (ReportPeriod) -> Unit,
    onBuildCsv: () -> String,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current

    val csvExporter = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            try {
                val csv = onBuildCsv()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(csv.toByteArray(Charsets.UTF_8))
                }
                onNotify("Laporan CSV/Excel berhasil disimpan")
            } catch (e: Exception) {
                onNotify("Gagal mengekspor CSV: ${e.localizedMessage}")
            }
        }
    }

    val filteredTx = remember(transactions, periodStartMillis) {
        transactions.filter { it.timestampMillis >= periodStartMillis }
    }
    val filteredExpenses = remember(expenses, periodStartMillis) {
        expenses.filter { it.timestampMillis >= periodStartMillis }
    }
    val filteredPayments = remember(kasbonPayments, periodStartMillis) {
        kasbonPayments.filter { it.timestampMillis >= periodStartMillis }
    }

    val totalOmzet = filteredTx.sumOf { it.totalAmount }
    val totalCost = filteredTx.sumOf { it.totalCost }
    val grossProfit = totalOmzet - totalCost
    val totalExpenses = filteredExpenses.sumOf { it.amount }
    val cashInSales = filteredTx.filter { it.paymentMethod == "TUNAI" || it.paymentMethod == "QRIS" }
        .sumOf { it.totalAmount }
    val cashInKasbon = filteredPayments.sumOf { it.amount }
    val netCashBalance = (cashInSales + cashInKasbon) - totalExpenses
    val totalUnpaidKasbon = kasbonCustomers.sumOf { it.totalDebt }

    val todayStart = Formatters.startOfTodayMillis()
    val todayTx = transactions.filter { it.timestampMillis >= todayStart }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ReportPeriod.entries.forEach { p ->
                        FilterChip(
                            selected = period == p,
                            onClick = { onSelectPeriod(p) },
                            label = { Text(p.label, fontWeight = FontWeight.SemiBold) },
                            modifier = Modifier.testTag("report_period_${p.name}")
                        )
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        val fileName = "Laporan_KasirSembako_${period.label}_${Formatters.formatInvoiceDate(System.currentTimeMillis())}.csv"
                        csvExporter.launch(fileName)
                    },
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier.testTag("export_csv_button")
                ) {
                    Icon(Icons.Default.Download, contentDescription = "Ekspor CSV")
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("CSV/Excel")
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Tutup Toko Hari Ini", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Omzet: ${Formatters.formatRupiah(todayTx.sumOf { it.totalAmount })}")
                    Text("Untung kotor: ${Formatters.formatRupiah(todayTx.sumOf { it.totalAmount - it.totalCost })}")
                    Text("Tunai: ${Formatters.formatRupiah(todayTx.filter { it.paymentMethod == "TUNAI" }.sumOf { it.totalAmount })}")
                    Text("QRIS: ${Formatters.formatRupiah(todayTx.filter { it.paymentMethod == "QRIS" }.sumOf { it.totalAmount })}")
                    Text("Kasbon: ${Formatters.formatRupiah(todayTx.filter { it.paymentMethod == "KASBON" }.sumOf { it.totalAmount })}")
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricCard(
                    title = "Total Omzet",
                    value = Formatters.formatRupiah(totalOmzet),
                    subtitle = "${filteredTx.size} transaksi",
                    icon = Icons.Default.TrendingUp,
                    accentColor = MaterialTheme.colorScheme.primary,
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.weight(1f)
                )
                MetricCard(
                    title = "Estimasi Laba Kotor",
                    value = Formatters.formatRupiah(grossProfit),
                    subtitle = "Jual dikurangi HPP",
                    icon = Icons.Default.AccountBalanceWallet,
                    accentColor = EmeraldProfit,
                    containerColor = EmeraldProfitBg,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MetricCard(
                    title = "Total Pengeluaran",
                    value = Formatters.formatRupiah(totalExpenses),
                    subtitle = "${filteredExpenses.size} catatan keluar",
                    icon = Icons.Default.MoneyOff,
                    accentColor = RoseDanger,
                    containerColor = RoseDangerBg,
                    modifier = Modifier.weight(1f)
                )
                MetricCard(
                    title = "Kasbon Belum Lunas",
                    value = Formatters.formatRupiah(totalUnpaidKasbon),
                    subtitle = "${kasbonCustomers.count { it.totalDebt > 0 }} pelanggan",
                    icon = Icons.Default.CreditScore,
                    accentColor = AmberWarning,
                    containerColor = AmberWarningBg,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "Saldo Kas Bersih (${period.label})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = Formatters.formatRupiah(netCashBalance),
                        style = MaterialTheme.typography.headlineMedium,
                        fontFamily = JetBrainsMono,
                        fontWeight = FontWeight.Bold,
                        color = if (netCashBalance >= 0L) EmeraldProfit else RoseDanger
                    )
                    Text(
                        text = "Pemasukan Tunai/QRIS (${Formatters.formatRupiah(cashInSales)}) + Pelunasan Kasbon (${Formatters.formatRupiah(cashInKasbon)}) - Pengeluaran (${Formatters.formatRupiah(totalExpenses)})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            BestSellingProductsChart(
                items = top5Products,
                periodLabel = period.label
            )
        }
    }
}

@Composable
private fun MetricCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(shape = RoundedCornerShape(8.dp), color = containerColor) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accentColor,
                        modifier = Modifier.padding(6.dp)
                    )
                }
            }
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontFamily = JetBrainsMono,
                fontWeight = FontWeight.Bold,
                color = accentColor
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
