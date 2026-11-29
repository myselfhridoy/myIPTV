package com.streambd.iptv.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class Dimens(
    val screenPaddingH: Dp,
    val screenPaddingV: Dp,
    val topBarHeight: Dp,
    val spaceXs: Dp = 4.dp,
    val spaceSm: Dp = 8.dp,
    val spaceMd: Dp = 16.dp,
    val spaceLg: Dp = 24.dp,
    val spaceXl: Dp = 32.dp,
    val spaceXxl: Dp = 40.dp,
    val gridGap: Dp,
    val channelCardWidth: Dp,
    val posterCardWidth: Dp,
    val minTouchTarget: Dp,
    val focusScale: Float,
    val focusBorderWidth: Dp,
    /** Extra bottom clearance so scrollable feeds glide cleanly beneath the floating dock. */
    val bottomBarClearance: Dp
)

val MobileDimens = Dimens(
    screenPaddingH = 16.dp,
    screenPaddingV = 12.dp,
    topBarHeight = 56.dp,
    gridGap = 12.dp,
    channelCardWidth = 148.dp,
    posterCardWidth = 120.dp,
    minTouchTarget = 44.dp,
    focusScale = 1.0f,
    focusBorderWidth = 1.5.dp,
    bottomBarClearance = 104.dp
)

val TabletDimens = Dimens(
    screenPaddingH = 24.dp,
    screenPaddingV = 16.dp,
    topBarHeight = 60.dp,
    gridGap = 14.dp,
    channelCardWidth = 168.dp,
    posterCardWidth = 148.dp,
    minTouchTarget = 48.dp,
    focusScale = 1.0f,
    focusBorderWidth = 2.dp,
    bottomBarClearance = 36.dp
)

val TvDimens = Dimens(
    screenPaddingH = 36.dp,
    screenPaddingV = 20.dp,
    topBarHeight = 64.dp,
    gridGap = 18.dp,
    channelCardWidth = 188.dp,
    posterCardWidth = 164.dp,
    minTouchTarget = 48.dp,
    focusScale = 1.045f,
    focusBorderWidth = 2.5.dp,
    bottomBarClearance = 40.dp
)

val LocalDimens = staticCompositionLocalOf { MobileDimens }

object AppTheme {
    val dimens: Dimens
        @Composable
        @ReadOnlyComposable
        get() = LocalDimens.current
}
