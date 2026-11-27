package dev.namdev.carmedia.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.namdev.hmi.focus.hmiFocusRing
import dev.namdev.hmi.theme.HmiTheme

/** A tab of the top bar. */
@Composable
internal fun TabPill(title: String, selected: Boolean, onClick: () -> Unit) {
    val colors = HmiTheme.colors
    val dimens = HmiTheme.dimens
    val interaction = remember { MutableInteractionSource() }
    Box(
        Modifier
            .hmiFocusRing(interaction, cornerRadius = 32.dp)
            .heightIn(min = 60.dp)
            .clip(RoundedCornerShape(32.dp))
            .background(if (selected) colors.primary else colors.surfaceRaised)
            .clickable(interaction, ripple(), role = Role.Tab, onClick = onClick)
            .padding(horizontal = dimens.spacingL),
        contentAlignment = Alignment.Center,
    ) {
        Text(title, style = HmiTheme.typography.label, color = if (selected) colors.onPrimary else colors.onSurface)
    }
}

/** A round icon button with an AAOS-sized touch target, used in the top bar and the transport controls. */
@Composable
internal fun BarIcon(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    active: Boolean = false,
    filled: Boolean = false,
) {
    val colors = HmiTheme.colors
    val dimens = HmiTheme.dimens
    val interaction = remember { MutableInteractionSource() }
    val background = when {
        filled -> colors.primary
        active -> colors.surfaceRaised
        else -> colors.background.copy(alpha = 0f)
    }
    Box(
        Modifier
            .hmiFocusRing(interaction, cornerRadius = 40.dp)
            .size(dimens.touchTarget - (dimens.focusRingWidth + dimens.focusRingGap) * 2)
            .clip(RoundedCornerShape(40.dp))
            .background(background)
            .clickable(interaction, ripple(), role = Role.Button, onClickLabel = description, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            icon,
            contentDescription = description,
            tint = when {
                filled -> colors.onPrimary
                active -> colors.primary
                else -> colors.onSurface
            },
            modifier = Modifier.width(dimens.iconSize).aspectRatio(1f),
        )
    }
}
