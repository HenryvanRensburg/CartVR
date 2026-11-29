package com.cartvr.app.ui.household

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.cartvr.app.data.local.entity.LogbookEntryEntity
import com.cartvr.app.domain.HouseholdHelpers
import com.cartvr.app.domain.LogbookCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun LogbookTabContent(
    entries: List<LogbookEntryEntity>,
    onEditEntry: (LogbookEntryEntity) -> Unit,
    onDeleteEntry: (LogbookEntryEntity) -> Unit,
    onLoadPhoto: suspend (LogbookEntryEntity) -> File?,
    onAddDueToCalendar: (LogbookEntryEntity) -> Unit
) {
    val context = LocalContext.current
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategoryKey by rememberSaveable { mutableStateOf("all") }
    var confirmDelete by remember { mutableStateOf<LogbookEntryEntity?>(null) }
    var viewingPhotoEntry by remember { mutableStateOf<LogbookEntryEntity?>(null) }

    val filtered = remember(entries, searchQuery, selectedCategoryKey) {
        val q = searchQuery.trim().lowercase()
        entries.filter { entry ->
            val catOk = selectedCategoryKey == "all" ||
                entry.category.equals(selectedCategoryKey, ignoreCase = true)
            val qOk = q.isEmpty() ||
                entry.title.lowercase().contains(q) ||
                (entry.subtitle?.lowercase()?.contains(q) == true) ||
                (entry.referenceCode?.lowercase()?.contains(q) == true) ||
                (entry.notes?.lowercase()?.contains(q) == true)
            catOk && qOk
        }
    }

    val todayIso = remember { LocalDate.now().toString() }

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search warranties, reg numbers, vets, plumbers...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Rounded.Clear, contentDescription = "Clear")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedCategoryKey == "all",
                onClick = { selectedCategoryKey = "all" },
                label = { Text("All", maxLines = 1) }
            )
            LogbookCategory.entries.forEach { cat ->
                FilterChip(
                    selected = selectedCategoryKey == cat.key,
                    onClick = { selectedCategoryKey = cat.key },
                    label = { Text(cat.label, maxLines = 1) }
                )
            }
        }

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Home,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(38.dp)
                        )
                        Text(
                            text = if (entries.isEmpty()) "Your Household Logbook is empty" else "No matching records",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Keep vehicle service dates, appliance warranties, pet vaccinations, and trusted contractors with receipt photos in one place.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.id }) { entry ->
                    LogbookEntryCard(
                        entry = entry,
                        todayIso = todayIso,
                        onEdit = { onEditEntry(entry) },
                        onDelete = { confirmDelete = entry },
                        onViewPhoto = { viewingPhotoEntry = entry },
                        onAddDueToCalendar = { onAddDueToCalendar(entry) },
                        onDial = { raw ->
                            val dial = HouseholdHelpers.normalizeDialNumber(raw)
                            if (dial.isNotEmpty()) {
                                val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$dial"))
                                runCatching { context.startActivity(intent) }
                            }
                        },
                        onWhatsApp = { raw ->
                            HouseholdHelpers.buildWhatsAppUrl(raw)?.let { url ->
                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
                                runCatching { context.startActivity(intent) }
                            }
                        }
                    )
                }
            }
        }
    }

    confirmDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Delete \"${target.title}\"?") },
            text = { Text("This removes the record and any attached photo from your logbook.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteEntry(target)
                        confirmDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = null }) { Text("Cancel") }
            }
        )
    }

    viewingPhotoEntry?.let { entry ->
        LogbookPhotoViewerDialog(
            entry = entry,
            onLoadPhoto = onLoadPhoto,
            onDismiss = { viewingPhotoEntry = null }
        )
    }
}

