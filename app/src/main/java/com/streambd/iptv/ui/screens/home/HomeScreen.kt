package com.streambd.iptv.ui.screens.home

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.streambd.iptv.data.models.Channel
import com.streambd.iptv.data.models.LiveCategory
import com.streambd.iptv.data.models.SportzfyEvent
import com.streambd.iptv.data.models.TmdbMedia
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.components.FocusSurface
import com.streambd.iptv.ui.components.GlassPill
import com.streambd.iptv.ui.components.GlassSurface
import com.streambd.iptv.ui.components.ImageSizeHint
import com.streambd.iptv.ui.components.RemoteImage
import com.streambd.iptv.ui.components.glass
import com.streambd.iptv.ui.theme.AppTheme
import com.streambd.iptv.ui.theme.CinemaBlack
import com.streambd.iptv.ui.theme.CinemaGold
import com.streambd.iptv.ui.theme.CinemaHeroFadeBrush
import com.streambd.iptv.ui.theme.CinemaRed
import com.streambd.iptv.ui.theme.GlassFillStrong
import com.streambd.iptv.ui.theme.GlassTextSecondary
import com.streambd.iptv.ui.viewmodels.LiveEventsViewModel
import com.streambd.iptv.ui.viewmodels.MainViewModel
import com.streambd.iptv.ui.viewmodels.TmdbViewModel

/**
 * Cinema + Glass home (2026 redesign, step 1).
 *
 * Netflix/Hotstar/Disney language — full-bleed hero billboard, poster
 * rails, Top 10 numbers, live rail — with iOS glass surfaces for the
 * chrome (top bar, actions, event cards, channel tiles).
 */
