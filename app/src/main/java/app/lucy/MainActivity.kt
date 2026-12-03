package app.lucy

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.core.view.WindowCompat
import app.lucy.data.extension.ExtensionManager
import app.lucy.ui.components.AppUpdate
import app.lucy.ui.components.AppUpdateChecker
import app.lucy.ui.components.AppUpdateNotifier
import app.lucy.ui.components.LucyNavBar
import app.lucy.ui.components.NavItem
import app.lucy.ui.components.UpdateChannel
import app.lucy.ui.components.UpdateCheckResult
import app.lucy.ui.components.UpdateDialog
import app.lucy.ui.screens.BrowseScreen
import app.lucy.ui.screens.ExtensionsScreen
import app.lucy.ui.screens.HomeScreen
import app.lucy.ui.screens.LibraryScreen
import app.lucy.ui.screens.SearchScreen
import app.lucy.ui.screens.SettingsScreen
import app.lucy.ui.screens.SourceExplorerScreen
import app.lucy.ui.theme.LucyTheme
import eu.kanade.tachiyomi.source.CatalogueSource
import eu.kanade.tachiyomi.source.model.SChapter
import eu.kanade.tachiyomi.source.model.SManga
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed class Screen(val route: String, val title: String, val icon: ImageVector) {
    data object Home : Screen("home", "Home", Icons.Default.Home)
    data object Search : Screen("search", "Search", Icons.Default.Search)
    data object Browse : Screen("browse", "Browse", Icons.Default.Explore)
    data object Library : Screen("library", "Library", Icons.Default.Bookmarks)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as LucyApp
        val userDb = app.userDb

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED &&
            userDb.getSetting("notif_perm_requested", "false") != "true"
        ) {
            userDb.setSetting("notif_perm_requested", "true")
            registerForActivityResult(ActivityResultContracts.RequestPermission()) {}.launch(
                Manifest.permission.POST_NOTIFICATIONS
            )
        }

        setContent {
            var themeMode by remember { mutableStateOf(userDb.getSetting("theme", "system")) }
            val isDark = when (themeMode) {
                "dark" -> true
                "light" -> false
                else -> isSystemInDarkTheme()
            }

            LucyTheme(darkTheme = isDark) {
                val context = LocalContext.current
                val view = LocalView.current

                SideEffect {
                    val window = (context as? Activity)?.window ?: return@SideEffect
                    WindowCompat.getInsetsController(window, view).apply {
                        isAppearanceLightStatusBars = !isDark
                        isAppearanceLightNavigationBars = !isDark
                    }
                }

                var availableUpdate by remember { mutableStateOf<AppUpdate?>(null) }

                LaunchedEffect(Unit) {
                    val autoCheck = userDb.getSetting("app_update_auto", "true") == "true"
                    if (!autoCheck) return@LaunchedEffect

                    val notifyUpdates = userDb.getSetting("app_update_notify", "false") == "true"
                    val channel = UpdateChannel.fromKey(userDb.getSetting("app_update_channel", "stable"))
                    val result = AppUpdateChecker.checkLatest(BuildConfig.VERSION_NAME, channel)
                    if (result is UpdateCheckResult.Available) {
                        userDb.setSetting("app_update_latest_tag", result.update.versionName)
                        if (notifyUpdates) {
                            AppUpdateNotifier.notify(context, result.update)
                        } else {
                            availableUpdate = result.update
                        }
                    }
                }

                availableUpdate?.let { update ->
                    UpdateDialog(
                        update = update,
                        context = context,
                        onDismiss = { availableUpdate = null }
                    )
                }

                val navController = rememberNavController()
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStackEntry?.destination?.route

                val navItems = remember {
                    listOf(
                        NavItem(Screen.Home.route, Screen.Home.title, Screen.Home.icon),
                        NavItem(Screen.Search.route, Screen.Search.title, Screen.Search.icon),
                        NavItem(Screen.Browse.route, Screen.Browse.title, Screen.Browse.icon),
                        NavItem(Screen.Library.route, Screen.Library.title, Screen.Library.icon)
                    )
                }

                val scope = rememberCoroutineScope()
                val showBottomBar = currentRoute in navItems.map { it.route }
                val isFullscreenRoute = currentRoute == "source_explorer" ||
                    currentRoute == "extensions"
                var activeExtensionSource by remember { mutableStateOf<CatalogueSource?>(null) }
                var activeExtensionManga by remember { mutableStateOf<SManga?>(null) }
                var activeExtensionChapter by remember { mutableStateOf<SChapter?>(null) }
                val motionScheme = MaterialTheme.motionScheme

                fun openBrowseTab() {
                    navController.navigate(Screen.Browse.route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                }

                fun openExtTarget(seriesSlug: String, chapterUrl: String? = null) {
                    val parsed = ExtensionManager.parseExtSeriesSlug(seriesSlug) ?: return
                    val (sourceId, mangaUrl) = parsed
                    scope.launch {
                        val src = ExtensionManager.findSourceById(context, sourceId)
                        if (src == null) {
                            Toast.makeText(context, "Extension not installed", Toast.LENGTH_SHORT).show()
                            return@launch
                        }
                        val (bmTitle, bmThumb, histItem) = withContext(Dispatchers.IO) {
                            val hist = userDb.getLastRead(seriesSlug)
                            val bm = if (hist == null) userDb.getBookmarks().find { it.slug == seriesSlug } else null
                            Triple(hist?.title ?: bm?.title.orEmpty(), hist?.thumb ?: bm?.thumb, hist)
                        }
                        val manga = SManga.create().apply {
                            url = mangaUrl
                            title = bmTitle
                            thumbnail_url = bmThumb
                        }
                        val chapter = if (chapterUrl != null) {
                            SChapter.create().apply {
                                url = chapterUrl
                                name = histItem?.chapterTitle ?: "Chapter"
                            }
                        } else null

                        activeExtensionSource = src
                        activeExtensionManga = manga
                        activeExtensionChapter = chapter
                        navController.navigate("source_explorer")
                    }
                }

                fun openSeries(slug: String) {
                    if (slug.startsWith("ext|")) {
                        openExtTarget(slug)
                    } else {
                        Toast.makeText(context, "Legacy catalog removed. Search in Extensions.", Toast.LENGTH_SHORT).show()
                    }
                }

                fun openReader(seriesSlug: String, chapterSlug: String, chapterNum: String) {
                    if (seriesSlug.startsWith("ext|")) {
                        openExtTarget(seriesSlug, chapterSlug)
                    } else {
                        Toast.makeText(context, "Legacy catalog removed. Search in Extensions.", Toast.LENGTH_SHORT).show()
                    }
                }

                Scaffold(
                    modifier = Modifier.fillMaxSize(),
                    containerColor = MaterialTheme.colorScheme.background,
                    bottomBar = {
                        if (showBottomBar) {
                            LucyNavBar(
                                items = navItems,
                                currentRoute = currentRoute,
                                onSelect = { item ->
                                    navController.navigate(item.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                }
                            )
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = if (isFullscreenRoute) {
                            Modifier.fillMaxSize()
                        } else {
                            Modifier.fillMaxSize().padding(innerPadding)
                        }
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = Screen.Home.route,
                            modifier = Modifier.fillMaxSize(),
                            enterTransition = {
                                fadeIn(animationSpec = motionScheme.defaultEffectsSpec()) +
                                    scaleIn(
                                        initialScale = 0.96f,
                                        animationSpec = motionScheme.defaultSpatialSpec()
                                    )
                            },
                            exitTransition = {
                                fadeOut(animationSpec = motionScheme.fastEffectsSpec())
                            },
                            popEnterTransition = {
                                fadeIn(animationSpec = motionScheme.fastEffectsSpec())
                            },
                            popExitTransition = {
                                fadeOut(animationSpec = motionScheme.fastEffectsSpec()) +
                                    scaleOut(
                                        targetScale = 0.98f,
                                        animationSpec = motionScheme.fastSpatialSpec()
                                    )
                            }
                        ) {
                            composable(Screen.Home.route) {
                                HomeScreen(
                                    userDb = userDb,
                                    onHistoryClick = { sSlug, cSlug, cNum ->
                                        openReader(sSlug, cSlug, cNum)
                                    },
                                    onSettingsClick = {
                                        navController.navigate("settings")
                                    },
                                    onOpenBrowse = { openBrowseTab() }
                                )
                            }

                            composable(Screen.Search.route) {
                                SearchScreen(
                                    onMangaClick = { slug -> openSeries(slug) },
                                    onOpenBrowse = { openBrowseTab() }
                                )
                            }

                            composable(Screen.Browse.route) {
                                BrowseScreen(
                                    onOpenSource = { source ->
                                        activeExtensionSource = source
                                        activeExtensionManga = null
                                        activeExtensionChapter = null
                                        navController.navigate("source_explorer")
                                    }
                                )
                            }

                            composable("source_explorer") {
                                val src = activeExtensionSource
                                if (src != null) {
                                    SourceExplorerScreen(
                                        source = src,
                                        initialManga = activeExtensionManga,
                                        initialChapter = activeExtensionChapter,
                                        onBack = { navController.popBackStack() }
                                    )
                                } else {
                                    LaunchedEffect(Unit) {
                                        navController.popBackStack()
                                    }
                                }
                            }

                            composable(Screen.Library.route) {
                                LibraryScreen(
                                    userDb = userDb,
                                    onMangaClick = { slug -> openSeries(slug) },
                                    onHistoryClick = { sSlug, cSlug, cNum ->
                                        openReader(sSlug, cSlug, cNum)
                                    }
                                )
                            }

                            composable("settings") {
                                SettingsScreen(
                                    userDb = userDb,
                                    currentTheme = themeMode,
                                    onThemeChange = { next -> themeMode = next },
                                    onBackClick = { navController.popBackStack() },
                                    onOpenExtensions = { navController.navigate("extensions") }
                                )
                            }

                            composable("extensions") {
                                ExtensionsScreen(
                                    onBackClick = { navController.popBackStack() }
                                )
                            }
                        }

                        // Soft scrim so content fades under the floating nav bar
                        // instead of being cut off with a hard edge.
                        if (showBottomBar) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .height(28.dp)
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                Color.Transparent,
                                                MaterialTheme.colorScheme.background
                                            )
                                        )
                                    )
                            )
                        }
                    }
                }
            }
        }
    }
}