@Composable
private fun LogbookEntryCard(
    entry: LogbookEntryEntity,
    todayIso: String,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onViewPhoto: () -> Unit,
    onAddDueToCalendar: () -> Unit,
    onDial: (String) -> Unit,
    onWhatsApp: (String) -> Unit
) {
    val category = LogbookCategory.fromKey(entry.category)
    val categoryIcon = when (category) {
        LogbookCategory.HOME -> Icons.Rounded.Home
        LogbookCategory.VEHICLES -> Icons.Rounded.DirectionsCar
        LogbookCategory.PETS -> Icons.Rounded.Pets
        LogbookCategory.CONTRACTORS -> Icons.Rounded.Build
    }
    var menuOpen by remember { mutableStateOf(false) }
    val isDueOrOverdue = !entry.nextDueDate.isNullOrBlank() && entry.nextDueDate <= todayIso

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onEdit),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = categoryIcon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = entry.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Icon(
                                imageVector = if (entry.isShared) Icons.Rounded.People else Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        val subParts = listOfNotNull(
                            category.label,
                            entry.subtitle?.takeIf { it.isNotBlank() }
                        )
                        Text(
                            text = subParts.joinToString(" • "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Box {
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(Icons.Rounded.MoreVert, contentDescription = "Record actions")
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text("Edit") },
                            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                onEdit()
                            }
                        )
                        if (!entry.nextDueDate.isNullOrBlank()) {
                            DropdownMenuItem(
                                text = { Text("Add due date to Calendar") },
                                leadingIcon = { Icon(Icons.Rounded.CalendarMonth, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    onAddDueToCalendar()
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                            leadingIcon = {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                            },
                            onClick = {
                                menuOpen = false
                                onDelete()
                            }
                        )
                    }
                }
            }

            if (!entry.referenceCode.isNullOrBlank() || !entry.lastDate.isNullOrBlank() || !entry.nextDueDate.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    entry.referenceCode?.takeIf { it.isNotBlank() }?.let { ref ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = "Ref: $ref",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    entry.lastDate?.takeIf { it.isNotBlank() }?.let { last ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = "Last: $last",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    entry.nextDueDate?.takeIf { it.isNotBlank() }?.let { due ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (isDueOrOverdue) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer
                            },
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(onClick = onAddDueToCalendar)
                        ) {
                            Text(
                                text = "Due: $due • Tap to remind",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isDueOrOverdue) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                },
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            if (!entry.notes.isNullOrBlank()) {
                Text(
                    text = entry.notes,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(end = 6.dp)
                )
            }

            if (!entry.contactPhone.isNullOrBlank() || !entry.photoPath.isNullOrBlank()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!entry.contactPhone.isNullOrBlank()) {
                        FilledTonalButton(
                            onClick = { onDial(entry.contactPhone) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Call", style = MaterialTheme.typography.labelMedium)
                        }
                        FilledTonalButton(
                            onClick = { onWhatsApp(entry.contactPhone) },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Chat, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("WhatsApp", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    if (!entry.photoPath.isNullOrBlank()) {
                        OutlinedButton(
                            onClick = onViewPhoto,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (entry.photoPendingUpload) "View Photo (Queued)" else "View Photo",
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LogbookPhotoViewerDialog(
    entry: LogbookEntryEntity,
    onLoadPhoto: suspend (LogbookEntryEntity) -> File?,
    onDismiss: () -> Unit
) {
    val photoBitmap by produceState<Bitmap?>(initialValue = null, entry.id, entry.photoPath) {
        val file = onLoadPhoto(entry)
        value = if (file != null && file.exists()) {
            withContext(Dispatchers.IO) {
                runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
            }
        } else {
            null
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = entry.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }

                val bmp = photoBitmap
                if (bmp == null) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator()
                    }
                } else {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = entry.title,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 200.dp, max = 460.dp)
                            .clip(RoundedCornerShape(14.dp))
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogbookEditorSheet(
    initialEntry: LogbookEntryEntity?,
    onLoadPhoto: suspend (LogbookEntryEntity) -> File?,
    onCreateCameraCaptureUri: () -> Pair<Uri, File>?,
    onDismiss: () -> Unit,
    onSave: (
        category: String,
        title: String,
        subtitle: String?,
        referenceCode: String?,
        contactPhone: String?,
        lastDate: String?,
        nextDueDate: String?,
        notes: String?,
        isShared: Boolean,
        newLocalPhotoUri: Uri?,
        removePhoto: Boolean
    ) -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var category by remember(initialEntry?.id) {
        mutableStateOf(LogbookCategory.fromKey(initialEntry?.category).key)
    }
    var title by remember(initialEntry?.id) { mutableStateOf(initialEntry?.title.orEmpty()) }
    var subtitle by remember(initialEntry?.id) { mutableStateOf(initialEntry?.subtitle.orEmpty()) }
    var referenceCode by remember(initialEntry?.id) { mutableStateOf(initialEntry?.referenceCode.orEmpty()) }
    var contactPhone by remember(initialEntry?.id) { mutableStateOf(initialEntry?.contactPhone.orEmpty()) }
    var lastDate by remember(initialEntry?.id) { mutableStateOf(initialEntry?.lastDate.orEmpty()) }
    var nextDueDate by remember(initialEntry?.id) { mutableStateOf(initialEntry?.nextDueDate.orEmpty()) }
    var notes by remember(initialEntry?.id) { mutableStateOf(initialEntry?.notes.orEmpty()) }
    var isShared by remember(initialEntry?.id) { mutableStateOf(initialEntry?.isShared ?: true) }

    var pendingPhotoUri by remember(initialEntry?.id) { mutableStateOf<Uri?>(null) }
    var removePhoto by remember(initialEntry?.id) { mutableStateOf(false) }
    var cameraTempUri by remember { mutableStateOf<Uri?>(null) }

    var pickDateField by remember { mutableStateOf<String?>(null) } // "last" or "due"

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingPhotoUri = uri
            removePhoto = false
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && cameraTempUri != null) {
            pendingPhotoUri = cameraTempUri
            removePhoto = false
        }
    }

    val previewBitmap by produceState<Bitmap?>(
        initialValue = null,
        initialEntry?.id,
        initialEntry?.photoPath,
        pendingPhotoUri,
        removePhoto
    ) {
        value = when {
            removePhoto -> null
            pendingPhotoUri != null -> withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(pendingPhotoUri!!)?.use {
                        BitmapFactory.decodeStream(it)
                    }
                }.getOrNull()
            }
            initialEntry != null && !initialEntry.photoPath.isNullOrBlank() -> {
                val f = onLoadPhoto(initialEntry)
                if (f != null && f.exists()) {
                    withContext(Dispatchers.IO) {
                        runCatching { BitmapFactory.decodeFile(f.absolutePath) }.getOrNull()
                    }
                } else null
            }
            else -> null
        }
    }

    val hasAnyPhoto = !removePhoto && (pendingPhotoUri != null || !initialEntry?.photoPath.isNullOrBlank())

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (initialEntry == null) "New Logbook Record" else "Edit Record",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LogbookCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = category == cat.key,
                        onClick = { category = cat.key },
                        label = { Text(cat.label, maxLines = 1) }
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Title") },
                placeholder = {
                    Text(
                        when (LogbookCategory.fromKey(category)) {
                            LogbookCategory.HOME -> "e.g. Samsung Fridge, Pool Pump"
                            LogbookCategory.VEHICLES -> "e.g. Toyota Hilux, VW Polo"
                            LogbookCategory.PETS -> "e.g. Amos Vaccination, Vet Record"
                            LogbookCategory.CONTRACTORS -> "e.g. Johan Plumber"
                        }
                    )
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = subtitle,
                onValueChange = { subtitle = it },
                label = { Text("Details / Model / Reg / Trade (optional)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = referenceCode,
                    onValueChange = { referenceCode = it },
                    label = { Text("Serial / Ref / Tyre") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = contactPhone,
                    onValueChange = { contactPhone = it },
                    label = { Text("Phone (optional)") },
                    placeholder = { Text("082 555 1234") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = { pickDateField = "last" },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = if (lastDate.isBlank()) "Last Date" else "Last: $lastDate",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = { pickDateField = "due" },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = if (nextDueDate.isBlank()) "Next Due Date" else "Due: $nextDueDate",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Photo attachment controls
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Receipt / Warranty Photo (optional)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = {
                            galleryLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Gallery", maxLines = 1)
                    }
                    FilledTonalButton(
                        onClick = {
                            val pair = onCreateCameraCaptureUri()
                            if (pair != null) {
                                cameraTempUri = pair.first
                                cameraLauncher.launch(pair.first)
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.AddAPhoto, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Camera", maxLines = 1)
                    }
                }

                if (hasAnyPhoto) {
                    previewBitmap?.let { bmp ->
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Attached photo preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(150.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                    }
                    TextButton(
                        onClick = {
                            pendingPhotoUri = null
                            removePhoto = true
                        }
                    ) {
                        Text("Remove Photo", color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Notes (optional)") },
                maxLines = 3,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("Share with adults in household", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                Switch(checked = isShared, onCheckedChange = { isShared = it })
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        onSave(
                            category,
                            title.trim(),
                            subtitle.trim().ifBlank { null },
                            referenceCode.trim().ifBlank { null },
                            contactPhone.trim().ifBlank { null },
                            lastDate.trim().ifBlank { null },
                            nextDueDate.trim().ifBlank { null },
                            notes.trim().ifBlank { null },
                            isShared,
                            pendingPhotoUri,
                            removePhoto
                        )
                    },
                    enabled = title.isNotBlank(),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Save Record")
                }
            }
        }
    }

    pickDateField?.let { field ->
        val initialIso = if (field == "last") lastDate else nextDueDate
        val initialMillis = runCatching {
            LocalDate.parse(initialIso).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }.getOrElse { Instant.now().toEpochMilli() }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)

        DatePickerDialog(
            onDismissRequest = { pickDateField = null },
            confirmButton = {
                TextButton(
                    onClick = {
                        val ms = datePickerState.selectedDateMillis
                        if (ms != null) {
                            val chosen = Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate().toString()
                            if (field == "last") lastDate = chosen else nextDueDate = chosen
                        }
                        pickDateField = null
                    }
                ) { Text("OK") }
            },
            dismissButton = {
                Row {
                    if (initialIso.isNotBlank()) {
                        TextButton(
                            onClick = {
                                if (field == "last") lastDate = "" else nextDueDate = ""
                                pickDateField = null
                            }
                        ) { Text("Clear") }
                    }
                    TextButton(onClick = { pickDateField = null }) { Text("Cancel") }
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}
