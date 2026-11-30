package com.streambd.iptv.ui.screens.events

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Podcasts
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.streambd.iptv.data.models.SportzfyEvent
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.components.FocusSurface
import com.streambd.iptv.ui.components.ImageSizeHint
import com.streambd.iptv.ui.components.RemoteImage
import com.streambd.iptv.ui.theme.PlayzBadgeRed
import com.streambd.iptv.ui.theme.PlayzCardBg
import com.streambd.iptv.ui.theme.PlayzCardStroke
import com.streambd.iptv.ui.theme.PlayzLiveRed
import com.streambd.iptv.ui.theme.PlayzPrimary
import com.streambd.iptv.ui.theme.PlayzTabActiveGlow
import com.streambd.iptv.ui.theme.PlayzTextPrimary
import com.streambd.iptv.ui.theme.PlayzTextSecondary
import com.streambd.iptv.ui.theme.PlayzToolbar
import com.streambd.iptv.ui.theme.PlayzWhite
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

internal fun formatEventShortTime(startsAt: String?): String {
    val date = parseEventDate(startsAt) ?: return "TBA"
    return SimpleDateFormat("h:mm a", Locale.getDefault()).format(date)
}

internal fun formatPlayzDate(startsAt: String?): String {
    val date = parseEventDate(startsAt) ?: return ""
    val calNow = Calendar.getInstance()
    val calEv = Calendar.getInstance().apply { time = date }
    val sameYear = calNow.get(Calendar.YEAR) == calEv.get(Calendar.YEAR)
    val dayDiff = calEv.get(Calendar.DAY_OF_YEAR) - calNow.get(Calendar.DAY_OF_YEAR)
    return when {
        sameYear && dayDiff == 0 -> "Today"
        sameYear && dayDiff == 1 -> "Tomorrow"
        else -> SimpleDateFormat("dd MMM", Locale.getDefault()).format(date)
    }
}

internal fun formatPlayzCountdown(event: SportzfyEvent): String {
    val date = parseEventDate(event.starts_at)
    val now = System.currentTimeMillis()
    if (event.is_live == 1) {
        if (date != null) {
            val diffMin = ((now - date.time) / 60_000L).coerceAtLeast(0L)
            if (diffMin in 1..360) {
                val h = diffMin / 60
                val m = diffMin % 60
                return if (h > 0) "Live · ${h}h ${m}m" else "Live · ${m}m"
            }
        }
        return "Live Now"
    }
    if (date == null) return "Scheduled"
    val diffMs = date.time - now
    if (diffMs <= 0L) return "Started"
    val totalMin = diffMs / 60_000L
    val days = totalMin / (60 * 24)
    val hours = (totalMin % (60 * 24)) / 60
    val mins = totalMin % 60
    return when {
        days > 0 -> "Starts in ${days}d ${hours}h"
        hours > 0 -> "Starts in ${hours}h ${mins}m"
        else -> "Starts in ${mins.coerceAtLeast(1)}m"
    }
}

/**
 * Exact PlayZ TV Horizontal Sport Category Circle (`item_event_home.xml` + `badge_circle_background.xml`):
 *  • 54dp circular dark-navy container (`#121A27`) with `#3A5BFE` Royal Blue active border
 *  • Crisp top-right `#F44336` red circular count badge with `1.dp` pure white ring!
 *  • Centered sport name below (`11sp` Medium)
 */
