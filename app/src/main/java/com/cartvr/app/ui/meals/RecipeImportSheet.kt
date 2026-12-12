package com.cartvr.app.ui.meals

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.cartvr.app.data.local.entity.CategoryEntity
import com.cartvr.app.data.local.entity.ItemHistoryEntity
import com.cartvr.app.data.local.entity.PantryItemEntity
import com.cartvr.app.data.local.entity.ShoppingListEntity
import com.cartvr.app.data.recipe.RecipeAiOutcome
import com.cartvr.app.data.recipe.YouTubeRecipeFetcher
import com.cartvr.app.domain.MealPlannerEngine
import com.cartvr.app.domain.ParsedRecipeDraft
import com.cartvr.app.domain.RECIPE_CATEGORIES
import com.cartvr.app.domain.RecipeIngredientDraft
import com.cartvr.app.domain.RecipeSourceLink
import com.cartvr.app.domain.RecipeTextParser
import com.cartvr.app.ui.CartVrViewModel
import com.cartvr.app.ui.capture.readClipboardText
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecipeImportSheet(
    initialPayload: CartVrViewModel.IncomingSharedRecipePayload? = null,
    shoppingLists: List<ShoppingListEntity>,
    pantryItems: List<PantryItemEntity>,
    categories: List<CategoryEntity>,
    history: List<ItemHistoryEntity>,
    onExtractWithAi: suspend (
        url: String?,
        text: String?,
        imageUris: List<Uri>,
        videoUri: Uri?,
        onProgress: (String) -> Unit
    ) -> RecipeAiOutcome,
    onDismiss: () -> Unit,
    onOpenInBrowser: (String) -> Unit = {},
    onReviewInEditor: (ParsedRecipeDraft) -> Unit,
    onSaveRecipeAndList: (
        draft: ParsedRecipeDraft,
        addToShoppingList: Boolean,
        createNewList: Boolean,
        targetListId: String?,
        selectedIngredients: List<RecipeIngredientDraft>
    ) -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val urlLineRegex = remember { Regex("""^https?://\S+$""", RegexOption.IGNORE_CASE) }

    var rawText by remember(initialPayload) {
        mutableStateOf(
            listOfNotNull(
                initialPayload?.url?.takeIf { it.isNotBlank() },
                initialPayload?.text?.takeIf { it.isNotBlank() }
            ).joinToString("\n")
        )
    }
    var selectedImageUris by remember(initialPayload) {
        mutableStateOf(initialPayload?.imageUris.orEmpty())
    }
    var selectedVideoUri by remember(initialPayload) {
        mutableStateOf(initialPayload?.videoUri)
    }
    var clipboardEmptyHint by remember { mutableStateOf(false) }

    var isExtracting by remember(initialPayload) { mutableStateOf(false) }
    var progressLabel by remember(initialPayload) { mutableStateOf("Preparing…") }
    var needsMoreContextMessage by remember(initialPayload) { mutableStateOf<String?>(null) }
    var errorMessage by remember(initialPayload) { mutableStateOf<String?>(null) }
    var infoBanner by remember(initialPayload) { mutableStateOf<String?>(null) }

    var extractedDraft by remember(initialPayload) { mutableStateOf<ParsedRecipeDraft?>(null) }
    var editableTitle by remember(initialPayload) { mutableStateOf("") }
    var editableCategory by remember(initialPayload) { mutableStateOf(RECIPE_CATEGORIES.first()) }
    val ingredientChecked = remember(initialPayload) { mutableStateListOf<Boolean>() }

    var addToShoppingList by remember(initialPayload) { mutableStateOf(true) }
    var createNewList by remember(initialPayload, shoppingLists) {
        mutableStateOf(shoppingLists.isEmpty())
    }
    var selectedListId by remember(initialPayload, shoppingLists) {
        mutableStateOf(
            shoppingLists.firstOrNull { it.isShared }?.id
                ?: shoppingLists.firstOrNull()?.id
                ?: ""
        )
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 4)
    ) { uris ->
        if (uris.isNotEmpty()) {
            selectedImageUris = uris.take(4)
            needsMoreContextMessage = null
            errorMessage = null
        }
    }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedVideoUri = uri
            needsMoreContextMessage = null
            errorMessage = null
        }
    }

    fun applyDraftToReview(draft: ParsedRecipeDraft, banner: String?) {
        extractedDraft = draft
        editableTitle = draft.title
        editableCategory = draft.category
        ingredientChecked.clear()
        for (ing in draft.ingredients) {
            val pantryMatch = MealPlannerEngine.findPantryMatch("", ing.name, pantryItems)
            ingredientChecked.add(pantryMatch == null)
        }
        addToShoppingList = draft.ingredients.isNotEmpty()
        infoBanner = banner
    }

    fun runExtraction() {
        if (isExtracting) return
        val trimmed = rawText.trim()
        val lines = trimmed.lines().map { it.trim() }.filter { it.isNotEmpty() }
        val urlCandidate = lines.firstOrNull { urlLineRegex.matches(it) }
        val remainingText = lines.filterNot { urlLineRegex.matches(it) }.joinToString("\n").ifBlank { null }

        if (urlCandidate == null && remainingText == null && selectedImageUris.isEmpty() && selectedVideoUri == null) {
            errorMessage = "Paste a link or recipe text, or attach screenshots / a video clip first."
            return
        }

        // Social login-wall URLs (Facebook, Instagram, TikTok) go straight to CartVR's built-in browser
        if (urlCandidate != null &&
            remainingText == null &&
            selectedImageUris.isEmpty() &&
            selectedVideoUri == null &&
            RecipeSourceLink.shouldOpenInBrowser(urlCandidate)
        ) {
            onOpenInBrowser(urlCandidate)
            return
        }

        isExtracting = true
        progressLabel = "Starting extraction…"
        needsMoreContextMessage = null
        errorMessage = null
        infoBanner = null

        coroutineScope.launch {
            try {
                // Public YouTube / Shorts fast-path: grab title + full description cleanly first
                var effectiveUrl = urlCandidate
                var effectiveText = remainingText
                if (urlCandidate != null &&
                    remainingText == null &&
                    selectedImageUris.isEmpty() &&
                    selectedVideoUri == null &&
                    RecipeSourceLink.isYouTubeUrl(urlCandidate)
                ) {
                    progressLabel = "Checking YouTube details…"
                    val ytMeta = YouTubeRecipeFetcher.fetch(urlCandidate)
                    if (ytMeta != null && ytMeta.description.isNotBlank()) {
                        val combined = listOf(ytMeta.title, ytMeta.description)
                            .filter { it.isNotBlank() }
                            .joinToString("\n\n")
                        val offlineParsed = RecipeTextParser.parse(combined, categories, history)
                        if (offlineParsed.ingredients.size >= 2) {
                            applyDraftToReview(
                                offlineParsed.copy(
                                    title = ytMeta.title.ifBlank { offlineParsed.title },
                                    sourceUrl = urlCandidate
                                ),
                                "Extracted from YouTube video description"
                            )
                            return@launch
                        }
                        effectiveText = combined
                        effectiveUrl = urlCandidate
                    } else {
                        onOpenInBrowser(urlCandidate)
                        return@launch
                    }
                }

                progressLabel = "Starting AI extraction…"
                when (val outcome = onExtractWithAi(
                    effectiveUrl,
                    effectiveText,
                    selectedImageUris,
                    selectedVideoUri
                ) { stepMsg ->
                    progressLabel = stepMsg
                }) {
                    is RecipeAiOutcome.Success -> {
                        val draftWithUrl = if (outcome.draft.sourceUrl.isNullOrBlank() && effectiveUrl != null) {
                            outcome.draft.copy(sourceUrl = effectiveUrl)
                        } else {
                            outcome.draft
                        }
                        applyDraftToReview(draftWithUrl, outcome.infoBanner)
                    }
                    is RecipeAiOutcome.NeedsMoreContext -> {
                        if (effectiveUrl != null && remainingText == null) {
                            onOpenInBrowser(effectiveUrl)
                        } else {
                            needsMoreContextMessage = outcome.message
                        }
                    }
                    is RecipeAiOutcome.Failure -> {
                        if (effectiveUrl != null && remainingText == null && selectedImageUris.isEmpty() && selectedVideoUri == null) {
                            onOpenInBrowser(effectiveUrl)
                        } else {
                            errorMessage = outcome.message
                        }
                    }
                }
            } finally {
                isExtracting = false
            }
        }
    }

    var autoTriggered by remember(initialPayload) { mutableStateOf(false) }
    LaunchedEffect(initialPayload) {
        if (initialPayload != null && !autoTriggered) {
            autoTriggered = true
            runExtraction()
        }
    }

    val currentDraft = extractedDraft

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (currentDraft == null) {
                // STEP 1: Input (Link, Text, Screenshots, or Video Clip)
                Text(
                    text = "AI Recipe Import",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Share or paste a Facebook post/link, recipe text, screenshots, or a short cooking video — Gemini AI extracts Afrikaans & English recipes and builds your shopping list.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                needsMoreContextMessage?.let { hint ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer
                    ) {
                        Text(
                            text = hint,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilledTonalButton(
                        onClick = {
                            val clip = readClipboardText(context)
                            if (!clip.isNullOrBlank()) {
                                rawText = clip
                                clipboardEmptyHint = false
                                errorMessage = null
                            } else {
                                clipboardEmptyHint = true
                            }
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Paste", maxLines = 1)
                    }

                    FilledTonalButton(
                        onClick = {
                            imagePickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Screenshots", maxLines = 1)
                    }

                    FilledTonalButton(
                        onClick = {
                            videoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Rounded.VideoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Video", maxLines = 1)
                    }
                }

                if (selectedImageUris.isNotEmpty() || selectedVideoUri != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (selectedImageUris.isNotEmpty()) {
                            InputChip(
                                selected = true,
                                onClick = { selectedImageUris = emptyList() },
                                label = { Text("${selectedImageUris.size} screenshot(s)") },
                                trailingIcon = {
                                    Icon(Icons.Rounded.Clear, contentDescription = "Remove screenshots", modifier = Modifier.size(16.dp))
                                }
                            )
                        }
                        if (selectedVideoUri != null) {
                            InputChip(
                                selected = true,
                                onClick = { selectedVideoUri = null },
                                label = { Text("Video attached") },
                                trailingIcon = {
                                    Icon(Icons.Rounded.Clear, contentDescription = "Remove video", modifier = Modifier.size(16.dp))
                                }
                            )
                        }
                    }
                }

                if (clipboardEmptyHint) {
                    Text(
                        text = "Your clipboard is empty. Copy a recipe or link first, or type/attach media below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                OutlinedTextField(
                    value = rawText,
                    onValueChange = {
                        rawText = it
                        clipboardEmptyHint = false
                        errorMessage = null
                    },
                    label = { Text("Facebook link, URL, or pasted recipe text") },
                    placeholder = {
                        Text("Paste a Facebook link, recipe caption/comment, or website URL...")
                    },
                    minLines = 4,
                    maxLines = 9,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                errorMessage?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                val hasTextBody = rawText.trim().isNotEmpty() && !urlLineRegex.matches(rawText.trim())
                val firstDetectedUrl = rawText.trim().lines()
                    .map { it.trim() }
                    .firstOrNull { urlLineRegex.matches(it) }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (hasTextBody && !isExtracting) {
                        TextButton(
                            onClick = {
                                val offlineDraft = RecipeTextParser.parse(rawText, categories, history)
                                    .copy(sourceUrl = firstDetectedUrl)
                                applyDraftToReview(offlineDraft, "Parsed instantly with offline text parser")
                            }
                        ) {
                            Text("Quick Offline Parse")
                        }
                    }
                    if (firstDetectedUrl != null && !isExtracting) {
                        TextButton(
                            onClick = { onOpenInBrowser(firstDetectedUrl) }
                        ) {
                            Text("Open in Recipe Browser")
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !isExtracting,
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = { runExtraction() },
                        enabled = !isExtracting && (rawText.isNotBlank() || selectedImageUris.isNotEmpty() || selectedVideoUri != null),
                        modifier = Modifier.weight(1.4f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        if (isExtracting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(progressLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        } else {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Extract Recipe", maxLines = 1)
                        }
                    }
                }
            } else {
                // STEP 2: Review Extracted Recipe & Choose Shopping List
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(
                        onClick = {
                            extractedDraft = null
                            infoBanner = null
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Change input")
                    }
                    Text(
                        text = "${currentDraft.ingredients.size} ingredients • ${currentDraft.steps.size} steps",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                infoBanner?.let { banner ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = banner,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = editableTitle,
                    onValueChange = { editableTitle = it },
                    label = { Text("Recipe Title") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RECIPE_CATEGORIES.forEach { cat ->
                        FilterChip(
                            selected = editableCategory == cat,
                            onClick = { editableCategory = cat },
                            label = { Text(cat, maxLines = 1) }
                        )
                    }
                }

                if (currentDraft.ingredients.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Ingredients",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row {
                            TextButton(
                                onClick = {
                                    for (i in ingredientChecked.indices) ingredientChecked[i] = true
                                }
                            ) { Text("All") }
                            TextButton(
                                onClick = {
                                    for (i in ingredientChecked.indices) ingredientChecked[i] = false
                                }
                            ) { Text("None") }
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        currentDraft.ingredients.forEachIndexed { idx, ing ->
                            val isChecked = ingredientChecked.getOrElse(idx) { true }
                            val qtyLabel = MealPlannerEngine.formatQuantity(ing.quantity, ing.unit, ing.quantityText)
                            val pantryMatch = remember(ing.name, pantryItems) {
                                MealPlannerEngine.findPantryMatch("", ing.name, pantryItems)
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 6.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = isChecked,
                                        onCheckedChange = { checked ->
                                            if (idx < ingredientChecked.size) {
                                                ingredientChecked[idx] = checked
                                            }
                                        }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = listOfNotNull(qtyLabel, ing.name).joinToString(" "),
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                        val sub = listOfNotNull(
                                            ing.categoryName,
                                            pantryMatch?.badgeText()
                                        ).joinToString(" • ")
                                        if (sub.isNotEmpty()) {
                                            Text(
                                                text = sub,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (pantryMatch != null) {
                                                    MaterialTheme.colorScheme.tertiary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (currentDraft.steps.isNotEmpty()) {
                    Text(
                        text = "Method (${currentDraft.steps.size} steps)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        currentDraft.steps.take(5).forEachIndexed { idx, step ->
                            Text(
                                text = "${idx + 1}. $step",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (currentDraft.steps.size > 5) {
                            Text(
                                text = "+ ${currentDraft.steps.size - 5} more steps…",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                if (currentDraft.ingredients.isNotEmpty()) {
                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Also add to Shopping List",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            val countChecked = ingredientChecked.count { it }
                            Text(
                                text = "$countChecked item${if (countChecked == 1) "" else "s"} selected",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = addToShoppingList,
                            onCheckedChange = { addToShoppingList = it }
                        )
                    }

                    if (addToShoppingList) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val newListTitle = editableTitle.trim().ifBlank { "Recipe List" }
                            FilterChip(
                                selected = createNewList,
                                onClick = { createNewList = true },
                                label = { Text("+ New: \"$newListTitle\"", maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                            shoppingLists.forEach { list ->
                                FilterChip(
                                    selected = !createNewList && selectedListId == list.id,
                                    onClick = {
                                        createNewList = false
                                        selectedListId = list.id
                                    },
                                    label = { Text(list.name, maxLines = 1) }
                                )
                            }
                        }
                    }
                }

                val finalDraft = currentDraft.copy(
                    title = editableTitle.trim().ifBlank { "Imported Recipe" },
                    category = editableCategory
                )
                val chosenIngredients = currentDraft.ingredients.filterIndexed { idx, _ ->
                    ingredientChecked.getOrElse(idx) { true }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            onReviewInEditor(finalDraft)
                            onDismiss()
                        },
                        enabled = editableTitle.isNotBlank(),
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Edit Recipe", maxLines = 1)
                    }
                    Button(
                        onClick = {
                            onSaveRecipeAndList(
                                finalDraft,
                                addToShoppingList && chosenIngredients.isNotEmpty(),
                                createNewList || shoppingLists.isEmpty(),
                                selectedListId.ifBlank { null },
                                chosenIngredients
                            )
                            onDismiss()
                        },
                        enabled = editableTitle.isNotBlank(),
                        modifier = Modifier.weight(1.3f),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            text = if (addToShoppingList && chosenIngredients.isNotEmpty()) {
                                "Save & Add to List"
                            } else {
                                "Save Recipe"
                            },
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
