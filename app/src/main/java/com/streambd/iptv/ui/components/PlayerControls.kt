package com.streambd.iptv.ui.components

import android.content.Context
import android.media.AudioManager
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.BrightnessHigh
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.theme.PlayerButtonFocused
import com.streambd.iptv.ui.theme.PlayerButtonSurface
import com.streambd.iptv.ui.theme.PlayerOnDark
import com.streambd.iptv.ui.theme.PlayerOnDarkSecondary
import com.streambd.iptv.ui.theme.PlayerToolbarSurface
import com.streambd.iptv.ui.theme.PlayzCardBg
import com.streambd.iptv.ui.theme.PlayzCardStroke
import com.streambd.iptv.ui.theme.PlayzPrimary
import com.streambd.iptv.ui.theme.PlayzSurface
import com.streambd.iptv.ui.theme.PlayzTabActiveGlow
import com.streambd.iptv.ui.theme.PlayzWhite
import com.streambd.iptv.ui.theme.SemanticRating
import com.streambd.iptv.ui.viewmodels.PlayerListEntry
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private val TimelineRowHeight = 36.dp
private const val LIVE_WINDOW_MAX_MS = 10 * 60 * 1000L

enum class PlayerGestureKind { Brightness, Volume }

/**
 * Rock-solid fullscreen mobile vertical-swipe gesture handler:
 *  • Left half vertical drag  → smoothly adjusts window screen brightness (5%–100%)
 *  • Right half vertical drag → smoothly adjusts STREAM_MUSIC media volume (0%–100%)
 *
 * Uses anchor-based drag math (zero drift), dominant-axis locking (no conflict with
 * horizontal swipes), top/bottom system edge-zone guards, `rememberUpdatedState`
 * (never restarts mid-drag), and throttled WindowManager updates (eliminates stutter/shaking!).
 */
