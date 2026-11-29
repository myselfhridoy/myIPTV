package com.streambd.iptv.ui.screens.events

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.streambd.iptv.data.models.SportzfyEvent
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.components.FocusSurface
import com.streambd.iptv.ui.components.GlassBadge
import com.streambd.iptv.ui.components.ImageSizeHint
import com.streambd.iptv.ui.components.RemoteImage
import com.streambd.iptv.ui.theme.GlassBorderBrush
import com.streambd.iptv.ui.theme.GlassFillMedium
import com.streambd.iptv.ui.theme.GlassFillSubtle
import com.streambd.iptv.ui.theme.LogoTileBase
import com.streambd.iptv.ui.theme.LogoTileFocused
import com.streambd.iptv.ui.theme.ObsidianBackground
import com.streambd.iptv.ui.theme.SemanticLive
import com.streambd.iptv.ui.theme.TextSecondary
import com.streambd.iptv.ui.theme.TextTertiary
import java.text.SimpleDateFormat
import java.util.Locale

private fun formatEventTime(startsAt: String?): String {
    val dateObj = parseEventDate(startsAt)
    return if (dateObj != null) {
        SimpleDateFormat("hh:mm a", Locale.getDefault()).format(dateObj)
    } else startsAt?.takeIf { it.isNotBlank() } ?: "--:--"
}

private fun eventSubtitle(event: SportzfyEvent): String =
    listOfNotNull(event.sport, event.league, event.round)
        .filter { it.isNotBlank() }
        .joinToString(" · ")

private fun eventFallbackTitle(event: SportzfyEvent): String =
    listOfNotNull(event.team_a_name, event.team_b_name)
        .filter { it.isNotBlank() }
        .joinToString(" vs ")
        .ifBlank { event.league ?: event.sport ?: "Live Event" }

