package com.streambd.iptv.ui.screens.events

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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.streambd.iptv.data.models.SportzfyEvent
import com.streambd.iptv.ui.components.FocusSurface
import com.streambd.iptv.ui.components.ImageSizeHint
import com.streambd.iptv.ui.components.RemoteImage
import com.streambd.iptv.ui.theme.GraphiteHairline
import com.streambd.iptv.ui.theme.LogoTileBase
import com.streambd.iptv.ui.theme.SemanticLive
import com.streambd.iptv.ui.theme.TextTertiary
import java.text.SimpleDateFormat
import java.util.Locale

private val SportPillShape = RoundedCornerShape(50)

// ─────────────────────────────────────────────────────────────
// Sport filter pill (clean horizontal pill: icon · name · count)
// ─────────────────────────────────────────────────────────────
@Composable
internal fun SportTab(
    name: String,
    count: Int,
    icon: ImageVector,
    selected: Boolean,
    tileSize: Dp,
    iconSize: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val compactIcon = if (iconSize > 20.dp) 18.dp else 16.dp

    FocusSurface(
        onClick = onClick,
        modifier = modifier,
        shape = SportPillShape,
        containerColor = if (selected) scheme.primary else scheme.surface,
        focusedContainerColor = if (selected) Color.White else scheme.surfaceVariant,
        restingBorderColor = if (selected) Color.Transparent else GraphiteHairline,
        focusScale = 1.03f
    ) { focused ->
        val fg = when {
            selected -> scheme.onPrimary
            focused -> Color.White
            else -> scheme.onSurfaceVariant
        }
        val countFg = when {
            selected -> scheme.onPrimary.copy(alpha = 0.65f)
            focused -> Color.White.copy(alpha = 0.72f)
            else -> TextTertiary
        }

        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = name,
                tint = fg,
                modifier = Modifier.size(compactIcon)
            )
            Text(
                text = name,
                color = fg,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected || focused) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1
            )
            if (count > 0) {
                Text(
                    text = if (count > 99) "99+" else count.toString(),
                    color = countFg,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────
// Broadcast-grade Match Card (Apple TV Sports / FotMob dark style)
// ─────────────────────────────────────────────────────────────
@Composable
internal fun MatchCard(
    event: SportzfyEvent,
    isTv: Boolean,
    isCompact: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme

    val logoWidth = when { isTv -> 68.dp; isCompact -> 52.dp; else -> 58.dp }
    val logoHeight = when { isTv -> 52.dp; isCompact -> 42.dp; else -> 46.dp }
    val centerWidth = when { isTv -> 94.dp; isCompact -> 72.dp; else -> 84.dp }
    val padH = if (isTv) 18.dp else 14.dp
    val padV = if (isTv) 14.dp else 12.dp

    val isLive = event.is_live == 1
    val timeText = remember(event.starts_at) {
        val dateObj = parseEventDate(event.starts_at)
        if (dateObj != null) {
            SimpleDateFormat("hh:mm a", Locale.getDefault()).format(dateObj)
        } else event.starts_at ?: "--:--"
    }
    val leagueHeader = remember(event.sport, event.league) {
        listOfNotNull(event.sport, event.league)
            .filter { it.isNotBlank() }
            .joinToString("  ·  ")
    }

    FocusSurface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        containerColor = scheme.surface,
        focusedContainerColor = scheme.surfaceVariant,
        restingBorderColor = if (isLive) SemanticLive.copy(alpha = 0.28f) else GraphiteHairline,
        focusScale = if (isTv) 1.02f else 1f,
        contentAlignment = Alignment.TopStart,
        propagateMinConstraints = true
    ) { _ ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = padH, vertical = padV)
        ) {
            // ── Header: league + status pill ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = leagueHeader.ifEmpty { "Match" },
                    color = scheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(10.dp))
                if (isLive) {
                    LiveTag()
                } else {
                    Text(
                        text = timeText,
                        color = scheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(thickness = 0.5.dp, color = GraphiteHairline)
            Spacer(Modifier.height(12.dp))

            // ── Teams Row ──
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TeamColumn(
                    name = event.team_a_name ?: "Team A",
                    logoUrl = event.team_a_logo,
                    logoWidth = logoWidth,
                    logoHeight = logoHeight,
                    modifier = Modifier.weight(1f)
                )

                Column(
                    modifier = Modifier.width(centerWidth),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "VS",
                        color = TextTertiary,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (isLive) {
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = timeText,
                            color = TextTertiary,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1
                        )
                    }
                }

                TeamColumn(
                    name = event.team_b_name ?: "Team B",
                    logoUrl = event.team_b_logo,
                    logoWidth = logoWidth,
                    logoHeight = logoHeight,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun TeamColumn(
    name: String,
    logoUrl: String?,
    logoWidth: Dp,
    logoHeight: Dp,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val crestShape = MaterialTheme.shapes.medium

    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .size(width = logoWidth, height = logoHeight)
                .clip(crestShape)
                .background(LogoTileBase)
                .border(0.5.dp, GraphiteHairline, crestShape),
            contentAlignment = Alignment.Center
        ) {
            RemoteImage(
                url = logoUrl,
                label = name,
                contentScale = ContentScale.Fit,
                describe = false,
                sizeHint = ImageSizeHint.Icon,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(6.dp)
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = name,
            color = scheme.onSurface,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Clean static broadcast LIVE pill — eliminates per-card 60fps infinite
 * animations so grids with 15+ live matches stay silky on low-end TV boxes.
 */
@Composable
internal fun LiveTag(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(SemanticLive.copy(alpha = 0.16f))
            .border(0.5.dp, SemanticLive.copy(alpha = 0.45f), RoundedCornerShape(50))
            .padding(horizontal = 8.dp, vertical = 2.5.dp),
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
            color = SemanticLive,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold
        )
    }
}
