package com.speedrefresh.app.ui.component

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

data class NavTabItem(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

@Composable
fun FrostedBottomBar(
    items: List<NavTabItem>,
    selectedIndex: Int,
    floating: Boolean,
    backdropLayer: GraphicsLayer?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.background.red < 0.5f
    val barShape: Shape = if (floating) CircleShape else RectangleShape
    val glassTint = MaterialTheme.colorScheme.surfaceContainer.copy(
        alpha = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && backdropLayer != null) {
            if (isDark) 0.50f else 0.60f
        } else {
            0.86f
        }
    )
    val rimBrush = Brush.verticalGradient(
        colors = listOf(
            Color.White.copy(alpha = if (isDark) 0.24f else 0.65f),
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.22f),
            Color.White.copy(alpha = if (isDark) 0.08f else 0.30f)
        )
    )
    var barOriginY by remember { mutableStateOf(0f) }
    var barOriginX by remember { mutableStateOf(0f) }

    val outerModifier = if (floating) {
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 44.dp, vertical = 12.dp)
    } else {
        modifier.fillMaxWidth()
    }

    Box(
        modifier = outerModifier,
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (floating) {
                        Modifier
                            .height(64.dp)
                            .shadow(
                                elevation = 18.dp,
                                shape = barShape,
                                ambientColor = Color.Black.copy(alpha = 0.24f),
                                spotColor = Color.Black.copy(alpha = 0.24f)
                            )
                            .clip(barShape)
                    } else {
                        Modifier
                            .navigationBarsPadding()
                            .height(68.dp)
                    }
                )
                .onGloballyPositioned { coords ->
                    val pos = coords.positionInRoot()
                    barOriginX = pos.x
                    barOriginY = pos.y
                }
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && backdropLayer != null) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .blur(26.dp)
                ) {
                    drawContext.transform.translate(-barOriginX, -barOriginY)
                    drawLayer(backdropLayer)
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(glassTint)
                    .then(
                        if (floating) {
                            Modifier.border(width = 1.dp, brush = rimBrush, shape = barShape)
                        } else {
                            Modifier
                        }
                    )
                    .padding(4.dp)
            ) {
                val innerWidth = this@BoxWithConstraints.maxWidth - 8.dp
                val tabWidth = innerWidth / items.size
                val indicatorOffset by animateDpAsState(
                    targetValue = tabWidth * selectedIndex,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    label = "navIndicator"
                )

                Box(
                    modifier = Modifier
                        .offset(x = indicatorOffset)
                        .width(tabWidth)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f))
                        .border(
                            width = 0.8.dp,
                            color = Color.White.copy(alpha = if (isDark) 0.14f else 0.45f),
                            shape = CircleShape
                        )
                )

                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items.forEachIndexed { index, item ->
                        val selected = index == selectedIndex
                        val tint by animateColorAsState(
                            targetValue = if (selected) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            label = "navTint"
                        )
                        val interactionSource = remember { MutableInteractionSource() }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = null,
                                    onClick = { onSelect(index) }
                                ),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                contentDescription = item.label,
                                tint = tint,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = item.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = tint,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SegmentedColumn(
    modifier: Modifier = Modifier,
    title: String = "",
    outerCornerDp: Int = 18,
    items: List<@Composable (Shape) -> Unit>
) {
    if (items.isEmpty()) return
    val outer = outerCornerDp.dp
    val inner = 4.dp

    Column(modifier = modifier) {
        if (title.isNotEmpty()) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 14.dp, bottom = 8.dp)
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            items.forEachIndexed { index, itemContent ->
                val shape = when {
                    items.size == 1 -> RoundedCornerShape(outer)
                    index == 0 -> RoundedCornerShape(
                        topStart = outer,
                        topEnd = outer,
                        bottomStart = inner,
                        bottomEnd = inner
                    )
                    index == items.lastIndex -> RoundedCornerShape(
                        topStart = inner,
                        topEnd = inner,
                        bottomStart = outer,
                        bottomEnd = outer
                    )
                    else -> RoundedCornerShape(inner)
                }
                itemContent(shape)
            }
        }
    }
}

@Composable
fun SegmentedItem(
    title: String,
    subtitle: String? = null,
    shape: Shape,
    icon: ImageVector? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .then(
                if (onClick != null) Modifier.clickable(onClick = onClick)
                else Modifier
            ),
        shape = shape,
        color = containerColor
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(16.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!subtitle.isNullOrEmpty()) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            if (trailing != null) {
                Spacer(modifier = Modifier.width(12.dp))
                Box(contentAlignment = Alignment.Center) {
                    trailing()
                }
            }
        }
    }
}

@Composable
fun SegmentedSwitchItem(
    title: String,
    subtitle: String? = null,
    checked: Boolean,
    shape: Shape,
    icon: ImageVector? = null,
    onCheckedChange: (Boolean) -> Unit
) {
    SegmentedItem(
        title = title,
        subtitle = subtitle,
        shape = shape,
        icon = icon,
        trailing = {
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange
            )
        },
        onClick = { onCheckedChange(!checked) }
    )
}

@Composable
fun SegmentedDropdownItem(
    title: String,
    items: List<String>,
    selectedIndex: Int,
    shape: Shape,
    icon: ImageVector? = null,
    onItemSelected: (Int) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Box {
        SegmentedItem(
            title = title,
            subtitle = items.getOrNull(selectedIndex),
            shape = shape,
            icon = icon,
            onClick = { expanded = true }
        )
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            items.forEachIndexed { index, label ->
                DropdownMenuItem(
                    text = { Text(label) },
                    trailingIcon = if (index == selectedIndex) {
                        { Icon(Icons.Filled.Check, contentDescription = null) }
                    } else null,
                    onClick = {
                        expanded = false
                        onItemSelected(index)
                    }
                )
            }
        }
    }
}

@Composable
fun StatusTag(
    text: String,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary
) {
    Surface(
        color = containerColor,
        contentColor = contentColor,
        shape = RoundedCornerShape(8.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
