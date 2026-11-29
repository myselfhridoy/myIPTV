package com.streambd.iptv.ui.screens.main

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.streambd.iptv.BuildConfig
import com.streambd.iptv.ui.components.AppBottomBar
import com.streambd.iptv.ui.components.AppNavigationRail
import com.streambd.iptv.ui.components.expressiveGroupShape
import com.streambd.iptv.ui.navigation.AppMenuItem
import com.streambd.iptv.ui.navigation.MainTab
import com.streambd.iptv.ui.navigation.MenuSection
import kotlinx.coroutines.launch

/**
 * Cinema Crimson Mobile & Tablet Shell.
 * Phones float the Cinema Capsule Dock over a subtle bottom edge fade;
 * tablets render the left Navigation Rail.
 */
@Composable
fun MobileShell(
    selectedTab: MainTab,
    onTabSelected: (MainTab) -> Unit,
    onBackToStart: () -> Unit,
    drawerItems: List<AppMenuItem>,
    labelOf: (AppMenuItem) -> String,
    onMenuItem: (AppMenuItem) -> Unit,
    onOpenAdmin: () -> Unit,
    onExitRequested: () -> Unit,
    useRail: Boolean,
    content: @Composable (openMenu: () -> Unit) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)

    val openMenu: () -> Unit = { scope.launch { drawerState.open() } }
    val closeMenu: () -> Unit = { scope.launch { drawerState.close() } }

    BackHandler {
        when {
            drawerState.isOpen -> closeMenu()
            selectedTab != MainTab.Events -> onBackToStart()
            else -> onExitRequested()
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        scrimColor = scheme.scrim.copy(alpha = 0.52f),
        drawerContent = {
            MobileDrawerSheet(
                items = drawerItems,
                labelOf = labelOf,
                onItemClick = { item ->
                    closeMenu()
                    onMenuItem(item)
                },
                onLogoSecretTap = {
                    onOpenAdmin()
                    closeMenu()
                }
            )
        }
    ) {
        if (useRail) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scheme.background)
            ) {
                AppNavigationRail(
                    selected = selectedTab,
                    onSelected = onTabSelected,
                    onMenuClick = openMenu,
                    modifier = Modifier.fillMaxHeight()
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    content(openMenu)
                }
            }
        } else {
            val bg = scheme.background
            val dockFade = remember(bg) {
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        bg.copy(alpha = 0.84f),
                        bg
                    )
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(bg)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    content(openMenu)
                }

                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(102.dp)
                        .background(dockFade)
                )

                AppBottomBar(
                    selected = selectedTab,
                    onSelected = onTabSelected,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    }
}

@Composable
private fun MobileDrawerSheet(
    items: List<AppMenuItem>,
    labelOf: (AppMenuItem) -> String,
    onItemClick: (AppMenuItem) -> Unit,
    onLogoSecretTap: () -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val sheetShape = RoundedCornerShape(topEnd = 28.dp, bottomEnd = 28.dp)
    val emblemBrush = remember(scheme.primary) {
        Brush.linearGradient(listOf(scheme.primary, Color(0xFFB31227)))
    }

    ModalDrawerSheet(
        modifier = Modifier.width(304.dp),
        drawerShape = sheetShape,
        drawerContainerColor = scheme.surfaceContainerLow,
        drawerContentColor = scheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            // Bespoke Cinema Brand Header (preserves 7-tap hidden admin shortcut)
            var tapCount by remember { mutableIntStateOf(0) }
            var lastTapMs by remember { mutableLongStateOf(0L) }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(scheme.surfaceContainerHigh)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        val now = System.currentTimeMillis()
                        tapCount = if (now - lastTapMs < 1000L) tapCount + 1 else 1
                        lastTapMs = now
                        if (tapCount >= 7) {
                            tapCount = 0
                            onLogoSecretTap()
                        }
                    }
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(emblemBrush),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = "StreamBD",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = buildAnnotatedString {
                            withStyle(
                                SpanStyle(
                                    color = scheme.onSurface,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.8.sp
                                )
                            ) { append("STREAM") }
                            withStyle(
                                SpanStyle(
                                    color = scheme.primary,
                                    fontWeight = FontWeight.ExtraBold,
                                    letterSpacing = 0.8.sp
                                )
                            ) { append("BD") }
                        },
                        style = MaterialTheme.typography.titleLarge
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Live TV · Sports · Cinema · v${BuildConfig.VERSION_NAME}",
                        color = scheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            MenuSection.entries.forEach { section ->
                val sectionItems = items.filter { it.section == section }
                if (sectionItems.isNotEmpty()) {
                    Text(
                        text = section.name.uppercase(),
                        color = scheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall,
                        letterSpacing = 1.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(start = 12.dp, top = 8.dp, bottom = 6.dp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        sectionItems.forEachIndexed { index, item ->
                            val rowShape = expressiveGroupShape(
                                index = index,
                                count = sectionItems.size,
                                outer = 18.dp,
                                inner = 5.dp
                            )
                            val iconTint = if (item.danger) scheme.error else scheme.onSurfaceVariant
                            val textTint = if (item.danger) scheme.error else scheme.onSurface
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(rowShape)
                                    .background(scheme.surfaceContainer)
                                    .clickable { onItemClick(item) }
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = null,
                                    tint = iconTint,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(14.dp))
                                Text(
                                    text = labelOf(item),
                                    color = textTint,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }
        }
    }
}
