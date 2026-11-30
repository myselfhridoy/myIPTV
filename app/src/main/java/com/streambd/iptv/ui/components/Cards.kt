package com.streambd.iptv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import com.streambd.iptv.ui.theme.PlayzAmber
import com.streambd.iptv.ui.theme.PlayzCardBg
import com.streambd.iptv.ui.theme.PlayzCardStroke
import com.streambd.iptv.ui.theme.PlayzLiveRed
import com.streambd.iptv.ui.theme.PlayzPrimary
import com.streambd.iptv.ui.theme.PlayzTabActiveGlow
import com.streambd.iptv.ui.theme.PlayzTextPrimary
import com.streambd.iptv.ui.theme.PlayzTextSecondary
import com.streambd.iptv.ui.theme.PlayzWhite

/**
 * Decode-size buckets for Coil so posters, logos and backdrops are never
 * decoded larger than needed on low-RAM devices and Android TV.
 */
enum class ImageSizeHint { Auto, Icon, Logo, Poster, Backdrop }

/**
 * Crisp PlayZ TV Live Indicator (`#F44336` broadcast dot + `"LIVE"`).
 */
@Composable
fun LiveBadge(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(PlayzLiveRed.copy(alpha = 0.16f))
            .border(1.dp, PlayzLiveRed.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(PlayzLiveRed)
        )
        Text(
            text = "Live",
            color = PlayzLiveRed,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

/** Crisp PlayZ TV Rating Badge (`★ 8.4`). */
@Composable
fun RatingBadge(text: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(Color(0xCC0E1524))
            .border(1.dp, PlayzCardStroke, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp)
    ) {
        Text(
            text = "★ $text",
            color = PlayzAmber,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
    }
}

/**
 * Exact PlayZ TV Channel Card (`item_channel.xml`):
 *  • Midnight-navy `#121A27` card (`10.dp` corners) with crisp `1.dp` `#33FFFFFF` border
 *    (lights up in `#3A5BFE` on TV D-pad focus!)
 *  • Signature PlayZ TV **68dp Circular White Logo Badge** (`CircleShape`, `#FFFFFF` fill +
 *    thin `#33FFFFFF` circular ring) framing every TV logo uniformly
 *  • Crisp centered 1-line white channel name underneath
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
    val cardShape = RoundedCornerShape(10.dp)

    FocusSurface(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier.semantics(mergeDescendants = true) {},
        shape = cardShape,
        containerColor = PlayzCardBg,
        focusedContainerColor = PlayzTabActiveGlow,
        restingBorderColor = PlayzCardStroke,
        ringColor = PlayzPrimary,
        focusRequester = focusRequester,
        onFocused = onFocused,
        contentAlignment = Alignment.Center,
        propagateMinConstraints = true
    ) { _ ->
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                // Signature PlayZ TV Circular White Channel Logo Badge (item_channel.xml)
                Box(
                    modifier = Modifier
                        .size(66.dp)
                        .clip(CircleShape)
                        .background(PlayzWhite)
                        .border(1.dp, PlayzCardStroke, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    RemoteImage(
                        url = logoUrl,
                        label = name,
                        contentScale = ContentScale.Fit,
                        describe = !showTitle,
                        sizeHint = ImageSizeHint.Logo,
                        fallbackColor = Color(0xFF121A27),
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(8.dp)
                    )
                }

                if (showTitle) {
                    Spacer(Modifier.height(7.dp))
                    Text(
                        text = name,
                        color = PlayzTextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            color = PlayzTextSecondary,
                            fontSize = 10.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            if (isLive) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(PlayzLiveRed)
                )
            }
        }
    }
}

/**
 * PlayZ TV Midnight-Bordered Movie / Series Poster Card (`10.dp` corners + `1.dp` `#33FFFFFF` border).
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
    val posterShape = RoundedCornerShape(10.dp)

    Column(modifier = modifier.semantics(mergeDescendants = true) {}) {
        FocusSurface(
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f),
            shape = posterShape,
            containerColor = PlayzCardBg,
            focusedContainerColor = PlayzTabActiveGlow,
            restingBorderColor = PlayzCardStroke,
            ringColor = PlayzPrimary,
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
                            .padding(6.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(PlayzPrimary)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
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
            color = PlayzTextPrimary,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                color = PlayzTextSecondary,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 2.dp)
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
                        ImageSizeHint.Logo -> if (lowEnd) size(200, 200) else size(280, 280)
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
