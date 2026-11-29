package com.streambd.iptv.ui.screens.vod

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.HighQuality
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Source
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.streambd.iptv.data.models.StreamSource
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.components.AppTopBar
import com.streambd.iptv.ui.components.EmptyState
import com.streambd.iptv.ui.components.FocusSurface
import com.streambd.iptv.ui.components.GlassCircleButton
import com.streambd.iptv.ui.components.ShimmerBox
import com.streambd.iptv.ui.components.ambientStudioGlow
import com.streambd.iptv.ui.navigation.Routes
import com.streambd.iptv.ui.theme.AppTheme
import com.streambd.iptv.ui.theme.GlassBorderBrush
import com.streambd.iptv.ui.theme.GlassFillMedium
import com.streambd.iptv.ui.theme.GlassFillSubtle
import com.streambd.iptv.ui.theme.LogoTileBase
import com.streambd.iptv.ui.theme.LogoTileFocused
import com.streambd.iptv.ui.theme.ObsidianBackground
import com.streambd.iptv.ui.theme.SemanticRating
import com.streambd.iptv.ui.theme.SemanticSuccess
import com.streambd.iptv.ui.theme.SemanticWarn
import com.streambd.iptv.ui.theme.TextSecondary
import com.streambd.iptv.ui.viewmodels.MainViewModel
import com.streambd.iptv.ui.viewmodels.TmdbViewModel
import kotlinx.coroutines.delay

private fun qualityRank(q: String?): Int {
    val s = q?.lowercase() ?: return 0
    return when {
        s.contains("4k") || s.contains("2160") -> 100
        s.contains("1080") || s.contains("fhd") -> 80
        s.contains("720") || (s.contains("hd") && !s.contains("fhd")) -> 60
        s.contains("480") || s.contains("sd") -> 40
        s.contains("cam") -> 10
        else -> 5
    }
}

@Composable
fun SourceSelectionScreen(
    mainViewModel: MainViewModel,
    tmdbViewModel: TmdbViewModel,
    navController: NavController
) {
    val context = LocalContext.current
    val media by tmdbViewModel.selectedMedia.collectAsState()
    val isResolving by mainViewModel.isResolvingStreams.collectAsState()
    val streamsRaw by mainViewModel.availableStreams.collectAsState()
    val selectedSeason by mainViewModel.selectedSeason.collectAsState()
    val selectedEpisode by mainViewModel.selectedEpisode.collectAsState()

    var everHadMedia by remember { mutableStateOf(false) }
    LaunchedEffect(media) {
        if (media != null) {
            everHadMedia = true
        } else if (everHadMedia) {
            navController.popBackStack()
        }
    }

    if (media == null) return

    val m = media!!

    LaunchedEffect(m.id, selectedSeason, selectedEpisode) {
        val type = if (m.isMovie) "movie" else "tv"
        mainViewModel.fetchVodStreams(
            context = context,
            type = type,
            tmdbId = m.id,
            season = selectedSeason,
            episode = selectedEpisode
        )
    }

    val streams = remember(streamsRaw) {
        streamsRaw
            .distinctBy { "${it.provider}|${it.quality}|${it.type.orEmpty()}|${it.url}" }
            .sortedWith(
                compareByDescending<StreamSource> { qualityRank(it.quality) }
                    .thenBy { it.provider.lowercase() }
            )
    }

    val refresh: () -> Unit = {
        val type = if (m.isMovie) "movie" else "tv"
        mainViewModel.fetchVodStreams(
            context = context,
            type = type,
            tmdbId = m.id,
            season = selectedSeason,
            episode = selectedEpisode,
            forceRefresh = true
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBackground)
            .ambientStudioGlow(tint = Color(0x16FFFFFF))
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            AppTopBar(
                title = "Select Source",
                subtitle = m.displayTitle,
                onBack = { navController.popBackStack() },
                actions = {
                    GlassCircleButton(
                        icon = Icons.Default.Refresh,
                        contentDescription = "Refresh sources",
                        onClick = refresh
                    )
                }
            )

            when {
                isResolving && streams.isEmpty() -> SourcesSkeleton()

                streams.isEmpty() && !isResolving -> EmptyState(
                    title = "No streams found",
                    message = "Try a different title or check addons",
                    icon = Icons.Default.Source,
                    actionLabel = "Refresh",
                    onAction = refresh
                )

                else -> StreamList(
                    streams = streams,
                    isResolving = isResolving,
                    onClick = { stream ->
                        mainViewModel.selectStream(stream)
                        navController.navigate(Routes.VOD_PLAYER)
                    }
                )
            }
        }
    }
}

