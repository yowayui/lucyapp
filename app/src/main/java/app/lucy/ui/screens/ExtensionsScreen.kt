@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package app.lucy.ui.screens

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.ViewCarousel
import androidx.compose.material.icons.filled.ViewStream
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.lucy.LucyApp
import app.lucy.data.extension.ExtensionManager
import app.lucy.data.extension.ExtensionMeta
import app.lucy.data.source.NetworkClient
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.ImageRequest
import okhttp3.Headers
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.source.model.FilterList
import eu.kanade.tachiyomi.source.model.Page
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import eu.kanade.tachiyomi.source.online.HttpSource
import eu.kanade.tachiyomi.network.inferChromeUserAgent
import eu.kanade.tachiyomi.util.configureForChallenge
import eu.kanade.tachiyomi.util.setChallengeUserAgent
import eu.kanade.tachiyomi.util.toWebViewHeaders
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ExtensionsScreen(
    onBackClick: () -> Unit
) {
    var activeSource by remember { mutableStateOf<CatalogueSource?>(null) }

    BackHandler(enabled = activeSource != null) {
        activeSource = null
    }

    if (activeSource != null) {
        SourceExplorerScreen(
            source = activeSource!!,
            onBack = { activeSource = null }
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Extensions") },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            ExtensionsListContent(
                onOpenSource = { activeSource = it }
            )
        }
    }
}

private val ExtRowShape = RoundedCornerShape(14.dp)
private val ExtBadgeShape = RoundedCornerShape(4.dp)
private val ExtActionShape = RoundedCornerShape(8.dp)

