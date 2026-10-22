package com.gabedev.mangako

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.ViewTreeObserver
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.gabedev.mangako.background.LibraryVolumeRefreshScheduler
import com.gabedev.mangako.background.RefreshLibraryVolumesWorker
import com.gabedev.mangako.backup.BackupManager
import com.gabedev.mangako.data.local.NavigationBarStyle
import com.gabedev.mangako.data.local.AppTheme
import com.gabedev.mangako.data.local.getAppearancePreferences
import com.gabedev.mangako.data.local.getBackupPreferences
import com.gabedev.mangako.data.local.getNavigationBarStyle
import com.gabedev.mangako.data.local.getNotificationPermissionRequested
import com.gabedev.mangako.data.local.migrateCatalogIntegrationDefaultToMangaKo
import com.gabedev.mangako.data.local.saveNotificationPermissionRequested
import com.gabedev.mangako.data.model.Manga
import com.gabedev.mangako.data.repository.LibraryRepository
import com.gabedev.mangako.data.repository.MangaDexRepository
import com.gabedev.mangako.data.repository.ShoppingRepository
import com.gabedev.mangako.ui.components.AppNavigationBar
import com.gabedev.mangako.ui.components.AppNavigationRail
import com.gabedev.mangako.ui.components.FloatingNavigationBarHeight
import com.gabedev.mangako.ui.components.DynamicTopBar
import com.gabedev.mangako.ui.screens.backup.BackupOnboardingScreen
import com.gabedev.mangako.ui.screens.collection.MangaCollection
import com.gabedev.mangako.ui.screens.detail.MangaDetail
import com.gabedev.mangako.ui.screens.search_list.MangaSearchScreen
import com.gabedev.mangako.ui.screens.settings.IntegrationSettingsScreen
import com.gabedev.mangako.ui.theme.MangaKōTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import android.content.Intent
import com.gabedev.mangako.updates.AppUpdateNotifications
import com.gabedev.mangako.updates.AppUpdatePromptHost

