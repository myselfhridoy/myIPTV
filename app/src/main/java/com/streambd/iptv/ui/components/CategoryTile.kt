package com.streambd.iptv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.theme.FocusRingWhite
import com.streambd.iptv.ui.theme.GlassBorderBrush
import com.streambd.iptv.ui.theme.GlassFillMedium
import com.streambd.iptv.ui.theme.GlassFillSubtle
import com.streambd.iptv.ui.theme.LogoTileBase
import com.streambd.iptv.ui.theme.LogoTileFocused
import com.streambd.iptv.ui.theme.TextSecondary

/**
 * Rich Visual Liquid Glass Category Card for Live TV.
 *
 * Replaces flat gray text rows with sculpted vertical glass cards featuring
 * a frosted optical emblem lens, specular top-lit border, optional channel
 * count capsule, and bold centered editorial title.
 */
@Composable
fun CategoryTile(
    name: String,
    logoUrl: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    channelCount: Int? = null,
    focusRequester: FocusRequester? = null
) {
    val isTv = LocalDeviceProfile.current.isTv
    val cardHeight = if (isTv) 138.dp else 128.dp
    val lensShape = RoundedCornerShape(16.dp)

    FocusSurface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .height(cardHeight)
            .semantics(mergeDescendants = true) {},
        shape = MaterialTheme.shapes.large,
        containerColor = LogoTileBase,
        focusedContainerColor = LogoTileFocused,
        specularBorder = true,
        glassSheen = true,
        ringColor = FocusRingWhite,
        focusRequester = focusRequester,
        propagateMinConstraints = true
    ) { focused ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
        ) {
            if (channelCount != null && channelCount > 0) {
                Text(
                    text = "$channelCount",
                    color = if (focused) Color.White else TextSecondary,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .clip(RoundedCornerShape(50))
                        .background(GlassFillSubtle)
                        .border(0.6.dp, GlassBorderBrush, RoundedCornerShape(50))
                        .padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(top = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(if (isTv) 54.dp else 50.dp)
                        .clip(lensShape)
                        .background(if (focused) GlassFillMedium else GlassFillSubtle)
                        .border(0.75.dp, GlassBorderBrush, lensShape),
                    contentAlignment = Alignment.Center
                ) {
                    if (!logoUrl.isNullOrBlank()) {
                        RemoteImage(
                            url = logoUrl,
                            label = name,
                            contentScale = ContentScale.Fit,
                            describe = false,
                            sizeHint = ImageSizeHint.Icon,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(7.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Default.LiveTv,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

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
    }
}
