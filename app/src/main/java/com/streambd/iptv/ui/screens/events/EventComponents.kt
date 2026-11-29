package com.streambd.iptv.ui.screens.events

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.streambd.iptv.data.models.SportzfyEvent
import com.streambd.iptv.ui.components.FocusSurface
import com.streambd.iptv.ui.components.ImageSizeHint
import com.streambd.iptv.ui.components.RemoteImage
import com.streambd.iptv.ui.theme.LocalIsDarkTheme
import com.streambd.iptv.ui.theme.SemanticLive
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

internal fun formatEventDateTime(startsAt: String?): String {
    val date = parseEventDate(startsAt)
        ?: return startsAt?.takeIf { it.isNotBlank() } ?: "TBA"
    val timeStr = SimpleDateFormat("h:mm a", Locale.getDefault()).format(date)

    val calNow = Calendar.getInstance()
    val calEv = Calendar.getInstance().apply { time = date }
    val sameYear = calNow.get(Calendar.YEAR) == calEv.get(Calendar.YEAR)
    val dayDiff = calEv.get(Calendar.DAY_OF_YEAR) - calNow.get(Calendar.DAY_OF_YEAR)

    return when {
        sameYear && dayDiff == 0 -> "Today · $timeStr"
        sameYear && dayDiff == 1 -> "Tomorrow · $timeStr"
        sameYear && dayDiff == -1 -> "Yesterday · $timeStr"
        else -> {
            val dateStr = SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(date)
            "$dateStr · $timeStr"
        }
    }
}

internal fun formatEventShortTime(startsAt: String?): String {
    val date = parseEventDate(startsAt) ?: return "VS"
    return SimpleDateFormat("h:mm a", Locale.getDefault()).format(date)
}

internal fun eventDateGroupTitle(event: SportzfyEvent): String {
    if (event.is_live == 1) return "In Progress"
    val date = parseEventDate(event.starts_at) ?: return "Schedule"
    val calNow = Calendar.getInstance()
    val calEv = Calendar.getInstance().apply { time = date }
    val sameYear = calNow.get(Calendar.YEAR) == calEv.get(Calendar.YEAR)
    val dayDiff = calEv.get(Calendar.DAY_OF_YEAR) - calNow.get(Calendar.DAY_OF_YEAR)
    val shortDate = SimpleDateFormat("d MMM", Locale.getDefault()).format(date)

    return when {
        sameYear && dayDiff == 0 -> "Today · $shortDate"
        sameYear && dayDiff == 1 -> "Tomorrow · $shortDate"
        sameYear && dayDiff == -1 -> "Yesterday · $shortDate"
        else -> SimpleDateFormat("EEEE, d MMM", Locale.getDefault()).format(date)
    }
}

/**
 * Broadcast Live Hero Carousel Card (swipeable at the top of Live Events).
 * Deep crimson-obsidian scoreboard stage with head-to-head circular crests & Watch Live CTA.
 */
