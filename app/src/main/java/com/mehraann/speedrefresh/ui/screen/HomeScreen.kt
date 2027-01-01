package com.mehraann.speedrefresh.ui.screen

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
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Warning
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
import com.mehraann.speedrefresh.data.BackendMode
import com.mehraann.speedrefresh.data.BackendStatus
import com.mehraann.speedrefresh.data.DisplayRefreshInfo
import com.mehraann.speedrefresh.ui.component.SegmentedColumn
import com.mehraann.speedrefresh.ui.component.SegmentedItem
import com.mehraann.speedrefresh.ui.component.StatusTag

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    displayInfo: DisplayRefreshInfo,
    selectedRate: Int,
    backendMode: BackendMode,
    backendStatus: BackendStatus,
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
        topBar = {
            LargeTopAppBar(
                title = {
                    Text(
                        text = "Speed Refresh",
                        fontWeight = FontWeight.SemiBold
                    )
                },
                colors = TopAppBarDefaults.largeTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = statusContainerColor,
                contentColor = statusContentColor,
                shape = RoundedCornerShape(20.dp),
                onClick = {
                    if (!backendReady) onOpenSettings()
                }
            ) {
                ListItem(
                    modifier = Modifier.padding(vertical = 6.dp),
                    leadingContent = {
                        Icon(
                            imageVector = if (backendReady) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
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
                items = displayInfo.displayRates.map { rate ->
                    { shape ->
                        val isSelected = selectedRate == rate
                        SegmentedItem(
                            title = "$rate Hz",
                            subtitle = rateDescription(rate),
                            shape = shape,
                            icon = Icons.Filled.Speed,
                            containerColor = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            trailing = {
                                if (isSelected) {
                                    RadioButton(
                                        selected = true,
                                        onClick = { onSelectRate(rate) }
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.RadioButtonUnchecked,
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

            Spacer(
                modifier = Modifier.height(
                    96.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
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
