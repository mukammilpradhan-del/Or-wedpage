package com.example.ui.components

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.model.WebSource
import com.example.data.model.isSafeHttpUrl

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GroundedSourcesSection(
    sources: List<WebSource>,
    searchEntryPointHtml: String?,
    modifier: Modifier = Modifier
) {
    val safeSources = remember(sources) { sources.filter { isSafeHttpUrl(it.url) } }
    val hasSearchWidget = !searchEntryPointHtml.isNullOrBlank()
    if (safeSources.isEmpty() && !hasSearchWidget) return

    val context = LocalContext.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 12.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(14.dp)
            )
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (safeSources.isNotEmpty()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Language,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = stringResource(R.string.google_sources_title),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                safeSources.take(5).forEachIndexed { index, source ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f),
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable {
                                if (isSafeHttpUrl(source.url)) {
                                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(source.url))
                                    try {
                                        context.startActivity(intent)
                                    } catch (_: Exception) {
                                        Toast.makeText(
                                            context,
                                            "No browser available to open source link.",
                                            Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            }
                            .testTag("google_source_chip_$index")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                Text(
                                    text = source.title.ifBlank { source.domain.ifBlank { "Google Source" } },
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (source.domain.isNotBlank()) {
                                    Text(
                                        text = source.domain,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                contentDescription = "Open source",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }

        if (hasSearchWidget) {
            val sanitizedHtml = remember(searchEntryPointHtml) {
                sanitizeSearchWidgetHtml(searchEntryPointHtml.orEmpty())
            }
            val canRenderWebView = remember(context) {
                runCatching {
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                        WebView.getCurrentWebViewPackage() != null
                    } else {
                        true
                    }
                }.getOrDefault(false)
            }
            if (canRenderWebView && sanitizedHtml.isNotBlank()) {
                AndroidView(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 36.dp, max = 140.dp),
                    factory = { ctx ->
                        WebView(ctx).apply {
                            setBackgroundColor(AndroidColor.TRANSPARENT)
                            settings.javaScriptEnabled = false
                            settings.allowFileAccess = false
                            settings.allowContentAccess = false
                            @Suppress("DEPRECATION")
                            settings.allowFileAccessFromFileURLs = false
                            @Suppress("DEPRECATION")
                            settings.allowUniversalAccessFromFileURLs = false
                            @Suppress("DEPRECATION")
                            settings.saveFormData = false
                            isVerticalScrollBarEnabled = false
                            isHorizontalScrollBarEnabled = false
                            webViewClient = object : WebViewClient() {
                                override fun shouldOverrideUrlLoading(
                                    view: WebView?,
                                    request: WebResourceRequest?
                                ): Boolean {
                                    val targetUrl = request?.url?.toString().orEmpty()
                                    if (isSafeHttpUrl(targetUrl)) {
                                        try {
                                            ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(targetUrl)))
                                        } catch (_: Exception) {
                                            Toast.makeText(
                                                ctx,
                                                "No browser available to open Google Search.",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                    return true
                                }
                            }
                        }
                    },
                    update = { webView ->
                        if (webView.tag != sanitizedHtml) {
                            webView.tag = sanitizedHtml
                            webView.loadDataWithBaseURL(null, sanitizedHtml, "text/html", "utf-8", null)
                        }
                    }
                )
            }
        }
    }
}

private val DANGEROUS_HTML_TAG_REGEX = Regex(
    "(?is)<\\s*(script|iframe|object|embed|form|base|meta|link)\\b[^>]*>.*?<\\s*/\\s*\\1\\s*>|<\\s*(script|iframe|object|embed|form|base|meta|link)\\b[^>]*/?>"
)
private val INLINE_EVENT_ATTR_REGEX = Regex("(?is)\\son[a-z]+\\s*=\\s*(?:\"[^\"]*\"|'[^']*'|[^\\s>]+)")
private val DANGEROUS_URI_SCHEME_REGEX = Regex("(?is)(?:javascript|vbscript|data\\s*:\\s*text/html)\\s*:")

internal fun sanitizeSearchWidgetHtml(rawHtml: String): String {
    if (rawHtml.isBlank()) return ""
    val stripped = rawHtml
        .replace(DANGEROUS_HTML_TAG_REGEX, "")
        .replace(INLINE_EVENT_ATTR_REGEX, "")
        .replace(DANGEROUS_URI_SCHEME_REGEX, "https://blocked.invalid/")
    return """
        <html>
        <head>
        <meta http-equiv="Content-Security-Policy" content="default-src 'none'; style-src 'unsafe-inline'; img-src https:; font-src https: data:;">
        </head>
        <body>$stripped</body>
        </html>
    """.trimIndent()
}