@Composable
internal fun FeaturedLiveMatchCard(
    event: SportzfyEvent,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val isDark = LocalIsDarkTheme.current
    val hasTwoTeams = !event.team_a_name.isNullOrBlank() && !event.team_b_name.isNullOrBlank()
    val leagueText = remember(event.sport, event.league) {
        listOfNotNull(event.league, event.sport).filter { it.isNotBlank() }.joinToString(" · ")
    }

    val heroBrush = remember(isDark) {
        Brush.linearGradient(
            colors = if (isDark) {
                listOf(Color(0xFF2B1018), Color(0xFF151822), Color(0xFF101219))
            } else {
                listOf(Color(0xFF281018), Color(0xFF191D28), Color(0xFF12151E))
            }
        )
    }

    FocusSurface(
        onClick = onClick,
        modifier = modifier.width(292.dp),
        shape = RoundedCornerShape(24.dp),
        containerColor = Color.Transparent,
        focusedContainerColor = Color.Transparent,
        focusScale = 1.02f,
        contentAlignment = Alignment.TopStart,
        propagateMinConstraints = true
    ) { _ ->
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = Color.Transparent,
            border = BorderStroke(1.dp, SemanticLive.copy(alpha = 0.35f))
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(heroBrush)
                    .padding(16.dp)
            ) {
                // Top Row: LIVE pill + League
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(SemanticLive)
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                        )
                        Spacer(Modifier.width(5.dp))
                        Text(
                            text = "LIVE",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.6.sp
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = leagueText.ifBlank { "Live Match" },
                        color = Color(0xFFC8CEDD),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(14.dp))

                if (hasTwoTeams) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        HeroTeamBadge(
                            name = event.team_a_name.orEmpty(),
                            logoUrl = event.team_a_logo,
                            modifier = Modifier.weight(1f)
                        )
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        ) {
                            Text(
                                text = "VS",
                                color = Color(0xFFFF6B7A),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                        HeroTeamBadge(
                            name = event.team_b_name.orEmpty(),
                            logoUrl = event.team_b_logo,
                            modifier = Modifier.weight(1f)
                        )
                    }
                } else {
                    val title = listOfNotNull(event.team_a_name, event.team_b_name)
                        .filter { it.isNotBlank() }
                        .joinToString(" vs ")
                        .ifBlank { event.league ?: event.sport ?: "Live Broadcast" }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CrestCircle(
                            logoUrl = event.team_a_logo ?: event.league_icon,
                            fallback = title,
                            size = 46.dp,
                            darkSurface = true
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = title,
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(Modifier.height(14.dp))

                // Watch Live CTA
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(scheme.primary)
                        .padding(vertical = 9.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Watch Live",
                        color = Color.White,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroTeamBadge(
    name: String,
    logoUrl: String?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CrestCircle(logoUrl = logoUrl, fallback = name, size = 46.dp, darkSurface = true)
        Spacer(Modifier.height(6.dp))
        Text(
            text = name,
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Ground-up ESPN / FotMob Broadcast Scoreboard Match Card:
 *  • Top league + sport eyebrow and full Date & Time (or Crimson LIVE pill)
 *  • Head-to-head 3-column arena: Team A Crest+Name | VS / Kickoff Time | Team B Crest+Name
 */
@Composable
internal fun ExpressiveMatchCard(
    event: SportzfyEvent,
    shape: Shape,
    isTv: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    val isLive = event.is_live == 1
    val dateTimeText = remember(event.starts_at) { formatEventDateTime(event.starts_at) }
    val shortTime = remember(event.starts_at) { formatEventShortTime(event.starts_at) }
    val leagueText = remember(event.sport, event.league, event.round) {
        listOfNotNull(event.league, event.round)
            .filter { it.isNotBlank() }
            .joinToString(" · ")
            .ifBlank { event.sport.orEmpty() }
    }
    val hasTwoTeams = !event.team_a_name.isNullOrBlank() && !event.team_b_name.isNullOrBlank()

    FocusSurface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        containerColor = scheme.surfaceContainerLow,
        focusedContainerColor = scheme.surfaceContainerHigh,
        focusScale = if (isTv) 1.02f else 1f,
        contentAlignment = Alignment.TopStart,
        propagateMinConstraints = true
    ) { _ ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            // Top Eyebrow: Sport Icon + League | Date & Time or LIVE
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = sportIcon(event.sport.orEmpty()),
                    contentDescription = null,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = leagueText.ifBlank { "Match" },
                    color = scheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                if (isLive) {
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(SemanticLive)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .clip(CircleShape)
                                .background(Color.White)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "LIVE",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                } else {
                    Text(
                        text = dateTimeText,
                        color = scheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            if (hasTwoTeams) {
                // Horizontal 3-Column Scoreboard Arena
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ScoreboardTeamColumn(
                        name = event.team_a_name.orEmpty(),
                        logoUrl = event.team_a_logo,
                        modifier = Modifier.weight(1f)
                    )

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isLive) scheme.primary.copy(alpha = 0.16f)
                                    else scheme.surfaceContainerHigh
                                )
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isLive) "VS" else shortTime,
                                color = if (isLive) scheme.primary else scheme.onSurface,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }

                    ScoreboardTeamColumn(
                        name = event.team_b_name.orEmpty(),
                        logoUrl = event.team_b_logo,
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                val title = listOfNotNull(event.team_a_name, event.team_b_name)
                    .filter { it.isNotBlank() }
                    .joinToString(" vs ")
                    .ifBlank { event.league ?: event.sport ?: "Live Event" }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CrestCircle(
                        logoUrl = event.team_a_logo ?: event.league_icon,
                        fallback = title,
                        size = 42.dp,
                        darkSurface = false
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = title,
                        color = scheme.onSurface,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(
                                if (isLive) scheme.primary else scheme.surfaceContainerHigh
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Open",
                            tint = if (isLive) Color.White else scheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ScoreboardTeamColumn(
    name: String,
    logoUrl: String?,
    modifier: Modifier = Modifier
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        CrestCircle(logoUrl = logoUrl, fallback = name, size = 44.dp, darkSurface = false)
        Spacer(Modifier.height(7.dp))
        Text(
            text = name,
            color = scheme.onSurface,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CrestCircle(
    logoUrl: String?,
    fallback: String,
    size: androidx.compose.ui.unit.Dp,
    darkSurface: Boolean
) {
    val scheme = MaterialTheme.colorScheme
    val isDark = LocalIsDarkTheme.current
    val plateColor = when {
        darkSurface -> Color(0xFF232836)
        isDark -> Color(0xFF1C202C)
        else -> Color(0xFFF0F2F7)
    }
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(plateColor),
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
                color = if (darkSurface) Color(0xFFC8CEDD) else scheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
