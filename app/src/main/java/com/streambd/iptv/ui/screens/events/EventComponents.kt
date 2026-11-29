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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.streambd.iptv.ui.theme.GlassOverlaySoft
import com.streambd.iptv.ui.theme.GraphiteHairline
import com.streambd.iptv.ui.theme.LogoTileBase
import com.streambd.iptv.ui.theme.LogoTileFocused
import com.streambd.iptv.ui.theme.SemanticLive
import com.streambd.iptv.ui.theme.TextSecondary
import com.streambd.iptv.ui.theme.TextTertiary
import java.text.SimpleDateFormat
import java.util.Locale

private val SportPillShape = RoundedCornerShape(50)

// ─────────────────────────────────────────────────────────────
// Liquid Glass Sport Filter Pill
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
    val compactIcon = if (iconSize > 20.dp) 17.dp else 15.dp

    FocusSurface(
        onClick = onClick,
        modifier = modifier,
        shape = SportPillShape,
        containerColor = if (selected) Color.White else GlassOverlaySoft,
        focusedContainerColor = Color.White,
        specularBorder = !selected,
        focusScale = 1.04f
    ) { focused ->
        val fg = if (selected || focused) scheme.onPrimary else Color.White.copy(alpha = 0.88f)
        val countBg = if (selected || focused) scheme.onPrimary.copy(alpha = 0.14f)
        else Color.White.copy(alpha = 0.10f)

        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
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
                    text = "$count",
                    color = fg,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .clip(SportPillShape)
                        .background(countBg)
                        .padding(horizontal = 6.dp, vertical = 1.dp)
                )
            }
        }
    }
}

