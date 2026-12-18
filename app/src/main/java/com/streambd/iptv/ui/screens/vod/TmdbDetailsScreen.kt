package com.streambd.iptv.ui.screens.vod

import androidx.compose.foundation.clickable
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.Icon
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.lazy.items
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import com.streambd.iptv.ui.components.CategoryChip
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
    val media by tmdbViewModel.selectedMedia.collectAsStateWithLifecycle()
    val tvDetails by tmdbViewModel.selectedTvDetails.collectAsStateWithLifecycle()
    val movieDetails by tmdbViewModel.selectedMovieDetails.collectAsStateWithLifecycle()
    val trendingMovies by tmdbViewModel.trendingMovies.collectAsStateWithLifecycle()
    val trendingTv by tmdbViewModel.trendingTv.collectAsStateWithLifecycle()

    val device = LocalDeviceProfile.current
    val isTv = device.isTv
    val isPortrait = !device.isLandscape
    val isCompact = device.screenWidthDp < 600 && !isTv
    val scheme = MaterialTheme.colorScheme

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
    val certification = if (m.isMovie) currentMovieDetails?.certification
        else currentTvDetails?.certification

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
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
        ) {
            if (isPortrait) {
                Spacer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(backdropAspect * 1.18f)
                )
                DetailsInfo(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    media = m,
                    genres = genres,
                    tagline = tagline,
                    runtime = runtime,
                    totalSeasons = totalSeasons,
                    certification = certification,
                    wide = false,
                    showPoster = true,
                    isCompact = isCompact,
                    validSeasons = validSeasons,
                    effectiveSeason = effectiveSeason,
                    effectiveEpisode = effectiveEpisode,
                    watchButtonFocusRequester = watchButtonFocusRequester,
                    playButtonModifier = playButtonModifier,
                    backButtonFocusRequester = backButtonFocusRequester,
                    onPlay = onPlay,
                    onOpenSeason = { expandedSeason = true },
                    onOpenEpisode = { expandedEpisode = true },
                    moreLike = (if (m.isMovie) trendingMovies else trendingTv)
                        .filter { it.id != m.id }.take(12),
                    onMoreLikeClick = { tmdbViewModel.selectMedia(it) }
                )
            } else {
                Spacer(modifier = Modifier.statusBarsPadding().height(if (isTv) 78.dp else 68.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = if (isTv) 48.dp else 32.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(180.dp)
                            .height(270.dp)
                            .clip(RoundedCornerShape(4.dp))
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
                        genres = genres,
                        tagline = tagline,
                        runtime = runtime,
                        totalSeasons = totalSeasons,
                        certification = certification,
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
                        onOpenEpisode = { expandedEpisode = true },
                        moreLike = (if (m.isMovie) trendingMovies else trendingTv)
                            .filter { it.id != m.id }.take(12),
                        onMoreLikeClick = { tmdbViewModel.selectMedia(it) }
                    )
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
    genres: List<TmdbGenre>?,
    tagline: String?,
    runtime: Int?,
    totalSeasons: Int?,
    certification: String? = null,
    wide: Boolean,
    showPoster: Boolean = false,
    isCompact: Boolean,
    validSeasons: List<TmdbSeason>,
    effectiveSeason: Int?,
    effectiveEpisode: Int,
    watchButtonFocusRequester: FocusRequester,
    playButtonModifier: Modifier,
    backButtonFocusRequester: FocusRequester,
    onPlay: () -> Unit,
    onOpenSeason: () -> Unit,
    onOpenEpisode: () -> Unit,
    moreLike: List<TmdbMedia> = emptyList(),
    onMoreLikeClick: (TmdbMedia) -> Unit = {}
) {
    val scheme = MaterialTheme.colorScheme
    val showSelectors = !media.isMovie && validSeasons.isNotEmpty()

    Column(modifier = modifier) {
        if (showPoster) {
            Row(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .width(88.dp)
                        .height(132.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(scheme.surfaceContainerHigh)
                ) {
                    RemoteImage(
                        url = media.posterUrlCompact.ifEmpty { media.posterUrl },
                        label = media.displayTitle,
                        contentScale = ContentScale.Crop,
                        describe = false,
                        sizeHint = ImageSizeHint.Poster,
                        allowRgb565 = true,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Spacer(modifier = Modifier.width(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = media.displayTitle,
            color = scheme.onBackground,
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

        MetaRow(media = media, runtime = runtime, totalSeasons = totalSeasons, certification = certification)

        if (!genres.isNullOrEmpty()) {
            Spacer(Modifier.height(12.dp))
            // Plain genre line, Netflix style — no chips.
            Text(
                text = genres.joinToString("  •  ") { it.name },
                color = scheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )
        }
                }
            }
        } else {
            Text(
                text = media.displayTitle,
                color = scheme.onBackground,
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

            MetaRow(media = media, runtime = runtime, totalSeasons = totalSeasons, certification = certification)

            if (!genres.isNullOrEmpty()) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = genres.joinToString("  •  ") { it.name },
                    color = scheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        Spacer(Modifier.height(24.dp))

        if (wide) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AppButton(
                    text = "Play Now",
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
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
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

        // My List / Rate / Share right under Play, Netflix-style.
        Spacer(Modifier.height(20.dp))
        DetailsActionRow(media = media)

        if (!media.overview.isNullOrEmpty()) {
            Spacer(Modifier.height(24.dp))
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "Overview",
                    color = scheme.onSurface,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.semantics { heading() }
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = media.overview.orEmpty(),
                    color = scheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        if (moreLike.isNotEmpty()) {
            Spacer(Modifier.height(28.dp))
            Text(
                text = "More Like This",
                color = scheme.onSurface,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(12.dp))
            androidx.compose.foundation.lazy.LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(moreLike.size) { index ->
                    val item = moreLike[index]
                    Column(
                        modifier = Modifier
                            .width(88.dp)
                            .clickable { onMoreLikeClick(item) }
                    ) {
                        Box(
                            modifier = Modifier
                                .width(88.dp)
                                .height(132.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(scheme.surfaceContainerHigh)
                        ) {
                            RemoteImage(
                                url = item.posterUrlCompact.ifEmpty { item.posterUrl },
                                label = item.displayTitle,
                                contentScale = ContentScale.Crop,
                                describe = false,
                                sizeHint = ImageSizeHint.Poster,
                                allowRgb565 = true,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = item.displayTitle,
                            color = scheme.onSurfaceVariant,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(48.dp))
    }
}

@Composable
private fun DetailsActionRow(media: TmdbMedia) {
    val context = LocalContext.current
    var inMyList by remember(media.id) { mutableStateOf(false) }
    var rated by remember(media.id) { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(modifier = Modifier.fillMaxWidth()) {
            DetailsAction(
                icon = if (inMyList) Icons.Default.Check else Icons.Default.Add,
                label = "My List",
                active = inMyList,
                modifier = Modifier.weight(1f),
                onClick = { inMyList = !inMyList }
            )
            DetailsAction(
                icon = Icons.Default.ThumbUp,
                label = "Rate",
                active = rated,
                modifier = Modifier.weight(1f),
                onClick = { rated = !rated }
            )
            DetailsAction(
                icon = Icons.Default.Share,
                label = "Share",
                active = false,
                modifier = Modifier.weight(1f),
                onClick = {
                    val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(
                            android.content.Intent.EXTRA_TEXT,
                            "${media.displayTitle} (${media.displayDate.take(4)}) — StreamBD IPTV"
                        )
                    }
                    runCatching {
                        context.startActivity(
                            android.content.Intent.createChooser(send, "Share")
                        )
                    }
                }
            )
        }
    }
}

@Composable
private fun DetailsAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Column(
        modifier = modifier
            .clickable { onClick() }
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) Color(0xFFE50914) else Color.White,
            modifier = Modifier.height(24.dp)
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            color = if (active) Color.White else Color(0xFFB3B3B3),
            fontSize = 11.sp
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MetaRow(media: TmdbMedia, runtime: Int?, totalSeasons: Int?, certification: String? = null) {
    val scheme = MaterialTheme.colorScheme
    val rating = media.vote_average?.takeIf { it > 0 }

    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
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
        if (!certification.isNullOrBlank()) {
            // Netflix-style boxed age rating, e.g. PG-13 / TV-MA / 18
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.Transparent)
                    .border(1.dp, Color(0xFF8C8C8C), RoundedCornerShape(4.dp))
                    .padding(horizontal = 6.dp, vertical = 3.dp)
            ) {
                Text(
                    text = certification,
                    color = Color(0xFFD8D8DE),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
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
