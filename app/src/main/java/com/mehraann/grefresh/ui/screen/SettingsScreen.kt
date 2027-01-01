package com.mehraann.grefresh.ui.screen

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Adb
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mehraann.grefresh.BuildConfig
import com.mehraann.grefresh.data.BackendMode
import com.mehraann.grefresh.data.BackendStatus
import com.mehraann.grefresh.data.ThemeMode
import com.mehraann.grefresh.ui.component.SegmentedColumn
import com.mehraann.grefresh.ui.component.SegmentedItem
import com.mehraann.grefresh.ui.component.SegmentedSwitchItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    backendMode: BackendMode,
    backendStatus: BackendStatus,
    hapticEnabled: Boolean,
    themeMode: ThemeMode,
    modeCount: Int,
    bottomPadding: PaddingValues,
    onSelectBackend: (BackendMode) -> Unit,
    onRequestShizuku: () -> Unit,
    onToggleHaptic: (Boolean) -> Unit,
    onCycleTheme: () -> Unit,
    onResetDefault: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Settings",
                        fontWeight = FontWeight.SemiBold
                    )
                },
                scrollBehavior = scrollBehavior
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            SegmentedColumn(
                title = "Privilege Backend",
                items = listOf(
                    { shape ->
                        SegmentedItem(
                            title = "Root (su)",
                            subtitle = if (backendStatus.hasRoot) {
                                "Root access available"
                            } else {
                                "Root binary not detected or denied"
                            },
                            shape = shape,
                            icon = Icons.Filled.AdminPanelSettings,
                            trailing = {
                                RadioButton(
                                    selected = backendMode == BackendMode.ROOT,
                                    onClick = { onSelectBackend(BackendMode.ROOT) }
                                )
                            },
                            onClick = { onSelectBackend(BackendMode.ROOT) }
                        )
                    },
                    { shape ->
                        val shizukuSubtitle = when {
                            !backendStatus.shizukuRunning -> "Shizuku service not running"
                            !backendStatus.shizukuGranted -> "Running, tap to grant permission"
                            else -> "Shizuku connected and authorized"
                        }
                        SegmentedItem(
                            title = "Shizuku",
                            subtitle = shizukuSubtitle,
                            shape = shape,
                            icon = Icons.Filled.Security,
                            trailing = {
                                RadioButton(
                                    selected = backendMode == BackendMode.SHIZUKU,
                                    onClick = {
                                        onSelectBackend(BackendMode.SHIZUKU)
                                        if (backendStatus.shizukuRunning && !backendStatus.shizukuGranted) {
                                            onRequestShizuku()
                                        }
                                    }
                                )
                            },
                            onClick = {
                                onSelectBackend(BackendMode.SHIZUKU)
                                if (backendStatus.shizukuRunning && !backendStatus.shizukuGranted) {
                                    onRequestShizuku()
                                }
                            }
                        )
                    },
                    { shape ->
                        val adbSubtitle = when {
                            backendStatus.hasWriteSecureSettings -> "WRITE_SECURE_SETTINGS granted"
                            backendStatus.canWriteSettings -> "Modify System Settings granted"
                            else -> "Tap to allow Modify System Settings"
                        }
                        SegmentedItem(
                            title = "ADB / System Settings",
                            subtitle = adbSubtitle,
                            shape = shape,
                            icon = Icons.Filled.Adb,
                            trailing = {
                                RadioButton(
                                    selected = backendMode == BackendMode.ADB,
                                    onClick = {
                                        onSelectBackend(BackendMode.ADB)
                                        if (!backendStatus.canWriteSettings && !backendStatus.hasWriteSecureSettings) {
                                            openWriteSettingsPage(context)
                                        }
                                    }
                                )
                            },
                            onClick = {
                                onSelectBackend(BackendMode.ADB)
                                if (!backendStatus.canWriteSettings && !backendStatus.hasWriteSecureSettings) {
                                    openWriteSettingsPage(context)
                                }
                            }
                        )
                    },
                    { shape ->
                        val grantCmd =
                            "adb shell pm grant ${context.packageName} android.permission.WRITE_SECURE_SETTINGS"
                        SegmentedItem(
                            title = "Copy ADB Grant Command",
                            subtitle = grantCmd,
                            shape = shape,
                            icon = Icons.Filled.ContentCopy,
                            onClick = {
                                val clipboard =
                                    context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                clipboard.setPrimaryClip(ClipData.newPlainText("adb_grant", grantCmd))
                                onShowMessage("Copied ADB grant command")
                            }
                        )
                    }
                )
            )

            SegmentedColumn(
                title = "Preferences",
                items = listOf(
                    { shape ->
                        SegmentedSwitchItem(
                            title = "Haptic Feedback",
                            subtitle = "Vibrate when selecting a refresh rate",
                            checked = hapticEnabled,
                            shape = shape,
                            icon = Icons.Filled.Vibration,
                            onCheckedChange = onToggleHaptic
                        )
                    },
                    { shape ->
                        SegmentedItem(
                            title = "Theme",
                            subtitle = when (themeMode) {
                                ThemeMode.SYSTEM -> "Follow system"
                                ThemeMode.LIGHT -> "Light"
                                ThemeMode.DARK -> "Dark"
                                ThemeMode.AMOLED -> "AMOLED Black"
                            },
                            shape = shape,
                            icon = Icons.Filled.Palette,
                            onClick = onCycleTheme
                        )
                    },
                    { shape ->
                        SegmentedItem(
                            title = "Reset to System Default",
                            subtitle = "Clear peak and min refresh rate overrides",
                            shape = shape,
                            icon = Icons.Filled.RestartAlt,
                            onClick = onResetDefault
                        )
                    }
                )
            )

            SegmentedColumn(
                title = "About",
                items = listOf(
                    { shape ->
                        SegmentedItem(
                            title = "Speed Refresh",
                            subtitle = "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                            shape = shape,
                            icon = Icons.Filled.Info
                        )
                    },
                    { shape ->
                        SegmentedItem(
                            title = "Display Modes",
                            subtitle = "$modeCount hardware display modes reported",
                            shape = shape,
                            icon = Icons.Filled.Layers
                        )
                    }
                )
            )

            Spacer(modifier = Modifier.height(bottomPadding.calculateBottomPadding() + 12.dp))
        }
    }
}

private fun openWriteSettingsPage(context: Context) {
    try {
        val intent = Intent(
            Settings.ACTION_MANAGE_WRITE_SETTINGS,
            Uri.parse("package:${context.packageName}")
        )
        context.startActivity(intent)
    } catch (_: Exception) {
    }
}
