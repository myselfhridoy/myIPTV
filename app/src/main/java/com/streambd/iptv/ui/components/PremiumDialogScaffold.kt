package com.streambd.iptv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.streambd.iptv.ui.theme.GlassBorderBrush
import com.streambd.iptv.ui.theme.GlassDockBackground
import com.streambd.iptv.ui.theme.GlassSurfaceSheen
import com.streambd.iptv.ui.theme.GraphiteHairline

@Composable
fun rememberIsCompactLayout(): Boolean {
    val cfg = LocalConfiguration.current
    return cfg.screenHeightDp < 440 || cfg.screenWidthDp < 400
}

@Composable
fun rememberDialogListMaxHeight(defaultMax: Dp = 360.dp): Dp {
    val h = LocalConfiguration.current.screenHeightDp
    return ((h - 150).coerceIn(140, defaultMax.value.toInt())).dp
}

@Composable
fun rememberDialogRowGap(): Dp =
    if (rememberIsCompactLayout()) 4.dp else 6.dp

private val ModalGlassShape = RoundedCornerShape(26.dp)

@Composable
fun PremiumDialogScaffold(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    maxWidth: Dp = 440.dp,
    contentMaxHeight: Dp = 400.dp,
    scrollContent: Boolean = true,
    actions: (@Composable RowScope.() -> Unit)? = {
        PremiumButton(text = "Close", onClick = onDismiss)
    },
    content: @Composable ColumnScope.() -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val cfg = LocalConfiguration.current
    val compact = rememberIsCompactLayout()

    val effectiveMaxWidth = minOf(maxWidth, (cfg.screenWidthDp - 32).coerceAtLeast(260).dp)
    val effectiveMaxHeight = (cfg.screenHeightDp - 24).coerceAtLeast(240).dp
    val effectiveContentMaxHeight =
        minOf(contentMaxHeight, (cfg.screenHeightDp - 140).coerceAtLeast(130).dp)

    val hPad = if (compact) 16.dp else 22.dp
    val headerTop = if (compact) 14.dp else 20.dp
    val headerBottom = if (compact) 10.dp else 14.dp

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = modifier
                .padding(horizontal = 16.dp, vertical = if (compact) 8.dp else 20.dp)
                .widthIn(min = 260.dp, max = effectiveMaxWidth)
                .heightIn(max = effectiveMaxHeight)
                .clip(ModalGlassShape)
                .background(GlassDockBackground)
                .background(GlassSurfaceSheen)
                .border(0.95.dp, GlassBorderBrush, ModalGlassShape)
                .focusGroup()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = hPad, end = 12.dp, top = headerTop, bottom = headerBottom),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = Color.White,
                        style = if (compact) MaterialTheme.typography.titleMedium
                        else MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = subtitle,
                            color = scheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                GlassCircleButton(
                    icon = Icons.Default.Close,
                    contentDescription = "Close",
                    onClick = onDismiss,
                    size = 36.dp,
                    iconSize = 18.dp
                )
            }

            HorizontalDivider(thickness = 0.5.dp, color = GraphiteHairline)

            if (scrollContent) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = effectiveContentMaxHeight)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = hPad, vertical = if (compact) 8.dp else 12.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        content = content
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    content = content
                )
            }

            if (actions != null) {
                HorizontalDivider(thickness = 0.5.dp, color = GraphiteHairline)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = hPad, vertical = if (compact) 10.dp else 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions
                )
            }
        }
    }
}
