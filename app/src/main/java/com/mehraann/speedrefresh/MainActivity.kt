package com.mehraann.speedrefresh

import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mehraann.speedrefresh.data.AppPreferences
import com.mehraann.speedrefresh.data.BackendStatus
import com.mehraann.speedrefresh.data.RefreshRateController
import com.mehraann.speedrefresh.data.ThemeMode
import com.mehraann.speedrefresh.ui.component.FrostedBottomBar
import com.mehraann.speedrefresh.ui.component.NavTabItem
import com.mehraann.speedrefresh.ui.screen.HomeScreen
import com.mehraann.speedrefresh.ui.screen.SettingsScreen
import com.mehraann.speedrefresh.ui.theme.SpeedRefreshTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import rikka.shizuku.Shizuku

class MainActivity : ComponentActivity() {

    private lateinit var controller: RefreshRateController
    private lateinit var prefs: AppPreferences

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        controller = RefreshRateController(this)
        prefs = AppPreferences(this)

        setContent {
            SpeedRefreshApp(
                controller = controller,
                prefs = prefs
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
    prefs: AppPreferences
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current
    val pagerState = rememberPagerState(pageCount = { 2 })

    var displayInfo by remember { mutableStateOf(controller.queryDisplayInfo()) }
    var backendStatus by remember { mutableStateOf(BackendStatus()) }
    var backendMode by remember { mutableStateOf(prefs.backendMode) }
    var themeMode by remember { mutableStateOf(prefs.themeMode) }
    var selectedRate by remember {
        val saved = prefs.lastSelectedRate
        mutableIntStateOf(if (saved > 0) saved else displayInfo.activeRate)
    }

    fun refreshStateAsync() {
        displayInfo = controller.queryDisplayInfo()
        scope.launch {
            backendStatus = controller.checkBackendStatus()
        }
    }

    LaunchedEffect(Unit) {
        backendStatus = controller.checkBackendStatus()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshStateAsync()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        val shizukuListener = Shizuku.OnRequestPermissionResultListener { _, grantResult ->
            if (grantResult == PackageManager.PERMISSION_GRANTED) {
                refreshStateAsync()
            }
        }
        try {
            Shizuku.addRequestPermissionResultListener(shizukuListener)
        } catch (_: Exception) {
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            try {
                Shizuku.removeRequestPermissionResultListener(shizukuListener)
            } catch (_: Exception) {
            }
        }
    }

    val navItems = remember {
        listOf(
            NavTabItem(
                label = "Home",
                selectedIcon = Icons.Filled.Home,
                unselectedIcon = Icons.Outlined.Home
            ),
            NavTabItem(
                label = "Settings",
                selectedIcon = Icons.Filled.Settings,
                unselectedIcon = Icons.Outlined.Settings
            )
        )
    }

    SpeedRefreshTheme(themeMode = themeMode) {
        Box(modifier = Modifier.fillMaxSize()) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                beyondViewportPageCount = 1
            ) { page ->
                if (page == 0) {
                    HomeScreen(
                        displayInfo = displayInfo,
                        selectedRate = selectedRate,
                        backendMode = backendMode,
                        backendStatus = backendStatus,
                        onSelectRate = { rate ->
                            selectedRate = rate
                            prefs.lastSelectedRate = rate
                            scope.launch {
                                val result = controller.applyRefreshRate(
                                    rate = rate,
                                    systemRates = displayInfo.systemRates,
                                    backend = backendMode
                                )
                                delay(120L)
                                displayInfo = controller.queryDisplayInfo()
                                if (result.isFailure) {
                                    snackbarHostState.showSnackbar(
                                        result.exceptionOrNull()?.message ?: "Failed to apply $rate Hz"
                                    )
                                }
                            }
                        },
                        onOpenSettings = {
                            scope.launch {
                                pagerState.animateScrollToPage(1)
                            }
                        }
                    )
                } else {
                    SettingsScreen(
                        backendMode = backendMode,
                        backendStatus = backendStatus,
                        themeMode = themeMode,
                        modeCount = displayInfo.modeCount,
                        onSelectBackend = { mode ->
                            backendMode = mode
                            prefs.backendMode = mode
                            refreshStateAsync()
                        },
                        onRequestShizuku = {
                            controller.requestShizukuPermission()
                        },
                        onCycleTheme = {
                            val entries = ThemeMode.entries
                            val next = entries[(entries.indexOf(themeMode) + 1) % entries.size]
                            themeMode = next
                            prefs.themeMode = next
                        },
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
