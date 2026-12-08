package org.southtyrol.transit.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.snap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import org.southtyrol.transit.design.LocalReducedMotion
import org.southtyrol.transit.design.TransitTheme

val FloatingNavPillHeight = 64.dp
val FloatingNavPillBottomMargin = 12.dp

/** Extra bottom clearance screens add to lists, FABs, and snackbars so content clears the floating pill. */
val LocalBottomBarPadding = compositionLocalOf { 0.dp }

/**
 * Full-width floating pill navigation bar matching the map bottom search + locate row width,
 * showing all destination labels at all times with a `secondaryContainer` pill on the active tab.
 */
@Composable
fun FloatingNavPill(
    selected: TopLevel,
    onSelect: (TopLevel) -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduced = LocalReducedMotion.current
    val motion = MaterialTheme.motionScheme
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = modifier.fillMaxWidth().height(FloatingNavPillHeight),
        shape = CircleShape,
        color = colors.surfaceContainerHigh,
        contentColor = colors.onSurfaceVariant,
        shadowElevation = 3.dp,
        border = BorderStroke(1.dp, colors.outlineVariant.copy(alpha = 0.45f)),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(6.dp).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TopLevel.entries.forEach { item ->
                val isSelected = item == selected
                val label = stringResource(item.label)
                val containerColor by animateColorAsState(
                    targetValue = if (isSelected) colors.secondaryContainer else Color.Transparent,
                    animationSpec = if (reduced) snap() else motion.defaultEffectsSpec(),
                    label = "pillBg",
                )
                val contentColor by animateColorAsState(
                    targetValue = if (isSelected) colors.onSecondaryContainer else colors.onSurfaceVariant,
                    animationSpec = if (reduced) snap() else motion.defaultEffectsSpec(),
                    label = "pillFg",
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .clip(CircleShape)
                        .background(containerColor)
                        .selectable(selected = isSelected, onClick = { onSelect(item) }, role = Role.Tab)
                        .padding(horizontal = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Icon(
                        imageVector = if (isSelected) item.selectedIcon else item.icon,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(22.dp),
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = contentColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun FloatingNavPillLightPreview() {
    TransitTheme(darkTheme = false, dynamicColor = false) {
        FloatingNavPill(selected = TopLevel.PLAN, onSelect = {}, modifier = Modifier.padding(16.dp))
    }
}

@Preview(showBackground = true, widthDp = 360)
@Composable
private fun FloatingNavPillDarkPreview() {
    TransitTheme(darkTheme = true, dynamicColor = false) {
        FloatingNavPill(selected = TopLevel.MAP, onSelect = {}, modifier = Modifier.padding(16.dp))
    }
}
