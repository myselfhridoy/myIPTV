package com.streambd.iptv.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.streambd.iptv.ui.theme.AppTheme

@Composable
fun ChannelGridSkeleton(
    minCellWidth: Dp,
    count: Int = 12,
    modifier: Modifier = Modifier
) {
    val d = AppTheme.dimens
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = minCellWidth),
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
        items(count) { ChannelCardSkeleton() }
    }
}

@Composable
fun CategoryGridSkeleton(
    minCellWidth: Dp = 156.dp,
    count: Int = 8,
    modifier: Modifier = Modifier
) {
    val d = AppTheme.dimens
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = minCellWidth),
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
                    .height(132.dp),
                shape = RoundedCornerShape(24.dp)
            )
        }
    }
}
