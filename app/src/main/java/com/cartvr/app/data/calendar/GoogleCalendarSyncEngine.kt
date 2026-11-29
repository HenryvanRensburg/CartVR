package com.cartvr.app.data.calendar

import com.cartvr.app.data.local.dao.HouseholdDao
import com.cartvr.app.data.local.dao.OrganizerDao
import com.cartvr.app.data.local.entity.CalendarEventEntity
import com.cartvr.app.data.local.entity.CalendarSyncConfigEntity
import com.cartvr.app.data.local.entity.SyncStatus
import com.cartvr.app.data.preferences.AppPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.util.UUID

data class GoogleSyncSummary(
    val pulledCount: Int = 0,
    val pushedCount: Int = 0,
    val deletedCount: Int = 0,
    val calendarsSynced: Int = 0
)

class GoogleCalendarSyncEngine(
    private val api: GoogleCalendarApiClient,
    private val organizerDao: OrganizerDao,
    private val householdDao: HouseholdDao,
    private val prefs: AppPreferences
) {
    private val _writableCalendarIds = MutableStateFlow<Set<String>>(emptySet())
    val writableCalendarIds: StateFlow<Set<String>> = _writableCalendarIds.asStateFlow()

    suspend fun refreshCalendarList(accessToken: String): String? {
        val remote = api.listCalendars(accessToken)
        val existingConfigs = householdDao.getCalendarSyncConfigsSnapshot().associateBy { it.externalCalendarId }
        val existingEmail = prefs.googleCalendarAccountEmail.first()
        val resolvedEmail = remote.firstOrNull { it.primary }?.id
            ?: existingEmail
            ?: "Google Account"

        val writableIds = remote
            .filter { it.accessRole.equals("owner", ignoreCase = true) || it.accessRole.equals("writer", ignoreCase = true) }
            .map { it.id }
            .toSet()
        _writableCalendarIds.value = writableIds

        val updatedConfigs = remote.map { entry ->
            val prev = existingConfigs[entry.id]
            val canWrite = entry.id in writableIds
            val cleanName = (entry.summaryOverride ?: entry.summary ?: entry.id)
                .trim()
                .ifBlank { entry.id }
            val cleanColor = entry.backgroundColor?.trim()?.takeIf { it.startsWith("#") }

            if (prev != null) {
                prev.copy(
                    accountEmail = resolvedEmail,
                    displayName = cleanName,
                    colorHex = cleanColor ?: prev.colorHex,
                    twoWayPush = if (canWrite) prev.twoWayPush else false
                )
            } else {
                CalendarSyncConfigEntity(
                    id = UUID.randomUUID().toString(),
                    accountEmail = resolvedEmail,
                    externalCalendarId = entry.id,
                    displayName = cleanName,
                    colorHex = cleanColor ?: "#0D9488",
                    isEnabled = false,
                    shareWithFamily = false, // Strict default: Private
                    twoWayPush = false,      // Opt-in per calendar
                    syncToken = null,
                    lastSyncedAt = null
                )
            }
        }

        if (updatedConfigs.isNotEmpty()) {
            householdDao.upsertCalendarSyncConfigs(updatedConfigs)
        }
        val remoteIds = remote.map { it.id }.toSet()
        existingConfigs.values
            .filter { it.externalCalendarId !in remoteIds }
            .forEach { stale -> householdDao.deleteCalendarSyncConfig(stale.id) }

        prefs.setGoogleCalendarAccountEmail(resolvedEmail)
        prefs.setGoogleCalendarNeedsReauth(false)
        prefs.setGoogleCalendarLastError(null)
        return resolvedEmail
    }

    suspend fun syncEnabledCalendars(
        accessToken: String,
        userId: String,
        householdId: String
    ): GoogleSyncSummary {
        val configs = householdDao.getCalendarSyncConfigsSnapshot().filter { it.isEnabled }
        if (configs.isEmpty()) return GoogleSyncSummary()

        var totalPulled = 0
        var totalPushed = 0
        var totalDeleted = 0
        var calendarsSynced = 0

        for (config in configs) {
            var activeConfig = config
            if (activeConfig.twoWayPush) {
                val pushed = pushCalendarChanges(accessToken, userId, activeConfig) { readOnlyDetected ->
                    if (readOnlyDetected) {
                        val downgraded = activeConfig.copy(twoWayPush = false)
                        householdDao.upsertCalendarSyncConfig(downgraded)
                        activeConfig = downgraded
                        _writableCalendarIds.value = _writableCalendarIds.value - activeConfig.externalCalendarId
                    }
                }
                totalPushed += pushed
            }

            val pullCounts = pullCalendarIncremental(
                accessToken = accessToken,
                config = activeConfig,
                userId = userId,
                householdId = householdId,
                forceFullWindow = activeConfig.syncToken.isNullOrBlank()
            )
            totalPulled += pullCounts.first
            totalDeleted += pullCounts.second
            calendarsSynced += 1
        }

        val now = Instant.now().toString()
        prefs.setGoogleCalendarLastSyncedAt(now)
        prefs.setGoogleCalendarLastError(null)
        prefs.setGoogleCalendarNeedsReauth(false)

        return GoogleSyncSummary(
            pulledCount = totalPulled,
            pushedCount = totalPushed,
            deletedCount = totalDeleted,
            calendarsSynced = calendarsSynced
        )
    }

    suspend fun pushSingleEvent(
        accessToken: String,
        event: CalendarEventEntity,
        config: CalendarSyncConfigEntity
    ): Boolean {
        if (!config.isEnabled || !config.twoWayPush) return false
        val calendarId = config.externalCalendarId
        val now = Instant.now().toString()

        if (event.deletedAt != null) {
            val remoteId = event.externalEventId ?: return false
            try {
                api.deleteEvent(accessToken, calendarId, remoteId)
                organizerDao.upsertCalendarEvent(
                    event.copy(
                        externalEtag = ETAG_DELETED,
                        updatedAt = now,
                        syncStatus = SyncStatus.PENDING_DELETE
                    )
                )
                return true
            } catch (err: GoogleCalendarApiException) {
                if (err.statusCode == 403 || err.statusCode == 404) return false
                throw err
            }
        }

        val payload = toGoogleWritePayload(event)
        val remoteId = event.externalEventId
        val savedDto = if (remoteId.isNullOrBlank()) {
            api.createEvent(accessToken, calendarId, payload)
        } else {
            try {
                api.updateEvent(accessToken, calendarId, remoteId, payload)
            } catch (err: GoogleCalendarApiException) {
                if (err.statusCode == 404) {
                    api.createEvent(accessToken, calendarId, payload)
                } else {
                    throw err
                }
            }
        }

        organizerDao.upsertCalendarEvent(
            event.copy(
                externalProvider = PROVIDER_GOOGLE,
                externalCalendarId = calendarId,
                externalEventId = savedDto.id ?: remoteId,
                externalEtag = savedDto.etag ?: ETAG_PUSHED,
                updatedAt = now,
                syncStatus = SyncStatus.PENDING_UPSERT
            )
        )
        return true
    }

    private suspend fun pushCalendarChanges(
        accessToken: String,
        userId: String,
        config: CalendarSyncConfigEntity,
        onReadOnly: suspend (Boolean) -> Unit
    ): Int {
        val localEvents = organizerDao.getExternalCalendarEventsForCalendar(
            ownerId = userId,
            externalCalendarId = config.externalCalendarId,
            provider = PROVIDER_GOOGLE
        )
        var pushCount = 0

        for (ev in localEvents) {
            val needsDelete = ev.deletedAt != null &&
                ev.externalEtag == ETAG_PENDING_DELETE &&
                !ev.externalEventId.isNullOrBlank()
            val needsCreate = ev.deletedAt == null && ev.externalEventId.isNullOrBlank()
            val needsUpdate = ev.deletedAt == null &&
                !ev.externalEventId.isNullOrBlank() &&
                ev.externalEtag == null

            if (!needsDelete && !needsCreate && !needsUpdate) continue

            try {
                if (pushSingleEvent(accessToken, ev, config)) {
                    pushCount++
                }
            } catch (err: GoogleCalendarApiException) {
                if (err.statusCode == 403) {
                    onReadOnly(true)
                    break
                } else {
                    throw err
                }
            }
        }
        return pushCount
    }

    private suspend fun pullCalendarIncremental(
        accessToken: String,
        config: CalendarSyncConfigEntity,
        userId: String,
        householdId: String,
        forceFullWindow: Boolean
    ): Pair<Int, Int> {
        return try {
            runPullPages(
                accessToken = accessToken,
                config = config,
                userId = userId,
                householdId = householdId,
                useSyncToken = !forceFullWindow && !config.syncToken.isNullOrBlank()
            )
        } catch (_: GoogleSyncTokenExpiredException) {
            // Google returned 410 Gone: reset syncToken and perform clean rolling window sync
            val resetConfig = config.copy(syncToken = null)
            householdDao.upsertCalendarSyncConfig(resetConfig)
            runPullPages(
                accessToken = accessToken,
                config = resetConfig,
                userId = userId,
                householdId = householdId,
                useSyncToken = false
            )
        }
    }

    private suspend fun runPullPages(
        accessToken: String,
        config: CalendarSyncConfigEntity,
        userId: String,
        householdId: String,
        useSyncToken: Boolean
    ): Pair<Int, Int> {
        val nowInstant = Instant.now()
        val timeMinIso = if (useSyncToken) null else nowInstant.minus(30, ChronoUnit.DAYS).toString()
        val timeMaxIso = if (useSyncToken) null else nowInstant.plus(180, ChronoUnit.DAYS).toString()

        var pageToken: String? = null
        var nextSyncToken: String? = null
        var pulled = 0
        var deleted = 0
        val zone = ZoneId.systemDefault()
        val toUpsert = mutableListOf<CalendarEventEntity>()

        do {
            val page = api.listEvents(
                accessToken = accessToken,
                calendarId = config.externalCalendarId,
                syncToken = if (useSyncToken) config.syncToken else null,
                timeMinIso = timeMinIso,
                timeMaxIso = timeMaxIso,
                pageToken = pageToken
            )

            val nowStr = Instant.now().toString()
            for (dto in page.items) {
                val remoteId = dto.id?.takeIf { it.isNotBlank() } ?: continue
                val existing = organizerDao.findCalendarEventByExternalKey(
                    ownerId = userId,
                    provider = PROVIDER_GOOGLE,
                    externalCalendarId = config.externalCalendarId,
                    externalEventId = remoteId
                )

                if (dto.status.equals("cancelled", ignoreCase = true)) {
                    if (existing != null) {
                        toUpsert += existing.copy(
                            updatedBy = userId,
                            updatedAt = nowStr,
                            deletedAt = nowStr,
                            externalEtag = ETAG_DELETED,
                            syncStatus = SyncStatus.PENDING_DELETE
                        )
                        deleted++
                    }
                    continue
                }

                // Skip unchanged events when etag & sharing visibility match
                if (existing != null &&
                    !dto.etag.isNullOrBlank() &&
                    existing.externalEtag == dto.etag &&
                    existing.isShared == config.shareWithFamily
                ) {
                    continue
                }

                val parsedTimes = parseGoogleEventTimes(dto, zone) ?: continue
                val parsedRrule = dto.recurrence
                    ?.firstOrNull { it.startsWith("RRULE:", ignoreCase = true) }
                    ?.substringAfter(":")
                    ?.trim()
                    ?.ifBlank { null }

                val title = dto.summary?.trim()?.ifBlank { "(No title)" } ?: "(No title)"
                val assignedCsv = if (config.shareWithFamily) {
                    existing?.assignedMemberIdsCsv.orEmpty()
                } else {
                    userId
                }

                toUpsert += CalendarEventEntity(
                    id = existing?.id ?: UUID.randomUUID().toString(),
                    householdId = existing?.householdId ?: householdId,
                    ownerId = userId,
                    title = title,
                    location = dto.location?.trim()?.ifBlank { null },
                    notes = dto.description?.trim()?.ifBlank { null },
                    startAt = parsedTimes.startAtIso,
                    endAt = parsedTimes.endAtIso,
                    isAllDay = parsedTimes.isAllDay,
                    isShared = config.shareWithFamily,
                    assignedMemberIdsCsv = assignedCsv,
                    colorHex = config.colorHex.ifBlank { existing?.colorHex ?: "#0D9488" },
                    recurrenceRule = parsedRrule,
                    reminderMinutesBefore = existing?.reminderMinutesBefore,
                    externalProvider = PROVIDER_GOOGLE,
                    externalCalendarId = config.externalCalendarId,
                    externalEventId = remoteId,
                    externalEtag = dto.etag ?: existing?.externalEtag,
                    updatedBy = userId,
                    createdAt = existing?.createdAt ?: nowStr,
                    updatedAt = nowStr,
                    deletedAt = null,
                    syncStatus = SyncStatus.PENDING_UPSERT
                )
                pulled++
            }

            pageToken = page.nextPageToken
            if (!page.nextSyncToken.isNullOrBlank()) {
                nextSyncToken = page.nextSyncToken
            }
        } while (!pageToken.isNullOrBlank())

        if (toUpsert.isNotEmpty()) {
            organizerDao.upsertCalendarEvents(toUpsert)
        }

        val syncCompletedAt = Instant.now().toString()
        householdDao.upsertCalendarSyncConfig(
            config.copy(
                syncToken = nextSyncToken ?: config.syncToken,
                lastSyncedAt = syncCompletedAt
            )
        )
        return pulled to deleted
    }

    private data class ParsedEventTimes(
        val startAtIso: String,
        val endAtIso: String,
        val isAllDay: Boolean
    )

    private fun parseGoogleEventTimes(dto: GoogleEventDto, zone: ZoneId): ParsedEventTimes? {
        val startDateStr = dto.start?.date?.takeIf { it.isNotBlank() }
        if (startDateStr != null) {
            val startDate = runCatching { LocalDate.parse(startDateStr) }.getOrNull() ?: return null
            val exclusiveEndDate = dto.end?.date?.let {
                runCatching { LocalDate.parse(it) }.getOrNull()
            } ?: startDate.plusDays(1)
            // Google Calendar all-day end.date is exclusive; subtract 1 day for inclusive local storage
            val inclusiveEndDate = maxOf(startDate, exclusiveEndDate.minusDays(1))
            val startIso = startDate.atStartOfDay(zone).toInstant().toString()
            val endIso = inclusiveEndDate.atTime(23, 59).atZone(zone).toInstant().toString()
            return ParsedEventTimes(startIso, endIso, isAllDay = true)
        }

        val startDateTimeStr = dto.start?.dateTime?.takeIf { it.isNotBlank() } ?: return null
        val startInstant = parseIsoInstant(startDateTimeStr) ?: return null
        val endInstant = dto.end?.dateTime?.let { parseIsoInstant(it) } ?: startInstant.plusSeconds(3600)
        return ParsedEventTimes(
            startAtIso = startInstant.toString(),
            endAtIso = maxOf(startInstant, endInstant).toString(),
            isAllDay = false
        )
    }

    private fun parseIsoInstant(raw: String): Instant? =
        runCatching { OffsetDateTime.parse(raw).toInstant() }
            .recoverCatching { Instant.parse(raw) }
            .getOrNull()

    private fun toGoogleWritePayload(ev: CalendarEventEntity): GoogleEventWritePayload {
        val zone = ZoneId.systemDefault()
        val startInstant = runCatching { Instant.parse(ev.startAt) }.getOrDefault(Instant.now())
        val endInstant = runCatching { Instant.parse(ev.endAt) }.getOrDefault(startInstant.plusSeconds(3600))

        val startDt: GoogleEventDateTime
        val endDt: GoogleEventDateTime
        if (ev.isAllDay) {
            val startDate = startInstant.atZone(zone).toLocalDate()
            val inclusiveEnd = maxOf(startDate, endInstant.atZone(zone).toLocalDate())
            startDt = GoogleEventDateTime(date = startDate.toString())
            endDt = GoogleEventDateTime(date = inclusiveEnd.plusDays(1).toString())
        } else {
            val zoneName = zone.id
            val resolvedEnd = if (endInstant.isAfter(startInstant)) endInstant else startInstant.plusSeconds(3600)
            startDt = GoogleEventDateTime(dateTime = startInstant.toString(), timeZone = zoneName)
            endDt = GoogleEventDateTime(dateTime = resolvedEnd.toString(), timeZone = zoneName)
        }

        val recurrence = ev.recurrenceRule
            ?.trim()
            ?.takeIf { it.isNotBlank() }
            ?.let { raw ->
                val withoutPrefix = raw.removePrefix("RRULE:").removePrefix("rrule:")
                val normalized = if (!ev.isAllDay) {
                    withoutPrefix.replace(Regex("""UNTIL=(\d{8})(?!T)""", RegexOption.IGNORE_CASE)) { m ->
                        "UNTIL=${m.groupValues[1]}T235959Z"
                    }
                } else {
                    withoutPrefix
                }
                listOf("RRULE:$normalized")
            }

        return GoogleEventWritePayload(
            summary = ev.title,
            location = ev.location,
            description = ev.notes,
            start = startDt,
            end = endDt,
            recurrence = recurrence
        )
    }

    companion object {
        const val PROVIDER_GOOGLE = "google"
        const val ETAG_PENDING_DELETE = "__pending_delete__"
        const val ETAG_DELETED = "__deleted__"
        const val ETAG_PUSHED = "__pushed__"
    }
}
