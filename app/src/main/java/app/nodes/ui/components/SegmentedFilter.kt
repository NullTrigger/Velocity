/*
 * Copyright (C) 2026 The Spartial Music Authors.
 * Licensed under GPL-3.0-or-later. See LICENSE.
 */

package app.nodes.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.nodes.ui.theme.SpartialBlack
import app.nodes.ui.theme.SpartialGrey
import app.nodes.ui.theme.SpartialWhite
import app.nodes.ui.theme.VelocityColors

/**
 * A segmented control. The selected segment is a solid pill, which keeps the
 * state obvious on any artwork tint behind it. [light] swaps the dark glass
 * tokens for the white-page tokens, and [fill] splits the available width
 * equally between every option instead of letting the last one scroll off the
 * edge.
 */
@Composable
fun SegmentedFilter(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    light: Boolean = false,
    fill: Boolean = false,
) {
    val container = if (light) {
        Modifier
            .clip(CircleShape)
            .background(VelocityColors.PageSoft)
            .border(1.dp, VelocityColors.CardLine, CircleShape)
    } else {
        Modifier.glass(CircleShape, strong = true, scrim = 0.32f)
    }
    val scrolling = if (fill) Modifier else Modifier.horizontalScroll(rememberScrollState())
    Row(
        modifier = modifier
            .then(if (fill) Modifier.fillMaxWidth() else Modifier)
            .then(container)
            .padding(4.dp)
            .then(scrolling),
        horizontalArrangement = Arrangement.spacedBy(if (fill) 2.dp else 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            val segmentShape = CircleShape
            val fillModifier = if (fill) Modifier.weight(1f) else Modifier
            Box(
                modifier = fillModifier
                    .defaultMinSize(minHeight = 40.dp)
                    .clip(segmentShape)
                    .background(
                        if (selected) {
                            if (light) Color.White else SpartialWhite
                        } else {
                            Color.Transparent
                        },
                    )
                    .then(
                        if (light && selected) {
                            Modifier.border(1.dp, VelocityColors.CardLine, segmentShape)
                        } else {
                            Modifier
                        },
                    )
                    .clickable(role = Role.Tab) { onSelect(index) }
                    .semantics {
                        this.selected = selected
                    }
                    .padding(horizontal = if (fill) 4.dp else 14.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = when {
                        light && selected -> VelocityColors.Ink
                        light -> VelocityColors.InkSoft
                        selected -> SpartialBlack
                        else -> SpartialGrey
                    },
                    maxLines = 1,
                    overflow = if (fill) TextOverflow.Ellipsis else TextOverflow.Clip,
                )
            }
        }
    }
}

/** A single filter chip used by sort/filter sheets. */
@Composable
fun FilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(if (selected) SpartialWhite else Color.White.copy(alpha = 0.07f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) SpartialBlack else SpartialWhite,
            maxLines = 1,
        )
    }
}
