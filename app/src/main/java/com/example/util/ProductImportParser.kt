package com.example.util

import java.io.ByteArrayInputStream
import java.math.BigDecimal
import java.util.zip.ZipInputStream

data class ImportedProductRow(
    val rowNumber: Int,
    val name: String,
    val barcode: String,
    val sellPrice: Long,
    val costPrice: Long,
    val stock: Double,
    val category: String,
    val unit: String,
    val minStock: Double,
    val wholesalePrice: Long,
    val minWholesaleQty: Double
)

data class ProductImportResult(
    val rows: List<ImportedProductRow>,
    val errors: List<String>
)

object ProductImportParser {

    val sampleCsv: String = listOf(
        "Nama Produk,Barcode,Harga Jual,Harga Modal,Stok,Kategori,Satuan,Stok Minimum",
        "Produk A,8991001001001,5000,4000,24,Sembako,pcs,5",
        "Produk B,8991001001002,12000,10000,12,Minuman,botol,3",
        "Produk C,8991001001003,2500,2000,50,Makanan,pcs,10",
        "Produk D,8991001001004,18000,15000,8,Sembako,pack,2"
    ).joinToString("\n")

    fun parse(fileName: String, bytes: ByteArray): ProductImportResult {
        val lower = fileName.lowercase()
        val table = when {
            lower.endsWith(".xlsx") -> parseXlsx(bytes)
            lower.endsWith(".csv") || lower.endsWith(".txt") -> parseCsv(bytes.toString(Charsets.UTF_8))
            bytes.size > 2 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte() -> parseXlsx(bytes)
            else -> parseCsv(bytes.toString(Charsets.UTF_8))
        }
        return rowsFromTable(table)
    }

    private fun normalizeHeader(s: String): String =
        s.lowercase().replace(Regex("[^a-z0-9]"), "")

    private val aliases: Map<String, Set<String>> = mapOf(
        "name" to setOf("nama", "namaproduk", "produk", "namabarang", "barang", "name", "product", "productname", "item"),
        "barcode" to setOf("barcode", "kodebarcode", "kode", "sku", "ean", "upc", "kodeproduk"),
        "sellPrice" to setOf("hargajual", "harga", "sellprice", "price", "hargaeceran"),
        "costPrice" to setOf("hargamodal", "modal", "hpp", "hargabeli", "costprice", "cost", "hargakulakan"),
        "stock" to setOf("stok", "stock", "jumlah", "qty", "quantity", "persediaan"),
        "category" to setOf("kategori", "category", "golongan", "kelompok"),
        "unit" to setOf("satuan", "unit", "uom"),
        "minStock" to setOf("stokminimum", "minstok", "minstock", "stokminimal"),
        "wholesalePrice" to setOf("hargagrosir", "grosir", "wholesaleprice"),
        "minWholesaleQty" to setOf("mingrosir", "minqtygrosir", "minwholesaleqty", "jumlahmingrosir")
    )

    private fun rowsFromTable(table: List<List<String>>): ProductImportResult {
        val nonEmpty = table.withIndex().filter { (_, r) -> r.any { it.isNotBlank() } }
        if (nonEmpty.isEmpty()) return ProductImportResult(emptyList(), listOf("File kosong"))
        val headerIdx = nonEmpty.indexOfFirst { (_, r) ->
            val hs = r.map { normalizeHeader(it) }.toSet()
            aliases["name"]!!.any { it in hs }
        }
        if (headerIdx < 0) {
            return ProductImportResult(emptyList(), listOf("Kolom nama produk tidak ditemukan. Baris pertama harus berisi judul kolom, misalnya: Nama Produk, Barcode, Harga Jual, Harga Modal, Stok"))
        }
        val header = nonEmpty[headerIdx].value.map { normalizeHeader(it) }
        val col = mutableMapOf<String, Int>()
        for ((field, names) in aliases) {
            val i = header.indexOfFirst { it in names }
            if (i >= 0) col[field] = i
        }
        fun cell(row: List<String>, field: String): String =
            col[field]?.let { row.getOrNull(it)?.trim() } ?: ""

        val rows = mutableListOf<ImportedProductRow>()
        val errors = mutableListOf<String>()
        for ((origIdx, row) in nonEmpty.drop(headerIdx + 1)) {
            val rowNumber = origIdx + 1
            val name = cell(row, "name")
            if (name.isBlank()) {
                errors += "Baris $rowNumber dilewati: nama produk kosong"
                continue
            }
            val sellRaw = cell(row, "sellPrice")
            val sell = parseMoney(sellRaw)
            if (sellRaw.isNotBlank() && sell == null) {
                errors += "Baris $rowNumber ($name) dilewati: harga jual tidak terbaca"
                continue
            }
            rows += ImportedProductRow(
                rowNumber = rowNumber,
                name = name,
                barcode = cleanBarcode(cell(row, "barcode")),
                sellPrice = sell ?: 0L,
                costPrice = parseMoney(cell(row, "costPrice")) ?: 0L,
                stock = parseQty(cell(row, "stock")) ?: 0.0,
                category = cell(row, "category").ifBlank { "Umum" },
                unit = cell(row, "unit").ifBlank { "pcs" },
                minStock = parseQty(cell(row, "minStock")) ?: 5.0,
                wholesalePrice = parseMoney(cell(row, "wholesalePrice")) ?: 0L,
                minWholesaleQty = parseQty(cell(row, "minWholesaleQty")) ?: 0.0
            )
        }
        return ProductImportResult(rows, errors)
    }