class MainActivity : AppCompatActivity() {
    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }
    private var startupSyncRefreshVersion by mutableIntStateOf(0)
    private var startupWorkStarted = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as MangaKoApplication
        if (intent?.action == AppUpdateNotifications.REVIEW_ACTION) app.updateManager.reviewAvailable()

        enableEdgeToEdge()
        // Keep the launch screen until the first frame can use the saved appearance.
        var appearanceReady = false
        val contentView = window.decorView
        contentView.viewTreeObserver.addOnPreDrawListener(object : ViewTreeObserver.OnPreDrawListener {
            override fun onPreDraw(): Boolean {
                if (appearanceReady) contentView.viewTreeObserver.removeOnPreDrawListener(this)
                return appearanceReady
            }
        })
        setContent {
            val appearanceFlow = remember { applicationContext.getAppearancePreferences() }
            val appearance by appearanceFlow.collectAsState(initial = null)
            val preferences = appearance ?: return@setContent
            val darkTheme = preferences.isDark(isSystemInDarkTheme())
            SideEffect {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT,
                    ) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(
                        android.graphics.Color.argb(0xe6, 0xff, 0xff, 0xff),
                        android.graphics.Color.argb(0x80, 0x1b, 0x1b, 0x1b),
                    ) { darkTheme },
                )
                appearanceReady = true
            }
            MangaKōTheme(
                darkTheme = darkTheme,
                dynamicColor = preferences.theme == AppTheme.DYNAMIC,
            ) {
                Surface(Modifier.fillMaxSize()) {
                    BackupStartupGate(
                        app = app,
                        startupSyncRefreshVersion = startupSyncRefreshVersion,
                        onReady = { startStartupWork(app) },
                    )
                    if (app.enableStartupWork) AppUpdatePromptHost(app.updateManager)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action == AppUpdateNotifications.REVIEW_ACTION) {
            (application as MangaKoApplication).updateManager.reviewAvailable()
        }
    }

    private fun startStartupWork(app: MangaKoApplication) {
        if (startupWorkStarted || !app.enableStartupWork) return
        startupWorkStarted = true
        requestNotificationPermissionIfNeeded()
        lifecycleScope.launch {
            applicationContext.migrateCatalogIntegrationDefaultToMangaKo()
            enqueueLibraryVolumeRefresh()
        }
    }

    private fun enqueueLibraryVolumeRefresh() {
        val request = LibraryVolumeRefreshScheduler.enqueue(applicationContext)
        Toast.makeText(
            this,
            getString(R.string.sync_started),
            Toast.LENGTH_SHORT,
        ).show()
        WorkManager.getInstance(applicationContext)
            .getWorkInfoByIdLiveData(request.id)
            .observe(this) { workInfo ->
                when (workInfo?.state) {
                    WorkInfo.State.SUCCEEDED -> showLibraryVolumeRefreshResult(workInfo)
                    WorkInfo.State.FAILED -> Toast.makeText(
                        this,
                        getString(R.string.sync_failed),
                        Toast.LENGTH_LONG,
                    ).show()

                    else -> Unit
                }
            }
    }

    private fun showLibraryVolumeRefreshResult(workInfo: WorkInfo) {
        val updatedCount = workInfo.outputData.getInt(
            RefreshLibraryVolumesWorker.KEY_UPDATED_COUNT,
            0,
        )
        val failedCount = workInfo.outputData.getInt(
            RefreshLibraryVolumesWorker.KEY_FAILED_COUNT,
            0,
        )
        val message = when {
            updatedCount > 0 && failedCount > 0 -> getString(
                R.string.sync_completed_with_updates_and_failures,
                updatedCount,
                failedCount,
            )

            updatedCount > 0 -> getString(R.string.sync_completed_with_updates, updatedCount)
            failedCount > 0 -> getString(
                R.string.sync_completed_no_updates_with_failures,
                failedCount
            )

            else -> getString(R.string.sync_completed_no_updates)
        }

        if (updatedCount > 0) {
            startupSyncRefreshVersion++
        }
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
        if (ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            return
        }

        lifecycleScope.launch {
            val alreadyRequested = applicationContext
                .getNotificationPermissionRequested()
                .first()
            if (!alreadyRequested) {
                applicationContext.saveNotificationPermissionRequested(true)
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }
}

@Composable
private fun BackupStartupGate(
    app: MangaKoApplication,
    startupSyncRefreshVersion: Int,
    onReady: () -> Unit,
) {
    val backupManager = remember(app) {
        app.appContainer.backupManager
            ?: BackupManager(app.applicationContext, app.appContainer.database)
    }
    var onboardingCompleted by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(app) {
        onboardingCompleted = if (app.enableStartupWork) {
            runCatching {
                app.applicationContext.getBackupPreferences().first().onboardingCompleted
            }.getOrDefault(false)
        } else {
            true
        }
    }

    when (onboardingCompleted) {
        null -> Box(Modifier.fillMaxSize())
        false -> BackupOnboardingScreen(
            backupManager = backupManager,
            onComplete = { onboardingCompleted = true },
        )

        true -> {
            LaunchedEffect(Unit) { onReady() }
            MainAppNavHost(
                navController = rememberNavController(),
                mangaRepository = app.appContainer.mangaRepository,
                localRepository = app.appContainer.localRepository,
                shoppingRepository = app.appContainer.shoppingRepository,
                backupManager = backupManager,
                startupSyncRefreshVersion = startupSyncRefreshVersion,
                modifier = Modifier,
            )
        }
    }
}

sealed class Screen(
    val route: String,
    val titleRes: Int,
    val icon: ImageVector,
) {
    data object UserCollection : Screen(
        "collection",
        R.string.nav_library,
        Icons.Outlined.Book
    )

    data object Explore : Screen(
        "explore",
        R.string.nav_explore,
        Icons.Outlined.Book
    )

    data object MangaDetail : Screen(
        "detail/{manga}",
        R.string.nav_details,
        Icons.Outlined.Star
    ) {
        fun createRoute(manga: Manga): String {
            val mangaJson = Json.encodeToString(manga)
            val encodedManga = Uri.encode(mangaJson)
            return "detail/$encodedManga"
        }
    }

    data object Settings : Screen(
        "settings",
        R.string.nav_settings,
        Icons.Outlined.Settings,
    )
}

@Composable
fun MainAppNavHost(
    navController: NavHostController,
    mangaRepository: MangaDexRepository,
    localRepository: LibraryRepository,
    shoppingRepository: ShoppingRepository,
    backupManager: BackupManager,
    startupSyncRefreshVersion: Int,
    modifier: Modifier
) {
    // Per-screen search query states
    var exploreSearchQuery by remember { mutableStateOf("") }
    var collectionSearchOpenRequest by remember { mutableIntStateOf(0) }
    var exploreSearchFocusRequest by remember { mutableIntStateOf(0) }
    var collectionSelectedVolumeCount by remember { mutableIntStateOf(0) }
    val context = LocalContext.current
    val useWideLayout = LocalConfiguration.current.screenWidthDp >= 600

    val itemsNavBar = listOf(Screen.UserCollection, Screen.Explore, Screen.Settings)
    val navigationBarStyle by context.getNavigationBarStyle()
        .collectAsState(initial = NavigationBarStyle.CLASSIC)
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    LaunchedEffect(currentRoute) {
        if (currentRoute != Screen.UserCollection.route) {
            collectionSelectedVolumeCount = 0
        }
    }
    val onNavigate: (Screen) -> Unit = { screen ->
        if (currentRoute == screen.route) {
            when (screen) {
                Screen.UserCollection -> collectionSearchOpenRequest++
                Screen.Explore -> exploreSearchFocusRequest++
                else -> Unit
            }
        } else {
            navController.navigate(screen.route) {
                popUpTo(navController.graph.startDestinationId) {
                    saveState = false
                }
                launchSingleTop = true
                restoreState = false
            }
        }
    }
    val navigationBarBottomInset = with(LocalDensity.current) {
        WindowInsets.navigationBars.getBottom(this).toDp()
    }
    val floatingNavigationHorizontalOffset by animateDpAsState(
        targetValue = if (collectionSelectedVolumeCount > 0) (-64).dp else 0.dp,
        label = "collectionVolumeActionsNavigationOffset",
    )
    val floatingNavigationBottomPadding = if (
        navigationBarStyle == NavigationBarStyle.FLOATING && !useWideLayout &&
        currentRoute != Screen.MangaDetail.route
    ) {
        96.dp + navigationBarBottomInset
    } else {
        0.dp
    }
    val screenTransitionDuration = 300
    val detailRoute = Screen.MangaDetail.route

    Scaffold(
        contentWindowInsets = androidx.compose.foundation.layout.WindowInsets(0.dp),
        modifier = modifier,
        topBar = {
            val currentRoute = navController
                .currentBackStackEntryAsState().value
                ?.destination
                ?.route

            if (currentRoute == Screen.MangaDetail.route) {
                // Don't show the top bar on the detail screen
                return@Scaffold
            }

            val isExplore = currentRoute == Screen.Explore.route
            if (!isExplore) {
                return@Scaffold
            }

            // Key on route so each screen gets its own search bar state
            key(currentRoute) {
                DynamicTopBar(
                    currentScreen = Screen.Explore,
                    alwaysShowSearchBar = true,
                    placeholderRes = R.string.search_placeholder,
                    initialQuery = exploreSearchQuery,
                    focusRequest = exploreSearchFocusRequest,
                    onDebouncedQuery = { query ->
                        exploreSearchQuery = query
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                )
            }
        },
        bottomBar = {
            if (
                useWideLayout || navigationBarStyle != NavigationBarStyle.CLASSIC ||
                currentRoute == Screen.MangaDetail.route
            ) {
                return@Scaffold
            }
            AppNavigationBar(
                style = navigationBarStyle,
                currentRoute = currentRoute,
                items = itemsNavBar,
                onNavigate = onNavigate,
            )
        }
    ) { innerPadding ->
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            if (useWideLayout && currentRoute != Screen.MangaDetail.route) {
                AppNavigationRail(
                    currentRoute = currentRoute,
                    items = itemsNavBar,
                    onNavigate = onNavigate,
                )
            }
            Box(Modifier.weight(1f).fillMaxHeight()) {
              Box(Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = Screen.UserCollection.route,
                modifier = Modifier.fillMaxSize(),
                enterTransition = {
                    val initialRoute = initialState.destination.route
                    val targetRoute = targetState.destination.route
                    val initialIndex = itemsNavBar.indexOfFirst { it.route == initialRoute }
                    val targetIndex = itemsNavBar.indexOfFirst { it.route == targetRoute }

                    when {
                        targetRoute == detailRoute -> slideIntoContainer(
                            towards = AnimatedContentTransitionScope.SlideDirection.Up,
                            animationSpec = tween(screenTransitionDuration),
                        )

                        initialIndex in 0..<targetIndex ->
                            slideIntoContainer(
                                towards = AnimatedContentTransitionScope.SlideDirection.Left,
                                animationSpec = tween(screenTransitionDuration),
                            )

                        initialIndex >= 0 && targetIndex < initialIndex ->
                            slideIntoContainer(
                                towards = AnimatedContentTransitionScope.SlideDirection.Right,
                                animationSpec = tween(screenTransitionDuration),
                            )

                        else -> EnterTransition.None
                    }
                },
                exitTransition = {
                    val initialRoute = initialState.destination.route
                    val targetRoute = targetState.destination.route
                    val initialIndex = itemsNavBar.indexOfFirst { it.route == initialRoute }
                    val targetIndex = itemsNavBar.indexOfFirst { it.route == targetRoute }

                    when {
                        targetRoute == detailRoute -> slideOutOfContainer(
                            towards = AnimatedContentTransitionScope.SlideDirection.Up,
                            animationSpec = tween(screenTransitionDuration),
                        )

                        initialIndex in 0..<targetIndex ->
                            slideOutOfContainer(
                                towards = AnimatedContentTransitionScope.SlideDirection.Left,
                                animationSpec = tween(screenTransitionDuration),
                            )

                        initialIndex >= 0 && targetIndex < initialIndex ->
                            slideOutOfContainer(
                                towards = AnimatedContentTransitionScope.SlideDirection.Right,
                                animationSpec = tween(screenTransitionDuration),
                            )

                        else -> ExitTransition.None
                    }
                },
                popEnterTransition = {
                    val initialRoute = initialState.destination.route
                    val targetRoute = targetState.destination.route
                    val initialIndex = itemsNavBar.indexOfFirst { it.route == initialRoute }
                    val targetIndex = itemsNavBar.indexOfFirst { it.route == targetRoute }

                    when {
                        initialRoute == detailRoute -> slideIntoContainer(
                            towards = AnimatedContentTransitionScope.SlideDirection.Down,
                            animationSpec = tween(screenTransitionDuration),
                        )

                        initialIndex >= 0 && targetIndex < initialIndex ->
                            slideIntoContainer(
                                towards = AnimatedContentTransitionScope.SlideDirection.Right,
                                animationSpec = tween(screenTransitionDuration),
                            )

                        initialIndex in 0..<targetIndex ->
                            slideIntoContainer(
                                towards = AnimatedContentTransitionScope.SlideDirection.Left,
                                animationSpec = tween(screenTransitionDuration),
                            )

                        else -> EnterTransition.None
                    }
                },
                popExitTransition = {
                    val initialRoute = initialState.destination.route
                    val targetRoute = targetState.destination.route
                    val initialIndex = itemsNavBar.indexOfFirst { it.route == initialRoute }
                    val targetIndex = itemsNavBar.indexOfFirst { it.route == targetRoute }

                    when {
                        initialRoute == detailRoute -> slideOutOfContainer(
                            towards = AnimatedContentTransitionScope.SlideDirection.Down,
                            animationSpec = tween(screenTransitionDuration),
                        )

                        initialIndex >= 0 && targetIndex < initialIndex ->
                            slideOutOfContainer(
                                towards = AnimatedContentTransitionScope.SlideDirection.Right,
                                animationSpec = tween(screenTransitionDuration),
                            )

                        initialIndex in 0..<targetIndex ->
                            slideOutOfContainer(
                                towards = AnimatedContentTransitionScope.SlideDirection.Left,
                                animationSpec = tween(screenTransitionDuration),
                            )

                        else -> ExitTransition.None
                    }
                },
            ) {
                // 2.0 HomeScreen
                composable(Screen.UserCollection.route) {
                    MangaCollection(
                        repository = localRepository,
                        contentBottomPadding = floatingNavigationBottomPadding,
                        startupSyncRefreshVersion = startupSyncRefreshVersion,
                        openSearchRequest = collectionSearchOpenRequest,
                        onOpenSearchRequestHandled = { collectionSearchOpenRequest = 0 },
                        onVolumeSelectionCountChange = { count ->
                            collectionSelectedVolumeCount = count
                        },
                        onMangaClick = { manga ->
                            navController.navigate(
                                Screen.MangaDetail.createRoute(
                                    manga = manga
                                )
                            ) {
                                launchSingleTop = true
                            }
                        },
                        onExploreSearch = { query ->
                            exploreSearchQuery = query
                            navController.navigate(Screen.Explore.route) {
                                popUpTo(navController.graph.startDestinationId) {
                                    saveState = false
                                }
                                launchSingleTop = true
                                restoreState = false
                            }
                        },
                    )
                }

                // 2.1 MangaSearchScreen
                composable(Screen.Explore.route) {
                    MangaSearchScreen(
                        apiRepository = mangaRepository,
                        searchQuery = exploreSearchQuery,
                        contentBottomPadding = floatingNavigationBottomPadding,
                        onResultClick = { manga ->
                            navController.navigate(
                                Screen.MangaDetail.createRoute(
                                    manga = manga
                                )
                            ) {
                                launchSingleTop = true
                            }
                        },
                    )
                }

                composable(Screen.Settings.route) {
                    IntegrationSettingsScreen(
                        backupManager = backupManager,
                        contentBottomPadding = floatingNavigationBottomPadding,
                    )
                }

                // 2.2 DetailScreen (receives the ID as an argument)
                composable(
                    Screen.MangaDetail.route,
                    arguments = listOf(
                        navArgument("manga") { type = NavType.StringType },
                    )
                ) { backStackEntry ->
                    val mangaJson =
                        backStackEntry.arguments?.getString("manga") ?: "{}"

                    MangaDetail(
                        manga = Json.decodeFromString<Manga>(mangaJson),
                        apiRepository = mangaRepository,
                        localRepository = localRepository,
                        shoppingRepository = shoppingRepository,
                        backStackEntry = backStackEntry
                    )
                }
            }

            if (
                navigationBarStyle == NavigationBarStyle.FLOATING && !useWideLayout &&
                currentRoute != Screen.MangaDetail.route
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(144.dp)
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.35f to Color.Black.copy(alpha = 0.1f),
                                0.6f to Color.Black.copy(alpha = 0.4f),
                                1f to Color.Black.copy(alpha = 0.9f),
                            ),
                        ),
                )
            }

            if (
                navigationBarStyle == NavigationBarStyle.FLOATING && !useWideLayout &&
                currentRoute != Screen.MangaDetail.route
            ) {
                AppNavigationBar(
                    style = navigationBarStyle,
                    currentRoute = currentRoute,
                    items = itemsNavBar,
                    onNavigate = onNavigate,
                    compact = collectionSelectedVolumeCount > 0,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .offset(x = floatingNavigationHorizontalOffset),
                )
                if (
                    currentRoute == Screen.UserCollection.route &&
                    collectionSelectedVolumeCount > 0
                ) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .navigationBarsPadding()
                            .padding(end = 80.dp, bottom = 12.dp)
                            .size(FloatingNavigationBarHeight),
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        tonalElevation = 4.dp,
                        shadowElevation = 6.dp,
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(collectionSelectedVolumeCount.toString())
                        }
                    }
                }
            }
              }
            }
        }
    }
}