@Composable
fun ExtensionsListContent(
    onOpenSource: (CatalogueSource) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var extensions by remember {
        mutableStateOf(ExtensionManager.getCachedExtensions(context).orEmpty())
    }
    var loading by remember { mutableStateOf(extensions.isEmpty()) }
    var searchQuery by remember { mutableStateOf("") }
    val downloadProgress = remember { mutableStateMapOf<String, Int>() }

    fun refreshExtensions(forceRefresh: Boolean = false) {
        scope.launch {
            if (extensions.isEmpty() || forceRefresh) loading = true
            extensions = ExtensionManager.fetchAvailableExtensions(context, forceRefresh = forceRefresh)
            loading = false
        }
    }

    LaunchedEffect(Unit) {
        if (extensions.isEmpty()) {
            refreshExtensions(forceRefresh = false)
        } else {
            loading = false
        }
    }

    val onOpenExt = remember(context, onOpenSource) {
        { ext: ExtensionMeta ->
            scope.launch {
                try {
                    val sources = ExtensionManager.loadExtensionSources(context, ext.pkg)
                        .ifEmpty { ExtensionManager.loadAllInstalled(context) }
                    val found = sources.firstOrNull { s ->
                        ext.sources.any { es -> es.equals(s.name, ignoreCase = true) } ||
                            ext.name.contains(s.name, ignoreCase = true)
                    } ?: sources.firstOrNull()

                    if (found != null) {
                        onOpenSource(found)
                    } else {
                        Toast.makeText(context, "Could not load source instance", Toast.LENGTH_SHORT).show()
                    }
                } catch (t: Throwable) {
                    Toast.makeText(context, "Error loading: ${t::class.java.simpleName}: ${t.message}", Toast.LENGTH_LONG).show()
                }
            }
            Unit
        }
    }

    val onUninstallExt = remember(context) {
        { ext: ExtensionMeta ->
            ExtensionManager.uninstallExtension(context, ext.pkg)
            extensions = extensions
                .map {
                    if (it.pkg == ext.pkg) {
                        it.copy(
                            isInstalled = false,
                            installedVersion = null,
                            hasUpdate = false
                        )
                    } else {
                        it
                    }
                }
                .sortedWith(compareByDescending<ExtensionMeta> { it.isInstalled }.thenBy { it.nameLower })
        }
    }

    val onInstallExt = remember(context) {
        { ext: ExtensionMeta ->
            scope.launch {
                downloadProgress[ext.pkg] = 0
                val res = ExtensionManager.installExtension(context, ext) { pct ->
                    scope.launch(Dispatchers.Main.immediate) {
                        downloadProgress[ext.pkg] = pct
                    }
                }
                downloadProgress.remove(ext.pkg)
                if (res.isSuccess) {
                    val wasInstalled = ext.isInstalled
                    extensions = extensions
                        .map {
                            if (it.pkg == ext.pkg) {
                                it.copy(
                                    isInstalled = true,
                                    installedVersion = ext.version,
                                    hasUpdate = false
                                )
                            } else {
                                it
                            }
                        }
                        .sortedWith(compareByDescending<ExtensionMeta> { it.isInstalled }.thenBy { it.nameLower })
                    val action = if (wasInstalled) "updated" else "installed"
                    Toast.makeText(context, "${ext.name} $action!", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Failed: ${res.exceptionOrNull()?.message}", Toast.LENGTH_LONG).show()
                }
            }
            Unit
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            placeholder = { Text("Search extensions...", maxLines = 1) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear")
                    }
                } else {
                    IconButton(onClick = { refreshExtensions(forceRefresh = true) }) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(12.dp)
        )

        if (loading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        } else {
            val filtered = remember(extensions, searchQuery) {
                val q = searchQuery.trim().lowercase()
                if (q.isEmpty()) extensions else extensions.filter { q in it.searchText }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(
                    items = filtered,
                    key = { it.pkg },
                    contentType = { if (it.isInstalled) 1 else 0 }
                ) { ext ->
                    ExtensionRow(
                        ext = ext,
                        progress = downloadProgress[ext.pkg],
                        onOpen = onOpenExt,
                        onUninstall = onUninstallExt,
                        onInstall = onInstallExt
                    )
                }
            }
        }
    }
}

@Composable
private fun ExtensionRow(
    ext: ExtensionMeta,
    progress: Int?,
    onOpen: (ExtensionMeta) -> Unit,
    onUninstall: (ExtensionMeta) -> Unit,
    onInstall: (ExtensionMeta) -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val rowBg = if (ext.isInstalled) {
        colorScheme.primaryContainer.copy(alpha = 0.25f)
    } else {
        colorScheme.surfaceVariant.copy(alpha = 0.4f)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ExtRowShape)
            .background(rowBg)
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = ext.name,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (ext.isInstalled) {
                        Spacer(modifier = Modifier.width(8.dp))
                        val badgeColor = if (ext.hasUpdate) colorScheme.tertiary else colorScheme.primary
                        Text(
                            text = if (ext.hasUpdate) "UPDATE" else "INSTALLED",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (ext.hasUpdate) colorScheme.onTertiary else colorScheme.onPrimary,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier
                                .background(badgeColor, ExtBadgeShape)
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = ext.versionLabel,
                    fontSize = 12.sp,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                if (ext.sourcesLabel.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = ext.sourcesLabel,
                        fontSize = 11.sp,
                        color = colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            if (progress != null) {
                CircularProgressIndicator(
                    modifier = Modifier.size(28.dp),
                    strokeWidth = 3.dp
                )
            } else if (ext.isInstalled) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(ExtActionShape)
                            .background(colorScheme.primary)
                            .clickable { onOpen(ext) }
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            Icons.Default.Explore,
                            contentDescription = null,
                            tint = colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            "Browse",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            color = colorScheme.onPrimary
                        )
                    }

                    if (ext.hasUpdate) {
                        IconButton(onClick = { onInstall(ext) }) {
                            Icon(
                                Icons.Default.Refresh,
                                contentDescription = "Update",
                                tint = colorScheme.tertiary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(2.dp))

                    IconButton(onClick = { onUninstall(ext) }) {
                        Icon(Icons.Default.Delete, contentDescription = "Uninstall", tint = colorScheme.error)
                    }
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(ExtActionShape)
                        .border(1.dp, colorScheme.outline, ExtActionShape)
                        .clickable { onInstall(ext) }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(
                        Icons.Default.Download,
                        contentDescription = null,
                        tint = colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        "Install",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        color = colorScheme.primary
                    )
                }
            }
        }

        if (progress != null && progress in 0..99) {
            Spacer(modifier = Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { progress / 100f },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun rememberSourceImageLoader(source: CatalogueSource): ImageLoader {
    val context = LocalContext.current
    return remember(source) {
        val client = (source as? HttpSource)?.client
        if (client != null) {
            context.imageLoader.newBuilder().okHttpClient(client).build()
        } else {
            context.imageLoader
        }
    }
}

private fun resolveImageRequestHeaders(
    source: CatalogueSource,
    page: Page,
    resolvedUrl: String
): Headers? {
    val httpSource = source as? HttpSource ?: return null
    return runCatching {
        val originalImageUrl = page.imageUrl
        page.imageUrl = resolvedUrl
        try {
            httpSource.imageRequestFor(page).headers
        } finally {
            page.imageUrl = originalImageUrl
        }
    }.getOrNull() ?: httpSource.headers
}

private fun resolveSourceWebUrl(
    source: CatalogueSource,
    manga: SManga? = null,
    chapter: SChapter? = null
): String? {
    val httpSource = source as? HttpSource ?: return null
    val candidates = listOfNotNull(
        chapter?.let { runCatching { httpSource.getChapterUrl(it) }.getOrNull() },
        manga?.let { runCatching { httpSource.getMangaUrl(it) }.getOrNull() },
        runCatching { httpSource.getHomeUrl() }.getOrNull(),
        runCatching { httpSource.baseUrl }.getOrNull()
    )
    return candidates.firstOrNull { it.startsWith("http://") || it.startsWith("https://") }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun WebViewChallengeDialog(
    initialUrl: String,
    title: String,
    headers: Headers?,
    onDone: () -> Unit,
    onDismiss: () -> Unit
) {
    var currentUrl by remember { mutableStateOf(initialUrl) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.stopLoading()
            webViewRef?.destroy()
            webViewRef = null
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = true
        )
    ) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = title,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = currentUrl,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Default.Close, contentDescription = "Close")
                        }
                    },
                    actions = {
                        IconButton(onClick = { webViewRef?.reload() }) {
                            Icon(Icons.Default.Refresh, contentDescription = "Reload")
                        }
                        TextButton(onClick = {
                            runCatching { CookieManager.getInstance().flush() }
                            onDone()
                        }) {
                            Text("Done", fontWeight = FontWeight.Bold)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
            }
        ) { padding ->
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        val cm = CookieManager.getInstance()
                        configureForChallenge()
                        setChallengeUserAgent(
                            headers?.get("User-Agent")?.takeIf { it.isNotBlank() }
                                ?: inferChromeUserAgent(
                                    runCatching { android.webkit.WebSettings.getDefaultUserAgent(ctx) }.getOrNull()
                                )
                        )
                        webChromeClient = WebChromeClient()
                        webViewClient = object : WebViewClient() {
                            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                                if (!url.isNullOrBlank()) currentUrl = url
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                if (!url.isNullOrBlank()) currentUrl = url
                                runCatching { cm.flush() }
                            }
                        }
                        val extraHeaders = headers
                            ?.toWebViewHeaders()
                            .orEmpty()
                            .filterKeys { !it.equals("User-Agent", ignoreCase = true) }
                        loadUrl(initialUrl, extraHeaders)
                        webViewRef = this
                    }
                },
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            )
        }
    }
}

