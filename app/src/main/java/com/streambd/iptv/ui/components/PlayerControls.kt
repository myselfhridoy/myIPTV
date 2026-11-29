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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.theme.GlassBorderBrush
import com.streambd.iptv.ui.theme.GlassDockBackground
import com.streambd.iptv.ui.theme.GlassFillBright
import com.streambd.iptv.ui.theme.GlassFillSubtle
import com.streambd.iptv.ui.theme.GlassOverlaySoft
import com.streambd.iptv.ui.theme.GlassSurfaceSheen
import com.streambd.iptv.ui.theme.GraphiteHairline
import com.streambd.iptv.ui.theme.LogoTileBase
import com.streambd.iptv.ui.theme.SemanticLive
import com.streambd.iptv.ui.theme.SemanticRating
import com.streambd.iptv.ui.theme.TextSecondary
import com.streambd.iptv.ui.viewmodels.PlayerListEntry
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlin.math.roundToInt

private val TimelineRowHeight = 44.dp
private const val LIVE_WINDOW_MAX_MS = 10 * 60 * 1000L
private const val LIVE_EDGE_TOLERANCE_MS = 30 * 1000L

enum class PlayerGestureKind { Brightness, Volume }

/**
 * Fullscreen mobile vertical-swipe gesture handler:
 *  • Left half vertical drag  → adjusts window screen brightness (5%–100%)
 *  • Right half vertical drag → adjusts STREAM_MUSIC media volume (0%–100%)
 *
 * No-ops completely when [enabled] is false (portrait, locked, TV, PiP).
 */
fun Modifier.playerBrightnessVolumeGestures(
    enabled: Boolean,
    activity: ComponentActivity?,
    context: Context,
    onGestureUpdate: (kind: PlayerGestureKind?, level: Float) -> Unit
): Modifier = if (!enabled) this else this.pointerInput(activity, context) {
    var activeKind: PlayerGestureKind? = null
    var level = 0.5f
    var maxVol = 15
    var lastAppliedVol = -1
    val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    detectVerticalDragGestures(
        onDragStart = { startOffset ->
            val isLeft = startOffset.x < size.width * 0.5f
            if (isLeft) {
                activeKind = PlayerGestureKind.Brightness
                val current = activity?.window?.attributes?.screenBrightness ?: -1f
                level = if (current in 0f..1f) current else {
                    runCatching {
                        Settings.System.getInt(
                            context.contentResolver,
                            Settings.System.SCREEN_BRIGHTNESS
                        ) / 255f
                    }.getOrDefault(0.5f)
                }.coerceIn(0.05f, 1f)
            } else {
                activeKind = PlayerGestureKind.Volume
                maxVol = (audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 15)
                    .coerceAtLeast(1)
                val cur = audioManager?.getStreamVolume(AudioManager.STREAM_MUSIC) ?: 0
                lastAppliedVol = cur
                level = (cur.toFloat() / maxVol.toFloat()).coerceIn(0f, 1f)
            }
            onGestureUpdate(activeKind, level)
        },
        onVerticalDrag = { change, dragAmount ->
            val kind = activeKind ?: return@detectVerticalDragGestures
            change.consume()
            val rangePx = (size.height.toFloat() * 0.68f).coerceAtLeast(180f)
            val delta = -dragAmount / rangePx
            when (kind) {
                PlayerGestureKind.Brightness -> {
                    level = (level + delta).coerceIn(0.05f, 1f)
                    activity?.window?.let { window ->
                        val lp = window.attributes
                        lp.screenBrightness = level
                        window.attributes = lp
                    }
                    onGestureUpdate(kind, level)
                }
                PlayerGestureKind.Volume -> {
                    level = (level + delta).coerceIn(0f, 1f)
                    val targetVol = (level * maxVol).roundToInt().coerceIn(0, maxVol)
                    if (targetVol != lastAppliedVol) {
                        runCatching {
                            audioManager?.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
                        }
                        lastAppliedVol = targetVol
                    }
                    onGestureUpdate(kind, level)
                }
            }
        },
        onDragEnd = {
            activeKind = null
            onGestureUpdate(null, level)
        },
        onDragCancel = {
            activeKind = null
            onGestureUpdate(null, level)
        }
    )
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
 * Circular Liquid Glass transport / action button drawn over video.
 */
@Composable
fun PlayerIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 22.dp,
    tint: Color = Color.White,
    focusRequester: FocusRequester? = null,
    glass: Boolean = false
) {
    val tv = LocalDeviceProfile.current.isTv
    val showGlass = glass || tv

    FocusSurface(
        onClick = onClick,
        modifier = modifier.size(size),
        shape = CircleShape,
        containerColor = if (showGlass) GlassOverlaySoft else Color(0x52090A0E),
        focusedContainerColor = Color.White,
        specularBorder = true,
        showRing = false,
        focusScale = if (tv) 1.1f else 1f,
        focusRequester = focusRequester
    ) { focused ->
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (focused) Color(0xFF050507) else tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/**
 * Labeled Liquid Glass action pill for the cinema player quick-action dock
 * (e.g., Channels, Sources, Audio & Video, Aspect, Lock, PiP).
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
        containerColor = if (highlighted) Color.White else GlassOverlaySoft,
        focusedContainerColor = Color.White,
        specularBorder = !highlighted,
        showRing = false,
        focusScale = if (tv) 1.06f else 1f,
        focusRequester = focusRequester
    ) { focused ->
        val fg = if (focused || highlighted) Color(0xFF050507) else Color.White
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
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

/** Single-pass cinema gradient vignette for top/bottom video control contrast. */
@Composable
fun PlayerScrim(modifier: Modifier = Modifier) {
    val topBrush = remember {
        Brush.verticalGradient(
            colors = listOf(Color(0xC4050507), Color(0x4D050507), Color.Transparent)
        )
    }
    val bottomBrush = remember {
        Brush.verticalGradient(
            colors = listOf(Color.Transparent, Color(0x66050507), Color(0xDB050507))
        )
    }
    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(
                    brush = topBrush,
                    topLeft = Offset.Zero,
                    size = size.copy(height = size.height * 0.36f)
                )
                drawRect(
                    brush = bottomBrush,
                    topLeft = Offset(0f, size.height * 0.45f),
                    size = size.copy(height = size.height * 0.55f)
                )
            }
    )
}

