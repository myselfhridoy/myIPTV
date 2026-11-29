package com.streambd.iptv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import coil.compose.AsyncImage
import coil.request.ImageRequest
import coil.size.Precision
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile

/**
 * Decode-size buckets for Coil so posters, logos and backdrops are never
 * decoded larger than needed on low-RAM devices and Android TV.
 */
enum class ImageSizeHint { Auto, Icon, Logo, Poster, Backdrop }

/**
 * Clean Material 3 Tonal Live Indicator (NO blinking red dot, NO neon glow).
 */
@Composable
fun LiveBadge(modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    M3TonalLabel(
        text = "LIVE",
        containerColor = scheme.errorContainer,
        contentColor = scheme.onErrorContainer,
        modifier = modifier
    )
}

/** Clean Material 3 Tonal Rating Badge. */
@Composable
fun RatingBadge(text: String, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    M3TonalLabel(
        text = "★ $text",
        containerColor = scheme.tertiaryContainer,
        contentColor = scheme.onTertiaryContainer,
        modifier = modifier
    )
}

/**
 * Material 3 Expressive Channel Card (Light & Dark Material You safe).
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
    val scheme = MaterialTheme.colorScheme
    val cardShape = RoundedCornerShape(20.dp)

    FocusSurface(
        onClick = onClick,
        onLongClick = onLongClick,
        modifier = modifier.semantics(mergeDescendants = true) {},
        shape = cardShape,
        containerColor = scheme.surfaceContainerLow,
        focusedContainerColor = scheme.surfaceContainerHigh,
        focusRequester = focusRequester,
        onFocused = onFocused,
        contentAlignment = Alignment.TopStart,
        propagateMinConstraints = true
    ) { _ ->
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .padding(6.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(scheme.surfaceContainerHighest),
                contentAlignment = Alignment.Center
            ) {
                RemoteImage(
                    url = logoUrl,
                    label = name,
                    contentScale = ContentScale.Fit,
                    describe = !showTitle,
                    sizeHint = ImageSizeHint.Logo,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp)
                )
                if (isLive) {
                    LiveBadge(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(6.dp)
                    )
                }
            }

            if (showTitle) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 10.dp)
                ) {
                    Text(
                        text = name,
                        color = scheme.onSurface,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Spacer(Modifier.height(1.dp))
                        Text(
                            text = subtitle,
                            color = scheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Material 3 Expressive Media Poster Card (20dp rounded art + clean caption below).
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
    val scheme = MaterialTheme.colorScheme
    val posterShape = RoundedCornerShape(20.dp)

    Column(modifier = modifier.semantics(mergeDescendants = true) {}) {
        FocusSurface(
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f),
            shape = posterShape,
            containerColor = scheme.surfaceContainerHigh,
            focusedContainerColor = scheme.surfaceContainerHighest,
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
                            .padding(8.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xCC111318))
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = "★ $rating",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = title,
            color = scheme.onBackground,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                color = scheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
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
    allowRgb565: Boolean = false
) {
    val context = LocalContext.current
    val device = LocalDeviceProfile.current
    val scheme = MaterialTheme.colorScheme
    var failed by remember(url) { mutableStateOf(false) }

    if (url.isNullOrBlank() || failed) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Text(
                text = initialsOf(label),
                color = scheme.onSurfaceVariant,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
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
                        ImageSizeHint.Logo -> if (lowEnd) size(240, 136) else size(320, 180)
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
