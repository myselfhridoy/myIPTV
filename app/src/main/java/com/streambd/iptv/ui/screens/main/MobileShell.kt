package com.streambd.iptv.ui.screens.main

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.streambd.iptv.BuildConfig
import com.streambd.iptv.ui.components.AppBottomBar
import com.streambd.iptv.ui.components.AppNavigationRail
import com.streambd.iptv.ui.navigation.AppMenuItem
import com.streambd.iptv.ui.navigation.MainTab
import com.streambd.iptv.ui.navigation.MenuSection
import com.streambd.iptv.ui.theme.PlayzAppGlassBrush
import com.streambd.iptv.ui.theme.PlayzBgBottom
import com.streambd.iptv.ui.theme.PlayzBottomScrimBrush
import com.streambd.iptv.ui.theme.PlayzCardBg
import com.streambd.iptv.ui.theme.PlayzCardStroke
import com.streambd.iptv.ui.theme.PlayzLiveRed
import com.streambd.iptv.ui.theme.PlayzPrimary
import com.streambd.iptv.ui.theme.PlayzTextPrimary
import com.streambd.iptv.ui.theme.PlayzTextSecondary
import com.streambd.iptv.ui.theme.PlayzToolbar
import kotlinx.coroutines.launch

/**
 * StreamPlay 6.0 adaptive shell for phones and tablets.
 * Keeps the existing navigation, drawer and device-adaptive content routing.
 */
@Composable
fun MobileShell(
    selectedTab: MainTab,
    onTabSelected: (MainTab) -> Unit,
    onBackToStart: () -> Unit,
    drawerItems: List<AppMenuItem>,
    labelOf: (AppMenuItem) -> String,
    onMenuItem: (AppMenuItem) -> Unit,
    @Suppress("UNUSED_PARAMETER") onOpenAdmin: () -> Unit,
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
        gesturesEnabled = useRail,
        scrimColor = Color.Black.copy(alpha = 0.62f),
        drawerContent = {
            MobileDrawerSheet(
                items = drawerItems,
                labelOf = labelOf,
                onItemClick = { item ->
                    closeMenu()
                    onMenuItem(item)
                },
                onLogoSecretTap = {
                    closeMenu()
                }
            )
        }
    ) {
        if (useRail) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PlayzAppGlassBrush)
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
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(PlayzAppGlassBrush)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    content(openMenu)
                }

                // Exact `bottom_blur_back.xml` scrim fading smoothly behind the floating pill bar
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .height(98.dp)
                        .background(PlayzBottomScrimBrush)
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
    val grouped = remember(items) { items.groupBy { it.section } }
    var secretClicks by remember { mutableIntStateOf(0) }
    var lastTapMs by remember { mutableLongStateOf(0L) }

    val cardGrad = remember {
        Brush.linearGradient(listOf(Color(0xFF3A101D), Color(0xFF171B25)))
    }

    ModalDrawerSheet(
        drawerContainerColor = PlayzBgBottom,
        drawerContentColor = PlayzTextPrimary,
        drawerShape = RoundedCornerShape(topEnd = 18.dp, bottomEnd = 18.dp),
        modifier = Modifier.width(292.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 14.dp, vertical = 14.dp)
        ) {
            // StreamPlay cinematic brand card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(cardGrad)
                    .border(1.dp, PlayzCardStroke, RoundedCornerShape(14.dp))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) {
                        val now = System.currentTimeMillis()
                        secretClicks = if (now - lastTapMs <= 1600L) secretClicks + 1 else 1
                        lastTapMs = now
                        if (secretClicks >= 5) {
                            secretClicks = 0
                            onLogoSecretTap()
                        }
                    }
                    .padding(horizontal = 14.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(PlayzToolbar)
                        .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.PlayArrow,
                        contentDescription = null,
                        tint = PlayzPrimary,
                        modifier = Modifier.size(26.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = buildAnnotatedString {
                            withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.ExtraBold)) {
                                append("Stream")
                            }
                            withStyle(SpanStyle(color = Color(0xFFFF315E), fontWeight = FontWeight.ExtraBold)) {
                                append("Play")
                            }
                        },
                        fontSize = 20.sp
                    )
                    Text(
                        text = "CINEMATIC IPTV",
                        color = Color(0xFFFFB4C2),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.1.sp
                    )
                    Text(
                        text = "v${BuildConfig.VERSION_NAME}",
                        color = Color.White.copy(alpha = 0.72f),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = PlayzCardStroke, thickness = 0.8.dp)
            Spacer(Modifier.height(10.dp))

            MenuSection.entries.forEach { section ->
                val sectionItems = grouped[section].orEmpty()
                if (sectionItems.isEmpty()) return@forEach

                Text(
                    text = section.name.uppercase(),
                    color = PlayzTextSecondary,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.sp,
                    modifier = Modifier.padding(start = 6.dp, top = 8.dp, bottom = 6.dp)
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    sectionItems.forEach { item ->
                        val isDanger = item.danger
                        val fgColor = if (isDanger) PlayzLiveRed else PlayzTextPrimary
                        val rowShape = RoundedCornerShape(12.dp)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(rowShape)
                                .background(PlayzCardBg)
                                .border(1.dp, PlayzCardStroke, rowShape)
                                .clickable { onItemClick(item) }
                                .padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (isDanger) PlayzLiveRed.copy(alpha = 0.16f)
                                        else PlayzPrimary.copy(alpha = 0.16f)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = null,
                                    tint = if (isDanger) PlayzLiveRed else PlayzPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = labelOf(item),
                                color = fgColor,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}
