package com.streambd.iptv.ui.screens.live

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPicture
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.TvOff
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.components.PlayerGlassActionPill
import com.streambd.iptv.ui.components.PlayerIconButton
import com.streambd.iptv.ui.components.PlayerProgress
import com.streambd.iptv.ui.components.PlayerScrim
import com.streambd.iptv.ui.components.PlayerTimeline
import com.streambd.iptv.ui.theme.PlayerOnDark
import com.streambd.iptv.ui.theme.PlayerOnDarkSecondary
import com.streambd.iptv.ui.theme.PlayerToolbarSurface
import com.streambd.iptv.ui.theme.SemanticLive

/**
 * Material 3 Expressive Cinema Overlay for Live TV (Landscape, Portrait 16:9, & TV):
 *  • Screenshot Fix #1: Hides center Play/Pause while [isBuffering] is true so the
 *    loading spinner NEVER overlaps the Play/Pause icon!
 *  • Screenshot Fix #3: Portrait top-right action pill uses a single unified dark tonal
 *    pill with transparent borderless inner buttons (ZERO double borders!).
 */
@Composable
internal fun LivePlayerOverlay(
    channelName: String,
    isLocked: Boolean,
    isTvModeEnabled: Boolean,
    hasSources: Boolean,
    isPlaying: Boolean,
    isMuted: Boolean,
    progress: PlayerProgress,
    isMediaSeekable: () -> Boolean,
    playPauseFocusRequester: FocusRequester,
    unlockFocusRequester: FocusRequester,
    onBack: () -> Unit,
    onUnlock: () -> Unit,
    onTurnOffTvMode: () -> Unit,
    onOpenSources: () -> Unit,
    onLock: () -> Unit,
    onCycleAspect: () -> Unit,
    onEnterPiP: () -> Unit,
    onOpenTracks: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onTogglePlay: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleMute: () -> Unit,
    modifier: Modifier = Modifier,
    isBuffering: Boolean = false,
    channelGroup: String = "",
    scaleModeLabel: String = "Fill",
    hasChannels: Boolean = false,
    onOpenChannels: () -> Unit = {},
    compact: Boolean = false,
    showFullscreenButton: Boolean = false,
    isFullscreen: Boolean = false,
    onToggleFullscreen: () -> Unit = {}
) {
    val tv = LocalDeviceProfile.current.isTv
    val insetsModifier = if (compact) Modifier else Modifier.windowInsetsPadding(WindowInsets.displayCutout)
    val playBtnSize = if (tv) 72.dp else if (compact) 52.dp else 64.dp

    Box(modifier = modifier) {
        PlayerScrim()

        if (isLocked) {
            PlayerGlassActionPill(
                label = "Unlock",
                icon = Icons.Default.Lock,
                onClick = onUnlock,
                focusRequester = unlockFocusRequester,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .then(insetsModifier)
                    .padding(18.dp)
            )
            return@Box
        }

        // ── Top Header / Portrait Floating Action Toolbar ──
        Row(
            modifier = Modifier
                .align(if (compact) Alignment.TopEnd else Alignment.TopStart)
                .then(if (compact) Modifier else Modifier.fillMaxWidth())
                .then(insetsModifier)
                .padding(
                    horizontal = if (tv) 24.dp else if (compact) 10.dp else 16.dp,
                    vertical = if (tv) 16.dp else if (compact) 8.dp else 12.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!compact) {
                PlayerIconButton(
                    icon = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBack,
                    size = if (tv) 46.dp else 42.dp,
                    iconSize = 20.dp,
                    glass = true
                )
                Spacer(Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = channelName,
                        color = PlayerOnDark,
                        style = if (tv) MaterialTheme.typography.titleLarge
                        else MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (channelGroup.isNotBlank()) {
                        Text(
                            text = channelGroup,
                            color = PlayerOnDarkSecondary,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(Modifier.width(12.dp))

                // Unified M3 Floating Action Pill on top-right
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(PlayerToolbarSurface)
                        .padding(horizontal = 4.dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (isTvModeEnabled) {
                        PlayerIconButton(
                            icon = Icons.Default.TvOff,
                            contentDescription = "Turn Off TV Mode",
                            onClick = onTurnOffTvMode,
                            size = if (tv) 42.dp else 38.dp,
                            iconSize = 19.dp,
                            tint = SemanticLive,
                            transparent = true
                        )
                    }
                    PlayerIconButton(
                        icon = Icons.Default.PictureInPicture,
                        contentDescription = "Picture in Picture",
                        onClick = onEnterPiP,
                        size = if (tv) 42.dp else 38.dp,
                        iconSize = 19.dp,
                        transparent = true
                    )
                    PlayerIconButton(
                        icon = Icons.Default.Lock,
                        contentDescription = "Lock screen",
                        onClick = onLock,
                        size = if (tv) 42.dp else 38.dp,
                        iconSize = 19.dp,
                        transparent = true
                    )
                }
            } else {
                // Screenshot Fix #3: Single unified M3 tonal pill — ZERO inner borders!
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(PlayerToolbarSurface)
                        .padding(horizontal = 4.dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (hasSources) {
                        PlayerIconButton(
                            icon = Icons.Default.Dns,
                            contentDescription = "Sources",
                            onClick = onOpenSources,
                            size = 34.dp,
                            iconSize = 18.dp,
                            transparent = true
                        )
                    }
                    PlayerIconButton(
                        icon = Icons.Default.PictureInPicture,
                        contentDescription = "PiP",
                        onClick = onEnterPiP,
                        size = 34.dp,
                        iconSize = 18.dp,
                        transparent = true
                    )
                    PlayerIconButton(
                        icon = Icons.Default.Tune,
                        contentDescription = "Quality & Audio",
                        onClick = onOpenTracks,
                        size = 34.dp,
                        iconSize = 18.dp,
                        transparent = true
                    )
                }
            }
        }

        // ── Center Transport Deck (Screenshot Fix #1: never collides with spinner!) ──
        Row(
            modifier = Modifier.align(Alignment.Center),
            horizontalArrangement = Arrangement.spacedBy(
                if (tv) 32.dp else if (compact) 20.dp else 28.dp
            ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlayerIconButton(
                icon = Icons.Default.SkipPrevious,
                contentDescription = "Previous Channel",
                onClick = onPrev,
                size = if (tv) 52.dp else if (compact) 40.dp else 48.dp,
                iconSize = if (tv) 28.dp else if (compact) 22.dp else 26.dp,
                glass = true
            )
            if (isBuffering) {
                // Keep spatial symmetry while PlayerLoadingIndicator renders cleanly in the center
                Spacer(Modifier.size(playBtnSize))
            } else {
                PlayerIconButton(
                    icon = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    onClick = onTogglePlay,
                    size = playBtnSize,
                    iconSize = if (tv) 38.dp else if (compact) 28.dp else 34.dp,
                    focusRequester = playPauseFocusRequester,
                    glass = true
                )
            }
            PlayerIconButton(
                icon = Icons.Default.SkipNext,
                contentDescription = "Next Channel",
                onClick = onNext,
                size = if (tv) 52.dp else if (compact) 40.dp else 48.dp,
                iconSize = if (tv) 28.dp else if (compact) 22.dp else 26.dp,
                glass = true
            )
        }

        // ── Bottom Cinema Dock ──
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .then(insetsModifier)
                .padding(
                    horizontal = if (tv) 26.dp else if (compact) 12.dp else 18.dp,
                    vertical = if (tv) 16.dp else if (compact) 6.dp else 12.dp
                )
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PlayerTimeline(
                    progress = progress,
                    seekable = isMediaSeekable(),
                    onSeekTo = onSeekTo,
                    liveStream = true,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(if (tv) 12.dp else 6.dp))
                PlayerIconButton(
                    icon = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff
                    else Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = if (isMuted) "Unmute" else "Mute",
                    onClick = onToggleMute,
                    size = if (tv) 42.dp else 36.dp,
                    iconSize = if (tv) 22.dp else 19.dp,
                    glass = true
                )
                if (compact && showFullscreenButton) {
                    Spacer(Modifier.width(6.dp))
                    PlayerIconButton(
                        icon = if (isFullscreen) Icons.Default.FullscreenExit
                        else Icons.Default.Fullscreen,
                        contentDescription = if (isFullscreen) "Exit fullscreen" else "Fullscreen",
                        onClick = onToggleFullscreen,
                        size = 36.dp,
                        iconSize = 20.dp,
                        glass = true
                    )
                }
            }

            if (!compact) {
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (hasChannels) {
                        PlayerGlassActionPill(
                            label = "Channels",
                            icon = Icons.AutoMirrored.Filled.List,
                            onClick = onOpenChannels
                        )
                    }
                    if (hasSources) {
                        PlayerGlassActionPill(
                            label = "Sources",
                            icon = Icons.Default.Dns,
                            onClick = onOpenSources
                        )
                    }
                    PlayerGlassActionPill(
                        label = "Quality",
                        icon = Icons.Default.Tune,
                        onClick = onOpenTracks
                    )
                    PlayerGlassActionPill(
                        label = scaleModeLabel,
                        icon = Icons.Default.AspectRatio,
                        onClick = onCycleAspect
                    )
                    if (showFullscreenButton) {
                        PlayerGlassActionPill(
                            label = if (isFullscreen) "Exit Full" else "Fullscreen",
                            icon = if (isFullscreen) Icons.Default.FullscreenExit
                            else Icons.Default.Fullscreen,
                            onClick = onToggleFullscreen
                        )
                    }
                }
            }
        }
    }
}
