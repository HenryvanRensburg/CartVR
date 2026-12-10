package com.cartvr.app.ui.meals

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.cartvr.app.data.local.entity.CategoryEntity
import com.cartvr.app.data.local.entity.ItemHistoryEntity
import com.cartvr.app.domain.ParsedRecipeDraft
import com.cartvr.app.domain.RECIPE_CATEGORIES
import com.cartvr.app.domain.RecipeSourceLink
import com.cartvr.app.domain.RecipeTextParser
import org.json.JSONObject

private const val RECIPE_PAGE_EXTRACTOR_JS = """
(function() {
  try {
    var titleEl = document.querySelector('meta[property="og:title"]');
    var pageTitle = (titleEl && titleEl.content) ? titleEl.content.trim() : (document.title || '').trim();
    pageTitle = pageTitle.replace(/\s*\|\s*Facebook.*$/i, '')
                         .replace(/\s*-\s*YouTube.*$/i, '')
                         .replace(/\s*\|\s*Instagram.*$/i, '')
                         .replace(/\s*\|\s*TikTok.*$/i, '')
                         .trim();

    var sel = (window.getSelection && window.getSelection().toString) ? window.getSelection().toString().trim() : '';
    if (sel && sel.length >= 12) {
      return JSON.stringify({ title: pageTitle, text: sel, mode: 'selection' });
    }

    // Check JSON-LD Recipe schema if available
    var ldScripts = document.querySelectorAll('script[type="application/ld+json"]');
    for (var i = 0; i < ldScripts.length; i++) {
      try {
        var raw = JSON.parse(ldScripts[i].textContent || '{}');
        var list = Array.isArray(raw) ? raw : (raw['@graph'] && Array.isArray(raw['@graph']) ? raw['@graph'] : [raw]);
        for (var j = 0; j < list.length; j++) {
          var item = list[j];
          if (!item) continue;
          var t = item['@type'];
          var isRecipe = (typeof t === 'string' && t.toLowerCase().indexOf('recipe') >= 0) ||
                         (Array.isArray(t) && t.some(function(x){ return String(x).toLowerCase().indexOf('recipe') >= 0; }));
          if (isRecipe) {
            var lines = [];
            if (item.name) lines.push(String(item.name).trim());
            if (Array.isArray(item.recipeIngredient) && item.recipeIngredient.length) {
              lines.push('Ingredients:');
              item.recipeIngredient.forEach(function(ing) { lines.push('- ' + String(ing).trim()); });
            }
            if (item.recipeInstructions) {
              lines.push('Method:');
              var inst = Array.isArray(item.recipeInstructions) ? item.recipeInstructions : [item.recipeInstructions];
              inst.forEach(function(step, idx) {
                var txt = (typeof step === 'string') ? step : (step && step.text ? step.text : '');
                if (txt) lines.push((idx + 1) + '. ' + String(txt).trim());
              });
            }
            var joined = lines.join('\n').trim();
            if (joined.length >= 20) {
              return JSON.stringify({ title: item.name || pageTitle, text: joined, mode: 'jsonld' });
            }
          }
        }
      } catch (e) {}
    }

    // Grab visible post / caption / expanded comments and strip social clutter
    var candidates = [];
    var containers = document.querySelectorAll('[role="article"], article, main');
    for (var c = 0; c < containers.length; c++) {
      var txt = (containers[c].innerText || '').trim();
      if (txt.length >= 40) candidates.push(txt);
    }
    var rawText = candidates.length ? candidates.join('\n\n') : ((document.body && document.body.innerText) ? document.body.innerText : '');

    var noiseExact = /^(like|comment|share|send|follow|following|reply|replies|see more|see less|view more comments|most relevant|all comments|top comments|log in|log into facebook|create new account|forgotten password\?|forgot password\?|sign up|watch more|reels|home|friends|notifications|menu|search|sponsored)$/i;
    var noiseStats = /^\d+([.,]\d+)?[km]?\s*(likes?|comments?|shares?|views?|reactions?|replies)$/i;

    var cleaned = rawText.split(/\r?\n/).map(function(line) {
      return line.trim();
    }).filter(function(line) {
      if (!line) return false;
      if (noiseExact.test(line)) return false;
      if (noiseStats.test(line)) return false;
      if (line.length <= 2 && /^[^\w\d]+$/.test(line)) return false;
      return true;
    }).join('\n');

    return JSON.stringify({ title: pageTitle, text: cleaned.slice(0, 12000), mode: 'page' });
  } catch (err) {
    return JSON.stringify({ title: document.title || '', text: '', mode: 'error' });
  }
})();
"""

