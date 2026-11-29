package com.streambd.iptv.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.streambd.iptv.ui.theme.AppTheme

/** Loading placeholder shaped like our Liquid Glass [CategoryTile] cards. */
@Composable
fun CategoryGridSkeleton(
    minCellWidth: Dp,
    modifier: Modifier = Modifier,
    count: Int = 10
) {
    val d = AppTheme.dimens
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minCellWidth),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = d.screenPaddingH,
            end = d.screenPaddingH,
            top = d.spaceSm,
            bottom = d.bottomBarClearance
        ),
        horizontalArrangement = Arrangement.spacedBy(d.gridGap),
        verticalArrangement = Arrangement.spacedBy(d.gridGap),
        userScrollEnabled = false
    ) {
        items(count) {
            ShimmerBox(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(128.dp),
                shape = MaterialTheme.shapes.large
            )
        }
    }
}

/** Loading placeholder shaped like a [ChannelCard] grid. */
@Composable
fun ChannelGridSkeleton(
    minCellWidth: Dp,
    modifier: Modifier = Modifier,
    count: Int = 12
) {
    val d = AppTheme.dimens
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minCellWidth),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = d.screenPaddingH,
            end = d.screenPaddingH,
            top = d.spaceSm,
            bottom = d.bottomBarClearance
        ),
        horizontalArrangement = Arrangement.spacedBy(d.gridGap),
        verticalArrangement = Arrangement.spacedBy(d.gridGap),
        userScrollEnabled = false
    ) {
        items(count) {
            ChannelCardSkeleton()
        }
    }
}
