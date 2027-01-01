package com.speedrefresh.app.ui.screen

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.speedrefresh.app.data.InstalledAppInfo
import com.speedrefresh.app.ui.component.AppIcons
import com.speedrefresh.app.ui.component.SegmentedColumn
import com.speedrefresh.app.ui.component.SegmentedItem
import com.speedrefresh.app.ui.component.StatusTag

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppsScreen(
    apps: List<InstalledAppInfo>,
    perAppRates: Map<String, Int>,
    supportedRates: List<Int>,
    accessibilityEnabled: Boolean,
    cardCornerRadius: Int,
    onSetAppRate: (String, Int?) -> Unit
) {
    val context = LocalContext.current
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    var query by remember { mutableStateOf("") }
    var editingApp by remember { mutableStateOf<InstalledAppInfo?>(null) }

    val filteredApps = remember(apps, query, perAppRates) {
        val q = query.trim().lowercase()
        val matched = if (q.isEmpty()) {
            apps
        } else {
            apps.filter {
                it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
            }
        }
        matched.sortedWith(
            compareByDescending<InstalledAppInfo> { perAppRates.containsKey(it.packageName) }
                .thenBy { it.label.lowercase() }
        )
    }

    val statusContainerColor = if (accessibilityEnabled) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.errorContainer
    }
    val statusContentColor = MaterialTheme.colorScheme.contentColorFor(statusContainerColor)

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Per-App",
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
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = statusContainerColor,
                contentColor = statusContentColor,
                shape = RoundedCornerShape(cardCornerRadius.dp),
                onClick = {
                    if (!accessibilityEnabled) {
                        try {
                            context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                        } catch (_: Exception) {
                        }
                    }
                }
            ) {
                ListItem(
                    modifier = Modifier.padding(vertical = 6.dp),
                    leadingContent = {
                        Icon(
                            imageVector = if (accessibilityEnabled) {
                                Icons.Filled.CheckCircle
                            } else {
                                Icons.Filled.Warning
                            },
                            contentDescription = null
                        )
                    },
                    headlineContent = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = if (accessibilityEnabled) {
                                    "Per-App Watcher Active"
                                } else {
                                    "Watcher Disabled"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            StatusTag(
                                text = "${perAppRates.size} APPS",
                                containerColor = if (accessibilityEnabled) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.error
                                },
                                contentColor = if (accessibilityEnabled) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onError
                                }
                            )
                        }
                    },
                    supportingContent = {
                        Text(
                            text = if (accessibilityEnabled) {
                                "Foreground app changes apply via Transsion binder"
                            } else {
                                "Tap to enable Accessibility Service for per-app switching"
                            },
                            style = MaterialTheme.typography.bodyMedium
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

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Search apps") },
                leadingIcon = {
                    Icon(imageVector = Icons.Filled.Search, contentDescription = null)
                },
                singleLine = true,
                shape = RoundedCornerShape(cardCornerRadius.dp)
            )

            if (filteredApps.isNotEmpty()) {
                SegmentedColumn(
                    title = "Installed Apps (${filteredApps.size})",
                    outerCornerDp = cardCornerRadius,
                    items = filteredApps.map { app ->
                        { shape ->
                            val assigned = perAppRates[app.packageName]
                            SegmentedItem(
                                title = app.label,
                                subtitle = app.packageName,
                                shape = shape,
                                icon = AppIcons.Layers,
                                trailing = {
                                    StatusTag(
                                        text = if (assigned != null) "$assigned Hz" else "Default",
                                        containerColor = if (assigned != null) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerHighest
                                        },
                                        contentColor = if (assigned != null) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        }
                                    )
                                },
                                onClick = { editingApp = app }
                            )
                        }
                    }
                )
            }

            Spacer(
                modifier = Modifier.height(
                    104.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
                )
            )
        }
    }

    val targetApp = editingApp
    if (targetApp != null) {
        val currentRate = perAppRates[targetApp.packageName]
        AlertDialog(
            onDismissRequest = { editingApp = null },
            title = { Text(targetApp.label) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = currentRate == null,
                            onClick = {
                                onSetAppRate(targetApp.packageName, null)
                                editingApp = null
                            }
                        )
                        TextButton(
                            onClick = {
                                onSetAppRate(targetApp.packageName, null)
                                editingApp = null
                            }
                        ) {
                            Text("System Default")
                        }
                    }
                    for (rate in supportedRates) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = currentRate == rate,
                                onClick = {
                                    onSetAppRate(targetApp.packageName, rate)
                                    editingApp = null
                                }
                            )
                            TextButton(
                                onClick = {
                                    onSetAppRate(targetApp.packageName, rate)
                                    editingApp = null
                                }
                            ) {
                                Text("$rate Hz")
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { editingApp = null }) {
                    Text("Close")
                }
            }
        )
    }
}
