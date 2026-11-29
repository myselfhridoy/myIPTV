@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.streambd.iptv.ui.screens.main

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.streambd.iptv.BuildConfig
import com.streambd.iptv.ui.adaptive.LocalDeviceProfile
import com.streambd.iptv.ui.components.FocusSurface
import com.streambd.iptv.ui.navigation.AppMenuItem
import com.streambd.iptv.ui.navigation.MainTab
import com.streambd.iptv.ui.navigation.MenuSection
import com.streambd.iptv.ui.theme.GraphiteHairline
import com.streambd.iptv.ui.theme.GraphiteRail
import com.streambd.iptv.ui.theme.TextTertiary

private val RailCollapsedWidth = 72.dp
private val RailExpandedWidth = 228.dp

/**
 * Modern Collapsible Left Side Rail shell for Android TV & TV boxes
 * (Netflix / YouTube TV / Apple TV style).
 *
 * Performance & D-pad architecture:
 *  • Content stays pinned at a fixed `start = 68.dp` inset — expanding the
 *    rail NEVER triggers content relayout or grid column recalculation,
 *    keeping even 1–2 GB RAM TX3 Mini boxes silky-smooth.
 *  • Pressing D-pad Left from the leftmost card naturally moves focus into
 *    the rail and expands labels; pressing D-pad Right returns to content.
 *  • Pressing Back from content jumps focus to the active tab in the rail;
 *    pressing Back again within 2 s (or while focused via Back) prompts Exit.
 */
@Composable
fun TvShell(
    selectedTab: MainTab,
    onTabSelected: (MainTab) -> Unit,
    onMenuItem: (AppMenuItem) -> Unit,
    onExitRequested: () -> Unit,
    content: @Composable (openMenu: () -> Unit) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val reduceMotion = LocalDeviceProfile.current.reduceMotion
    val focusManager = LocalFocusManager.current

    var railExpanded by remember { mutableStateOf(false) }
    var openedViaBack by remember { mutableStateOf(false) }
    var lastBackTime by remember { mutableLongStateOf(0L) }

    val anchorFocusRequester = remember { FocusRequester() }

    val focusRail: () -> Unit = {
        runCatching { anchorFocusRequester.requestFocus() }
    }

    val leaveRail: () -> Unit = {
        openedViaBack = false
        focusManager.moveFocus(FocusDirection.Right)
    }

    BackHandler(enabled = true) {
        val now = System.currentTimeMillis()
        if (railExpanded) {
            if (openedViaBack || now - lastBackTime in 1..2000L) {
                openedViaBack = false
                lastBackTime = 0L
                onExitRequested()
            } else {
                lastBackTime = now
                if (!focusManager.moveFocus(FocusDirection.Right)) {
                    onExitRequested()
                }
            }
        } else {
            lastBackTime = now
            openedViaBack = true
            focusRail()
        }
    }

    val targetWidth = if (railExpanded) RailExpandedWidth else RailCollapsedWidth
    val railWidth = if (reduceMotion) {
        targetWidth
    } else {
        animateDpAsState(
            targetValue = targetWidth,
            animationSpec = tween(durationMillis = 150),
            label = "tvRailWidth"
        ).value
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background)
    ) {
        // ── Content pane (fixed start margin → zero relayout when rail expands) ──
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = RailCollapsedWidth)
        ) {
            content(focusRail)
        }

        // ── Subtle backdrop dim while rail is expanded ──
        if (railExpanded) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .zIndex(1f)
                    .background(Color.Black.copy(alpha = 0.48f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { leaveRail() }
            )
        }

        // ── Collapsible Left Side Rail ──
        Row(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .fillMaxHeight()
                .width(railWidth)
                .zIndex(2f)
                .background(GraphiteRail)
                .onFocusChanged { state ->
                    railExpanded = state.hasFocus
                    if (!state.hasFocus) openedViaBack = false
                }
                .onKeyEvent { ev ->
                    if (railExpanded &&
                        ev.type == KeyEventType.KeyDown &&
                        ev.key == Key.DirectionRight
                    ) {
                        leaveRail()
                        true
                    } else false
                }
                .focusGroup()
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                // Brand mark
                TvRailHeader(expanded = railExpanded)

                Spacer(Modifier.height(14.dp))

                // Main content tabs
                MainTab.entries.forEach { tab ->
                    TvRailItem(
                        icon = if (tab == selectedTab) tab.selectedIcon else tab.unselectedIcon,
                        label = tab.title,
                        selected = tab == selectedTab,
                        expanded = railExpanded,
                        danger = false,
                        focusRequester = if (tab == selectedTab) anchorFocusRequester else null,
                        onClick = {
                            onTabSelected(tab)
                            leaveRail()
                        }
                    )
                }

                Spacer(Modifier.height(10.dp))
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 14.dp),
                    thickness = 0.5.dp,
                    color = GraphiteHairline
                )
                Spacer(Modifier.height(10.dp))

                // Utility & session items
                AppMenuItem.TvDrawer.forEach { item ->
                    if (item.section == MenuSection.Session) {
                        Spacer(Modifier.height(8.dp))
                    }
                    TvRailItem(
                        icon = item.icon,
                        label = item.label,
                        selected = false,
                        expanded = railExpanded,
                        danger = item.danger,
                        focusRequester = null,
                        onClick = { onMenuItem(item) }
                    )
                }

                if (railExpanded) {
                    Spacer(Modifier.height(18.dp))
                    Text(
                        text = "v${BuildConfig.VERSION_NAME}",
                        color = TextTertiary,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }
            }

            // Whisper-thin right edge separator
            Box(
                modifier = Modifier
                    .width(0.5.dp)
                    .fillMaxHeight()
                    .background(GraphiteHairline)
            )
        }
    }
}

@Composable
private fun TvRailHeader(expanded: Boolean) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White.copy(alpha = 0.10f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.LiveTv,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(20.dp)
            )
        }
        if (expanded) {
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = "StreamBD",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "IPTV",
                    color = TextTertiary,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1
                )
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
    danger: Boolean,
    focusRequester: FocusRequester?,
    onClick: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Minimal active indicator bar on the left edge
        Box(
            modifier = Modifier
                .width(3.dp)
                .height(if (selected) 20.dp else 0.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if (selected) Color.White else Color.Transparent)
        )
        Spacer(Modifier.width(5.dp))

        FocusSurface(
            onClick = onClick,
            modifier = Modifier
                .weight(1f)
                .focusProperties {
                    left = FocusRequester.Cancel
                },
            shape = MaterialTheme.shapes.small,
            containerColor = if (selected) Color.White.copy(alpha = 0.10f) else Color.Transparent,
            focusedContainerColor = Color.White,
            showRing = false,
            focusScale = 1f,
            focusRequester = focusRequester,
            contentAlignment = Alignment.CenterStart,
            propagateMinConstraints = true
        ) { focused ->
            val contentColor = when {
                focused && danger -> scheme.error
                focused -> scheme.onPrimary
                danger -> scheme.error.copy(alpha = 0.88f)
                selected -> Color.White
                else -> scheme.onSurfaceVariant
            }
            Row(
                modifier = Modifier.padding(horizontal = 11.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = contentColor,
                    modifier = Modifier.size(21.dp)
                )
                if (expanded) {
                    Spacer(Modifier.width(14.dp))
                    Text(
                        text = label,
                        color = contentColor,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (focused || selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
