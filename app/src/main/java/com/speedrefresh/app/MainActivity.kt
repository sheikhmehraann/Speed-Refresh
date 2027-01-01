package com.speedrefresh.app

import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.speedrefresh.app.data.AppPreferences
import com.speedrefresh.app.data.BackendStatus
import com.speedrefresh.app.data.InstalledAppInfo
import com.speedrefresh.app.data.PerAppStore
import com.speedrefresh.app.data.RefreshRateController
import com.speedrefresh.app.service.RefreshAccessibilityService
import com.speedrefresh.app.ui.component.FrostedBottomBar
import com.speedrefresh.app.ui.component.NavTabItem
import com.speedrefresh.app.ui.screen.AppsScreen
import com.speedrefresh.app.ui.screen.HomeScreen
import com.speedrefresh.app.ui.screen.SettingsScreen
import com.speedrefresh.app.ui.screen.ThemeScreen
import com.speedrefresh.app.ui.theme.SpeedRefreshTheme
import kotlinx.coroutines.launch
import rikka.shizuku.Shizuku

class MainActivity : ComponentActivity() {

    private lateinit var controller: RefreshRateController
    private lateinit var prefs: AppPreferences
    private lateinit var perAppStore: PerAppStore

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        controller = RefreshRateController(this)
        prefs = AppPreferences(this)
        perAppStore = PerAppStore(this)

        setContent {
            SpeedRefreshApp(
                controller = controller,
                prefs = prefs,
                perAppStore = perAppStore
            )
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        controller.release()
    }
}

