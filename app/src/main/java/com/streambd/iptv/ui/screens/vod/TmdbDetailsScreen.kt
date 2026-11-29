package com.streambd.iptv.ui.screens.vod

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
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
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import com.streambd.iptv.data.models.TmdbGenre
import com.streambd.iptv.data.models.TmdbMedia
import com.streambd.iptv.data.models.TmdbSeason
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.components.AppButton
import com.streambd.iptv.ui.components.AppIconButton
import com.streambd.iptv.ui.components.CategoryChip
import com.streambd.iptv.ui.components.ImageSizeHint
import com.streambd.iptv.ui.components.PremiumDialogScaffold
import com.streambd.iptv.ui.components.PremiumOptionRow
import com.streambd.iptv.ui.components.RemoteImage
import com.streambd.iptv.ui.components.SelectField
import com.streambd.iptv.ui.navigation.Routes
import com.streambd.iptv.ui.theme.GraphiteHairline
import com.streambd.iptv.ui.theme.SemanticRating
import com.streambd.iptv.ui.viewmodels.MainViewModel
import com.streambd.iptv.ui.viewmodels.TmdbViewModel
import kotlinx.coroutines.delay
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class, ExperimentalComposeUiApi::class)
@Composable
fun TmdbDetailsScreen(
    mainViewModel: MainViewModel,
    tmdbViewModel: TmdbViewModel,
    navController: NavController
) {
    val media by tmdbViewModel.selectedMedia.collectAsState()
    val tvDetails by tmdbViewModel.selectedTvDetails.collectAsState()
    val movieDetails by tmdbViewModel.selectedMovieDetails.collectAsState()

    val device = LocalDeviceProfile.current
    val isTv = device.isTv
    val isPortrait = !device.isLandscape
    val isCompact = device.screenWidthDp < 600 && !isTv

    val backButtonFocusRequester = remember { FocusRequester() }
    val watchButtonFocusRequester = remember { FocusRequester() }

    val mediaId = media?.id

    val savedSelection = remember(mediaId) {
        mediaId?.let { mainViewModel.getVodSelectionFor(it) }
    }
    var localSeason by remember(mediaId) { mutableStateOf<Int?>(savedSelection?.first) }
    var localEpisode by remember(mediaId) { mutableStateOf<Int?>(savedSelection?.second) }
    var expandedSeason by remember(mediaId) { mutableStateOf(false) }
    var expandedEpisode by remember(mediaId) { mutableStateOf(false) }

    LaunchedEffect(mediaId) {
        val current = media ?: return@LaunchedEffect
        if (current.isMovie) {
            tmdbViewModel.fetchMovieDetails(current.id)
        } else {
            tmdbViewModel.fetchTvDetails(current.id)
        }
    }

    val m = media ?: return

    var playHasFocus by remember(mediaId) { mutableStateOf(false) }
    LaunchedEffect(mediaId, m) {
        repeat(10) { attempt ->
            delay(150L + attempt * 100L)
            if (playHasFocus) return@LaunchedEffect
            runCatching { watchButtonFocusRequester.requestFocus() }
        }
    }
    val playButtonModifier = Modifier.onFocusChanged { if (it.isFocused) playHasFocus = true }

    val currentTvDetails = tvDetails?.takeIf { it.id == m.id && !m.isMovie }
    val currentMovieDetails = movieDetails?.takeIf { it.id == m.id && m.isMovie }

    val genres = if (m.isMovie) currentMovieDetails?.genres else currentTvDetails?.genres
    val tagline = if (m.isMovie) currentMovieDetails?.tagline else currentTvDetails?.tagline
    val runtime = currentMovieDetails?.runtime
    val totalSeasons = currentTvDetails?.number_of_seasons

    val validSeasons = remember(currentTvDetails, m.isMovie) {
        if (!m.isMovie && currentTvDetails != null) {
            currentTvDetails.seasons.filter { it.season_number > 0 }
        } else emptyList()
    }
    val effectiveSeason: Int? = localSeason ?: validSeasons.firstOrNull()?.season_number
    val selectedSeasonObj = validSeasons.find { it.season_number == effectiveSeason }
        ?: validSeasons.firstOrNull()
    val effectiveEpisode: Int = localEpisode
        ?.takeIf { it in 1..(selectedSeasonObj?.episode_count ?: 0) }
        ?: 1

    LaunchedEffect(m.id, effectiveSeason, effectiveEpisode, validSeasons.isNotEmpty()) {
        if (!m.isMovie && validSeasons.isNotEmpty() && effectiveSeason != null) {
            mainViewModel.setVodSelection(m.id, effectiveSeason, effectiveEpisode)
        }
    }

    val seasonItemFocusRequester = remember { FocusRequester() }
    LaunchedEffect(expandedSeason) {
        if (expandedSeason && validSeasons.isNotEmpty()) {
            delay(80)
            runCatching { seasonItemFocusRequester.requestFocus() }
        }
    }

    val episodeItemFocusRequester = remember { FocusRequester() }
    LaunchedEffect(expandedEpisode, selectedSeasonObj?.season_number) {
        if (expandedEpisode && selectedSeasonObj != null) {
            delay(80)
            runCatching { episodeItemFocusRequester.requestFocus() }
        }
    }

    val scheme = MaterialTheme.colorScheme
    val bg = scheme.background
    val backdropAspect = 16f / 10f

    val onPlay: () -> Unit = {
        if (!m.isMovie && effectiveSeason != null) {
            mainViewModel.setVodSelection(m.id, effectiveSeason, effectiveEpisode)
        }
        navController.navigate(Routes.SOURCE_SELECTION)
    }

    val backdropModel = remember(m, device.isLowEndDevice, isPortrait) {
        val raw = if (device.isLowEndDevice || isPortrait) {
            m.backdropUrlCompact.ifEmpty { m.backdropUrl }
        } else {
            m.backdropUrl
        }
        raw.ifEmpty { m.posterUrlCompact.ifEmpty { m.posterUrl } }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
    ) {
        if (isPortrait) {
            val portraitScrim = remember(bg) {
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        bg.copy(alpha = 0.55f),
                        bg
                    )
                )
            }
            RemoteImage(
                url = backdropModel,
                label = m.displayTitle,
                contentScale = ContentScale.Crop,
                describe = false,
                sizeHint = ImageSizeHint.Backdrop,
                allowRgb565 = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(backdropAspect)
                    .align(Alignment.TopCenter)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(backdropAspect)
                    .align(Alignment.TopCenter)
                    .drawBehind { drawRect(portraitScrim) }
            )
        } else {
            val landscapeVScrim = remember(bg) {
                Brush.verticalGradient(
                    colors = listOf(
                        bg.copy(alpha = 0.14f),
                        bg.copy(alpha = 0.62f),
                        bg.copy(alpha = 0.96f),
                        bg
                    )
                )
            }
            val landscapeHScrim = remember(bg) {
                Brush.horizontalGradient(
                    colorStops = arrayOf(
                        0f to bg.copy(alpha = 0.92f),
                        0.5f to bg.copy(alpha = 0.42f),
                        1f to Color.Transparent
                    )
                )
            }
            RemoteImage(
                url = backdropModel,
                label = m.displayTitle,
                contentScale = ContentScale.Crop,
                describe = false,
                sizeHint = ImageSizeHint.Backdrop,
                allowRgb565 = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.8f)
                    .align(Alignment.TopCenter)
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .drawBehind {
                        drawRect(landscapeVScrim)
                        drawRect(landscapeHScrim)
                    }
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
        ) {
            if (isPortrait) {
                Spacer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(backdropAspect * 1.25f)
                )
                DetailsInfo(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    media = m,
                    genres = genres,
                    tagline = tagline,
                    runtime = runtime,
                    totalSeasons = totalSeasons,
                    wide = false,
                    isCompact = isCompact,
                    validSeasons = validSeasons,
                    effectiveSeason = effectiveSeason,
                    effectiveEpisode = effectiveEpisode,
                    watchButtonFocusRequester = watchButtonFocusRequester,
                    playButtonModifier = playButtonModifier,
                    backButtonFocusRequester = backButtonFocusRequester,
                    onPlay = onPlay,
                    onOpenSeason = { expandedSeason = true },
                    onOpenEpisode = { expandedEpisode = true }
                )
            } else {
                Spacer(modifier = Modifier.height(if (isTv) 88.dp else 76.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = if (isTv) 48.dp else 32.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(176.dp)
                            .height(264.dp)
                            .clip(MaterialTheme.shapes.medium)
                            .border(1.dp, GraphiteHairline, MaterialTheme.shapes.medium)
                    ) {
                        RemoteImage(
                            url = m.posterUrlCompact.ifEmpty { m.posterUrl },
                            label = m.displayTitle,
                            contentScale = ContentScale.Crop,
                            describe = false,
                            sizeHint = ImageSizeHint.Poster,
                            allowRgb565 = true,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    Spacer(modifier = Modifier.width(32.dp))
                    DetailsInfo(
                        modifier = Modifier.weight(1f),
                        media = m,
                        genres = genres,
                        tagline = tagline,
                        runtime = runtime,
                        totalSeasons = totalSeasons,
                        wide = true,
                        isCompact = false,
                        validSeasons = validSeasons,
                        effectiveSeason = effectiveSeason,
                        effectiveEpisode = effectiveEpisode,
                        watchButtonFocusRequester = watchButtonFocusRequester,
                        playButtonModifier = playButtonModifier,
                        backButtonFocusRequester = backButtonFocusRequester,
                        onPlay = onPlay,
                        onOpenSeason = { expandedSeason = true },
                        onOpenEpisode = { expandedEpisode = true }
                    )
                }
            }
        }

        // Translucent floating back button
        AppIconButton(
            icon = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Back",
            onClick = { navController.popBackStack() },
            tint = Color.White,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(if (isPortrait) 12.dp else 24.dp)
                .size(44.dp)
                .clip(CircleShape)
                .background(Color(0x880A0A0C))
                .border(0.5.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                .focusProperties {
                    down = watchButtonFocusRequester
                    right = watchButtonFocusRequester
                },
            focusRequester = backButtonFocusRequester
        )
    }

    // ── Season dialog (non-lazy) ──
    if (expandedSeason && validSeasons.isNotEmpty()) {
        PremiumDialogScaffold(
            title = "Select Season",
            subtitle = "${validSeasons.size} season${if (validSeasons.size > 1) "s" else ""}",
            onDismiss = { expandedSeason = false },
            scrollContent = false
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 340.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                validSeasons.forEach { season ->
                    val isSelected = effectiveSeason == season.season_number
                    PremiumOptionRow(
                        title = "Season ${season.season_number}",
                        subtitle = if (season.episode_count > 0)
                            "${season.episode_count} episode${if (season.episode_count > 1) "s" else ""}"
                        else null,
                        selected = isSelected,
                        focusRequester = if (isSelected) seasonItemFocusRequester else null,
                        onClick = {
                            localSeason = season.season_number
                            localEpisode = 1
                            mainViewModel.setVodSelection(m.id, season.season_number, 1)
                            expandedSeason = false
                        }
                    )
                }
            }
        }
    }

    // ── Episode dialog (non-lazy, paged) ──
    if (expandedEpisode && selectedSeasonObj != null) {
        val totalEpisodes = selectedSeasonObj.episode_count
        val pageSize = 50
        val pageCount = (totalEpisodes + pageSize - 1) / pageSize
        var page by remember(selectedSeasonObj.season_number) {
            mutableStateOf(((effectiveEpisode - 1) / pageSize).coerceIn(0, (pageCount - 1).coerceAtLeast(0)))
        }
        val firstEp = page * pageSize + 1
        val lastEp = minOf(totalEpisodes, firstEp + pageSize - 1)
        val listScroll = remember(page) { ScrollState(0) }

        PremiumDialogScaffold(
            title = "Select Episode",
            subtitle = "Season ${selectedSeasonObj.season_number}  ·  $totalEpisodes episodes",
            onDismiss = { expandedEpisode = false },
            scrollContent = false
        ) {
            if (pageCount > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    for (p in 0 until pageCount) {
                        val from = p * pageSize + 1
                        val to = minOf(totalEpisodes, from + pageSize - 1)
                        CategoryChip(
                            label = "$from–$to",
                            selected = p == page,
                            onClick = { page = p }
                        )
                    }
                }
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 300.dp)
                    .verticalScroll(listScroll)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                for (ep in firstEp..lastEp) {
                    val isSelected = effectiveEpisode == ep
                    PremiumOptionRow(
                        title = "Episode $ep",
                        selected = isSelected,
                        focusRequester = if (isSelected) episodeItemFocusRequester else null,
                        onClick = {
                            localEpisode = ep
                            mainViewModel.setVodSelection(
                                m.id,
                                selectedSeasonObj.season_number,
                                ep
                            )
                            expandedEpisode = false
                        }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalComposeUiApi::class)
@Composable
private fun DetailsInfo(
    modifier: Modifier,
    media: TmdbMedia,
    genres: List<TmdbGenre>?,
    tagline: String?,
    runtime: Int?,
    totalSeasons: Int?,
    wide: Boolean,
    isCompact: Boolean,
    validSeasons: List<TmdbSeason>,
    effectiveSeason: Int?,
    effectiveEpisode: Int,
    watchButtonFocusRequester: FocusRequester,
    playButtonModifier: Modifier,
    backButtonFocusRequester: FocusRequester,
    onPlay: () -> Unit,
    onOpenSeason: () -> Unit,
    onOpenEpisode: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val showSelectors = !media.isMovie && validSeasons.isNotEmpty()

    Column(modifier = modifier) {
        Text(
            text = media.displayTitle,
            color = Color.White,
            style = when {
                isCompact -> MaterialTheme.typography.headlineSmall
                wide -> MaterialTheme.typography.headlineLarge
                else -> MaterialTheme.typography.headlineMedium
            },
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.semantics { heading() }
        )

        if (!tagline.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "“$tagline”",
                color = scheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                fontStyle = FontStyle.Italic
            )
        }

        Spacer(Modifier.height(12.dp))

        MetaRow(media = media, runtime = runtime, totalSeasons = totalSeasons)

        if (!genres.isNullOrEmpty()) {
            Spacer(Modifier.height(12.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                genres.forEach { genre ->
                    Text(
                        text = genre.name,
                        color = scheme.onSurface.copy(alpha = 0.88f),
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color.White.copy(alpha = 0.08f))
                            .border(0.5.dp, GraphiteHairline, RoundedCornerShape(50))
                            .padding(horizontal = 11.dp, vertical = 4.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        if (wide) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AppButton(
                    text = "Play",
                    onClick = onPlay,
                    icon = Icons.Default.PlayArrow,
                    focusRequester = watchButtonFocusRequester,
                    modifier = playButtonModifier.focusProperties { up = backButtonFocusRequester }
                )
                if (showSelectors) {
                    SelectField(
                        label = "Season",
                        value = "Season ${effectiveSeason ?: 1}",
                        onClick = onOpenSeason,
                        modifier = Modifier.width(168.dp)
                    )
                    SelectField(
                        label = "Episode",
                        value = "Episode $effectiveEpisode",
                        onClick = onOpenEpisode,
                        modifier = Modifier.width(168.dp)
                    )
                }
            }
        } else {
            AppButton(
                text = "Play",
                onClick = onPlay,
                icon = Icons.Default.PlayArrow,
                focusRequester = watchButtonFocusRequester,
                modifier = playButtonModifier
                    .fillMaxWidth()
                    .focusProperties { up = backButtonFocusRequester }
            )
            if (showSelectors) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SelectField(
                        label = "Season",
                        value = "Season ${effectiveSeason ?: 1}",
                        onClick = onOpenSeason,
                        modifier = Modifier.weight(1f)
                    )
                    SelectField(
                        label = "Episode",
                        value = "Episode $effectiveEpisode",
                        onClick = onOpenEpisode,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (!media.overview.isNullOrEmpty()) {
            Spacer(Modifier.height(22.dp))
            Text(
                text = "Overview",
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = media.overview.orEmpty(),
                color = scheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
                modifier = if (wide) Modifier.padding(end = 32.dp) else Modifier
            )
        }

        Spacer(Modifier.height(48.dp))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MetaRow(media: TmdbMedia, runtime: Int?, totalSeasons: Int?) {
    val scheme = MaterialTheme.colorScheme
    val muted = scheme.onSurfaceVariant
    val rating = media.vote_average?.takeIf { it > 0 }

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (rating != null) {
            Text(
                text = "★ " + String.format(Locale.US, "%.1f", rating),
                color = SemanticRating,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
        }
        if (media.displayDate.length >= 4) {
            Text(
                text = media.displayDate.take(4),
                color = muted,
                style = MaterialTheme.typography.labelLarge
            )
        }
        if (media.isMovie && runtime != null && runtime > 0) {
            Text(
                text = "${runtime / 60}h ${runtime % 60}m",
                color = muted,
                style = MaterialTheme.typography.labelLarge
            )
        } else if (!media.isMovie && totalSeasons != null && totalSeasons > 0) {
            Text(
                text = "$totalSeasons Season${if (totalSeasons > 1) "s" else ""}",
                color = muted,
                style = MaterialTheme.typography.labelLarge
            )
        }
        Text(
            text = if (media.isMovie) "MOVIE" else "SERIES",
            color = Color.White,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clip(MaterialTheme.shapes.extraSmall)
                .background(Color.White.copy(alpha = 0.12f))
                .padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}