fun Modifier.playerBrightnessVolumeGestures(
    enabled: Boolean,
    activity: ComponentActivity?,
    context: Context,
    onGestureUpdate: (kind: PlayerGestureKind?, level: Float) -> Unit
): Modifier = composed {
    val latestOnUpdate by rememberUpdatedState(onGestureUpdate)
    val density = LocalDensity.current
    val edgeGuardPx = with(density) { 42.dp.toPx() }

    if (!enabled) {
        Modifier
    } else {
        Modifier.pointerInput(enabled, activity, context) {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            val touchSlop = viewConfiguration.touchSlop

            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                val startPos = down.position
                val h = size.height.toFloat()
                val w = size.width.toFloat()

                // Ignore system status/navigation bar & bottom seekbar edge zones
                if (h <= 0f || w <= 0f || startPos.y < edgeGuardPx || startPos.y > (h - edgeGuardPx)) {
                    return@awaitEachGesture
                }

                var activeKind: PlayerGestureKind? = null
                var lockedOut = false
                var startLevel = 0.5f
                var anchorY = startPos.y
                var maxVol = 15
                var lastAppliedVol = -1
                var lastAppliedBrightness = -1f
                var lastReportedLevel = -1f
                var currentLevel = 0.5f

                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break

                    if (activeKind == null && !lockedOut) {
                        val totalDx = change.position.x - startPos.x
                        val totalDy = change.position.y - startPos.y
                        val absDx = abs(totalDx)
                        val absDy = abs(totalDy)

                        if (absDx > touchSlop || absDy > touchSlop) {
                            // Only engage if clearly vertical; otherwise let horizontal gestures handle it
                            if (absDy > absDx * 1.35f) {
                                anchorY = change.position.y
                                val isLeft = startPos.x < w * 0.5f
                                if (isLeft) {
                                    activeKind = PlayerGestureKind.Brightness
                                    val cur = activity?.window?.attributes?.screenBrightness ?: -1f
                                    startLevel = if (cur in 0f..1f) cur else {
                                        runCatching {
                                            Settings.System.getInt(
                                                context.contentResolver,
                                                Settings.System.SCREEN_BRIGHTNESS
                                            ) / 255f
                                        }.getOrDefault(0.5f)
                                    }.coerceIn(0.05f, 1f)
                                    lastAppliedBrightness = startLevel
                                } else {
                                    activeKind = PlayerGestureKind.Volume
                                    maxVol = (audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15)
                                        .coerceAtLeast(1)
                                    val cur = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0
                                    lastAppliedVol = cur
                                    startLevel = (cur.toFloat() / maxVol.toFloat()).coerceIn(0f, 1f)
                                }
                                currentLevel = startLevel
                                lastReportedLevel = startLevel
                                latestOnUpdate(activeKind, currentLevel)
                                change.consume()
                            } else {
                                lockedOut = true
                                break
                            }
                        }
                    } else if (activeKind != null) {
                        if (change.positionChange() != Offset.Zero) {
                            change.consume()
                        }
                        val rangePx = (h * 0.65f).coerceAtLeast(180f)
                        val delta = (anchorY - change.position.y) / rangePx

                        when (activeKind) {
                            PlayerGestureKind.Brightness -> {
                                currentLevel = (startLevel + delta).coerceIn(0.05f, 1f)
                                // Throttle WindowManager relayouts to 1.5% steps to prevent frame jitter
                                if (abs(currentLevel - lastAppliedBrightness) >= 0.015f ||
                                    currentLevel <= 0.051f || currentLevel >= 0.999f
                                ) {
                                    activity?.window?.let { window ->
                                        val lp = window.attributes
                                        lp.screenBrightness = currentLevel
                                        window.attributes = lp
                                    }
                                    lastAppliedBrightness = currentLevel
                                }
                                if (abs(currentLevel - lastReportedLevel) >= 0.01f ||
                                    currentLevel <= 0.051f || currentLevel >= 0.999f
                                ) {
                                    lastReportedLevel = currentLevel
                                    latestOnUpdate(activeKind, currentLevel)
                                }
                            }
                            PlayerGestureKind.Volume -> {
                                val rawLevel = (startLevel + delta).coerceIn(0f, 1f)
                                val targetVol = (rawLevel * maxVol).roundToInt().coerceIn(0, maxVol)
                                if (targetVol != lastAppliedVol) {
                                    runCatching {
                                        audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                                    }
                                    lastAppliedVol = targetVol
                                    currentLevel = (targetVol.toFloat() / maxVol.toFloat()).coerceIn(0f, 1f)
                                    lastReportedLevel = currentLevel
                                    latestOnUpdate(activeKind, currentLevel)
                                }
                            }
                            null -> Unit
                        }
                    }
                }

                if (activeKind != null) {
                    latestOnUpdate(null, currentLevel)
                }
            }
        }
    }
}

/** Restores system automatic brightness when leaving the player. */
fun resetPlayerBrightness(activity: ComponentActivity?) {
    activity?.window?.let { window ->
        val lp = window.attributes
        if (lp.screenBrightness != WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE) {
            lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            window.attributes = lp
        }
    }
}

/**
 * Material 3 Expressive circular transport / action button drawn over video.
 * Always dark-adapted with ZERO fake glass borders.
 * Set [transparent] = true when placed inside a unified M3 floating toolbar pill
 * so there are NEVER double borders or nested capsules!
 */
