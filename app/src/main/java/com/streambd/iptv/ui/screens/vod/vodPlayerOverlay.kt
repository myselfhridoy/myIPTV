package com.streambd.iptv.ui.screens.vod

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
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPicture
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material.icons.filled.Tune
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
import com.streambd.iptv.ui.theme.PlayerToolbarSurface

/**
 * Cinema Crimson VOD & Stream Player Overlay:
 *  • Seamless full-frame cinema dimmer (`PlayerScrim` — ZERO center band gap).
 *  • Buffering spinner never collides with Play/Pause.
 *  • ZERO duplicate buttons in portrait mode: video bar holds Back/Aspect/PiP/Seek/Mute/Fullscreen,
 *    while Audio & Subtitles lives below the video pane.
 */
@Composable
internal fun VodPlayerOverlay(
    title: String?,
    isLocked: Boolean,
    isPlaying: Boolean,
    isMuted: Boolean,
    progress: PlayerProgress,
    playPauseFocusRequester: FocusRequester,
    unlockFocusRequester: FocusRequester,
    onBack: () -> Unit,
    onUnlock: () -> Unit,
    onLock: () -> Unit,
    onCycleAspect: () -> Unit,
    onEnterPiP: () -> Unit,
    onOpenTracks: () -> Unit,
    onSeekBack: () -> Unit,
    onSeekForward: () -> Unit,
    onTogglePlay: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onToggleMute: () -> Unit,
    modifier: Modifier = Modifier,
    isBuffering: Boolean = false,
    scaleModeLabel: String = "Fit",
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

        // ── Top Bar ──
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .then(insetsModifier)
                .padding(
                    horizontal = if (tv) 24.dp else if (compact) 10.dp else 16.dp,
                    vertical = if (tv) 16.dp else if (compact) 8.dp else 12.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlayerIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                onClick = onBack,
                size = if (tv) 46.dp else if (compact) 36.dp else 42.dp,
                iconSize = if (compact) 19.dp else 20.dp,
                glass = true
            )

            if (!compact) {
                Spacer(Modifier.width(12.dp))
                if (!title.isNullOrBlank()) {
                    Text(
                        text = title,
                        color = PlayerOnDark,
                        style = if (tv) MaterialTheme.typography.titleLarge
                        else MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(end = 12.dp)
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(PlayerToolbarSurface)
                        .padding(horizontal = 4.dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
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
                Spacer(Modifier.weight(1f))
                // Portrait video top-right: ONLY Aspect Fit + PiP (Audio & Subs lives below!)
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(PlayerToolbarSurface)
                        .padding(horizontal = 4.dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    PlayerIconButton(
                        icon = Icons.Default.AspectRatio,
                        contentDescription = "Aspect ratio ($scaleModeLabel)",
                        onClick = onCycleAspect,
                        size = 34.dp,
                        iconSize = 18.dp,
                        transparent = true
                    )
                    PlayerIconButton(
                        icon = Icons.Default.PictureInPicture,
                        contentDescription = "PiP",
                        onClick = onEnterPiP,
                        size = 34.dp,
                        iconSize = 18.dp,
                        transparent = true
                    )
                }
            }
        }

        // ── Center Transport Deck ──
        Row(
            modifier = Modifier.align(Alignment.Center),
            horizontalArrangement = Arrangement.spacedBy(
                if (tv) 32.dp else if (compact) 20.dp else 28.dp
            ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlayerIconButton(
                icon = Icons.Default.Replay10,
                contentDescription = "Rewind 10 seconds",
                onClick = onSeekBack,
                size = if (tv) 52.dp else if (compact) 40.dp else 48.dp,
                iconSize = if (tv) 28.dp else if (compact) 22.dp else 26.dp,
                glass = true
            )
            if (isBuffering) {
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
                icon = Icons.Default.Forward10,
                contentDescription = "Forward 10 seconds",
                onClick = onSeekForward,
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
                    seekable = true,
                    onSeekTo = onSeekTo,
                    liveStream = false,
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
                    PlayerGlassActionPill(
                        label = "Audio & Subs",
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
