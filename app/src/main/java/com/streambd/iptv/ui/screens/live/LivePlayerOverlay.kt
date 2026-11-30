package com.streambd.iptv.ui.screens.live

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.FullscreenExit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureInPicture
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TvOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.components.FocusSurface
import com.streambd.iptv.ui.components.PlayerIconButton
import com.streambd.iptv.ui.components.PlayerProgress
import com.streambd.iptv.ui.components.PlayerScrim
import com.streambd.iptv.ui.components.PlayerTimeline
import com.streambd.iptv.ui.theme.PlayzCardBg
import com.streambd.iptv.ui.theme.PlayzLiveRed
import com.streambd.iptv.ui.theme.PlayzPrimary
import com.streambd.iptv.ui.theme.PlayzSurface

/**
 * Exact PlayZ TV Video Player Overlay (Screenshots 14, 15, 17 — `player_controller.xml`):
 *  • Safe `if (isLocked) { ... } else { ... }` (zero non-local return slot-table crashes!)
 *  • Continuous dark `#6E000000` full-frame scrim
 *  • Top bar: Left `←` + bold white Title; Right clean bare `🔊` Mute & `🔒` Lock icons
 *    (plus Channels/Servers icons in fullscreen when available)
 *  • Bottom control bar directly above red seekbar:
 *    `Aspect`, `PiP` (mobile), `⏪`, **Large White Circular `⏸/▶`**, `⏩`, `⚙`, `⛶`
 *  • Directly underneath: PlayZ bright `#FF0000` red seekbar + white dot thumb + `MM:SS` times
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
    @Suppress("UNUSED_PARAMETER") channelGroup: String = "",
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
    val playBtnSize = if (tv) 56.dp else if (compact) 42.dp else 48.dp
    val barIconBtnSize = if (tv) 44.dp else if (compact) 34.dp else 40.dp
    val barIconSize = if (tv) 24.dp else if (compact) 20.dp else 22.dp

    Box(modifier = modifier) {
        if (isLocked) {
            // Safe Unlock overlay (standard if/else branch so Compose slot table stays balanced)
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .then(insetsModifier)
                    .padding(horizontal = if (compact) 12.dp else 20.dp, vertical = if (compact) 10.dp else 16.dp)
            ) {
                FocusSurface(
                    onClick = onUnlock,
                    shape = RoundedCornerShape(100.dp),
                    containerColor = PlayzSurface.copy(alpha = 0.88f),
                    focusedContainerColor = PlayzPrimary,
                    restingBorderColor = PlayzPrimary,
                    ringColor = Color.White,
                    focusRequester = if (tv) unlockFocusRequester else null
                ) { _ ->
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LockOpen,
                            contentDescription = "Unlock",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Unlock",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        } else {
            PlayerScrim()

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
                    text = channelName,
                    color = Color.White,
                    fontSize = if (tv) 19.sp else if (compact) 15.5.sp else 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (isTvModeEnabled) {
                    PlayerIconButton(
                        icon = Icons.Default.TvOff,
                        contentDescription = "Turn Off TV Mode",
                        onClick = onTurnOffTvMode,
                        size = if (compact) 36.dp else 40.dp,
                        iconSize = 20.dp,
                        tint = PlayzLiveRed,
                        transparent = true
                    )
                }

                if (!compact && hasChannels) {
                    PlayerIconButton(
                        icon = Icons.AutoMirrored.Filled.List,
                        contentDescription = "Channels",
                        onClick = onOpenChannels,
                        size = 40.dp,
                        iconSize = 21.dp,
                        transparent = true
                    )
                }

                if (!compact && hasSources) {
                    PlayerIconButton(
                        icon = Icons.Default.Dns,
                        contentDescription = "Servers",
                        onClick = onOpenSources,
                        size = 40.dp,
                        iconSize = 20.dp,
                        transparent = true
                    )
                }

                PlayerIconButton(
                    icon = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff
                    else Icons.AutoMirrored.Filled.VolumeUp,
                    contentDescription = if (isMuted) "Unmute" else "Mute",
                    onClick = onToggleMute,
                    size = if (compact) 36.dp else 40.dp,
                    iconSize = if (compact) 20.dp else 22.dp,
                    transparent = true
                )

                if (!tv) {
                    PlayerIconButton(
                        icon = Icons.Default.Lock,
                        contentDescription = "Lock screen",
                        onClick = onLock,
                        size = if (compact) 36.dp else 40.dp,
                        iconSize = if (compact) 20.dp else 21.dp,
                        transparent = true
                    )
                }
            }

            // ── 2. Exact PlayZ TV Bottom Bar (Controls + Thin Red Seekbar) ──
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

                    if (!tv) {
                        PlayerIconButton(
                            icon = Icons.Default.PictureInPicture,
                            contentDescription = "Picture in Picture",
                            onClick = onEnterPiP,
                            size = barIconBtnSize,
                            iconSize = barIconSize,
                            transparent = true
                        )
                    }

                    PlayerIconButton(
                        icon = Icons.Default.FastRewind,
                        contentDescription = "Previous Channel",
                        onClick = onPrev,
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
                        contentDescription = "Next Channel",
                        onClick = onNext,
                        size = barIconBtnSize,
                        iconSize = barIconSize + 3.dp,
                        transparent = true
                    )

                    PlayerIconButton(
                        icon = Icons.Default.Settings,
                        contentDescription = "Quality & Audio Tracks",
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
                    } else if (hasSources && compact) {
                        PlayerIconButton(
                            icon = Icons.Default.Dns,
                            contentDescription = "Switch server",
                            onClick = onOpenSources,
                            size = barIconBtnSize,
                            iconSize = barIconSize,
                            transparent = true
                        )
                    }
                }

                Spacer(Modifier.height(if (compact) 2.dp else 4.dp))

                PlayerTimeline(
                    progress = progress,
                    seekable = isMediaSeekable(),
                    onSeekTo = onSeekTo,
                    liveStream = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
