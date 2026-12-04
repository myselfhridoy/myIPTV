package com.streambd.iptv.ui.screens.providers

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import com.streambd.iptv.data.catalog.CatalogManager.CatalogRow
import com.streambd.iptv.data.catalog.ProviderCatalogManager
import com.streambd.iptv.data.catalog.ProviderCatalogManager.ProviderDef
import com.streambd.iptv.data.models.TmdbMedia
import com.streambd.iptv.ui.components.AppTopBar
import com.streambd.iptv.ui.components.EmptyState
import com.streambd.iptv.ui.components.PosterCard
import com.streambd.iptv.ui.components.SectionHeader
import com.streambd.iptv.ui.navigation.Routes
import com.streambd.iptv.ui.theme.PlayzAppGlassBrush
import com.streambd.iptv.ui.theme.PlayzPrimary
import com.streambd.iptv.ui.theme.PlayzTextPrimary
import com.streambd.iptv.ui.theme.PlayzTextSecondary
import com.streambd.iptv.ui.viewmodels.TmdbViewModel
import java.util.Locale

// ─────────────────────────── Hub (Movies screen top section) ───────────────────────────

/**
 * "Unlimited Entertainment" provider hub: a horizontal row of circular
 * provider badges, each with an "Exclusive" (or "Soon") pill on top —
 * modelled after the reference OTT-aggregator screens.
 *
 * Tapping a live provider opens [ProviderCatalogScreen]; "coming soon"
 * providers show a toast instead of navigating.
 */
@Composable
fun ProviderHubSection(
    onProviderClick: (ProviderDef) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = "Unlimited Entertainment",
            color = PlayzTextPrimary,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 12.dp)
        )

        LazyRow(
            contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(13.dp)
        ) {
            items(ProviderCatalogManager.PROVIDERS, key = { it.id }) { provider ->
                ProviderTile(
                    provider = provider,
                    onClick = {
                        if (provider.comingSoon) {
                            Toast.makeText(
                                context,
                                "${provider.name} — coming soon",
                                Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            onProviderClick(provider)
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun ProviderTile(
    provider: ProviderDef,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(88.dp)
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.TopCenter) {
            // Circular brand badge
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            listOf(Color(provider.gradStart), Color(provider.gradEnd))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = provider.badgeText,
                    color = Color.White,
                    fontSize = badgeFontSize(provider.badgeText),
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 7.dp)
                )
            }

            // Exclusive / Soon pill overlapping the top of the badge
            val pillText = if (provider.comingSoon) "Soon" else "Exclusive"
            val pillBg = if (provider.comingSoon) Color(0xFF9AA4B2) else Color(0xFF3BE0F2)
            Box(
                modifier = Modifier
                    .offset(y = (-9).dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(pillBg)
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text(
                    text = pillText,
                    color = Color(0xFF0B1220),
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Spacer(Modifier.height(7.dp))

        Text(
            text = provider.name,
            color = PlayzTextSecondary,
            fontSize = 11.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(86.dp)
        )
    }
}

private fun badgeFontSize(text: String): androidx.compose.ui.unit.TextUnit {
    val len = text.length
    val sp = when {
        len <= 1 -> 26
        len <= 2 -> 21
        len <= 4 -> 15
        len <= 7 -> 11
        len <= 9 -> 9
        else -> 8
    }
    return sp.sp
}

// ─────────────────────────── Provider catalog screen ───────────────────────────

/**
 * Per-provider catalog: shelf rows of that provider's Movies and Series
 * (metadata sourced from JustWatch; posters from the JustWatch CDN).
 *
 * Tapping an item follows the exact same path as every other row in the app:
 * `selectMedia → Routes.TMDB_DETAILS` → season/episode selector for series →
 * addon source selection → playback. No provider stream URLs are involved.
 */
@Composable
fun ProviderCatalogScreen(
    viewModel: TmdbViewModel,
    navController: NavController
) {
    val context = LocalContext.current
    val provider = viewModel.selectedProvider.collectAsState().value
    val rows by viewModel.providerRows.collectAsState()
    val loading by viewModel.providerLoading.collectAsState()

    if (provider == null) {
        LaunchedEffect(Unit) { navController.popBackStack() }
        return
    }
    val p = provider

    LaunchedEffect(p.id) {
        viewModel.loadProviderCatalog(context)
    }

    val handleItemClick: (TmdbMedia) -> Unit = { media ->
        viewModel.selectMedia(media)
        navController.navigate(Routes.TMDB_DETAILS) { launchSingleTop = true }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PlayzAppGlassBrush)
    ) {
        AppTopBar(title = p.name, onBack = { navController.popBackStack() })

        when {
            loading && rows.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = PlayzPrimary)
                }
            }

            rows.isEmpty() -> {
                EmptyState(
                    title = "${p.name} catalog unavailable",
                    message = "Could not load ${p.name} right now. Check your connection and try again.",
                    actionLabel = "Retry",
                    onAction = { viewModel.loadProviderCatalog(context) }
                )
            }

            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 6.dp, bottom = 24.dp)
                ) {
                    rows.forEach { row ->
                        item(key = row.key) {
                            ProviderShelf(row = row, onClick = handleItemClick)
                            Spacer(Modifier.height(12.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProviderShelf(
    row: CatalogRow,
    onClick: (TmdbMedia) -> Unit
) {
    Column {
        SectionHeader(title = row.title)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(row.items, key = { media -> "${media.media_type}_${media.id}" }) { media ->
                PosterCard(
                    title = media.displayTitle,
                    imageUrl = media.posterUrlCompact.ifEmpty { media.posterUrl },
                    rating = media.vote_average?.takeIf { it > 0 }
                        ?.let { String.format(Locale.US, "%.1f", it) },
                    modifier = Modifier.width(128.dp),
                    onClick = { onClick(media) }
                )
            }
        }
    }
}