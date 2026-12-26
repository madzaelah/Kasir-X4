package com.example.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

object Formatters {
    private val idLocale = Locale("id", "ID")

    private val rupiahFormat = DecimalFormat("#,###", DecimalFormatSymbols(idLocale).apply {
        groupingSeparator = '.'
        decimalSeparator = ','
    })

    private val qtyFormat = DecimalFormat("#.##", DecimalFormatSymbols(idLocale).apply {
        groupingSeparator = '.'
        decimalSeparator = ','
    })

    private val dateTimeFormat = SimpleDateFormat("dd MMM yyyy, HH:mm", idLocale)
    private val shortDateFormat = SimpleDateFormat("dd/MM/yyyy", idLocale)
    private val timeFormat = SimpleDateFormat("HH:mm", idLocale)
    private val invoiceDateFormat = SimpleDateFormat("yyyyMMdd", idLocale)

    fun formatRupiah(amount: Long): String {
        return if (amount < 0) "-Rp${rupiahFormat.format(-amount)}" else "Rp${rupiahFormat.format(amount)}"
    }

    /** Angka besar selalu pakai pemisah ribuan titik: 22.000, 150.000, 1.250.000. */
    fun formatNumber(amount: Long): String = rupiahFormat.format(amount)

    fun formatQty(qty: Double): String {
        val rounded = (qty * 100.0).roundToLong() / 100.0
        return if (rounded % 1.0 == 0.0) {
            rupiahFormat.format(rounded.toLong())
        } else {
            qtyFormat.format(rounded)
        }
    }

    fun formatDateTime(millis: Long): String = dateTimeFormat.format(Date(millis))
    fun formatShortDate(millis: Long): String = shortDateFormat.format(Date(millis))
    fun formatTime(millis: Long): String = timeFormat.format(Date(millis))
    fun formatInvoiceDate(millis: Long): String = invoiceDateFormat.format(Date(millis))

    fun startOfTodayMillis(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun startOfWeekMillis(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        cal.add(Calendar.DAY_OF_YEAR, -6)
        return cal.timeInMillis
    }

    fun startOfMonthMillis(): Long {
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }
}

object PosConstants {
    val CATEGORIES = listOf(
        "Beras & Biji-bijian",
        "Minyak & Bumbu",
        "Mie Instan",
        "Minuman",
        "Makanan & Snack",
        "Sabun & Kebutuhan Rumah",
        "Rokok",
        "Lainnya"
    )

    val UNITS = listOf("pcs", "ball", "karton", "dus", "pack", "renteng", "kg", "liter", "botol")

    val EXPENSE_CATEGORIES = listOf("Operasional", "Kulakan/Stok", "Lainnya")

    val NOTE_CATEGORIES = listOf("KIRIM BARANG", "AMBIL DI TOKO", "Pengingat Toko", "Lainnya")

    val NOTE_TIME_PRESETS = listOf(
        "Hari ini 10:00",
        "Hari ini 12:00",
        "Hari ini 14:00",
        "Hari ini 16:00",
        "Hari ini 19:00",
        "Besok Pagi"
    )
}
