package com.streambd.iptv.ui.components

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.streambd.iptv.ui.navigation.MainTab
import com.streambd.iptv.ui.theme.CinemaRed
import com.streambd.iptv.ui.theme.GlassFillStrong
import com.streambd.iptv.ui.theme.GlassSheenBrush
import com.streambd.iptv.ui.theme.PlayzNavBorder
import com.streambd.iptv.ui.theme.PlayzNavInactive
import com.streambd.iptv.ui.theme.PlayzPrimary
import com.streambd.iptv.ui.theme.PlayzTabActiveGlow
import com.streambd.iptv.ui.theme.PlayzToolbar

/**
 * Cinema + Glass floating bottom navigation:
 *  • Frosted near-black glass capsule with sheen and hairline border
 *  • Active tab in a lighter glass pill, white icon/label, cinema-red dot
 *  • Inactive tabs in muted grey
 */
@Composable
fun AppBottomBar(
    selected: MainTab,
    onSelected: (MainTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val capsuleShape = RoundedCornerShape(40.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 12.dp, end = 12.dp, bottom = 12.dp, top = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
                .shadow(elevation = 16.dp, shape = capsuleShape, clip = false)
                .clip(capsuleShape)
                .background(Color(0xD914141B))
                .background(GlassSheenBrush)
                .border(1.dp, Color(0x3DFFFFFF), capsuleShape)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            MainTab.entries.forEach { tab ->
                val isSelected = tab == selected
                val tint = if (isSelected) Color.White else Color(0xFF9AA0AE)

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(32.dp))
                        .background(if (isSelected) GlassFillStrong else Color.Transparent)
                        .semantics { this.selected = isSelected }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            role = Role.Tab,
                            onClick = { onSelected(tab) }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                            contentDescription = tab.title,
                            tint = tint,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = tab.title,
                            color = tint,
                            fontSize = 10.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/** PlayZ TV Midnight Navy Navigation Rail for tablets & wide landscape. */
@Composable
fun AppNavigationRail(
    selected: MainTab,
    onSelected: (MainTab) -> Unit,
    onMenuClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .width(84.dp)
            .fillMaxHeight()
            .background(PlayzToolbar)
            .border(width = 1.dp, color = PlayzNavBorder)
            .padding(vertical = 20.dp, horizontal = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        FocusSurface(
            onClick = onMenuClick,
            modifier = Modifier.size(44.dp),
            shape = CircleShape,
            containerColor = PlayzTabActiveGlow,
            focusedContainerColor = PlayzPrimary,
            ringColor = Color.White,
            showRing = false,
            focusScale = 1f
        ) { _ ->
            Icon(
                imageVector = Icons.Filled.Menu,
                contentDescription = "Menu",
                tint = Color.White,
                modifier = Modifier.size(22.dp)
            )
        }

        Spacer(Modifier.height(8.dp))

        MainTab.entries.forEach { tab ->
            val isSelected = tab == selected
            FocusSurface(
                onClick = { onSelected(tab) },
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                containerColor = if (isSelected) PlayzTabActiveGlow else Color.Transparent,
                focusedContainerColor = PlayzPrimary,
                ringColor = Color.White,
                showRing = false,
                focusScale = 1f,
                contentAlignment = Alignment.Center,
                propagateMinConstraints = true
            ) { focused ->
                val tint = when {
                    focused -> Color.White
                    isSelected -> PlayzPrimary
                    else -> PlayzNavInactive
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = if (isSelected) tab.selectedIcon else tab.unselectedIcon,
                        contentDescription = tab.title,
                        tint = tint,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = tab.title,
                        color = tint,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected || focused) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
