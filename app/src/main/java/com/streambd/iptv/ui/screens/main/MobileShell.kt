package com.streambd.iptv.ui.screens.main

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.streambd.iptv.BuildConfig
import com.streambd.iptv.R
import com.streambd.iptv.ui.components.AppBottomBar
import com.streambd.iptv.ui.components.AppNavigationRail
import com.streambd.iptv.ui.navigation.AppMenuItem
import com.streambd.iptv.ui.navigation.MainTab
import com.streambd.iptv.ui.navigation.MenuSection
import com.streambd.iptv.ui.theme.GlassBorderBrush
import com.streambd.iptv.ui.theme.GlassDockBackground
import com.streambd.iptv.ui.theme.GlassFillSubtle
import com.streambd.iptv.ui.theme.GraphiteHairline
import com.streambd.iptv.ui.theme.ObsidianBackground
import com.streambd.iptv.ui.theme.TextTertiary
import kotlinx.coroutines.launch

/**
 * Full-bleed edge-to-edge Mobile & Tablet shell.
 * On phones, content extends cleanly underneath the floating Liquid Glass
 * capsule dock with a soft bottom fade vignette.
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
        scrimColor = Color.Black.copy(alpha = 0.72f),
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
                    .background(ObsidianBackground)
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
            val dockFade = remember {
                Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        ObsidianBackground.copy(alpha = 0.72f),
                        ObsidianBackground.copy(alpha = 0.96f)
                    )
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBackground)
            ) {
                // Full-bleed tab content glides seamlessly beneath the floating dock
                Box(modifier = Modifier.fillMaxSize()) {
                    content(openMenu)
                }

                // Soft obsidian vignette behind the floating glass capsule
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(112.dp)
                        .background(dockFade)
                )

                // Floating Liquid Glass Capsule Dock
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

    ModalDrawerSheet(
        modifier = Modifier
            .width(292.dp)
            .border(0.85.dp, GlassBorderBrush, sheetShape),
        drawerShape = sheetShape,
        drawerContainerColor = GlassDockBackground,
        drawerContentColor = scheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
        ) {
            // Brand glass plaque (preserves 7-tap hidden admin shortcut)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp, bottom = 18.dp, start = 20.dp, end = 20.dp),
                horizontalAlignment = Alignment.Start
            ) {
                var logoTapCount by remember { mutableIntStateOf(0) }
                var logoLastTapTime by remember { mutableLongStateOf(0L) }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(GlassFillSubtle)
                        .border(0.75.dp, GlassBorderBrush, RoundedCornerShape(16.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            val now = System.currentTimeMillis()
                            if (now - logoLastTapTime > 500) logoTapCount = 1
                            else logoTapCount++
                            if (logoTapCount >= 7) {
                                logoTapCount = 0
                                onLogoSecretTap()
                            }
                            logoLastTapTime = now
                        }
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.tv_app_banner),
                        contentDescription = "StreamBD IPTV",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.height(42.dp)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "StreamBD IPTV  ·  v${BuildConfig.VERSION_NAME}",
                    color = TextTertiary,
                    style = MaterialTheme.typography.labelSmall
                )
            }

            HorizontalDivider(thickness = 0.5.dp, color = GraphiteHairline)
            Spacer(Modifier.height(10.dp))

            var lastSection: MenuSection? = null
            items.forEach { item ->
                if (item.section == MenuSection.Session && lastSection != MenuSection.Session) {
                    Spacer(Modifier.height(8.dp))
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        thickness = 0.5.dp,
                        color = GraphiteHairline
                    )
                    Spacer(Modifier.height(8.dp))
                }
                lastSection = item.section

                val contentTint = if (item.danger) scheme.error else Color.White.copy(alpha = 0.92f)
                val iconTint = if (item.danger) scheme.error else scheme.onSurfaceVariant

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 2.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onItemClick(item) }
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = item.icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(21.dp)
                    )
                    Spacer(Modifier.width(14.dp))
                    Text(
                        text = labelOf(item),
                        color = contentTint,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}
