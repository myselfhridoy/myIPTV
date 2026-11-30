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
    /** Bottom padding so scrollable lists glide cleanly above the PlayZ TV Floating Pill Nav. */
    val bottomBarClearance: Dp
)

val MobileDimens = Dimens(
    screenPaddingH = 12.dp,
    screenPaddingV = 8.dp,
    topBarHeight = 56.dp,
    gridGap = 8.dp,
    channelCardWidth = 104.dp,
    posterCardWidth = 114.dp,
    minTouchTarget = 48.dp,
    focusScale = 1.0f,
    focusBorderWidth = 1.5.dp,
    bottomBarClearance = 96.dp
)

val TabletDimens = Dimens(
    screenPaddingH = 20.dp,
    screenPaddingV = 12.dp,
    topBarHeight = 60.dp,
    gridGap = 10.dp,
    channelCardWidth = 128.dp,
    posterCardWidth = 140.dp,
    minTouchTarget = 48.dp,
    focusScale = 1.0f,
    focusBorderWidth = 2.dp,
    bottomBarClearance = 28.dp
)

val TvDimens = Dimens(
    screenPaddingH = 34.dp,
    screenPaddingV = 16.dp,
    topBarHeight = 64.dp,
    gridGap = 12.dp,
    channelCardWidth = 142.dp,
    posterCardWidth = 158.dp,
    minTouchTarget = 48.dp,
    focusScale = 1.045f,
    focusBorderWidth = 2.dp,
    bottomBarClearance = 36.dp
)

val LocalDimens = staticCompositionLocalOf { MobileDimens }

object AppTheme {
    val dimens: Dimens
        @Composable
        @ReadOnlyComposable
        get() = LocalDimens.current
}
