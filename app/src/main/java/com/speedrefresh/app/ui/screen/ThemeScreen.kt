package com.speedrefresh.app.ui.screen

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Home
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.speedrefresh.app.data.PaletteStyle
import com.speedrefresh.app.data.ThemeMode
import com.speedrefresh.app.ui.component.AppIcons
import com.speedrefresh.app.ui.component.SegmentedColumn
import com.speedrefresh.app.ui.component.SegmentedDropdownItem
import com.speedrefresh.app.ui.component.SegmentedSwitchItem
import com.speedrefresh.app.ui.theme.ColorButtonPalette
import com.speedrefresh.app.ui.theme.buildKernelColorScheme
import com.speedrefresh.app.ui.theme.keyColorOptions
import com.speedrefresh.app.ui.theme.toColorButtonPalette
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeScreen(
    themeMode: ThemeMode,
    keyColor: Int,
    paletteStyle: PaletteStyle,
    floatingBottomBar: Boolean,
    cardCornerRadius: Int,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onSelectKeyColor: (Int) -> Unit,
    onSelectPaletteStyle: (PaletteStyle) -> Unit,
    onToggleFloatingBar: (Boolean) -> Unit,
    onChangeCornerRadius: (Int) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val systemDark = isSystemInDarkTheme()
    val isDark = themeMode == ThemeMode.DARK || themeMode == ThemeMode.AMOLED ||
        (themeMode == ThemeMode.SYSTEM && systemDark)
    val isAmoled = themeMode == ThemeMode.AMOLED

    val swatches = remember(isDark, isAmoled, paletteStyle) {
        val seeds = listOf(0) + keyColorOptions
        seeds.associateWith { seed ->
            buildKernelColorScheme(context, seed, isDark, isAmoled, paletteStyle)
                .toColorButtonPalette()
        }
    }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        topBar = {
            LargeTopAppBar(
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                title = {
                    Text(
                        text = "Theme",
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
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                bottom = 24.dp + WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            ),
            verticalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            item {
                ThemePreviewCard(cornerRadius = cardCornerRadius)
            }

            item {
                ThemeModeSelector(
                    selected = themeMode,
                    onSelect = onSelectThemeMode
                )
            }

            item {
                val allColors = remember { listOf(0) + keyColorOptions }
                Column {
                    Text(
                        text = "Color",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 14.dp, bottom = 8.dp)
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(horizontal = 2.dp)
                    ) {
                        items(allColors) { colorValue ->
                            val palette = swatches[colorValue]
                            if (palette != null) {
                                ColorSwatchButton(
                                    palette = palette,
                                    isSelected = keyColor == colorValue,
                                    onClick = { onSelectKeyColor(colorValue) }
                                )
                            }
                        }
                    }
                }
            }

            item {
                SegmentedColumn(
                    title = "Palette Style",
                    outerCornerDp = cardCornerRadius,
                    items = listOf { shape ->
                        SegmentedDropdownItem(
                            title = "Style",
                            items = PaletteStyle.entries.map { it.label },
                            selectedIndex = PaletteStyle.entries.indexOf(paletteStyle),
                            shape = shape,
                            icon = AppIcons.Style,
                            onItemSelected = { index ->
                                onSelectPaletteStyle(PaletteStyle.entries[index])
                            }
                        )
                    }
                )
            }

            item {
                SegmentedColumn(
                    title = "Layout",
                    outerCornerDp = cardCornerRadius,
                    items = listOf(
                        { shape ->
                            SegmentedSwitchItem(
                                title = "Floating Bottom Bar",
                                subtitle = "Use a floating frosted capsule navigation bar",
                                checked = floatingBottomBar,
                                shape = shape,
                                icon = AppIcons.Layers,
                                onCheckedChange = onToggleFloatingBar
                            )
                        },
                        { shape ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = shape,
                                color = MaterialTheme.colorScheme.surfaceBright
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "Card Corner Radius",
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                        Text(
                                            text = "${cardCornerRadius} dp",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Slider(
                                        value = cardCornerRadius.toFloat(),
                                        onValueChange = { onChangeCornerRadius(it.roundToInt()) },
                                        valueRange = 10f..26f
                                    )
                                }
                            }
                        }
                    )
                )
            }
        }
    }
}

@Composable
private fun ThemePreviewCard(cornerRadius: Int) {
    val cardShape = RoundedCornerShape((cornerRadius * 0.65f).dp)
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.54f)
                .aspectRatio(0.56f),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.background,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = cardShape,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(48.dp)
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(MaterialTheme.colorScheme.onSecondaryContainer)
                            )
                            Box(
                                modifier = Modifier
                                    .width(24.dp)
                                    .height(12.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                        }
                    }

                    repeat(3) { idx ->
                        Surface(
                            shape = cardShape,
                            color = if (idx == 0) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                            } else {
                                MaterialTheme.colorScheme.surfaceBright
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(26.dp)
                        ) {}
                    }
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    border = BorderStroke(0.5.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Home,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f))
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ThemeModeSelector(
    selected: ThemeMode,
    onSelect: (ThemeMode) -> Unit
) {
    val icons = mapOf(
        ThemeMode.SYSTEM to AppIcons.BrightnessAuto,
        ThemeMode.LIGHT to AppIcons.BrightnessLight,
        ThemeMode.DARK to AppIcons.BrightnessDark,
        ThemeMode.AMOLED to AppIcons.BrightnessAmoled
    )

    Column {
        Text(
            text = "Appearance",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 14.dp, bottom = 8.dp)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ThemeMode.entries.forEach { mode ->
                val isSelected = selected == mode
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceBright
                    },
                    onClick = { onSelect(mode) }
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = icons.getValue(mode),
                            contentDescription = mode.label,
                            tint = if (isSelected) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorSwatchButton(
    palette: ColorButtonPalette,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val scale by animateFloatAsState(
        targetValue = if (isSelected) 1f else 0f,
        label = "swatchCheck"
    )

    Surface(
        modifier = Modifier.size(56.dp),
        shape = RoundedCornerShape(16.dp),
        color = palette.surfaceContainer,
        border = if (isSelected) BorderStroke(2.dp, palette.primary) else null,
        onClick = onClick
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(17.dp))
            ) {
                val half = size.width / 2f
                drawArc(
                    color = palette.primaryContainer,
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = true,
                    size = Size(size.width, size.height)
                )
                drawArc(
                    color = palette.tertiaryContainer,
                    startAngle = 0f,
                    sweepAngle = 90f,
                    useCenter = true,
                    topLeft = Offset(0f, 0f),
                    size = Size(size.width, size.height)
                )
                drawArc(
                    color = palette.primary,
                    startAngle = 90f,
                    sweepAngle = 90f,
                    useCenter = true,
                    topLeft = Offset(0f, 0f),
                    size = Size(size.width, size.height)
                )
                drawCircle(
                    color = palette.primary,
                    radius = half * 0.42f * scale
                )
            }
            if (isSelected) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = null,
                    tint = palette.onPrimary,
                    modifier = Modifier
                        .size(16.dp)
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                        }
                )
            }
        }
    }
}
