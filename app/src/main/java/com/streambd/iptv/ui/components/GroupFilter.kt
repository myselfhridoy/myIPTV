package com.streambd.iptv.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.streambd.iptv.ui.theme.PlayzCardStroke
import com.streambd.iptv.ui.theme.PlayzPrimary
import com.streambd.iptv.ui.theme.PlayzSurface
import com.streambd.iptv.ui.theme.PlayzTextPrimary

/**
 * Exact PlayZ TV Group Filter Row (Screenshots 8, 9, 10):
 *  • Flat `☰ Choose` button on left (white icon + text, no border!)
 *  • Horizontal pill chips (`All`, `Family`, `Movies`, `Sports`):
 *      - Selected = **SOLID `#3A5BFE` Royal Blue fill + white text**
 *      - Unselected = transparent with `1dp` `#33FFFFFF` pill border
 */
@Composable
fun GroupChipsRow(
    groups: List<String>,
    selectedGroup: String,
    onSelect: (String) -> Unit,
    onShowAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val valid = groups.filter { it.isNotBlank() }
    if (valid.size <= 1) return

    Row(
        modifier = modifier
            .fillMaxWidth()
            .restoreFocus()
            .padding(top = 8.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Exact PlayZ flat `☰ Choose` trigger (Screenshots 8, 9, 10)
        Row(
            modifier = Modifier
                .padding(start = 12.dp, end = 6.dp)
                .clip(RoundedCornerShape(8.dp))
                .clickable(onClick = onShowAll)
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.List,
                contentDescription = "Choose group",
                tint = Color.White,
                modifier = Modifier.size(21.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Choose",
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
        }

        LazyRow(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            itemsIndexed(
                items = valid.take(16),
                key = { index, group -> "chip_${index}_$group" }
            ) { _, group ->
                val isSelected = selectedGroup == group
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(100.dp))
                        .background(if (isSelected) PlayzPrimary else Color.Transparent)
                        .border(
                            width = 1.dp,
                            color = if (isSelected) PlayzPrimary else PlayzCardStroke,
                            shape = RoundedCornerShape(100.dp)
                        )
                        .clickable { onSelect(group) }
                        .padding(horizontal = 14.dp, vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = group,
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Exact PlayZ TV Searchable `Choose` Group Picker Dialog (Screenshot 11):
 *  • Rounded `#17212B` dialog (`16dp` corners)
 *  • Top outlined `🔍 Search` field (`12dp` corners)
 *  • Clean divider-separated rows with `PlaylistPlay` icon + group name (`#3A5BFE` when selected!)
 */
@Composable
fun GroupPickerDialog(
    groups: List<String>,
    selectedGroup: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    val filtered = remember(groups, searchQuery) {
        if (searchQuery.isBlank()) groups
        else groups.filter { it.contains(searchQuery, ignoreCase = true) }
    }
    val selectedIndex = filtered.indexOf(selectedGroup).coerceAtLeast(0)
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = selectedIndex)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 32.dp),
            shape = RoundedCornerShape(16.dp),
            color = PlayzSurface,
            shadowElevation = 18.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    AppSearchField(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = "Search",
                        autoFocus = false
                    )
                }

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                ) {
                    itemsIndexed(
                        items = filtered,
                        key = { index, group -> "modal_${index}_$group" }
                    ) { index, group ->
                        val isSelected = selectedGroup == group
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelect(group) }
                                    .then(if (index == selectedIndex) Modifier.initialFocus() else Modifier)
                                    .padding(horizontal = 18.dp, vertical = 15.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PlaylistPlay,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(Modifier.width(18.dp))
                                Text(
                                    text = group,
                                    color = if (isSelected) PlayzPrimary else PlayzTextPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (index < filtered.lastIndex) {
                                HorizontalDivider(
                                    thickness = 0.7.dp,
                                    color = Color(0xFF283548)
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        }
    }
}
