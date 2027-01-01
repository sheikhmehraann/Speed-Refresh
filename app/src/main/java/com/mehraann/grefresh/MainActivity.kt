package com.mehraann.grefresh

import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.mehraann.grefresh.data.AppPreferences
import com.mehraann.grefresh.data.BackendMode
import com.mehraann.grefresh.data.RefreshRateController
import com.mehraann.grefresh.data.ThemeMode
import com.mehraann.grefresh.ui.screen.HomeScreen
import com.mehraann.grefresh.ui.screen.SettingsScreen
import com.mehraann.grefresh.ui.theme.SpeedRefreshTheme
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
                prefs = prefs,
                onHaptic = { triggerHaptic() }
            )
        }
    }

    private fun triggerHaptic() {
        if (!prefs.hapticEnabled) return
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(VIBRATOR_SERVICE) as? Vibrator
        }
        vibrator?.vibrate(VibrationEffect.createOneShot(15L, VibrationEffect.DEFAULT_AMPLITUDE))
    }
}

@Composable
private fun SpeedRefreshApp(
    controller: RefreshRateController,
    prefs: AppPreferences,
    onHaptic: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val lifecycleOwner = LocalLifecycleOwner.current

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var displayInfo by remember { mutableStateOf(controller.queryDisplayInfo()) }
    var backendStatus by remember { mutableStateOf(controller.checkBackendStatus()) }
    var backendMode by remember { mutableStateOf(prefs.backendMode) }
    var themeMode by remember { mutableStateOf(prefs.themeMode) }
    var hapticEnabled by remember { mutableStateOf(prefs.hapticEnabled) }
    var selectedRate by remember {
        val saved = prefs.lastSelectedRate
        mutableIntStateOf(if (saved > 0) saved else displayInfo.activeRate)
    }

    fun refreshState() {
        displayInfo = controller.queryDisplayInfo()
        backendStatus = controller.checkBackendStatus()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        val shizukuListener = Shizuku.OnRequestPermissionResultListener { _, grantResult ->
            if (grantResult == PackageManager.PERMISSION_GRANTED) {
                backendStatus = controller.checkBackendStatus()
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

    SpeedRefreshTheme(themeMode = themeMode) {
        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    NavigationBarItem(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        icon = {
                            Icon(
                                imageVector = if (selectedTab == 0) Icons.Filled.Home else Icons.Outlined.Home,
                                contentDescription = "Home"
                            )
                        },
                        label = {
                            Text("Home", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    )
                    NavigationBarItem(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        icon = {
                            Icon(
                                imageVector = if (selectedTab == 1) Icons.Filled.Settings else Icons.Outlined.Settings,
                                contentDescription = "Settings"
                            )
                        },
                        label = {
                            Text("Settings", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    )
                }
            }
        ) { bottomPadding ->
            if (selectedTab == 0) {
                HomeScreen(
                    displayInfo = displayInfo,
                    selectedRate = selectedRate,
                    backendMode = backendMode,
                    backendStatus = backendStatus,
                    bottomPadding = bottomPadding,
                    onSelectRate = { rate ->
                        onHaptic()
                        selectedRate = rate
                        prefs.lastSelectedRate = rate
                        scope.launch {
                            val result = controller.applyRefreshRate(
                                rate = rate,
                                systemRates = displayInfo.systemRates,
                                backend = backendMode
                            )
                            refreshState()
                            if (result.isFailure) {
                                snackbarHostState.showSnackbar(
                                    result.exceptionOrNull()?.message ?: "Failed to apply $rate Hz"
                                )
                            } else {
                                snackbarHostState.showSnackbar("Applied $rate Hz")
                            }
                        }
                    },
                    onRefresh = { refreshState() },
                    onOpenSettings = { selectedTab = 1 }
                )
            } else {
                SettingsScreen(
                    backendMode = backendMode,
                    backendStatus = backendStatus,
                    hapticEnabled = hapticEnabled,
                    themeMode = themeMode,
                    modeCount = displayInfo.modeCount,
                    bottomPadding = bottomPadding,
                    onSelectBackend = { mode ->
                        backendMode = mode
                        prefs.backendMode = mode
                        refreshState()
                    },
                    onRequestShizuku = {
                        controller.requestShizukuPermission()
                    },
                    onToggleHaptic = { enabled ->
                        hapticEnabled = enabled
                        prefs.hapticEnabled = enabled
                    },
                    onCycleTheme = {
                        val entries = ThemeMode.entries
                        val next = entries[(entries.indexOf(themeMode) + 1) % entries.size]
                        themeMode = next
                        prefs.themeMode = next
                    },
                    onResetDefault = {
                        scope.launch {
                            val result = controller.resetToDefault(backendMode)
                            refreshState()
                            if (result.isFailure) {
                                snackbarHostState.showSnackbar(
                                    result.exceptionOrNull()?.message ?: "Failed to reset"
                                )
                            } else {
                                snackbarHostState.showSnackbar("Reset to system default")
                            }
                        }
                    },
                    onShowMessage = { msg ->
                        scope.launch {
                            snackbarHostState.showSnackbar(msg)
                        }
                    }
                )
            }
        }
    }
}
