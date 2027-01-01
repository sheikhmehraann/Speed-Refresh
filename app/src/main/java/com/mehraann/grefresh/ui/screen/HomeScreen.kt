package com.mehraann.grefresh.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mehraann.grefresh.data.BackendMode
import com.mehraann.grefresh.data.BackendStatus
import com.mehraann.grefresh.data.DisplayRefreshInfo
import com.mehraann.grefresh.ui.component.SegmentedColumn
import com.mehraann.grefresh.ui.component.SegmentedItem
import com.mehraann.grefresh.ui.component.StatusTag
import com.mehraann.grefresh.ui.component.TonalCard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    displayInfo: DisplayRefreshInfo,
    selectedRate: Int,
    backendMode: BackendMode,
    backendStatus: BackendStatus,
    bottomPadding: PaddingValues,
    onSelectRate: (Int) -> Unit,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    val backendReady = when (backendMode) {
        BackendMode.ROOT -> backendStatus.hasRoot
        BackendMode.SHIZUKU -> backendStatus.shizukuRunning && backendStatus.shizukuGranted
        BackendMode.ADB -> backendStatus.canWriteSettings || backendStatus.hasWriteSecureSettings
    }

    val backendLabel = when (backendMode) {
        BackendMode.ROOT -> "Root"
        BackendMode.SHIZUKU -> "Shizuku"
        BackendMode.ADB -> "ADB Settings"
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Speed Refresh",
                        fontWeight = FontWeight.SemiBold
                    )
                },
                actions = {
                    IconButton(onClick = onRefresh) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh display info"
                        )
                    }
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
            TonalCard(
                containerColor = if (backendReady) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.errorContainer
                },
                onClick = if (!backendReady) onOpenSettings else null
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (backendReady) Icons.Filled.CheckCircle else Icons.Rounded.Warning,
                        contentDescription = null,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "${displayInfo.activeRate} Hz Active",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            StatusTag(
                                text = backendLabel,
                                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                                contentColor = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (backendReady) {
                                "Min ${displayInfo.minSetting} / Peak ${displayInfo.peakSetting}"
                            } else {
                                "$backendLabel not ready. Tap to configure in Settings."
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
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

            Spacer(modifier = Modifier.height(bottomPadding.calculateBottomPadding() + 12.dp))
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
