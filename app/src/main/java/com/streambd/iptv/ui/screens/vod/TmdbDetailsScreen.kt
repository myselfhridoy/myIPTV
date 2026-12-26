package com.streambd.iptv.ui.screens.vod

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.runtime.saveable.rememberSaveable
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
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.streambd.iptv.data.models.TmdbGenre
import com.streambd.iptv.data.models.TmdbCastMember
import com.streambd.iptv.data.models.TmdbMedia
import com.streambd.iptv.data.models.TmdbSeason
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.components.AppButton
import com.streambd.iptv.ui.components.CategoryChip
import com.streambd.iptv.ui.components.FocusSurface
import com.streambd.iptv.ui.components.ImageSizeHint
import com.streambd.iptv.ui.components.M3TonalIconButton
import com.streambd.iptv.ui.components.M3TonalLabel
import com.streambd.iptv.ui.components.PremiumDialogScaffold
import com.streambd.iptv.ui.components.PremiumOptionRow
import com.streambd.iptv.ui.components.RemoteImage
import com.streambd.iptv.ui.components.SelectField
import com.streambd.iptv.ui.navigation.Routes
import com.streambd.iptv.ui.theme.PlayerButtonSurface
import com.streambd.iptv.ui.theme.PlayerOnDark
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
    val seasonDetails by tmdbViewModel.selectedSeasonDetails.collectAsState()
    val recommendations by tmdbViewModel.recommendations.collectAsState()
    val credits by tmdbViewModel.selectedCredits.collectAsState()

    val device = LocalDeviceProfile.current
    val isTv = device.isTv
    val isPortrait = !device.isLandscape
    val isCompact = device.screenWidthDp < 600 && !isTv
    val scheme = MaterialTheme.colorScheme

    val backButtonFocusRequester = remember { FocusRequester() }
    val watchButtonFocusRequester = remember { FocusRequester() }

    val mediaId = media?.id
    // A newly selected recommendation must start at the top of its own details page.
    // Reusing one ScrollState across media changes left the previous title's scroll
    // offset in place, making "More Like This" appear above the new title.
    val detailsScrollState = remember(mediaId) { ScrollState(0) }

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

    LaunchedEffect(m.id, m.isMovie) {
        tmdbViewModel.fetchRecommendations(m.id, m.isMovie)
        tmdbViewModel.fetchCredits(m.id, m.isMovie)
    }

    var playHasFocus by remember(mediaId) { mutableStateOf(false) }
    LaunchedEffect(mediaId, m, isTv) {
        if (!isTv) return@LaunchedEffect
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

    LaunchedEffect(m.id, effectiveSeason, validSeasons.isNotEmpty()) {
        if (!m.isMovie && effectiveSeason != null) tmdbViewModel.fetchSeasonDetails(m.id, effectiveSeason)
    }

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

    val bg = scheme.background
    // Keep the portrait artwork cinematic but compact enough to reveal the title and actions without excessive scrolling.
    val backdropAspect = if (isPortrait) 1.22f else 16f / 10f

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
        raw
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bg)
    ) {
        if (isPortrait) {
            val portraitScrim = remember(bg) {
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0f to Color(0x55000000),
                        0.28f to Color.Transparent,
                        0.70f to bg.copy(alpha = 0.65f),
                        1f to bg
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
                        bg.copy(alpha = 0.25f),
                        bg.copy(alpha = 0.66f),
                        bg.copy(alpha = 0.96f),
                        bg
                    )
                )
            }
            val landscapeHScrim = remember(bg) {
                Brush.horizontalGradient(
                    colorStops = arrayOf(
                        0f to bg.copy(alpha = 0.94f),
                        0.55f to bg.copy(alpha = 0.45f),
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
                    .fillMaxHeight(0.82f)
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
                .verticalScroll(detailsScrollState)
                .navigationBarsPadding()
        ) {
            if (isPortrait) {
                Spacer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (isCompact) 168.dp else 205.dp)
                )
                DetailsInfo(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .offset(y = (-18).dp),
                    media = m,
                    posterUrl = m.posterUrlCompact.ifEmpty { m.posterUrl },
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
                Spacer(modifier = Modifier.statusBarsPadding().height(if (isTv) 48.dp else 36.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = if (isTv) 48.dp else 32.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(180.dp)
                            .height(270.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .background(scheme.surfaceContainerHigh)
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
                        posterUrl = m.posterUrlCompact.ifEmpty { m.posterUrl },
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
            // Keep the synopsis as a full-width section below the hero/actions.
            // It should not compete with the poster/title column on portrait screens.
            if (!m.overview.isNullOrBlank()) {
                OverviewSection(
                    overview = m.overview.orEmpty(),
                    isMovie = m.isMovie,
                    isTv = isTv
                )
            }

            val castItems = credits?.cast.orEmpty().filter { it.name.isNotBlank() }.take(12)
            if (castItems.isNotEmpty()) {
                Column(Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 18.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = if (isTv) 48.dp else 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Top Cast",
                            color = scheme.onBackground,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = castItems.size.toString(),
                            color = scheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = if (isTv) 48.dp else 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(castItems, key = { it.id }) { person ->
                            CastMemberCard(person = person, isTv = isTv)
                        }
                    }
                }
            }
            if (!m.isMovie && selectedSeasonObj != null) {
                val episodeItems = seasonDetails?.takeIf { it.season_number == selectedSeasonObj.season_number }?.episodes.orEmpty()
                Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 18.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = if (isTv) 48.dp else 20.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Season " + selectedSeasonObj.season_number,
                            color = scheme.onBackground,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (episodeItems.isEmpty()) "Episodes" else episodeItems.size.toString() + " episodes",
                            color = scheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    if (episodeItems.isEmpty()) {
                        Text("Episode information is not available right now.", color = scheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = if (isTv) 48.dp else 20.dp))
                    } else {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = if (isTv) 48.dp else 20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        episodeItems.forEach { ep ->
                            val isSelectedEpisode = ep.episode_number == effectiveEpisode
                            FocusSurface(
                                onClick = {
                                    localEpisode = ep.episode_number
                                    mainViewModel.setVodSelection(m.id, selectedSeasonObj.season_number, ep.episode_number)
                                },
                                shape = RoundedCornerShape(14.dp),
                                containerColor = if (isSelectedEpisode) scheme.secondaryContainer else scheme.surfaceContainerLow,
                                focusedContainerColor = scheme.surfaceContainerHigh,
                                restingBorderColor = if (isSelectedEpisode) scheme.primary.copy(alpha = 0.75f) else Color.Transparent,
                                focusScale = if (isTv) 1.015f else 1f,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(9.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        Modifier
                                            .width(if (isTv) 150.dp else 112.dp)
                                            .height(if (isTv) 88.dp else 68.dp)
                                            .clip(RoundedCornerShape(9.dp))
                                            .background(scheme.surfaceContainerHighest)
                                    ) {
                                        if (ep.stillUrl.isNotBlank()) {
                                            RemoteImage(
                                                url = ep.stillUrl,
                                                label = ep.name ?: "Episode",
                                                contentScale = ContentScale.Crop,
                                                describe = false,
                                                sizeHint = ImageSizeHint.Backdrop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        Text(
                                            "E${ep.episode_number}",
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.labelSmall,
                                            modifier = Modifier
                                                .align(Alignment.BottomStart)
                                                .padding(6.dp)
                                                .clip(RoundedCornerShape(4.dp))
                                                .background(Color(0xCC000000))
                                                .padding(horizontal = 6.dp, vertical = 3.dp)
                                        )
                                    }
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .padding(start = 12.dp, end = 5.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            ep.name?.takeIf { it.isNotBlank() } ?: ("Episode " + ep.episode_number),
                                            color = scheme.onSurface,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val meta = listOfNotNull(
                                            ep.runtime?.takeIf { it > 0 }?.let { "${it} min" },
                                            ep.air_date?.takeIf { it.length >= 4 }?.take(4)
                                        ).joinToString(" · ")
                                        if (meta.isNotBlank()) {
                                            Text(meta, color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                                        }
                                        if (!ep.overview.isNullOrBlank()) {
                                            Text(
                                                ep.overview,
                                                color = scheme.onSurfaceVariant,
                                                style = MaterialTheme.typography.bodySmall,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    if (isSelectedEpisode) {
                                        Text("✓", color = scheme.primary, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(horizontal = 5.dp))
                    }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (recommendations.isNotEmpty()) {
                Column(Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                    val relatedItems = recommendations.filterNot { it.id == m.id }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = if (isTv) 48.dp else 20.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "More Like This",
                            color = scheme.onBackground,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = relatedItems.size.toString(),
                            color = scheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = if (isTv) 48.dp else 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(relatedItems, key = { it.media_type + "_" + it.id }) { item ->
                            FocusSurface(
                                onClick = {
                                    tmdbViewModel.selectMedia(item)
                                    navController.navigate(Routes.TMDB_DETAILS) { launchSingleTop = true }
                                },
                                shape = RoundedCornerShape(13.dp),
                                containerColor = scheme.surfaceContainerLow,
                                focusedContainerColor = scheme.surfaceContainerHigh,
                                focusScale = if (isTv) 1.04f else 1f,
                                modifier = Modifier.width(if (isTv) 166.dp else 142.dp)
                            ) {
                                Column {
                                    Box(
                                        Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(2f / 3f)
                                            .background(scheme.surfaceContainerHighest)
                                    ) {
                                        RemoteImage(
                                            url = item.posterUrlCompact.ifEmpty { item.posterUrl },
                                            label = item.displayTitle,
                                            contentScale = ContentScale.Crop,
                                            describe = false,
                                            sizeHint = ImageSizeHint.Poster,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        Text(
                                            text = if (item.media_type == "tv") "SERIES" else "MOVIE",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier
                                                .align(Alignment.TopStart)
                                                .padding(7.dp)
                                                .clip(RoundedCornerShape(5.dp))
                                                .background(Color(0xCC000000))
                                                .padding(horizontal = 7.dp, vertical = 4.dp)
                                        )
                                        val rating = item.vote_average?.takeIf { it > 0 }
                                        if (rating != null) {
                                            Text(
                                                "★ " + String.format(Locale.US, "%.1f", rating),
                                                color = Color.White,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier
                                                    .align(Alignment.BottomStart)
                                                    .padding(7.dp)
                                                    .clip(RoundedCornerShape(5.dp))
                                                    .background(Color(0xCC000000))
                                                    .padding(horizontal = 7.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    Column(Modifier.padding(horizontal = 10.dp, vertical = 9.dp)) {
                                        Text(
                                            item.displayTitle,
                                            color = scheme.onSurface,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val year = item.displayDate.takeIf { it.length >= 4 }?.take(4)
                                        if (year != null) {
                                            Text(year, color = scheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
    
        }

        // High-contrast dark tonal back pill over backdrop art
        M3TonalIconButton(
            icon = Icons.AutoMirrored.Filled.ArrowBack,
            contentDescription = "Back",
            onClick = { navController.popBackStack() },
            containerColor = PlayerButtonSurface,
            contentColor = PlayerOnDark,
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(if (isPortrait) 14.dp else 24.dp)
                .focusProperties {
                    down = watchButtonFocusRequester
                    right = watchButtonFocusRequester
                },
            focusRequester = backButtonFocusRequester
        )
    }

    if (expandedSeason && validSeasons.isNotEmpty()) {
        PremiumDialogScaffold(
            title = "Select Season",
            subtitle = "${validSeasons.size} season${if (validSeasons.size > 1) "s" else ""}",
            outlined = false,
            onDismiss = { expandedSeason = false },
            scrollContent = false
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(bottom = 12.dp)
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
            outlined = false,
            onDismiss = { expandedEpisode = false },
            scrollContent = false
        ) {
            if (pageCount > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 8.dp),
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
                    .heightIn(max = 320.dp)
                    .verticalScroll(listScroll)
                    .padding(bottom = 12.dp)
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
    posterUrl: String,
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
        if (!wide) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(if (isCompact) 112.dp else 128.dp)
                        .aspectRatio(2f / 3f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(scheme.surfaceContainerHigh)
                ) {
                    if (posterUrl.isNotBlank()) {
                        RemoteImage(
                            url = posterUrl,
                            label = media.displayTitle,
                            contentScale = ContentScale.Crop,
                            describe = false,
                            sizeHint = ImageSizeHint.Poster,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    TypeBadge(media = media)
                    Text(
                        text = media.displayTitle,
                        color = scheme.onBackground,
                        style = if (isCompact) MaterialTheme.typography.titleLarge else MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.semantics { heading() }
                    )
                    if (!tagline.isNullOrBlank()) {
                        Spacer(Modifier.height(5.dp))
                        Text("“$tagline”", color = scheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall, fontStyle = FontStyle.Italic, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.height(9.dp))
                    MetaRow(media = media, runtime = runtime, totalSeasons = totalSeasons)
                    if (!genres.isNullOrEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            genres.take(4).forEach { genre ->
                                M3TonalLabel(text = genre.name, containerColor = scheme.surfaceContainerHigh, contentColor = scheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        } else {
            TypeBadge(media = media)
            Text(
                text = media.displayTitle,
                color = scheme.onBackground,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() }
            )
            if (!tagline.isNullOrBlank()) {
                Spacer(Modifier.height(5.dp))
                Text("“$tagline”", color = scheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium, fontStyle = FontStyle.Italic)
            }
            Spacer(Modifier.height(12.dp))
            MetaRow(media = media, runtime = runtime, totalSeasons = totalSeasons)
            if (!genres.isNullOrEmpty()) {
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    genres.forEach { genre ->
                        M3TonalLabel(text = genre.name, containerColor = scheme.surfaceContainerHigh, contentColor = scheme.onSurfaceVariant)
                    }
                }
            }
        }

        Spacer(Modifier.height(if (wide) 22.dp else 16.dp))
        AppButton(
            text = "Play Now",
            onClick = onPlay,
            icon = Icons.Default.PlayArrow,
            focusRequester = watchButtonFocusRequester,
            modifier = (if (wide) Modifier else Modifier.fillMaxWidth())
                .then(playButtonModifier)
                .focusProperties { up = backButtonFocusRequester }
        )
        if (showSelectors && !wide) {
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SelectField(label = "Season", value = "Season ${effectiveSeason ?: 1}", onClick = onOpenSeason, modifier = Modifier.weight(1f))
                SelectField(label = "Episode", value = "Episode $effectiveEpisode", onClick = onOpenEpisode, modifier = Modifier.weight(1f))
            }
        } else if (showSelectors) {
            Spacer(Modifier.height(12.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SelectField(label = "Season", value = "Season ${effectiveSeason ?: 1}", onClick = onOpenSeason, modifier = Modifier.width(168.dp))
                SelectField(label = "Episode", value = "Episode $effectiveEpisode", onClick = onOpenEpisode, modifier = Modifier.width(168.dp))
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun OverviewSection(
    overview: String,
    isMovie: Boolean,
    isTv: Boolean
) {
    val scheme = MaterialTheme.colorScheme
    var expanded by rememberSaveable(overview) { mutableStateOf(false) }
    val canExpand = overview.length > 260

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = if (isTv) 48.dp else 20.dp,
                end = if (isTv) 48.dp else 20.dp,
                top = 12.dp,
                bottom = 18.dp
            )
            .clip(RoundedCornerShape(20.dp))
            .background(scheme.surfaceContainerLow)
            .padding(horizontal = 20.dp, vertical = 18.dp)
    ) {
        Text(
            text = if (isMovie) "Overview" else "Series Overview",
            color = scheme.onSurface,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.semantics { heading() }
        )
        Spacer(Modifier.height(10.dp))
        Text(
            text = overview,
            color = scheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyLarge,
            lineHeight = 25.sp,
            maxLines = if (canExpand && !expanded) 4 else Int.MAX_VALUE,
            overflow = TextOverflow.Ellipsis
        )
        if (canExpand) {
            Spacer(Modifier.height(8.dp))
            FocusSurface(
                onClick = { expanded = !expanded },
                modifier = Modifier,
                shape = RoundedCornerShape(8.dp),
                containerColor = Color.Transparent,
                focusedContainerColor = scheme.surfaceContainerHigh,
                focusScale = 1f
            ) {
                Text(
                    text = if (expanded) "Show less" else "Read more",
                    color = scheme.primary,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                )
            }
        }
    }
}

@Composable
private fun TypeBadge(media: TmdbMedia) {
    Box(
        modifier = Modifier.padding(bottom = 8.dp).clip(RoundedCornerShape(6.dp))
            .background(Color(0xFFE50914)).padding(horizontal = 9.dp, vertical = 5.dp)
    ) {
        Text(if (media.isMovie) "FILM" else "SERIES", color = Color.White, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, letterSpacing = 0.8.sp)
    }
}

@Composable
private fun CastMemberCard(person: TmdbCastMember, isTv: Boolean) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.width(if (isTv) 132.dp else 112.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(3f / 4f)
                .clip(RoundedCornerShape(12.dp))
                .background(scheme.surfaceContainerHigh)
        ) {
            if (person.profileUrl.isNotBlank()) {
                RemoteImage(
                    url = person.profileUrl,
                    label = person.name,
                    contentScale = ContentScale.Crop,
                    describe = false,
                    sizeHint = ImageSizeHint.Poster,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = person.name,
            color = scheme.onSurface,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (!person.character.isNullOrBlank()) {
            Text(
                text = person.character,
                color = scheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MetaRow(media: TmdbMedia, runtime: Int?, totalSeasons: Int?) {
    val scheme = MaterialTheme.colorScheme
    val rating = media.vote_average?.takeIf { it > 0 }

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (rating != null) {
            M3TonalLabel(
                text = "★ " + String.format(Locale.US, "%.1f", rating),
                containerColor = scheme.tertiaryContainer,
                contentColor = scheme.onTertiaryContainer
            )
        }
        if (media.displayDate.length >= 4) {
            M3TonalLabel(
                text = media.displayDate.take(4),
                containerColor = scheme.surfaceContainerHigh,
                contentColor = scheme.onSurface
            )
        }
        if (media.isMovie && runtime != null && runtime > 0) {
            M3TonalLabel(
                text = "${runtime / 60}h ${runtime % 60}m",
                containerColor = scheme.surfaceContainerHigh,
                contentColor = scheme.onSurface
            )
        } else if (!media.isMovie && totalSeasons != null && totalSeasons > 0) {
            M3TonalLabel(
                text = "$totalSeasons Season${if (totalSeasons > 1) "s" else ""}",
                containerColor = scheme.surfaceContainerHigh,
                contentColor = scheme.onSurface
            )
        }
        M3TonalLabel(
            text = if (media.isMovie) "MOVIE" else "SERIES",
            containerColor = scheme.primaryContainer,
            contentColor = scheme.onPrimaryContainer
        )
    }
}
