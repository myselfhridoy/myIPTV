package com.streambd.iptv.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.streambd.iptv.ui.theme.PlayzCardBg
import com.streambd.iptv.ui.theme.PlayzCardStroke
import com.streambd.iptv.ui.theme.PlayzPrimary
import com.streambd.iptv.ui.theme.PlayzSurface
import com.streambd.iptv.ui.theme.PlayzTextPrimary

/**
 * Exact PlayZ TV Horizontal Group Filter Row (Screenshots 7–10, full Android TV D-pad focus support):
 *  • Flat `☰ Choose` action on left opening Screenshot 3 searchable dialog
 *  • Scrollable rounded group pills where active pill uses solid `#3A5BFE` Royal Electric Blue fill
 */
@Composable
fun GroupChipsRow(
    groups: List<String>,
    selectedGroup: String,
    onSelect: (String) -> Unit,
    onShowAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (groups.size <= 1) return

    val listState = rememberLazyListState()
    val selectedIndex = groups.indexOf(selectedGroup)

    LaunchedEffect(selectedIndex) {
        if (selectedIndex >= 0) {
            listState.animateScrollToItem(selectedIndex)
        }
    }

    LazyRow(
        state = listState,
        modifier = modifier
            .fillMaxWidth()
            .restoreFocus(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        item(key = "choose_btn") {
            FocusSurface(
                onClick = onShowAll,
                shape = RoundedCornerShape(10.dp),
                containerColor = Color.Transparent,
                focusedContainerColor = PlayzPrimary,
                ringColor = PlayzPrimary,
                focusScale = 1f
            ) { _ ->
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.List,
                        contentDescription = "Choose group",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        text = "Choose",
                        color = PlayzTextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        itemsIndexed(
            items = groups,
            key = { index, group -> "grp_${index}_$group" }
        ) { _, group ->
            val isSelected = group == selectedGroup
            FocusSurface(
                onClick = { onSelect(group) },
                shape = RoundedCornerShape(100.dp),
                containerColor = if (isSelected) PlayzPrimary else PlayzCardBg,
                focusedContainerColor = PlayzPrimary,
                restingBorderColor = if (isSelected) PlayzPrimary else PlayzCardStroke,
                ringColor = Color.White,
                focusScale = 1f
            ) { _ ->
                Text(
                    text = group,
                    color = Color.White,
                    fontSize = 13.5.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    maxLines = 1,
                    modifier = Modifier.padding(horizontal = 15.dp, vertical = 7.dp)
                )
            }
        }
    }
}

/**
 * Exact PlayZ TV Searchable Group Picker Dialog (Screenshot 3, full Android TV D-pad focus support):
 *  • `#17212B` rounded `14dp` surface
 *  • Outlined rounded `Search` bar at top
 *  • Divider-separated rows with white `PlaylistPlay` icon + group name (`#3A5BFE` when selected)
 */
@Composable
fun GroupPickerDialog(
    groups: List<String>,
    selectedGroup: String,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(groups, query) {
        if (query.isBlank()) groups
        else groups.filter { it.contains(query, ignoreCase = true) }
    }
    val selectedIndex = filtered.indexOf(selectedGroup).coerceAtLeast(0)
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = (selectedIndex - 2).coerceAtLeast(0)
    )
    // One shared requester rather than `initialFocus()` on whichever row happens
    // to be selected: with 200+ groups the selected row is frequently not
    // composed yet, and the dialog opened with no focus at all on TV.
    val isTv = rememberIsTv()
    val listFocus = remember { FocusRequester() }

    LaunchedEffect(filtered.size, isTv, selectedIndex) {
        if (isTv && filtered.isNotEmpty()) listFocus.awaitFocus()
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 20.dp)
                .widthIn(max = 380.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = PlayzSurface,
            shadowElevation = 20.dp
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                AppSearchField(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = "Search",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 10.dp)
                )

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = rememberDialogListMaxHeight(460.dp))
                        .padding(bottom = 10.dp)
                ) {
                    itemsIndexed(
                        items = filtered,
                        key = { index, group -> "pick_${index}_$group" }
                    ) { idx, group ->
                        val isSelected = group == selectedGroup
                        FocusSurface(
                            onClick = { onSelect(group) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .then(
                                    if (idx == selectedIndex && isTv) Modifier.focusRequester(listFocus)
                                    else Modifier
                                ),
                            shape = RoundedCornerShape(0.dp),
                            containerColor = Color.Transparent,
                            focusedContainerColor = PlayzPrimary,
                            showRing = false,
                            focusScale = 1f,
                            contentAlignment = Alignment.CenterStart,
                            propagateMinConstraints = true
                        ) { focused ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 14.dp),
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
                                    color = when {
                                        focused -> Color.White
                                        isSelected -> PlayzPrimary
                                        else -> PlayzTextPrimary
                                    },
                                    fontSize = 15.5.sp,
                                    fontWeight = if (isSelected || focused) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        if (idx < filtered.lastIndex) {
                            HorizontalDivider(
                                color = Color(0xFF243242),
                                thickness = 0.8.dp
                            )
                        }
                    }
                }
            }
        }
    }
}