@Composable
private fun SourcesSkeleton() {
    val d = AppTheme.dimens
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .padding(horizontal = d.screenPaddingH, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Searching addons for streams…",
                color = Color.White,
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                text = "This may take a moment",
                color = TextSecondary,
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(4.dp))
            repeat(5) {
                ShimmerBox(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp),
                    shape = MaterialTheme.shapes.medium
                )
            }
        }
    }
}

@Composable
private fun StreamList(
    streams: List<StreamSource>,
    isResolving: Boolean,
    onClick: (StreamSource) -> Unit
) {
    val d = AppTheme.dimens
    val firstFocusRequester = remember { FocusRequester() }

    LaunchedEffect(streams.isNotEmpty()) {
        if (streams.isEmpty()) return@LaunchedEffect
        repeat(4) { attempt ->
            delay(120L + attempt * 80L)
            if (runCatching { firstFocusRequester.requestFocus() }.isSuccess) {
                return@LaunchedEffect
            }
        }
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = d.screenPaddingH, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (isResolving)
                    "Found ${streams.size} source(s) so far…"
                else
                    "${streams.size} source${if (streams.size > 1) "s" else ""} available",
                color = TextSecondary,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(bottom = 2.dp)
            )

            streams.forEachIndexed { index, stream ->
                StreamSourceCard(
                    stream = stream,
                    focusRequester = if (index == 0) firstFocusRequester else null,
                    onClick = { onClick(stream) }
                )
            }

            if (isResolving) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = Color.White,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun StreamSourceCard(
    stream: StreamSource,
    focusRequester: FocusRequester?,
    onClick: () -> Unit
) {
    val isTv = LocalDeviceProfile.current.isTv

    val qualityColor = remember(stream.quality) {
        when {
            stream.quality.contains("4K", ignoreCase = true) ||
                stream.quality.contains("2160", ignoreCase = true) -> SemanticRating
            stream.quality.contains("1080", ignoreCase = true) ||
                stream.quality.contains("FHD", ignoreCase = true) -> SemanticSuccess
            stream.quality.contains("CAM", ignoreCase = true) -> SemanticWarn
            else -> Color.White
        }
    }

    FocusSurface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        containerColor = LogoTileBase,
        focusedContainerColor = LogoTileFocused,
        specularBorder = true,
        glassSheen = true,
        focusScale = if (isTv) 1.02f else 1f,
        focusRequester = focusRequester,
        contentAlignment = Alignment.CenterStart,
        propagateMinConstraints = true
    ) { focused ->
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(if (focused) GlassFillMedium else GlassFillSubtle)
                    .border(0.75.dp, GlassBorderBrush, RoundedCornerShape(13.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Source,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stream.provider.ifBlank { "Unknown Provider" },
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(5.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(qualityColor.copy(alpha = 0.14f))
                            .border(0.6.dp, qualityColor.copy(alpha = 0.45f), RoundedCornerShape(50))
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.HighQuality,
                            contentDescription = null,
                            tint = qualityColor,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = stream.quality,
                            color = qualityColor,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    if (!stream.type.isNullOrEmpty()) {
                        Text(
                            text = stream.type.uppercase(),
                            color = TextSecondary,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }

            Icon(
                imageVector = Icons.Default.PlayArrow,
                contentDescription = "Play",
                tint = if (focused) Color.White else TextSecondary,
                modifier = Modifier.size(26.dp)
            )
        }
    }
}