/**
 * Floating Apple / Infuse vertical Liquid Glass Brightness & Volume HUD
 * shown during left/right vertical swipe gestures on fullscreen mobile video.
 */
@Composable
fun PlayerGestureHud(
    kind: PlayerGestureKind,
    level: Float,
    modifier: Modifier = Modifier
) {
    val clamped = level.coerceIn(0f, 1f)
    val percent = (clamped * 100).roundToInt()
    val icon = when (kind) {
        PlayerGestureKind.Brightness -> Icons.Default.BrightnessHigh
        PlayerGestureKind.Volume ->
            if (clamped <= 0.01f) Icons.AutoMirrored.Filled.VolumeOff
            else Icons.AutoMirrored.Filled.VolumeUp
    }
    val hudShape = RoundedCornerShape(26.dp)

    Column(
        modifier = modifier
            .clip(hudShape)
            .background(GlassDockBackground)
            .background(GlassSurfaceSheen)
            .border(0.9.dp, GlassBorderBrush, hudShape)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(20.dp)
        )
        Box(
            modifier = Modifier
                .width(6.dp)
                .height(92.dp)
                .clip(RoundedCornerShape(50))
                .background(Color.White.copy(alpha = 0.18f)),
            contentAlignment = Alignment.BottomCenter
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(clamped.coerceAtLeast(0.03f))
                    .clip(RoundedCornerShape(50))
                    .background(Color.White)
            )
        }
        Text(
            text = "$percent%",
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold
        )
    }
}

/**
 * Sleek Liquid Glass double-tap / D-pad seek indicator pill (`-10s` / `+10s`).
 */
@Composable
fun PlayerSeekFeedbackPill(
    text: String,
    isForward: Boolean,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(24.dp)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(shape)
            .background(GlassDockBackground)
            .background(GlassSurfaceSheen)
            .border(0.9.dp, GlassBorderBrush, shape)
            .padding(horizontal = 22.dp, vertical = 14.dp)
    ) {
        Icon(
            imageVector = if (isForward) Icons.Default.FastForward else Icons.Default.FastRewind,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(32.dp)
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = text,
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold
        )
    }
}

/**
 * Slide-in Liquid Glass Fullscreen Channel Switcher Drawer for Live TV.
 * Works seamlessly with both touch and TV D-pad without pausing playback.
 */
