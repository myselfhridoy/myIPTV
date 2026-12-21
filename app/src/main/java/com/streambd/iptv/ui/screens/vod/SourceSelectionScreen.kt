package com.streambd.iptv.ui.screens.vod

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Shape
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
import com.streambd.iptv.ui.components.ImageSizeHint
import com.streambd.iptv.ui.components.RemoteImage
import com.streambd.iptv.ui.components.M3TonalIconButton
import com.streambd.iptv.ui.components.M3TonalLabel
import com.streambd.iptv.ui.components.ShimmerBox
import com.streambd.iptv.ui.components.expressiveGroupShape
import com.streambd.iptv.ui.navigation.Routes
import com.streambd.iptv.ui.theme.AppTheme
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
    val vodSourcesRevision by mainViewModel.vodSourcesRevision.collectAsState()
    val scheme = MaterialTheme.colorScheme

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

    LaunchedEffect(m.id, selectedSeason, selectedEpisode, vodSourcesRevision) {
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background)
    ) {
        AppTopBar(
            title = "Select Source",
            subtitle = m.displayTitle,
            onBack = { navController.popBackStack() },
            actions = {
                M3TonalIconButton(
                    icon = Icons.Default.Refresh,
                    contentDescription = "Refresh sources",
                    onClick = refresh
                )
            }
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(scheme.surfaceContainerLow)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            RemoteImage(
                url = m.backdropUrlCompact.ifEmpty { m.posterUrlCompact.ifEmpty { m.posterUrl } },
                label = m.displayTitle,
                contentScale = ContentScale.Crop,
                describe = false,
                sizeHint = ImageSizeHint.Poster,
                modifier = Modifier
                    .size(width = 76.dp, height = 104.dp)
                    .clip(RoundedCornerShape(14.dp))
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (m.isMovie) "MOVIE • READY TO WATCH" else "SERIES • SELECT SOURCE",
                    color = scheme.primary,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.ExtraBold
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = m.displayTitle,
                    color = scheme.onSurface,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!m.isMovie && selectedSeason != null && selectedEpisode != null) {
                    Spacer(Modifier.height(5.dp))
                    Text(
                        text = "Season $selectedSeason  ·  Episode $selectedEpisode",
                        color = scheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Spacer(Modifier.height(5.dp))
                Text(
                    text = "Choose a source to start playback",
                    color = scheme.onSurfaceVariant,
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }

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

@Composable
private fun SourcesSkeleton() {
    val d = AppTheme.dimens
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .padding(horizontal = d.screenPaddingH, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "Searching addons for streams…",
                color = scheme.onBackground,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "This may take a moment",
                color = scheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
            Spacer(Modifier.height(8.dp))
            repeat(5) { idx ->
                ShimmerBox(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(74.dp),
                    shape = expressiveGroupShape(idx, 5)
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
    val scheme = MaterialTheme.colorScheme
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
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = if (isResolving)
                    "Found ${streams.size} source(s) so far…"
                else
                    "${streams.size} source${if (streams.size > 1) "s" else ""} available",
                color = scheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
            )

            streams.forEachIndexed { index, stream ->
                StreamSourceCard(
                    stream = stream,
                    shape = expressiveGroupShape(index, streams.size),
                    focusRequester = if (index == 0) firstFocusRequester else null,
                    onClick = { onClick(stream) }
                )
            }

            if (isResolving) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = scheme.primary,
                        strokeWidth = 2.5.dp,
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
    shape: Shape,
    focusRequester: FocusRequester?,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val isTv = LocalDeviceProfile.current.isTv

    val isHighRes = stream.quality.contains("4K", ignoreCase = true) ||
        stream.quality.contains("2160", ignoreCase = true) ||
        stream.quality.contains("1080", ignoreCase = true) ||
        stream.quality.contains("FHD", ignoreCase = true)

    FocusSurface(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = shape,
        containerColor = scheme.surfaceContainerLow,
        focusedContainerColor = scheme.surfaceContainerHigh,
        focusScale = if (isTv) 1.02f else 1f,
        focusRequester = focusRequester,
        contentAlignment = Alignment.CenterStart,
        propagateMinConstraints = true
    ) { _ ->
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isHighRes) scheme.primaryContainer else scheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Source,
                    contentDescription = null,
                    tint = if (isHighRes) scheme.onPrimaryContainer else scheme.onSecondaryContainer,
                    modifier = Modifier.size(21.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stream.provider.ifBlank { "Unknown Provider" },
                    color = scheme.onSurface,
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
                    M3TonalLabel(
                        text = stream.quality,
                        containerColor = if (isHighRes) scheme.tertiaryContainer else scheme.surfaceContainerHighest,
                        contentColor = if (isHighRes) scheme.onTertiaryContainer else scheme.onSurfaceVariant
                    )
                    if (!stream.type.isNullOrEmpty()) {
                        Text(
                            text = stream.type.uppercase(),
                            color = scheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }

            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(scheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "Play",
                    tint = scheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
