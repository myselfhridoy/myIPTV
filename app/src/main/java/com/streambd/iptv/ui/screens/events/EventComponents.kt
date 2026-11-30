package com.streambd.iptv.ui.screens.events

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
import java.text.SimpleDateFormat
import java.util.Locale

internal fun formatEventShortTime(startsAt: String?): String {
    val date = parseEventDate(startsAt) ?: return "TBA"
    return SimpleDateFormat("hh:mm a", Locale.getDefault()).format(date)
}

internal fun formatPlayzDate(startsAt: String?): String {
    val date = parseEventDate(startsAt) ?: return ""
    return SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(date)
}

internal fun formatPlayzCountdown(
    event: SportzfyEvent,
    nowMs: Long = System.currentTimeMillis()
): String {
    val date = parseEventDate(event.starts_at)
    if (event.is_live == 1) {
        if (date != null) {
            val diffSec = ((nowMs - date.time) / 1000L).coerceAtLeast(0L)
            if (diffSec in 1..(24 * 3600L)) {
                val h = diffSec / 3600
                val m = (diffSec % 3600) / 60
                val s = diffSec % 60
                return String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
            }
        }
        return "Live Now"
    }
    if (date == null) return "Upcoming"
    val diffMs = date.time - nowMs
    if (diffMs <= 0L) return "Ended"
    val totalSec = diffMs / 1000L
    val days = totalSec / (3600 * 24)
    val hours = (totalSec % (3600 * 24)) / 3600
    val mins = (totalSec % 3600) / 60
    val secs = totalSec % 60
    return when {
        days > 0 -> "${days}d ${hours}h ${mins}m"
        else -> String.format(Locale.US, "%02d:%02d:%02d", hours, mins, secs)
    }
}

/**
 * Exact PlayZ TV Horizontal Sport Category Circle (Screenshots 1 & 2, full Android TV D-pad support):
 *  • Deep dark circular icon plate (`#0A0F1A`) with `2dp` `#3A5BFE` blue ring ONLY when selected
 *  • Top-right `#F44336` red circular count badge with crisp `1.2dp` white border
 *  • Centered sport name below (`11.5sp`)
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

    FocusSurface(
        onClick = onClick,
        modifier = modifier.width(68.dp),
        shape = RoundedCornerShape(12.dp),
        containerColor = Color.Transparent,
        focusedContainerColor = PlayzTabActiveGlow,
        ringColor = PlayzPrimary,
        focusScale = 1.04f
    ) { focused ->
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier.size(56.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Color(0xFF0A0F1C))
                        .then(
                            if (selected || focused) Modifier.border(2.dp, PlayzPrimary, CircleShape)
                            else Modifier.border(0.8.dp, Color(0xFF1F2A3F), CircleShape)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (label == "All") {
                        Text(
                            text = "ALL",
                            color = Color.White,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    } else {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = Color.White,
                            modifier = Modifier.size(25.dp)
                        )
                    }
                }

                if (count > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 1.dp, y = (-1).dp)
                            .size(20.dp)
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
                color = PlayzTextPrimary,
                fontSize = 11.5.sp,
                fontWeight = if (selected || focused) FontWeight.SemiBold else FontWeight.Normal,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * Exact PlayZ TV Match Card (Screenshots 2 & 4):
 *  • `#121A27` card, `10dp` corners, uniform `1dp` `#2E3A4E` subtle border
 *  • Centered top header: `18dp` league/sport icon + bold `13sp` `"Sport || League"`
 *  • Left & Right teams: BARE transparent team crests directly on `#121A27` (NO white circles!) + white names
 *  • Center LIVE: bare pulsing red `((•))` broadcast icon + red `"Live"` below (NO box!) + live-ticking `HH:MM:SS`
 *  • Center Scheduled: white `03:00 PM` + bold `#3A5BFE` `dd/MM/yyyy` + live-ticking countdown / `Ended`
 */
@Composable
internal fun PlayzMatchCard(
    event: SportzfyEvent,
    isTv: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(10.dp),
    nowMs: Long = System.currentTimeMillis()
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
    val statusSub = formatPlayzCountdown(event, nowMs)

    val reduceMotion = LocalDeviceProfile.current.reduceMotion
    val livePulse = if (isLive && !reduceMotion) {
        val transition = rememberInfiniteTransition(label = "playzLivePulse")
        val a by transition.animateFloat(
            initialValue = 1f,
            targetValue = 0.25f,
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
        restingBorderColor = PlayzCardStroke,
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
            // 1. Centered `Sport || League` Header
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
                        modifier = Modifier.size(18.dp)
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
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(10.dp))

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
                        modifier = Modifier.padding(horizontal = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        if (isLive) {
                            Icon(
                                imageVector = Icons.Filled.Podcasts,
                                contentDescription = "Live",
                                tint = PlayzLiveRed,
                                modifier = Modifier
                                    .size(20.dp)
                                    .alpha(livePulse)
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "Live",
                                color = PlayzLiveRed,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1
                            )
                        } else {
                            Text(
                                text = shortTime,
                                color = PlayzTextPrimary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1
                            )
                            if (dateLabel.isNotBlank()) {
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = dateLabel,
                                    color = PlayzPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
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

                Text(
                    text = statusSub,
                    color = PlayzTextPrimary,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Normal,
                    maxLines = 1,
                    textAlign = TextAlign.Center
                )
            } else {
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
                    PlayzBareCrest(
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
                            text = if (isLive) "Live · $statusSub" else listOf(dateLabel, shortTime).filter { it.isNotBlank() }.joinToString(" · "),
                            color = if (isLive) PlayzLiveRed else PlayzPrimary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(PlayzToolbar),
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
        PlayzBareCrest(logoUrl = logoUrl, fallback = name, size = 44.dp)
        Spacer(Modifier.height(6.dp))
        Text(
            text = name,
            color = PlayzTextPrimary,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Normal,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * Bare transparent crest directly on dark card (matches Screenshots 2 & 4 flags/NHL/NFL/NBA logos!).
 * Falls back cleanly to a dark monogram badge only when no logo URL exists.
 */
@Composable
internal fun PlayzBareCrest(
    logoUrl: String?,
    fallback: String,
    size: Dp
) {
    if (!logoUrl.isNullOrBlank()) {
        Box(
            modifier = Modifier.size(size),
            contentAlignment = Alignment.Center
        ) {
            RemoteImage(
                url = logoUrl,
                label = fallback,
                contentScale = ContentScale.Fit,
                describe = false,
                sizeHint = ImageSizeHint.Icon,
                fallbackColor = PlayzTextPrimary,
                modifier = Modifier.fillMaxSize()
            )
        }
    } else {
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(PlayzToolbar)
                .border(1.dp, PlayzCardStroke, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = fallback.take(2).uppercase(),
                color = PlayzTextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
