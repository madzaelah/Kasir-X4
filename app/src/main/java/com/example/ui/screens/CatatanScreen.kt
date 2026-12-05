package com.example.ui.screens

import android.app.TimePickerDialog
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.local.entity.OrderNoteEntity
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AmberWarningBg
import com.example.ui.theme.EmeraldProfit
import com.example.ui.theme.EmeraldProfitBg
import com.example.util.Formatters
import com.example.util.PosConstants
import java.util.Calendar
import java.util.Locale

private enum class NoteFilter { AKTIF, SELESAI, SEMUA }

@Composable
fun CatatanScreen(
    notes: List<OrderNoteEntity>,
    onSaveNote: (existingNote: OrderNoteEntity?, title: String, category: String, scheduleTime: String, detail: String) -> Unit,
    onToggleDone: (OrderNoteEntity) -> Unit,
    onDeleteNote: (OrderNoteEntity) -> Unit
) {
    var selectedFilter by remember { mutableStateOf(NoteFilter.AKTIF) }
    var showFormDialog by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<OrderNoteEntity?>(null) }
    var presetCategory by remember { mutableStateOf(PosConstants.NOTE_CATEGORIES.first()) }
    var noteToDelete by remember { mutableStateOf<OrderNoteEntity?>(null) }

    val activeNotes = remember(notes) { notes.filter { !it.isDone } }
    val doneNotes = remember(notes) { notes.filter { it.isDone } }
    val deliveryCount = remember(activeNotes) {
        activeNotes.count { it.category == "KIRIM BARANG" || it.category == "Order COD" }
    }
    val pickupCount = remember(activeNotes) {
        activeNotes.count { it.category == "AMBIL DI TOKO" || it.category == "Jemput Orderan" }
    }

    val visibleNotes = remember(notes, selectedFilter) {
        when (selectedFilter) {
            NoteFilter.AKTIF -> notes.filter { !it.isDone }
            NoteFilter.SELESAI -> notes.filter { it.isDone }
            NoteFilter.SEMUA -> notes
        }
    }

    Scaffold(
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    editingNote = null
                    presetCategory = PosConstants.NOTE_CATEGORIES.first()
                    showFormDialog = true
                },
                icon = { Icon(Icons.Default.Add, contentDescription = null) },
                text = { Text("Tambah Catatan") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = Color.White,
                modifier = Modifier.testTag("add_note_fab")
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Summary header card
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier
                        .widthIn(max = 820.dp)
                        .fillMaxWidth()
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
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(42.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.EditNote,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }
                                }
                                Column {
                                    Text(
                                        text = "Catatan & Pengingat Order",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = "${activeNotes.size} aktif • $deliveryCount kirim • $pickupCount ambil di toko",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    editingNote = null
                                    presetCategory = "KIRIM BARANG"
                                    showFormDialog = true
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("quick_add_cod_button")
                            ) {
                                Icon(Icons.Default.LocalShipping, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "KIRIM BARANG",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    editingNote = null
                                    presetCategory = "AMBIL DI TOKO"
                                    showFormDialog = true
                                },
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("quick_add_pickup_button")
                            ) {
                                Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "AMBIL DI TOKO",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Filter chips
            item {
                Row(
                    modifier = Modifier
                        .widthIn(max = 820.dp)
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedFilter == NoteFilter.AKTIF,
                        onClick = { selectedFilter = NoteFilter.AKTIF },
                        label = { Text("Aktif (${activeNotes.size})") },
                        modifier = Modifier.testTag("filter_notes_aktif")
                    )
                    FilterChip(
                        selected = selectedFilter == NoteFilter.SELESAI,
                        onClick = { selectedFilter = NoteFilter.SELESAI },
                        label = { Text("Selesai (${doneNotes.size})") },
                        modifier = Modifier.testTag("filter_notes_selesai")
                    )
                    FilterChip(
                        selected = selectedFilter == NoteFilter.SEMUA,
                        onClick = { selectedFilter = NoteFilter.SEMUA },
                        label = { Text("Semua (${notes.size})") },
                        modifier = Modifier.testTag("filter_notes_semua")
                    )
                }
            }

            if (visibleNotes.isEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .widthIn(max = 820.dp)
                            .fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(56.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.NotificationsActive,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                            }
                            Text(
                                text = when (selectedFilter) {
                                    NoteFilter.AKTIF -> "Belum ada pengingat aktif"
                                    NoteFilter.SELESAI -> "Belum ada catatan selesai"
                                    NoteFilter.SEMUA -> "Belum ada catatan tersimpan"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Simpan catatan kirim barang, jadwal ambil di toko, atau pengingat toko agar shift kasir tidak terlewat.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Button(
                                onClick = {
                                    editingNote = null
                                    presetCategory = PosConstants.NOTE_CATEGORIES.first()
                                    showFormDialog = true
                                },
                                modifier = Modifier.testTag("empty_add_note_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Buat Catatan Baru")
                            }
                        }
                    }
                }
            } else {
                items(visibleNotes, key = { it.id }) { note ->
                    OrderNoteCard(
                        note = note,
                        onToggleDone = { onToggleDone(note) },
                        onEdit = {
                            editingNote = note
                            presetCategory = note.category
                            showFormDialog = true
                        },
                        onDelete = { noteToDelete = note },
                        modifier = Modifier
                            .widthIn(max = 820.dp)
                            .fillMaxWidth()
                    )
                }
            }
        }
    }

    if (showFormDialog) {
        OrderNoteFormDialog(
            initialNote = editingNote,
            initialCategory = editingNote?.category ?: presetCategory,
            onDismiss = { showFormDialog = false },
            onConfirm = { title, category, scheduleTime, detail ->
                onSaveNote(editingNote, title, category, scheduleTime, detail)
                showFormDialog = false
            }
        )
    }

    noteToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { noteToDelete = null },
            title = { Text("Hapus Catatan?") },
            text = { Text("Catatan '${target.title}' akan dihapus permanen.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteNote(target)
                        noteToDelete = null
                    }
                ) {
                    Text("Hapus")
                }
            },
            dismissButton = {
                TextButton(onClick = { noteToDelete = null }) {
                    Text("Batal")
                }
            }
        )
    }
}

