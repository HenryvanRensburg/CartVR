package com.cartvr.app.ui.household

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.material.icons.rounded.AutoAwesome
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
import androidx.compose.material.icons.rounded.ZoomIn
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.cartvr.app.data.local.entity.LogbookEntryEntity
import com.cartvr.app.data.ocr.InvoiceTextRecognizer
import com.cartvr.app.data.storage.InvoiceImageDecoder
import com.cartvr.app.domain.HouseholdHelpers
import com.cartvr.app.domain.LogbookCategory
import com.cartvr.app.domain.LogbookServiceDetails
import com.cartvr.app.domain.ParsedServiceInvoice
import com.cartvr.app.domain.ServiceIntervalPreset
import com.cartvr.app.domain.ServiceInvoiceParser
import com.cartvr.app.domain.ZarMoney
import kotlinx.coroutines.launch
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

@Composable
fun LogbookTabContent(
    entries: List<LogbookEntryEntity>,
    onEditEntry: (LogbookEntryEntity) -> Unit,
    onLogNewVehicleService: (LogbookEntryEntity) -> Unit,
    onDeleteEntry: (LogbookEntryEntity) -> Unit,
    onLoadPhoto: suspend (LogbookEntryEntity) -> File?,
    onAddDueToCalendar: (LogbookEntryEntity) -> Unit
) {
    val context = LocalContext.current
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategoryKey by rememberSaveable { mutableStateOf("all") }
    var selectedVehicleKey by rememberSaveable { mutableStateOf("all") }
    var confirmDelete by remember { mutableStateOf<LogbookEntryEntity?>(null) }
    var viewingPhotoEntry by remember { mutableStateOf<LogbookEntryEntity?>(null) }

    val vehicleTitles = remember(entries) {
        entries
            .filter { it.category.equals(LogbookCategory.VEHICLES.key, ignoreCase = true) }
            .map { it.title.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .sortedBy { it.lowercase() }
    }

    val isVehicleFilter = selectedCategoryKey == LogbookCategory.VEHICLES.key

    val filtered = remember(entries, searchQuery, selectedCategoryKey, selectedVehicleKey) {
        val q = searchQuery.trim().lowercase()
        val matched = entries.filter { entry ->
            val catOk = selectedCategoryKey == "all" ||
                entry.category.equals(selectedCategoryKey, ignoreCase = true)
            val vehicleOk = !isVehicleFilter ||
                selectedVehicleKey == "all" ||
                entry.title.trim().equals(selectedVehicleKey, ignoreCase = true)
            val qOk = q.isEmpty() ||
                entry.title.lowercase().contains(q) ||
                (entry.subtitle?.lowercase()?.contains(q) == true) ||
                (entry.referenceCode?.lowercase()?.contains(q) == true) ||
                (entry.serviceProvider?.lowercase()?.contains(q) == true) ||
                (entry.invoiceNumber?.lowercase()?.contains(q) == true) ||
                (entry.notes?.lowercase()?.contains(q) == true)
            catOk && vehicleOk && qOk
        }
        if (isVehicleFilter) {
            matched.sortedWith(
                compareByDescending<LogbookEntryEntity> { it.lastDate ?: "" }
                    .thenByDescending { it.updatedAt }
            )
        } else {
            matched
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
                    onClick = {
                        selectedCategoryKey = cat.key
                        if (cat != LogbookCategory.VEHICLES) {
                            selectedVehicleKey = "all"
                        }
                    },
                    label = { Text(cat.label, maxLines = 1) }
                )
            }
        }

        if (isVehicleFilter && vehicleTitles.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedVehicleKey == "all",
                    onClick = { selectedVehicleKey = "all" },
                    label = { Text("All Vehicles", maxLines = 1) }
                )
                vehicleTitles.forEach { vehicleName ->
                    FilterChip(
                        selected = selectedVehicleKey.equals(vehicleName, ignoreCase = true),
                        onClick = { selectedVehicleKey = vehicleName },
                        label = { Text(vehicleName, maxLines = 1) }
                    )
                }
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
                        onLogNewService = if (entry.category.equals(LogbookCategory.VEHICLES.key, ignoreCase = true)) {
                            { onLogNewVehicleService(entry) }
                        } else {
                            null
                        },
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
    onLogNewService: (() -> Unit)? = null,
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
                        if (onLogNewService != null) {
                            DropdownMenuItem(
                                text = { Text("Log New Service") },
                                leadingIcon = { Icon(Icons.Rounded.DirectionsCar, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    onLogNewService()
                                }
                            )
                        }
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
                                text = if (category == LogbookCategory.VEHICLES) "Service: $last" else "Last: $last",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    entry.nextDueDate?.takeIf { it.isNotBlank() }?.let { due ->
                        if (category != LogbookCategory.VEHICLES || entry.nextServiceKm == null) {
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
            }

            val hasServiceMetadata = entry.serviceMileageKm != null ||
                entry.serviceCost != null ||
                !entry.serviceProvider.isNullOrBlank() ||
                !entry.invoiceNumber.isNullOrBlank()
            if (hasServiceMetadata) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    entry.serviceMileageKm?.let { km ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = HouseholdHelpers.formatKm(km),
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    entry.serviceCost?.let { cost ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = ZarMoney.formatZar(cost, alwaysShowCents = true),
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    entry.serviceProvider?.takeIf { it.isNotBlank() }?.let { provider ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = provider,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    entry.invoiceNumber?.takeIf { it.isNotBlank() }?.let { inv ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Text(
                                text = "Inv: $inv",
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            if (category == LogbookCategory.VEHICLES && entry.nextServiceKm != null) {
                val nextParts = buildList {
                    entry.nextServiceKm?.let { add(HouseholdHelpers.formatKm(it)) }
                    entry.nextDueDate?.takeIf { it.isNotBlank() }?.let { add(it) }
                }
                if (nextParts.isNotEmpty()) {
                    val hasDueDate = !entry.nextDueDate.isNullOrBlank()
                    val nextLabel = "Next service: ${nextParts.joinToString(" or ")}" +
                        if (hasDueDate) " • Tap to remind" else ""
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isDueOrOverdue) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .let { mod ->
                                if (hasDueDate) mod.clickable(onClick = onAddDueToCalendar) else mod
                            }
                    ) {
                        Text(
                            text = nextLabel,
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
            InvoiceImageDecoder.decodeFile(file)
        } else {
            null
        }
    }

    ZoomableInvoiceViewer(
        bitmap = photoBitmap,
        title = entry.title,
        onDismiss = onDismiss
    )
}

@Composable
private fun ZoomableInvoiceViewer(
    bitmap: Bitmap?,
    title: String,
    onDismiss: () -> Unit
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            if (bitmap == null) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = Color.White)
                }
            } else {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = title,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                val nextScale = (scale * zoom).coerceIn(1f, 6f)
                                scale = nextScale
                                offset = if (nextScale <= 1.01f) {
                                    Offset.Zero
                                } else {
                                    offset + pan
                                }
                            }
                        }
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onDoubleTap = {
                                    if (scale > 1.05f) {
                                        scale = 1f
                                        offset = Offset.Zero
                                    } else {
                                        scale = 2.5f
                                    }
                                }
                            )
                        }
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offset.x,
                            translationY = offset.y
                        )
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = Color.Black.copy(alpha = 0.55f),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    text = "Pinch or double-tap to zoom",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LogbookEditorSheet(
    initialEntry: LogbookEntryEntity?,
    prefillVehicle: LogbookEntryEntity? = null,
    existingVehicles: List<LogbookEntryEntity> = emptyList(),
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
        removePhoto: Boolean,
        service: LogbookServiceDetails,
        scheduleCalendarReminder: Boolean
    ) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val seedSource = initialEntry ?: prefillVehicle

    var category by remember(initialEntry?.id, prefillVehicle?.id) {
        mutableStateOf(
            if (prefillVehicle != null) LogbookCategory.VEHICLES.key
            else LogbookCategory.fromKey(initialEntry?.category).key
        )
    }
    var title by remember(initialEntry?.id, prefillVehicle?.id) { mutableStateOf(seedSource?.title.orEmpty()) }
    var subtitle by remember(initialEntry?.id, prefillVehicle?.id) { mutableStateOf(seedSource?.subtitle.orEmpty()) }
    var referenceCode by remember(initialEntry?.id, prefillVehicle?.id) { mutableStateOf(initialEntry?.referenceCode.orEmpty()) }
    var contactPhone by remember(initialEntry?.id, prefillVehicle?.id) { mutableStateOf(seedSource?.contactPhone.orEmpty()) }
    var lastDate by remember(initialEntry?.id, prefillVehicle?.id) { mutableStateOf(initialEntry?.lastDate.orEmpty()) }
    var nextDueDate by remember(initialEntry?.id, prefillVehicle?.id) { mutableStateOf(initialEntry?.nextDueDate.orEmpty()) }
    var notes by remember(initialEntry?.id, prefillVehicle?.id) { mutableStateOf(initialEntry?.notes.orEmpty()) }
    var isShared by remember(initialEntry?.id, prefillVehicle?.id) { mutableStateOf(seedSource?.isShared ?: true) }
    var scheduleCalendarReminder by remember(initialEntry?.id, prefillVehicle?.id) {
        mutableStateOf(false)
    }

    var serviceMileage by remember(initialEntry?.id) {
        mutableStateOf(initialEntry?.serviceMileageKm?.toString().orEmpty())
    }
    var serviceCost by remember(initialEntry?.id) {
        mutableStateOf(
            initialEntry?.serviceCost?.let { String.format(Locale.US, "%.2f", it) }.orEmpty()
        )
    }
    var serviceProvider by remember(initialEntry?.id) {
        mutableStateOf(initialEntry?.serviceProvider.orEmpty())
    }
    var invoiceNumber by remember(initialEntry?.id) {
        mutableStateOf(initialEntry?.invoiceNumber.orEmpty())
    }
    var nextServiceKm by remember(initialEntry?.id) {
        mutableStateOf(initialEntry?.nextServiceKm?.toString().orEmpty())
    }
    var intervalPreset by remember(initialEntry?.id, prefillVehicle?.id) {
        mutableStateOf(ServiceIntervalPreset.CAR_SERVICE)
    }
    var customIntervalKm by remember(initialEntry?.id, prefillVehicle?.id) {
        mutableStateOf("10000")
    }
    var customIntervalMonths by remember(initialEntry?.id, prefillVehicle?.id) {
        mutableStateOf("6")
    }

    val activeIntervalKm = if (intervalPreset == ServiceIntervalPreset.CUSTOM) {
        customIntervalKm.filter { it.isDigit() }.toIntOrNull()?.coerceIn(500, 100_000) ?: 10_000
    } else {
        intervalPreset.defaultKm
    }
    val activeIntervalMonths = if (intervalPreset == ServiceIntervalPreset.CUSTOM) {
        customIntervalMonths.filter { it.isDigit() }.toLongOrNull()?.coerceIn(1L, 60L) ?: 12L
    } else {
        intervalPreset.defaultMonths
    }

    fun applyIntervalTargets(kmInterval: Int, monthsInterval: Long) {
        val kmVal = serviceMileage.filter { it.isDigit() }.toIntOrNull()
        ServiceInvoiceParser.nextServiceKm(kmVal, kmInterval)?.let {
            nextServiceKm = it.toString()
        }
        ServiceInvoiceParser.nextServiceDate(lastDate, monthsInterval)?.let {
            nextDueDate = it
            scheduleCalendarReminder = true
        }
    }

    var pendingPhotoUri by remember(initialEntry?.id) { mutableStateOf<Uri?>(null) }
    var removePhoto by remember(initialEntry?.id) { mutableStateOf(false) }
    var cameraTempUri by remember { mutableStateOf<Uri?>(null) }
    var showFullViewer by remember(initialEntry?.id) { mutableStateOf(false) }

    var isScanning by remember(initialEntry?.id) { mutableStateOf(false) }
    var scanResult by remember(initialEntry?.id) { mutableStateOf<ParsedServiceInvoice?>(null) }
    var scanMessage by remember(initialEntry?.id) { mutableStateOf<String?>(null) }
    var lastAutoScannedUri by remember(initialEntry?.id) { mutableStateOf<Uri?>(null) }

    var pickDateField by remember { mutableStateOf<String?>(null) } // "last" or "due"

    val isVehicleCategory = category == LogbookCategory.VEHICLES.key

    fun startInvoiceScan() {
        if (isScanning) return
        coroutineScope.launch {
            isScanning = true
            scanMessage = null
            try {
                val targetUri = pendingPhotoUri ?: initialEntry?.let { entry ->
                    onLoadPhoto(entry)?.let { file -> Uri.fromFile(file) }
                }
                if (targetUri == null) {
                    scanMessage = "Couldn't load the photo to scan."
                    return@launch
                }
                val rawText = InvoiceTextRecognizer.readText(context, targetUri)
                if (rawText.isNullOrBlank()) {
                    scanMessage = "Couldn't read details from this photo. Try a clearer, flat, well-lit photo — or type them in."
                    return@launch
                }
                val parsed = ServiceInvoiceParser.parse(rawText)
                if (!parsed.hasAnything) {
                    scanMessage = "Couldn't read details from this photo. Try a clearer, flat, well-lit photo — or type them in."
                } else {
                    scanResult = parsed
                }
            } finally {
                isScanning = false
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingPhotoUri = uri
            removePhoto = false
            scanMessage = null
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        if (success && cameraTempUri != null) {
            pendingPhotoUri = cameraTempUri
            removePhoto = false
            scanMessage = null
        }
    }

    LaunchedEffect(pendingPhotoUri, isVehicleCategory) {
        val uri = pendingPhotoUri
        if (uri != null && isVehicleCategory && uri != lastAutoScannedUri) {
            lastAutoScannedUri = uri
            startInvoiceScan()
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
            pendingPhotoUri != null -> InvoiceImageDecoder.decodeUri(context, pendingPhotoUri!!)
            initialEntry != null && !initialEntry.photoPath.isNullOrBlank() -> {
                val f = onLoadPhoto(initialEntry)
                if (f != null && f.exists()) InvoiceImageDecoder.decodeFile(f) else null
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

            if (isVehicleCategory && initialEntry == null && existingVehicles.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Vehicle",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        existingVehicles.forEach { vehicle ->
                            val selected = title.trim().equals(vehicle.title.trim(), ignoreCase = true)
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    title = vehicle.title
                                    if (!vehicle.subtitle.isNullOrBlank()) subtitle = vehicle.subtitle
                                    if (contactPhone.isBlank() && !vehicle.contactPhone.isNullOrBlank()) {
                                        contactPhone = vehicle.contactPhone
                                    }
                                    isShared = vehicle.isShared
                                },
                                label = { Text(vehicle.title, maxLines = 1) }
                            )
                        }
                        FilterChip(
                            selected = existingVehicles.none { it.title.trim().equals(title.trim(), ignoreCase = true) },
                            onClick = {
                                title = ""
                                subtitle = ""
                            },
                            label = { Text("+ New Vehicle", maxLines = 1) }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(if (isVehicleCategory) "Vehicle Name" else "Title") },
                placeholder = {
                    Text(
                        when (LogbookCategory.fromKey(category)) {
                            LogbookCategory.HOME -> "e.g. Samsung Fridge, Pool Pump"
                            LogbookCategory.VEHICLES -> "e.g. Mercedes C200K, Toyota Hilux"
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
                        text = when {
                            isVehicleCategory && lastDate.isBlank() -> "Service Date"
                            isVehicleCategory -> "Service: $lastDate"
                            lastDate.isBlank() -> "Last Date"
                            else -> "Last: $lastDate"
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = { pickDateField = "due" },
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = when {
                            isVehicleCategory && nextDueDate.isBlank() -> "Next Service"
                            isVehicleCategory -> "Next: $nextDueDate"
                            nextDueDate.isBlank() -> "Next Due Date"
                            else -> "Due: $nextDueDate"
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Photo attachment controls
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (isVehicleCategory) "Service Invoice / Receipt Photo (optional)" else "Receipt / Warranty Photo (optional)",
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
                            contentDescription = "Attached invoice preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 120.dp, max = 340.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { showFullViewer = true }
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.clickable { showFullViewer = true }
                        ) {
                            Icon(
                                Icons.Rounded.ZoomIn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Tap to view full invoice",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    if (isVehicleCategory) {
                        FilledTonalButton(
                            onClick = { startInvoiceScan() },
                            enabled = !isScanning,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (isScanning) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Reading invoice…")
                            } else {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Scan Invoice with AI")
                            }
                        }
                    }

                    scanMessage?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    TextButton(
                        onClick = {
                            pendingPhotoUri = null
                            removePhoto = true
                            scanMessage = null
                        }
                    ) {
                        Text("Remove Photo", color = MaterialTheme.colorScheme.error)
                    }
                }
            }

            if (isVehicleCategory) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Service Details",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = serviceMileage,
                            onValueChange = { raw -> serviceMileage = raw.filter { it.isDigit() } },
                            label = { Text("Mileage at Service (km)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = serviceCost,
                            onValueChange = { serviceCost = it },
                            label = { Text("Service Cost (R)") },
                            prefix = { Text("R ") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    OutlinedTextField(
                        value = serviceProvider,
                        onValueChange = { serviceProvider = it },
                        label = { Text("Service Provider") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = invoiceNumber,
                            onValueChange = { invoiceNumber = it },
                            label = { Text("Invoice No.") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = nextServiceKm,
                            onValueChange = { raw -> nextServiceKm = raw.filter { it.isDigit() } },
                            label = { Text("Next Service at (km)") },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Text(
                        text = "Service Interval",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ServiceIntervalPreset.entries.forEach { preset ->
                            FilterChip(
                                selected = intervalPreset == preset,
                                onClick = {
                                    intervalPreset = preset
                                    if (preset != ServiceIntervalPreset.CUSTOM) {
                                        applyIntervalTargets(preset.defaultKm, preset.defaultMonths)
                                    }
                                },
                                label = { Text(preset.chipLabel, maxLines = 1) }
                            )
                        }
                    }

                    if (intervalPreset == ServiceIntervalPreset.CUSTOM) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = customIntervalKm,
                                onValueChange = { raw -> customIntervalKm = raw.filter { it.isDigit() } },
                                label = { Text("Every (km)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = customIntervalMonths,
                                onValueChange = { raw -> customIntervalMonths = raw.filter { it.isDigit() } },
                                label = { Text("Every (months)") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    TextButton(
                        onClick = { applyIntervalTargets(activeIntervalKm, activeIntervalMonths) },
                        enabled = serviceMileage.isNotBlank() || lastDate.isNotBlank()
                    ) {
                        Text("Set next service (+${HouseholdHelpers.formatKm(activeIntervalKm)} / +$activeIntervalMonths mo)")
                    }

                    val targetKmInt = nextServiceKm.filter { it.isDigit() }.toIntOrNull()
                    if (targetKmInt != null || nextDueDate.isNotBlank()) {
                        val kmPart = targetKmInt?.let { HouseholdHelpers.formatKm(it) }
                        val datePart = nextDueDate.trim().ifBlank { null }
                        val summary = listOfNotNull(kmPart, datePart?.let { "on $it" }).joinToString(" or ")
                        Text(
                            text = "Next service is due at $summary — whichever comes first.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    if (nextDueDate.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Remind me on Calendar",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "Schedules a service reminder for $nextDueDate",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = scheduleCalendarReminder,
                                onCheckedChange = { scheduleCalendarReminder = it }
                            )
                        }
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
                        val parsedMileage = serviceMileage.filter { it.isDigit() }.toIntOrNull()
                        val parsedNextKm = nextServiceKm.filter { it.isDigit() }.toIntOrNull()
                        val parsedCost = serviceCost
                            .replace(',', '.')
                            .replace(" ", "")
                            .removePrefix("R")
                            .removePrefix("r")
                            .toDoubleOrNull()
                        val details = LogbookServiceDetails(
                            serviceMileageKm = parsedMileage,
                            serviceCost = parsedCost,
                            serviceProvider = serviceProvider.trim().ifBlank { null },
                            invoiceNumber = invoiceNumber.trim().ifBlank { null },
                            nextServiceKm = parsedNextKm
                        )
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
                            removePhoto,
                            details,
                            scheduleCalendarReminder && isVehicleCategory && nextDueDate.isNotBlank()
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

    if (showFullViewer) {
        ZoomableInvoiceViewer(
            bitmap = previewBitmap,
            title = title.ifBlank { "Invoice Photo" },
            onDismiss = { showFullViewer = false }
        )
    }

    scanResult?.let { found ->
        AlertDialog(
            onDismissRequest = { scanResult = null },
            title = { Text("We found these invoice details") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    found.serviceDate?.let {
                        Text("• Service Date: $it", style = MaterialTheme.typography.bodyMedium)
                    }
                    found.mileageKm?.let {
                        Text("• Mileage: ${HouseholdHelpers.formatKm(it)}", style = MaterialTheme.typography.bodyMedium)
                    }
                    found.totalCost?.let {
                        Text("• Cost: ${ZarMoney.formatZar(it, alwaysShowCents = true)}", style = MaterialTheme.typography.bodyMedium)
                    }
                    found.provider?.let {
                        Text("• Provider: $it", style = MaterialTheme.typography.bodyMedium)
                    }
                    found.invoiceNumber?.let {
                        Text("• Invoice No.: $it", style = MaterialTheme.typography.bodyMedium)
                    }
                    found.phone?.let {
                        Text("• Phone: $it", style = MaterialTheme.typography.bodyMedium)
                    }
                    found.registrationNumber?.let {
                        Text("• Reg: $it", style = MaterialTheme.typography.bodyMedium)
                    }
                    found.detectedWorkSummary?.let {
                        Text("• Work: $it", style = MaterialTheme.typography.bodyMedium)
                    }
                    if (found.nextServiceKm != null || found.nextServiceDate != null) {
                        val nextParts = listOfNotNull(
                            found.nextServiceKm?.let { HouseholdHelpers.formatKm(it) },
                            found.nextServiceDate
                        )
                        val intervalTag = if (found.suggestedInterval == ServiceIntervalPreset.TYRE_ROTATION) {
                            "10,000 km / 12 mo"
                        } else {
                            "15,000 km / 12 mo"
                        }
                        Text(
                            text = "Next (${intervalTag}): ${nextParts.joinToString(" or ")} (whichever comes first)",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        intervalPreset = found.suggestedInterval
                        found.serviceDate?.let { lastDate = it }
                        found.mileageKm?.let { serviceMileage = it.toString() }
                        found.totalCost?.let { serviceCost = String.format(Locale.US, "%.2f", it) }
                        found.provider?.let { serviceProvider = it }
                        found.invoiceNumber?.let { invoiceNumber = it }
                        if (referenceCode.isBlank() && !found.registrationNumber.isNullOrBlank()) {
                            referenceCode = found.registrationNumber
                        }
                        if (notes.isBlank() && !found.detectedWorkSummary.isNullOrBlank()) {
                            notes = found.detectedWorkSummary
                        }
                        if (contactPhone.isBlank() && !found.phone.isNullOrBlank()) {
                            contactPhone = found.phone
                        }
                        found.nextServiceKm?.let { nextServiceKm = it.toString() }
                        found.nextServiceDate?.let {
                            nextDueDate = it
                            scheduleCalendarReminder = true
                        }
                        if (title.isBlank()) {
                            title = if (found.suggestedInterval == ServiceIntervalPreset.TYRE_ROTATION) {
                                "Tyre Rotation & Alignment"
                            } else {
                                "Vehicle Service"
                            }
                        }
                        scanResult = null
                    }
                ) {
                    Text("Apply")
                }
            },
            dismissButton = {
                TextButton(onClick = { scanResult = null }) {
                    Text("Cancel")
                }
            }
        )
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
                            if (field == "last") {
                                lastDate = chosen
                                if (isVehicleCategory && nextDueDate.isBlank()) {
                                    ServiceInvoiceParser.nextServiceDate(chosen, activeIntervalMonths)?.let {
                                        nextDueDate = it
                                        scheduleCalendarReminder = true
                                    }
                                }
                            } else {
                                nextDueDate = chosen
                                if (isVehicleCategory) {
                                    scheduleCalendarReminder = true
                                }
                            }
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