    fun parseMoney(raw: String): Long? {
        val s = raw.trim().replace(Regex("(?i)rp"), "").replace(" ", "")
        if (s.isBlank()) return null
        val cleaned = when {
            s.contains(",") && s.contains(".") -> s.replace(".", "").replace(",", ".")
            s.contains(",") -> {
                val parts = s.split(",")
                if (parts.last().length == 3 && parts.size > 1) s.replace(",", "") else s.replace(",", ".")
            }
            s.count { it == '.' } >= 1 && s.substringAfterLast(".").length == 3 -> s.replace(".", "")
            else -> s
        }
        return cleaned.toDoubleOrNull()?.toLong()
    }

    fun parseQty(raw: String): Double? {
        val s = raw.trim().replace(" ", "")
        if (s.isBlank()) return null
        val cleaned = when {
            s.contains(",") && s.contains(".") -> s.replace(".", "").replace(",", ".")
            s.contains(",") -> s.replace(",", ".")
            s.count { it == '.' } >= 1 && s.substringAfterLast(".").length == 3 && !s.startsWith("0.") -> s.replace(".", "")
            else -> s
        }
        return cleaned.toDoubleOrNull()
    }

    private fun cleanBarcode(raw: String): String {
        val s = raw.trim().removeSuffix(".0")
        return try {
            if (s.contains("E", ignoreCase = true)) BigDecimal(s).toPlainString() else s
        } catch (e: Exception) { s }
    }

    fun parseCsv(text: String): List<List<String>> {
        val clean = text.removePrefix("\uFEFF")
        val firstLine = clean.lineSequence().firstOrNull { it.isNotBlank() } ?: return emptyList()
        val delimiter = listOf(';', ',', '\t').maxByOrNull { d -> firstLine.count { it == d } } ?: ','
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val sb = StringBuilder()
        var inQuotes = false
        var i = 0
        fun endCell() { row.add(sb.toString()); sb.clear() }
        fun endRow() { endCell(); rows.add(row); row = mutableListOf() }
        while (i < clean.length) {
            val c = clean[i]
            when {
                inQuotes && c == '"' && i + 1 < clean.length && clean[i + 1] == '"' -> { sb.append('"'); i++ }
                c == '"' -> inQuotes = !inQuotes
                !inQuotes && c == delimiter -> endCell()
                !inQuotes && c == '\n' -> endRow()
                !inQuotes && c == '\r' -> { /* skip */ }
                else -> sb.append(c)
            }
            i++
        }
        if (sb.isNotEmpty() || row.isNotEmpty()) endRow()
        return rows
    }

    fun parseXlsx(bytes: ByteArray): List<List<String>> {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) entries[entry.name] = zip.readBytes()
                entry = zip.nextEntry
            }
        }
        val shared = entries["xl/sharedStrings.xml"]?.let { xml ->
            Regex("<si>(.*?)</si>", RegexOption.DOT_MATCHES_ALL).findAll(xml.toString(Charsets.UTF_8)).map { si ->
                Regex("<t[^>]*>(.*?)</t>", RegexOption.DOT_MATCHES_ALL).findAll(si.groupValues[1])
                    .joinToString("") { unescapeXml(it.groupValues[1]) }
            }.toList()
        } ?: emptyList()
        val sheetName = entries.keys.filter { it.startsWith("xl/worksheets/") && it.endsWith(".xml") }
            .sorted().firstOrNull() ?: return emptyList()
        val sheet = entries[sheetName]!!.toString(Charsets.UTF_8)
        val rows = mutableListOf<List<String>>()
        for (rowMatch in Regex("<row[^>]*>(.*?)</row>", RegexOption.DOT_MATCHES_ALL).findAll(sheet)) {
            val cells = sortedMapOf<Int, String>()
            for (c in Regex("<c\\s+([^>]*)>(.*?)</c>|<c\\s+([^>]*)/>", RegexOption.DOT_MATCHES_ALL).findAll(rowMatch.groupValues[1])) {
                val attrs = c.groupValues[1].ifBlank { c.groupValues[3] }
                val inner = c.groupValues[2]
                val ref = Regex("r=\"([A-Z]+)[0-9]+\"").find(attrs)?.groupValues?.get(1) ?: continue
                val colIdx = ref.fold(0) { acc, ch -> acc * 26 + (ch - 'A' + 1) } - 1
                val type = Regex("t=\"([^\"]+)\"").find(attrs)?.groupValues?.get(1) ?: ""
                val v = Regex("<v>(.*?)</v>", RegexOption.DOT_MATCHES_ALL).find(inner)?.groupValues?.get(1)
                val value = when (type) {
                    "s" -> v?.toIntOrNull()?.let { shared.getOrNull(it) } ?: ""
                    "inlineStr", "str" -> Regex("<t[^>]*>(.*?)</t>", RegexOption.DOT_MATCHES_ALL)
                        .findAll(inner).joinToString("") { unescapeXml(it.groupValues[1]) }
                        .ifBlank { v?.let { unescapeXml(it) } ?: "" }
                    else -> v?.let { cleanNumeric(it) } ?: ""
                }
                cells[colIdx] = value
            }
            val max = cells.keys.maxOrNull() ?: -1
            rows.add((0..max).map { cells[it] ?: "" })
        }
        return rows
    }

    private fun cleanNumeric(s: String): String {
        return try {
            val bd = BigDecimal(s)
            if (bd.stripTrailingZeros().scale() <= 0) bd.toBigInteger().toString() else bd.toPlainString()
        } catch (e: Exception) { s }
    }

    private fun unescapeXml(s: String): String = s
        .replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"")
        .replace("&apos;", "'").replace("&amp;", "&")
}