@Composable
fun PlayerIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp,
    tint: Color = PlayerOnDark,
    focusRequester: FocusRequester? = null,
    glass: Boolean = false,
    transparent: Boolean = false
) {
    val tv = LocalDeviceProfile.current.isTv
    val bg = when {
        transparent -> Color.Transparent
        glass || tv -> PlayerButtonSurface
        else -> Color(0x9912141B)
    }

    FocusSurface(
        onClick = onClick,
        modifier = modifier.size(size),
        shape = CircleShape,
        containerColor = bg,
        focusedContainerColor = PlayerButtonFocused,
        showRing = false,
        focusScale = if (tv) 1.08f else 1f,
        focusRequester = focusRequester
    ) { focused ->
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (focused) Color(0xFF111318) else tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Material 3 Expressive dark-adapted action pill over video (zero fake borders).
 */
@Composable
fun PlayerGlassActionPill(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    focusRequester: FocusRequester? = null
) {
    val tv = LocalDeviceProfile.current.isTv
    val pillShape = RoundedCornerShape(50)

    FocusSurface(
        onClick = onClick,
        modifier = modifier,
        shape = pillShape,
        containerColor = if (highlighted) PlayerButtonFocused else PlayerButtonSurface,
        focusedContainerColor = PlayerButtonFocused,
        showRing = false,
        focusScale = if (tv) 1.05f else 1f,
        focusRequester = focusRequester
    ) { focused ->
        val fg = if (focused || highlighted) Color(0xFF111318) else PlayerOnDark
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                color = fg,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

/**
 * PlayZ TV seamless full-frame controller scrim (`player_controller.xml` `#6E000000` base):
 * Continuous single-layer dark wash across 100% of the video frame so there is NEVER a
 * clear horizontal band across the middle when controls are shown.
 */
@Composable
fun PlayerScrim(modifier: Modifier = Modifier) {
    val fullBrush = remember {
        Brush.verticalGradient(
            0.00f to Color(0x9E000000),
            0.25f to Color(0x73000000),
            0.50f to Color(0x6E000000),
            0.75f to Color(0x78000000),
            1.00f to Color(0xB8000000)
        )
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(fullBrush)
    )
}

/**
 * Stabilized vertical Brightness / Volume HUD over video:
 *  • Fixed `58.dp` width + tabular numerals so the pill NEVER wobbles horizontally as % changes
 *  • Smoothly interpolated fill height (`70ms`) so discrete volume steps glide smoothly
 */
@Composable
fun PlayerGestureHud(
    kind: PlayerGestureKind,
    level: Float,
    modifier: Modifier = Modifier
) {
    val clamped = level.coerceIn(0f, 1f)
    val animatedFill by animateFloatAsState(
        targetValue = clamped,
        animationSpec = tween(durationMillis = 70, easing = FastOutSlowInEasing),
        label = "gestureHudFill"
    )
    val percent = (clamped * 100).roundToInt()
    val icon = when (kind) {
        PlayerGestureKind.Brightness -> Icons.Default.BrightnessHigh
        PlayerGestureKind.Volume ->
            if (clamped <= 0.01f) Icons.AutoMirrored.Filled.VolumeOff
            else Icons.AutoMirrored.Filled.VolumeUp
    }

    Column(
        modifier = modifier
            .width(58.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(PlayerToolbarSurface)
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = PlayerOnDark,
            modifier = Modifier.size(20.dp)
        )
        Box(
            modifier = Modifier
                .width(6.dp)
                .height(92.dp)
                .clip(RoundedCornerShape(50))
                .background(PlayerOnDark.copy(alpha = 0.22f)),
            contentAlignment = Alignment.BottomCenter
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(animatedFill.coerceAtLeast(0.03f))
                    .clip(RoundedCornerShape(50))
                    .background(PlayzPrimary)
            )
        }
        Text(
            text = "$percent%",
            color = PlayerOnDark,
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/** Material 3 Expressive seek indicator pill (`-10s` / `+10s`). */
@Composable
fun PlayerSeekFeedbackPill(
    text: String,
    isForward: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(PlayerToolbarSurface)
            .padding(horizontal = 22.dp, vertical = 14.dp)
    ) {
        Icon(
            imageVector = if (isForward) Icons.Default.FastForward else Icons.Default.FastRewind,
            contentDescription = null,
            tint = PlayerOnDark,
            modifier = Modifier.size(32.dp)
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = text,
            color = PlayerOnDark,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
    }
}

/** Material 3 Expressive Slide-in Fullscreen Channel Drawer. */
@Composable
fun FullscreenChannelDrawer(
    heading: String,
    entries: List<PlayerListEntry>,
    currentKey: String,
    onSelect: (PlayerListEntry) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    // Hoisted by the caller: the drawer is removed from composition when it
    // closes (AnimatedVisibility), so its last focused channel must be saved outside.
    // A stable entry key also survives insertions, removals and playlist reordering.
    rememberedFocusKey: String? = null,
    onFocusKeyChanged: (String) -> Unit = {}
) {
    val isTv = LocalDeviceProfile.current.isTv
    val drawerWidth = if (isTv) 360.dp else 308.dp
    val drawerShape = RoundedCornerShape(topStart = 28.dp, bottomStart = 28.dp)

    val currentIndex = remember(entries, currentKey) {
        entries.indexOfFirst { it.key == currentKey }.coerceAtLeast(0)
    }
    // Restore the same channel, not merely the same row number, after list updates.
    val rememberedIndex = remember(entries, rememberedFocusKey) {
        rememberedFocusKey?.let { key -> entries.indexOfFirst { it.key == key } } ?: -1
    }
    val focusIndex = rememberedIndex.takeIf { it in entries.indices } ?: currentIndex
    val focusEntryKey = entries.getOrNull(focusIndex)?.key
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = (focusIndex - 2).coerceAtLeast(0)
    )
    val selectedFocusRequester = remember { FocusRequester() }

    // awaitFocus() retries every frame: the drawer slides in, and on low-end
    // boxes the row is often attached 200-400 ms later. Re-key this effect by
    // channel identity as well as index so a reordered list restores focus.
    LaunchedEffect(entries.size, isTv, focusEntryKey) {
        if (isTv && entries.isNotEmpty()) {
            listState.scrollToItem((focusIndex - 2).coerceAtLeast(0))
            selectedFocusRequester.awaitFocus()
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.50f))
                // Tap-to-dismiss WITHOUT `clickable`: clickable() makes the
                // full-screen scrim a focusable node, so when the list failed
                // to take focus the D-pad focus landed here — an invisible ring
                // over the whole screen and no way to move into the list.
                .pointerInput(onDismiss) {
                    detectTapGestures { onDismiss() }
                }
        )

        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(drawerWidth)
                .fillMaxHeight()
                .clip(drawerShape)
                .background(PlayzSurface)
                // LEFT / BACK leave the drawer (it slides in from the right),
                // so a TV remote can always get back to the player.
                .onPreviewKeyEvent { event ->
                    if (event.type != KeyEventType.KeyUp) return@onPreviewKeyEvent false
                    when (event.key) {
                        Key.Back, Key.Escape, Key.DirectionLeft -> {
                            onDismiss()
                            true
                        }
                        else -> false
                    }
                }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = heading,
                        color = PlayerOnDark,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${entries.size} channel${if (entries.size == 1) "" else "s"}",
                        color = PlayerOnDarkSecondary,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                PlayerIconButton(
                    icon = Icons.Default.Close,
                    contentDescription = "Close channels",
                    onClick = onDismiss,
                    size = 38.dp,
                    iconSize = 18.dp,
                    glass = true
                )
            }

            HorizontalDivider(thickness = 1.dp, color = PlayzCardStroke)

            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .focusGroup(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(
                    items = entries,
                    key = { index, e -> "drawer_${index}_${e.key}" }
                ) { index, entry ->
                    val isCurrent = entry.key == currentKey
                    FocusSurface(
                        onClick = { onSelect(entry) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { if (it.isFocused) onFocusKeyChanged(entry.key) },
                        shape = RoundedCornerShape(10.dp),
                        containerColor = if (isCurrent) PlayzTabActiveGlow else PlayzCardBg,
                        focusedContainerColor = PlayerButtonFocused,
                        restingBorderColor = if (isCurrent) PlayzPrimary else PlayzCardStroke,
                        ringColor = PlayzPrimary,
                        showRing = false,
                        focusScale = 1f,
                        focusRequester = if (index == focusIndex) selectedFocusRequester else null,
                        contentAlignment = Alignment.CenterStart,
                        propagateMinConstraints = true
                    ) { focused ->
                        val fg = when {
                            focused -> Color(0xFF111318)
                            else -> PlayerOnDark
                        }
                        val sub = when {
                            focused -> Color(0xB3111318)
                            else -> PlayerOnDarkSecondary
                        }

                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(PlayzWhite)
                                    .padding(4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                RemoteImage(
                                    url = entry.imageUrl,
                                    label = entry.title,
                                    contentScale = ContentScale.Fit,
                                    describe = false,
                                    sizeHint = ImageSizeHint.Icon,
                                    fallbackColor = Color(0xFF121A27),
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.title,
                                    color = fg,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isCurrent || focused) FontWeight.SemiBold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!entry.subtitle.isNullOrBlank()) {
                                    Text(
                                        text = entry.subtitle,
                                        color = sub,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (isCurrent) {
                                Spacer(Modifier.width(8.dp))
                                EqualizerBars(
                                    color = if (focused) Color(0xFF111318) else PlayzPrimary,
                                    barCount = 3,
                                    barWidth = 2.5.dp,
                                    maxHeight = 12.dp,
                                    minHeight = 3.dp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Material 3 Expressive dark-adapted playback error card over video. */
@Composable
fun PlaybackErrorPanel(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = "Playback Error",
    hint: String? = null,
    cause: String? = null,
    compact: Boolean = false,
    onVerify: (() -> Unit)? = null
) {
    val scheme = MaterialTheme.colorScheme
    val cardShape = RoundedCornerShape(24.dp)

    if (compact) {
        Column(
            modifier = modifier
                .padding(horizontal = 16.dp)
                .widthIn(max = 320.dp)
                .clip(cardShape)
                .background(PlayerToolbarSurface)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.ErrorOutline,
                    contentDescription = null,
                    tint = scheme.error,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = title,
                    color = PlayerOnDark,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = message,
                color = PlayerOnDarkSecondary,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppButton(
                    text = "Retry",
                    onClick = onRetry,
                    icon = Icons.Default.Refresh,
                    size = AppButtonSize.Compact,
                    modifier = Modifier.initialFocus()
                )
                if (onVerify != null) {
                    AppButton(
                        text = "Verify site", onClick = onVerify,
                        style = AppButtonStyle.Secondary, size = AppButtonSize.Compact
                    )
                }
            }
        }
        return
    }

    Column(
        modifier = modifier
            .padding(24.dp)
            .widthIn(max = 460.dp)
            .clip(cardShape)
            .background(PlayerToolbarSurface)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Default.ErrorOutline,
            contentDescription = null,
            tint = scheme.error,
            modifier = Modifier.size(40.dp)
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = title,
            color = PlayerOnDark,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = message,
            color = PlayerOnDark.copy(alpha = 0.9f),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center
        )
        if (!hint.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = hint,
                color = SemanticRating,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center
            )
        }
        if (!cause.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Cause: $cause",
                color = PlayerOnDarkSecondary,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                maxLines = 3
            )
        }
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppButton(
                text = "Retry Stream",
                onClick = onRetry,
                icon = Icons.Default.Refresh,
                modifier = Modifier.initialFocus()
            )
            if (onVerify != null) {
                AppButton(text = "Verify site", onClick = onVerify, style = AppButtonStyle.Secondary)
            }
        }
    }
}

/** Material 3 Expressive channel zap info card over video. */
@Composable
fun ChannelInfoCard(
    name: String,
    group: String,
    logoUrl: String?,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(PlayerToolbarSurface)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF282C38))
                .padding(6.dp),
            contentAlignment = Alignment.Center
        ) {
            RemoteImage(
                url = logoUrl,
                label = name,
                contentScale = ContentScale.Fit,
                describe = false,
                sizeHint = ImageSizeHint.Icon,
                modifier = Modifier.fillMaxSize()
            )
        }
        Spacer(Modifier.width(14.dp))
        Column {
            Text(
                text = name,
                color = PlayerOnDark,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (group.isNotBlank()) {
                Text(
                    text = group,
                    color = PlayerOnDarkSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Material 3 TV remote digit input badge. */
@Composable
fun ChannelNumberBadge(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .background(PlayerToolbarSurface)
            .padding(horizontal = 22.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = PlayerOnDark,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
    }
}

/* ═══════════════════════════════════════════════════════════════════════════
 * TIMELINE / SEEKBAR
 * ═══════════════════════════════════════════════════════════════════════════ */

@Composable
fun PlayerSeekBar(
    positionMs: Long,
    durationMs: Long,
    bufferedMs: Long,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    activeColor: Color = Color(0xFFFF0000),
    commitOnRelease: Boolean = false,
    showThumb: Boolean = true,
    onScrubPreviewMs: ((Long?) -> Unit)? = null
) {
    val safeDuration = durationMs.coerceAtLeast(1L)
    val reduceMotion = LocalDeviceProfile.current.reduceMotion

    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableStateOf(0f) }

    val latestDuration by rememberUpdatedState(durationMs)
    val latestOnSeekTo by rememberUpdatedState(onSeekTo)
    val latestOnPreview by rememberUpdatedState(onScrubPreviewMs)
    val latestCommitOnRelease by rememberUpdatedState(commitOnRelease)

    val rawFraction = if (dragging) dragFraction
    else (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)

    val animate = !dragging && !reduceMotion
    val displayedFraction by animateFloatAsState(
        targetValue = rawFraction,
        animationSpec = if (animate) tween(220, easing = FastOutSlowInEasing) else snap(),
        label = "seekBarFraction"
    )
    val bufferedFraction = (bufferedMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)

    BoxWithConstraints(
        modifier = modifier
            .height(TimelineRowHeight)
            .then(
                if (enabled) {
                    Modifier
                        .pointerInput(enabled) {
                            detectTapGestures { offset ->
                                val dur = latestDuration
                                if (dur <= 0L) return@detectTapGestures
                                val f = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                latestOnSeekTo((f * dur).toLong())
                            }
                        }
                        .pointerInput(enabled) {
                            detectHorizontalDragGestures(
                                onDragStart = { offset ->
                                    val dur = latestDuration
                                    if (dur <= 0L) return@detectHorizontalDragGestures
                                    dragging = true
                                    dragFraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                    latestOnPreview?.invoke((dragFraction * dur).toLong())
                                },
                                onDragEnd = {
                                    val dur = latestDuration
                                    if (dragging && dur > 0L) {
                                        latestOnSeekTo((dragFraction * dur).toLong())
                                    }
                                    dragging = false
                                    latestOnPreview?.invoke(null)
                                },
                                onDragCancel = {
                                    dragging = false
                                    latestOnPreview?.invoke(null)
                                },
                                onHorizontalDrag = { change, _ ->
                                    val dur = latestDuration
                                    if (!dragging || dur <= 0L) return@detectHorizontalDragGestures
                                    change.consume()
                                    dragFraction =
                                        (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                    val target = (dragFraction * dur).toLong()
                                    latestOnPreview?.invoke(target)
                                    if (!latestCommitOnRelease) latestOnSeekTo(target)
                                }
                            )
                        }
                } else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        val trackHeight = if (dragging) 4.dp else 2.8.dp
        val thumbRadius = if (dragging) 7.5.dp else 5.5.dp
        val density = LocalDensity.current
        val trackWidthPx = with(density) { maxWidth.toPx() }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(22.dp)
        ) {
            val y = size.height / 2f
            val strokePx = trackHeight.toPx()

            drawLine(
                color = Color.White.copy(alpha = 0.28f),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )
            if (bufferedFraction > 0f) {
                drawLine(
                    color = Color.White.copy(alpha = 0.85f),
                    start = Offset(0f, y),
                    end = Offset(size.width * bufferedFraction, y),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round
                )
            }
            val filledX = size.width * displayedFraction
            if (displayedFraction > 0f) {
                drawLine(
                    color = activeColor,
                    start = Offset(0f, y),
                    end = Offset(filledX, y),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round
                )
            }
            if (showThumb) {
                if (dragging) {
                    drawCircle(
                        color = Color.White.copy(alpha = 0.28f),
                        radius = thumbRadius.toPx() * 1.8f,
                        center = Offset(filledX, y)
                    )
                }
                drawCircle(
                    color = Color.White,
                    radius = thumbRadius.toPx(),
                    center = Offset(filledX, y)
                )
            }
        }

        if (dragging && durationMs > 0L) {
            val previewMs = (dragFraction * durationMs).toLong()
            val bubbleHalfPx = with(density) { 36.dp.toPx() }
            val centerX = (trackWidthPx * dragFraction)
                .coerceIn(bubbleHalfPx, (trackWidthPx - bubbleHalfPx).coerceAtLeast(bubbleHalfPx))
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset {
                        IntOffset(
                            x = (centerX - bubbleHalfPx).toInt(),
                            y = (-30.dp.toPx()).toInt()
                        )
                    }
                    .clip(RoundedCornerShape(8.dp))
                    .background(PlayerToolbarSurface)
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            ) {
                Text(
                    text = formatPlayerTime(previewMs),
                    color = PlayerOnDark,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/**
 * Exact PlayZ TV Seekbar for BOTH Live & VOD (Screenshots 14 & 15):
 *  • Whenever `duration > 0` (VOD movies OR Live HLS sliding DVR window like `00:13 / 00:24`):
 *    shows real `MM:SS` position | red filled + white buffered track + white thumb | `MM:SS` duration,
 *    with smooth scrub without drag cancellations.
 *  • When `duration <= 0` (continuous non-DVR live stream):
 *    shows pulsing red `LIVE` badge | full red live bar | elapsed time (or `LIVE`).
 */
@Composable
fun PlayerTimeline(
    progress: PlayerProgress,
    seekable: Boolean,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier,
    liveStream: Boolean = false,
    commitOnRelease: Boolean = false
) {
    val rawPos = progress.position.coerceAtLeast(0L)
    val rawDur = progress.duration.coerceAtLeast(0L)
    val rawBuf = progress.buffered.coerceAtLeast(0L)
    val tv = LocalDeviceProfile.current.isTv

    var previewMs by remember { mutableStateOf<Long?>(null) }

    val isLiveHint = liveStream || progress.isLiveStream
    val hasDuration = rawDur > 0L
    val isLiveLongWindow = isLiveHint && hasDuration && rawDur > LIVE_WINDOW_MAX_MS
    val windowStart = if (isLiveLongWindow) (rawDur - LIVE_WINDOW_MAX_MS).coerceAtLeast(0L) else 0L
    val displayPos = ((previewMs ?: rawPos) - windowStart).coerceAtLeast(0L)
    val displayDur = if (isLiveLongWindow) (rawDur - windowStart).coerceAtLeast(1L) else rawDur
    val displayBuf = (rawBuf - windowStart).coerceAtLeast(0L)

    val canScrub = hasDuration && (seekable || !isLiveHint)
    val activeTrackColor = Color(0xFFFF0000)

    Row(
        modifier = modifier.height(TimelineRowHeight),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (hasDuration) {
            Text(
                text = formatPlayerTime(displayPos.coerceAtMost(displayDur)),
                color = PlayerOnDark,
                style = if (tv) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(Color.White)
                )
                Text(
                    text = "LIVE",
                    color = Color.White,
                    style = if (tv) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
            }
        }

        Spacer(Modifier.width(10.dp))

        if (hasDuration) {
            PlayerSeekBar(
                positionMs = displayPos.coerceAtMost(displayDur),
                durationMs = displayDur,
                bufferedMs = displayBuf.coerceAtMost(displayDur),
                onSeekTo = { offsetMs ->
                    val target = (windowStart + offsetMs).coerceIn(0L, rawDur)
                    progress.overridePosition(target)
                    onSeekTo(target)
                },
                enabled = canScrub,
                activeColor = activeTrackColor,
                commitOnRelease = commitOnRelease,
                showThumb = true,
                onScrubPreviewMs = { offset ->
                    progress.holdPosition = offset != null
                    previewMs = offset?.let { windowStart + it }
                },
                modifier = Modifier.weight(1f)
            )
        } else {
            PlayerSeekBar(
                positionMs = 1L,
                durationMs = 1L,
                bufferedMs = 1L,
                onSeekTo = {},
                enabled = false,
                activeColor = activeTrackColor,
                showThumb = false,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.width(10.dp))

        if (hasDuration) {
            Text(
                text = formatPlayerTime(displayDur),
                color = PlayerOnDark,
                style = if (tv) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        } else if (rawPos > 0L) {
            Text(
                text = formatPlayerTime(rawPos),
                color = PlayerOnDarkSecondary,
                style = if (tv) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.labelMedium,
                maxLines = 1
            )
        }
    }
}

fun formatPlayerTime(ms: Long): String {
    if (ms <= 0L) return "00:00"
    val totalSec = ms / 1000L
    val hours = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hours > 0L) String.format(Locale.US, "%d:%02d:%02d", hours, mins, secs)
    else String.format(Locale.US, "%02d:%02d", mins, secs)
}

/* ═══════════════════════════════════════════════════════════════════════════
 * LOADING INDICATOR
 * ═══════════════════════════════════════════════════════════════════════════ */

@Composable
fun rememberLoadingElapsed(loading: Boolean): Int {
    var seconds by remember { mutableStateOf(0) }
    LaunchedEffect(loading) {
        if (!loading) {
            seconds = 0
            return@LaunchedEffect
        }
        val start = System.currentTimeMillis()
        while (isActive) {
            delay(1000)
            seconds = ((System.currentTimeMillis() - start) / 1000L).toInt()
        }
    }
    return seconds
}

@Composable
fun PlayerLoadingIndicator(
    visible: Boolean,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onRetry: (() -> Unit)? = null,
    forceHide: Boolean = false,
    onVerify: (() -> Unit)? = null
) {
    val tv = LocalDeviceProfile.current.isTv
    var shown by remember { mutableStateOf(visible && !forceHide) }
    var shownAt by remember { mutableStateOf(if (visible && !forceHide) System.currentTimeMillis() else 0L) }

    LaunchedEffect(visible, forceHide) {
        if (forceHide) {
            shown = false
            return@LaunchedEffect
        }
        if (visible) {
            if (!shown) {
                delay(180)
                shown = true
                shownAt = System.currentTimeMillis()
            }
        } else if (shown) {
            val remaining = 300L - (System.currentTimeMillis() - shownAt)
            if (remaining > 0) delay(remaining)
            shown = false
        }
    }

    AnimatedVisibility(
        visible = shown,
        enter = fadeIn(tween(150)),
        exit = fadeOut(tween(180)),
        modifier = modifier
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(PlayerToolbarSurface)
                    .padding(
                        horizontal = if (subtitle != null) 18.dp else 14.dp,
                        vertical = 12.dp
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator(
                    color = PlayerOnDark,
                    trackColor = PlayerOnDark.copy(alpha = 0.2f),
                    strokeWidth = if (tv) 3.dp else 2.5.dp,
                    modifier = Modifier.size(if (tv) 30.dp else 24.dp)
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = PlayerOnDark,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            if (onRetry != null || onVerify != null) {
                Spacer(Modifier.height(14.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (onRetry != null) {
                        AppButton(
                            text = "Retry", onClick = onRetry,
                            icon = Icons.Default.Refresh, size = AppButtonSize.Compact
                        )
                    }
                    if (onVerify != null) {
                        AppButton(
                            text = "Verify site", onClick = onVerify,
                            style = AppButtonStyle.Secondary, size = AppButtonSize.Compact,
                            modifier = Modifier.initialFocus()
                        )
                    }
                }
            }
        }
    }
}
