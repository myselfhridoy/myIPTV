package com.streambd.iptv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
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
import com.streambd.iptv.ui.theme.AppTheme
import com.streambd.iptv.ui.theme.FocusRingWhite
import com.streambd.iptv.ui.theme.GlassBorderBrush
import com.streambd.iptv.ui.theme.GlassOverlayDark
import com.streambd.iptv.ui.theme.LogoPlateTint
import com.streambd.iptv.ui.theme.LogoTileBase
import com.streambd.iptv.ui.theme.LogoTileFocused
import com.streambd.iptv.ui.theme.SemanticLive
import com.streambd.iptv.ui.theme.SemanticRating
import com.streambd.iptv.ui.theme.TextSecondary

enum class ImageSizeHint {
    Auto,
    Icon,
    Logo,
    Poster,
    Backdrop
}

private val ChannelSheenBrush = Brush.radialGradient(
    colors = listOf(Color(0x22FFFFFF), LogoPlateTint.copy(alpha = 0.35f), Color.Transparent),
    center = Offset.Unspecified
)

/**
 * Liquid Glass 16:9 Live TV Channel Card with top-lit specular border,
 * luminous dark-room optical logo plate, and clean typography.
 */
@Composable
fun ChannelCard(
    name: String,
    logoUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    isLive: Boolean = false,
    showTitle: Boolean = true,
    focusRequester: FocusRequester? = null,
    onFocused: (() -> Unit)? = null
) {
    val d = AppTheme.dimens
    val reduceMotion = LocalDeviceProfile.current.reduceMotion

    Column(modifier = modifier.semantics(mergeDescendants = true) {}) {
        FocusSurface(
            onClick = onClick,
            onLongClick = onLongClick,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f),
            shape = MaterialTheme.shapes.medium,
            containerColor = LogoTileBase,
            focusedContainerColor = LogoTileFocused,
            specularBorder = true,
            glassSheen = true,
            ringColor = FocusRingWhite,
            focusRequester = focusRequester,
            onFocused = onFocused
        ) { _ ->
            RemoteImage(
                url = logoUrl,
                label = name,
                contentScale = ContentScale.Fit,
                describe = !showTitle,
                sizeHint = ImageSizeHint.Logo,
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (!reduceMotion) {
                            Modifier.drawBehind { drawRect(ChannelSheenBrush) }
                        } else Modifier
                    )
                    .padding(horizontal = d.spaceMd, vertical = d.spaceSm + 2.dp)
            )
            if (isLive) {
                LiveBadge(
                    Modifier
                        .align(Alignment.TopStart)
                        .padding(d.spaceSm)
                )
            }
        }
        if (showTitle) {
            Text(
                text = name,
                color = Color.White.copy(alpha = 0.92f),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 7.dp, start = 2.dp, end = 2.dp)
            )
        }
    }
}

/**
 * Apple TV+ Liquid Glass 2:3 Cinema Poster Card with specular rim
 * and frosted glass star rating capsule.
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
    Column(modifier = modifier.semantics(mergeDescendants = true) {}) {
        FocusSurface(
            onClick = onClick,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f),
            shape = MaterialTheme.shapes.medium,
            containerColor = MaterialTheme.colorScheme.surface,
            focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            specularBorder = true,
            ringColor = FocusRingWhite,
            focusRequester = focusRequester,
            onFocused = onFocused
        ) { _ ->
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
                RatingBadge(
                    text = rating,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(7.dp)
                )
            }
        }
        Text(
            text = title,
            color = Color.White.copy(alpha = 0.94f),
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 7.dp, start = 2.dp, end = 2.dp)
        )
        if (!subtitle.isNullOrBlank()) {
            Text(
                text = subtitle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 2.dp)
            )
        }
    }
}

@Composable
fun LiveBadge(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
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
        Spacer(Modifier.width(4.dp))
        Text(
            text = "LIVE",
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun RatingBadge(text: String, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(50)
    Text(
        text = "★ $text",
        color = SemanticRating,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier
            .clip(shape)
            .background(GlassOverlayDark)
            .border(0.75.dp, GlassBorderBrush, shape)
            .padding(horizontal = 7.dp, vertical = 2.5.dp)
    )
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
    var failed by remember(url) { mutableStateOf(false) }

    if (url.isNullOrBlank() || failed) {
        Box(modifier = modifier, contentAlignment = Alignment.Center) {
            Text(
                text = initialsOf(label),
                color = TextSecondary,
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