@Composable
fun SourceExplorerScreen(
    source: CatalogueSource,
    initialManga: SManga? = null,
    initialChapter: SChapter? = null,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sourceHeaders = remember(source) { (source as? HttpSource)?.headers }
    val sourceImageLoader = rememberSourceImageLoader(source)
    var selectedTab by remember { mutableIntStateOf(0) } // 0: Popular, 1: Latest, 2: Search
    var page by remember { mutableIntStateOf(1) }
    var mangaList by remember { mutableStateOf<List<SManga>>(emptyList()) }
    var hasNextPage by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var webViewUrl by remember { mutableStateOf<String?>(null) }
    var reloadTrigger by remember { mutableIntStateOf(0) }

    // Selected manga detail screen state
    var selectedManga by remember { mutableStateOf(initialManga) }
    var viewingChapter by remember { mutableStateOf(initialChapter) }
    var viewingChapters by remember { mutableStateOf<List<SChapter>>(emptyList()) }

    BackHandler(enabled = viewingChapter != null) {
        viewingChapter = null
    }

    if (viewingChapter != null && selectedManga != null) {
        ChapterReaderViewer(
            source = source,
            manga = selectedManga!!,
            chapter = viewingChapter!!,
            allChapters = viewingChapters,
            onClose = { viewingChapter = null }
        )
        return
    }

    BackHandler(enabled = selectedManga != null) {
        if (initialManga != null) {
            onBack()
        } else {
            selectedManga = null
        }
    }

    if (selectedManga != null) {
        SourceMangaDetailScreen(
            source = source,
            manga = selectedManga!!,
            onBack = {
                if (initialManga != null) {
                    onBack()
                } else {
                    selectedManga = null
                }
            },
            onChapterSelect = { ch, chList ->
                viewingChapters = chList
                viewingChapter = ch
            }
        )
        return
    }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = { Text(source.name) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        val homeUrl = remember(source) { resolveSourceWebUrl(source) }
                        if (homeUrl != null) {
                            IconButton(onClick = { webViewUrl = homeUrl }) {
                                Icon(Icons.Default.Language, contentDescription = "Open WebView")
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )

                PrimaryTabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = MaterialTheme.colorScheme.background
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0; page = 1 },
                        text = { Text("Popular") }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1; page = 1 },
                        text = { Text("Latest") }
                    )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2; page = 1 },
                        text = { Text("Search") }
                    )
                }

                if (selectedTab == 2) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("Search ${source.name}...") },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = {
                                if (searchQuery.isNotBlank()) {
                                    scope.launch {
                                        loading = true
                                        errorMsg = null
                                        try {
                                            val res = withContext(Dispatchers.IO) {
                                                source.getSearchManga(1, searchQuery, FilterList())
                                            }
                                            mangaList = res.mangas
                                            hasNextPage = res.hasNextPage
                                            page = 1
                                        } catch (e: Throwable) {
                                            errorMsg = "${e::class.java.simpleName}: ${e.message ?: e.toString()}"
                                        } finally {
                                            loading = false
                                        }
                                    }
                                }
                            },
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Text("Go")
                        }
                    }
                }
            }
        }
    ) { padding ->
        fun loadData(resetPage: Boolean = false) {
            if (resetPage) page = 1
            scope.launch {
                loading = true
                errorMsg = null
                try {
                    val res = withContext(Dispatchers.IO) {
                        when (selectedTab) {
                            0 -> source.getPopularManga(page)
                            1 -> source.getLatestUpdates(page)
                            else -> source.getSearchManga(page, searchQuery, FilterList())
                        }
                    }
                    mangaList = res.mangas
                    hasNextPage = res.hasNextPage
                } catch (e: Throwable) {
                    errorMsg = "${e::class.java.simpleName}: ${e.message ?: e.toString()}"
                } finally {
                    loading = false
                }
            }
        }

        LaunchedEffect(selectedTab, page, reloadTrigger) {
            loadData()
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            if (loading) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            } else if (errorMsg != null) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = errorMsg ?: "Error",
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(onClick = { loadData() }) {
                            Text("Retry")
                        }
                        val challengeUrl = remember(source) { resolveSourceWebUrl(source) }
                        if (challengeUrl != null) {
                            OutlinedButton(onClick = { webViewUrl = challengeUrl }) {
                                Text("Open WebView")
                            }
                        }
                    }
                }
            } else if (mangaList.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No series found")
                }
            } else {
                Column(modifier = Modifier.fillMaxSize()) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        contentPadding = PaddingValues(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(
                            items = mangaList,
                            key = { it.url },
                            contentType = { "manga" }
                        ) { manga ->
                            val imgReq = remember(manga.thumbnail_url, sourceHeaders) {
                                ImageRequest.Builder(context)
                                    .data(manga.thumbnail_url)
                                    .size(320, 460)
                                    .apply {
                                        if (sourceHeaders != null) headers(sourceHeaders)
                                    }
                                    .build()
                            }
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(ExtActionShape)
                                    .clickable { selectedManga = manga }
                            ) {
                                AsyncImage(
                                    model = imgReq,
                                    imageLoader = sourceImageLoader,
                                    contentDescription = manga.title,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(0.7f)
                                        .clip(ExtActionShape)
                                        .background(MaterialTheme.colorScheme.surfaceVariant),
                                    contentScale = ContentScale.Crop
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = manga.title,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                    // Pagination bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { if (page > 1) page-- },
                            enabled = page > 1
                        ) {
                            Text("Prev")
                        }

                        Text("Page $page", fontWeight = FontWeight.Bold)

                        Button(
                            onClick = { if (hasNextPage) page++ },
                            enabled = hasNextPage
                        ) {
                            Text("Next")
                        }
                    }
                }
            }
        }
    }

    webViewUrl?.let { targetUrl ->
        WebViewChallengeDialog(
            initialUrl = targetUrl,
            title = source.name,
            headers = sourceHeaders,
            onDone = {
                webViewUrl = null
                reloadTrigger++
            },
            onDismiss = { webViewUrl = null }
        )
    }
}