@Composable
internal fun PlayzSportCategoryCircle(
    label: String,
    count: Int,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val icon = if (label == "All") Icons.Filled.GridView else sportIcon(label)
    val borderColor = if (selected) PlayzPrimary else PlayzCardStroke
    val bgColor = if (selected) PlayzTabActiveGlow else PlayzCardBg

    Column(
        modifier = modifier
            .width(68.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier.size(56.dp),
            contentAlignment = Alignment.Center
        ) {
            // Circular sport icon plate
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(bgColor)
                    .border(
                        width = if (selected) 2.dp else 1.dp,
                        color = borderColor,
                        shape = CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (selected) Color.White else PlayzTextPrimary,
                    modifier = Modifier.size(24.dp)
                )
            }

            // Exact PlayZ TV red white-ringed count badge (`badge_circle_background.xml`)
            if (count > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 2.dp, y = (-2).dp)
                        .size(21.dp)
                        .clip(CircleShape)
                        .background(PlayzBadgeRed)
                        .border(1.2.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (count > 99) "99+" else count.toString(),
                        color = Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }

        Spacer(Modifier.height(5.dp))

        Text(
            text = label,
            color = if (selected) PlayzPrimary else PlayzTextPrimary,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * Exact PlayZ TV Match Card (`item_event.xml`):
 *  • Midnight-navy `#121A27` card, `10.dp` rounded corners, crisp `1.dp` `#33FFFFFF` border
 *    (or subtle `#3A5BFE` highlight on TV focus)
 *  • Centered top league header: `18.dp` sport/league icon + bold `13sp` `"Sport || League"`
 *  • 3-Column Match Arena:
 *      - Left (`weight(1f)`): circular team crest (`40.dp`) + centered white team name
 *      - Center:
 *          * Live: pulsing red `((•))` Live badge + elapsed timer
 *          * Scheduled: white kickoff time + bold **`#3A5BFE` Royal Blue** date + countdown below
 *      - Right (`weight(1f)`): circular team crest (`40.dp`) + centered white team name
 */
@Composable
internal fun PlayzMatchCard(
    event: SportzfyEvent,
    isTv: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(10.dp)
) {
    val isLive = event.is_live == 1
    val hasTwoTeams = !event.team_a_name.isNullOrBlank() && !event.team_b_name.isNullOrBlank()
    val headerTitle = remember(event.sport, event.league, event.round) {
        val parts = listOfNotNull(
            event.sport?.takeIf { it.isNotBlank() },
            event.league?.takeIf { it.isNotBlank() } ?: event.round?.takeIf { it.isNotBlank() }
        )
        if (parts.isNotEmpty()) parts.joinToString(" || ") else "Live Match"
    }
    val shortTime = remember(event.starts_at) { formatEventShortTime(event.starts_at) }
    val dateLabel = remember(event.starts_at) { formatPlayzDate(event.starts_at) }
    val statusSub = remember(event.is_live, event.starts_at) { formatPlayzCountdown(event) }

    val reduceMotion = LocalDeviceProfile.current.reduceMotion
    val livePulse = if (isLive && !reduceMotion) {
        val transition = rememberInfiniteTransition(label = "playzLivePulse")
        val a by transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.35f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 850),
                repeatMode = RepeatMode.Reverse
            ),
            label = "liveDotAlpha"
        )
        a
    } else 1f

    FocusSurface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        containerColor = PlayzCardBg,
        focusedContainerColor = PlayzTabActiveGlow,
        restingBorderColor = if (isLive) PlayzPrimary.copy(alpha = 0.55f) else PlayzCardStroke,
        ringColor = PlayzPrimary,
        focusScale = if (isTv) 1.02f else 1f,
        contentAlignment = Alignment.TopStart,
        propagateMinConstraints = true
    ) { _ ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // 1. Centered PlayZ Header: `Sport || League`
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (!event.league_icon.isNullOrBlank()) {
                    RemoteImage(
                        url = event.league_icon,
                        label = headerTitle,
                        contentScale = ContentScale.Fit,
                        describe = false,
                        sizeHint = ImageSizeHint.Icon,
                        modifier = Modifier
                            .size(18.dp)
                            .clip(CircleShape)
                    )
                } else {
                    Icon(
                        imageVector = sportIcon(event.sport),
                        contentDescription = null,
                        tint = PlayzTextSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(Modifier.width(6.dp))
                Text(
                    text = headerTitle,
                    color = PlayzTextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(10.dp))

            // 2. 3-Column Match Arena
            if (hasTwoTeams) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PlayzTeamColumn(
                        name = event.team_a_name.orEmpty(),
                        logoUrl = event.team_a_logo,
                        modifier = Modifier.weight(1f)
                    )

                    Column(
                        modifier = Modifier.padding(horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        if (isLive) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(100.dp))
                                    .background(PlayzLiveRed.copy(alpha = 0.16f))
                                    .border(1.dp, PlayzLiveRed.copy(alpha = 0.5f), RoundedCornerShape(100.dp))
                                    .padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Podcasts,
                                    contentDescription = "Live",
                                    tint = PlayzLiveRed,
                                    modifier = Modifier
                                        .size(14.dp)
                                        .alpha(livePulse)
                                )
                                Text(
                                    text = "Live",
                                    color = PlayzLiveRed,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        } else {
                            Text(
                                text = shortTime,
                                color = PlayzTextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1
                            )
                            if (dateLabel.isNotBlank()) {
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = dateLabel,
                                    color = PlayzPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    PlayzTeamColumn(
                        name = event.team_b_name.orEmpty(),
                        logoUrl = event.team_b_logo,
                        modifier = Modifier.weight(1f)
                    )
                }

                Spacer(Modifier.height(6.dp))

                // 3. Bottom Centered Countdown / Elapsed Status (`item_event.xml` `tvCountdown`)
                Text(
                    text = statusSub,
                    color = if (isLive) PlayzLiveRed else PlayzTextSecondary,
                    fontSize = 11.sp,
                    fontWeight = if (isLive) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    textAlign = TextAlign.Center
                )
            } else {
                // Single-headline event (WWE, F1 Grand Prix, UFC card)
                val title = listOfNotNull(event.team_a_name, event.team_b_name)
                    .filter { it.isNotBlank() }
                    .joinToString(" vs ")
                    .ifBlank { event.league ?: event.sport ?: "Live Event" }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PlayzCrestCircle(
                        logoUrl = event.team_a_logo ?: event.league_icon,
                        fallback = title,
                        size = 42.dp
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            color = PlayzTextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = if (isLive) statusSub else listOf(dateLabel, shortTime).filter { it.isNotBlank() }.joinToString(" · "),
                            color = if (isLive) PlayzLiveRed else PlayzPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(if (isLive) PlayzLiveRed else PlayzToolbar),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = "Watch",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PlayzTeamColumn(
    name: String,
    logoUrl: String?,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        PlayzCrestCircle(logoUrl = logoUrl, fallback = name, size = 40.dp)
        Spacer(Modifier.height(5.dp))
        Text(
            text = name,
            color = PlayzTextPrimary,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun PlayzCrestCircle(
    logoUrl: String?,
    fallback: String,
    size: Dp
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(if (!logoUrl.isNullOrBlank()) PlayzWhite else PlayzToolbar)
            .border(1.dp, PlayzCardStroke, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (!logoUrl.isNullOrBlank()) {
            RemoteImage(
                url = logoUrl,
                label = fallback,
                contentScale = ContentScale.Fit,
                describe = false,
                sizeHint = ImageSizeHint.Icon,
                fallbackColor = Color(0xFF121A27),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(5.dp)
            )
        } else {
            Text(
                text = fallback.take(2).uppercase(),
                color = PlayzTextPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
