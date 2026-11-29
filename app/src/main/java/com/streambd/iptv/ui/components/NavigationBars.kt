package com.streambd.iptv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.streambd.iptv.ui.navigation.MainTab
import com.streambd.iptv.ui.theme.GlassBorderBrush
import com.streambd.iptv.ui.theme.GlassDockBackground
import com.streambd.iptv.ui.theme.GlassFillBright
import com.streambd.iptv.ui.theme.GlassSurfaceSheen
import com.streambd.iptv.ui.theme.TextSecondary
import com.streambd.iptv.ui.theme.TextTertiary

private val FloatingDockShape = RoundedCornerShape(34.dp)
private val ActiveCapsuleShape = RoundedCornerShape(26.dp)

/**
 * Apple TV+ / iOS 26 style Floating Liquid Glass Capsule Dock for phones.
 * Hovers cleanly above the bottom gesture bar with specular top-lit glass rim
 * and luminous active capsule highlight.
 */
@Composable
fun AppBottomBar(
    selected: MainTab,
    onSelected: (MainTab) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .clip(FloatingDockShape)
                .background(GlassDockBackground)
                .background(GlassSurfaceSheen)
                .border(0.9.dp, GlassBorderBrush, FloatingDockShape)
                .padding(horizontal = 6.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MainTab.entries.forEach { tab ->
                FloatingDockItem(
                    tab = tab,
                    isSelected = tab == selected,
                    onClick = { onSelected(tab) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun FloatingDockItem(
    tab: MainTab,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val contentColor = if (isSelected) Color.White else TextSecondary.copy(alpha = 0.72f)
    val interactionSource = remember { MutableInteractionSource() }

    Column(
        modifier = modifier
            .fillMaxHeight()
            .clip(ActiveCapsuleShape)
            .then(
                if (isSelected) {
                    Modifier
                        .background(GlassFillBright)
                        .border(0.75.dp, GlassBorderBrush, ActiveCapsuleShape)
                } else Modifier
            )
            .selectable(
                selected = isSelected,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(21.dp)
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = tab.title,
            color = contentColor,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

/** Floating Liquid Glass side rail for tablets. */
@Composable
fun AppNavigationRail(
    selected: MainTab,
    onSelected: (MainTab) -> Unit,
    onMenuClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val railShape = RoundedCornerShape(26.dp)
    Box(
        modifier = modifier
            .fillMaxHeight()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(start = 12.dp, top = 12.dp, bottom = 12.dp)
    ) {
        Column(
            modifier = Modifier
                .width(74.dp)
                .fillMaxHeight()
                .clip(railShape)
                .background(GlassDockBackground)
                .background(GlassSurfaceSheen)
                .border(0.85.dp, GlassBorderBrush, railShape)
                .padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            GlassCircleButton(
                icon = Icons.Filled.Menu,
                contentDescription = "Open menu",
                onClick = onMenuClick,
                size = 42.dp
            )
            Spacer(Modifier.weight(1f))
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                MainTab.entries.forEach { tab ->
                    val isSelected = tab == selected
                    val tint = if (isSelected) Color.White else TextTertiary
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .then(
                                if (isSelected) {
                                    Modifier
                                        .background(GlassFillBright)
                                        .border(0.75.dp, GlassBorderBrush, RoundedCornerShape(18.dp))
                                } else Modifier
                            )
                            .selectable(
                                selected = isSelected,
                                role = Role.Tab,
                                onClick = { onSelected(tab) }
                            )
                            .padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = null,
                            tint = tint,
                            modifier = Modifier.size(21.dp)
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = tab.title,
                            color = tint,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
            Spacer(Modifier.weight(1f))
        }
    }
}
