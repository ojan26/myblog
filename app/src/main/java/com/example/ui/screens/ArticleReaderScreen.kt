package com.example.ui.screens

import android.content.Intent
import android.os.Build
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.TextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Button
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import android.app.Activity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.alpha
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.unit.sp
import android.content.ClipboardManager
import android.content.ClipData
import android.widget.Toast
import android.content.Context
import com.example.ui.viewmodel.AiSummaryUiState
import com.example.ui.viewmodel.AiChatUiState
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.model.BlogPost
import com.example.ui.viewmodel.BlogViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArticleReaderScreen(
    post: BlogPost,
    viewModel: BlogViewModel,
    onBackClick: () -> Unit,
    onRelatedArticleClick: (BlogPost) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val fontSizeMultiplier by viewModel.fontSizeMultiplier.collectAsState()

    var webProgress by remember { mutableStateOf(0) }
    var isPageLoading by remember { mutableStateOf(true) }
    var webViewInstance by remember { mutableStateOf<WebView?>(null) }

    // Intercept back key to navigate backward in web view history if possible
    BackHandler(enabled = webViewInstance?.canGoBack() == true) {
        webViewInstance?.goBack()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.White)
            .statusBarsPadding()
    ) {
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("article_webview"),
                factory = { ctx ->
                    WebView(ctx).apply {
                        setBackgroundColor(android.graphics.Color.WHITE)
                        webViewClient = object : WebViewClient() {
                            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                                super.onPageStarted(view, url, favicon)
                                isPageLoading = true
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                isPageLoading = false
                                // Sync text size settings on completion
                                settings.textZoom = (100 * fontSizeMultiplier).toInt()

                                // Inject CSS to hide blogger headers and make content fullscreen
                                val css = "header, nav, aside, footer, [id*='header'], [class*='header'], [id*='nav'], [class*='nav'], [id*='menu'], [class*='menu'], [id*='search'], [class*='search'], [id*='logo'], [class*='logo'], [class*='sidebar'], [id*='sidebar'], [class*='footer'], [id*='footer'], #navbar-iframe { display: none !important; } body, html, .body-inner, #main, .main, #content, .content, #wrapper, .wrapper, #main-wrapper, .main-wrapper, .content-wrapper, #content-wrapper, .post-wrapper, .main-content { margin-top: 0 !important; padding-top: 0 !important; top: 0 !important; margin-bottom: 0 !important; padding-bottom: 0 !important; }"
                                val js = "var style = document.createElement('style'); style.innerHTML = '$css'; document.head.appendChild(style);"
                                view?.evaluateJavascript(js, null)
                            }
                        }

                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                super.onProgressChanged(view, newProgress)
                                webProgress = newProgress
                                if (newProgress >= 20) {
                                    // Inject early CSS to hide blogger headers
                                    val css = "header, nav, aside, footer, [id*='header'], [class*='header'], [id*='nav'], [class*='nav'], [id*='menu'], [class*='menu'], [id*='search'], [class*='search'], [id*='logo'], [class*='logo'], [class*='sidebar'], [id*='sidebar'], [class*='footer'], [id*='footer'], #navbar-iframe { display: none !important; } body, html, .body-inner, #main, .main, #content, .content, #wrapper, .wrapper, #main-wrapper, .main-wrapper, .content-wrapper, #content-wrapper, .post-wrapper, .main-content { margin-top: 0 !important; padding-top: 0 !important; top: 0 !important; margin-bottom: 0 !important; padding-bottom: 0 !important; }"
                                    val js = "var style = document.createElement('style'); style.innerHTML = '$css'; document.head.appendChild(style);"
                                    view?.evaluateJavascript(js, null)
                                }
                                if (newProgress >= 100) {
                                    isPageLoading = false
                                }
                            }
                        }

                        settings.apply {
                            javaScriptEnabled = true
                            domStorageEnabled = true
                            useWideViewPort = true
                            loadWithOverviewMode = true
                            setSupportZoom(true)
                            builtInZoomControls = true
                            displayZoomControls = false
                            textZoom = (100 * fontSizeMultiplier).toInt()
                        }

                        loadUrl(post.url)
                        webViewInstance = this
                    }
                },
                update = { webView ->
                    // Apply dynamic font zoom when changed in viewmodel state
                    webView.settings.textZoom = (100 * fontSizeMultiplier).toInt()
                }
            )

            // Floating action buttons row at the bottom corners
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.Start,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Home, Share, Zoom Out, and Zoom In buttons side-by-side
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Home button
                    SmallFloatingActionButton(
                        onClick = onBackClick,
                        containerColor = Color.White.copy(alpha = 0.85f),
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .alpha(0.85f)
                            .testTag("home_fab")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Home,
                            contentDescription = "Home"
                        )
                    }

                    // Share button
                    SmallFloatingActionButton(
                        onClick = {
                            val shareText = "${post.title}\n\nBaca artikel selengkapnya di: ${post.url}"
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, post.title)
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }

                            // Try WhatsApp first
                            val waIntent = Intent(intent).apply {
                                setPackage("com.whatsapp")
                            }
                            try {
                                context.startActivity(waIntent)
                            } catch (e: Exception) {
                                // Try WhatsApp Business next
                                val waBusinessIntent = Intent(intent).apply {
                                    setPackage("com.whatsapp.w4b")
                                }
                                try {
                                    context.startActivity(waBusinessIntent)
                                } catch (ex: Exception) {
                                    // Fallback to general sharing chooser
                                    val chooserIntent = Intent.createChooser(intent, "Bagikan via")
                                    context.startActivity(chooserIntent)
                                }
                            }
                        },
                        containerColor = Color.White.copy(alpha = 0.85f),
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .alpha(0.85f)
                            .testTag("share_fab")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = "Share"
                        )
                    }

                    // Zoom Out (perkecil)
                    SmallFloatingActionButton(
                        onClick = {
                            viewModel.setFontSizeMultiplier((fontSizeMultiplier - 0.15f).coerceAtLeast(0.7f))
                        },
                        containerColor = Color.White.copy(alpha = 0.85f),
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .alpha(0.85f)
                            .testTag("zoom_out_fab")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ZoomOut,
                            contentDescription = "Perkecil Ukuran Teks"
                        )
                    }

                    // Zoom In (perbesar)
                    SmallFloatingActionButton(
                        onClick = {
                            viewModel.setFontSizeMultiplier((fontSizeMultiplier + 0.15f).coerceAtMost(2.0f))
                        },
                        containerColor = Color.White.copy(alpha = 0.85f),
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .alpha(0.85f)
                            .testTag("zoom_in_fab")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ZoomIn,
                            contentDescription = "Perbesar Ukuran Teks"
                        )
                    }
                }
            }
        }
}

