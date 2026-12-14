package com.streambd.iptv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.streambd.iptv.ui.theme.GlassBorder
import com.streambd.iptv.ui.theme.GlassFill
import com.streambd.iptv.ui.theme.GlassSheenBrush

/**
 * iOS-style "liquid glass" surface, faked for performance:
 * translucent fill + top-lit sheen gradient + hairline border.
 * Real backdrop blur needs API 31+ and janks low-end TV boxes,
 * so the glass look is painted instead of blurred — same read,
 * smooth everywhere.
 */
fun Modifier.glass(
    shape: Shape = RoundedCornerShape(20.dp),
    fill: Color = GlassFill,
    borderColor: Color = GlassBorder
): Modifier = this
    .clip(shape)
    .background(fill)
    .background(GlassSheenBrush)
    .border(1.dp, borderColor, shape)

@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(20.dp),
    fill: Color = GlassFill,
    borderColor: Color = GlassBorder,
    content: @Composable BoxScope.() -> Unit
) {
    Box(modifier = modifier.glass(shape, fill, borderColor), content = content)
}

/** Small frosted pill used for hero actions, badges and filter chips. */
@Composable
fun GlassPill(
    modifier: Modifier = Modifier,
    radius: Dp = 999.dp,
    fill: Color = GlassFill,
    content: @Composable BoxScope.() -> Unit
) {
    GlassSurface(
        modifier = modifier,
        shape = RoundedCornerShape(radius),
        fill = fill,
        content = content
    )
}
