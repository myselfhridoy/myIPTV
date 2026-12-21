package com.streambd.iptv.ui.screens.main

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LiveTv
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.streambd.iptv.BuildConfig
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.components.FocusSurface
import com.streambd.iptv.ui.navigation.AppMenuItem
import com.streambd.iptv.ui.navigation.MainTab
import com.streambd.iptv.ui.theme.PlayzAppGlassBrush
import com.streambd.iptv.ui.theme.PlayzCardStroke
import com.streambd.iptv.ui.theme.PlayzLiveRed
import com.streambd.iptv.ui.theme.PlayzNavBorder
import com.streambd.iptv.ui.theme.PlayzNavInactive
import com.streambd.iptv.ui.theme.PlayzPrimary
import com.streambd.iptv.ui.theme.PlayzTabActiveGlow
import com.streambd.iptv.ui.theme.PlayzTextPrimary
import com.streambd.iptv.ui.theme.PlayzTextSecondary
import com.streambd.iptv.ui.theme.PlayzToolbar

private val RailCollapsedWidth = 76.dp
private val RailExpandedWidth = 236.dp

/**
 * StreamPlay 6.0 cinematic collapsible navigation rail for Android TV.
 */
@Composable
fun TvShell(
    selectedTab: MainTab,
    onTabSelected: (MainTab) -> Unit,
    onMenuItem: (AppMenuItem) -> Unit,
    onExitRequested: () -> Unit,
    content: @Composable (openMenu: () -> Unit) -> Unit
) {
    val reduceMotion = LocalDeviceProfile.current.reduceMotion

    var railFocused by remember { mutableStateOf(false) }
    var lastBackMs by remember { mutableLongStateOf(0L) }
    val tabRequesters = remember { MainTab.entries.associateWith { FocusRequester() } }
    val contentFocusRequester = remember { FocusRequester() }

    // ── Focus entry ────────────────────────────────────────────────────────
    // `contentFocusRequester` is attached to the content container, which has
    // no focus target of its own: requestFocus() throws, the old runCatching
    // swallowed it, and a freshly opened screen sat there with NOTHING focused
    // (the remote looked dead until the user pressed OK blindly). Retry per
    // frame and fall back to a directional move, which lands on the first
    // focusable child — the behaviour a TV remote expects.
    var contentHasFocus by remember { mutableStateOf(false) }
    val focusManager = LocalFocusManager.current

    /** Back to the content, with the same fallback. */
    val focusContent: () -> Unit = {
        if (runCatching { contentFocusRequester.requestFocus() }.isFailure) {
            focusManager.moveFocus(FocusDirection.Down)
        }
        Unit
    }

    LaunchedEffect(Unit) {
        repeat(30) {
            if (contentHasFocus) return@LaunchedEffect
            withFrameNanos { }
            if (runCatching { contentFocusRequester.requestFocus() }.isSuccess) return@LaunchedEffect
            if (focusManager.moveFocus(FocusDirection.Down)) return@LaunchedEffect
        }
    }

    val openMenu: () -> Unit = {
        runCatching { tabRequesters[selectedTab]?.requestFocus() }
    }

    val railWidth by animateDpAsState(
        targetValue = if (railFocused) RailExpandedWidth else RailCollapsedWidth,
        animationSpec = if (reduceMotion) snap()
        else tween(durationMillis = 150, easing = FastOutSlowInEasing),
        label = "tvRailWidth"
    )

    BackHandler {
        if (railFocused) {
            val now = System.currentTimeMillis()
            if (now - lastBackMs in 1..2000) {
                lastBackMs = 0L
                onExitRequested()
            } else {
                lastBackMs = now
                focusContent()
            }
        } else {
            lastBackMs = System.currentTimeMillis()
            openMenu()
        }
    }


    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PlayzAppGlassBrush)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = RailCollapsedWidth)
                .focusGroup()
                .onFocusChanged { contentHasFocus = it.hasFocus }
                .focusRequester(contentFocusRequester)
        ) {
            content(openMenu)
        }

        if (railFocused) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.52f))
                    .zIndex(1f)
            )
        }

        val railShape = RoundedCornerShape(topEnd = 20.dp, bottomEnd = 20.dp)
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .width(railWidth)
                .fillMaxHeight()
                .zIndex(2f)
                .clip(railShape)
                .background(PlayzToolbar)
                .border(1.dp, PlayzNavBorder, railShape)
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
                        .background(PlayzPrimary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.LiveTv,
                        contentDescription = "StreamPlay",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp)
                    )
                }
                if (railFocused) {
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "StreamPlay",
                            color = PlayzTextPrimary,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "CINEMATIC IPTV",
                            color = Color(0xFFFFB4C2),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Text(
                            text = "v${BuildConfig.VERSION_NAME}",
                            color = PlayzTextSecondary,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1
                        )
                    }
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
                    val isSelected = tab == selectedTab
                    TvRailItem(
                        icon = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                        label = tab.title,
                        selected = isSelected,
                        danger = false,
                        expanded = railFocused,
                        focusRequester = tabRequesters[tab],
                        onClick = {
                            onTabSelected(tab)
                            focusContent()
                        }
                    )
                }

                Spacer(Modifier.height(8.dp))
                HorizontalDivider(
                    thickness = 1.dp,
                    color = PlayzCardStroke,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
                Spacer(Modifier.height(8.dp))

                AppMenuItem.TvDrawer.forEach { item ->
                    TvRailItem(
                        icon = item.icon,
                        label = item.label,
                        selected = false,
                        danger = item.danger,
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
    danger: Boolean,
    expanded: Boolean,
    focusRequester: FocusRequester?,
    onClick: () -> Unit
) {
    FocusSurface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        shape = RoundedCornerShape(24.dp),
        containerColor = if (selected) PlayzTabActiveGlow else Color.Transparent,
        focusedContainerColor = if (danger) PlayzLiveRed else PlayzPrimary,
        showRing = false,
        focusScale = 1.0f,
        focusRequester = focusRequester,
        contentAlignment = if (expanded) Alignment.CenterStart else Alignment.Center,
        propagateMinConstraints = true
    ) { focused ->
        val fg = when {
            focused -> Color.White
            danger -> PlayzLiveRed
            selected -> PlayzPrimary
            else -> PlayzNavInactive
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
                    color = if (selected && !focused) PlayzTextPrimary else fg,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = if (selected || focused) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
