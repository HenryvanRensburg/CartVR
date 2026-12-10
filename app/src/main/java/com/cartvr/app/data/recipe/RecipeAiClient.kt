package com.cartvr.app.data.recipe

import com.cartvr.app.BuildConfig
import com.cartvr.app.data.local.entity.CategoryEntity
import com.cartvr.app.data.local.entity.ItemHistoryEntity
import com.cartvr.app.domain.ParsedRecipeDraft
import com.cartvr.app.domain.RECIPE_CATEGORIES
import com.cartvr.app.domain.RecipeIngredientDraft
import com.cartvr.app.domain.SmartItemParser
import com.cartvr.app.domain.ZarMoney
import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import io.ktor.http.isSuccess
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.util.concurrent.TimeUnit

@Serializable
data class AiMediaPartDto(
    val mimeType: String,
    val dataBase64: String
)

@Serializable
data class RecipeAiRequestDto(
    val url: String? = null,
    val text: String? = null,
    val images: List<AiMediaPartDto> = emptyList(),
    val audio: AiMediaPartDto? = null,
    val availableCategories: List<String> = emptyList()
)

@Serializable
data class AiRecipeIngredientDto(
    val name: String = "",
    val quantity: Double? = null,
    val unit: String? = null,
    val quantityText: String? = null,
    val aisleHint: String? = null
)

@Serializable
data class RecipeAiResponseDto(
    val foundRecipe: Boolean = false,
    val needsMoreContext: Boolean = false,
    val message: String? = null,
    val error: String? = null,
    val code: String? = null,
    val title: String? = null,
    val category: String? = null,
    val servings: Int? = null,
    val prepMinutes: Int? = null,
    val cookMinutes: Int? = null,
    val notes: String? = null,
    val ingredients: List<AiRecipeIngredientDto> = emptyList(),
    val steps: List<String> = emptyList()
)

sealed class RecipeAiOutcome {
    data class Success(
        val draft: ParsedRecipeDraft,
        val usedAi: Boolean,
        val infoBanner: String? = null
    ) : RecipeAiOutcome()

    data class NeedsMoreContext(
        val message: String,
        val sourceUrl: String?
    ) : RecipeAiOutcome()

    data class Failure(val message: String) : RecipeAiOutcome()
}

/**
 * Calls the `extract-recipe` Supabase Edge Function powered by Gemini 2.5 Flash.
 */
class RecipeAiClient {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
    }

    private val httpClient: HttpClient by lazy {
        HttpClient(OkHttp) {
            engine {
                config {
                    connectTimeout(20, TimeUnit.SECONDS)
                    readTimeout(90, TimeUnit.SECONDS)
                    writeTimeout(60, TimeUnit.SECONDS)
                }
            }
            install(ContentNegotiation) {
                json(json)
            }
        }
    }

    suspend fun extractRecipe(
        accessToken: String,
        request: RecipeAiRequestDto,
        categories: List<CategoryEntity>,
        history: List<ItemHistoryEntity>
    ): Result<RecipeAiOutcome> = withContext(Dispatchers.IO) {
        try {
            val endpoint = "${BuildConfig.SUPABASE_URL.trimEnd('/')}/functions/v1/extract-recipe"
            val response = httpClient.post(endpoint) {
                header("apikey", BuildConfig.SUPABASE_KEY)
                header("Authorization", "Bearer $accessToken")
                contentType(ContentType.Application.Json)
                setBody(json.encodeToString(RecipeAiRequestDto.serializer(), request))
            }
            val bodyText = response.bodyAsText()
            val decoded = runCatching { json.decodeFromString<RecipeAiResponseDto>(bodyText) }.getOrNull()

            if (!response.status.isSuccess()) {
                val msg = decoded?.error?.takeIf { it.isNotBlank() }
                    ?: "AI extraction failed (${response.status.value})"
                return@withContext Result.failure(IllegalStateException(msg))
            }

            if (decoded == null) {
                return@withContext Result.failure(IllegalStateException("Invalid response from AI service."))
            }

            if (decoded.needsMoreContext || !decoded.foundRecipe) {
                val msg = decoded.message?.takeIf { it.isNotBlank() }
                    ?: "Not enough recipe details found here. Paste the caption/comment, attach screenshots, or pick a short video."
                return@withContext Result.success(
                    RecipeAiOutcome.NeedsMoreContext(
                        message = msg,
                        sourceUrl = request.url
                    )
                )
            }

            val mappedIngredients = decoded.ingredients
                .filter { it.name.isNotBlank() }
                .map { ing ->
                    val matchedAisle = ing.aisleHint?.trim()?.takeIf { it.isNotEmpty() }?.let { hint ->
                        categories.firstOrNull { it.name.equals(hint, ignoreCase = true) }?.name
                    } ?: SmartItemParser.parse(ing.name, categories, history).suggestedCategoryId?.let { cid ->
                        categories.firstOrNull { it.id == cid }?.name
                    }
                    val cleanQty = ing.quantity?.takeIf { it.isFinite() && it > 0.0 }?.let { ZarMoney.roundQty(it) }
                    val cleanUnit = ing.unit?.trim()?.ifBlank { null }
                    val cleanQtyText = ing.quantityText?.trim()?.ifBlank { null }
                        ?: cleanQty?.let { ZarMoney.formatQty(it) }

                    RecipeIngredientDraft(
                        id = null,
                        name = ing.name.trim(),
                        quantity = cleanQty,
                        unit = cleanUnit,
                        quantityText = cleanQtyText,
                        categoryName = matchedAisle
                    )
                }

            val resolvedCategory = RECIPE_CATEGORIES.firstOrNull {
                it.equals(decoded.category?.trim(), ignoreCase = true)
            } ?: "Quick Weeknight"

            val draft = ParsedRecipeDraft(
                title = decoded.title?.trim()?.takeIf { it.isNotEmpty() } ?: "Imported Recipe",
                category = resolvedCategory,
                servings = (decoded.servings ?: 4).coerceIn(1, 50),
                prepMinutes = (decoded.prepMinutes ?: 15).coerceIn(0, 600),
                cookMinutes = (decoded.cookMinutes ?: 30).coerceIn(0, 600),
                ingredients = mappedIngredients,
                steps = decoded.steps.map { it.trim() }.filter { it.isNotEmpty() },
                notes = decoded.notes?.trim()?.ifBlank { null },
                sourceUrl = request.url?.trim()?.ifBlank { null }
            )

            Result.success(
                RecipeAiOutcome.Success(
                    draft = draft,
                    usedAi = true,
                    infoBanner = decoded.message?.trim()?.ifBlank { null }
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }
}