@Composable
fun FullscreenChannelDrawer(
    heading: String,
    entries: List<PlayerListEntry>,
    currentKey: String,
    onSelect: (PlayerListEntry) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isTv = LocalDeviceProfile.current.isTv
    val drawerWidth = if (isTv) 360.dp else 304.dp
    val drawerShape = RoundedCornerShape(topStart = 26.dp, bottomStart = 26.dp)

    val currentIndex = remember(entries, currentKey) {
        entries.indexOfFirst { it.key == currentKey }.coerceAtLeast(0)
    }
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = (currentIndex - 2).coerceAtLeast(0)
    )
    val selectedFocusRequester = remember { FocusRequester() }

    LaunchedEffect(entries.isNotEmpty(), isTv) {
        if (isTv && entries.isNotEmpty()) {
            delay(100)
            runCatching { selectedFocusRequester.requestFocus() }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        // Tap outside drawer to dismiss
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.45f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                )
        )

        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(drawerWidth)
                .fillMaxHeight()
                .clip(drawerShape)
                .background(GlassDockBackground)
                .background(GlassSurfaceSheen)
                .border(0.95.dp, GlassBorderBrush, drawerShape)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 12.dp, top = 14.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = heading,
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${entries.size} channel${if (entries.size == 1) "" else "s"}",
                        color = TextSecondary,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                GlassCircleButton(
                    icon = Icons.Default.Close,
                    contentDescription = "Close channels",
                    onClick = onDismiss,
                    size = 36.dp,
                    iconSize = 18.dp
                )
            }

            HorizontalDivider(thickness = 0.5.dp, color = GraphiteHairline)

            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                itemsIndexed(
                    items = entries,
                    key = { index, e -> "drawer_${index}_${e.key}" }
                ) { index, entry ->
                    val isCurrent = entry.key == currentKey
                    FocusSurface(
                        onClick = { onSelect(entry) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        containerColor = if (isCurrent) GlassFillBright else GlassFillSubtle,
                        focusedContainerColor = Color.White,
                        specularBorder = isCurrent,
                        showRing = false,
                        focusScale = 1f,
                        focusRequester = if (index == currentIndex) selectedFocusRequester else null,
                        contentAlignment = Alignment.CenterStart,
                        propagateMinConstraints = true
                    ) { focused ->
                        val fg = if (focused) Color(0xFF050507) else Color.White
                        val sub = if (focused) Color(0xB3050507) else TextSecondary

                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(width = 48.dp, height = 32.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(LogoTileBase)
                                    .padding(4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                RemoteImage(
                                    url = entry.imageUrl,
                                    label = entry.title,
                                    contentScale = ContentScale.Fit,
                                    describe = false,
                                    sizeHint = ImageSizeHint.Icon,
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
                                    color = fg,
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

/** Liquid Glass cinema error card. */
@Composable
fun PlaybackErrorPanel(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    title: String = "Playback Error",
    hint: String? = null,
    cause: String? = null,
    compact: Boolean = false
) {
    val scheme = MaterialTheme.colorScheme
    val cardShape = RoundedCornerShape(22.dp)

    if (compact) {
        Column(
            modifier = modifier
                .padding(horizontal = 16.dp)
                .widthIn(max = 320.dp)
                .clip(cardShape)
                .background(GlassDockBackground)
                .background(GlassSurfaceSheen)
                .border(0.9.dp, GlassBorderBrush, cardShape)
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
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = message,
                color = TextSecondary,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(10.dp))
            AppButton(
                text = "Retry",
                onClick = onRetry,
                icon = Icons.Default.Refresh,
                size = AppButtonSize.Compact
            )
        }
        return
    }

    Column(
        modifier = modifier
            .padding(24.dp)
            .widthIn(max = 460.dp)
            .clip(cardShape)
            .background(GlassDockBackground)
            .background(GlassSurfaceSheen)
            .border(0.9.dp, GlassBorderBrush, cardShape)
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
            color = Color.White,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = message,
            color = Color.White.copy(alpha = 0.9f),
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
                color = TextSecondary,
                style = MaterialTheme.typography.bodySmall,
                textAlign = TextAlign.Center,
                maxLines = 3
            )
        }
        Spacer(Modifier.height(18.dp))
        AppButton(
            text = "Retry Stream",
            onClick = onRetry,
            icon = Icons.Default.Refresh,
            modifier = Modifier.initialFocus()
        )
    }
}

/** Frosted Liquid Glass channel zap info card. */
@Composable
fun ChannelInfoCard(
    name: String,
    group: String,
    logoUrl: String?,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(20.dp)

    Row(
        modifier = modifier
            .clip(cardShape)
            .background(GlassDockBackground)
            .background(GlassSurfaceSheen)
            .border(0.9.dp, GlassBorderBrush, cardShape)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(LogoTileBase)
                .border(0.7.dp, GlassBorderBrush, RoundedCornerShape(14.dp))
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
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (group.isNotBlank()) {
                Text(
                    text = group,
                    color = TextSecondary,
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/** Liquid Glass TV remote digit input badge. */
@Composable
fun ChannelNumberBadge(text: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(GlassDockBackground)
            .background(GlassSurfaceSheen)
            .border(0.9.dp, GlassBorderBrush, shape)
            .padding(horizontal = 22.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            color = Color.White,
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
    activeColor: Color = Color.White,
    commitOnRelease: Boolean = false,
    showThumb: Boolean = true,
    onScrubPreviewMs: ((Long?) -> Unit)? = null
) {
    val safeDuration = durationMs.coerceAtLeast(1L)
    val reduceMotion = LocalDeviceProfile.current.reduceMotion

    var dragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableStateOf(0f) }

    val rawFraction = if (dragging) dragFraction
    else (positionMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)

    val animate = !dragging && !reduceMotion
    val displayedFraction by animateFloatAsState(
        targetValue = rawFraction,
        animationSpec = if (animate) tween(250, easing = FastOutSlowInEasing) else snap(),
        label = "seekBarFraction"
    )
    val bufferedFraction = (bufferedMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)

    BoxWithConstraints(
        modifier = modifier
            .height(TimelineRowHeight)
            .then(
                if (enabled && durationMs > 0L) {
                    Modifier
                        .pointerInput(durationMs, commitOnRelease) {
                            detectTapGestures { offset ->
                                val f = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                onSeekTo((f * durationMs).toLong())
                            }
                        }
                        .pointerInput(durationMs, commitOnRelease) {
                            detectHorizontalDragGestures(
                                onDragStart = { offset ->
                                    dragging = true
                                    dragFraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                    onScrubPreviewMs?.invoke((dragFraction * durationMs).toLong())
                                },
                                onDragEnd = {
                                    if (commitOnRelease) onSeekTo((dragFraction * durationMs).toLong())
                                    dragging = false
                                    onScrubPreviewMs?.invoke(null)
                                },
                                onDragCancel = {
                                    dragging = false
                                    onScrubPreviewMs?.invoke(null)
                                },
                                onHorizontalDrag = { change, _ ->
                                    change.consume()
                                    dragFraction =
                                        (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                    val target = (dragFraction * durationMs).toLong()
                                    onScrubPreviewMs?.invoke(target)
                                    if (!commitOnRelease) onSeekTo(target)
                                }
                            )
                        }
                } else Modifier
            ),
        contentAlignment = Alignment.Center
    ) {
        val trackHeight = if (dragging) 5.dp else 3.5.dp
        val thumbRadius = if (dragging) 9.dp else 6.5.dp
        val density = LocalDensity.current
        val trackWidthPx = with(density) { maxWidth.toPx() }

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
        ) {
            val y = size.height / 2f
            val strokePx = trackHeight.toPx()

            drawLine(
                color = Color.White.copy(alpha = 0.22f),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = strokePx,
                cap = StrokeCap.Round
            )
            if (bufferedFraction > 0f) {
                drawLine(
                    color = Color.White.copy(alpha = 0.44f),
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
            if (showThumb && enabled) {
                if (dragging) {
                    drawCircle(
                        color = activeColor.copy(alpha = 0.26f),
                        radius = thumbRadius.toPx() * 1.85f,
                        center = Offset(filledX, y)
                    )
                }
                drawCircle(
                    color = activeColor,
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
            val bubbleShape = RoundedCornerShape(10.dp)
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset {
                        IntOffset(
                            x = (centerX - bubbleHalfPx).toInt(),
                            y = (-34.dp.toPx()).toInt()
                        )
                    }
                    .clip(bubbleShape)
                    .background(GlassDockBackground)
                    .border(0.8.dp, GlassBorderBrush, bubbleShape)
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            ) {
                Text(
                    text = formatPlayerTime(previewMs),
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun PlayerTimeline(
    progress: PlayerProgress,
    seekable: Boolean,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier,
    liveStream: Boolean = false,
    commitOnRelease: Boolean = false
) {
    val rawPos = progress.position
    val rawDur = progress.duration
    val rawBuf = progress.buffered
    val tv = LocalDeviceProfile.current.isTv

    var previewMs by remember { mutableStateOf<Long?>(null) }

    val isLiveHint = liveStream || progress.isLiveStream
    val hasTimeshift = isLiveHint && seekable && rawDur > 30_000L
    val isLive = isLiveHint || !seekable || rawDur <= 0L

    val windowStart = if (hasTimeshift) (rawDur - LIVE_WINDOW_MAX_MS).coerceAtLeast(0L) else 0L
    val displayPos = ((previewMs ?: rawPos) - windowStart).coerceAtLeast(0L)
    val displayDur = if (hasTimeshift) (rawDur - windowStart).coerceAtLeast(1L) else rawDur
    val displayBuf = (rawBuf - windowStart).coerceAtLeast(0L)

    val behindMs = (rawDur - (previewMs ?: rawPos)).coerceAtLeast(0L)
    val atLiveEdge = behindMs <= LIVE_EDGE_TOLERANCE_MS

    val activeTrackColor = if (isLive) SemanticLive else Color.White

    Row(
        modifier = modifier.height(TimelineRowHeight),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!isLive) {
            Text(
                text = formatPlayerTime(previewMs ?: rawPos),
                color = Color.White,
                style = if (tv) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
            Spacer(Modifier.width(10.dp))
        }

        if (isLive) {
            if (hasTimeshift) {
                PlayerSeekBar(
                    positionMs = displayPos,
                    durationMs = displayDur,
                    bufferedMs = displayBuf,
                    onSeekTo = { offsetMs ->
                        val target = windowStart + offsetMs
                        progress.overridePosition(target)
                        onSeekTo(target)
                    },
                    enabled = true,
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
        } else {
            PlayerSeekBar(
                positionMs = rawPos,
                durationMs = rawDur,
                bufferedMs = rawBuf,
                onSeekTo = { target ->
                    progress.overridePosition(target)
                    onSeekTo(target)
                },
                enabled = true,
                activeColor = activeTrackColor,
                commitOnRelease = commitOnRelease,
                showThumb = true,
                onScrubPreviewMs = { target ->
                    progress.holdPosition = target != null
                    previewMs = target
                },
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(Modifier.width(10.dp))

        if (isLive) {
            if (hasTimeshift && !atLiveEdge) {
                Text(
                    text = "-${formatPlayerTime(behindMs)}",
                    color = TextSecondary,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                Spacer(Modifier.width(8.dp))
                FocusSurface(
                    onClick = { onSeekTo(rawDur) },
                    shape = RoundedCornerShape(50),
                    containerColor = GlassOverlaySoft,
                    focusedContainerColor = Color.White,
                    specularBorder = true,
                    focusScale = 1.05f
                ) { focused ->
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(SemanticLive)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "LIVE",
                            color = if (focused) Color(0xFF050507) else Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(SemanticLive.copy(alpha = 0.22f))
                        .border(0.6.dp, SemanticLive.copy(alpha = 0.6f), RoundedCornerShape(50))
                        .padding(horizontal = 9.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(SemanticLive)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "LIVE",
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        } else {
            Text(
                text = formatPlayerTime(rawDur),
                color = TextSecondary,
                style = if (tv) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.labelMedium,
                maxLines = 1
            )
        }
    }
}

fun formatPlayerTime(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSec = ms / 1000L
    val hours = totalSec / 3600L
    val mins = (totalSec % 3600L) / 60L
    val secs = totalSec % 60L
    return if (hours > 0L) String.format("%d:%02d:%02d", hours, mins, secs)
    else String.format("%d:%02d", mins, secs)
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
    forceHide: Boolean = false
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
                delay(200)
                shown = true
                shownAt = System.currentTimeMillis()
            }
        } else if (shown) {
            val remaining = 350L - (System.currentTimeMillis() - shownAt)
            if (remaining > 0) delay(remaining)
            shown = false
        }
    }

    val capsuleShape = RoundedCornerShape(50)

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
                    .clip(capsuleShape)
                    .background(GlassDockBackground)
                    .background(GlassSurfaceSheen)
                    .border(0.9.dp, GlassBorderBrush, capsuleShape)
                    .padding(
                        horizontal = if (subtitle != null) 18.dp else 14.dp,
                        vertical = 12.dp
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator(
                    color = Color.White,
                    trackColor = Color.White.copy(alpha = 0.2f),
                    strokeWidth = if (tv) 3.dp else 2.5.dp,
                    modifier = Modifier.size(if (tv) 30.dp else 24.dp)
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            if (onRetry != null) {
                Spacer(Modifier.height(14.dp))
                AppButton(
                    text = "Retry",
                    onClick = onRetry,
                    icon = Icons.Default.Refresh,
                    size = AppButtonSize.Compact
                )
            }
        }
    }
}
