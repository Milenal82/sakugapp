// SPDX-License-Identifier: GPL-3.0-only
package com.sakugapp.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.sakugapp.data.AppTheme

@Composable internal fun ThemedPanel(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.surface,
    content: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val border = when (LocalAppTheme.current) {
        AppTheme.FRAME, AppTheme.CUT -> BorderStroke(1.dp, colors.outlineVariant)
        AppTheme.MIST -> null
    }
    Surface(modifier = modifier, shape = MaterialTheme.shapes.medium, color = color, border = border, content = content)
}

@Composable internal fun PageTitle(title: String, modifier: Modifier = Modifier) {
    Text(title, modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge,
        fontWeight = if (LocalAppTheme.current == AppTheme.CUT) FontWeight.Bold else FontWeight.Medium)
}

@Composable internal fun PanelHeading(
    title: String,
    modifier: Modifier = Modifier,
    @DrawableRes icon: Int? = null,
    value: String? = null,
) {
    val theme = LocalAppTheme.current
    val colors = MaterialTheme.colorScheme
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (theme == AppTheme.CUT) {
            Box(Modifier.size(width = 3.dp, height = 20.dp).background(colors.secondary))
        }
        if (icon != null) {
            if (theme == AppTheme.FRAME) {
                Surface(shape = MaterialTheme.shapes.extraSmall, color = colors.primary, contentColor = colors.onPrimary) {
                    Icon(painterResource(icon), null, Modifier.padding(5.dp).size(18.dp))
                }
            } else {
                Icon(painterResource(icon), null, Modifier.size(18.dp),
                    tint = if (theme == AppTheme.CUT) colors.secondary else colors.primary)
            }
        }
        Text(title, Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleSmall,
            fontWeight = if (theme == AppTheme.CUT) FontWeight.Bold else FontWeight.Medium)
        if (value != null) {
            Surface(shape = MaterialTheme.shapes.extraSmall, color = colors.secondaryContainer, contentColor = colors.onSecondaryContainer) {
                Text(value, Modifier.padding(horizontal = 6.dp, vertical = 2.dp), style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
