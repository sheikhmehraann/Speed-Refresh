package com.speedrefresh.app.ui.screen

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.speedrefresh.app.data.BackendMode
import com.speedrefresh.app.data.BackendStatus
import com.speedrefresh.app.data.DisplayRefreshInfo
import com.speedrefresh.app.ui.component.AppIcons
import com.speedrefresh.app.ui.component.SegmentedColumn
import com.speedrefresh.app.ui.component.SegmentedItem
import com.speedrefresh.app.ui.component.StatusTag

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    displayInfo: DisplayRefreshInfo,
    selectedRate: Int,
    backendMode: BackendMode,
    backendStatus: BackendStatus,
    cardCornerRadius: Int,
    onSelectRate: (Int) -> Unit,
    onOpenSettings: () -> Unit
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())

    val backendReady = when (backendMode) {
        BackendMode.ROOT -> backendStatus.hasRoot
        BackendMode.SHIZUKU -> backendStatus.shizukuRunning && backendStatus.shizukuGranted
        BackendMode.ADB -> backendStatus.canWriteSettings || backendStatus.hasWriteSecureSettings
    }

    val backendLabel = when (backendMode) {
        BackendMode.ROOT -> "ROOT"
        BackendMode.SHIZUKU -> "SHIZUKU"
        BackendMode.ADB -> "ADB"
    }

    val statusContainerColor = if (backendReady) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.errorContainer
    }
    val statusContentColor = MaterialTheme.colorScheme.contentColorFor(statusContainerColor)

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        topBar = {
            LargeTopAppBar(
                title = {
                    Text(
                        text = "Speed Refresh",
                        fontWeight = FontWeight.SemiBold
                    )
                },
                colors = TopAppBarDefaults.largeTopAppBarColors(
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

            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = statusContainerColor,
                contentColor = statusContentColor,
                shape = RoundedCornerShape(cardCornerRadius.dp),
                onClick = {
                    if (!backendReady) onOpenSettings()
                }
            ) {
                ListItem(
                    modifier = Modifier.padding(vertical = 6.dp),
                    leadingContent = {
                        Icon(
                            imageVector = if (backendReady) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                            contentDescription = null
                        )
                    },
                    headlineContent = {
                        Text(
                            text = "${displayInfo.activeRate} Hz Active",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    },
                    supportingContent = {
                        Text(
                            text = if (backendReady) {
                                "${displayInfo.modeCount} display modes supported"
                            } else {
                                "Backend not ready. Tap to configure in Settings."
                            },
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    trailingContent = {
                        StatusTag(
                            text = backendLabel,
                            containerColor = if (backendReady) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.error
                            },
                            contentColor = if (backendReady) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onError
                            }
                        )
                    },
                    colors = ListItemDefaults.colors(
                        containerColor = Color.Transparent,
                        headlineColor = statusContentColor,
                        supportingColor = statusContentColor.copy(alpha = 0.78f),
                        leadingIconColor = statusContentColor,
                        trailingIconColor = statusContentColor
                    )
                )
            }

            SegmentedColumn(
                title = "Supported Refresh Rates",
                outerCornerDp = cardCornerRadius,
                items = displayInfo.displayRates.map { rate ->
                    { shape ->
                        val isSelected = selectedRate == rate
                        SegmentedItem(
                            title = "$rate Hz",
                            subtitle = rateDescription(rate),
                            shape = shape,
                            icon = AppIcons.Speed,
                            containerColor = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.surfaceBright
                            },
                            trailing = {
                                if (isSelected) {
                                    RadioButton(
                                        selected = true,
                                        onClick = { onSelectRate(rate) }
                                    )
                                } else {
                                    Icon(
                                        imageVector = AppIcons.CircleUnchecked,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            },
                            onClick = { onSelectRate(rate) }
                        )
                    }
                }
            )

            SegmentedColumn(
                title = "Device",
                outerCornerDp = cardCornerRadius,
                items = listOf(
                    { shape ->
                        SegmentedItem(
                            title = "Device Model",
                            subtitle = "${Build.MANUFACTURER} ${Build.MODEL}",
                            shape = shape,
                            icon = AppIcons.Layers
                        )
                    },
                    { shape ->
                        SegmentedItem(
                            title = "Android Version",
                            subtitle = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
                            shape = shape,
                            icon = AppIcons.Terminal
                        )
                    },
                    { shape ->
                        SegmentedItem(
                            title = "Display Modes",
                            subtitle = "${displayInfo.modeCount} hardware modes reported",
                            shape = shape,
                            icon = AppIcons.Speed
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

private fun rateDescription(rate: Int): String = when {
    rate <= 48 -> "Maximum battery saver"
    rate <= 60 -> "Standard display"
    rate <= 75 -> "Smooth display"
    rate <= 90 -> "Balanced smoothness"
    rate <= 120 -> "Ultra smooth display"
    else -> "Maximum refresh rate"
}