@Composable
private fun OrderNoteCard(
    note: OrderNoteEntity,
    onToggleDone: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (badgeBg, badgeFg) = when (note.category) {
        "KIRIM BARANG", "Order COD" -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.primary
        "AMBIL DI TOKO", "Jemput Orderan" -> AmberWarningBg to AmberWarning
        "Antar Kurir" -> EmeraldProfitBg to EmeraldProfit
        else -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (note.isDone) MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(
            width = 1.dp,
            color = if (note.isDone) MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
            else MaterialTheme.colorScheme.outline
        ),
        modifier = modifier.testTag("note_card_${note.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = badgeBg
                    ) {
                        Text(
                            text = note.category,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = badgeFg,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    if (note.scheduleTime.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = AmberWarningBg
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Schedule,
                                    contentDescription = null,
                                    tint = AmberWarning,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = note.scheduleTime,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = AmberWarning,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                IconButton(
                    onClick = onToggleDone,
                    modifier = Modifier.testTag("toggle_note_${note.id}")
                ) {
                    Icon(
                        imageVector = if (note.isDone) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                        contentDescription = if (note.isDone) "Tandai aktif lagi" else "Tandai selesai",
                        tint = if (note.isDone) EmeraldProfit else MaterialTheme.colorScheme.primary
                    )
                }
            }

            Text(
                text = note.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textDecoration = if (note.isDone) TextDecoration.LineThrough else TextDecoration.None,
                color = if (note.isDone) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
            )

            if (note.detail.isNotBlank()) {
                Text(
                    text = note.detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Oleh ${note.authorName} • ${Formatters.formatDateTime(note.updatedAtMillis)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("edit_note_${note.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Edit Catatan",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_note_${note.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Hapus Catatan",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OrderNoteFormDialog(
    initialNote: OrderNoteEntity?,
    initialCategory: String,
    onDismiss: () -> Unit,
    onConfirm: (title: String, category: String, scheduleTime: String, detail: String) -> Unit
) {
    val context = LocalContext.current
    var title by remember(initialNote) { mutableStateOf(initialNote?.title ?: "") }
    var category by remember(initialNote, initialCategory) {
        mutableStateOf(initialNote?.category ?: initialCategory)
    }
    var scheduleTime by remember(initialNote) { mutableStateOf(initialNote?.scheduleTime ?: "") }
    var detail by remember(initialNote) { mutableStateOf(initialNote?.detail ?: "") }

    val titlePlaceholder = when (category) {
        "KIRIM BARANG", "Order COD" -> "Contoh: Kirim Beras 5kg & Telur - Bu Ani"
        "AMBIL DI TOKO", "Jemput Orderan" -> "Contoh: Ambil di toko Pak Budi (2 dus air)"
        "Antar Kurir" -> "Contoh: Kirim pesanan warung Jl. Mawar"
        else -> "Contoh: Cek stok minyak goreng sore ini"
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .widthIn(max = 520.dp)
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Storefront,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (initialNote == null) "Tambah Catatan Pengingat" else "Edit Catatan",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                Text(
                    text = "Jenis Pengingat",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PosConstants.NOTE_CATEGORIES.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat) }
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Judul / Pesanan *") },
                    placeholder = { Text(titlePlaceholder) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("note_title_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = scheduleTime,
                        onValueChange = { scheduleTime = it },
                        label = { Text("Jam / Jadwal") },
                        placeholder = { Text("Mis. Hari ini 15:30") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("note_schedule_input")
                    )
                    OutlinedButton(
                        onClick = {
                            val cal = Calendar.getInstance()
                            TimePickerDialog(
                                context,
                                { _, hour, minute ->
                                    scheduleTime = String.format(
                                        Locale.getDefault(),
                                        "Hari ini %02d:%02d",
                                        hour,
                                        minute
                                    )
                                },
                                cal.get(Calendar.HOUR_OF_DAY),
                                cal.get(Calendar.MINUTE),
                                true
                            ).show()
                        },
                        modifier = Modifier.height(54.dp)
                    ) {
                        Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Jam")
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PosConstants.NOTE_TIME_PRESETS.forEach { preset ->
                        FilterChip(
                            selected = scheduleTime == preset,
                            onClick = { scheduleTime = preset },
                            label = { Text(preset) }
                        )
                    }
                }

                OutlinedTextField(
                    value = detail,
                    onValueChange = { detail = it },
                    label = { Text("Detail / Alamat / Nominal (Opsional)") },
                    placeholder = { Text("Mis. Total Rp85.000, kirim ke Jl. Melati No. 8") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("note_detail_input")
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Batal")
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onConfirm(title, category, scheduleTime, detail) },
                        enabled = title.trim().isNotEmpty(),
                        modifier = Modifier.testTag("save_note_button")
                    ) {
                        Text("Simpan Catatan")
                    }
                }
            }
        }
    }
}