@Composable
private fun SpeedRefreshApp(
    controller: RefreshRateController,
    prefs: AppPreferences,
    perAppStore: PerAppStore
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val pagerState = rememberPagerState(pageCount = { 3 })
    val backdropLayer = rememberGraphicsLayer()

    var showThemeScreen by rememberSaveable { mutableStateOf(false) }
    var displayInfo by remember { mutableStateOf(controller.queryDisplayInfo()) }
    var backendStatus by remember { mutableStateOf(BackendStatus()) }
    var installedApps by remember { mutableStateOf<List<InstalledAppInfo>>(emptyList()) }
    var perAppRates by remember { mutableStateOf(perAppStore.getAll()) }
    var backendMode by remember { mutableStateOf(prefs.backendMode) }
    var themeMode by remember { mutableStateOf(prefs.themeMode) }
    var keyColor by remember { mutableIntStateOf(prefs.keyColor) }
    var paletteStyle by remember { mutableStateOf(prefs.paletteStyle) }
    var floatingBottomBar by remember { mutableStateOf(prefs.floatingBottomBar) }
    var cardCornerRadius by remember { mutableIntStateOf(prefs.cardCornerRadius) }
    var selectedRate by remember { mutableIntStateOf(displayInfo.activeRate) }

    fun refreshStateAsync() {
        val info = controller.queryDisplayInfo()
        displayInfo = info
        selectedRate = info.activeRate
        scope.launch {
            backendStatus = controller.checkBackendStatus()
        }
    }

    LaunchedEffect(Unit) {
        backendStatus = controller.checkBackendStatus()
        installedApps = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            PerAppStore.queryLaunchableApps(context)
        }
    }

    DisposableEffect(lifecycleOwner) {
        controller.registerDisplayListener { updated ->
            displayInfo = updated
            selectedRate = updated.activeRate
        }
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshStateAsync()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        val shizukuPermListener = Shizuku.OnRequestPermissionResultListener { _, grantResult ->
            if (grantResult == PackageManager.PERMISSION_GRANTED) {
                refreshStateAsync()
            }
        }
        val binderReceivedListener = Shizuku.OnBinderReceivedListener {
            refreshStateAsync()
        }
        val binderDeadListener = Shizuku.OnBinderDeadListener {
            refreshStateAsync()
        }
        try {
            Shizuku.addRequestPermissionResultListener(shizukuPermListener)
            Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
            Shizuku.addBinderDeadListener(binderDeadListener)
        } catch (_: Exception) {
        }

        onDispose {
            controller.unregisterDisplayListener()
            lifecycleOwner.lifecycle.removeObserver(observer)
            try {
                Shizuku.removeRequestPermissionResultListener(shizukuPermListener)
                Shizuku.removeBinderReceivedListener(binderReceivedListener)
                Shizuku.removeBinderDeadListener(binderDeadListener)
            } catch (_: Exception) {
            }
        }
    }

    BackHandler(enabled = showThemeScreen) {
        showThemeScreen = false
    }

    val navItems = remember {
        listOf(
            NavTabItem(
                label = "Home",
                selectedIcon = Icons.Filled.Home,
                unselectedIcon = Icons.Filled.Home
            ),
            NavTabItem(
                label = "Apps",
                selectedIcon = Icons.Filled.Apps,
                unselectedIcon = Icons.Filled.Apps
            ),
            NavTabItem(
                label = "Settings",
                selectedIcon = Icons.Filled.Settings,
                unselectedIcon = Icons.Filled.Settings
            )
        )
    }

    SpeedRefreshTheme(
        themeMode = themeMode,
        keyColor = keyColor,
        paletteStyle = paletteStyle
    ) {
        AnimatedContent(
            targetState = showThemeScreen,
            transitionSpec = {
                if (targetState) {
                    (slideInHorizontally { it / 3 } + fadeIn()) togetherWith
                        (slideOutHorizontally { -it / 4 } + fadeOut())
                } else {
                    (slideInHorizontally { -it / 3 } + fadeIn()) togetherWith
                        (slideOutHorizontally { it / 4 } + fadeOut())
                }
            },
            label = "screenNav"
        ) { inTheme ->
            if (inTheme) {
                ThemeScreen(
                    themeMode = themeMode,
                    keyColor = keyColor,
                    paletteStyle = paletteStyle,
                    floatingBottomBar = floatingBottomBar,
                    cardCornerRadius = cardCornerRadius,
                    onSelectThemeMode = { mode ->
                        themeMode = mode
                        prefs.themeMode = mode
                    },
                    onSelectKeyColor = { color ->
                        keyColor = color
                        prefs.keyColor = color
                    },
                    onSelectPaletteStyle = { style ->
                        paletteStyle = style
                        prefs.paletteStyle = style
                    },
                    onToggleFloatingBar = { floating ->
                        floatingBottomBar = floating
                        prefs.floatingBottomBar = floating
                    },
                    onChangeCornerRadius = { radius ->
                        cardCornerRadius = radius
                        prefs.cardCornerRadius = radius
                    },
                    onBack = { showThemeScreen = false }
                )
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .fillMaxSize()
                            .drawWithContent {
                                backdropLayer.record {
                                    this@drawWithContent.drawContent()
                                }
                                drawLayer(backdropLayer)
                            },
                        beyondViewportPageCount = 1
                    ) { page ->
                        if (page == 0) {
                            HomeScreen(
                                displayInfo = displayInfo,
                                selectedRate = selectedRate,
                                backendMode = backendMode,
                                backendStatus = backendStatus,
                                cardCornerRadius = cardCornerRadius,
                                onSelectRate = { rate ->
                                    selectedRate = rate
                                    scope.launch {
                                        val result = controller.applyRefreshRate(
                                            rate = rate,
                                            systemRates = displayInfo.systemRates,
                                            backend = backendMode
                                        )
                                        if (result.isFailure) {
                                            snackbarHostState.showSnackbar(
                                                result.exceptionOrNull()?.message
                                                    ?: "Failed to apply $rate Hz"
                                            )
                                        }
                                    }
                                },
                                onOpenSettings = {
                                    scope.launch {
                                        pagerState.animateScrollToPage(2)
                                    }
                                }
                            )
                        } else if (page == 1) {
                            AppsScreen(
                                apps = installedApps,
                                perAppRates = perAppRates,
                                supportedRates = displayInfo.displayRates,
                                accessibilityEnabled = backendStatus.accessibilityEnabled,
                                cardCornerRadius = cardCornerRadius,
                                onSetAppRate = { pkg, rate ->
                                    perAppStore.setRate(pkg, rate)
                                    perAppRates = perAppStore.getAll()
                                    RefreshAccessibilityService.requestReapply()
                                }
                            )
                        } else {
                            SettingsScreen(
                                backendMode = backendMode,
                                backendStatus = backendStatus,
                                themeMode = themeMode,
                                paletteStyle = paletteStyle,
                                cardCornerRadius = cardCornerRadius,
                                modeCount = displayInfo.modeCount,
                                onSelectBackend = { mode ->
                                    backendMode = mode
                                    prefs.backendMode = mode
                                    refreshStateAsync()
                                },
                                onRequestShizuku = {
                                    controller.requestShizukuPermission()
                                },
                                onOpenTheme = { showThemeScreen = true },
                                onShowMessage = { msg ->
                                    scope.launch {
                                        snackbarHostState.showSnackbar(msg)
                                    }
                                }
                            )
                        }
                    }

                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(bottom = 88.dp, start = 16.dp, end = 16.dp)
                    )

                    FrostedBottomBar(
                        items = navItems,
                        selectedIndex = pagerState.currentPage,
                        floating = floatingBottomBar,
                        backdropLayer = backdropLayer,
                        onSelect = { index ->
                            scope.launch {
                                pagerState.animateScrollToPage(index)
                            }
                        },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
            }
        }
    }
}
