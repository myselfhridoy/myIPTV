package com.streambd.iptv.ui.screens.providers

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest

/**
 * Everything that can make a See-All grid need another page. [pageRevision]
 * changes after every completed request, even if that page had no titles for
 * the open category. This makes an unchanged viewport eligible again without
 * requiring the user to scroll away and back.
 */
internal data class ProviderPaginationSnapshot(
    val itemCount: Int,
    val lastVisibleIndex: Int,
    val hasMore: Boolean,
    val isLoading: Boolean,
    val hasError: Boolean,
    val pageRevision: Long
) {
    fun shouldPrefetch(): Boolean {
        if (itemCount <= 0 || lastVisibleIndex < 0) return false
        if (!hasMore || isLoading || hasError) return false
        return lastVisibleIndex >= (itemCount - 1 - PREFETCH_DISTANCE).coerceAtLeast(0)
    }

    companion object {
        // Start fetching before the user reaches the last row.
        private const val PREFETCH_DISTANCE = 8
    }
}

/**
 * Observe both viewport and loading state. The short debounce lets the grid
 * settle after inserting posters and cancels a pending load if the user moves
 * away from the end. A failed request pauses automatic retry until the user
 * chooses Retry; a successful empty page still advances [pageRevision].
 */
internal suspend fun watchProviderPagination(
    snapshots: Flow<ProviderPaginationSnapshot>,
    requestNext: () -> Unit
) {
    snapshots.collectLatest { snapshot ->
        if (snapshot.shouldPrefetch()) {
            delay(120)
            requestNext()
        }
    }
}