@Composable
fun HomeScreen(
    mainViewModel: MainViewModel,
    tmdbViewModel: TmdbViewModel,
    eventsViewModel: LiveEventsViewModel,
    onOpenMedia: (TmdbMedia) -> Unit,
    onOpenChannel: (Channel, List<Channel>) -> Unit,
    onOpenCategory: (LiveCategory) -> Unit,
    onOpenEvents: () -> Unit,
    onOpenMovies: () -> Unit,
    onOpenLiveTv: () -> Unit
) {
    val trending by tmdbViewModel.trendingMovies.collectAsStateWithLifecycle()
    val trendingTv by tmdbViewModel.trendingTv.collectAsStateWithLifecycle()
    val categories by mainViewModel.liveCategories.collectAsStateWithLifecycle()
    val categoryChannels by mainViewModel.categoryChannels.collectAsStateWithLifecycle()
    val events by eventsViewModel.events.collectAsStateWithLifecycle()
    val d = AppTheme.dimens
    val isTv = LocalDeviceProfile.current.isTv

    // Cinematic home: hide the phone status bar so the billboard is
    // truly full-bleed. Swipe from the top brings it back transiently.
    val view = LocalView.current
    DisposableEffect(view) {
        val window = (view.context as? Activity)?.window
        val controller = window?.let { WindowCompat.getInsetsController(it, view) }
        controller?.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller?.hide(WindowInsetsCompat.Type.statusBars())
        onDispose { controller?.show(WindowInsetsCompat.Type.statusBars()) }
    }

    val heroItems = remember(trending) {
        trending.filter { !it.backdrop_path.isNullOrBlank() }.take(5)
            .ifEmpty { trending.take(1) }
    }
    // Home shows a Live Channels rail, but channels load per category on
    // demand — fetch the first few sources so the rail is not empty.
    LaunchedEffect(categories) {
        categories.take(3).forEach { cat ->
            if (categoryChannels[cat.name].isNullOrEmpty()) {
                mainViewModel.fetchChannelsForCategory(cat.name, cat.url)
            }
        }
    }

    val liveChannels = remember(categories, categoryChannels) {
        val seen = HashSet<String>()
        buildList {
            categories.forEach { cat ->
                categoryChannels[cat.name].orEmpty().forEach { ch ->
                    if (seen.add("${ch.name.lowercase()}|${ch.url}")) add(ch)
                }
            }
        }.take(24)
    }
    val liveNow = remember(events) {
        events.sortedByDescending { it.is_live ?: 0 }.take(8)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(CinemaBlack)
    ) {
        // Aurora glows behind the glass, painted as radial gradients.
        Box(
            Modifier
                .size(420.dp)
                .align(Alignment.TopStart)
                .background(
                    Brush.radialGradient(
                        listOf(Color(0x553A5BFE), Color.Transparent)
                    )
                )
        )
        Box(
            Modifier
                .size(380.dp)
                .align(Alignment.CenterEnd)
                .background(
                    Brush.radialGradient(
                        listOf(Color(0x33E50914), Color.Transparent)
                    )
                )
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = d.bottomBarClearance)
        ) {
            item(key = "hero") {
                HeroBillboard(
                    items = heroItems,
                    isTv = isTv,
                    onPlay = onOpenMedia,
                    onOpenMovies = onOpenMovies,
                    onOpenLiveTv = onOpenLiveTv,
                    onOpenEvents = onOpenEvents
                )
            }

            if (liveNow.isNotEmpty()) {
                item(key = "events_header") {
                    SectionHeader(
                        title = "Live & Upcoming",
                        liveDot = true,
                        actionLabel = "See all",
                        onAction = onOpenEvents
                    )
                }
                item(key = "events_rail") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        itemsIndexed(liveNow, key = { _, e -> e.id ?: "${e.team_a_name}-${e.team_b_name}" }) { index, event ->
                            Box(Modifier.staggerIn(index)) {
                                EventGlassCard(event = event, onClick = onOpenEvents)
                            }
                        }
                    }
                }
            }

            if (trending.isNotEmpty()) {
                item(key = "trending_header") {
                    SectionHeader("Trending Now", actionLabel = "See all", onAction = onOpenMovies)
                }
                item(key = "trending_rail") {
                    PosterRail(items = trending.take(15), onClick = onOpenMedia)
                }
            }

            if (trendingTv.isNotEmpty()) {
                item(key = "top10_header") {
                    SectionHeader("Top 10 in Bangladesh Today")
                }
                item(key = "top10_rail") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(trendingTv.take(10), key = { _, m -> m.id }) { index, media ->
                            Top10Card(rank = index + 1, media = media, onClick = { onOpenMedia(media) })
                        }
                    }
                }
            }

            if (liveChannels.isNotEmpty()) {
                item(key = "channels_header") {
                    SectionHeader(
                        title = "Live Channels",
                        liveDot = true,
                        actionLabel = "See all",
                        onAction = onOpenLiveTv
                    )
                }
                item(key = "channels_rail") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        itemsIndexed(liveChannels, key = { _, c -> "${c.name}|${c.url}" }) { index, channel ->
                            Box(Modifier.staggerIn(index)) {
                            ChannelGlassTile(
                                channel = channel,
                                onClick = { onOpenChannel(channel, liveChannels) }
                            )
                            }
                        }
                    }
                }
            }

            if (categories.isNotEmpty()) {
                item(key = "categories_header") {
                    SectionHeader("Live TV Providers", actionLabel = "See all", onAction = onOpenLiveTv)
                }
                item(key = "categories_rail") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        itemsIndexed(categories.take(15), key = { _, c -> c.name }) { index, category ->
                            Box(Modifier.staggerIn(index)) {
                                CategoryGlassTile(
                                    category = category,
                                    onClick = { onOpenCategory(category) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeroBillboard(
    items: List<TmdbMedia>,
    isTv: Boolean,
    onPlay: (TmdbMedia) -> Unit,
    onOpenMovies: () -> Unit,
    onOpenLiveTv: () -> Unit,
    onOpenEvents: () -> Unit
) {
    val reduceMotion = LocalDeviceProfile.current.reduceMotion
    var heroIndex by rememberSaveable { mutableStateOf(0) }
    val media = items.getOrNull(heroIndex % items.size.coerceAtLeast(1))
    var inMyList by rememberSaveable(media?.id) { mutableStateOf(false) }

    // Netflix billboard rotation: crossfade to the next title every 8s.
    LaunchedEffect(items.size, reduceMotion) {
        if (items.size < 2 || reduceMotion) return@LaunchedEffect
        while (true) {
            delay(8_000)
            heroIndex = (heroIndex + 1) % items.size
        }
    }

    // Slow Ken Burns zoom on the backdrop, like a muted trailer still.
    val kenBurns = if (reduceMotion) {
        1f
    } else {
        val transition = rememberInfiniteTransition(label = "kenBurns")
        val scale by transition.animateFloat(
            initialValue = 1f,
            targetValue = 1.09f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 14_000, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "kenBurnsScale"
        )
        scale
    }

    // Title block rises in whenever the billboard title changes.
    var titleShown by remember(media?.id) { mutableStateOf(false) }
    LaunchedEffect(media?.id) { titleShown = true }
    val titleProgress by animateFloatAsState(
        targetValue = if (titleShown) 1f else 0f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "heroTitle"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (isTv) 430.dp else 540.dp)
    ) {
        Crossfade(
            targetState = media,
            animationSpec = tween(durationMillis = 900),
            label = "heroCrossfade",
            modifier = Modifier.fillMaxSize()
        ) { current ->
            if (current != null) {
                RemoteImage(
                    url = current.backdropUrl.ifBlank { current.posterUrl },
                    label = current.displayTitle,
                    contentScale = ContentScale.Crop,
                    describe = false,
                    sizeHint = ImageSizeHint.Backdrop,
                    allowRgb565 = true,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = kenBurns
                            scaleY = kenBurns
                        }
                )
            }
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(CinemaHeroFadeBrush)
        )

        // Top bar: brand + text tabs, floating on the billboard.
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(Modifier.weight(1f))
            HeroTab("Movies", onOpenMovies)
            HeroTab("Live TV", onOpenLiveTv)
            HeroTab("Sports", onOpenEvents)
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp)
                .alpha(titleProgress)
                .graphicsLayer { translationY = (1f - titleProgress) * 36f },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (media != null) {
                Text(
                    text = media.displayTitle.uppercase(),
                    color = Color.White,
                    fontSize = if (isTv) 40.sp else 34.sp,
                    lineHeight = 38.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(8.dp))
                val year = media.displayDate.take(4)
                val rating = media.vote_average?.let { "Rating %.1f".format(it) }
                Text(
                    text = listOfNotNull(
                        if (media.isMovie) "Movie" else "TV Show",
                        year.ifBlank { null },
                        rating
                    ).joinToString("  ·  "),
                    color = GlassTextSecondary,
                    fontSize = 14.sp
                )
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    // Netflix white Play button.
                    FocusSurface(
                        onClick = { media?.let(onPlay) },
                        shape = RoundedCornerShape(8.dp),
                        containerColor = Color.White,
                        focusedContainerColor = Color.White,
                        ringColor = CinemaRed,
                        modifier = Modifier
                            .width(140.dp)
                            .height(46.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                Icons.Filled.PlayArrow,
                                contentDescription = null,
                                tint = Color.Black,
                                modifier = Modifier.size(26.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "Play",
                                color = Color.Black,
                                fontSize = 17.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    // Glass My List button.
                    FocusSurface(
                        onClick = { inMyList = !inMyList },
                        shape = RoundedCornerShape(8.dp),
                        containerColor = Color.Transparent,
                        focusedContainerColor = GlassFillStrong,
                        restingBorderColor = Color(0x66FFFFFF),
                        ringColor = Color.White,
                        modifier = Modifier
                            .width(140.dp)
                            .height(46.dp)
                            .glass(RoundedCornerShape(8.dp), fill = GlassFillStrong)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                if (inMyList) Icons.Filled.Check else Icons.Filled.Add,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                "My List",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
                if (items.size > 1) {
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items.forEachIndexed { index, _ ->
                            val active = index == (heroIndex % items.size)
                            Box(
                                Modifier
                                    .size(width = if (active) 22.dp else 7.dp, height = 4.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(
                                        if (active) CinemaRed else Color(0x66FFFFFF)
                                    )
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = "STREAMBD",
                    color = Color.White,
                    fontSize = 36.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Live TV · Movies · Sports",
                    color = GlassTextSecondary,
                    fontSize = 15.sp
                )
            }
        }
    }
}

@Composable
private fun HeroTab(label: String, onClick: () -> Unit) {
    Text(
        text = label,
        color = Color.White,
        fontSize = 15.sp,
        fontWeight = FontWeight.Medium,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    )
}

/**
 * Netflix-style staggered entrance: each rail item fades and rises
 * a beat after the previous one. Skipped on low-end devices.
 */
@Composable
private fun Modifier.staggerIn(index: Int): Modifier {
    if (LocalDeviceProfile.current.reduceMotion) return this
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(60L * index.coerceAtMost(8))
        shown = true
    }
    val progress by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(durationMillis = 480, easing = FastOutSlowInEasing),
        label = "staggerIn"
    )
    return this
        .alpha(progress)
        .graphicsLayer { translationY = (1f - progress) * 42f }
}

@Composable
private fun SectionHeader(
    title: String,
    liveDot: Boolean = false,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (liveDot) {
            Box(
                Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(CinemaRed)
            )
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = title,
            color = Color.White,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f)
        )
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                color = GlassTextSecondary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun PosterRail(items: List<TmdbMedia>, onClick: (TmdbMedia) -> Unit) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        itemsIndexed(items, key = { _, m -> m.id }) { index, media ->
            Column(modifier = Modifier.width(118.dp).staggerIn(index)) {
                FocusSurface(
                    onClick = { onClick(media) },
                    shape = RoundedCornerShape(12.dp),
                    containerColor = Color(0xFF1A1A22),
                    focusedContainerColor = Color(0xFF23232E),
                    restingBorderColor = Color(0x2EFFFFFF),
                    ringColor = Color.White,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(172.dp)
                ) {
                    RemoteImage(
                        url = media.posterUrlCompact.ifBlank { media.posterUrl },
                        label = media.displayTitle,
                        contentScale = ContentScale.Crop,
                        describe = false,
                        sizeHint = ImageSizeHint.Poster,
                        allowRgb565 = true,
                        modifier = Modifier.fillMaxSize()
                    )
                    val rating = media.vote_average
                    if (rating != null && rating > 0) {
                        GlassPill(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp),
                            radius = 8.dp,
                            fill = Color(0x99141004)
                        ) {
                            Text(
                                text = "%.1f".format(rating),
                                color = CinemaGold,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = media.displayTitle,
                    color = Color(0xFFE8EAF0),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun Top10Card(rank: Int, media: TmdbMedia, onClick: () -> Unit) {
    // Netflix Top 10: a huge outlined rank number with the poster
    // overlapping its right edge, both the same height.
    Box(
        modifier = Modifier
            .width(186.dp)
            .height(182.dp)
            .staggerIn(rank - 1)
    ) {
        Text(
            text = rank.toString(),
            color = Color(0xFF9A9AA8),
            fontSize = if (rank >= 10) 138.sp else 182.sp,
            lineHeight = 182.sp,
            fontWeight = FontWeight.ExtraBold,
            style = TextStyle(drawStyle = Stroke(width = 7f)),
            modifier = Modifier.align(Alignment.BottomStart)
        )
        FocusSurface(
            onClick = onClick,
            shape = RoundedCornerShape(10.dp),
            containerColor = Color(0xFF1A1A22),
            focusedContainerColor = Color(0xFF23232E),
            restingBorderColor = Color(0x2EFFFFFF),
            ringColor = Color.White,
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .width(112.dp)
                .height(178.dp)
        ) {
            RemoteImage(
                url = media.posterUrlCompact.ifBlank { media.posterUrl },
                label = media.displayTitle,
                contentScale = ContentScale.Crop,
                describe = false,
                sizeHint = ImageSizeHint.Poster,
                allowRgb565 = true,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun EventGlassCard(event: SportzfyEvent, onClick: () -> Unit) {
    val isLive = (event.is_live ?: 0) == 1
    FocusSurface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        containerColor = Color.Transparent,
        focusedContainerColor = GlassFillStrong,
        restingBorderColor = Color(0x3DFFFFFF),
        ringColor = Color.White,
        modifier = Modifier
            .width(216.dp)
            .glass(RoundedCornerShape(20.dp))
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isLive) {
                    GlassPill(radius = 999.dp, fill = CinemaRed.copy(alpha = 0.9f)) {
                        Text(
                            "LIVE",
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = listOfNotNull(event.sport, event.league)
                        .joinToString(" · ")
                        .ifBlank { "Match" },
                    color = GlassTextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TeamFlag(url = event.team_a_logo, name = event.team_a_name ?: "Team A")
                Text(
                    "VS",
                    color = GlassTextSecondary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                TeamFlag(url = event.team_b_logo, name = event.team_b_name ?: "Team B")
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = event.team_a_name ?: "",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = event.team_b_name ?: "",
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun TeamFlag(url: String?, name: String) {
    Box(
        modifier = Modifier
            .size(width = 58.dp, height = 40.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xFF1E1E28))
            .border(1.dp, Color(0x2EFFFFFF), RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center
    ) {
        RemoteImage(
            url = url,
            label = name,
            contentScale = ContentScale.Fit,
            describe = false,
            sizeHint = ImageSizeHint.Icon,
            modifier = Modifier
                .fillMaxSize()
                .padding(4.dp)
        )
    }
}

@Composable
private fun ChannelGlassTile(channel: Channel, onClick: () -> Unit) {
    Column(
        modifier = Modifier.width(104.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        FocusSurface(
            onClick = onClick,
            shape = RoundedCornerShape(18.dp),
            containerColor = Color.Transparent,
            focusedContainerColor = GlassFillStrong,
            restingBorderColor = Color(0x3DFFFFFF),
            ringColor = Color.White,
            modifier = Modifier
                .fillMaxWidth()
                .height(78.dp)
                .glass(RoundedCornerShape(18.dp))
        ) {
            // White logo plate inside the glass tile: logos stay readable,
            // and Fit (not Crop) means wide logos are never cut off.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                RemoteImage(
                    url = channel.logo.ifBlank { null },
                    label = channel.name,
                    contentScale = ContentScale.Fit,
                    describe = false,
                    sizeHint = ImageSizeHint.Logo,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(6.dp)
                )
            }
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(CinemaRed)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = channel.name,
            color = Color(0xFFE8EAF0),
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun CategoryGlassTile(category: LiveCategory, onClick: () -> Unit) {
    Column(
        modifier = Modifier.width(148.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Disney+ brand tile: the provider logo fills the whole tile.
        // No white plate — logos carry their own background, and
        // transparent ones sit straight on the glass.
        FocusSurface(
            onClick = onClick,
            shape = RoundedCornerShape(16.dp),
            containerColor = Color(0xFF14141B),
            focusedContainerColor = Color(0xFF1E1E28),
            restingBorderColor = Color(0x3DFFFFFF),
            ringColor = Color.White,
            modifier = Modifier
                .fillMaxWidth()
                .height(88.dp)
        ) {
            RemoteImage(
                url = category.logo.ifBlank { null },
                label = category.name,
                contentScale = ContentScale.Fit,
                describe = false,
                sizeHint = ImageSizeHint.Logo,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp)
            )
            // Glass sheen over the brand art.
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0x26FFFFFF), Color.Transparent, Color(0x33000000))
                        )
                    )
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = category.name,
            color = Color(0xFFE8EAF0),
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
