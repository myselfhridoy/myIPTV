package com.streambd.iptv.data.models

import androidx.compose.runtime.Immutable
import kotlinx.serialization.Serializable

@Immutable
@Serializable
data class LiveCategoryResponse(
    val playlists: Map<String, PlaylistInfo>
)

@Immutable
@Serializable
data class PlaylistInfo(
    val url: String,
    val logo: String
)

@Immutable
data class LiveCategory(
    val name: String,
    val url: String,
    val logo: String,
    val channels: List<Channel> = emptyList()
)