// ─────────────────────────────────────────────────────────────
// Featured Live Match Hero Spotlight (Apple TV / ESPN Glass style)
// ─────────────────────────────────────────────────────────────
@Composable
internal fun FeaturedMatchHero(
    event: SportzfyEvent,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isLive = event.isLiveNow
    val reduceMotion = LocalDeviceProfile.current.reduceMotion
    val hasTwoTeams = !event.team2Name.isNullOrBlank()
    val glowTint = if (isLive) SemanticLive.copy(alpha = 0.22f) else Color(0x1EFFFFFF)

    FocusSurface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        containerColor = LogoTileBase,
        focusedContainerColor = LogoTileFocused,
        specularBorder = true,
        glassSheen = true,
        focusScale = 1.02f,
        contentAlignment = Alignment.CenterStart,
        propagateMinConstraints = true
    ) { _ ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (!reduceMotion) {
                        Modifier.drawBehind {
                            drawRect(
                                Brush.radialGradient(
                                    colors = listOf(glowTint, Color.Transparent),
                                    center = Offset(size.width * 0.5f, 0f),
                                    radius = size.width * 0.78f
                                )
                            )
                        }
                    } else Modifier
                )
                .padding(horizontal = 18.dp, vertical = 16.dp)
        ) {
            // Top bar: LIVE pill + tournament badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (isLive) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(SemanticLive)
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "LIVE NOW",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    GlassBadge(text = "FEATURED")
                }

                val subtitle = event.displaySubtitle.ifBlank { event.category ?: "Sports" }
                GlassBadge(text = subtitle, tint = TextSecondary)
            }

            Spacer(Modifier.height(16.dp))

            if (hasTwoTeams) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HeroTeamSlot(
                        name = event.team1Name.orEmpty(),
                        logo = event.team1Logo,
                        modifier = Modifier.weight(1f)
                    )
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "VS",
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        val timeText = formatEventTime(event.startTime)
                        if (!isLive && timeText.isNotEmpty()) {
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = timeText,
                                color = TextSecondary,
                                style = MaterialTheme.typography.labelSmall,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                    HeroTeamSlot(
                        name = event.team2Name.orEmpty(),
                        logo = event.team2Logo,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HeroCrestBadge(logo = event.team1Logo ?: event.eventLogo, name = event.displayTitle, size = 56.dp)
                    Spacer(Modifier.width(14.dp))
                    Text(
                        text = event.displayTitle,
                        color = Color.White,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // Frosted luminous white CTA pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(50))
                    .background(Color.White)
                    .padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = Color(0xFF050507),
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = if (isLive) "Watch Live" else "Open Match",
                    color = Color(0xFF050507),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun HeroTeamSlot(
    name: String,
    logo: String?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        HeroCrestBadge(logo = logo, name = name, size = 56.dp)
        Spacer(Modifier.height(8.dp))
        Text(
            text = name,
            color = Color.White,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HeroCrestBadge(
    logo: String?,
    name: String,
    size: Dp
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(GlassFillMedium)
            .border(0.85.dp, GlassBorderBrush, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (!logo.isNullOrBlank()) {
            RemoteImage(
                url = logo,
                label = name,
                contentScale = ContentScale.Fit,
                describe = false,
                sizeHint = ImageSizeHint.Icon,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp)
            )
        } else {
            val initials = remember(name) {
                name.trim().split(Regex("\\s+")).take(2)
                    .mapNotNull { it.firstOrNull()?.uppercase() }
                    .joinToString("").ifEmpty { "?" }
            }
            Text(
                text = initials,
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

// ─────────────────────────────────────────────────────────────
// Liquid Glass Broadcast Match Card
// ─────────────────────────────────────────────────────────────
@Composable
internal fun MatchCard(
    event: SportzfyEvent,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val isLive = event.isLiveNow
    val hasTwoTeams = !event.team2Name.isNullOrBlank()
    val league = event.displaySubtitle.ifBlank { event.category ?: "" }

    FocusSurface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        containerColor = LogoTileBase,
        focusedContainerColor = LogoTileFocused,
        specularBorder = true,
        glassSheen = true,
        focusScale = 1.025f,
        contentAlignment = Alignment.CenterStart,
        propagateMinConstraints = true
    ) { _ ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = league.ifBlank { "Match" }.uppercase(),
                    color = TextSecondary,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                if (isLive) {
                    LiveTag()
                } else {
                    val timeText = formatEventTime(event.startTime)
                    if (timeText.isNotEmpty()) {
                        Text(
                            text = timeText,
                            color = TextTertiary,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(thickness = 0.5.dp, color = GraphiteHairline)
            Spacer(Modifier.height(12.dp))

            if (hasTwoTeams) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TeamSlot(
                        name = event.team1Name.orEmpty(),
                        logo = event.team1Logo,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "VS",
                        color = TextTertiary,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    )
                    TeamSlot(
                        name = event.team2Name.orEmpty(),
                        logo = event.team2Logo,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TeamCrest(
                        logo = event.team1Logo ?: event.eventLogo,
                        name = event.displayTitle
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = event.displayTitle,
                        color = Color.White,
                        style = MaterialTheme.typography.bodyLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun TeamSlot(
    name: String,
    logo: String?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        TeamCrest(logo = logo, name = name)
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
private fun TeamCrest(
    logo: String?,
    name: String,
    size: Dp = 42.dp
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(GlassFillSubtle)
            .border(0.7.dp, GlassBorderBrush, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (!logo.isNullOrBlank()) {
            RemoteImage(
                url = logo,
                label = name,
                contentScale = ContentScale.Fit,
                describe = false,
                sizeHint = ImageSizeHint.Icon,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(6.dp)
            )
        } else {
            val initials = remember(name) {
                name.trim()
                    .split(Regex("\\s+"))
                    .take(2)
                    .mapNotNull { it.firstOrNull()?.uppercase() }
                    .joinToString("")
                    .ifEmpty { "?" }
            }
            Text(
                text = initials,
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
internal fun LiveTag(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(SemanticLive.copy(alpha = 0.16f))
            .border(0.6.dp, SemanticLive.copy(alpha = 0.5f), RoundedCornerShape(50))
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

internal fun formatEventTime(raw: String?): String {
    if (raw.isNullOrBlank()) return ""
    val patterns = listOf(
        "yyyy-MM-dd'T'HH:mm:ss'Z'",
        "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'",
        "yyyy-MM-dd'T'HH:mm:ss",
        "yyyy-MM-dd HH:mm:ss"
    )
    for (p in patterns) {
        try {
            val parser = SimpleDateFormat(p, Locale.US)
            if (p.endsWith("'Z'")) parser.timeZone = java.util.TimeZone.getTimeZone("UTC")
            val date = parser.parse(raw) ?: continue
            return SimpleDateFormat("d MMM · h:mm a", Locale.getDefault()).format(date)
        } catch (_: Exception) {}
    }
    return raw.take(16)
}
