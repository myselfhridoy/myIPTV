package com.streambd.iptv.ui.screens.main

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.streambd.iptv.R
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.components.FocusSurface
import com.streambd.iptv.ui.navigation.AppMenuItem
import com.streambd.iptv.ui.navigation.MainTab

private val RailCollapsedWidth = 76.dp
private val RailExpandedWidth = 236.dp

/**
 * Material 3 Expressive Collapsible Navigation Rail for Android TV.
 * Zero glass borders — clean tonal `surfaceContainerLow` rail that expands
 * over content on focus without triggering content relayout.
 */
@Composable
fun TvShell(
    selectedTab: MainTab,
    onTabSelected: (MainTab) -> Unit,
    onBackToStart: () -> Unit,
    menuItems: List<AppMenuItem>,
    labelOf: (AppMenuItem) -> String,
    onMenuItem: (AppMenuItem) -> Unit,
    onExitRequested: () -> Unit,
    content: @Composable () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val reduceMotion = LocalDeviceProfile.current.reduceMotion

    var railFocused by remember { mutableStateOf(false) }
    val tabRequesters = remember { MainTab.entries.associateWith { FocusRequester() } }
    val contentFocusRequester = remember { FocusRequester() }

    val railWidth by animateDpAsState(
        targetValue = if (railFocused) RailExpandedWidth else RailCollapsedWidth,
        animationSpec = if (reduceMotion) snap()
        else tween(durationMillis = 150, easing = FastOutSlowInEasing),
        label = "tvRailWidth"
    )

    BackHandler {
        when {
            railFocused -> {
                if (selectedTab != MainTab.Events) {
                    onBackToStart()
                } else {
                    onExitRequested()
                }
            }
            else -> {
                runCatching { tabRequesters[selectedTab]?.requestFocus() }
            }
        }
    }

    LaunchedEffect(Unit) {
        runCatching { contentFocusRequester.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = RailCollapsedWidth)
                .focusRequester(contentFocusRequester)
        ) {
            content()
        }

        if (railFocused) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.48f))
                    .zIndex(1f)
            )
        }

        val railShape = RoundedCornerShape(topEnd = 24.dp, bottomEnd = 24.dp)
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width(railWidth)
                .fillMaxHeight()
                .zIndex(2f)
                .clip(railShape)
                .background(scheme.surfaceContainerLow)
                .onFocusChanged { state -> railFocused = state.hasFocus }
                .padding(horizontal = 10.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(scheme.primaryContainer)
                        .padding(6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.app_logo),
                        contentDescription = "StreamBD",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                if (railFocused) {
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = "StreamBD",
                        color = scheme.onSurface,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                MainTab.entries.forEach { tab ->
                    TvRailItem(
                        icon = tab.icon,
                        label = tab.label,
                        selected = tab == selectedTab,
                        expanded = railFocused,
                        focusRequester = tabRequesters[tab],
                        onClick = { onTabSelected(tab) }
                    )
                }

                Spacer(Modifier.height(8.dp))
                HorizontalDivider(
                    thickness = 1.dp,
                    color = scheme.outlineVariant.copy(alpha = 0.5f),
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
                Spacer(Modifier.height(8.dp))

                menuItems.forEach { item ->
                    TvRailItem(
                        icon = item.icon,
                        label = labelOf(item),
                        selected = false,
                        expanded = railFocused,
                        focusRequester = null,
                        onClick = { onMenuItem(item) }
                    )
                }
            }
        }
    }
}

@Composable
private fun TvRailItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    expanded: Boolean,
    focusRequester: FocusRequester?,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme

    FocusSurface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        shape = RoundedCornerShape(24.dp),
        containerColor = if (selected) scheme.secondaryContainer else Color.Transparent,
        focusedContainerColor = scheme.primary,
        showRing = false,
        focusScale = 1.0f,
        focusRequester = focusRequester,
        contentAlignment = if (expanded) Alignment.CenterStart else Alignment.Center,
        propagateMinConstraints = true
    ) { focused ->
        val fg = when {
            focused -> scheme.onPrimary
            selected -> scheme.onSecondaryContainer
            else -> scheme.onSurfaceVariant
        }

        Row(
            modifier = Modifier.padding(horizontal = if (expanded) 14.dp else 0.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = if (expanded) Arrangement.Start else Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = fg,
                modifier = Modifier.size(22.dp)
            )
            if (expanded) {
                Spacer(Modifier.width(14.dp))
                Text(
                    text = label,
                    color = fg,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