@Composable
fun SourceMangaDetailScreen(
    source: CatalogueSource,
    manga: SManga,
    onBack: () -> Unit,
    onChapterSelect: (SChapter, List<SChapter>) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sourceHeaders = remember(source) { (source as? HttpSource)?.headers }
    val sourceImageLoader = rememberSourceImageLoader(source)
    val userDb = remember { (context.applicationContext as? LucyApp)?.userDb }
    val extSlug = remember(source.id, manga.url) {
        ExtensionManager.extSeriesSlug(source.id, manga.url)
    }

    var fullManga by remember { mutableStateOf(manga) }
    var chapters by remember { mutableStateOf<List<SChapter>>(emptyList()) }
    var readChapters by remember { mutableStateOf<Set<String>>(emptySet()) }
    var lastRead by remember { mutableStateOf<app.lucy.data.model.HistoryItem?>(null) }
    var isBookmarked by remember { mutableStateOf(false) }
    var loading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var isAscending by remember { mutableStateOf(false) }
    var webViewUrl by remember { mutableStateOf<String?>(null) }

    fun loadDetails() {
        scope.launch {
            loading = true
            errorMsg = null
            try {
                val update = withContext(Dispatchers.IO) {
                    val upd = source.getMangaUpdate(
                        manga = manga,
                        chapters = emptyList(),
                        fetchDetails = true,
                        fetchChapters = true
                    )
                    isBookmarked = userDb?.isBookmarked(extSlug) == true
                    readChapters = userDb?.getReadChapters(extSlug) ?: emptySet()
                    lastRead = userDb?.getLastRead(extSlug)
                    upd
                }
                fullManga = update.manga.apply {
                    if (url.isBlank()) url = manga.url
                    if (title.isBlank()) title = manga.title
                    if (thumbnail_url.isNullOrBlank()) thumbnail_url = manga.thumbnail_url
                }
                chapters = update.chapters
            } catch (e: Throwable) {
                errorMsg = "${e::class.java.simpleName}: ${e.message ?: e.toString()}"
            } finally {
                loading = false
            }
        }
    }

    LaunchedEffect(manga) {
        loadDetails()
    }

    val chronologicalChapters = remember(chapters) {
        if (chapters.size > 1) {
            val firstNum = chapters.first().chapter_number
            val lastNum = chapters.last().chapter_number
            if (firstNum >= 0f && lastNum >= 0f && firstNum < lastNum) {
                chapters
            } else {
                chapters.reversed()
            }
        } else {
            chapters
        }
    }

    val displayedChapters = remember(chronologicalChapters, isAscending) {
        if (isAscending) chronologicalChapters else chronologicalChapters.reversed()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = fullManga.title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    val mangaWebUrl = remember(source, fullManga) {
                        resolveSourceWebUrl(source, manga = fullManga)
                    }
                    if (mangaWebUrl != null) {
                        IconButton(onClick = { webViewUrl = mangaWebUrl }) {
                            Icon(
                                imageVector = Icons.Default.Language,
                                contentDescription = "Open WebView",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                    IconButton(onClick = { loadDetails() }) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Refresh",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    if (userDb != null) {
                        IconButton(onClick = {
                            scope.launch {
                                val next = withContext(Dispatchers.IO) {
                                    userDb.toggleBookmark(
                                        slug = extSlug,
                                        title = fullManga.title,
                                        thumb = fullManga.thumbnail_url,
                                        chapter = source.name
                                    )
                                }
                                isBookmarked = next
                                Toast.makeText(
                                    context,
                                    if (next) "Bookmarked" else "Removed from bookmarks",
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        }) {
                            Icon(
                                imageVector = if (isBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                contentDescription = "Bookmark",
                                tint = if (isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        if (loading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        } else if (errorMsg != null) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = errorMsg ?: "Error",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = { loadDetails() }) {
                        Text("Retry")
                    }
                    val challengeUrl = remember(source, fullManga) {
                        resolveSourceWebUrl(source, manga = fullManga)
                    }
                    if (challengeUrl != null) {
                        OutlinedButton(onClick = { webViewUrl = challengeUrl }) {
                            Text("Open WebView")
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
            ) {
                // Header info: Cover + Details (Exact same layout as SeriesScreen)
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        // Cover
                        Box(
                            modifier = Modifier
                                .width(110.dp)
                                .aspectRatio(0.72f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .border(0.5.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(8.dp))
                        ) {
                            val cover = fullManga.thumbnail_url
                            if (!cover.isNullOrBlank()) {
                                val coverReq = remember(cover, sourceHeaders) {
                                    ImageRequest.Builder(context)
                                        .data(cover)
                                        .apply { if (sourceHeaders != null) headers(sourceHeaders) }
                                        .build()
                                }
                                AsyncImage(
                                    model = coverReq,
                                    imageLoader = sourceImageLoader,
                                    contentDescription = fullManga.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(16.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = fullManga.title,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )

                            Spacer(modifier = Modifier.height(6.dp))

                            val statusText = when (fullManga.status) {
                                SManga.ONGOING -> "Ongoing"
                                SManga.COMPLETED -> "Completed"
                                SManga.LICENSED -> "Licensed"
                                SManga.PUBLISHING_FINISHED -> "Finished"
                                SManga.CANCELLED -> "Cancelled"
                                SManga.ON_HIATUS -> "On Hiatus"
                                else -> "Unknown"
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Box(
                                    modifier = Modifier
                                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(4.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = source.name,
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(4.dp))
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = statusText,
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (!fullManga.author.isNullOrBlank()) {
                                Text(
                                    text = "Author: ${fullManga.author}",
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 6.dp)
                                )
                            }

                            if (!fullManga.genre.isNullOrBlank()) {
                                Text(
                                    text = fullManga.genre.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(top = 4.dp)
                                )
                            }
                        }
                    }
                }

                // Resume / Start Reading Button
                if (chronologicalChapters.isNotEmpty()) {
                    item {
                        Box(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            val targetChapter = if (lastRead != null) {
                                chronologicalChapters.find { it.url == lastRead?.chapterSlug }
                                    ?: chronologicalChapters.find { it.name == lastRead?.chapterTitle }
                                    ?: chronologicalChapters.firstOrNull { !readChapters.contains(it.url) }
                                    ?: chronologicalChapters.firstOrNull()
                            } else {
                                chronologicalChapters.firstOrNull()
                            }
                            Button(
                                onClick = { targetChapter?.let { onChapterSelect(it, chronologicalChapters) } },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(44.dp)
                            ) {
                                Text(
                                    text = if (lastRead != null) "Resume ${lastRead?.chapterTitle ?: "Reading"}" else "Start Reading",
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }
                }

                // Synopsis
                if (!fullManga.description.isNullOrBlank()) {
                    item {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            Text(
                                text = "Synopsis",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = fullManga.description.orEmpty(),
                                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 18.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }

                // Chapters Bar with Sort Toggle
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${chapters.size} Chapters",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clickable { isAscending = !isAscending }
                                .padding(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.SwapVert,
                                contentDescription = "Sort order",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = if (isAscending) "Oldest" else "Latest",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Chapters List
                items(displayedChapters, key = { it.url }) { ch ->
                    val isRead = readChapters.contains(ch.url)

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onChapterSelect(ch, chronologicalChapters) }
                            .padding(horizontal = 16.dp, vertical = 11.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                if (isRead) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Read",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                        modifier = Modifier
                                            .padding(end = 8.dp)
                                            .size(15.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = ch.name,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = if (isRead) FontWeight.Normal else FontWeight.Medium
                                        ),
                                        color = if (isRead) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                                else MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val subList = buildList {
                                        if (!ch.scanlator.isNullOrBlank()) add(ch.scanlator!!)
                                        if (ch.date_upload > 0L) {
                                            try {
                                                add(SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(ch.date_upload)))
                                            } catch (_: Exception) {}
                                        }
                                    }
                                    if (subList.isNotEmpty()) {
                                        Text(
                                            text = subList.joinToString(" • "),
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(top = 2.dp)
                                        )
                                    }
                                }
                            }

                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
    webViewUrl?.let { targetUrl ->
        WebViewChallengeDialog(
            initialUrl = targetUrl,
            title = fullManga.title.ifBlank { source.name },
            headers = sourceHeaders,
            onDone = {
                webViewUrl = null
                loadDetails()
            },
            onDismiss = { webViewUrl = null }
        )
    }
}

@Composable
fun ChapterReaderViewer(
    source: CatalogueSource,
    manga: SManga,
    chapter: SChapter,
    allChapters: List<SChapter> = emptyList(),
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val userDb = remember { (context.applicationContext as? LucyApp)?.userDb }
    val extSlug = remember(source.id, manga.url) {
        ExtensionManager.extSeriesSlug(source.id, manga.url)
    }
    var activeSource by remember(source) { mutableStateOf(source) }

    var currentManga by remember { mutableStateOf(manga) }
    var chaptersList by remember(allChapters) { mutableStateOf(allChapters) }
    var readChapterUrls by remember { mutableStateOf<Set<String>>(emptySet()) }
    var currentChapter by remember { mutableStateOf(chapter) }
    var pages by remember { mutableStateOf<List<Page>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var reloadCount by remember { mutableIntStateOf(0) }
    var showControls by remember { mutableStateOf(false) }
    var showChapterSheet by remember { mutableStateOf(false) }
    var webViewUrl by remember { mutableStateOf<String?>(null) }

    val defaultMode = remember { userDb?.getSetting("reader_mode", "webtoon") ?: "webtoon" }
    var isWebtoonMode by rememberSaveable { mutableStateOf(defaultMode == "webtoon") }

    val defaultKeepScreenOn = remember { userDb?.getSetting("keep_screen_on", "true") == "true" }
    var keepScreenOn by rememberSaveable { mutableStateOf(defaultKeepScreenOn) }

    val defaultAutoNext = remember { userDb?.getSetting("auto_next_webtoon", "false") == "true" }
    var autoNextWebtoon by rememberSaveable { mutableStateOf(defaultAutoNext) }
    var autoNextCountdown by remember { mutableIntStateOf(-1) }

    var currentPage by remember { mutableIntStateOf(1) }
    var restoredPageForUrl by remember { mutableStateOf<String?>(null) }
    var chapterSessionId by remember { mutableIntStateOf(0) }

    val listState = key(chapterSessionId) { rememberLazyListState() }
    val pagerState = key(chapterSessionId) { rememberPagerState(pageCount = { pages.size }) }

    val sourceHeaders = remember(activeSource) { (activeSource as? HttpSource)?.headers }
    val sourceImageLoader = rememberSourceImageLoader(activeSource)

    // Keep screen on handler
    DisposableEffect(keepScreenOn) {
        val window = context.findActivityExt()?.window
        if (keepScreenOn) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    // Immersive reading: hide status and navigation bars
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(view, lifecycleOwner) {
        val window = view.context.findActivityExt()?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }

        fun hideSystemBars() {
            controller?.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller?.hide(WindowInsetsCompat.Type.systemBars())
        }

        hideSystemBars()

        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) hideSystemBars()
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            controller?.show(WindowInsetsCompat.Type.systemBars())
        }
    }

    suspend fun refreshChaptersAndResolve(target: SChapter, src: CatalogueSource): SChapter {
        val upd = withContext(Dispatchers.IO) {
            src.getMangaUpdate(
                manga = currentManga,
                chapters = emptyList(),
                fetchDetails = currentManga.title.isBlank() || currentManga.thumbnail_url.isNullOrBlank(),
                fetchChapters = true
            )
        }
        currentManga = upd.manga.apply {
            if (url.isBlank()) url = manga.url
            if (title.isBlank()) title = manga.title
            if (thumbnail_url.isNullOrBlank()) thumbnail_url = manga.thumbnail_url
        }
        val rawCh = upd.chapters
        val sorted = if (rawCh.size > 1) {
            val firstNum = rawCh.first().chapter_number
            val lastNum = rawCh.last().chapter_number
            if (firstNum >= 0f && lastNum >= 0f && firstNum < lastNum) rawCh else rawCh.reversed()
        } else {
            rawCh
        }
        if (sorted.isNotEmpty()) {
            chaptersList = sorted
        }
        return resolveChapterFromList(sorted, target)
    }

    // Load chapter pages (and refresh chapter list first when opened directly from history or on stale chapter URL)
    LaunchedEffect(chapterSessionId, reloadCount) {
        loading = true
        errorMsg = null
        pages = emptyList()
        currentPage = 1
        restoredPageForUrl = null
        var targetChapter = currentChapter
        var refreshedInThisAttempt = false

        suspend fun fetchPagesWithRefresh(src: CatalogueSource): List<Page> {
            if (chaptersList.isEmpty() || reloadCount > 0) {
                runCatching {
                    targetChapter = refreshChaptersAndResolve(targetChapter, src)
                    refreshedInThisAttempt = true
                }
                currentChapter = targetChapter
            }

            return try {
                withContext(Dispatchers.IO) {
                    src.getPageList(targetChapter)
                }
            } catch (e: Throwable) {
                if (!refreshedInThisAttempt) {
                    val refreshed = runCatching { refreshChaptersAndResolve(targetChapter, src) }.getOrNull()
                    if (refreshed != null) {
                        targetChapter = refreshed
                        currentChapter = refreshed
                        withContext(Dispatchers.IO) {
                            src.getPageList(targetChapter)
                        }
                    } else {
                        throw e
                    }
                } else {
                    throw e
                }
            }
        }

        try {
            withContext(Dispatchers.IO) {
                readChapterUrls = userDb?.getReadChapters(extSlug) ?: emptySet()
            }

            var fetchedPages: List<Page>? = null
            var lastError: Throwable? = null
            for (attempt in 0..1) {
                val currentSource = activeSource
                try {
                    fetchedPages = fetchPagesWithRefresh(currentSource)
                    break
                } catch (e: Throwable) {
                    lastError = e
                    if (attempt == 0) {
                        val updatedSource: CatalogueSource? = withContext(Dispatchers.IO) {
                            runCatching<CatalogueSource?> {
                                val appContext = context.applicationContext
                                val pkg = ExtensionManager.packageForSource(currentSource)
                                    ?: return@runCatching null
                                ExtensionManager.updateInstalledExtensionIfOutdated(appContext, pkg)
                                ExtensionManager.findSourceById(appContext, currentSource.id)
                                    ?: ExtensionManager.getLoadedSources().firstOrNull {
                                        it.name == currentSource.name && it.lang == currentSource.lang
                                    }
                            }.getOrNull()
                        }
                        if (updatedSource != null && updatedSource !== currentSource) {
                            activeSource = updatedSource
                            chaptersList = emptyList()
                            refreshedInThisAttempt = false
                            continue
                        }
                    }
                    throw e
                }
            }

            val loadedPages = fetchedPages
                ?: throw (lastError ?: IllegalStateException("Could not load chapter pages"))
            pages = loadedPages
            if (loadedPages.isEmpty()) {
                errorMsg = "Could not load chapter pages from source."
            } else {
                withContext(Dispatchers.IO) {
                    val savedHistory = userDb?.getLastRead(extSlug)
                    val matchesSaved = savedHistory != null && (
                        savedHistory.chapterSlug == targetChapter.url ||
                            (chapterSessionId == 0 && savedHistory.chapterTitle == targetChapter.name)
                        )
                    val existingPage = if (matchesSaved && savedHistory.pageIndex in loadedPages.indices) {
                        savedHistory.pageIndex
                    } else {
                        0
                    }
                    userDb?.saveHistory(
                        slug = extSlug,
                        title = currentManga.title,
                        thumb = currentManga.thumbnail_url,
                        chapterTitle = targetChapter.name,
                        chapterSlug = targetChapter.url,
                        pageIndex = existingPage,
                        totalPages = loadedPages.size
                    )
                    userDb?.markChapterRead(extSlug, targetChapter.url)
                    readChapterUrls = userDb?.getReadChapters(extSlug) ?: emptySet()
                }
            }
        } catch (e: Throwable) {
            errorMsg = "${e::class.java.simpleName}: ${e.message ?: e.toString()}"
        } finally {
            loading = false
        }
    }

    // Restore last read page position (or explicitly reset to top for a fresh chapter)
    LaunchedEffect(loading, pages, chapterSessionId) {
        if (!loading && pages.isNotEmpty() && restoredPageForUrl != currentChapter.url) {
            val last = withContext(Dispatchers.IO) { userDb?.getLastRead(extSlug) }
            val matchesLast = last != null && (
                last.chapterSlug == currentChapter.url ||
                    (chapterSessionId == 0 && last.chapterTitle == currentChapter.name)
                )
            val target = if (matchesLast && last.pageIndex in pages.indices) {
                last.pageIndex
            } else {
                0
            }
            currentPage = target + 1
            if (isWebtoonMode) {
                listState.scrollToItem(target, 0)
            } else {
                pagerState.scrollToPage(target)
            }
            restoredPageForUrl = currentChapter.url
        }
    }

    // Save page progress on change with debounce
    LaunchedEffect(currentPage) {
        if (restoredPageForUrl == currentChapter.url && currentPage > 1 && pages.isNotEmpty()) {
            delay(400)
            withContext(Dispatchers.IO) {
                userDb?.saveHistory(
                    slug = extSlug,
                    title = currentManga.title,
                    thumb = currentManga.thumbnail_url,
                    chapterTitle = currentChapter.name,
                    chapterSlug = currentChapter.url,
                    pageIndex = currentPage - 1,
                    totalPages = pages.size
                )
            }
        }
    }

    // Sync mode switch scroll position
    LaunchedEffect(isWebtoonMode) {
        if (pages.isNotEmpty() && currentPage > 1) {
            val target = (currentPage - 1).coerceIn(pages.indices)
            if (isWebtoonMode) {
                listState.scrollToItem(target)
            } else {
                pagerState.scrollToPage(target)
            }
        }
    }

    val currentIndex = chaptersList.indexOfFirst { it.url == currentChapter.url }
    val prevChapter = if (currentIndex > 0) chaptersList[currentIndex - 1] else null
    val nextChapter = if (currentIndex in 0 until chaptersList.size - 1) chaptersList[currentIndex + 1] else null

    fun goToChapter(ch: SChapter) {
        loading = true
        errorMsg = null
        pages = emptyList()
        currentChapter = ch
        chapterSessionId++
        currentPage = 1
        restoredPageForUrl = null
        autoNextCountdown = -1
    }

    // Auto-advance on webtoon scroll end
    LaunchedEffect(listState, autoNextWebtoon, nextChapter) {
        snapshotFlow {
            val layout = listState.layoutInfo
            val total = layout.totalItemsCount
            val last = layout.visibleItemsInfo.lastOrNull()?.index ?: 0
            total > 0 && last >= total - 1
        }.collect { reachedBottom ->
            if (reachedBottom && autoNextWebtoon && nextChapter != null && autoNextCountdown < 0) {
                autoNextCountdown = 2
                while (autoNextCountdown > 0) {
                    delay(1000)
                    autoNextCountdown--
                }
                goToChapter(nextChapter)
            } else if (!reachedBottom) {
                autoNextCountdown = -1
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) {
                showControls = !showControls
            }
    ) {
        if (loading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    LoadingIndicator(color = Color.White)
                    Text(
                        text = "Loading chapter pages...",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 12.sp,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
            }
        } else if (errorMsg != null) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp)
                ) {
                    Text(
                        text = errorMsg ?: "Error",
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Button(
                            onClick = { reloadCount++ },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text("Retry", fontWeight = FontWeight.Bold)
                        }
                        val challengeUrl = remember(activeSource, currentManga, currentChapter) {
                            resolveSourceWebUrl(activeSource, manga = currentManga, chapter = currentChapter)
                        }
                        if (challengeUrl != null) {
                            Button(
                                onClick = { webViewUrl = challengeUrl },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White,
                                    contentColor = Color.Black
                                ),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("Open WebView", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = onClose,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White.copy(alpha = 0.2f),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Back to Series")
                    }
                }
            }
        } else if (isWebtoonMode) {
            LaunchedEffect(listState) {
                snapshotFlow { listState.firstVisibleItemIndex }.collect { index ->
                    if (restoredPageForUrl == currentChapter.url && index < pages.size) {
                        currentPage = index + 1
                    }
                }
            }

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(pages, key = { idx, p -> "${currentChapter.url}_${idx}_${p.index}" }) { _, p ->
                    var resolvedUrl by remember(p) { mutableStateOf(p.imageUrl?.let(NetworkClient::normalizeImageUrl)) }
                    if (resolvedUrl == null) {
                        LaunchedEffect(p) {
                            withContext(Dispatchers.IO) {
                                runCatching {
                                    resolvedUrl = (activeSource as? HttpSource)?.getImageUrl(p)?.let(NetworkClient::normalizeImageUrl)
                                }
                            }
                        }
                    }

                    val currentUrl = resolvedUrl
                    if (currentUrl != null) {
                        var imgRetryKey by remember(currentUrl) { mutableIntStateOf(0) }
                        var imgStatus by remember(currentUrl, imgRetryKey) { mutableIntStateOf(0) } // 0=loading, 1=ready, 2=error
                        val pageHeaders = remember(currentUrl, p, activeSource) {
                            resolveImageRequestHeaders(activeSource, p, currentUrl)
                        }
                        val reqBuilder = ImageRequest.Builder(LocalContext.current)
                            .data(currentUrl)
                            .setParameter("retry", imgRetryKey)
                            .crossfade(true)
                        if (pageHeaders != null) {
                            reqBuilder.headers(pageHeaders)
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    when (imgStatus) {
                                        0 -> Modifier.defaultMinSize(minHeight = 480.dp)
                                        2 -> Modifier.height(220.dp)
                                        else -> Modifier
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            AsyncImage(
                                model = reqBuilder.build(),
                                imageLoader = sourceImageLoader,
                                contentDescription = "Page ${p.index + 1}",
                                contentScale = ContentScale.FillWidth,
                                onLoading = { imgStatus = 0 },
                                onSuccess = { imgStatus = 1 },
                                onError = { imgStatus = 2 },
                                modifier = Modifier.fillMaxWidth()
                            )
                            if (imgStatus == 0) {
                                LoadingIndicator(color = Color.White.copy(alpha = 0.7f))
                            } else if (imgStatus == 2) {
                                OutlinedButton(onClick = { imgRetryKey++ }) {
                                    Text("Tap to retry page ${p.index + 1}", color = Color.White)
                                }
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(480.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            LoadingIndicator(color = Color.White.copy(alpha = 0.7f))
                        }
                    }
                }

                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 36.dp, horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (nextChapter != null) {
                            Text(
                                text = if (autoNextWebtoon && autoNextCountdown >= 0) "Auto-advancing in ${autoNextCountdown}s..." else "End of ${currentChapter.name}",
                                color = Color.White.copy(alpha = 0.6f),
                                fontSize = 13.sp,
                                modifier = Modifier.padding(bottom = 12.dp)
                            )
                            Button(
                                onClick = { goToChapter(nextChapter) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White,
                                    contentColor = Color.Black
                                ),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.fillMaxWidth(0.7f)
                            ) {
                                Text("Next: ${nextChapter.name}", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        } else {
                            Text(
                                text = "You've reached the latest chapter",
                                color = Color.White.copy(alpha = 0.6f),
                                fontSize = 13.sp,
                                modifier = Modifier.padding(bottom = 12.dp)
                            )
                            Button(
                                onClick = onClose,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color.White.copy(alpha = 0.2f),
                                    contentColor = Color.White
                                ),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text("Back to Series")
                            }
                        }
                    }
                }
            }
        } else {
            LaunchedEffect(pagerState) {
                snapshotFlow { pagerState.currentPage }.collect { index ->
                    if (restoredPageForUrl == currentChapter.url) {
                        currentPage = index + 1
                    }
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize()
            ) { pageIdx ->
                val p = pages[pageIdx]
                var resolvedUrl by remember(p) { mutableStateOf(p.imageUrl?.let(NetworkClient::normalizeImageUrl)) }
                if (resolvedUrl == null) {
                    LaunchedEffect(p) {
                        withContext(Dispatchers.IO) {
                            runCatching {
                                resolvedUrl = (activeSource as? HttpSource)?.getImageUrl(p)?.let(NetworkClient::normalizeImageUrl)
                            }
                        }
                    }
                }

                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    val currentUrl = resolvedUrl
                    if (currentUrl != null) {
                        val pageHeaders = remember(currentUrl, p, activeSource) {
                            resolveImageRequestHeaders(activeSource, p, currentUrl)
                        }
                        val reqBuilder = ImageRequest.Builder(LocalContext.current)
                            .data(currentUrl)
                            .crossfade(true)
                        if (pageHeaders != null) {
                            reqBuilder.headers(pageHeaders)
                        }
                        AsyncImage(
                            model = reqBuilder.build(),
                            imageLoader = sourceImageLoader,
                            contentDescription = "Page ${pageIdx + 1}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        LoadingIndicator(color = Color.White.copy(alpha = 0.7f))
                    }
                }
            }
        }

        // Overlay: Top Bar
        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.88f))
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(onClick = onClose) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = Color.White
                            )
                        }
                        Text(
                            text = currentChapter.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(start = 4.dp)
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (chaptersList.isNotEmpty()) {
                            IconButton(onClick = { showChapterSheet = true }) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.List,
                                    contentDescription = "Chapters",
                                    tint = Color.White
                                )
                            }
                        }

                        IconButton(onClick = {
                            val next = !autoNextWebtoon
                            autoNextWebtoon = next
                            scope.launch(Dispatchers.IO) {
                                userDb?.setSetting("auto_next_webtoon", next.toString())
                            }
                        }) {
                            Icon(
                                imageVector = Icons.Default.Speed,
                                contentDescription = "Auto-next",
                                tint = if (autoNextWebtoon) Color.White else Color.White.copy(alpha = 0.35f)
                            )
                        }

                        IconButton(onClick = {
                            val next = !keepScreenOn
                            keepScreenOn = next
                            scope.launch(Dispatchers.IO) {
                                userDb?.setSetting("keep_screen_on", next.toString())
                            }
                        }) {
                            Icon(
                                imageVector = Icons.Default.WbSunny,
                                contentDescription = "Keep Screen On",
                                tint = if (keepScreenOn) Color.White else Color.White.copy(alpha = 0.35f)
                            )
                        }

                        IconButton(onClick = {
                            val next = !isWebtoonMode
                            isWebtoonMode = next
                            scope.launch(Dispatchers.IO) {
                                userDb?.setSetting("reader_mode", if (next) "webtoon" else "paged")
                            }
                        }) {
                            Icon(
                                imageVector = if (isWebtoonMode) Icons.Default.ViewCarousel else Icons.Default.ViewStream,
                                contentDescription = "Toggle Reader Mode",
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }

        // Overlay: Bottom Controls Bar
        AnimatedVisibility(
            visible = showControls && pages.isNotEmpty(),
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.88f))
                    .padding(vertical = 8.dp, horizontal = 16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = { prevChapter?.let { goToChapter(it) } },
                        enabled = prevChapter != null
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Previous Chapter",
                            tint = if (prevChapter != null) Color.White else Color.White.copy(alpha = 0.25f)
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .weight(1f)
                            .clickable(enabled = chaptersList.isNotEmpty()) { showChapterSheet = true }
                    ) {
                        Text(
                            text = currentChapter.name,
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "$currentPage / ${pages.size}",
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = 11.sp
                        )
                    }

                    IconButton(
                        onClick = { nextChapter?.let { goToChapter(it) } },
                        enabled = nextChapter != null
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Next Chapter",
                            tint = if (nextChapter != null) Color.White else Color.White.copy(alpha = 0.25f)
                        )
                    }
                }
            }
        }

        // Chapter Selection Sheet
        if (showChapterSheet) {
            ModalBottomSheet(
                onDismissRequest = { showChapterSheet = false },
                containerColor = Color(0xFF141414),
                contentColor = Color.White
            ) {
                var sheetSearchQuery by remember { mutableStateOf("") }
                val filteredChapters = remember(chaptersList, sheetSearchQuery) {
                    val reversedList = chaptersList.reversed()
                    if (sheetSearchQuery.isBlank()) reversedList
                    else reversedList.filter {
                        it.name.contains(sheetSearchQuery, ignoreCase = true)
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(bottom = 24.dp)
                ) {
                    Text(
                        text = "Chapters (${chaptersList.size})",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )

                    OutlinedTextField(
                        value = sheetSearchQuery,
                        onValueChange = { sheetSearchQuery = it },
                        placeholder = {
                            Text(
                                "Search chapter...",
                                fontSize = 13.sp,
                                color = Color.White.copy(alpha = 0.45f)
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = "Search",
                                tint = Color.White.copy(alpha = 0.6f),
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedBorderColor = Color.White.copy(alpha = 0.5f),
                            unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                            cursorColor = Color.White
                        ),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                    )

                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp)
                    ) {
                        items(filteredChapters, key = { it.url }) { ch ->
                            val isCurrent = ch.url == currentChapter.url
                            val isRead = readChapterUrls.contains(ch.url)

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(
                                        if (isCurrent) Color.White.copy(alpha = 0.15f)
                                        else Color.Transparent
                                    )
                                    .clickable {
                                        showChapterSheet = false
                                        goToChapter(ch)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = ch.name,
                                    color = when {
                                        isCurrent -> Color.White
                                        isRead -> Color.White.copy(alpha = 0.45f)
                                        else -> Color.White.copy(alpha = 0.9f)
                                    },
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )

                                if (isCurrent) {
                                    Text(
                                        text = "Reading",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                } else if (isRead) {
                                    Text(
                                        text = "Read",
                                        fontSize = 11.sp,
                                        color = Color.White.copy(alpha = 0.45f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        webViewUrl?.let { targetUrl ->
            WebViewChallengeDialog(
                initialUrl = targetUrl,
                title = currentManga.title.ifBlank { activeSource.name },
                headers = sourceHeaders,
                onDone = {
                    webViewUrl = null
                    reloadCount++
                },
                onDismiss = { webViewUrl = null }
            )
        }
    }
}

internal fun resolveChapterFromList(chapters: List<SChapter>, target: SChapter): SChapter {
    return chapters.find { it.url == target.url }
        ?: chapters.find { it.name == target.name }
        ?: (if (target.chapter_number >= 0f) chapters.find { it.chapter_number == target.chapter_number } else null)
        ?: target
}

private tailrec fun Context.findActivityExt(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivityExt()
    else -> null
}
