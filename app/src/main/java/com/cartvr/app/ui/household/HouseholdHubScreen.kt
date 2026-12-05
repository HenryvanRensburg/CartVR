package com.cartvr.app.ui.household

import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.cartvr.app.data.local.entity.LogbookEntryEntity
import com.cartvr.app.data.local.entity.PinboardNoteEntity
import com.cartvr.app.data.local.entity.ReusableChecklistEntity
import com.cartvr.app.data.local.entity.ReusableChecklistItemEntity
import com.cartvr.app.domain.LogbookCategory
import com.cartvr.app.domain.LogbookServiceDetails
import java.io.File

enum class HouseholdTab(val routeKey: String, val label: String) {
    CHECKLISTS("checklists", "Checklists"),
    LOGBOOK("logbook", "Logbook"),
    PINBOARD("pinboard", "Pinboard");

    companion object {
        fun fromRouteKey(key: String?): HouseholdTab =
            entries.firstOrNull { it.routeKey.equals(key?.trim(), ignoreCase = true) } ?: CHECKLISTS
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HouseholdHubScreen(
    initialTab: HouseholdTab,
    checklists: List<ReusableChecklistEntity>,
    checklistItems: List<ReusableChecklistItemEntity>,
    logbookEntries: List<LogbookEntryEntity>,
    pinboardNotes: List<PinboardNoteEntity>,
    onBack: () -> Unit,
    onOpenChecklist: (ReusableChecklistEntity) -> Unit,
    onSaveChecklist: (
        existingId: String?,
        title: String,
        category: String,
        notes: String?,
        isShared: Boolean
    ) -> Unit,
    onDeleteChecklist: (ReusableChecklistEntity) -> Unit,
    onSaveLogbookEntry: (
        existingId: String?,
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
    ) -> Unit,
    onDeleteLogbookEntry: (LogbookEntryEntity) -> Unit,
    onLoadLogbookPhoto: suspend (LogbookEntryEntity) -> File?,
    onCreateCameraCaptureUri: () -> Pair<Uri, File>?,
    onAddLogbookDueToCalendar: (LogbookEntryEntity) -> Unit,
    onSavePinboardNote: (
        existingId: String?,
        category: String,
        title: String,
        body: String,
        copyValue: String?,
        isPinned: Boolean,
        colorHex: String,
        isShared: Boolean
    ) -> Unit,
    onTogglePinboardPinned: (PinboardNoteEntity) -> Unit,
    onDeletePinboardNote: (PinboardNoteEntity) -> Unit,
    onShowMessage: (String) -> Unit
) {
    var activeTab by rememberSaveable(initialTab) { mutableStateOf(initialTab) }

    var showChecklistEditor by remember { mutableStateOf(false) }
    var editingChecklist by remember { mutableStateOf<ReusableChecklistEntity?>(null) }

    var showLogbookEditor by remember { mutableStateOf(false) }
    var editingLogbookEntry by remember { mutableStateOf<LogbookEntryEntity?>(null) }
    var prefillVehicleEntry by remember { mutableStateOf<LogbookEntryEntity?>(null) }

    var showPinboardEditor by remember { mutableStateOf(false) }
    var editingPinboardNote by remember { mutableStateOf<PinboardNoteEntity?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Household Hub", style = MaterialTheme.typography.titleLarge) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    when (activeTab) {
                        HouseholdTab.CHECKLISTS -> {
                            editingChecklist = null
                            showChecklistEditor = true
                        }
                        HouseholdTab.LOGBOOK -> {
                            editingLogbookEntry = null
                            prefillVehicleEntry = null
                            showLogbookEditor = true
                        }
                        HouseholdTab.PINBOARD -> {
                            editingPinboardNote = null
                            showPinboardEditor = true
                        }
                    }
                },
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = {
                    Text(
                        when (activeTab) {
                            HouseholdTab.CHECKLISTS -> "New Checklist"
                            HouseholdTab.LOGBOOK -> "Add Record"
                            HouseholdTab.PINBOARD -> "Pin Note"
                        }
                    )
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            )
        },
        containerColor = MaterialTheme.colorScheme.background
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                HouseholdTab.entries.forEachIndexed { index, tab ->
                    SegmentedButton(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        shape = SegmentedButtonDefaults.itemShape(
                            index = index,
                            count = HouseholdTab.entries.size
                        )
                    ) {
                        Text(tab.label, maxLines = 1)
                    }
                }
            }

            when (activeTab) {
                HouseholdTab.CHECKLISTS -> {
                    ChecklistsTabContent(
                        checklists = checklists,
                        checklistItems = checklistItems,
                        onOpenChecklist = onOpenChecklist,
                        onEditChecklist = {
                            editingChecklist = it
                            showChecklistEditor = true
                        },
                        onDeleteChecklist = onDeleteChecklist
                    )
                }

                HouseholdTab.LOGBOOK -> {
                    LogbookTabContent(
                        entries = logbookEntries,
                        onEditEntry = {
                            editingLogbookEntry = it
                            prefillVehicleEntry = null
                            showLogbookEditor = true
                        },
                        onLogNewVehicleService = { vehicleEntry ->
                            editingLogbookEntry = null
                            prefillVehicleEntry = vehicleEntry
                            showLogbookEditor = true
                        },
                        onDeleteEntry = onDeleteLogbookEntry,
                        onLoadPhoto = onLoadLogbookPhoto,
                        onAddDueToCalendar = onAddLogbookDueToCalendar
                    )
                }

                HouseholdTab.PINBOARD -> {
                    PinboardTabContent(
                        notes = pinboardNotes,
                        onEditNote = {
                            editingPinboardNote = it
                            showPinboardEditor = true
                        },
                        onTogglePinned = onTogglePinboardPinned,
                        onDeleteNote = onDeletePinboardNote,
                        onShowMessage = onShowMessage
                    )
                }
            }
        }
    }

    if (showChecklistEditor) {
        ChecklistEditorSheet(
            initialChecklist = editingChecklist,
            onDismiss = {
                showChecklistEditor = false
                editingChecklist = null
            },
            onSave = { title, category, notes, isShared ->
                onSaveChecklist(editingChecklist?.id, title, category, notes, isShared)
                showChecklistEditor = false
                editingChecklist = null
            }
        )
    }

    if (showLogbookEditor) {
        val existingVehicles = remember(logbookEntries) {
            logbookEntries
                .filter { it.category.equals(LogbookCategory.VEHICLES.key, ignoreCase = true) }
                .sortedByDescending { it.lastDate ?: it.updatedAt }
                .distinctBy { it.title.trim().lowercase() }
        }
        LogbookEditorSheet(
            initialEntry = editingLogbookEntry,
            prefillVehicle = prefillVehicleEntry,
            existingVehicles = existingVehicles,
            onLoadPhoto = onLoadLogbookPhoto,
            onCreateCameraCaptureUri = onCreateCameraCaptureUri,
            onDismiss = {
                showLogbookEditor = false
                editingLogbookEntry = null
                prefillVehicleEntry = null
            },
            onSave = { category, title, subtitle, refCode, phone, lastDate, dueDate, notes, isShared, newPhotoUri, removePhoto, service, scheduleReminder ->
                onSaveLogbookEntry(
                    editingLogbookEntry?.id,
                    category,
                    title,
                    subtitle,
                    refCode,
                    phone,
                    lastDate,
                    dueDate,
                    notes,
                    isShared,
                    newPhotoUri,
                    removePhoto,
                    service,
                    scheduleReminder
                )
                showLogbookEditor = false
                editingLogbookEntry = null
                prefillVehicleEntry = null
            }
        )
    }

    if (showPinboardEditor) {
        PinboardEditorSheet(
            initialNote = editingPinboardNote,
            onDismiss = {
                showPinboardEditor = false
                editingPinboardNote = null
            },
            onSave = { category, title, body, copyValue, isPinned, colorHex, isShared ->
                onSavePinboardNote(
                    editingPinboardNote?.id,
                    category,
                    title,
                    body,
                    copyValue,
                    isPinned,
                    colorHex,
                    isShared
                )
                showPinboardEditor = false
                editingPinboardNote = null
            }
        )
    }
}
