package com.streambd.iptv.ui.screens.events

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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.streambd.iptv.data.models.SportzfyEvent
import com.streambd.iptv.ui.components.FocusSurface
import com.streambd.iptv.ui.components.ImageSizeHint
import com.streambd.iptv.ui.components.M3TonalLabel
import com.streambd.iptv.ui.components.RemoteImage
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Formats BOTH Date AND Time clearly for every event card:
 *  • Today    → "Today · 8:30 PM"
 *  • Tomorrow → "Tomorrow · 7:00 PM"
 *  • Other    → "Mon, 30 Nov · 8:30 PM"
 */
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

/** Date group header label used to organize the schedule chronologically. */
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
 * Completely rebuilt Material 3 Expressive Match Row Card:
 *  • Fits seamlessly into Android 16 grouped containers (`expressiveGroupShape`)
 *  • Always shows BOTH Date & Time clearly (`EEE, d MMM · h:mm a` / `Today · h:mm a`)
 *  • Clean editorial 2-team rows with squircle emblems (works cleanly in Light & Dark Material You)
 *  • ZERO AI-slop blinking dots, ZERO glowing borders, ZERO glass gradients!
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
    val leagueText = remember(event.sport, event.league, event.round) {
        listOfNotNull(event.sport, event.league, event.round)
            .filter { it.isNotBlank() }
            .joinToString(" · ")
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
            // Top eyebrow: League on left | Full Date & Time + understated tonal Live tag on right
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = leagueText.ifBlank { "Match" },
                    color = scheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Spacer(Modifier.width(10.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = dateTimeText,
                        color = if (isLive) scheme.onSurfaceVariant else scheme.primary,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                    if (isLive) {
                        M3TonalLabel(
                            text = "LIVE",
                            containerColor = scheme.errorContainer,
                            contentColor = scheme.onErrorContainer
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Main matchup content + trailing action chevron
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (hasTwoTeams) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TeamLine(
                            name = event.team_a_name.orEmpty(),
                            logoUrl = event.team_a_logo
                        )
                        TeamLine(
                            name = event.team_b_name.orEmpty(),
                            logoUrl = event.team_b_logo
                        )
                    }
                } else {
                    val title = listOfNotNull(event.team_a_name, event.team_b_name)
                        .filter { it.isNotBlank() }
                        .joinToString(" vs ")
                        .ifBlank { event.league ?: event.sport ?: "Live Event" }
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TeamSquircle(
                            logoUrl = event.team_a_logo ?: event.league_icon,
                            fallback = title
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = title,
                            color = scheme.onSurface,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(Modifier.width(12.dp))

                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(
                            if (isLive) scheme.primaryContainer
                            else scheme.surfaceContainerHigh
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = "Open match",
                        tint = if (isLive) scheme.onPrimaryContainer else scheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TeamLine(name: String, logoUrl: String?) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TeamSquircle(logoUrl = logoUrl, fallback = name)
        Spacer(Modifier.width(12.dp))
        Text(
            text = name,
            color = scheme.onSurface,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun TeamSquircle(logoUrl: String?, fallback: String) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .size(34.dp)
            .clip(shape)
            .background(scheme.surfaceContainerHighest),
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
                    .padding(4.dp)
            )
        } else {
            Text(
                text = fallback.take(2).uppercase(),
                color = scheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
