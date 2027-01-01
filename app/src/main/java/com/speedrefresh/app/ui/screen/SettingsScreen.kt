package com.speedrefresh.app.ui.screen

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import com.speedrefresh.app.BuildConfig
import com.speedrefresh.app.data.BackendMode
import com.speedrefresh.app.data.BackendStatus
import com.speedrefresh.app.data.PaletteStyle
import com.speedrefresh.app.data.ThemeMode
import com.speedrefresh.app.ui.component.AppIcons
import com.speedrefresh.app.ui.component.SegmentedColumn
import com.speedrefresh.app.ui.component.SegmentedItem

private const val REPO_URL = "https://github.com/sheikhmehraann/Speed-Refresh"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    backendMode: BackendMode,
    backendStatus: BackendStatus,
    themeMode: ThemeMode,
    paletteStyle: PaletteStyle,
    cardCornerRadius: Int,
    modeCount: Int,
    onSelectBackend: (BackendMode) -> Unit,
    onRequestShizuku: () -> Unit,
    onOpenTheme: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
                windowInsets = WindowInsets.safeDrawing.only(
                    WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                ),
                scrollBehavior = scrollBehavior
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing.only(
            WindowInsetsSides.Top + WindowInsetsSides.Horizontal
        )
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(13.dp)
        ) {

            SegmentedColumn(
                title = "Privilege Backend",
                outerCornerDp = cardCornerRadius,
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
                            icon = AppIcons.Terminal,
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
                            icon = AppIcons.Shield,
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
                            icon = AppIcons.Layers,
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
                        val transsionSubtitle = when {
                            !backendStatus.transsionBinderAvailable -> "Display binder service unavailable"
                            backendStatus.accessibilityEnabled -> "Binder ready, Accessibility active"
                            else -> "Binder ready, enable Accessibility for per-app"
                        }
                        SegmentedItem(
                            title = "Transsion No-Root",
                            subtitle = transsionSubtitle,
                            shape = shape,
                            icon = AppIcons.Speed,
                            trailing = {
                                RadioButton(
                                    selected = backendMode == BackendMode.TRANSSION,
                                    onClick = { onSelectBackend(BackendMode.TRANSSION) }
                                )
                            },
                            onClick = { onSelectBackend(BackendMode.TRANSSION) }
                        )
                    },
                    { shape ->
                        SegmentedItem(
                            title = "Accessibility Service",
                            subtitle = if (backendStatus.accessibilityEnabled) {
                                "Enabled for foreground per-app control"
                            } else {
                                "Tap to enable in Accessibility Settings"
                            },
                            shape = shape,
                            icon = AppIcons.Shield,
                            trailing = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null
                                )
                            },
                            onClick = { openAccessibilitySettings(context) }
                        )
                    },
                    { shape ->
                        val grantCmd =
                            "adb shell pm grant ${context.packageName} android.permission.WRITE_SECURE_SETTINGS"
                        SegmentedItem(
                            title = "Copy ADB Grant Command",
                            subtitle = grantCmd,
                            shape = shape,
                            icon = AppIcons.Copy,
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
                title = "Personalization",
                outerCornerDp = cardCornerRadius,
                items = listOf(
                    { shape ->
                        SegmentedItem(
                            title = "Theme",
                            subtitle = "${themeMode.label} / ${paletteStyle.label}",
                            shape = shape,
                            icon = AppIcons.Palette,
                            trailing = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null
                                )
                            },
                            onClick = onOpenTheme
                        )
                    }
                )
            )

            SegmentedColumn(
                title = "About",
                outerCornerDp = cardCornerRadius,
                items = listOf(
                    { shape ->
                        SegmentedItem(
                            title = "Speed Refresh",
                            subtitle = "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                            shape = shape,
                            icon = Icons.Filled.Info,
                            trailing = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null
                                )
                            },
                            onClick = { openRepoUrl(context) }
                        )
                    },
                    { shape ->
                        SegmentedItem(
                            title = "Display Modes",
                            subtitle = "$modeCount hardware display modes reported",
                            shape = shape,
                            icon = AppIcons.Layers
                        )
                    }
                )
            )

            Spacer(
                modifier = Modifier.height(
                    104.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                )
            )
        }
    }
}

private fun openAccessibilitySettings(context: Context) {
    try {
        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        context.startActivity(intent)
    } catch (_: Exception) {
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

private fun openRepoUrl(context: Context) {
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(REPO_URL))
        context.startActivity(intent)
    } catch (_: Exception) {
    }
}
