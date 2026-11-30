package com.cartvr.app.data.calendar

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.delete
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.parameter
import io.ktor.client.request.patch
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.appendPathSegments
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.http.takeFrom
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.concurrent.TimeUnit

class GoogleAuthExpiredException(message: String) : Exception(message)
class GoogleSyncTokenExpiredException(message: String) : Exception(message)
class GoogleCalendarApiException(val statusCode: Int, message: String) : Exception(message)

@Serializable
data class GoogleCalendarListResponse(
    val items: List<GoogleCalendarListEntry> = emptyList(),
    val nextPageToken: String? = null
)

@Serializable
data class GoogleCalendarListEntry(
    val id: String,
    val summary: String? = null,
    val summaryOverride: String? = null,
    val backgroundColor: String? = null,
    val primary: Boolean = false,
    val accessRole: String? = null,
    val deleted: Boolean = false
)

@Serializable
data class GoogleEventsResponse(
    val items: List<GoogleEventDto> = emptyList(),
    val nextPageToken: String? = null,
    val nextSyncToken: String? = null
)

@Serializable
data class GoogleEventDateTime(
    val date: String? = null,
    val dateTime: String? = null,
    val timeZone: String? = null
)

@Serializable
data class GoogleEventDto(
    val id: String? = null,
    val etag: String? = null,
    val status: String? = null,
    val summary: String? = null,
    val location: String? = null,
    val description: String? = null,
    val start: GoogleEventDateTime? = null,
    val end: GoogleEventDateTime? = null,
    val recurrence: List<String>? = null,
    val updated: String? = null
)

@Serializable
data class GoogleEventWritePayload(
    val summary: String,
    val location: String? = null,
    val description: String? = null,
    val start: GoogleEventDateTime,
    val end: GoogleEventDateTime,
    val recurrence: List<String>? = null
)

class GoogleCalendarApiClient {

    @OptIn(ExperimentalSerializationApi::class)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
        explicitNulls = false
    }

    private val httpClient: HttpClient by lazy {
        HttpClient(OkHttp) {
            engine {
                config {
                    connectTimeout(20, TimeUnit.SECONDS)
                    readTimeout(25, TimeUnit.SECONDS)
                    writeTimeout(25, TimeUnit.SECONDS)
                }
            }
            install(ContentNegotiation) {
                json(json)
            }
        }
    }

    suspend fun listCalendars(accessToken: String): List<GoogleCalendarListEntry> =
        withContext(Dispatchers.IO) {
            val all = mutableListOf<GoogleCalendarListEntry>()
            var pageToken: String? = null
            do {
                val response = httpClient.get("$BASE_URL/users/me/calendarList") {
                    header(HttpHeaders.Authorization, "Bearer $accessToken")
                    parameter("minAccessRole", "reader")
                    parameter("maxResults", 100)
                    if (!pageToken.isNullOrBlank()) {
                        parameter("pageToken", pageToken)
                    }
                }
                val body = ensureSuccessAndReadBody(response)
                val parsed = json.decodeFromString<GoogleCalendarListResponse>(body)
                all += parsed.items.filter { !it.deleted }
                pageToken = parsed.nextPageToken
            } while (!pageToken.isNullOrBlank())
            all
        }

    suspend fun listEvents(
        accessToken: String,
        calendarId: String,
        syncToken: String?,
        timeMinIso: String?,
        timeMaxIso: String?,
        pageToken: String?
    ): GoogleEventsResponse = withContext(Dispatchers.IO) {
        val response = httpClient.get {
            url {
                takeFrom("$BASE_URL/calendars")
                appendPathSegments(calendarId, "events")
            }
            header(HttpHeaders.Authorization, "Bearer $accessToken")
            parameter("maxResults", 250)
            if (!syncToken.isNullOrBlank()) {
                parameter("syncToken", syncToken)
                parameter("showDeleted", true)
            } else {
                if (!timeMinIso.isNullOrBlank()) parameter("timeMin", timeMinIso)
                if (!timeMaxIso.isNullOrBlank()) parameter("timeMax", timeMaxIso)
                parameter("singleEvents", false)
                parameter("showDeleted", false)
            }
            if (!pageToken.isNullOrBlank()) {
                parameter("pageToken", pageToken)
            }
        }
        val body = ensureSuccessAndReadBody(response)
        json.decodeFromString<GoogleEventsResponse>(body)
    }

    suspend fun createEvent(
        accessToken: String,
        calendarId: String,
        payload: GoogleEventWritePayload
    ): GoogleEventDto = withContext(Dispatchers.IO) {
        val response = httpClient.post {
            url {
                takeFrom("$BASE_URL/calendars")
                appendPathSegments(calendarId, "events")
            }
            header(HttpHeaders.Authorization, "Bearer $accessToken")
            contentType(ContentType.Application.Json)
            setBody(payload)
        }
        val body = ensureSuccessAndReadBody(response)
        json.decodeFromString<GoogleEventDto>(body)
    }

    suspend fun updateEvent(
        accessToken: String,
        calendarId: String,
        eventId: String,
        payload: GoogleEventWritePayload
    ): GoogleEventDto = withContext(Dispatchers.IO) {
        val response = httpClient.patch {
            url {
                takeFrom("$BASE_URL/calendars")
                appendPathSegments(calendarId, "events", eventId)
            }
            header(HttpHeaders.Authorization, "Bearer $accessToken")
            contentType(ContentType.Application.Json)
            setBody(payload)
        }
        val body = ensureSuccessAndReadBody(response)
        json.decodeFromString<GoogleEventDto>(body)
    }

    suspend fun deleteEvent(
        accessToken: String,
        calendarId: String,
        eventId: String
    ) = withContext(Dispatchers.IO) {
        val response = httpClient.delete {
            url {
                takeFrom("$BASE_URL/calendars")
                appendPathSegments(calendarId, "events", eventId)
            }
            header(HttpHeaders.Authorization, "Bearer $accessToken")
        }
        if (response.status == HttpStatusCode.NotFound || response.status == HttpStatusCode.Gone) {
            return@withContext
        }
        ensureSuccessAndReadBody(response)
    }

    suspend fun revokeTokenBestEffort(accessToken: String) = withContext(Dispatchers.IO) {
        runCatching {
            httpClient.post("https://oauth2.googleapis.com/revoke") {
                parameter("token", accessToken)
            }
        }
    }

    private suspend fun ensureSuccessAndReadBody(response: HttpResponse): String {
        val text = response.bodyAsText()
        when (response.status) {
            HttpStatusCode.Unauthorized -> {
                throw GoogleAuthExpiredException("Google authorization expired (401)")
            }
            HttpStatusCode.Gone -> {
                throw GoogleSyncTokenExpiredException("Google Calendar sync token expired (410)")
            }
        }
        if (!response.status.isSuccess()) {
            throw GoogleCalendarApiException(
                statusCode = response.status.value,
                message = "Google Calendar API error (${response.status.value}): ${text.take(240)}"
            )
        }
        return text
    }

    companion object {
        private const val BASE_URL = "https://www.googleapis.com/calendar/v3"
    }
}
