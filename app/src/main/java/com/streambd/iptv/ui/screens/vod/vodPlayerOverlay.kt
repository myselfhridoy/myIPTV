package com.streambd.iptv.ui.screens.vod

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPicture
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.components.FocusSurface
import com.streambd.iptv.ui.components.PlayerGlassActionPill
import com.streambd.iptv.ui.components.PlayerIconButton
import com.streambd.iptv.ui.components.PlayerProgress
import com.streambd.iptv.ui.components.PlayerScrim
import com.streambd.iptv.ui.components.PlayerTimeline
import com.streambd.iptv.ui.theme.PlayzCardBg
import com.streambd.iptv.ui.theme.PlayzPrimary

/**
 * Exact PlayZ TV VOD & Network Stream Player Overlay (Screenshots 14, 15, 17):
 *  • Top bar: Left `←` + Title; Right `🔊` Mute + `🔒` Lock
 *  • Bottom control row: `Aspect`, `PiP`, `⏪ -10s`, Large White Circle `⏸/▶`, `⏩ +10s`, `⚙` Tracks, `⛶` Fullscreen
 *  • Directly underneath: PlayZ bright `#FF0000` red seekbar + `MM:SS` timestamps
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
    val playBtnSize = if (tv) 56.dp else if (compact) 42.dp else 48.dp
    val barIconBtnSize = if (tv) 44.dp else if (compact) 34.dp else 40.dp
    val barIconSize = if (tv) 24.dp else if (compact) 20.dp else 22.dp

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
                    .padding(16.dp)
            )
            return@Box
        }

        // ── 1. Exact PlayZ TV Top Bar (`← Title` ... `🔊` `🔒`) ──
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth()
                .then(insetsModifier)
                .padding(
                    horizontal = if (tv) 24.dp else if (compact) 8.dp else 16.dp,
                    vertical = if (tv) 14.dp else if (compact) 6.dp else 12.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            PlayerIconButton(
                icon = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back",
                onClick = onBack,
                size = if (compact) 36.dp else 42.dp,
                iconSize = if (compact) 21.dp else 23.dp,
                transparent = true
            )

            Spacer(Modifier.width(4.dp))

            Text(
                text = title?.takeIf { it.isNotBlank() } ?: "Now Playing",
                color = Color.White,
                fontSize = if (tv) 19.sp else if (compact) 15.5.sp else 18.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            PlayerIconButton(
                icon = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff
                else Icons.AutoMirrored.Filled.VolumeUp,
                contentDescription = if (isMuted) "Unmute" else "Mute",
                onClick = onToggleMute,
                size = if (compact) 36.dp else 40.dp,
                iconSize = if (compact) 20.dp else 22.dp,
                transparent = true
            )

            PlayerIconButton(
                icon = Icons.Default.Lock,
                contentDescription = "Lock screen",
                onClick = onLock,
                size = if (compact) 36.dp else 40.dp,
                iconSize = if (compact) 20.dp else 21.dp,
                transparent = true
            )
        }

        // ── 2. Exact PlayZ TV Bottom Bar (7 Icons + Red Seekbar) ──
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .then(insetsModifier)
                .padding(
                    horizontal = if (tv) 28.dp else if (compact) 8.dp else 20.dp,
                    vertical = if (tv) 14.dp else if (compact) 4.dp else 10.dp
                )
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PlayerIconButton(
                    icon = Icons.Default.AspectRatio,
                    contentDescription = "Aspect ratio ($scaleModeLabel)",
                    onClick = onCycleAspect,
                    size = barIconBtnSize,
                    iconSize = barIconSize,
                    transparent = true
                )

                PlayerIconButton(
                    icon = Icons.Default.PictureInPicture,
                    contentDescription = "Picture in Picture",
                    onClick = onEnterPiP,
                    size = barIconBtnSize,
                    iconSize = barIconSize,
                    transparent = true
                )

                PlayerIconButton(
                    icon = Icons.Default.FastRewind,
                    contentDescription = "Rewind 10 seconds",
                    onClick = onSeekBack,
                    size = barIconBtnSize,
                    iconSize = barIconSize + 3.dp,
                    transparent = true
                )

                if (isBuffering) {
                    Spacer(Modifier.size(playBtnSize))
                } else if (tv) {
                    FocusSurface(
                        onClick = onTogglePlay,
                        modifier = Modifier.size(playBtnSize),
                        shape = CircleShape,
                        containerColor = Color.White,
                        focusedContainerColor = PlayzPrimary,
                        ringColor = Color.White,
                        focusRequester = playPauseFocusRequester
                    ) { focused ->
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = if (focused) Color.White else PlayzCardBg,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .size(playBtnSize)
                            .focusRequester(playPauseFocusRequester)
                            .clip(CircleShape)
                            .background(Color.White)
                            .clickable(onClick = onTogglePlay),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = Color(0xFF141824),
                            modifier = Modifier.size(if (compact) 24.dp else 28.dp)
                        )
                    }
                }

                PlayerIconButton(
                    icon = Icons.Default.FastForward,
                    contentDescription = "Forward 10 seconds",
                    onClick = onSeekForward,
                    size = barIconBtnSize,
                    iconSize = barIconSize + 3.dp,
                    transparent = true
                )

                PlayerIconButton(
                    icon = Icons.Default.Settings,
                    contentDescription = "Audio & Subtitles",
                    onClick = onOpenTracks,
                    size = barIconBtnSize,
                    iconSize = barIconSize,
                    transparent = true
                )

                if (showFullscreenButton) {
                    PlayerIconButton(
                        icon = if (isFullscreen) Icons.Default.FullscreenExit
                        else Icons.Default.Fullscreen,
                        contentDescription = if (isFullscreen) "Exit fullscreen" else "Fullscreen",
                        onClick = onToggleFullscreen,
                        size = barIconBtnSize,
                        iconSize = barIconSize + 2.dp,
                        transparent = true
                    )
                }
            }

            Spacer(Modifier.height(if (compact) 2.dp else 4.dp))

            PlayerTimeline(
                progress = progress,
                seekable = true,
                onSeekTo = onSeekTo,
                liveStream = false,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
