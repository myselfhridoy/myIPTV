package com.streambd.iptv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.theme.FlixooAmber
import com.streambd.iptv.ui.theme.FlixooPrimary
import com.streambd.iptv.ui.theme.FlixooSurface
import com.streambd.iptv.ui.theme.FlixooWhiteCard

/**
 * Decode-size buckets for Coil so posters, logos and backdrops are never
 * decoded larger than needed on low-RAM devices and Android TV.
 */
enum class ImageSizeHint { Auto, Icon, Logo, Poster, Backdrop }

/**
 * Exact Flixoo `● LIVE` Badge (`live_tv_player_screen.dart`):
 * Compact `#D50055` rounded-4dp badge with a crisp `6.dp` white live dot + `"LIVE"`.
 */
@Composable
fun LiveBadge(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(FlixooPrimary)
            .padding(horizontal = 7.dp, vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(Color.White)
        )
        Text(
            text = "LIVE",
            color = Color.White,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.6.sp,
            maxLines = 1
        )
    }
}

/** Crisp Flixoo Rating Badge (`★ 8.4`). */
@Composable
fun RatingBadge(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Color(0xCC000000))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = "★ $text",
            color = FlixooAmber,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

/**
 * Exact Flixoo Live TV Channel Card (`FeaturedTvChannelsContentContainer`):
 *  • Pure `#FFFFFF` crisp white rounded square tile (`8.dp` radius) on `#000000` black
 *  • Makes every Bangladeshi & international TV channel logo ultra-clean and readable
 *  • Optional crisp 1-line white channel name underneath + `#D50055` TV focus ring
 */
@Composable
fun ChannelCard(
    name: String,
    logoUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    subtitle: String? = null,
    isLive: Boolean = false,
    showTitle: Boolean = true,
    focusRequester: FocusRequester? = null,
    onFocused: (() -> Unit)? = null
) {
    val tileShape = RoundedCornerShape(8.dp)

    Column(
        modifier = modifier.semantics(mergeDescendants = true) {},
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        FocusSurface(
            onClick = onClick,
            onLongClick = onLongClick,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.06f),
            shape = tileShape,
            containerColor = FlixooWhiteCard,
            focusedContainerColor = FlixooWhiteCard,
            ringColor = FlixooPrimary,
            focusRequester = focusRequester,
            onFocused = onFocused,
            contentAlignment = Alignment.Center
        ) { _ ->
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                RemoteImage(
                    url = logoUrl,
                    label = name,
                    contentScale = ContentScale.Fit,
                    describe = !showTitle,
                    sizeHint = ImageSizeHint.Logo,
                    fallbackColor = Color(0xFF1F1F24),
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(11.dp)
                )
                if (isLive) {
                    LiveBadge(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(5.dp)
                    )
                }
            }
        }

        if (showTitle) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = name,
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 2.dp)
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = Color.White.copy(alpha = 0.52f),
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp)
                )
            }
        }
    }
}

/**
 * Exact Flixoo Movie / Series Poster Card (`MovieContentContainer`):
 *  • Sharp-modern `6.dp` corners (`2:3` poster aspect)
 *  • Top-right compact badge (`★ rating`) + crisp 1-line white title below
 */
@Composable
fun PosterCard(
    title: String,
    imageUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    rating: String? = null,
    focusRequester: FocusRequester? = null,
    onFocused: (() -> Unit)? = null
) {
    val posterShape = RoundedCornerShape(6.dp)

    Column(modifier = modifier.semantics(mergeDescendants = true) {}) {
        FocusSurface(
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f),
            shape = posterShape,
            containerColor = FlixooSurface,
            focusedContainerColor = Color(0xFF222222),
            ringColor = FlixooPrimary,
            focusRequester = focusRequester,
            onFocused = onFocused
        ) { _ ->
            Box(modifier = Modifier.fillMaxSize()) {
                RemoteImage(
                    url = imageUrl,
                    label = title,
                    contentScale = ContentScale.Crop,
                    describe = false,
                    sizeHint = ImageSizeHint.Poster,
                    allowRgb565 = true,
                    modifier = Modifier.fillMaxSize()
                )
                if (!rating.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(5.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(FlixooPrimary)
                            .padding(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "★ $rating",
                            color = Color.White,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = title,
            color = Color.White,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 1.dp)
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                color = Color.White.copy(alpha = 0.56f),
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 1.dp)
            )
        }
    }
}

@Composable
fun RemoteImage(
    url: String?,
    label: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
    describe: Boolean = true,
    sizeHint: ImageSizeHint = ImageSizeHint.Auto,
    allowRgb565: Boolean = false,
    fallbackColor: Color? = null
) {
    val context = LocalContext.current
    val device = LocalDeviceProfile.current
    val scheme = MaterialTheme.colorScheme
    var failed by remember(url) { mutableStateOf(false) }

    if (url.isNullOrBlank() || failed) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Text(
                text = initialsOf(label),
                color = fallbackColor ?: scheme.onSurfaceVariant,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
        }
    } else {
        val lowEnd = device.isLowEndDevice
        val request = remember(url, context, sizeHint, allowRgb565, lowEnd) {
            ImageRequest.Builder(context)
                .data(url)
                .precision(Precision.INEXACT)
                .allowRgb565(allowRgb565)
                .apply {
                    when (sizeHint) {
                        ImageSizeHint.Icon -> size(128, 128)
                        ImageSizeHint.Logo -> if (lowEnd) size(240, 180) else size(320, 240)
                        ImageSizeHint.Poster -> if (lowEnd) size(240, 360) else size(340, 510)
                        ImageSizeHint.Backdrop -> if (lowEnd) size(720, 405) else size(1080, 608)
                        ImageSizeHint.Auto -> {}
                    }
                }
                .build()
        }
        AsyncImage(
            model = request,
            contentDescription = if (describe) label else null,
            contentScale = contentScale,
            onError = { failed = true },
            modifier = modifier
        )
    }
}

private fun initialsOf(label: String): String =
    label.trim()
        .split(Regex("\\s+"))
        .filter { it.isNotEmpty() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifEmpty { "?" }