@SuppressLint("SetJavaScriptEnabled")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecipeBrowserScreen(
    initialUrl: String,
    categories: List<CategoryEntity>,
    history: List<ItemHistoryEntity>,
    onClose: () -> Unit,
    onExtractedDraft: (ParsedRecipeDraft) -> Unit
) {
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var currentUrl by remember(initialUrl) { mutableStateOf(initialUrl) }
    var pageTitle by remember(initialUrl) { mutableStateOf(RecipeSourceLink.displayHost(initialUrl)) }
    var loadProgress by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var statusNotice by remember { mutableStateOf<String?>(null) }

    fun resolveSmartSourceUrl(): String {
        val live = webViewRef?.url?.trim()
        return if (!live.isNullOrBlank() && !RecipeSourceLink.isGenericLoginUrl(live)) {
            live
        } else {
            initialUrl
        }
    }

    fun cleanTitle(raw: String?): String {
        val cleaned = raw.orEmpty()
            .replace(Regex("""\s*\|\s*Facebook.*$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s*-\s*YouTube.*$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s*\|\s*Instagram.*$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\s*\|\s*TikTok.*$""", RegexOption.IGNORE_CASE), "")
            .trim()
        return cleaned.takeIf { it.isNotBlank() && !it.equals("Facebook", ignoreCase = true) }
            ?: "Video Recipe"
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.let { wv ->
                runCatching { wv.onPause() }
                runCatching { wv.stopLoading() }
                runCatching { wv.loadUrl("about:blank") }
                runCatching { wv.clearHistory() }
                runCatching { wv.removeAllViews() }
                runCatching { wv.destroy() }
            }
            webViewRef = null
        }
    }

    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false
        )
    ) {
        BackHandler(enabled = canGoBack) {
            webViewRef?.goBack()
        }

        Surface(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding(),
            color = MaterialTheme.colorScheme.background
        ) {
            Scaffold(
                topBar = {
                    Column {
                        TopAppBar(
                            navigationIcon = {
                                IconButton(onClick = onClose) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Close browser")
                                }
                            },
                            title = {
                                Column {
                                    Text(
                                        text = pageTitle,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (currentUrl.startsWith("https://", ignoreCase = true)) {
                                            Icon(
                                                Icons.Rounded.Lock,
                                                contentDescription = null,
                                                modifier = Modifier.size(11.dp),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Text(
                                            text = RecipeSourceLink.displayHost(currentUrl),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            },
                            actions = {
                                IconButton(
                                    onClick = { webViewRef?.goBack() },
                                    enabled = canGoBack
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                                }
                                IconButton(
                                    onClick = { webViewRef?.goForward() },
                                    enabled = canGoForward
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = "Forward")
                                }
                                IconButton(onClick = { webViewRef?.reload() }) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = "Reload")
                                }
                            }
                        )
                        if (isLoading && loadProgress in 1..99) {
                            LinearProgressIndicator(
                                progress = { loadProgress / 100f },
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else if (isLoading) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }
                    }
                },
                bottomBar = {
                    Surface(
                        tonalElevation = 3.dp,
                        color = MaterialTheme.colorScheme.surface
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HorizontalDivider()
                            Text(
                                text = statusNotice
                                    ?: "Tip: Tap 'See more' or open Comments if the recipe is listed there, or highlight just the recipe.",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (statusNotice != null) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilledTonalButton(
                                    onClick = {
                                        val sourceUrl = resolveSmartSourceUrl()
                                        val title = cleanTitle(webViewRef?.title ?: pageTitle)
                                        onExtractedDraft(
                                            ParsedRecipeDraft(
                                                title = title,
                                                category = RECIPE_CATEGORIES.first(),
                                                sourceUrl = sourceUrl
                                            )
                                        )
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.PlayCircle,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Save as Video Recipe", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }

                                Button(
                                    onClick = {
                                        val wv = webViewRef ?: return@Button
                                        statusNotice = null
                                        val sourceUrl = resolveSmartSourceUrl()
                                        wv.evaluateJavascript(RECIPE_PAGE_EXTRACTOR_JS) { rawJson ->
                                            val parsedObj = runCatching {
                                                // evaluateJavascript returns a JSON-encoded string literal
                                                val unquoted = JSONObject("{\"v\":$rawJson}").optString("v", "")
                                                if (unquoted.isBlank()) null else JSONObject(unquoted)
                                            }.getOrNull()

                                            val extractedText = parsedObj?.optString("text", "")?.trim().orEmpty()
                                            val extractedTitle = cleanTitle(
                                                parsedObj?.optString("title", "")?.ifBlank { wv.title } ?: wv.title
                                            )

                                            if (extractedText.length < 15) {
                                                statusNotice = "Couldn't spot recipe text yet. Expand 'See more' or Comments, or tap Save as Video Recipe."
                                            } else {
                                                val parsed = RecipeTextParser.parse(
                                                    rawText = extractedText,
                                                    categories = categories,
                                                    history = history
                                                )
                                                val finalTitle = if (parsed.title == "Untitled Recipe" || parsed.title.isBlank()) {
                                                    extractedTitle
                                                } else {
                                                    parsed.title
                                                }
                                                onExtractedDraft(
                                                    parsed.copy(
                                                        title = finalTitle,
                                                        sourceUrl = sourceUrl
                                                    )
                                                )
                                            }
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(
                                        Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Grab Recipe from Page", maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                AndroidView(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    factory = { ctx ->
                        val cookieManager = CookieManager.getInstance()
                        cookieManager.setAcceptCookie(true)

                        WebView(ctx).apply {
                            layoutParams = ViewGroup.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                            cookieManager.setAcceptThirdPartyCookies(this, true)

                            settings.apply {
                                javaScriptEnabled = true
                                domStorageEnabled = true
                                mediaPlaybackRequiresUserGesture = true
                                loadWithOverviewMode = true
                                useWideViewPort = true
                                builtInZoomControls = true
                                displayZoomControls = false
                                mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                            }

                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    loadProgress = newProgress
                                    isLoading = newProgress < 100
                                }

                                override fun onReceivedTitle(view: WebView?, title: String?) {
                                    if (!title.isNullOrBlank()) {
                                        pageTitle = cleanTitle(title)
                                    }
                                }
                            }

                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val target = request?.url?.toString().orEmpty()
                                    val scheme = request?.url?.scheme?.lowercase().orEmpty()
                                    // Keep http/https inside CartVR; block app-hijack deep links (fb://, intent://, etc.)
                                    return !(scheme == "http" || scheme == "https") || target.isBlank()
                                }

                                override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                    if (!url.isNullOrBlank()) currentUrl = url
                                    isLoading = true
                                    canGoBack = view?.canGoBack() == true
                                    canGoForward = view?.canGoForward() == true
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    if (!url.isNullOrBlank()) currentUrl = url
                                    isLoading = false
                                    canGoBack = view?.canGoBack() == true
                                    canGoForward = view?.canGoForward() == true
                                    CookieManager.getInstance().flush()
                                }
                            }

                            loadUrl(initialUrl)
                            webViewRef = this
                        }
                    }
                )
            }
        }
    }
}