// ─────────────────────────────────────────────────────────────
// Sport filter pill (Liquid Glass)
// ─────────────────────────────────────────────────────────────
@Composable
internal fun SportTab(
    name: String,
    count: Int,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pillShape = RoundedCornerShape(50)

    FocusSurface(
        onClick = onClick,
        modifier = modifier,
        shape = pillShape,
        containerColor = if (selected) Color.White else GlassFillSubtle,
        focusedContainerColor = Color.White,
        specularBorder = !selected,
        focusScale = 1.04f
    ) { focused ->
        val fg = if (focused || selected) ObsidianBackground else Color.White
        val badgeBg = if (focused || selected) ObsidianBackground.copy(alpha = 0.14f)
        else Color.White.copy(alpha = 0.12f)

        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = name,
                color = fg,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
            if (count > 0) {
                Text(
                    text = if (count > 99) "99+" else count.toString(),
                    color = fg.copy(alpha = 0.88f),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(badgeBg)
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────
// Featured Spotlight Match Hero (Apple TV+ Liquid Glass)
// ─────────────────────────────────────────────────────────────
@Composable
internal fun FeaturedMatchHero(
    event: SportzfyEvent,
    isTv: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLive = event.is_live == 1
    val hasTwoTeams = !event.team_a_name.isNullOrBlank() && !event.team_b_name.isNullOrBlank()
    val timeText = remember(event.starts_at) { formatEventTime(event.starts_at) }
    val subtitle = remember(event) { eventSubtitle(event) }
    val cardShape = RoundedCornerShape(24.dp)
    val reduceMotion = LocalDeviceProfile.current.reduceMotion

    val heroGlow = remember(isLive) {
        if (isLive) Color(0x28FF3B30) else Color(0x1CFFFFFF)
    }

    FocusSurface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = cardShape,
        containerColor = LogoTileBase,
        focusedContainerColor = LogoTileFocused,
        specularBorder = true,
        glassSheen = true,
        focusScale = if (isTv) 1.02f else 1f,
        contentAlignment = Alignment.TopStart,
        propagateMinConstraints = true
    ) { focused ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (reduceMotion) Modifier
                    else Modifier.drawBehind {
                        drawRect(
                            brush = Brush.radialGradient(
                                colors = listOf(heroGlow, Color.Transparent),
                                center = Offset(size.width * 0.5f, 0f),
                                radius = size.width * 0.78f
                            )
                        )
                    }
                )
                .padding(horizontal = if (isTv) 22.dp else 16.dp, vertical = if (isTv) 18.dp else 16.dp)
        ) {
            // Top eyebrow row: LIVE/FEATURED badge + league + kickoff time
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (isLive) {
                        GlassBadge(
                            text = "LIVE NOW",
                            dotColor = SemanticLive,
                            containerColor = SemanticLive.copy(alpha = 0.22f)
                        )
                    } else {
                        GlassBadge(text = "FEATURED")
                    }
                    if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            color = TextSecondary,
                            style = MaterialTheme.typography.labelMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = timeText,
                    color = if (isLive) TextSecondary else Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(Modifier.height(16.dp))

            if (hasTwoTeams) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TeamColumn(
                        name = event.team_a_name.orEmpty(),
                        logoUrl = event.team_a_logo,
                        logoSize = if (isTv) 72.dp else 58.dp,
                        modifier = Modifier.weight(1f)
                    )

                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "VS",
                            color = TextTertiary,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    TeamColumn(
                        name = event.team_b_name.orEmpty(),
                        logoUrl = event.team_b_logo,
                        logoSize = if (isTv) 72.dp else 58.dp,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TeamBadgeLens(
                        logoUrl = event.team_a_logo ?: event.league_icon,
                        fallback = eventFallbackTitle(event),
                        size = if (isTv) 68.dp else 56.dp
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = eventFallbackTitle(event),
                            color = Color.White,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // Luminous white pill Watch CTA inside hero
            Row(
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .clip(RoundedCornerShape(50))
                    .background(if (focused) Color.White else Color.White.copy(alpha = 0.94f))
                    .padding(horizontal = 22.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = ObsidianBackground,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (isLive) "Watch Live" else "Open Match",
                    color = ObsidianBackground,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────
// Liquid Glass Match Card
// ─────────────────────────────────────────────────────────────
@Composable
internal fun MatchCard(
    event: SportzfyEvent,
    isTv: Boolean,
    isCompact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val logoSize = when {
        isTv -> 58.dp
        isCompact -> 44.dp
        else -> 50.dp
    }
    val centerWidth = when {
        isTv -> 96.dp
        isCompact -> 72.dp
        else -> 84.dp
    }
    val padH = if (isTv) 16.dp else 13.dp
    val padV = if (isTv) 14.dp else 12.dp

    val isLive = event.is_live == 1
    val hasTwoTeams = !event.team_a_name.isNullOrBlank() && !event.team_b_name.isNullOrBlank()
    val timeText = remember(event.starts_at) { formatEventTime(event.starts_at) }
    val subtitle = remember(event) { eventSubtitle(event) }

    FocusSurface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        containerColor = LogoTileBase,
        focusedContainerColor = LogoTileFocused,
        specularBorder = true,
        glassSheen = true,
        focusScale = if (isTv) 1.025f else 1f,
        contentAlignment = Alignment.TopStart,
        propagateMinConstraints = true
    ) { _ ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = padH, vertical = padV)
        ) {
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    color = TextSecondary,
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(if (isTv) 12.dp else 10.dp))
            }

            if (hasTwoTeams) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TeamColumn(
                        name = event.team_a_name.orEmpty(),
                        logoUrl = event.team_a_logo,
                        logoSize = logoSize,
                        modifier = Modifier.weight(1f)
                    )

                    Column(
                        modifier = Modifier.width(centerWidth),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        if (isLive) {
                            LiveTag()
                            Spacer(Modifier.height(4.dp))
                        } else {
                            Text(
                                text = "Kickoff",
                                color = TextTertiary,
                                style = MaterialTheme.typography.labelSmall
                            )
                            Spacer(Modifier.height(2.dp))
                        }
                        Text(
                            text = timeText,
                            color = if (isLive) TextSecondary else Color.White,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                    }

                    TeamColumn(
                        name = event.team_b_name.orEmpty(),
                        logoUrl = event.team_b_logo,
                        logoSize = logoSize,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TeamBadgeLens(
                        logoUrl = event.team_a_logo ?: event.league_icon,
                        fallback = eventFallbackTitle(event),
                        size = logoSize
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = eventFallbackTitle(event),
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        if (isLive) {
                            LiveTag()
                            Spacer(Modifier.height(2.dp))
                        }
                        Text(
                            text = timeText,
                            color = TextSecondary,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TeamColumn(
    name: String,
    logoUrl: String?,
    logoSize: Dp,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        TeamBadgeLens(logoUrl = logoUrl, fallback = name, size = logoSize)
        Spacer(Modifier.height(6.dp))
        Text(
            text = name,
            color = Color.White,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TeamBadgeLens(
    logoUrl: String?,
    fallback: String,
    size: Dp
) {
    val shape = RoundedCornerShape(15.dp)
    Box(
        modifier = Modifier
            .size(size)
            .clip(shape)
            .background(GlassFillMedium)
            .border(0.75.dp, GlassBorderBrush, shape),
        contentAlignment = Alignment.Center
    ) {
        if (!logoUrl.isNullOrBlank()) {
            RemoteImage(
                url = logoUrl,
                label = fallback,
                contentScale = ContentScale.Fit,
                describe = false,
                sizeHint = ImageSizeHint.Icon,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(7.dp)
            )
        } else {
            Text(
                text = fallback.take(2).uppercase(),
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/** Crisp semantic red live dot + LIVE label (static on reduceMotion TV boxes). */
@Composable
internal fun LiveTag(modifier: Modifier = Modifier) {
    val reduceMotion = LocalDeviceProfile.current.reduceMotion
    val alpha = if (reduceMotion) {
        1f
    } else {
        val transition = rememberInfiniteTransition(label = "livePulse")
        val anim by transition.animateFloat(
            initialValue = 0.45f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "liveAlpha"
        )
        anim
    }

    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(SemanticLive.copy(alpha = 0.16f))
            .border(0.6.dp, SemanticLive.copy(alpha = 0.45f), RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 2.5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(SemanticLive.copy(alpha = alpha))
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
