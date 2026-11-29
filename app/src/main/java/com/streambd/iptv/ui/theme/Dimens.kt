package com.streambd.iptv.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Central spacing / size tokens so mobile, tablet and TV scale harmoniously.
 */
@Immutable
data class Dimens(
    // spacing scale
    val spaceXxs: Dp = 2.dp,
    val spaceXs: Dp = 4.dp,
    val spaceSm: Dp = 8.dp,
    val spaceMd: Dp = 12.dp,
    val spaceLg: Dp = 16.dp,
    val spaceXl: Dp = 24.dp,
    val spaceXxl: Dp = 32.dp,

    // layout
    val screenPaddingH: Dp = 16.dp,
    val screenPaddingV: Dp = 12.dp,
    val gridGap: Dp = 10.dp,
    val minTouchTarget: Dp = 46.dp,

    // cards
    val channelCardWidth: Dp = 148.dp,
    val posterCardWidth: Dp = 120.dp,
    val cardCorner: Dp = 12.dp,

    // focus (TV)
    val focusBorderWidth: Dp = 2.dp,
    val focusScale: Float = 1.0f
)

val MobileDimens = Dimens()

val TvDimens = Dimens(
    spaceXs = 6.dp,
    spaceSm = 12.dp,
    spaceMd = 16.dp,
    spaceLg = 22.dp,
    spaceXl = 28.dp,
    spaceXxl = 40.dp,

    // Content already sits beside the collapsible left rail, so horizontal
    // padding can stay sleek and balanced without wasting screen real estate.
    screenPaddingH = 28.dp,
    screenPaddingV = 18.dp,
    gridGap = 16.dp,
    minTouchTarget = 50.dp,

    channelCardWidth = 204.dp,
    posterCardWidth = 168.dp,
    cardCorner = 12.dp,

    focusBorderWidth = 2.5.dp,
    focusScale = 1.04f
)

/** Tablets: slightly more generous layout and card sizes than phones. */
val TabletDimens = MobileDimens.copy(
    screenPaddingH = 24.dp,
    screenPaddingV = 16.dp,
    gridGap = 12.dp,
    channelCardWidth = 172.dp,
    posterCardWidth = 146.dp
)

val LocalDimens = staticCompositionLocalOf { MobileDimens }

object AppTheme {
    val dimens: Dimens
        @Composable
        @ReadOnlyComposable
        get() = LocalDimens.current
}
